package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.service.ExecutionTrackingService;
import com.company.cicd.common.service.JobStatusUpdateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import com.company.cicd.common.util.TimeUtil;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.Optional;

/**
 * Service for pipeline job ordering and Docker integration.
 * Handles job ordering, dependency resolution, and prepares jobs for Docker
 * execution.
 * Does NOT handle parsing, validation, or actual execution - that's done by CLI
 * and Docker respectively.
 */
@Service
public class PipelineExecutionService implements JobStatusUpdateService {

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private static final Logger logger = LoggerFactory.getLogger(PipelineExecutionService.class);

    // Track job IDs for each execution (maps database execution ID to job IDs)
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final Map<Long, List<String>> executionJobIds = new ConcurrentHashMap<>();
    
    // Map job IDs to JobExecution database IDs for status updates
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final Map<String, Long> jobIdToJobExecutionId = new ConcurrentHashMap<>();

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final RabbitMQJobPublisher rabbitMQJobPublisher;
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final JobExecutorServiceClient jobExecutorClient;
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final ExecutionTrackingService executionTrackingService;

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public PipelineExecutionService(RabbitMQJobPublisher rabbitMQJobPublisher,
            JobExecutorServiceClient jobExecutorClient,
            ExecutionTrackingService executionTrackingService) {
        // Store references to Spring-managed service beans
        // These are effectively immutable in the Spring context and managed by the framework
        this.rabbitMQJobPublisher = rabbitMQJobPublisher;
        this.jobExecutorClient = jobExecutorClient;
        this.executionTrackingService = executionTrackingService;
    }

