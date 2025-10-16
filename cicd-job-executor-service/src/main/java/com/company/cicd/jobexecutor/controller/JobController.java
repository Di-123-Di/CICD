package com.company.cicd.jobexecutor.controller;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Map;
import java.util.Queue;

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
    
    // Store job execution results for status tracking
    private final Map<String, JobExecutionResponse> jobResults = new ConcurrentHashMap<>();
    
    // Task queue for sequential execution
    private final Queue<JobExecutionRequest> jobQueue = new ConcurrentLinkedQueue<>();
    
    // Single thread executor for sequential processing
    private final ExecutorService sequentialExecutor = Executors.newSingleThreadExecutor();
    
    // Flag to track if processing is active
    private final AtomicBoolean isProcessing = new AtomicBoolean(false);
    
    /**
     * Execute a job.
     *
     * @param request the job execution request
     * @return response containing job execution details
     */
    @PostMapping("/execute")
    public ResponseEntity<JobExecutionResponse> executeJob(@Valid @RequestBody JobExecutionRequest request) {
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
            logger.info("DEBUG: Received request full object: jobId={}, jobName={}, script={}, image={}, workingDirectory={}", 
                request.getJobId(), request.getJobName(), request.getScript(), request.getImage(), request.getWorkingDirectory());
            
            // Validate request
            if (request.getJobId() == null || request.getJobId().trim().isEmpty()) {
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId("unknown");
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Job ID is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }
            
            // Add job to queue for sequential execution
            jobQueue.offer(request);
            
            // Start sequential processing if not already running
            if (isProcessing.compareAndSet(false, true)) {
                sequentialExecutor.submit(this::processJobsSequentially);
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
                    
                    // Execute job synchronously (sequential execution)
                    JobExecutionResponse result = dockerJobExecutor.executeJobSync(request);
                    jobResults.put(request.getJobId(), result);
                    
                    logger.info("Job completed sequentially, jobId: {}, status: {}", 
                               request.getJobId(), result.getStatus());
                }
            }
        } finally {
            // Reset processing flag when done
            isProcessing.set(false);
        }
    }
    
    /**
     * Get the status of a job.
     *
     * @param jobId the job ID
     * @return response containing job status
     */
    @GetMapping("/{jobId}/status")
    public ResponseEntity<JobExecutionResponse> getJobStatus(@PathVariable String jobId) {
        try {
            // Validate jobId is not null
            if (jobId == null) {
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId(null);
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Job ID is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }
            
            logger.info("Getting status for jobId: {}", jobId);
            
            // Check if job is completed
            JobExecutionResponse result = jobResults.get(jobId);
            
            if (result != null) {
                // Job completed
                return ResponseEntity.ok(result);
            } else {
                // Check if job is in queue or currently processing
                boolean isInQueue = jobQueue.stream()
                    .anyMatch(job -> job.getJobId().equals(jobId));
                
                if (isInQueue) {
                    // Job is in queue waiting to be processed
                    JobExecutionResponse response = new JobExecutionResponse(jobId, JobStatus.PENDING);
                    response.setMessage("Job is queued for sequential execution");
                    return ResponseEntity.ok(response);
                } else if (isProcessing.get()) {
                    // Job might be currently processing
                    JobExecutionResponse response = new JobExecutionResponse(jobId, JobStatus.RUNNING);
                    response.setMessage("Job is currently being processed sequentially");
                    return ResponseEntity.ok(response);
                } else {
                    // Job not found
                    JobExecutionResponse response = new JobExecutionResponse(jobId, JobStatus.FAILED);
                    response.setMessage("Job not found");
                    return ResponseEntity.ok(response);
                }
            }
            
        } catch (Exception e) {
            logger.error("Error getting status for job {}: {}", jobId, e.getMessage(), e);
            
            JobExecutionResponse errorResponse = new JobExecutionResponse(jobId, JobStatus.FAILED);
            errorResponse.setMessage("Failed to get job status: " + e.getMessage());
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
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
            "completedJobs", String.valueOf(jobResults.size()),
            "isProcessing", String.valueOf(isProcessing.get())
        );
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
            "completedJobCount", jobResults.size(),
            "completedJobIds", jobResults.keySet(),
            "isProcessing", isProcessing.get()
        );
        return ResponseEntity.ok(response);
    }
}
