package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.JobStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.ArrayList;

/**
 * Service for pipeline job ordering and Docker integration.
 * Handles job ordering, dependency resolution, and prepares jobs for Docker
 * execution.
 * Does NOT handle parsing, validation, or actual execution - that's done by CLI
 * and Docker respectively.
 */
@Service
public class PipelineExecutionService {

    private static final Logger logger = LoggerFactory.getLogger(PipelineExecutionService.class);

    // In-memory storage for execution status (in production, this would be a
    // database)
    private final Map<String, PipelineExecutionResponse> executionStatus = new ConcurrentHashMap<>();

    // Track job IDs for each execution
    private final Map<String, List<String>> executionJobIds = new ConcurrentHashMap<>();

    // Track individual job statuses
    private final Map<String, JobStatus> jobStatuses = new ConcurrentHashMap<>();

    private final RabbitMQJobPublisher rabbitMQJobPublisher;

    @Autowired
    public PipelineExecutionService(RabbitMQJobPublisher rabbitMQJobPublisher) {
        this.rabbitMQJobPublisher = rabbitMQJobPublisher;
    }

    /**
     * Order pipeline jobs based on dependencies and prepare for Docker execution.
     * 
     * @param request the pipeline execution request with pre-validated job data
     * @return the execution response with ordered jobs ready for Docker
     */
    public PipelineExecutionResponse executePipeline(PipelineExecutionRequest request) {
        logger.info("Starting pipeline job ordering for: {}", request.getPipelineName());

        // Generate unique execution ID
        String executionId = UUID.randomUUID().toString();

        try {
            // Validate that we have jobs to execute
            if (request.getJobs() == null || request.getJobs().isEmpty()) {
                String errorMessage = "No jobs provided for execution";
                logger.error("Pipeline job ordering failed for execution {}: {}", executionId, errorMessage);

                PipelineExecutionResponse errorResponse = PipelineExecutionResponse.builder()
                        .executionId(executionId)
                        .status("FAILED")
                        .message(errorMessage)
                        .pipelineName(request.getPipelineName())
                        .totalJobs(0)
                        .build();

                executionStatus.put(executionId, errorResponse);
                return errorResponse;
            }

            // Queue ordering: set initial status PENDING and return immediately
            PipelineExecutionResponse queued = PipelineExecutionResponse.builder()
                    .executionId(executionId)
                    .status("PENDING")
                    .message("Job ordering queued")
                    .pipelineName(request.getPipelineName())
                    .totalJobs(request.getJobs().size())
                    .build();
            executionStatus.put(executionId, queued);

            // Perform ordering asynchronously (no @Async to keep config minimal)
            new Thread(() -> {
                try {
                    // Mark RUNNING
                    PipelineExecutionResponse running = PipelineExecutionResponse.builder()
                            .executionId(executionId)
                            .status("RUNNING")
                            .message("Job ordering in progress")
                            .pipelineName(request.getPipelineName())
                            .totalJobs(request.getJobs().size())
                            .build();
                    executionStatus.put(executionId, running);

                    // Create execution plan by ordering jobs based on dependencies
                    List<JobExecutionRequest> orderedJobs = createExecutionPlan(request.getJobs());

                    logger.info("Job ordering completed with {} jobs in dependency order", orderedJobs.size());

                    // Mark READY_FOR_DOCKER with ordered jobs
                    PipelineExecutionResponse completed = PipelineExecutionResponse.builder()
                            .executionId(executionId)
                            .status("READY_FOR_DOCKER")
                            .message("Jobs ordered and ready for Docker execution")
                            .pipelineName(request.getPipelineName())
                            .totalJobs(orderedJobs.size())
                            .orderedJobs(orderedJobs)
                            .build();
                    executionStatus.put(executionId, completed);

                    // Submit jobs for execution and start monitoring
                    submitJobsForExecution(executionId, orderedJobs, request.getWorkingDirectory());

                    logger.info("Pipeline job ordering completed with ID: {}", executionId);
                } catch (Exception ex) {
                    logger.error("Unexpected error during async pipeline job ordering", ex);
                    PipelineExecutionResponse failed = PipelineExecutionResponse.builder()
                            .executionId(executionId)
                            .status("FAILED")
                            .message("Unexpected error: " + ex.getMessage())
                            .pipelineName(request.getPipelineName())
                            .build();
                    executionStatus.put(executionId, failed);
                }
            }, "pipeline-ordering-" + executionId).start();

            return queued;

        } catch (Exception e) {
            logger.error("Unexpected error during pipeline job ordering", e);

            PipelineExecutionResponse errorResponse = PipelineExecutionResponse.builder()
                    .executionId(executionId)
                    .status("FAILED")
                    .message("Unexpected error: " + e.getMessage())
                    .pipelineName(request.getPipelineName())
                    .build();

            executionStatus.put(executionId, errorResponse);
            return errorResponse;
        }
    }