    /**
     * Order pipeline jobs based on dependencies and prepare for Docker execution.
     * 
     * @param request the pipeline execution request with pre-validated job data
     * @return the execution response with ordered jobs ready for Docker
     */
    public PipelineExecutionResponse executePipeline(PipelineExecutionRequest request) {
        logger.info("Starting pipeline job ordering for: {}", request.getPipelineName());

        try {
            // Validate that we have jobs to execute
            if (request.getJobs() == null || request.getJobs().isEmpty()) {
                String errorMessage = "No jobs provided for execution";
                logger.error("Pipeline job ordering failed: {}", errorMessage);

                return PipelineExecutionResponse.builder()
                        .executionId(null)
                        .status("FAILED")
                        .message(errorMessage)
                        .pipelineName(request.getPipelineName())
                        .totalJobs(0)
                        .build();
            }

            // Create pipeline execution in database
            PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                    request.getPipelineName(),
                    request.getGitHash(),
                    request.getGitBranch(),
                    request.getGitRepo());

            String executionId = pipelineExecution.getId().toString();
            logger.info("Created pipeline execution with ID: {}", executionId);

            // Update pipeline status to RUNNING after creation
            try {
                executionTrackingService.updatePipelineExecution(pipelineExecution.getId(), 
                        ExecutionStatus.RUNNING, null);
                logger.info("Updated pipeline execution {} status to RUNNING", executionId);
            } catch (Exception e) {
                logger.error("Failed to update pipeline status to RUNNING", e);
            }

            // Group jobs by stage and create stage executions
            Map<String, List<JobExecutionRequest>> jobsByStage = request.getJobs().stream()
                    .collect(Collectors.groupingBy(JobExecutionRequest::getStage));

            List<StageExecution> stageExecutions = new ArrayList<>();
            for (Map.Entry<String, List<JobExecutionRequest>> entry : jobsByStage.entrySet()) {
                String stageName = entry.getKey();
                List<JobExecutionRequest> stageJobs = entry.getValue();
                
                logger.debug("Creating stage execution for stage: {} with {} jobs", stageName, stageJobs.size());

                // Create stage execution
                StageExecution stageExecution = executionTrackingService.createStageExecution(
                        pipelineExecution.getId(), stageName);
                stageExecutions.add(stageExecution);

                // Job executions will be created in submitJobsForExecution method
            }

            // Create execution plan by ordering jobs based on dependencies
            List<JobExecutionRequest> orderedJobs = createExecutionPlan(request.getJobs());

            logger.info("Job ordering completed with {} jobs in dependency order", orderedJobs.size());

            // Submit jobs for execution and start monitoring
            submitJobsForExecution(pipelineExecution.getId(), orderedJobs, request.getWorkingDirectory(),
                    stageExecutions);

            return PipelineExecutionResponse.builder()
                            .executionId(executionId)
                            .status("READY_FOR_DOCKER")
                            .message("Jobs ordered and ready for Docker execution")
                            .pipelineName(request.getPipelineName())
                            .totalJobs(orderedJobs.size())
                            .orderedJobs(orderedJobs)
                            .build();

        } catch (Exception e) {
            logger.error("Unexpected error during pipeline job ordering", e);

            return PipelineExecutionResponse.builder()
                    .executionId(null)
                    .status("FAILED")
                    .message("Unexpected error: " + e.getMessage())
                    .pipelineName(request.getPipelineName())
                    .build();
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

        try {
            Long pipelineExecutionId = Long.parseLong(executionId);
            Optional<PipelineExecution> pipelineExecutionOpt = executionTrackingService
                    .findPipelineExecutionById(pipelineExecutionId);

            if (pipelineExecutionOpt.isEmpty()) {
                return null;
            }

            PipelineExecution pipelineExecution = pipelineExecutionOpt.get();

            // Get stage executions for this pipeline
            List<StageExecution> stageExecutions = executionTrackingService.getStageExecutions(pipelineExecutionId);

            // Update stage statuses based on job completion
            updateStageStatusesBasedOnJobs(stageExecutions);

            // Calculate overall status based on stage executions
            int totalStages = stageExecutions.size();
            int completedStages = 0;
            int failedStages = 0;

            for (StageExecution stageExecution : stageExecutions) {
                if (ExecutionStatus.SUCCESS.equals(stageExecution.getStatus())) {
                    completedStages++;
                } else if (ExecutionStatus.FAILED.equals(stageExecution.getStatus())) {
                    failedStages++;
                }
            }

            // Update pipeline status if all stages are completed
            if (completedStages == totalStages || failedStages > 0) {
                ExecutionStatus pipelineStatus;
                if (failedStages > 0) {
                    pipelineStatus = ExecutionStatus.FAILED;
                } else {
                    pipelineStatus = ExecutionStatus.SUCCESS;
                }
                try {
                    executionTrackingService.updatePipelineExecution(pipelineExecutionId, pipelineStatus,
                            TimeUtil.now());
                    logger.info("Pipeline {} marked as {}: {}/{} stages completed",
                            pipelineExecution.getPipelineName(), pipelineStatus, completedStages, totalStages);
                } catch (Exception e) {
                    logger.error("Failed to update pipeline status", e);
                }
            }

            // Determine overall status
            String overallStatus;
            String message;

            if (failedStages > 0) {
                overallStatus = "FAILED";
                message = String.format("Pipeline failed: %d/%d stages failed", failedStages, totalStages);
            } else if (completedStages == totalStages) {
                overallStatus = "SUCCESS";
                message = String.format("Pipeline completed successfully: %d/%d stages completed", completedStages,
                        totalStages);
            } else {
                overallStatus = "RUNNING";
                message = String.format("Pipeline executing: %d/%d stages completed, %d running",
                        completedStages, totalStages, totalStages - completedStages - failedStages);
            }

            return PipelineExecutionResponse.builder()
                    .executionId(executionId)
                    .status(overallStatus)
                    .message(message)
                    .pipelineName(pipelineExecution.getPipelineName())
                    .totalJobs(totalStages) // Using stages as job count for now
                    .completedJobs(completedStages)
                    .failedJobs(failedStages)
                    .build();

        } catch (NumberFormatException e) {
            logger.warn("Invalid execution ID format: {}", executionId);
            return null;
        } catch (Exception e) {
            logger.error("Error retrieving execution status for ID: {}", executionId, e);
            return null;
        }
    }

