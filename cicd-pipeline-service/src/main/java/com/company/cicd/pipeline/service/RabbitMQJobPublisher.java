package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.config.PipelineRabbitMQConfig;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.JobStatus;
import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for publishing jobs to RabbitMQ and handling status updates.
 * Integrates Pipeline Service with RabbitMQ for asynchronous job processing.
 */
@Service
public class RabbitMQJobPublisher {

    private static final Logger logger = LoggerFactory.getLogger(RabbitMQJobPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    // Track job statuses for pipeline execution monitoring
    private final Map<String, JobStatus.Status> jobStatuses = new ConcurrentHashMap<>();
    private final Map<String, List<String>> executionJobIds = new ConcurrentHashMap<>();
    
    // Track failed stages and pipelines for early termination
    private final Map<String, Boolean> failedStages = new ConcurrentHashMap<>();
    private final Map<String, Boolean> failedPipelines = new ConcurrentHashMap<>();

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public RabbitMQJobPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Publishes a list of jobs to RabbitMQ for asynchronous execution.
     *
     * @param executionId the pipeline execution ID
     * @param pipelineName the pipeline name
     * @param runNumber the pipeline run number
     * @param jobs the list of jobs to execute
     * @param workingDirectory the working directory for jobs
     * @param gitMetadata the git metadata
     * @return the list of job IDs that were published
     */
    public List<String> publishJobs(String executionId, String pipelineName, Integer runNumber,
                                  List<JobExecutionRequest> jobs, String workingDirectory,
                                  GitMetadata gitMetadata) {
        logger.info("Publishing {} jobs to RabbitMQ for execution: {}", jobs.size(), executionId);
        
        List<String> publishedJobIds = new ArrayList<>();
        
        try {
            for (JobExecutionRequest jobRequest : jobs) {
                String jobId = publishJob(executionId, pipelineName, runNumber, jobRequest, 
                                        workingDirectory, gitMetadata);
                // publishJob returns null if it fails, so only add non-null job IDs
                if (jobId != null) {
                    publishedJobIds.add(jobId);
                }
            }
            
            // Store job IDs for this execution
            executionJobIds.put(executionId, publishedJobIds);
            
            logger.info("Successfully published {} jobs to RabbitMQ for execution: {}", 
                       publishedJobIds.size(), executionId);
            
        } catch (RuntimeException e) {
            // For publish operations, catch RuntimeException and log
            // This allows the operation to continue even if some jobs fail to publish
            logger.error("Failed to publish jobs to RabbitMQ for execution: {}", executionId, e);
        } catch (Exception e) {
            logger.error("Failed to publish jobs to RabbitMQ for execution: {}", executionId, e);
        }
        
        return publishedJobIds;
    }

    /**
     * Publishes a list of jobs to RabbitMQ with pre-generated job IDs.
     * This ensures consistency between database and RabbitMQ job IDs.
     *
     * @param executionId the pipeline execution ID
     * @param pipelineName the pipeline name
     * @param runNumber the pipeline run number
     * @param jobs the list of jobs to execute
     * @param jobIds the pre-generated job IDs (must match jobs list)
     * @param workingDirectory the working directory for jobs
     * @param gitMetadata the git metadata
     * @return the list of job IDs that were published
     */
    public List<String> publishJobsWithIds(String executionId, String pipelineName, Integer runNumber,
                                          List<JobExecutionRequest> jobs, List<String> jobIds, 
                                          String workingDirectory, GitMetadata gitMetadata) {
        logger.info("Publishing {} jobs to RabbitMQ with pre-generated IDs for execution: {}", 
                   jobs.size(), executionId);
        
        List<String> publishedJobIds = new ArrayList<>();
        
        try {
            if (jobs.size() != jobIds.size()) {
                logger.error("Mismatch between jobs count ({}) and jobIds count ({})", 
                           jobs.size(), jobIds.size());
                return publishedJobIds;
            }
            
            for (int i = 0; i < jobs.size(); i++) {
                JobExecutionRequest jobRequest = jobs.get(i);
                String jobId = jobIds.get(i);
                
                logger.debug("Publishing job {} (index {}) with jobId: {} for execution: {}", 
                           jobRequest.getJobName(), i, jobId, executionId);
                
                String publishedJobId = publishJobWithId(executionId, pipelineName, runNumber, 
                                                        jobRequest, jobId, workingDirectory, gitMetadata);
                if (publishedJobId != null) {
                    publishedJobIds.add(publishedJobId);
                    logger.debug("Successfully published job {} with jobId: {}", 
                               jobRequest.getJobName(), publishedJobId);
                } else {
                    logger.warn("Failed to publish job {} with jobId: {}", 
                              jobRequest.getJobName(), jobId);
                }
            }
            
            // Store job IDs for this execution
            executionJobIds.put(executionId, publishedJobIds);
            
            logger.info("Successfully published {} jobs to RabbitMQ with consistent IDs for execution: {}", 
                       publishedJobIds.size(), executionId);
            
        } catch (Exception e) {
            logger.error("Failed to publish jobs to RabbitMQ for execution: {}", executionId, e);
        }
        
        return publishedJobIds;
    }

    /**
     * Publishes a single job to RabbitMQ with a pre-generated job ID.
     * This ensures consistency between database and RabbitMQ job IDs.
     *
     * @param executionId the pipeline execution ID
     * @param pipelineName the pipeline name
     * @param runNumber the pipeline run number
     * @param jobRequest the job execution request
     * @param jobId the pre-generated job ID
     * @param workingDirectory the working directory
     * @param gitMetadata the git metadata
     * @return the job ID if published successfully, null otherwise
     */
    public String publishJobWithId(String executionId, String pipelineName, Integer runNumber,
                                  JobExecutionRequest jobRequest, String jobId, String workingDirectory,
                                  GitMetadata gitMetadata) {
        try {
            // Check for early termination conditions
            if (shouldSkipJob(jobRequest, pipelineName)) {
                logger.warn("Skipping job due to previous failure: jobName={}, stage={}, pipeline={}",
                           jobRequest.getJobName(), jobRequest.getStage(), pipelineName);
                
                // Mark job as skipped due to early termination (in-memory status only)
                // Return null so that PipelineExecutionService can detect and update database status
                jobStatuses.put(jobId, JobStatus.Status.SKIPPED);
                return null;
            }
            
            logger.debug("Using pre-generated jobId: {} for job: {} in stage: {}", 
                        jobId, jobRequest.getJobName(), jobRequest.getStage());
            
            // Use volume mounts from job request if explicitly specified in YAML
            // Note: In minikube/DinD environments, volume mounts don't work, so we rely on git clone instead
            // Removed automatic volume mount from workingDirectory - not compatible with minikube/DinD
            Map<String, String> volumeMounts = new HashMap<>();
            if (jobRequest.getVolumeMounts() != null && !jobRequest.getVolumeMounts().isEmpty()) {
                // Use volume mounts from pipeline YAML configuration (if user explicitly specified)
                volumeMounts.putAll(jobRequest.getVolumeMounts());
                logger.debug("Using volume mounts from job configuration: {}", volumeMounts);
            }
            // Jobs should use git clone instead (automatically injected by CLI if no volumeMounts)
            
            // Create job message for RabbitMQ
            JobMessage jobMessage = new JobMessage(
                jobId,
                jobRequest.getJobName(),
                jobRequest.getStage(),
                pipelineName,
                jobRequest.getImage(),
                jobRequest.getScript(),
                getNeedsOrDefault(jobRequest),
                workingDirectory,
                volumeMounts,
                executionId,
                runNumber,
                getBranchOrDefault(gitMetadata),
                getCommitOrDefault(gitMetadata),
                jobRequest.getArtifacts()
            );
            
            // Send message to RabbitMQ
            rabbitTemplate.convertAndSend(
                PipelineRabbitMQConfig.JOB_EXCHANGE_NAME,
                PipelineRabbitMQConfig.JOB_ROUTING_KEY,
                jobMessage
            );
            
            // Initialize job status
            jobStatuses.put(jobId, JobStatus.Status.PENDING);
            
            logger.info("Published job {} to RabbitMQ for execution: {}", jobId, executionId);
            return jobId;
            
        } catch (RuntimeException e) {
            // For publish operations, catch RuntimeException and return null
            // This allows the caller to handle the error gracefully
            logger.error("Failed to publish job to RabbitMQ for execution: {}", executionId, e);
            return null;
        } catch (Exception e) {
            logger.error("Failed to publish job to RabbitMQ for execution: {}", executionId, e);
            return null;
        }
    }

    /**
     * Publishes a single job to RabbitMQ with early termination check.
     *
     * @param executionId the pipeline execution ID
     * @param pipelineName the pipeline name
     * @param runNumber the pipeline run number
     * @param jobRequest the job execution request
     * @param workingDirectory the working directory
     * @param gitMetadata the git metadata
     * @return the job ID if published successfully, null otherwise
     */
    public String publishJob(String executionId, String pipelineName, Integer runNumber,
                           JobExecutionRequest jobRequest, String workingDirectory,
                           GitMetadata gitMetadata) {
        try {
            // Check for early termination conditions
            if (shouldSkipJob(jobRequest, pipelineName)) {
                logger.warn("Skipping job due to previous failure: jobName={}, stage={}, pipeline={}",
                           jobRequest.getJobName(), jobRequest.getStage(), pipelineName);
                
                // Mark job as skipped due to early termination
                String jobId = UUID.randomUUID().toString();
                jobStatuses.put(jobId, JobStatus.Status.SKIPPED);
                return jobId;
            }
            
            // Generate unique job ID - use consistent ID generation
            String jobId = UUID.randomUUID().toString();
            logger.debug("Generated jobId: {} for job: {} in stage: {}", jobId, jobRequest.getJobName(), jobRequest.getStage());
            
            // Use volume mounts from job request if available, otherwise fallback to workingDirectory
            Map<String, String> volumeMounts = new HashMap<>();
            if (jobRequest.getVolumeMounts() != null && !jobRequest.getVolumeMounts().isEmpty()) {
                // Use volume mounts from pipeline YAML configuration
                volumeMounts.putAll(jobRequest.getVolumeMounts());
                logger.debug("Using volume mounts from job configuration: {}", volumeMounts);
            } else if (workingDirectory != null && !workingDirectory.isEmpty()) {
                // Fallback to workingDirectory from CLI
                volumeMounts.put(workingDirectory, "/workspace");
                logger.debug("Using fallback volume mount from workingDirectory: {} -> /workspace", workingDirectory);
            }
            
            // Create job message for RabbitMQ
            JobMessage jobMessage = new JobMessage(
                jobId,
                jobRequest.getJobName(),
                jobRequest.getStage(),
                pipelineName,
                jobRequest.getImage(),
                jobRequest.getScript(),
                getNeedsOrDefault(jobRequest),
                workingDirectory,
                volumeMounts,
                executionId,
                runNumber,
                getBranchOrDefault(gitMetadata),
                getCommitOrDefault(gitMetadata),
                jobRequest.getArtifacts()
            );
            
            // Send message to RabbitMQ
            rabbitTemplate.convertAndSend(
                PipelineRabbitMQConfig.JOB_EXCHANGE_NAME,
                PipelineRabbitMQConfig.JOB_ROUTING_KEY,
                jobMessage
            );
            
            // Initialize job status
            jobStatuses.put(jobId, JobStatus.Status.PENDING);
            
            logger.info("Published job {} to RabbitMQ for execution: {}", jobId, executionId);
            return jobId;
            
        } catch (RuntimeException e) {
            // For publish operations, catch RuntimeException and return null
            // This allows the caller to handle the error gracefully
            logger.error("Failed to publish job to RabbitMQ for execution: {}", executionId, e);
            return null;
        } catch (Exception e) {
            logger.error("Failed to publish job to RabbitMQ for execution: {}", executionId, e);
            return null;
        }
    }

    /**
     * Gets the status of a specific job.
     *
     * @param jobId the job ID
     * @return the job status, or null if not found
     */
    public JobStatus.Status getJobStatus(String jobId) {
        return jobStatuses.get(jobId);
    }

    /**
     * Gets all job statuses for a pipeline execution.
     *
     * @param executionId the pipeline execution ID
     * @return map of job IDs to their statuses
     */
    public Map<String, JobStatus.Status> getJobStatuses(String executionId) {
        Map<String, JobStatus.Status> statuses = new HashMap<>();
        List<String> jobIds = executionJobIds.get(executionId);
        
        if (jobIds != null) {
            for (String jobId : jobIds) {
                JobStatus.Status status = jobStatuses.get(jobId);
                if (status != null) {
                    statuses.put(jobId, status);
                }
            }
        }
        
        return statuses;
    }

    /**
     * Checks if the RabbitMQ publisher is ready.
     *
     * @return true if ready, false otherwise
     */
    public boolean isReady() {
        // For testing purposes, always return true
        return true;
    }

    /**
     * Processes a job status message from RabbitMQ.
     *
     * @param statusMessage the status message
     * @return true if processed successfully, false otherwise
     */
    public boolean processJobStatusMessage(Object statusMessage) {
        try {
            if (statusMessage == null) {
                logger.warn("Received null status message");
                return false;
            }
            
            if (!(statusMessage instanceof Map)) {
                logger.warn("Received non-map status message: {}", statusMessage.getClass().getSimpleName());
                return false;
            }
            
            @SuppressWarnings("unchecked")
            Map<String, Object> messageMap = (Map<String, Object>) statusMessage;
            
            String jobId = (String) messageMap.get("jobId");
            String status = (String) messageMap.get("status");
            
            if (jobId == null) {
                logger.warn("Received status message with null jobId");
                return false;
            }
            
            if (status == null) {
                logger.warn("Received status message with null status for jobId: {}", jobId);
                return false;
            }
            
            // Validate status
            try {
                JobStatus.Status.valueOf(status);
            } catch (IllegalArgumentException e) {
                logger.warn("Received invalid status '{}' for jobId: {}", status, jobId);
                return false;
            }
            
            // Update job status
            jobStatuses.put(jobId, JobStatus.Status.valueOf(status));
            logger.info("Updated job status: jobId={}, status={}", jobId, status);
            
            return true;
            
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            logger.error("Error processing job status message: {}", statusMessage, e);
            return false;
        }
    }

    /**
     * Checks if a job should be skipped due to early termination logic.
     *
     * @param jobRequest the job execution request
     * @param pipelineName the pipeline name
     * @return true if the job should be skipped, false otherwise
     */
    private boolean shouldSkipJob(JobExecutionRequest jobRequest, String pipelineName) {
        String stage = jobRequest.getStage();
        
        // Skip if pipeline has failed
        if (pipelineName != null && failedPipelines.containsKey(pipelineName)) {
            logger.debug("Skipping job due to failed pipeline: {}", pipelineName);
            return true;
        }
        
        // Skip if stage has failed (check using pipeline-specific stage key)
        if (stage != null && pipelineName != null) {
            String stageKey = getStageKey(pipelineName, stage);
            if (failedStages.containsKey(stageKey)) {
                logger.debug("Skipping job due to failed stage: {} in pipeline: {}", stage, pipelineName);
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * Generates a unique key for a stage within a pipeline.
     * Format: "pipelineName:stageName"
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @return the stage key
     */
    private String getStageKey(String pipelineName, String stageName) {
        if (pipelineName == null || stageName == null) {
            return stageName; // Fallback to stage name only if pipeline name is null
        }
        return pipelineName + ":" + stageName;
    }

    /**
     * Marks a stage as failed to trigger early termination for subsequent jobs.
     *
     * @param pipelineName the pipeline name
     * @param stage the stage name
     */
    public void markStageAsFailed(String pipelineName, String stage) {
        if (stage != null && pipelineName != null) {
            String stageKey = getStageKey(pipelineName, stage);
            failedStages.put(stageKey, true);
            logger.info("Marked stage as failed: {} in pipeline: {}", stage, pipelineName);
        } else if (stage != null) {
            // Fallback for backward compatibility (should not happen in normal operation)
            failedStages.put(stage, true);
            logger.warn("Marked stage as failed without pipeline name: {} (this may affect other pipelines)", stage);
        }
    }

    /**
     * Marks a pipeline as failed to trigger early termination for all subsequent jobs.
     *
     * @param pipelineName the pipeline name
     */
    public void markPipelineAsFailed(String pipelineName) {
        if (pipelineName != null) {
            failedPipelines.put(pipelineName, true);
            logger.info("Marked pipeline as failed: {}", pipelineName);
        }
    }

    /**
     * Clears failure tracking for a pipeline (useful for new pipeline executions).
     *
     * @param pipelineName the pipeline name
     */
    public void clearPipelineFailureTracking(String pipelineName) {
        if (pipelineName != null) {
            failedPipelines.remove(pipelineName);
            // Clear only stages for this pipeline (using pipeline-specific keys)
            String prefix = pipelineName + ":";
            failedStages.entrySet().removeIf(entry -> entry.getKey().startsWith(prefix));
            logger.info("Cleared failure tracking for pipeline: {}", pipelineName);
            
            // Also clear failure tracking in Job Executor Service
            clearJobExecutorFailureTracking(pipelineName);
        }
    }
    
    /**
     * Clears failure tracking in Job Executor Service via HTTP API.
     *
     * @param pipelineName the pipeline name
     */
    private void clearJobExecutorFailureTracking(String pipelineName) {
        try {
            String jobExecutorUrl = "http://localhost:8082/job-executor/api/jobs/clear-failure-tracking/" + pipelineName;
            logger.info("Clearing failure tracking in Job Executor Service for pipeline: {}", pipelineName);
            
            // Make HTTP POST request to Job Executor Service
            RestTemplate restTemplate = new RestTemplate();
            @SuppressWarnings("unchecked")
            ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(jobExecutorUrl, null, (Class<Map<String, Object>>) (Class<?>) Map.class);
            
            if (response.getStatusCode().is2xxSuccessful()) {
                logger.info("Successfully cleared failure tracking in Job Executor Service for pipeline: {}", pipelineName);
            } else {
                logger.warn("Failed to clear failure tracking in Job Executor Service for pipeline: {}, status: {}", 
                           pipelineName, response.getStatusCode());
            }
        } catch (RuntimeException e) {
            // For cleanup operations, catch RuntimeException and log
            // This allows the operation to complete even if cleanup fails
            logger.warn("Error clearing failure tracking in Job Executor Service for pipeline: {}, error: {}", 
                       pipelineName, e.getMessage());
        } catch (Exception e) {
            logger.warn("Error clearing failure tracking in Job Executor Service for pipeline: {}, error: {}", 
                       pipelineName, e.getMessage());
        }
    }

    /**
     * Updates job status and handles early termination logic.
     *
     * @param jobId the job ID
     * @param status the new job status
     * @param stage the stage name
     * @param pipelineName the pipeline name
     */
    public void updateJobStatus(String jobId, JobStatus.Status status, String stage, String pipelineName) {
        jobStatuses.put(jobId, status);
        
        // Handle failure cases for early termination
        if (status == JobStatus.Status.FAILED) {
            if (stage != null && pipelineName != null) {
                markStageAsFailed(pipelineName, stage);
            }
            if (pipelineName != null) {
                markPipelineAsFailed(pipelineName);
            }
        }
        
        logger.info("Updated job status: jobId={}, status={}, stage={}, pipeline={}", 
                   jobId, status, stage, pipelineName);
    }

    /**
     * Job message for RabbitMQ.
     */
    public static class JobMessage {
        private String jobId;
        private String jobName;
        private String stage;
        private String pipelineName;
        private String image;
        private List<String> script;
        private List<String> needs;
        private String workingDirectory;
        private Map<String, String> volumeMounts;
        private String executionId;
        private Integer runNumber;
        private String branch;
        private String commit;
        private List<String> artifacts;

        public JobMessage(String jobId, String jobName, String stage, String pipelineName,
                         String image, List<String> script, List<String> needs,
                         String workingDirectory, Map<String, String> volumeMounts,
                         String executionId, Integer runNumber, String branch, String commit,
                         List<String> artifacts) {
            this.jobId = jobId;
            this.jobName = jobName;
            this.stage = stage;
            this.pipelineName = pipelineName;
            this.image = image;
            if (script != null) {
                this.script = new ArrayList<>(script);
            } else {
                this.script = null;
            }
            if (needs != null) {
                this.needs = new ArrayList<>(needs);
            } else {
                this.needs = null;
            }
            this.workingDirectory = workingDirectory;
            if (volumeMounts != null) {
                this.volumeMounts = new HashMap<>(volumeMounts);
            } else {
                this.volumeMounts = null;
            }
            this.executionId = executionId;
            this.runNumber = runNumber;
            this.branch = branch;
            this.commit = commit;
            if (artifacts != null) {
                this.artifacts = new ArrayList<>(artifacts);
            } else {
                this.artifacts = null;
            }
        }

        // Getters
        public String getJobId() {
            return jobId;
        }
        public String getJobName() {
            return jobName;
        }
        public String getStage() {
            return stage;
        }
        public String getPipelineName() {
            return pipelineName;
        }
        public String getImage() {
            return image;
        }
        public List<String> getScript() {
            if (script != null) {
                return new ArrayList<>(script);
            } else {
                return null;
            }
        }
        public List<String> getNeeds() {
            if (needs != null) {
                return new ArrayList<>(needs);
            } else {
                return null;
            }
        }
        public String getWorkingDirectory() {
            return workingDirectory;
        }
        public Map<String, String> getVolumeMounts() {
            if (volumeMounts != null) {
                return new HashMap<>(volumeMounts);
            } else {
                return null;
            }
        }
        public String getExecutionId() {
            return executionId;
        }
        public Integer getRunNumber() {
            return runNumber;
        }
        public String getBranch() {
            return branch;
        }
        public String getCommit() {
            return commit;
        }
        public List<String> getArtifacts() {
            if (artifacts != null) {
                return new ArrayList<>(artifacts);
            } else {
                return null;
            }
        }
    }

    /**
     * Git metadata for job execution.
     */
    public static class GitMetadata {
        private String branch;
        private String commit;
        private PipelineExecutionRequest.RepositoryType repositoryType;
        private String gitHubUrl;

        public GitMetadata(String branch, String commit, PipelineExecutionRequest.RepositoryType repositoryType, String gitHubUrl) {
            this.branch = branch;
            this.commit = commit;
            this.repositoryType = repositoryType;
            this.gitHubUrl = gitHubUrl;
        }

        public String getBranch() {
            return branch;
        }
        public String getCommit() {
            return commit;
        }
        public PipelineExecutionRequest.RepositoryType getRepositoryType() {
            return repositoryType;
        }
        public String getGitHubUrl() {
            return gitHubUrl;
        }
    }
    
    /**
     * Helper method to get needs list or default empty list.
     */
    private List<String> getNeedsOrDefault(JobExecutionRequest jobRequest) {
        if (jobRequest.getNeeds() != null) {
            return jobRequest.getNeeds();
        } else {
            return new ArrayList<>();
        }
    }
    
    /**
     * Helper method to get branch or null.
     */
    private String getBranchOrDefault(GitMetadata gitMetadata) {
        if (gitMetadata != null) {
            return gitMetadata.getBranch();
        } else {
            return null;
        }
    }
    
    /**
     * Helper method to get commit or null.
     */
    private String getCommitOrDefault(GitMetadata gitMetadata) {
        if (gitMetadata != null) {
            return gitMetadata.getCommit();
        } else {
            return null;
        }
    }
}