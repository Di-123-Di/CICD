package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.stream.Collectors;

/**
 * Service for pipeline job ordering and Docker integration.
 * Handles job ordering, dependency resolution, and prepares jobs for Docker execution.
 * Does NOT handle parsing, validation, or actual execution - that's done by CLI and Docker respectively.
 */
@Service
public class PipelineExecutionService {

    private static final Logger logger = LoggerFactory.getLogger(PipelineExecutionService.class);
    
    // In-memory storage for execution status (in production, this would be a database)
    private final Map<String, PipelineExecutionResponse> executionStatus = new ConcurrentHashMap<>();

    public PipelineExecutionService() {
        // No dependencies needed - only handles job ordering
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
        
        // Simple dependency resolution: keep adding jobs that have no unmet dependencies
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
                logger.warn("Circular dependency detected, adding remaining jobs in original order");
                orderedJobs.addAll(remainingJobs);
                break;
            }
        }
        
        logger.info("Execution plan created with {} jobs", orderedJobs.size());
        return orderedJobs;
    }

    /**
     * Check if a job can be executed based on its dependencies.
     * 
     * @param job the job to check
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
        return executionStatus.get(executionId);
    }
}
