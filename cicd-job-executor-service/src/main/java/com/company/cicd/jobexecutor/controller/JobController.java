package com.company.cicd.jobexecutor.controller;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import com.company.cicd.jobexecutor.service.RabbitMQJobProcessor;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Map;
import java.util.Queue;
import java.util.Optional;

/**
 * REST controller for job execution operations.
 */
@RestController
@RequestMapping("/api/jobs")
@CrossOrigin(origins = "*")
public class JobController {

    private static final Logger logger = LoggerFactory.getLogger(JobController.class);

    @Autowired
    private DockerJobExecutor dockerJobExecutor;

    @Autowired
    private ExecutionTrackingService executionTrackingService;

    @Autowired
    private RabbitMQJobProcessor rabbitMQJobProcessor;

    // Job execution tracking is now done via database lookups using jobId

    // Task queue for sequential execution
    private final Queue<JobExecutionRequest> jobQueue = new ConcurrentLinkedQueue<>();

    // Single thread executor for sequential processing
    private final ExecutorService sequentialExecutor = Executors.newSingleThreadExecutor();

    // Flag to track if processing is active
    private final AtomicBoolean isProcessing = new AtomicBoolean(false);

    // In-memory tracking for unit-test mode (no DB): jobId -> completed
    private final ConcurrentHashMap<String, Boolean> jobCompletion = new ConcurrentHashMap<>();

