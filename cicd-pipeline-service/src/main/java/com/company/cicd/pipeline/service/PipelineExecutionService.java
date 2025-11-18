package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse;
import com.company.cicd.pipeline.dto.JobStatus;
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
import java.util.LinkedHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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

    // Timeout and polling constants
    private static final int MAX_WAIT_TIME_SECONDS = 3600; // 1 hour
    private static final int STAGE_POLL_INTERVAL_SECONDS = 5;
    private static final int LEVEL_POLL_INTERVAL_SECONDS = 2;
    private static final int MILLISECONDS_PER_SECOND = 1000;
    private static final int GIT_SUFFIX_LENGTH = 4; // ".git" length

    // Track job IDs for each execution (maps database execution ID to job IDs)
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final Map<Long, List<String>> executionJobIds = new ConcurrentHashMap<>();
    
    // Map job IDs to JobExecution database IDs for status updates
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final Map<String, Long> jobIdToJobExecutionId = new ConcurrentHashMap<>();
    
    // Executor service for asynchronous stage completion monitoring
    private static final java.util.concurrent.atomic.AtomicLong threadCounter = new java.util.concurrent.atomic.AtomicLong(0);
    private final ExecutorService stageMonitorExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r);
        t.setDaemon(true);
        t.setName("stage-monitor-" + threadCounter.incrementAndGet());
        return t;
    });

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

            if (pipelineExecution == null) {
                logger.error("Failed to create pipeline execution");
                return PipelineExecutionResponse.builder()
                        .executionId(null)
                        .status("FAILED")
                        .message("Failed to create pipeline execution")
                        .pipelineName(request.getPipelineName())
                        .build();
            }

            String executionId = pipelineExecution.getId().toString();
            logger.info("Created pipeline execution with ID: {}", executionId);

            // Update pipeline status to RUNNING after creation
            try {
                executionTrackingService.updatePipelineExecution(pipelineExecution.getId(), 
                        ExecutionStatus.RUNNING, null);
                logger.info("Updated pipeline execution {} status to RUNNING", executionId);
            } catch (RuntimeException e) {
                // For status update operations, catch RuntimeException and log
                // This allows the pipeline to continue even if status update fails
                logger.error("Failed to update pipeline status to RUNNING", e);
            } catch (Exception e) {
                logger.error("Failed to update pipeline status to RUNNING", e);
            }

            // Group jobs by stage
            Map<String, List<JobExecutionRequest>> jobsByStage = request.getJobs().stream()
                    .collect(Collectors.groupingBy(JobExecutionRequest::getStage));

            // Create stage executions in the order specified in YAML (request.getStages())
            // This ensures stages are created in the correct order, which is important for sequential execution
            List<StageExecution> stageExecutions = new ArrayList<>();
            List<String> stagesOrder = request.getStages();
            if (stagesOrder != null && !stagesOrder.isEmpty()) {
                // Create stage executions in YAML-defined order
                for (String stageName : stagesOrder) {
                    List<JobExecutionRequest> stageJobs = jobsByStage.get(stageName);
                    if (stageJobs == null || stageJobs.isEmpty()) {
                        logger.debug("No jobs found for stage: {}, skipping stage execution creation", stageName);
                        continue;
                    }
                    
                    logger.debug("Creating stage execution for stage: {} with {} jobs", stageName, stageJobs.size());

                    // Create stage execution
                    StageExecution stageExecution = executionTrackingService.createStageExecution(
                            pipelineExecution.getId(), stageName);
                    stageExecutions.add(stageExecution);

                    // Job executions will be created in submitJobsForExecution method
                }
            } else {
                // Fallback: create stage executions in the order they appear in jobsByStage
                // (This should not happen if YAML parsing is correct, but provides a fallback)
                logger.warn("No stage order provided in request, creating stage executions in arbitrary order");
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
            }

            // Create execution plan by ordering jobs based on dependencies and stage order
            // Stages execute sequentially, jobs within a stage can execute in parallel if dependencies allow
            // Returns a list of execution levels, where each level contains jobs that can run in parallel
            List<List<JobExecutionRequest>> executionLevels = createExecutionPlan(request.getJobs(), request.getStages());

            int totalJobs = executionLevels.stream().mapToInt(List::size).sum();
            logger.info("Job ordering completed with {} jobs in {} execution levels (parallel execution enabled)", 
                       totalJobs, executionLevels.size());

            // Submit jobs for execution and start monitoring
            submitJobsForExecution(pipelineExecution.getId(), executionLevels, request.getWorkingDirectory(),
                    stageExecutions, request.getStages());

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

        } catch (RuntimeException e) {
            // For executePipeline, catch RuntimeException and return error response
            // This allows the caller to handle the error gracefully
            logger.error("Unexpected error during pipeline job ordering", e);

            return PipelineExecutionResponse.builder()
                    .executionId(null)
                    .status("FAILED")
                    .message("Unexpected error: " + e.getMessage())
                    .pipelineName(request.getPipelineName())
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
     * Create an execution plan by ordering jobs based on their dependencies and stage order.
     * Stages execute sequentially - all jobs in a stage must complete before the next stage starts.
     * Within each stage, jobs can execute in parallel if their dependencies allow it.
     * 
     * @param jobs the list of jobs to order
     * @param stagesOrder the ordered list of stage names (null if stages should not be enforced)
     * @return a list of execution levels, where each level is a list of jobs that can run in parallel
     */
    private List<List<JobExecutionRequest>> createExecutionPlan(List<JobExecutionRequest> jobs, List<String> stagesOrder) {
        logger.debug("Creating execution plan for {} jobs with stage order: {}", jobs.size(), stagesOrder);

        List<List<JobExecutionRequest>> executionLevels = new ArrayList<>();
        
        // If no stage order is provided, fall back to dependency-based ordering only
        if (stagesOrder == null || stagesOrder.isEmpty()) {
            logger.debug("No stage order provided, using dependency-based ordering only");
            return createExecutionPlanByDependencies(jobs);
        }

        // Group jobs by stage
        Map<String, List<JobExecutionRequest>> jobsByStage = jobs.stream()
                .collect(Collectors.groupingBy(JobExecutionRequest::getStage));

        // Track completed jobs across all stages for dependency resolution
        Set<String> completedJobNames = new HashSet<>();

        // Process each stage in order
        for (String stageName : stagesOrder) {
            List<JobExecutionRequest> stageJobs = jobsByStage.get(stageName);
            if (stageJobs == null || stageJobs.isEmpty()) {
                logger.debug("No jobs found for stage: {}", stageName);
                continue;
            }

            logger.debug("Processing stage '{}' with {} jobs", stageName, stageJobs.size());

            // Create execution plan for jobs within this stage based on dependencies
            List<JobExecutionRequest> remainingStageJobs = new ArrayList<>(stageJobs);

            while (!remainingStageJobs.isEmpty()) {
                List<JobExecutionRequest> currentLevel = new ArrayList<>();

                // Find all jobs in this stage that can execute at this level
                for (JobExecutionRequest job : new ArrayList<>(remainingStageJobs)) {
                    if (canExecuteJob(job, completedJobNames)) {
                        currentLevel.add(job);
                        remainingStageJobs.remove(job);
                        logger.debug("Added job '{}' from stage '{}' to execution level {}", 
                                   job.getJobName(), stageName, executionLevels.size() + 1);
                    }
                }

                // If no progress was made, there might be a circular dependency
                if (currentLevel.isEmpty() && !remainingStageJobs.isEmpty()) {
                    logger.error("Circular dependency detected in stage '{}' for jobs: {}",
                            stageName, remainingStageJobs.stream().map(JobExecutionRequest::getJobName).collect(Collectors.toList()));
                    throw new IllegalStateException("Circular dependency detected in stage '" + stageName + 
                            "' for jobs: " + remainingStageJobs.stream().map(JobExecutionRequest::getJobName).collect(Collectors.joining(", ")));
                }

                // Add the current level to execution plan
                if (!currentLevel.isEmpty()) {
                    executionLevels.add(currentLevel);
                    // Mark jobs in this level as completed for dependency resolution
                    for (JobExecutionRequest job : currentLevel) {
                        completedJobNames.add(job.getJobName());
                    }
                    logger.debug("Created execution level {} with {} jobs from stage '{}' that can run in parallel", 
                               executionLevels.size(), currentLevel.size(), stageName);
                }
            }
        }

        // Check for jobs in stages not listed in stagesOrder
        Set<String> processedStages = new HashSet<>(stagesOrder);
        for (JobExecutionRequest job : jobs) {
            String jobStage = job.getStage();
            if (jobStage != null && !processedStages.contains(jobStage)) {
                logger.warn("Job '{}' is in stage '{}' which is not in the stages order list. " +
                           "This job will not be executed.", job.getJobName(), jobStage);
            }
        }

        logger.info("Execution plan created with {} execution levels across {} stages. " +
                   "Stages execute sequentially, jobs within a stage can run in parallel if dependencies allow.", 
                   executionLevels.size(), stagesOrder.size());
        return executionLevels;
    }

    /**
     * Create an execution plan by ordering jobs based on their dependencies only.
     * This is used as a fallback when no stage order is provided.
     * 
     * @param jobs the list of jobs to order
     * @return a list of execution levels, where each level is a list of jobs that can run in parallel
     */
    private List<List<JobExecutionRequest>> createExecutionPlanByDependencies(List<JobExecutionRequest> jobs) {
        logger.debug("Creating dependency-based execution plan for {} jobs", jobs.size());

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
            boolean foundFailedStage = false; // Track if we've encountered a failed stage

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
                    } else if (ExecutionStatus.SKIPPED.equals(jobExecution.getStatus())) {
                        // Skipped jobs are counted separately, but don't affect stage status calculation
                        // They are treated as completed (not pending/running) for stage status purposes
                    } else {
                        pendingJobs++;
                    }
                }

                stageStatus.setJobs(jobStatuses);

                // Calculate stage status based on job statuses
                String stageStatusStr = calculateStageStatus(completedJobs, failedJobs, runningJobs, pendingJobs, jobExecutions.size());
                
                // If a previous stage failed, check if this stage should be marked as skipped
                if (foundFailedStage) {
                    // If pipeline failed and this stage never executed (PENDING or no jobs), mark it as Skipped
                    if (ExecutionStatus.FAILED.equals(pipelineExecution.getStatus()) && 
                        (jobExecutions.isEmpty() || ExecutionStatus.PENDING.equals(stageExecution.getStatus()))) {
                        stageStatusStr = "Skipped";
                    } else if (ExecutionStatus.FAILED.equals(pipelineExecution.getStatus())) {
                        // If stage was running when pipeline failed, mark as Failed
                        stageStatusStr = "Failed";
                    }
                } else if (ExecutionStatus.FAILED.equals(stageExecution.getStatus())) {
                    // If stage is marked as FAILED in database, use that status
                    stageStatusStr = "Failed";
                    foundFailedStage = true;
                } else if ("Failed".equals(stageStatusStr)) {
                    foundFailedStage = true;
                } else if (ExecutionStatus.FAILED.equals(pipelineExecution.getStatus()) && 
                          ExecutionStatus.PENDING.equals(stageExecution.getStatus())) {
                    // If pipeline is failed and stage is still pending (never executed), mark it as Skipped
                    stageStatusStr = "Skipped";
                    foundFailedStage = true;
                } else if (ExecutionStatus.FAILED.equals(pipelineExecution.getStatus()) && 
                          ExecutionStatus.RUNNING.equals(stageExecution.getStatus())) {
                    // If pipeline is failed and stage is still running, mark it as Failed
                    stageStatusStr = "Failed";
                    foundFailedStage = true;
                }
                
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

        } catch (RuntimeException e) {
            // For query methods, catch RuntimeException and return null
            // This allows the caller to handle the error gracefully
            logger.error("Error retrieving detailed execution status for pipeline: {}, run number: {}", pipelineName, runNumber, e);
            return null;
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
        // Rule 0: If no jobs exist yet, stage is Pending (jobs haven't been submitted yet)
        if (totalJobs == 0) {
            return "Pending";
        }
        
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
        int nonRunningJobs = completedJobs + pendingJobs;
        if (runningJobs > 0 && nonRunningJobs == totalJobs - runningJobs) {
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
     * @return the string representation (Pending, Running, Success, Failed, Skipped)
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
            case SKIPPED:
                return "Skipped";
            default:
                return "Pending";
        }
    }

    /**
     * Get pipeline runs by repository URL.
     * For each pipeline in the repository:
     *   - If there are actively running runs, returns all actively running runs
     *   - If there are no actively running runs, returns the latest completed run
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

            // Normalize the repository URL: try both with and without .git suffix
            // This handles cases where users query with or without .git suffix
            String normalizedRepo = gitRepo.trim();
            List<PipelineExecution> executions = executionTrackingService.getPipelineExecutionsByGitRepo(normalizedRepo);
            
            // If no results found and URL doesn't end with .git, try with .git suffix
            if (executions.isEmpty() && !normalizedRepo.endsWith(".git")) {
                String repoWithGit = normalizedRepo + ".git";
                logger.debug("No results found for {}, trying with .git suffix: {}", normalizedRepo, repoWithGit);
                executions = executionTrackingService.getPipelineExecutionsByGitRepo(repoWithGit);
            }
            
            // If still no results and URL ends with .git, try without .git suffix
            if (executions.isEmpty() && normalizedRepo.endsWith(".git")) {
                String repoWithoutGit = normalizedRepo.substring(0, normalizedRepo.length() - GIT_SUFFIX_LENGTH);
                logger.debug("No results found for {}, trying without .git suffix: {}", normalizedRepo, repoWithoutGit);
                executions = executionTrackingService.getPipelineExecutionsByGitRepo(repoWithoutGit);
            }

            if (executions.isEmpty()) {
                logger.debug("No pipeline executions found for repository: {} (tried both with and without .git suffix)", gitRepo);
                return new ArrayList<>();
            }

            // Group executions by pipeline name
            // For each pipeline:
            //   - If there are actively running runs, return all actively running runs
            //   - If there are no actively running runs, return the latest completed run
            Map<String, List<PipelineExecution>> executionsByPipeline = new java.util.LinkedHashMap<>();
            for (PipelineExecution execution : executions) {
                String pipelineName = execution.getPipelineName();
                executionsByPipeline.computeIfAbsent(pipelineName, k -> new ArrayList<>()).add(execution);
            }
            
            List<PipelineExecution> executionsToReturn = new ArrayList<>();
            
            for (Map.Entry<String, List<PipelineExecution>> entry : executionsByPipeline.entrySet()) {
                String pipelineName = entry.getKey();
                List<PipelineExecution> pipelineExecutions = entry.getValue();
                
                // Separate active runs (endTime == null) from completed runs
                List<PipelineExecution> activeRuns = new ArrayList<>();
                List<PipelineExecution> completedRuns = new ArrayList<>();
                
                for (PipelineExecution execution : pipelineExecutions) {
                    if (execution.getEndTime() == null) {
                        // Actively running (endTime is null)
                        activeRuns.add(execution);
                    } else {
                        // Completed run
                        completedRuns.add(execution);
                    }
                }
                
                if (!activeRuns.isEmpty()) {
                    // Case 1: Pipeline has actively running runs - return all active runs
                    logger.debug("Pipeline '{}' has {} actively running runs, returning all active runs", 
                                pipelineName, activeRuns.size());
                    executionsToReturn.addAll(activeRuns);
                } else {
                    // Case 2: Pipeline has no actively running runs - return the latest completed run
                    if (!completedRuns.isEmpty()) {
                        // Find the latest completed run (highest run number, or most recent by time)
                        PipelineExecution latestCompleted = completedRuns.get(0);
                        for (PipelineExecution execution : completedRuns) {
                            Integer runNo1 = execution.getRunNo();
                            Integer runNo2 = latestCompleted.getRunNo();
                            
                            // Prefer higher run number (newer run)
                            if (runNo1 != null && runNo2 != null && runNo1 > runNo2) {
                                latestCompleted = execution;
                            } else if (runNo1 != null && runNo2 == null) {
                                latestCompleted = execution;
                            } else if (runNo1 == null && runNo2 == null) {
                                // If both have null run numbers, prefer more recent end time
                                if (execution.getEndTime() != null && latestCompleted.getEndTime() != null) {
                                    if (execution.getEndTime().isAfter(latestCompleted.getEndTime())) {
                                        latestCompleted = execution;
                                    }
                                }
                            }
                        }
                        logger.debug("Pipeline '{}' has no active runs, returning latest completed run #{}", 
                                    pipelineName, latestCompleted.getRunNo());
                        executionsToReturn.add(latestCompleted);
                    }
                }
            }
            
            // Sort executions by pipeline name, then by run number (descending) for better display order
            executionsToReturn.sort((e1, e2) -> {
                int nameCompare = e1.getPipelineName().compareTo(e2.getPipelineName());
                if (nameCompare != 0) {
                    return nameCompare;
                }
                // Within same pipeline, sort by run number descending (newest first)
                Integer runNo1 = e1.getRunNo();
                Integer runNo2 = e2.getRunNo();
                if (runNo1 == null && runNo2 == null) {
                    return 0;
                }
                if (runNo1 == null) {
                    return 1;
                }
                if (runNo2 == null) {
                    return -1;
                }
                return runNo2.compareTo(runNo1);
            });

            // Convert executions to detailed status responses
            List<DetailedPipelineStatusResponse> responses = new ArrayList<>();
            for (PipelineExecution execution : executionsToReturn) {
                DetailedPipelineStatusResponse detailedStatus = getDetailedStatusByRunNumber(
                        execution.getPipelineName(), execution.getRunNo());
                if (detailedStatus != null) {
                    responses.add(detailedStatus);
                }
            }

            logger.debug("Returning {} pipeline runs for repository: {}", responses.size(), gitRepo);
            return responses;

        } catch (RuntimeException e) {
            // For query methods, catch RuntimeException and return empty list
            // This allows the caller to handle the error gracefully
            logger.error("Error retrieving pipeline runs for repository: {}", gitRepo, e);
            return new ArrayList<>();
        } catch (Exception e) {
            logger.error("Error retrieving pipeline runs for repository: {}", gitRepo, e);
            return new ArrayList<>();
        }
    }

    /**
     * Get pipeline runs by pipeline name.
     * For the specified pipeline:
     *   - If there are actively running runs, returns all actively running runs
     *   - If there are no actively running runs, returns the latest completed run
     * 
     * @param pipelineName the pipeline name
     * @return list of detailed pipeline status responses
     */
    public List<DetailedPipelineStatusResponse> getPipelineRunsByPipelineName(String pipelineName) {
        logger.debug("Retrieving pipeline runs for pipeline: {}", pipelineName);

        try {
            if (pipelineName == null || pipelineName.trim().isEmpty()) {
                logger.warn("Pipeline name cannot be null or empty");
                return new ArrayList<>();
            }

            List<PipelineExecution> executions = executionTrackingService.getPipelineExecutions(pipelineName);

            if (executions.isEmpty()) {
                logger.debug("No pipeline executions found for pipeline: {}", pipelineName);
                return new ArrayList<>();
            }

            // Separate active runs (endTime == null) from completed runs
            List<PipelineExecution> activeRuns = new ArrayList<>();
            List<PipelineExecution> completedRuns = new ArrayList<>();

            for (PipelineExecution execution : executions) {
                if (execution.getEndTime() == null) {
                    // Actively running (endTime is null)
                    activeRuns.add(execution);
                } else {
                    // Completed run
                    completedRuns.add(execution);
                }
            }

            List<PipelineExecution> executionsToReturn = new ArrayList<>();

            if (!activeRuns.isEmpty()) {
                // Case 1: Pipeline has actively running runs - return all active runs
                logger.debug("Pipeline '{}' has {} actively running runs, returning all active runs", 
                            pipelineName, activeRuns.size());
                executionsToReturn.addAll(activeRuns);
            } else {
                // Case 2: Pipeline has no actively running runs - return the latest completed run
                if (!completedRuns.isEmpty()) {
                    // Find the latest completed run (highest run number, or most recent by time)
                    PipelineExecution latestCompleted = completedRuns.get(0);
                    for (PipelineExecution execution : completedRuns) {
                        Integer runNo1 = execution.getRunNo();
                        Integer runNo2 = latestCompleted.getRunNo();
                        
                        // Prefer higher run number (newer run)
                        if (runNo1 != null && runNo2 != null && runNo1 > runNo2) {
                            latestCompleted = execution;
                        } else if (runNo1 != null && runNo2 == null) {
                            latestCompleted = execution;
                        } else if (runNo1 == null && runNo2 == null) {
                            // If both have null run numbers, prefer more recent end time
                            if (execution.getEndTime() != null && latestCompleted.getEndTime() != null) {
                                if (execution.getEndTime().isAfter(latestCompleted.getEndTime())) {
                                    latestCompleted = execution;
                                }
                            }
                        }
                    }
                    logger.debug("Pipeline '{}' has no active runs, returning latest completed run #{}", 
                                pipelineName, latestCompleted.getRunNo());
                    executionsToReturn.add(latestCompleted);
                }
            }

            // Sort executions by run number (descending) for better display order
            executionsToReturn.sort((e1, e2) -> {
                Integer runNo1 = e1.getRunNo();
                Integer runNo2 = e2.getRunNo();
                if (runNo1 == null && runNo2 == null) {
                    return 0;
                }
                if (runNo1 == null) {
                    return 1;
                }
                if (runNo2 == null) {
                    return -1;
                }
                return runNo2.compareTo(runNo1);
            });

            // Convert executions to detailed status responses
            List<DetailedPipelineStatusResponse> responses = new ArrayList<>();
            for (PipelineExecution execution : executionsToReturn) {
                DetailedPipelineStatusResponse detailedStatus = getDetailedStatusByRunNumber(
                        execution.getPipelineName(), execution.getRunNo());
                if (detailedStatus != null) {
                    responses.add(detailedStatus);
                }
            }

            logger.debug("Returning {} pipeline runs for pipeline: {}", responses.size(), pipelineName);
            return responses;

        } catch (RuntimeException e) {
            // For query methods, catch RuntimeException and return empty list
            // This allows the caller to handle the error gracefully
            logger.error("Error retrieving pipeline runs for pipeline: {}", pipelineName, e);
            return new ArrayList<>();
        } catch (Exception e) {
            logger.error("Error retrieving pipeline runs for pipeline: {}", pipelineName, e);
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
                } catch (RuntimeException e) {
                    // Re-throw RuntimeException as-is
                    throw e;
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

        } catch (RuntimeException e) {
            // For query methods, catch RuntimeException and return null
            // This allows the caller to handle the error gracefully
            logger.error("Error retrieving execution status for pipeline: {}, run number: {}", pipelineName, runNumber, e);
            return null;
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
                } catch (RuntimeException e) {
                    // Re-throw RuntimeException as-is
                    throw e;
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
        } catch (RuntimeException e) {
            // For query methods, catch RuntimeException and return null
            // This allows the caller to handle the error gracefully
            logger.error("Error retrieving execution status for ID: {}", executionId, e);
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
            String workingDirectory, List<StageExecution> stageExecutions, List<String> stagesOrder) {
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
            // Filter out stages with null names to avoid NullPointerException in toMap
            Map<String, StageExecution> stageMap = stageExecutions.stream()
                    .filter(stage -> {
                        if (stage == null || stage.getStageName() == null) {
                            logger.warn("Skipping stage execution with null stage name for pipeline: {}", 
                                       pipelineExecution.getPipelineName());
                            return false;
                        }
                        return true;
                    })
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
            
            // Group execution levels by stage to enable sequential stage execution
            Map<String, List<List<JobExecutionRequest>>> levelsByStage = groupExecutionLevelsByStage(executionLevels);
            
            // Get stage order from request (YAML-defined order) if provided, otherwise from stage executions
            List<String> stageOrder = new ArrayList<>();
            if (stagesOrder != null && !stagesOrder.isEmpty()) {
                // Use the order from YAML (request.getStages())
                for (String stageName : stagesOrder) {
                    if (levelsByStage.containsKey(stageName) && !stageOrder.contains(stageName)) {
                        stageOrder.add(stageName);
                    }
                }
            } else {
                // Fallback: get stage order from stage executions (database order)
                for (StageExecution stageExecution : stageExecutions) {
                    String stageName = stageExecution.getStageName();
                    if (levelsByStage.containsKey(stageName) && !stageOrder.contains(stageName)) {
                        stageOrder.add(stageName);
                    }
                }
            }
            
            logger.info("Processing {} stages in order: {}", stageOrder.size(), stageOrder);
            
            List<String> allDatabaseJobIds = new ArrayList<>();
            
            // Process each stage sequentially
            for (String stageName : stageOrder) {
                List<List<JobExecutionRequest>> stageLevels = levelsByStage.get(stageName);
                if (stageLevels == null || stageLevels.isEmpty()) {
                    logger.debug("No execution levels found for stage: {}", stageName);
                    continue;
                }
                
                StageExecution stageExecution = stageMap.get(stageName);
                if (stageExecution == null) {
                    logger.warn("No stage execution found for stage: {}", stageName);
                    continue;
                }

                logger.info("Starting stage '{}' with {} execution levels", stageName, stageLevels.size());
                
                // Submit only the first level synchronously, then return immediately
                // Remaining levels will be submitted asynchronously after previous levels complete
                // This ensures HTTP request returns quickly while maintaining dependency order
                List<String> stageJobIds = new ArrayList<>();
                
                if (!stageLevels.isEmpty()) {
                    // Submit first level synchronously
                    List<JobExecutionRequest> firstLevelJobs = stageLevels.get(0);
                    logger.info("Processing execution level 1 of stage '{}' with {} jobs that can run in parallel", 
                               stageName, firstLevelJobs.size());
                    
                    // Create job executions in database for all jobs in first level
                    List<String> firstLevelJobIds = new ArrayList<>();
                    for (JobExecutionRequest job : firstLevelJobs) {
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
                            firstLevelJobIds.add(jobId);
                            stageJobIds.add(jobId);
                            allDatabaseJobIds.add(jobId);
                    logger.debug("Created job execution in database: {} for job: {} with jobId: {}", 
                               jobExecution.getId(), job.getJobName(), jobId);
                } else {
                    logger.error("Failed to create job execution for job: {} in stage: {}", 
                               job.getJobName(), job.getStage());
                }
            }

                    // Publish first level jobs to RabbitMQ
                    if (!firstLevelJobIds.isEmpty()) {
                        try {
                            // Use runNo from pipeline execution, default to 1 if null
                            Integer runNumber = pipelineExecution.getRunNo();
                            if (runNumber == null) {
                                runNumber = 1;
                            }
                            
                List<String> publishedJobIds = rabbitMQJobPublisher.publishJobsWithIds(
                    pipelineExecutionId.toString(),
                    pipelineExecution.getPipelineName(),
                                runNumber,
                                firstLevelJobs,
                                firstLevelJobIds,
                    workingDirectory,
                    gitMetadata
                );
                
                            logger.info("Published {} jobs from execution level 1 of stage '{}' to RabbitMQ for parallel execution", 
                                       publishedJobIds.size(), stageName);
                
                // Mark any jobs that were not published (likely skipped due to early termination) as SKIPPED in database
                if (publishedJobIds.size() < firstLevelJobIds.size()) {
                    Set<String> publishedSet = new HashSet<>(publishedJobIds);
                    for (String jobId : firstLevelJobIds) {
                        if (publishedSet.contains(jobId)) {
                            continue;
                        }
                        // Check if job was marked as SKIPPED in memory (by RabbitMQJobPublisher)
                        JobStatus.Status inMemoryStatus = rabbitMQJobPublisher.getJobStatus(jobId);
                        ExecutionStatus dbStatus;
                        if (inMemoryStatus == JobStatus.Status.SKIPPED) {
                            dbStatus = ExecutionStatus.SKIPPED;
                        } else {
                            dbStatus = ExecutionStatus.FAILED;
                        }
                        
                        logger.warn("Job {} was not successfully published to RabbitMQ, marking as {}", jobId, dbStatus);
                        try {
                            Long jobExecutionId = jobIdToJobExecutionId.get(jobId);
                            if (jobExecutionId != null) {
                                executionTrackingService.updateJobExecution(jobExecutionId, 
                                        dbStatus, TimeUtil.now());
                                logger.info("Marked unpublished job {} as {} in database", jobId, dbStatus);
                            }
                        } catch (Exception updateException) {
                            logger.error("Failed to mark unpublished job {} as {}", jobId, dbStatus, updateException);
                        }
                    }
                }
                            
                            // Submit remaining levels asynchronously after first level completes
                            if (stageLevels.size() > 1) {
                                final List<List<JobExecutionRequest>> remainingLevels = new ArrayList<>(stageLevels.subList(1, stageLevels.size()));
                                final Long currentStageExecutionId = stageExecution.getId();
                                final String currentStageName = stageName;
                                final Long currentPipelineExecutionId = pipelineExecutionId;
                                final String currentPipelineName = pipelineExecution.getPipelineName();
                                
                                logger.info("Submitting remaining {} execution levels of stage '{}' asynchronously after first level completes", 
                                           remainingLevels.size(), stageName);
                                // Wait for first level to complete, then submit remaining levels
                                try {
                                    stageMonitorExecutor.submit(() -> {
                                        waitForLevelCompletion(firstLevelJobIds, currentStageName, 1);
                                        submitRemainingLevelsForStage(
                                            currentPipelineExecutionId,
                                            currentPipelineName,
                                            currentStageExecutionId,
                                            currentStageName,
                                            remainingLevels,
                                            workingDirectory,
                                            gitMetadata,
                                            pipelineExecution,
                                            jobIdToJobExecutionId
                                        );
                                    });
                                } catch (java.util.concurrent.RejectedExecutionException e) {
                                    logger.error("Failed to submit remaining levels monitoring task - executor may be shut down", e);
                                }
                            }
            } catch (RuntimeException e) {
                            // Re-throw RuntimeException as-is
                            throw e;
            } catch (Exception e) {
                            logger.error("Failed to publish jobs from execution level 1 of stage '{}' to RabbitMQ", stageName, e);
                
                            // Mark all jobs in first level as FAILED if publishing failed
                            for (String jobId : firstLevelJobIds) {
                    try {
                        Long jobExecutionId = jobIdToJobExecutionId.get(jobId);
                        if (jobExecutionId != null) {
                            executionTrackingService.updateJobExecution(jobExecutionId, 
                                    ExecutionStatus.FAILED, TimeUtil.now());
                        }
                    } catch (Exception updateException) {
                                    logger.error("Failed to mark job {} as FAILED after publishing error", jobId, updateException);
                                }
                            }
                        }
                    }
                }
                
                // Submit stage completion monitoring asynchronously
                // This allows the HTTP request to return immediately while stage monitoring continues in background
                final Long currentStageExecutionId = stageExecution.getId();
                final String currentStageName = stageName;
                final Long currentPipelineExecutionId = pipelineExecutionId;
                final String currentPipelineName = pipelineExecution.getPipelineName();
                final List<String> remainingStages = new ArrayList<>(stageOrder.subList(stageOrder.indexOf(stageName) + 1, stageOrder.size()));
                final Map<String, List<List<JobExecutionRequest>>> remainingStagesMap = new LinkedHashMap<>();
                for (String remainingStage : remainingStages) {
                    if (levelsByStage.containsKey(remainingStage)) {
                        remainingStagesMap.put(remainingStage, levelsByStage.get(remainingStage));
                    }
                }
                
                logger.info("Submitting stage '{}' completion monitoring asynchronously ({} jobs)", stageName, stageJobIds.size());
                try {
                    stageMonitorExecutor.submit(() -> {
                        waitForStageCompletion(currentStageExecutionId, currentStageName, currentPipelineName);
                        
                        // Check if stage completed successfully
                        Optional<StageExecution> updatedStageOpt = executionTrackingService.findStageExecutionById(currentStageExecutionId);
                        if (updatedStageOpt.isPresent()) {
                            StageExecution updatedStage = updatedStageOpt.get();
                            if (ExecutionStatus.FAILED.equals(updatedStage.getStatus())) {
                                logger.warn("Stage '{}' failed, stopping pipeline execution. Remaining stages will not be executed.", currentStageName);
                                // Mark pipeline as failed
                                try {
                                    executionTrackingService.updatePipelineExecution(currentPipelineExecutionId, 
                                            ExecutionStatus.FAILED, TimeUtil.now());
                                    logger.info("Pipeline marked as FAILED due to stage '{}' failure", currentStageName);
                                } catch (RuntimeException e) {
                                    // Re-throw RuntimeException as-is
                                    throw e;
                                } catch (Exception e) {
                                    logger.error("Failed to mark pipeline as FAILED", e);
                                }
                            } else if (ExecutionStatus.SUCCESS.equals(updatedStage.getStatus())) {
                                logger.info("Stage '{}' completed successfully, proceeding to next stages", currentStageName);
                                // Continue with remaining stages
                                submitRemainingStages(currentPipelineExecutionId, currentPipelineName, remainingStagesMap, 
                                        stageOrder, levelsByStage, workingDirectory, gitMetadata, pipelineExecution, jobIdToJobExecutionId);
                            }
                        }
                    });
                } catch (java.util.concurrent.RejectedExecutionException e) {
                    logger.error("Failed to submit stage completion monitoring task - executor may be shut down", e);
                }
                
                // Break after submitting the first stage for monitoring
                // Remaining stages will be submitted by the async monitor when current stage completes
                break;
            }

            // Store all job IDs for this execution
            try {
                executionJobIds.put(pipelineExecutionId, allDatabaseJobIds);
                logger.info("Successfully published {} jobs across {} execution levels to RabbitMQ for execution: {}", 
                           allDatabaseJobIds.size(), executionLevels.size(), pipelineExecutionId);
            } catch (RuntimeException e) {
                // Re-throw RuntimeException as-is
                throw e;
            } catch (Exception e) {
                logger.error("Failed to store job IDs for execution: {}", pipelineExecutionId, e);
            }

        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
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
     * Groups execution levels by stage name.
     * This allows us to process stages sequentially while maintaining parallel execution within each stage.
     * 
     * @param executionLevels the list of execution levels
     * @return a map of stage name to list of execution levels for that stage
     */
    private Map<String, List<List<JobExecutionRequest>>> groupExecutionLevelsByStage(
            List<List<JobExecutionRequest>> executionLevels) {
        Map<String, List<List<JobExecutionRequest>>> levelsByStage = new LinkedHashMap<>();
        
        for (List<JobExecutionRequest> level : executionLevels) {
            if (level.isEmpty()) {
                continue;
            }
            
            // All jobs in a level should be from the same stage (due to stage-sequential execution plan)
            String stageName = level.get(0).getStage();
            if (stageName == null) {
                logger.warn("Found job without stage name, skipping");
                continue;
            }
            
            levelsByStage.computeIfAbsent(stageName, k -> new ArrayList<>()).add(level);
        }
        
        logger.debug("Grouped {} execution levels into {} stages", executionLevels.size(), levelsByStage.size());
        return levelsByStage;
    }

    /**
     * Waits for all jobs in a stage to complete.
     * This method polls the database periodically to check if all jobs in the stage have completed.
     * 
     * @param stageExecutionId the stage execution ID
     * @param stageName the stage name (for logging)
     * @param pipelineName the pipeline name (for logging)
     */
    private void waitForStageCompletion(Long stageExecutionId, String stageName, String pipelineName) {
        int maxWaitTime = MAX_WAIT_TIME_SECONDS;
        int pollInterval = STAGE_POLL_INTERVAL_SECONDS;
        int elapsed = 0;
        
        logger.info("Waiting for stage '{}' to complete (max wait: {}s, poll interval: {}s)", 
                   stageName, maxWaitTime, pollInterval);
        
        while (elapsed < maxWaitTime) {
            try {
                Optional<StageExecution> stageOpt = executionTrackingService.findStageExecutionById(stageExecutionId);
                if (stageOpt.isEmpty()) {
                    logger.warn("Stage execution not found for ID: {}", stageExecutionId);
                    break;
                }
                
                StageExecution stage = stageOpt.get();
                ExecutionStatus status = stage.getStatus();
                
                // Check if stage is in a terminal state
                if (ExecutionStatus.SUCCESS.equals(status) || ExecutionStatus.FAILED.equals(status)) {
                    logger.info("Stage '{}' completed with status: {} (waited {}s)", stageName, status, elapsed);
                    return;
                }
                
                // Check job statuses to determine if stage should be marked as completed
                List<JobExecution> jobExecutions = executionTrackingService.getJobExecutions(stageExecutionId);
                if (jobExecutions.isEmpty()) {
                    logger.warn("No job executions found for stage: {}", stageName);
                    break;
                }
                
                boolean allJobsCompleted = true;
                boolean anyJobFailed = false;
                
                for (JobExecution job : jobExecutions) {
                    if (ExecutionStatus.PENDING.equals(job.getStatus()) || 
                        ExecutionStatus.RUNNING.equals(job.getStatus())) {
                        allJobsCompleted = false;
                        break;
                    } else if (ExecutionStatus.FAILED.equals(job.getStatus())) {
                        anyJobFailed = true;
                    }
                }
                
                if (allJobsCompleted) {
                    // Update stage status based on job results
                    ExecutionStatus newStatus;
                    if (anyJobFailed) {
                        newStatus = ExecutionStatus.FAILED;
                    } else {
                        newStatus = ExecutionStatus.SUCCESS;
                    }
                    try {
                        executionTrackingService.updateStageExecution(stageExecutionId, newStatus, TimeUtil.now());
                        logger.info("Stage '{}' marked as {} after all jobs completed (waited {}s)", 
                                   stageName, newStatus, elapsed);
                    } catch (RuntimeException e) {
                        // Re-throw RuntimeException as-is
                        throw e;
                    } catch (Exception e) {
                        logger.error("Failed to update stage status", e);
                    }
                    return;
                }
                
                // Wait before next poll
                try {
                    Thread.sleep((long) pollInterval * MILLISECONDS_PER_SECOND);
                    elapsed += pollInterval;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.warn("Polling interrupted while waiting for stage '{}'", stageName);
                    break;
                }
                
            } catch (RuntimeException e) {
                // Re-throw RuntimeException as-is
                throw e;
            } catch (Exception e) {
                logger.error("Error while waiting for stage '{}' to complete", stageName, e);
                break;
            }
        }
        
        if (elapsed >= maxWaitTime) {
            logger.warn("Timeout waiting for stage '{}' to complete after {}s", stageName, maxWaitTime);
        }
    }
    
    /**
     * Waits for all jobs in a specific execution level to complete.
     * This method polls the database periodically to check if all jobs in the level have completed.
     * 
     * @param levelJobIds the list of job IDs in this execution level
     * @param stageName the stage name (for logging)
     * @param levelIndex the execution level index (1-based, for logging)
     */
    private void waitForLevelCompletion(List<String> levelJobIds, String stageName, int levelIndex) {
        int maxWaitTime = MAX_WAIT_TIME_SECONDS;
        int pollInterval = LEVEL_POLL_INTERVAL_SECONDS;
        int elapsed = 0;
        
        logger.info("Waiting for execution level {} of stage '{}' to complete (max wait: {}s, poll interval: {}s)", 
                   levelIndex, stageName, maxWaitTime, pollInterval);
        
        while (elapsed < maxWaitTime) {
            try {
                boolean allJobsCompleted = true;
                boolean anyJobFailed = false;
                
                // Check status of all jobs in this level
                for (String jobId : levelJobIds) {
                    Optional<JobExecution> jobOpt = executionTrackingService.findJobExecutionByJobId(jobId);
                    if (jobOpt.isEmpty()) {
                        logger.warn("Job execution not found for jobId: {}", jobId);
                        continue;
                    }
                    
                    JobExecution job = jobOpt.get();
                    ExecutionStatus status = job.getStatus();
                    
                    if (ExecutionStatus.PENDING.equals(status) || ExecutionStatus.RUNNING.equals(status)) {
                        allJobsCompleted = false;
                        break; // No need to check remaining jobs if one is still running
                    } else if (ExecutionStatus.FAILED.equals(status)) {
                        anyJobFailed = true;
                    }
                }
                
                if (allJobsCompleted) {
                    if (anyJobFailed) {
                        logger.warn("Execution level {} of stage '{}' completed with failures (waited {}s)", 
                                   levelIndex, stageName, elapsed);
                    } else {
                        logger.info("Execution level {} of stage '{}' completed successfully (waited {}s)", 
                                   levelIndex, stageName, elapsed);
                    }
                    return;
                }
                
                // Wait before next poll
                try {
                    Thread.sleep((long) pollInterval * MILLISECONDS_PER_SECOND);
                    elapsed += pollInterval;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.warn("Polling interrupted while waiting for execution level {} of stage '{}'", levelIndex, stageName);
                    break;
                }
                
            } catch (RuntimeException e) {
                // Re-throw RuntimeException as-is
                throw e;
            } catch (Exception e) {
                logger.error("Error while waiting for execution level {} of stage '{}' to complete", levelIndex, stageName, e);
                break;
            }
        }
        
        if (elapsed >= maxWaitTime) {
            logger.warn("Timeout waiting for execution level {} of stage '{}' to complete after {}s", 
                       levelIndex, stageName, maxWaitTime);
        }
    }
    
    /**
     * Submits remaining execution levels for a stage asynchronously after a previous level completes.
     * This method is called asynchronously by the level completion monitor.
     * 
     * @param pipelineExecutionId the pipeline execution ID
     * @param pipelineName the pipeline name
     * @param stageExecutionId the stage execution ID
     * @param stageName the stage name
     * @param remainingLevels the list of remaining execution levels for this stage
     * @param workingDirectory the working directory for jobs
     * @param gitMetadata the Git metadata
     * @param pipelineExecution the pipeline execution entity
     * @param jobIdToExecutionIdMap the map of job IDs to job execution IDs
     */
    private void submitRemainingLevelsForStage(Long pipelineExecutionId, String pipelineName,
            Long stageExecutionId, String stageName,
            List<List<JobExecutionRequest>> remainingLevels,
            String workingDirectory,
            RabbitMQJobPublisher.GitMetadata gitMetadata,
            PipelineExecution pipelineExecution,
            Map<String, Long> jobIdToExecutionIdMap) {
        
        try {
            // Verify stage execution exists
            executionTrackingService.findStageExecutionById(stageExecutionId)
                    .orElseThrow(() -> new IllegalStateException("Stage execution not found: " + stageExecutionId));
            
            for (int levelIndex = 0; levelIndex < remainingLevels.size(); levelIndex++) {
                List<JobExecutionRequest> levelJobs = remainingLevels.get(levelIndex);
                int actualLevelIndex = levelIndex + 2; // +2 because first level is 1, and we're starting from second level
                logger.info("Processing execution level {} of stage '{}' with {} jobs that can run in parallel", 
                           actualLevelIndex, stageName, levelJobs.size());
                
                // Create job executions in database for all jobs in this level
                List<String> levelJobIds = new ArrayList<>();
                for (JobExecutionRequest job : levelJobs) {
                    // Generate job ID first
                    String jobId = java.util.UUID.randomUUID().toString();
                    logger.debug("Generated jobId: {} for job: {} in stage: {}", 
                               jobId, job.getJobName(), job.getStage());
                    
                    // Create job execution in database with the jobId
                    JobExecution jobExecution = executionTrackingService.createJobExecution(
                            stageExecutionId, jobId, job.getJobName());
                    
                    // Check if job execution was created successfully
                    if (jobExecution != null) {
                        // Map jobId to jobExecutionId for status updates
                        jobIdToExecutionIdMap.put(jobId, jobExecution.getId());
                        levelJobIds.add(jobId);
                        logger.debug("Created job execution in database: {} for job: {} with jobId: {}", 
                                   jobExecution.getId(), job.getJobName(), jobId);
                    } else {
                        logger.error("Failed to create job execution for job: {} in stage: {}", 
                                   job.getJobName(), job.getStage());
                    }
                }
                
                // Publish all jobs in this level to RabbitMQ simultaneously
                if (!levelJobIds.isEmpty()) {
                    try {
                        // Use runNo from pipeline execution, default to 1 if null
                        Integer runNumber = pipelineExecution.getRunNo();
                        if (runNumber == null) {
                            runNumber = 1;
                        }
                        
                        List<String> publishedJobIds = rabbitMQJobPublisher.publishJobsWithIds(
                            pipelineExecutionId.toString(),
                            pipelineName,
                            runNumber,
                            levelJobs,
                            levelJobIds,
                            workingDirectory,
                            gitMetadata
                        );
                        
                        logger.info("Published {} jobs from execution level {} of stage '{}' to RabbitMQ for parallel execution", 
                                   publishedJobIds.size(), actualLevelIndex, stageName);
                        
                        // Mark any jobs that were not published (likely skipped due to early termination) as SKIPPED in database
                        if (publishedJobIds.size() < levelJobIds.size()) {
                            Set<String> publishedSet = new HashSet<>(publishedJobIds);
                            for (String jobId : levelJobIds) {
                                if (!publishedSet.contains(jobId)) {
                                    // Check if job was marked as SKIPPED in memory (by RabbitMQJobPublisher)
                                    JobStatus.Status inMemoryStatus = rabbitMQJobPublisher.getJobStatus(jobId);
                                    ExecutionStatus dbStatus;
                                    if (inMemoryStatus == JobStatus.Status.SKIPPED) {
                                        dbStatus = ExecutionStatus.SKIPPED;
                                    } else {
                                        dbStatus = ExecutionStatus.FAILED;
                                    }
                                    
                                    logger.warn("Job {} was not successfully published to RabbitMQ, marking as {}", jobId, dbStatus);
                                    try {
                                        Long jobExecutionId = jobIdToExecutionIdMap.get(jobId);
                                        if (jobExecutionId != null) {
                                            executionTrackingService.updateJobExecution(jobExecutionId, 
                                                    dbStatus, TimeUtil.now());
                                            logger.info("Marked unpublished job {} as {} in database", jobId, dbStatus);
                                        }
                                    } catch (Exception updateException) {
                                        logger.error("Failed to mark unpublished job {} as {}", jobId, dbStatus, updateException);
                                    }
                                }
                            }
                        }
                        
                        // Wait for this level to complete before submitting the next level
                        // This ensures that jobs with dependencies wait for their dependencies to complete
                        if (levelIndex < remainingLevels.size() - 1) {
                            // There are more levels, wait for current level to complete
                            logger.info("Waiting for execution level {} of stage '{}' to complete before submitting next level", 
                                       actualLevelIndex, stageName);
                            waitForLevelCompletion(levelJobIds, stageName, actualLevelIndex);
                        }
                    } catch (RuntimeException e) {
                        // Re-throw RuntimeException as-is
                        throw e;
                    } catch (Exception e) {
                        logger.error("Failed to publish jobs from execution level {} of stage '{}' to RabbitMQ", 
                                   actualLevelIndex, stageName, e);
                        
                        // Mark all jobs in this level as FAILED if publishing failed
                        for (String jobId : levelJobIds) {
                            try {
                                Long jobExecutionId = jobIdToExecutionIdMap.get(jobId);
                                if (jobExecutionId != null) {
                                    executionTrackingService.updateJobExecution(jobExecutionId, 
                                            ExecutionStatus.FAILED, TimeUtil.now());
                                }
                            } catch (Exception updateException) {
                                logger.error("Failed to mark job {} as FAILED after publishing error", jobId, updateException);
                            }
                        }
                    }
                }
            }
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            logger.error("Failed to submit remaining levels for stage '{}'", stageName, e);
        }
    }
    
    /**
     * Submits remaining stages for execution after a previous stage completes successfully.
     * This method is called asynchronously by the stage completion monitor.
     * 
     * @param pipelineExecutionId the pipeline execution ID
     * @param pipelineName the pipeline name
     * @param remainingStagesMap the map of remaining stages to their execution levels
     * @param stageOrder the ordered list of stage names
     * @param allLevelsByStage the complete map of all stages to their execution levels
     * @param workingDirectory the working directory for jobs
     * @param gitMetadata the Git metadata
     * @param pipelineExecution the pipeline execution entity
     * @param jobIdToExecutionIdMap the map of job IDs to job execution IDs
     */
    private void submitRemainingStages(Long pipelineExecutionId, String pipelineName,
            Map<String, List<List<JobExecutionRequest>>> remainingStagesMap,
            List<String> stageOrder,
            Map<String, List<List<JobExecutionRequest>>> allLevelsByStage,
            String workingDirectory,
            RabbitMQJobPublisher.GitMetadata gitMetadata,
            PipelineExecution pipelineExecution,
            Map<String, Long> jobIdToExecutionIdMap) {
        
        try {
            // Get stage executions map
            Map<String, StageExecution> stageMap = new LinkedHashMap<>();
            List<StageExecution> allStageExecutions = executionTrackingService.getStageExecutions(pipelineExecutionId);
            for (StageExecution se : allStageExecutions) {
                stageMap.put(se.getStageName(), se);
            }
            
            // Process remaining stages in order
            for (String stageName : stageOrder) {
                if (!remainingStagesMap.containsKey(stageName)) {
                    continue; // Skip stages that are not in remaining stages
                }
                
                List<List<JobExecutionRequest>> stageLevels = remainingStagesMap.get(stageName);
                if (stageLevels == null || stageLevels.isEmpty()) {
                    logger.debug("No execution levels found for stage: {}", stageName);
                    continue;
                }
                
                StageExecution stageExecution = stageMap.get(stageName);
                if (stageExecution == null) {
                    logger.warn("No stage execution found for stage: {}", stageName);
                    continue;
                }
                
                logger.info("Starting stage '{}' with {} execution levels", stageName, stageLevels.size());
                
                // Submit jobs for this stage level by level (sequential execution of levels within a stage)
                // This ensures that jobs with dependencies wait for their dependencies to complete
                List<String> stageJobIds = new ArrayList<>();
                for (int levelIndex = 0; levelIndex < stageLevels.size(); levelIndex++) {
                    List<JobExecutionRequest> levelJobs = stageLevels.get(levelIndex);
                    logger.info("Processing execution level {} of stage '{}' with {} jobs that can run in parallel", 
                               levelIndex + 1, stageName, levelJobs.size());
                    
                    // Create job executions in database for all jobs in this level
                    List<String> levelJobIds = new ArrayList<>();
                    for (JobExecutionRequest job : levelJobs) {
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
                            jobIdToExecutionIdMap.put(jobId, jobExecution.getId());
                            levelJobIds.add(jobId);
                            stageJobIds.add(jobId);
                            logger.debug("Created job execution in database: {} for job: {} with jobId: {}", 
                                       jobExecution.getId(), job.getJobName(), jobId);
                        } else {
                            logger.error("Failed to create job execution for job: {} in stage: {}", 
                                       job.getJobName(), job.getStage());
                        }
                    }
                    
                    // Publish all jobs in this level to RabbitMQ simultaneously
                    if (!levelJobIds.isEmpty()) {
                        try {
                            // Use runNo from pipeline execution, default to 1 if null
                            Integer runNumber = pipelineExecution.getRunNo();
                            if (runNumber == null) {
                                runNumber = 1;
                            }
                            
                            List<String> publishedJobIds = rabbitMQJobPublisher.publishJobsWithIds(
                                pipelineExecutionId.toString(),
                                pipelineExecution.getPipelineName(),
                                runNumber,
                                levelJobs,
                                levelJobIds,
                                workingDirectory,
                                gitMetadata
                            );
                            
                            logger.info("Published {} jobs from execution level {} of stage '{}' to RabbitMQ for parallel execution", 
                                       publishedJobIds.size(), levelIndex + 1, stageName);
                            
                            // Mark any jobs that were not published (likely skipped due to early termination) as SKIPPED in database
                            if (publishedJobIds.size() < levelJobIds.size()) {
                                Set<String> publishedSet = new HashSet<>(publishedJobIds);
                                for (String jobId : levelJobIds) {
                                    if (!publishedSet.contains(jobId)) {
                                        // Check if job was marked as SKIPPED in memory (by RabbitMQJobPublisher)
                                        JobStatus.Status inMemoryStatus = rabbitMQJobPublisher.getJobStatus(jobId);
                                        ExecutionStatus dbStatus;
                                        if (inMemoryStatus == JobStatus.Status.SKIPPED) {
                                            dbStatus = ExecutionStatus.SKIPPED;
                                        } else {
                                            dbStatus = ExecutionStatus.FAILED;
                                        }
                                        
                                        logger.warn("Job {} was not successfully published to RabbitMQ, marking as {}", jobId, dbStatus);
                                        try {
                                            Long jobExecutionId = jobIdToExecutionIdMap.get(jobId);
                                            if (jobExecutionId != null) {
                                                executionTrackingService.updateJobExecution(jobExecutionId, 
                                                        dbStatus, TimeUtil.now());
                                                logger.info("Marked unpublished job {} as {} in database", jobId, dbStatus);
                                            }
                                        } catch (Exception updateException) {
                                            logger.error("Failed to mark unpublished job {} as {}", jobId, dbStatus, updateException);
                                        }
                                    }
                                }
                            }
                            
                            // Wait for this level to complete before submitting the next level
                            // This ensures that jobs with dependencies wait for their dependencies to complete
                            if (levelIndex < stageLevels.size() - 1) {
                                // There are more levels, wait for current level to complete
                                logger.info("Waiting for execution level {} of stage '{}' to complete before submitting next level", 
                                           levelIndex + 1, stageName);
                                waitForLevelCompletion(levelJobIds, stageName, levelIndex + 1);
                            }
                        } catch (RuntimeException e) {
                            // Re-throw RuntimeException as-is
                            throw e;
                        } catch (Exception e) {
                            logger.error("Failed to publish jobs from execution level {} of stage '{}' to RabbitMQ", 
                                       levelIndex + 1, stageName, e);
                            
                            // Mark all jobs in this level as FAILED if publishing failed
                            for (String jobId : levelJobIds) {
                                try {
                                    Long jobExecutionId = jobIdToExecutionIdMap.get(jobId);
                                    if (jobExecutionId != null) {
                                        executionTrackingService.updateJobExecution(jobExecutionId, 
                                                ExecutionStatus.FAILED, TimeUtil.now());
                                    }
                                } catch (Exception updateException) {
                                    logger.error("Failed to mark job {} as FAILED after publishing error", jobId, updateException);
                                }
                            }
                        }
                    }
                }
                
                // Submit stage completion monitoring asynchronously for the next stage
                final Long currentStageExecutionId = stageExecution.getId();
                final String currentStageName = stageName;
                final Long currentPipelineExecutionId = pipelineExecutionId;
                final String currentPipelineName = pipelineName;
                final List<String> nextRemainingStages = new ArrayList<>(stageOrder.subList(stageOrder.indexOf(stageName) + 1, stageOrder.size()));
                final Map<String, List<List<JobExecutionRequest>>> nextRemainingStagesMap = new LinkedHashMap<>();
                for (String nextStage : nextRemainingStages) {
                    if (allLevelsByStage.containsKey(nextStage)) {
                        nextRemainingStagesMap.put(nextStage, allLevelsByStage.get(nextStage));
                    }
                }
                
                logger.info("Submitting stage '{}' completion monitoring asynchronously ({} jobs)", stageName, stageJobIds.size());
                try {
                    stageMonitorExecutor.submit(() -> {
                        waitForStageCompletion(currentStageExecutionId, currentStageName, currentPipelineName);
                        
                        // Check if stage completed successfully
                        Optional<StageExecution> updatedStageOpt = executionTrackingService.findStageExecutionById(currentStageExecutionId);
                        if (updatedStageOpt.isPresent()) {
                            StageExecution updatedStage = updatedStageOpt.get();
                            if (ExecutionStatus.FAILED.equals(updatedStage.getStatus())) {
                                logger.warn("Stage '{}' failed, stopping pipeline execution. Remaining stages will not be executed.", currentStageName);
                                // Mark pipeline as failed
                                try {
                                    executionTrackingService.updatePipelineExecution(currentPipelineExecutionId, 
                                            ExecutionStatus.FAILED, TimeUtil.now());
                                    logger.info("Pipeline marked as FAILED due to stage '{}' failure", currentStageName);
                                } catch (RuntimeException e) {
                                    // Re-throw RuntimeException as-is
                                    throw e;
                                } catch (Exception e) {
                                    logger.error("Failed to mark pipeline as FAILED", e);
                                }
                            } else if (ExecutionStatus.SUCCESS.equals(updatedStage.getStatus())) {
                                logger.info("Stage '{}' completed successfully, proceeding to next stages", currentStageName);
                                // Continue with remaining stages recursively
                                if (!nextRemainingStagesMap.isEmpty()) {
                                    submitRemainingStages(currentPipelineExecutionId, currentPipelineName, nextRemainingStagesMap, 
                                            stageOrder, allLevelsByStage, workingDirectory, gitMetadata, pipelineExecution, jobIdToExecutionIdMap);
                                } else {
                                    // All stages completed successfully
                                    try {
                                        executionTrackingService.updatePipelineExecution(currentPipelineExecutionId, 
                                                ExecutionStatus.SUCCESS, TimeUtil.now());
                                        logger.info("Pipeline '{}' completed successfully", currentPipelineName);
                                    } catch (RuntimeException e) {
                                        // Re-throw RuntimeException as-is
                                        throw e;
                                    } catch (Exception e) {
                                        logger.error("Failed to mark pipeline as SUCCESS", e);
                                    }
                                }
                            }
                        }
                    });
                } catch (java.util.concurrent.RejectedExecutionException e) {
                    logger.error("Failed to submit stage completion monitoring task - executor may be shut down", e);
                }
                
                // Break after submitting this stage for monitoring
                // Remaining stages will be submitted by the async monitor when this stage completes
                break;
            }
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            logger.error("Failed to submit remaining stages for execution", e);
            // Mark pipeline as failed
            try {
                executionTrackingService.updatePipelineExecution(pipelineExecutionId, ExecutionStatus.FAILED, TimeUtil.now());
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
            
            // Trigger stage status update if job is completed (including skipped jobs)
            if (ExecutionStatus.SUCCESS.equals(status) || ExecutionStatus.FAILED.equals(status) || ExecutionStatus.SKIPPED.equals(status)) {
                updateStageStatusAfterJobCompletion(jobExecutionId);
            }

        } catch (RuntimeException e) {
            // For status update operations, catch RuntimeException and log
            // This allows the operation to complete even if status update fails
            logger.error("Failed to update job status for job ID: {}", jobId, e);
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
            
            if (stageExecution == null) {
                logger.warn("Stage execution not found for job execution ID: {}", jobExecutionId);
                return;
            }
            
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
                PipelineExecution pipelineExecution = stageExecution.getPipelineExecution();
                if (pipelineExecution != null && pipelineExecution.getId() != null) {
                    updatePipelineStatusAfterStageCompletion(pipelineExecution.getId());
                } else {
                    logger.warn("Pipeline execution is null or has no ID for stage execution ID: {}", stageExecution.getId());
                }
            }
            
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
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

        } catch (RuntimeException e) {
            // For status update operations, catch RuntimeException and log
            // This allows the operation to complete even if status update fails
            logger.error("Failed to update stage status for stage execution ID: {}", stageExecutionId, e);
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
                String pipelineName = stageExecutions.isEmpty() ? "unknown" : stageExecutions.get(0).getPipelineName();
                logger.info("Pipeline {} marked as {} after stage completion", pipelineName, newPipelineStatus);
            }
            
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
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

        } catch (RuntimeException e) {
            // For status update operations, catch RuntimeException and log
            // This allows the operation to complete even if status update fails
            logger.error("Failed to update pipeline status for pipeline execution ID: {}", pipelineExecutionId, e);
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
                int skippedJobs = 0;

                for (JobExecution jobExecution : jobExecutions) {
                    if (ExecutionStatus.SUCCESS.equals(jobExecution.getStatus())) {
                        completedJobs++;
                    } else if (ExecutionStatus.FAILED.equals(jobExecution.getStatus())) {
                        failedJobs++;
                        anyJobFailed = true;
                    } else if (ExecutionStatus.SKIPPED.equals(jobExecution.getStatus())) {
                        skippedJobs++;
                        // Skipped jobs are considered completed for stage status calculation
                        // They don't cause stage failure, but also don't count as success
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
                    // Update to SUCCESS if all jobs completed successfully (including skipped jobs)
                    // Note: A stage with only skipped jobs should still be marked as SUCCESS
                    // since skipped jobs don't indicate a problem with the stage itself
                    if (!ExecutionStatus.SUCCESS.equals(stageExecution.getStatus())) {
                        newStageStatus = ExecutionStatus.SUCCESS;
                        endTime = TimeUtil.now();
                        logger.info("Stage {} marked as SUCCESS: {}/{} jobs completed, {} skipped",
                                stageExecution.getStageName(), completedJobs, jobExecutions.size(), skippedJobs);
                    }
                } else {
                    // Some jobs are still running or pending
                    newStageStatus = ExecutionStatus.RUNNING;
                    logger.debug("Stage {} still RUNNING: {}/{} jobs completed, {} skipped, {} pending/running",
                            stageExecution.getStageName(), completedJobs, skippedJobs, jobExecutions.size(),
                            jobExecutions.size() - completedJobs - failedJobs - skippedJobs);
                }

                // Update stage status if it changed
                if (!newStageStatus.equals(stageExecution.getStatus())) {
                    executionTrackingService.updateStageExecution(stageExecution.getId(), newStageStatus, endTime);
                    stageExecution.setStatus(newStageStatus);
                    stageExecution.setEndTime(endTime);
                }

            } catch (RuntimeException e) {
                // Re-throw RuntimeException as-is
                throw e;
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
            ExecutionStatus executionStatus = ExecutionStatus.valueOf(status.toUpperCase(java.util.Locale.ROOT));
            updateJobStatus(jobId, executionStatus, endTime);
        } catch (IllegalArgumentException e) {
            logger.error("Invalid status string: {}", status, e);
        }
    }

}