    /**
     * Create an execution plan by ordering jobs based on their dependencies.
     * Uses a simple topological sort to resolve dependencies.
     * 
     * @param jobs the list of jobs to order
     * @return the ordered list of jobs ready for execution
     */
    private List<JobExecutionRequest> createExecutionPlan(List<JobExecutionRequest> jobs) {
        logger.debug("Creating execution plan for {} jobs", jobs.size());

        List<JobExecutionRequest> orderedJobs = new ArrayList<>();
        List<JobExecutionRequest> remainingJobs = new ArrayList<>(jobs);

        // Simple dependency resolution: keep adding jobs that have no unmet
        // dependencies
        while (!remainingJobs.isEmpty()) {
            boolean progressMade = false;

            for (JobExecutionRequest job : new ArrayList<>(remainingJobs)) {
                if (canExecuteJob(job, orderedJobs)) {
                    orderedJobs.add(job);
                    remainingJobs.remove(job);
                    progressMade = true;
                    logger.debug("Added job '{}' to execution plan", job.getJobName());
                }
            }

            // If no progress was made, there might be a circular dependency
            if (!progressMade && !remainingJobs.isEmpty()) {
                logger.error("Circular dependency detected in jobs: {}",
                        remainingJobs.stream().map(JobExecutionRequest::getJobName).collect(Collectors.toList()));
                throw new IllegalStateException("Circular dependency detected in pipeline jobs: " +
                        remainingJobs.stream().map(JobExecutionRequest::getJobName).collect(Collectors.joining(", ")));
            }
        }

        logger.info("Execution plan created with {} jobs", orderedJobs.size());
        return orderedJobs;
    }

    /**
     * Check if a job can be executed based on its dependencies.
     * 
     * @param job           the job to check
     * @param completedJobs the list of already completed jobs
     * @return true if the job can be executed
     */
    private boolean canExecuteJob(JobExecutionRequest job, List<JobExecutionRequest> completedJobs) {
        if (job.getNeeds() == null || job.getNeeds().isEmpty()) {
            return true; // No dependencies
        }

        List<String> completedJobNames = completedJobs.stream()
                .map(JobExecutionRequest::getJobName)
                .collect(Collectors.toList());

        return completedJobNames.containsAll(job.getNeeds());
    }

    /**
     * Get the status of a pipeline execution.
     * 
     * @param executionId the execution ID
     * @return the execution status
     */
    public PipelineExecutionResponse getExecutionStatus(String executionId) {
        logger.debug("Retrieving status for execution: {}", executionId);

        PipelineExecutionResponse response = executionStatus.get(executionId);
        if (response == null) {
            return null;
        }

        // If jobs are being executed, update status based on job progress
        if ("READY_FOR_DOCKER".equals(response.getStatus()) || "EXECUTING".equals(response.getStatus())) {
            return updateExecutionStatusFromJobs(executionId, response);
        }

        return response;
    }

