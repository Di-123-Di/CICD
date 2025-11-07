package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse;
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
            // Returns a list of execution levels, where each level contains jobs that can run in parallel
            List<List<JobExecutionRequest>> executionLevels = createExecutionPlan(request.getJobs());

            int totalJobs = executionLevels.stream().mapToInt(List::size).sum();
            logger.info("Job ordering completed with {} jobs in {} execution levels (parallel execution enabled)", 
                       totalJobs, executionLevels.size());

            // Submit jobs for execution and start monitoring
            submitJobsForExecution(pipelineExecution.getId(), executionLevels, request.getWorkingDirectory(),
                    stageExecutions);

            // Flatten execution levels to a single list for backward compatibility in response
            List<JobExecutionRequest> allOrderedJobs = executionLevels.stream()
                    .flatMap(List::stream)
                    .collect(Collectors.toList());
            
            return PipelineExecutionResponse.builder()
                            .executionId(executionId)
                            .status("READY_FOR_DOCKER")
                            .message("Jobs ordered and ready for Docker execution with parallel execution enabled")
                            .pipelineName(request.getPipelineName())
                            .totalJobs(allOrderedJobs.size())
                            .orderedJobs(allOrderedJobs)
                            .runNumber(pipelineExecution.getRunNo())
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
     * Uses a topological sort to resolve dependencies and groups jobs into execution levels.
     * Each level contains jobs that can execute in parallel (no dependencies between them).
     * Jobs in a level can only execute after all jobs in previous levels have completed.
     * 
     * @param jobs the list of jobs to order
     * @return a list of execution levels, where each level is a list of jobs that can run in parallel
     */
    private List<List<JobExecutionRequest>> createExecutionPlan(List<JobExecutionRequest> jobs) {
        logger.debug("Creating parallel execution plan for {} jobs", jobs.size());

        List<List<JobExecutionRequest>> executionLevels = new ArrayList<>();
        List<JobExecutionRequest> remainingJobs = new ArrayList<>(jobs);
        Set<String> completedJobNames = new HashSet<>();

        // Build execution levels: each level contains jobs that have all their dependencies satisfied
        // Jobs within a level can execute in parallel
        while (!remainingJobs.isEmpty()) {
            List<JobExecutionRequest> currentLevel = new ArrayList<>();
            
            // Find all jobs that can execute at this level (all dependencies are satisfied)
            for (JobExecutionRequest job : new ArrayList<>(remainingJobs)) {
                if (canExecuteJob(job, completedJobNames)) {
                    currentLevel.add(job);
                    remainingJobs.remove(job);
                    logger.debug("Added job '{}' to execution level {}", job.getJobName(), executionLevels.size() + 1);
                }
            }

            // If no progress was made, there might be a circular dependency
            if (currentLevel.isEmpty() && !remainingJobs.isEmpty()) {
                logger.error("Circular dependency detected in jobs: {}",
                        remainingJobs.stream().map(JobExecutionRequest::getJobName).collect(Collectors.toList()));
                throw new IllegalStateException("Circular dependency detected in pipeline jobs: " +
                        remainingJobs.stream().map(JobExecutionRequest::getJobName).collect(Collectors.joining(", ")));
            }

            // Add the current level to execution plan
            if (!currentLevel.isEmpty()) {
                executionLevels.add(currentLevel);
                // Mark jobs in this level as completed for dependency resolution
                for (JobExecutionRequest job : currentLevel) {
                    completedJobNames.add(job.getJobName());
                }
                logger.debug("Created execution level {} with {} jobs that can run in parallel", 
                           executionLevels.size(), currentLevel.size());
            }
        }

        logger.info("Execution plan created with {} execution levels, enabling parallel execution", 
                   executionLevels.size());
        return executionLevels;
    }

    /**
     * Check if a job can be executed based on its dependencies.
     * 
     * @param job               the job to check
     * @param completedJobNames the set of completed job names (from previous execution levels)
     * @return true if the job can be executed (all dependencies are satisfied)
     */
    private boolean canExecuteJob(JobExecutionRequest job, Set<String> completedJobNames) {
        if (job.getNeeds() == null || job.getNeeds().isEmpty()) {
            return true; // No dependencies
        }

        // All required dependencies must be in the completed set
        return completedJobNames.containsAll(job.getNeeds());
    }

    /**
     * Get detailed status of a pipeline execution by pipeline name and run number.
     * Returns a hierarchical view with stages and jobs.
     * 
     * @param pipelineName the pipeline name
     * @param runNumber the run number
     * @return the detailed execution status, or null if not found
     */
    public DetailedPipelineStatusResponse getDetailedStatusByRunNumber(String pipelineName, Integer runNumber) {
        logger.debug("Retrieving detailed status for pipeline: {}, run number: {}", pipelineName, runNumber);

        try {
            if (pipelineName == null || pipelineName.trim().isEmpty()) {
                logger.warn("Pipeline name cannot be null or empty");
                return null;
            }
            if (runNumber == null || runNumber <= 0) {
                logger.warn("Invalid run number: {}", runNumber);
                return null;
            }

            Optional<PipelineExecution> pipelineExecutionOpt = executionTrackingService
                    .findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber);

            if (pipelineExecutionOpt.isEmpty()) {
                logger.debug("Pipeline execution not found for pipeline: {}, run number: {}", pipelineName, runNumber);
                return null;
            }

            PipelineExecution pipelineExecution = pipelineExecutionOpt.get();
            String executionId = pipelineExecution.getId().toString();

            // Get stage executions for this pipeline
            List<StageExecution> stageExecutions = executionTrackingService.getStageExecutions(pipelineExecution.getId());

            // Update stage statuses based on job completion
            updateStageStatusesBasedOnJobs(stageExecutions);

            // Build detailed response
            DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
            response.setPipelineName(pipelineExecution.getPipelineName());
            response.setRunNumber(pipelineExecution.getRunNo());
            response.setExecutionId(executionId);

            // Build stages with jobs
            List<DetailedPipelineStatusResponse.StageStatus> stageStatuses = new ArrayList<>();
            boolean hasFailed = false;
            boolean allCompleted = true;
            boolean hasRunning = false;

            for (StageExecution stageExecution : stageExecutions) {
                DetailedPipelineStatusResponse.StageStatus stageStatus = new DetailedPipelineStatusResponse.StageStatus();
                stageStatus.setStageName(stageExecution.getStageName());

                // Get job executions for this stage
                List<JobExecution> jobExecutions = executionTrackingService.getJobExecutions(stageExecution.getId());
                List<DetailedPipelineStatusResponse.JobStatus> jobStatuses = new ArrayList<>();

                int completedJobs = 0;
                int failedJobs = 0;
                int runningJobs = 0;
                int pendingJobs = 0;

                for (JobExecution jobExecution : jobExecutions) {
                    DetailedPipelineStatusResponse.JobStatus jobStatus = new DetailedPipelineStatusResponse.JobStatus();
                    jobStatus.setJobName(jobExecution.getJobName());

                    String jobStatusStr = convertExecutionStatusToString(jobExecution.getStatus());
                    jobStatus.setStatus(jobStatusStr);
                    jobStatuses.add(jobStatus);

                    // Count job statuses
                    if (ExecutionStatus.SUCCESS.equals(jobExecution.getStatus())) {
                        completedJobs++;
                    } else if (ExecutionStatus.FAILED.equals(jobExecution.getStatus())) {
                        failedJobs++;
                    } else if (ExecutionStatus.RUNNING.equals(jobExecution.getStatus())) {
                        runningJobs++;
                    } else {
                        pendingJobs++;
                    }
                }

                stageStatus.setJobs(jobStatuses);

                // Calculate stage status based on job statuses
                String stageStatusStr = calculateStageStatus(completedJobs, failedJobs, runningJobs, pendingJobs, jobExecutions.size());
                stageStatus.setStatus(stageStatusStr);
                stageStatuses.add(stageStatus);

                // Track overall pipeline status
                if ("Failed".equals(stageStatusStr)) {
                    hasFailed = true;
                    allCompleted = false;
                } else if ("Running".equals(stageStatusStr)) {
                    hasRunning = true;
                    allCompleted = false;
                } else if (!"Success".equals(stageStatusStr)) {
                    allCompleted = false;
                }
            }

            response.setStages(stageStatuses);

            // Set overall pipeline status
            String overallStatus;
            if (hasFailed) {
                overallStatus = "Failed";
            } else if (allCompleted) {
                overallStatus = "Success";
            } else if (hasRunning) {
                overallStatus = "Running";
            } else {
                overallStatus = "Pending";
            }
            response.setStatus(overallStatus);

            return response;

        } catch (Exception e) {
            logger.error("Error retrieving detailed execution status for pipeline: {}, run number: {}", pipelineName, runNumber, e);
            return null;
        }
    }

    /**
     * Calculate stage status based on job statuses.
     * Rules:
     * - Success: all jobs are Success
     * - Pending: all jobs are Pending
     * - Failed: at least one job is Failed
     * - Running: at least one job is Running and all others are Success or Pending
     * 
     * @param completedJobs number of completed jobs (Success)
     * @param failedJobs number of failed jobs (Failed)
     * @param runningJobs number of running jobs (Running)
     * @param pendingJobs number of pending jobs (Pending)
     * @param totalJobs total number of jobs
     * @return the calculated stage status
     */
    private String calculateStageStatus(int completedJobs, int failedJobs, int runningJobs, int pendingJobs, int totalJobs) {
        // Rule 1: Failed - at least one job is Failed
        if (failedJobs > 0) {
            return "Failed";
        }
        
        // Rule 2: Success - all jobs are Success
        if (completedJobs == totalJobs) {
            return "Success";
        }
        
        // Rule 3: Pending - all jobs are Pending
        if (pendingJobs == totalJobs) {
            return "Pending";
        }
        
        // Rule 4: Running - at least one job is Running and all others are Success or Pending
        if (runningJobs > 0 && (completedJobs + pendingJobs == totalJobs - runningJobs)) {
            return "Running";
        }
        
        // Fallback: if we have running jobs, return Running
        if (runningJobs > 0) {
            return "Running";
        }
        
        // Default: if we have a mix but no running jobs, return Pending
        return "Pending";
    }

    /**
     * Convert ExecutionStatus enum to string representation for status command output.
     * 
     * @param status the execution status
     * @return the string representation (Pending, Running, Success, Failed)
     */
    private String convertExecutionStatusToString(ExecutionStatus status) {
        if (status == null) {
            return "Pending";
        }
        switch (status) {
            case PENDING:
                return "Pending";
            case RUNNING:
                return "Running";
            case SUCCESS:
                return "Success";
            case FAILED:
                return "Failed";
            default:
                return "Pending";
        }
    }

    /**
     * Get pipeline runs by repository URL.
     * Returns the most recently completed run for each pipeline, or the currently running run if available.
     * 
     * @param gitRepo the git repository URL
     * @return list of detailed pipeline status responses
     */
    public List<DetailedPipelineStatusResponse> getPipelineRunsByRepository(String gitRepo) {
        logger.debug("Retrieving pipeline runs for repository: {}", gitRepo);

        try {
            if (gitRepo == null || gitRepo.trim().isEmpty()) {
                logger.warn("Repository URL cannot be null or empty");
                return new ArrayList<>();
            }

            // Get all pipeline executions for this repository
            List<PipelineExecution> executions = executionTrackingService.getPipelineExecutionsByGitRepo(gitRepo);

            if (executions.isEmpty()) {
                logger.debug("No pipeline executions found for repository: {}", gitRepo);
                return new ArrayList<>();
            }

            // Group executions by pipeline name and get the most recent run for each pipeline
            // If there's a running execution, prefer that; otherwise get the most recent completed one
            Map<String, PipelineExecution> latestExecutions = new java.util.HashMap<>();
            for (PipelineExecution execution : executions) {
                String pipelineName = execution.getPipelineName();
                PipelineExecution existing = latestExecutions.get(pipelineName);
                
                if (existing == null) {
                    latestExecutions.put(pipelineName, execution);
                } else {
                    // Prefer running executions, otherwise prefer higher run number
                    if (execution.getEndTime() == null) {
                        // This execution is still running
                        latestExecutions.put(pipelineName, execution);
                    } else if (existing.getEndTime() != null && execution.getRunNo() > existing.getRunNo()) {
                        // Both completed, prefer higher run number
                        latestExecutions.put(pipelineName, execution);
                    }
                }
            }

            // Convert to detailed status responses
            List<DetailedPipelineStatusResponse> responses = new ArrayList<>();
            for (PipelineExecution execution : latestExecutions.values()) {
                DetailedPipelineStatusResponse detailedStatus = getDetailedStatusByRunNumber(
                        execution.getPipelineName(), execution.getRunNo());
                if (detailedStatus != null) {
                    responses.add(detailedStatus);
                }
            }

            return responses;

        } catch (Exception e) {
            logger.error("Error retrieving pipeline runs for repository: {}", gitRepo, e);
            return new ArrayList<>();
        }
    }

    /**
     * Get the status of a pipeline execution by pipeline name and run number.
     * 
     * @param pipelineName the pipeline name
     * @param runNumber the run number
     * @return the execution status, or null if not found
     */
    public PipelineExecutionResponse getExecutionStatusByRunNumber(String pipelineName, Integer runNumber) {
        logger.debug("Retrieving status for pipeline: {}, run number: {}", pipelineName, runNumber);

        try {
            if (pipelineName == null || pipelineName.trim().isEmpty()) {
                logger.warn("Pipeline name cannot be null or empty");
                return null;
            }
            if (runNumber == null || runNumber <= 0) {
                logger.warn("Invalid run number: {}", runNumber);
                return null;
            }

            Optional<PipelineExecution> pipelineExecutionOpt = executionTrackingService
                    .findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber);

            if (pipelineExecutionOpt.isEmpty()) {
                logger.debug("Pipeline execution not found for pipeline: {}, run number: {}", pipelineName, runNumber);
                return null;
            }

            PipelineExecution pipelineExecution = pipelineExecutionOpt.get();
            String executionId = pipelineExecution.getId().toString();

            // Get stage executions for this pipeline
            List<StageExecution> stageExecutions = executionTrackingService.getStageExecutions(pipelineExecution.getId());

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
                    executionTrackingService.updatePipelineExecution(pipelineExecution.getId(), pipelineStatus,
                            TimeUtil.now());
                    logger.info("Pipeline {} run {} marked as {}: {}/{} stages completed",
                            pipelineName, runNumber, pipelineStatus, completedStages, totalStages);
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
                    .runNumber(pipelineExecution.getRunNo())
                    .build();

        } catch (Exception e) {
            logger.error("Error retrieving execution status for pipeline: {}, run number: {}", pipelineName, runNumber, e);
            return null;
        }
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
                    .runNumber(pipelineExecution.getRunNo())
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
     * Jobs are submitted level by level, with all jobs in a level submitted simultaneously
     * to enable parallel execution.
     * 
     * @param pipelineExecutionId the pipeline execution ID
     * @param executionLevels the list of execution levels (each level contains jobs that can run in parallel)
     * @param workingDirectory the working directory for job execution
     * @param stageExecutions the list of stage executions
     */
    private void submitJobsForExecution(Long pipelineExecutionId, List<List<JobExecutionRequest>> executionLevels,
            String workingDirectory, List<StageExecution> stageExecutions) {
        int totalJobs = executionLevels.stream().mapToInt(List::size).sum();
        logger.info("Submitting {} jobs in {} levels for execution via RabbitMQ from working directory: {}", 
                   totalJobs, executionLevels.size(), workingDirectory);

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
            
            // Process execution levels sequentially, but submit all jobs within a level in parallel
            // This enables parallel execution of independent jobs while respecting dependencies
            List<String> allDatabaseJobIds = new ArrayList<>();
            List<JobExecutionRequest> allJobs = new ArrayList<>();
            
            // Process each execution level
            for (int levelIndex = 0; levelIndex < executionLevels.size(); levelIndex++) {
                List<JobExecutionRequest> levelJobs = executionLevels.get(levelIndex);
                logger.info("Processing execution level {} with {} jobs that can run in parallel", 
                           levelIndex + 1, levelJobs.size());
                
                // Create job executions in database for all jobs in this level
                List<String> levelJobIds = new ArrayList<>();
                for (JobExecutionRequest job : levelJobs) {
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
                        levelJobIds.add(jobId);
                        allDatabaseJobIds.add(jobId);
                        allJobs.add(job);
                        logger.debug("Created job execution in database: {} for job: {} with jobId: {}", 
                                   jobExecution.getId(), job.getJobName(), jobId);
                    } else {
                        logger.error("Failed to create job execution for job: {} in stage: {}", 
                                   job.getJobName(), job.getStage());
                    }
                }
                
                // Publish all jobs in this level to RabbitMQ simultaneously
                // This enables parallel execution since RabbitMQ can process multiple messages concurrently
                if (!levelJobIds.isEmpty()) {
                    try {
                        List<String> publishedJobIds = rabbitMQJobPublisher.publishJobsWithIds(
                            pipelineExecutionId.toString(),
                            pipelineExecution.getPipelineName(),
                            1, // Default run number
                            levelJobs,
                            levelJobIds,
                            workingDirectory,
                            gitMetadata
                        );
                        
                        logger.info("Published {} jobs from execution level {} to RabbitMQ for parallel execution", 
                                   publishedJobIds.size(), levelIndex + 1);
                        
                        // Mark any jobs that failed to publish as FAILED in database
                        if (publishedJobIds.size() < levelJobIds.size()) {
                            Set<String> publishedSet = new HashSet<>(publishedJobIds);
                            for (String jobId : levelJobIds) {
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
                        logger.error("Failed to publish jobs from execution level {} to RabbitMQ", levelIndex + 1, e);
                        
                        // Mark all jobs in this level as FAILED if publishing failed
                        for (String jobId : levelJobIds) {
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
                }
            }

            // Store all job IDs for this execution
            try {
                executionJobIds.put(pipelineExecutionId, allDatabaseJobIds);
                logger.info("Successfully published {} jobs across {} execution levels to RabbitMQ for execution: {}", 
                           allDatabaseJobIds.size(), executionLevels.size(), pipelineExecutionId);
            } catch (Exception e) {
                logger.error("Failed to store job IDs for execution: {}", pipelineExecutionId, e);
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