    /**
     * Submit jobs for execution via RabbitMQ and database tracking.
     */
    private void submitJobsForExecution(Long pipelineExecutionId, List<JobExecutionRequest> orderedJobs,
            String workingDirectory, List<StageExecution> stageExecutions) {
        logger.info("Submitting {} jobs for execution via RabbitMQ from working directory: {}", 
                   orderedJobs.size(), workingDirectory);

        try {
            // Get pipeline execution to access pipeline name
            Optional<PipelineExecution> pipelineExecutionOpt = executionTrackingService.findPipelineExecutionById(pipelineExecutionId);
            if (pipelineExecutionOpt.isEmpty()) {
                logger.error("Pipeline execution not found for ID: {}", pipelineExecutionId);
                return;
            }
            
            PipelineExecution pipelineExecution = pipelineExecutionOpt.get();
            
            // Create a map of stage name to stage execution for quick lookup
            // Handle duplicate stage names by keeping the first occurrence
            Map<String, StageExecution> stageMap = stageExecutions.stream()
                    .collect(Collectors.toMap(
                        StageExecution::getStageName, 
                        stage -> stage,
                        (existing, replacement) -> existing // Keep first occurrence for duplicates
                    ));

            // Create git metadata (you might want to extract this from the request)
            RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
                "main", // Default branch
                "unknown", // Default commit
                PipelineExecutionRequest.RepositoryType.GITHUB,
                "https://github.com/example/repo" // Default URL
            );

            // Clear any previous failure tracking for this pipeline
            rabbitMQJobPublisher.clearPipelineFailureTracking(pipelineExecution.getPipelineName());
            
            // Create job executions in database first, then publish to RabbitMQ
            // This ensures consistent job IDs between database and RabbitMQ
            List<String> databaseJobIds = new ArrayList<>();
            
            for (int i = 0; i < orderedJobs.size(); i++) {
                JobExecutionRequest job = orderedJobs.get(i);
                
                // Find the corresponding stage execution
                StageExecution stageExecution = stageMap.get(job.getStage());
                if (stageExecution == null) {
                    logger.warn("No stage execution found for stage: {}", job.getStage());
                    continue;
                }

                // Generate job ID first
                String jobId = java.util.UUID.randomUUID().toString();
                logger.debug("Generated jobId: {} for job: {} in stage: {}", 
                           jobId, job.getJobName(), job.getStage());

                // Create job execution in database with the jobId
                JobExecution jobExecution = executionTrackingService.createJobExecution(
                        stageExecution.getId(), jobId, job.getJobName());

                // Check if job execution was created successfully
                if (jobExecution != null) {
                    // Map jobId to jobExecutionId for status updates
                    jobIdToJobExecutionId.put(jobId, jobExecution.getId());
                    databaseJobIds.add(jobId);
                    logger.debug("Created job execution in database: {} for job: {} with jobId: {}", 
                               jobExecution.getId(), job.getJobName(), jobId);
                } else {
                    logger.error("Failed to create job execution for job: {} in stage: {}", 
                               job.getJobName(), job.getStage());
                }
            }

            // Now publish jobs to RabbitMQ with the same job IDs
            try {
                List<String> publishedJobIds = rabbitMQJobPublisher.publishJobsWithIds(
                    pipelineExecutionId.toString(),
                    pipelineExecution.getPipelineName(),
                    1, // Default run number
                    orderedJobs,
                    databaseJobIds,
                    workingDirectory,
                    gitMetadata
                );
                
                // Store job IDs for this execution
                executionJobIds.put(pipelineExecutionId, publishedJobIds);
                
                logger.info("Successfully published {} jobs to RabbitMQ for execution: {}", 
                           publishedJobIds.size(), pipelineExecutionId);
                
                // Mark any jobs that failed to publish as FAILED in database
                if (publishedJobIds.size() < databaseJobIds.size()) {
                    Set<String> publishedSet = new HashSet<>(publishedJobIds);
                    for (String jobId : databaseJobIds) {
                        if (!publishedSet.contains(jobId)) {
                            logger.warn("Job {} was not successfully published to RabbitMQ, marking as FAILED", jobId);
                            try {
                                Long jobExecutionId = jobIdToJobExecutionId.get(jobId);
                                if (jobExecutionId != null) {
                                    executionTrackingService.updateJobExecution(jobExecutionId, 
                                            ExecutionStatus.FAILED, TimeUtil.now());
                                    logger.info("Marked unpublished job {} as FAILED in database", jobId);
                                }
                            } catch (Exception updateException) {
                                logger.error("Failed to mark unpublished job {} as FAILED", jobId, updateException);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.error("Failed to publish jobs to RabbitMQ for execution: {}", pipelineExecutionId, e);
                
                // Mark all database jobs as FAILED if publishing completely failed
                logger.warn("Publishing failed completely, marking all {} jobs as FAILED", databaseJobIds.size());
                for (String jobId : databaseJobIds) {
                    try {
                        Long jobExecutionId = jobIdToJobExecutionId.get(jobId);
                        if (jobExecutionId != null) {
                            executionTrackingService.updateJobExecution(jobExecutionId, 
                                    ExecutionStatus.FAILED, TimeUtil.now());
                        }
                    } catch (Exception updateException) {
                        logger.error("Failed to mark job {} as FAILED after publishing failure", jobId, updateException);
                    }
                }
            }

        } catch (Exception e) {
            logger.error("Failed to submit jobs for execution via RabbitMQ", e);
            // Update pipeline execution status to FAILED
            try {
                executionTrackingService.updatePipelineExecution(pipelineExecutionId, ExecutionStatus.FAILED,
                        TimeUtil.now());
            } catch (Exception updateException) {
                logger.error("Failed to update pipeline execution status to FAILED", updateException);
            }
        }
    }

    /**
     * Update job execution status from job executor service.
     * This method will be called by the job executor service to update job status.
     * 
     * @param jobId   the job ID from job executor service
     * @param status  the new job status
     * @param endTime the end time (null for current time)
     */
    public void updateJobStatus(String jobId, ExecutionStatus status, LocalDateTime endTime) {
        logger.debug("Updating job status for job ID: {} to status: {}", jobId, status);

        try {
            // Find the job execution by job ID using our mapping
            Long jobExecutionId = jobIdToJobExecutionId.get(jobId);
            
            if (jobExecutionId == null) {
                // Try to find by jobId in database as fallback
                Optional<JobExecution> jobExecutionOpt = executionTrackingService.findJobExecutionByJobId(jobId);
                if (jobExecutionOpt.isPresent()) {
                    jobExecutionId = jobExecutionOpt.get().getId();
                    // Cache the mapping for future use
                    jobIdToJobExecutionId.put(jobId, jobExecutionId);
                } else {
                    logger.warn("Job execution not found for job ID: {}", jobId);
                    return;
                }
            }

            // Update the job execution status in the database
            executionTrackingService.updateJobExecution(jobExecutionId, status, endTime);
            logger.info("Job status updated for job ID: {} to status: {} in database", jobId, status);
            
            // Trigger stage status update if job is completed
            if (ExecutionStatus.SUCCESS.equals(status) || ExecutionStatus.FAILED.equals(status)) {
                updateStageStatusAfterJobCompletion(jobExecutionId);
            }

        } catch (Exception e) {
            logger.error("Failed to update job status for job ID: {}", jobId, e);
        }
    }

    /**
     * Update stage status after a job completion.
     * This method is called immediately after a job status is updated.
     * 
     * @param jobExecutionId the job execution ID that was just updated
     */
    private void updateStageStatusAfterJobCompletion(Long jobExecutionId) {
        try {
            // Get the job execution to find its stage
            Optional<JobExecution> jobExecutionOpt = executionTrackingService.findJobExecutionById(jobExecutionId);
            if (jobExecutionOpt.isEmpty()) {
                logger.warn("Job execution not found for ID: {}", jobExecutionId);
                return;
            }

            JobExecution jobExecution = jobExecutionOpt.get();
            StageExecution stageExecution = jobExecution.getStageExecution();
            
            // Get all job executions for this stage
            List<JobExecution> jobExecutions = executionTrackingService.getJobExecutions(stageExecution.getId());
            
            // Check if all jobs in the stage are completed
            boolean allJobsCompleted = true;
            boolean anyJobFailed = false;
            
            for (JobExecution job : jobExecutions) {
                boolean isPendingOrRunning = ExecutionStatus.PENDING.equals(job.getStatus()) || 
                                           ExecutionStatus.RUNNING.equals(job.getStatus());
                if (isPendingOrRunning) {
                    allJobsCompleted = false;
                    break;
                } else if (ExecutionStatus.FAILED.equals(job.getStatus())) {
                    anyJobFailed = true;
                }
            }
            
            // Update stage status if all jobs are completed
            if (allJobsCompleted) {
                ExecutionStatus newStageStatus;
                if (anyJobFailed) {
                    newStageStatus = ExecutionStatus.FAILED;
                } else {
                    newStageStatus = ExecutionStatus.SUCCESS;
                }
                LocalDateTime endTime = TimeUtil.now();
                
                executionTrackingService.updateStageExecution(stageExecution.getId(), newStageStatus, endTime);
                logger.info("Stage {} marked as {} after job completion", stageExecution.getStageName(), newStageStatus);
                
                // Trigger pipeline status update
                updatePipelineStatusAfterStageCompletion(stageExecution.getPipelineExecution().getId());
            }
            
        } catch (Exception e) {
            logger.error("Failed to update stage status after job completion for job ID: {}", jobExecutionId, e);
        }
    }

    /**
     * Update stage execution status based on job completions.
     * This method will be called when all jobs in a stage are completed.
     * 
     * @param stageExecutionId the stage execution ID
     * @param status           the new stage status
     * @param endTime          the end time (null for current time)
     */
    public void updateStageStatus(Long stageExecutionId, ExecutionStatus status, LocalDateTime endTime) {
        logger.debug("Updating stage status for stage execution ID: {} to status: {}", stageExecutionId, status);

        try {
            executionTrackingService.updateStageExecution(stageExecutionId, status, endTime);
            logger.info("Stage status updated for stage execution ID: {} to status: {}", stageExecutionId, status);

        } catch (Exception e) {
            logger.error("Failed to update stage status for stage execution ID: {}", stageExecutionId, e);
        }
    }

    /**
     * Update pipeline status after a stage completion.
     * This method is called immediately after a stage status is updated.
     * 
     * @param pipelineExecutionId the pipeline execution ID
     */
    private void updatePipelineStatusAfterStageCompletion(Long pipelineExecutionId) {
        try {
            // Get all stage executions for this pipeline
            List<StageExecution> stageExecutions = executionTrackingService.getStageExecutions(pipelineExecutionId);
            
            // Check if all stages are completed
            boolean allStagesCompleted = true;
            boolean anyStageFailed = false;
            
            for (StageExecution stage : stageExecutions) {
                boolean isPendingOrRunning = ExecutionStatus.PENDING.equals(stage.getStatus()) || 
                                           ExecutionStatus.RUNNING.equals(stage.getStatus());
                if (isPendingOrRunning) {
                    allStagesCompleted = false;
                    break;
                } else if (ExecutionStatus.FAILED.equals(stage.getStatus())) {
                    anyStageFailed = true;
                }
            }
            
            // Update pipeline status if all stages are completed
            if (allStagesCompleted) {
                ExecutionStatus newPipelineStatus;
                if (anyStageFailed) {
                    newPipelineStatus = ExecutionStatus.FAILED;
                } else {
                    newPipelineStatus = ExecutionStatus.SUCCESS;
                }
                LocalDateTime endTime = TimeUtil.now();
                
                executionTrackingService.updatePipelineExecution(pipelineExecutionId, newPipelineStatus, endTime);
                logger.info("Pipeline {} marked as {} after stage completion", 
                           stageExecutions.get(0).getPipelineName(), newPipelineStatus);
            }
            
        } catch (Exception e) {
            logger.error("Failed to update pipeline status after stage completion for pipeline ID: {}", 
                        pipelineExecutionId, e);
        }
    }

    /**
     * Update pipeline execution status based on stage completions.
     * This method will be called when all stages in a pipeline are completed.
     * 
     * @param pipelineExecutionId the pipeline execution ID
     * @param status              the new pipeline status
     * @param endTime             the end time (null for current time)
     */
    public void updatePipelineStatus(Long pipelineExecutionId, ExecutionStatus status, LocalDateTime endTime) {
        logger.debug("Updating pipeline status for pipeline execution ID: {} to status: {}", pipelineExecutionId,
                status);

        try {
            executionTrackingService.updatePipelineExecution(pipelineExecutionId, status, endTime);
            logger.info("Pipeline status updated for pipeline execution ID: {} to status: {}", pipelineExecutionId,
                    status);

        } catch (Exception e) {
            logger.error("Failed to update pipeline status for pipeline execution ID: {}", pipelineExecutionId, e);
        }
    }

    /**
     * Update stage statuses based on job completion status.
     * This method checks all jobs within each stage and updates the stage status
     * accordingly.
     * 
     * @param stageExecutions the list of stage executions to update
     */
    private void updateStageStatusesBasedOnJobs(List<StageExecution> stageExecutions) {
        for (StageExecution stageExecution : stageExecutions) {
            try {
                // Get all job executions for this stage
                List<JobExecution> jobExecutions = executionTrackingService.getJobExecutions(stageExecution.getId());

                if (jobExecutions.isEmpty()) {
                    logger.warn("No job executions found for stage: {}", stageExecution.getStageName());
                    continue;
                }

                // Check job statuses
                boolean allJobsCompleted = true;
                boolean anyJobFailed = false;
                int completedJobs = 0;
                int failedJobs = 0;

                for (JobExecution jobExecution : jobExecutions) {
                    if (ExecutionStatus.SUCCESS.equals(jobExecution.getStatus())) {
                        completedJobs++;
                    } else if (ExecutionStatus.FAILED.equals(jobExecution.getStatus())) {
                        failedJobs++;
                        anyJobFailed = true;
                    } else {
                        allJobsCompleted = false;
                    }
                }

                // Determine new stage status based on current job statuses
                ExecutionStatus newStageStatus = stageExecution.getStatus();
                LocalDateTime endTime = null;

                if (anyJobFailed) {
                    // Only update to FAILED if not already in a terminal state with correct status
                    if (!ExecutionStatus.FAILED.equals(stageExecution.getStatus())) {
                        newStageStatus = ExecutionStatus.FAILED;
                        endTime = TimeUtil.now();
                        logger.info("Stage {} marked as FAILED due to job failures: {}/{} jobs failed",
                                stageExecution.getStageName(), failedJobs, jobExecutions.size());
                    }
                } else if (allJobsCompleted) {
                    // Update to SUCCESS if all jobs completed successfully
                    if (!ExecutionStatus.SUCCESS.equals(stageExecution.getStatus())) {
                        newStageStatus = ExecutionStatus.SUCCESS;
                        endTime = TimeUtil.now();
                        logger.info("Stage {} marked as SUCCESS: {}/{} jobs completed",
                                stageExecution.getStageName(), completedJobs, jobExecutions.size());
                    }
                } else {
                    // Some jobs are still running or pending
                    newStageStatus = ExecutionStatus.RUNNING;
                    logger.debug("Stage {} still RUNNING: {}/{} jobs completed, {} pending/running",
                            stageExecution.getStageName(), completedJobs, jobExecutions.size(),
                            jobExecutions.size() - completedJobs - failedJobs);
                }

                // Update stage status if it changed
                if (!newStageStatus.equals(stageExecution.getStatus())) {
                    executionTrackingService.updateStageExecution(stageExecution.getId(), newStageStatus, endTime);
                    stageExecution.setStatus(newStageStatus);
                    stageExecution.setEndTime(endTime);
                }

            } catch (Exception e) {
                logger.error("Failed to update stage status for stage: {}", stageExecution.getStageName(), e);
            }
        }
    }

    // Implementation of JobStatusUpdateService interface
    
    /**
     * Update job execution status using string status.
     * This method implements the JobStatusUpdateService interface.
     * 
     * @param jobId the job ID
     * @param status the status as string (SUCCESS, FAILED, RUNNING, PENDING)
     * @param endTime the end time
     */
    @Override
    public void updateJobStatus(String jobId, String status, LocalDateTime endTime) {
        try {
            ExecutionStatus executionStatus = ExecutionStatus.valueOf(status.toUpperCase());
            updateJobStatus(jobId, executionStatus, endTime);
        } catch (IllegalArgumentException e) {
            logger.error("Invalid status string: {}", status, e);
        }
    }

}