    /**
     * Execute a job.
     *
     * @param request the job execution request
     * @return response containing job execution details
     */
    @PostMapping("/execute")
    public ResponseEntity<JobExecutionResponse> executeJob(
            @Valid @RequestBody(required = false) JobExecutionRequest request) {
        try {
            // Validate request is not null
            if (request == null) {
                logger.error("Job execution request failed: request body is null");
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId("unknown");
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Request body is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            logger.info("Received job execution request for jobId: {}", request.getJobId());
            logger.info("DEBUG: Received request with script: {}", request.getScript());
            logger.info(
                    "DEBUG: Received request full object: jobId={}, jobName={}, script={}, image={}, workingDirectory={}",
                    request.getJobId(), request.getJobName(), request.getScript(), request.getImage(),
                    request.getWorkingDirectory());

            // Validate request
            if (request.getJobId() == null || request.getJobId().trim().isEmpty()) {
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId("unknown");
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Job ID is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            // Add job to queue for sequential execution
            boolean offered = jobQueue.offer(request);
            if (!offered) {
                logger.warn("Failed to add job to queue (queue may be full), jobId: {}", request.getJobId());
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId(request.getJobId());
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Failed to queue job - queue is full");
                return ResponseEntity.status(503).body(errorResponse);
            }

            // Track job as seen (not completed yet) for unit-test mode without DB
            jobCompletion.put(request.getJobId(), false);

            // Start sequential processing if not already running
            if (isProcessing.compareAndSet(false, true)) {
                try {
                    sequentialExecutor.submit(this::processJobsSequentially);
                } catch (java.util.concurrent.RejectedExecutionException e) {
                    logger.error("Failed to submit job processing task - executor may be shut down", e);
                    // Remove job from queue since we can't process it
                    jobQueue.remove(request);
                    jobCompletion.remove(request.getJobId());
                    JobExecutionResponse errorResponse = new JobExecutionResponse();
                    errorResponse.setJobId(request.getJobId());
                    errorResponse.setStatus(JobStatus.FAILED);
                    errorResponse.setMessage("Failed to start job processing");
                    return ResponseEntity.status(503).body(errorResponse);
                }
            }

            // Return immediate response
            JobExecutionResponse response = new JobExecutionResponse(request.getJobId(), JobStatus.PENDING);
            response.setMessage("Job queued for sequential execution");

            logger.info("Job queued for sequential execution, jobId: {}", request.getJobId());
            return ResponseEntity.accepted().body(response);

        } catch (Exception e) {
            logger.error("Error processing job execution request: {}", e.getMessage(), e);

            JobExecutionResponse errorResponse = new JobExecutionResponse();
            String jobId = "unknown";
            if (request != null) {
                jobId = request.getJobId();
            }
            errorResponse.setJobId(jobId);
            errorResponse.setStatus(JobStatus.FAILED);
            errorResponse.setMessage("Failed to start job execution: " + e.getMessage());

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Process jobs sequentially from the queue.
     */
    private void processJobsSequentially() {
        try {
            while (!jobQueue.isEmpty()) {
                JobExecutionRequest request = jobQueue.poll();
                if (request != null) {
                    logger.info("Processing job sequentially, jobId: {}", request.getJobId());
                    Optional<JobExecution> jobExecutionOpt = Optional.empty();
                    if (executionTrackingService != null) {
                        jobExecutionOpt = executionTrackingService.findJobExecutionByJobId(request.getJobId());
                    }

                    JobExecutionResponse result;
                    if (jobExecutionOpt.isPresent()) {
                        JobExecution jobExecution = jobExecutionOpt.get();

                        try {
                            executionTrackingService.updateJobExecution(jobExecution.getId(), ExecutionStatus.RUNNING,
                                    null);
                        } catch (Exception e) {
                            logger.warn("Failed to update job status to RUNNING for jobId: {}", request.getJobId(), e);
                        }

                        result = dockerJobExecutor.executeJobSync(request);

                        ExecutionStatus dbStatus;
                        if (result.getStatus() == JobStatus.SUCCESS) {
                            dbStatus = ExecutionStatus.SUCCESS;
                        } else {
                            dbStatus = ExecutionStatus.FAILED;
                        }

                        try {
                            executionTrackingService.updateJobExecution(jobExecution.getId(), dbStatus,
                                    result.getEndTime());
                            logger.info("Updated job status in database for jobId: {} to status: {}",
                                    request.getJobId(), dbStatus);
                        } catch (Exception e) {
                            logger.error("Failed to update job status in database for jobId: {}", request.getJobId(),
                                    e);
                        }
                    } else {
                        // No DB available or record not found; still execute for unit-test context
                        logger.warn("No database job execution found for jobId: {}. Executing without DB tracking.",
                                request.getJobId());
                        result = dockerJobExecutor.executeJobSync(request);
                    }

                    logger.info("Job completed sequentially, jobId: {}, status: {}",
                            request.getJobId(), result.getStatus());

                    // Mark completion in unit-test mode tracking
                    jobCompletion.put(request.getJobId(), result.getStatus() == JobStatus.SUCCESS);
                }
            }
        } finally {
            // Reset processing flag when done
            isProcessing.set(false);
        }
    }

    /**
     * Health check endpoint.
     *
     * @return health status
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> health = Map.of(
                "status", "UP",
                "service", "Job Executor Service",
                "queuedJobs", String.valueOf(jobQueue.size()),
                "registeredJobs", "N/A",
                "completedJobs", "N/A",
                "isProcessing", String.valueOf(isProcessing.get()));
        return ResponseEntity.ok(health);
    }

    /**
     * Get all active jobs.
     *
     * @return list of active job IDs
     */
    @GetMapping("/active")
    public ResponseEntity<Map<String, Object>> getActiveJobs() {
        Map<String, Object> response = Map.of(
                "queuedJobCount", jobQueue.size(),
                "queuedJobIds", jobQueue.stream().map(JobExecutionRequest::getJobId).toList(),
                "registeredJobCount", "N/A",
                "registeredJobIds", "N/A",
                "completedJobCount", 0,
                "isProcessing", isProcessing.get());
        return ResponseEntity.ok(response);
    }

    /**
     * Clear failure tracking for a pipeline.
     * This endpoint allows Pipeline Service to clear failure tracking state
     * when starting a new pipeline execution.
     *
     * @param pipelineName the pipeline name
     * @return response indicating success or failure
     */
    @PostMapping("/clear-failure-tracking/{pipelineName}")
    public ResponseEntity<Map<String, String>> clearFailureTracking(@PathVariable String pipelineName) {
        try {
            logger.info("Clearing failure tracking for pipeline: {}", pipelineName);
            rabbitMQJobProcessor.clearPipelineFailureTracking(pipelineName);
            
            Map<String, String> response = Map.of(
                    "status", "SUCCESS",
                    "message", "Failure tracking cleared for pipeline: " + pipelineName,
                    "pipelineName", pipelineName);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error clearing failure tracking for pipeline: {}", pipelineName, e);
            Map<String, String> errorResponse = Map.of(
                    "status", "ERROR",
                    "message", "Failed to clear failure tracking: " + e.getMessage(),
                    "pipelineName", pipelineName);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
}