    /**
     * Submit jobs for execution via RabbitMQ.
     */
    private void submitJobsForExecution(String executionId, List<JobExecutionRequest> orderedJobs,
            String workingDirectory) {
        logger.info("Submitting {} jobs for execution via RabbitMQ from working directory: {}", 
                   orderedJobs.size(), workingDirectory);

        try {
            // Create git metadata (you might want to extract this from the request)
            RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
                "main", // Default branch
                "unknown", // Default commit
                PipelineExecutionRequest.RepositoryType.GITHUB,
                "https://github.com/example/repo" // Default URL
            );

            // Publish jobs to RabbitMQ
            List<String> jobIds = rabbitMQJobPublisher.publishJobs(
                executionId,
                executionStatus.get(executionId).getPipelineName(),
                1, // Default run number
                orderedJobs,
                workingDirectory,
                gitMetadata
            );

            // Store job IDs for this execution
            executionJobIds.put(executionId, jobIds);

            // Update status to EXECUTING
            PipelineExecutionResponse executing = PipelineExecutionResponse.builder()
                    .executionId(executionId)
                    .status("EXECUTING")
                    .message("Jobs are being executed via RabbitMQ")
                    .pipelineName(executionStatus.get(executionId).getPipelineName())
                    .totalJobs(orderedJobs.size())
                    .orderedJobs(orderedJobs)
                    .build();
            executionStatus.put(executionId, executing);

            logger.info("Successfully published {} jobs to RabbitMQ for execution: {}", 
                       jobIds.size(), executionId);

        } catch (Exception e) {
            logger.error("Failed to submit jobs for execution via RabbitMQ", e);
            PipelineExecutionResponse failed = PipelineExecutionResponse.builder()
                    .executionId(executionId)
                    .status("FAILED")
                    .message("Failed to submit jobs for execution via RabbitMQ: " + e.getMessage())
                    .pipelineName(executionStatus.get(executionId).getPipelineName())
                    .build();
            executionStatus.put(executionId, failed);
        }
    }

    /**
     * Update execution status based on individual job statuses from RabbitMQ.
     */
    private PipelineExecutionResponse updateExecutionStatusFromJobs(String executionId,
            PipelineExecutionResponse currentResponse) {
        List<String> jobIds = executionJobIds.get(executionId);
        if (jobIds == null || jobIds.isEmpty()) {
            return currentResponse;
        }

        int completedJobs = 0;
        int failedJobs = 0;
        int totalJobs = jobIds.size();

        // Get job statuses from RabbitMQ publisher
        Map<String, JobStatus.Status> jobStatusMap = rabbitMQJobPublisher.getJobStatuses(executionId);
        
        // Count completed and failed jobs
        for (Map.Entry<String, JobStatus.Status> entry : jobStatusMap.entrySet()) {
            String jobId = entry.getKey();
            JobStatus.Status status = entry.getValue();
            
            if (status != null) {
                // Create a JobStatus object for the job statuses map
                JobStatus jobStatus = new JobStatus(jobId, null, status, null);
                jobStatuses.put(jobId, jobStatus);

                if (JobStatus.Status.SUCCESS.equals(status)) {
                    completedJobs++;
                } else if (JobStatus.Status.FAILED.equals(status)) {
                    failedJobs++;
                }
            }
        }

        // Determine overall status
        String overallStatus;
        String message;

        if (failedJobs > 0) {
            overallStatus = "FAILED";
            message = String.format("Pipeline failed: %d/%d jobs failed", failedJobs, totalJobs);
        } else if (completedJobs == totalJobs) {
            overallStatus = "SUCCESS";
            message = String.format("Pipeline completed successfully: %d/%d jobs completed", completedJobs, totalJobs);
        } else {
            overallStatus = "EXECUTING";
            message = String.format("Pipeline executing: %d/%d jobs completed, %d running", completedJobs, totalJobs,
                    totalJobs - completedJobs - failedJobs);
        }

        // Update response with current status
        PipelineExecutionResponse updatedResponse = PipelineExecutionResponse.builder()
                .executionId(executionId)
                .status(overallStatus)
                .message(message)
                .pipelineName(currentResponse.getPipelineName())
                .totalJobs(totalJobs)
                .completedJobs(completedJobs)
                .failedJobs(failedJobs)
                .orderedJobs(currentResponse.getOrderedJobs())
                .build();

        executionStatus.put(executionId, updatedResponse);
        return updatedResponse;
    }
}
