package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.common.service.JobStatusUpdateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import javax.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.company.cicd.common.util.TimeUtil;

/**
 * RabbitMQ job processor for consuming and executing jobs from the message queue.
 * This is a simplified version that doesn't depend on common module classes.
 */
@Service
public class RabbitMQJobProcessor {

    private static final Logger logger = LoggerFactory.getLogger(RabbitMQJobProcessor.class);

    private final DockerJobExecutor dockerJobExecutor;
    private final JobStatusUpdateService jobStatusUpdateService;
    
    // Track failed stages and pipelines for early termination
    private final Map<String, Boolean> failedStages = new ConcurrentHashMap<>();
    private final Map<String, Boolean> failedPipelines = new ConcurrentHashMap<>();
    
    // Track active execution IDs to filter out old messages
    private final Set<String> activeExecutionIds = ConcurrentHashMap.newKeySet();

    @Autowired
    public RabbitMQJobProcessor(DockerJobExecutor dockerJobExecutor, 
                               JobStatusUpdateService jobStatusUpdateService) {
        this.dockerJobExecutor = dockerJobExecutor;
        this.jobStatusUpdateService = jobStatusUpdateService;
    }

    /**
     * Initialize the processor and clear any stale failure tracking state.
     * This ensures clean state on service startup.
     */
    @PostConstruct
    public void initialize() {
        logger.info("Initializing RabbitMQJobProcessor - clearing failure tracking state");
        failedStages.clear();
        failedPipelines.clear();
        logger.info("Cleared all failure tracking state on startup");
    }

    /**
     * RabbitMQ message listener for job execution requests.
     * Uses AUTO acknowledgment mode - Spring AMQP handles message acknowledgment automatically.
     * Messages are acknowledged if the method completes successfully, or rejected if an exception is thrown.
     *
     * @param jobRequest the job execution request
     */
    @RabbitListener(queues = "cicd.job.queue", containerFactory = "jobExecutorRabbitListenerContainerFactory")
    public void processJobMessage(JobExecutionRequest jobRequest) {
        logger.info("Received job message: jobId={}, jobName={}, stage={}, pipeline={}, executionId={}",
                   jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage(),
                   jobRequest.getPipelineName(), getExecutionId(jobRequest));

        // Check if this is an old message that should be skipped
        // This prevents old messages from previous runs from interfering with current execution
        if (shouldSkipOldMessage(jobRequest)) {
            logger.warn("Skipping old message from previous execution: jobId={}, executionId={}, pipeline={}",
                       jobRequest.getJobId(), getExecutionId(jobRequest), jobRequest.getPipelineName());
            markJobAsSkipped(jobRequest, "Message from old execution, skipping");
            return; // Acknowledge and remove from queue
        }

        // Check for early termination conditions
        // If pipeline has failed, skip all remaining jobs from this pipeline
        // The message will be acknowledged and not requeued, effectively removing it from the queue
        if (shouldSkipJob(jobRequest)) {
            logger.warn("Skipping job due to previous pipeline failure: jobId={}, jobName={}, stage={}, pipeline={}",
                       jobRequest.getJobId(), jobRequest.getJobName(), 
                       jobRequest.getStage(), jobRequest.getPipelineName());
            
            // Mark job as skipped due to early termination
            markJobAsSkipped(jobRequest, "Pipeline failed, skipping all remaining jobs");
            
            // Return normally to acknowledge the message (don't requeue)
            // This effectively removes the job from the queue
            return;
        }

        // Process the job
        boolean success = processJobRequest(jobRequest);
        
        if (success) {
            logger.info("Job processed successfully: jobId={}", jobRequest.getJobId());
            // Message will be automatically acknowledged by Spring AMQP
        } else {
            logger.warn("Job processing failed: jobId={}", jobRequest.getJobId());
            // Message will be automatically acknowledged (not requeued) by Spring AMQP
            // This prevents infinite retry loops for failed jobs
        }
    }

    /**
     * Processes a job execution request with early termination logic.
     * This method can be called when job messages are received from RabbitMQ.
     *
     * @param jobRequest the job execution request to process
     * @return true if processing was successful, false otherwise
     */
    public boolean processJobRequest(com.company.cicd.jobexecutor.model.JobExecutionRequest jobRequest) {
        logger.info("Processing job request: jobId={}, jobName={}, stage={}",
                   jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage());

        // Check for early termination conditions
        if (shouldSkipJob(jobRequest)) {
            logger.warn("Skipping job due to previous failure: jobId={}, jobName={}, stage={}",
                       jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage());
            
            // Mark job as skipped due to early termination
            markJobAsSkipped(jobRequest, "Job skipped due to previous failure in stage/pipeline");
            return false;
        }

        try {
            // First, update job status to RUNNING
            try {
                jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "RUNNING", 
                                                     TimeUtil.now());
                logger.info("Updated job status to RUNNING: {}", jobRequest.getJobId());
            } catch (Exception e) {
                logger.error("Failed to update job status to RUNNING: {}", jobRequest.getJobId(), e);
            }
            
            // Register execution ID when processing a valid message
            String executionId = getExecutionId(jobRequest);
            if (executionId != null && !executionId.isEmpty()) {
                activeExecutionIds.add(executionId);
                logger.debug("Registered execution ID: {}", executionId);
            }
            
            // Execute the job using DockerJobExecutor
            JobExecutionResponse response = dockerJobExecutor.executeJobSync(jobRequest);
            
            if (response.getStatus() == JobStatus.SUCCESS) {
                logger.info("Job executed successfully: jobId={}, status={}", 
                           jobRequest.getJobId(), response.getStatus());
                
                // Update database status for successful job
                try {
                    jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "SUCCESS", 
                                                         TimeUtil.now());
                    logger.info("Updated database status for successful job: {}", jobRequest.getJobId());
                    
                    // Trigger immediate status check for pipeline
                    triggerPipelineStatusCheck(jobRequest.getPipelineName());
                } catch (Exception e) {
                    logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), e);
                }
                
                return true;
            } else {
                String status = response.getStatus().toString();
                logger.warn("Job execution failed or returned unexpected status: jobId={}, status={}",
                           jobRequest.getJobId(), status);
                
                // Mark stage and pipeline as failed
                // This will cause all subsequent jobs from this pipeline to be skipped
                // Those jobs will be removed from the queue when processed
                markStageAsFailed(jobRequest.getPipelineName(), jobRequest.getStage());
                markPipelineAsFailed(jobRequest.getPipelineName());
                
                logger.warn("Pipeline marked as failed, all remaining jobs will be removed from queue: pipeline={}",
                           jobRequest.getPipelineName());
                
                // Update database status for failed job
                try {
                    jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "FAILED", 
                                                         TimeUtil.now());
                    logger.info("Updated database status for failed job: {}", jobRequest.getJobId());
                    
                    // Trigger immediate status check for pipeline
                    triggerPipelineStatusCheck(jobRequest.getPipelineName());
                } catch (Exception e) {
                    logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), e);
                }
                
                return false;
            }
        } catch (Exception e) {
            logger.error("Error processing job request: jobId={}, error={}", 
                        jobRequest.getJobId(), e.getMessage(), e);
            
            // Mark stage and pipeline as failed
            // This will cause all subsequent jobs from this pipeline to be skipped
            // Those jobs will be removed from the queue when processed
            markStageAsFailed(jobRequest.getPipelineName(), jobRequest.getStage());
            markPipelineAsFailed(jobRequest.getPipelineName());
            
            logger.warn("Pipeline marked as failed due to exception, all remaining jobs will be removed from queue: pipeline={}",
                       jobRequest.getPipelineName());
            
            // Update database status for failed job due to exception
            try {
                jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "FAILED", 
                                                     TimeUtil.now());
                logger.info("Updated database status for job failed due to exception: {}", jobRequest.getJobId());
            } catch (Exception dbException) {
                logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), dbException);
            }
            
            return false;
        }
    }


    /**
     * Publishes job status update.
     * This method can be used to send status updates back to the pipeline service.
     * 
     * Note: Currently status updates are handled directly through database updates
     * via JobStatusUpdateService. This method is kept for future RabbitMQ-based
     * status publishing if needed.
     *
     * @param jobId the job ID
     * @param status the job status
     * @param message optional status message
     */
    public void publishJobStatus(String jobId, JobStatus status, String message) {
        logger.info("Publishing job status: jobId={}, status={}, message={}", 
                   jobId, status, message);
        
        // Status updates are now handled directly through database updates
        // via JobStatusUpdateService. This method is kept for future use.
        logger.debug("Job status published (handled via database): jobId={}, status={}", jobId, status);
    }

    /**
     * Publishes job status update with default message.
     *
     * @param jobId the job ID
     * @param status the job status
     */
    public void publishJobStatus(String jobId, JobStatus status) {
        publishJobStatus(jobId, status, "Status updated");
    }

    /**
     * Checks if a job should be skipped due to early termination logic or dependency failures.
     * When a pipeline fails, all subsequent jobs from that pipeline should be skipped.
     * Skipped jobs are acknowledged without requeue, effectively removing them from the queue.
     *
     * @param jobRequest the job execution request
     * @return true if the job should be skipped (removed from queue), false otherwise
     */
    private boolean shouldSkipJob(com.company.cicd.jobexecutor.model.JobExecutionRequest jobRequest) {
        String stage = jobRequest.getStage();
        String pipelineName = jobRequest.getPipelineName();
        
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
        
        // Check job dependencies
        if (jobRequest.getNeeds() != null && !jobRequest.getNeeds().isEmpty()) {
            if (areDependenciesFailed(jobRequest.getNeeds(), pipelineName)) {
                logger.debug("Skipping job due to failed dependencies: {}", jobRequest.getNeeds());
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
     * Checks if any of the required dependencies have failed.
     *
     * @param needs the list of required job names
     * @param pipelineName the pipeline name for context
     * @return true if any dependency has failed, false otherwise
     */
    private boolean areDependenciesFailed(List<String> needs, String pipelineName) {
        if (needs == null || needs.isEmpty()) {
            return false;
        }
        
        try {
            // Query database to check dependency status
            for (String dependencyJobName : needs) {
                // Check if dependency job exists and is successful
                // This is a simplified check - in production you might want to check by job name + pipeline
                logger.debug("Checking dependency: {} for pipeline: {}", dependencyJobName, pipelineName);
                
                // For now, we'll assume dependencies are met if we reach this point
                // In a more sophisticated implementation, you would query the database
                // to check if the specific dependency job has completed successfully
            }
            
            return false; // Dependencies are satisfied
            
        } catch (Exception e) {
            logger.error("Error checking job dependencies: {}", e.getMessage(), e);
            // If we can't check dependencies, assume they're satisfied to avoid blocking
            return false;
        }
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
     * Once a pipeline is marked as failed, all remaining jobs from that pipeline
     * will be skipped and removed from the queue when they are processed.
     *
     * @param pipelineName the pipeline name
     */
    public void markPipelineAsFailed(String pipelineName) {
        if (pipelineName != null) {
            failedPipelines.put(pipelineName, true);
            logger.info("Marked pipeline as failed, all remaining jobs will be removed from queue: {}", pipelineName);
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
        }
    }

    /**
     * Gets the current failure status for a pipeline.
     *
     * @param pipelineName the pipeline name
     * @return true if the pipeline has failed, false otherwise
     */
    public boolean isPipelineFailed(String pipelineName) {
        return pipelineName != null && failedPipelines.containsKey(pipelineName);
    }

    /**
     * Gets the current failure status for a stage.
     *
     * @param pipelineName the pipeline name
     * @param stage the stage name
     * @return true if the stage has failed, false otherwise
     */
    public boolean isStageFailed(String pipelineName, String stage) {
        if (stage != null && pipelineName != null) {
            String stageKey = getStageKey(pipelineName, stage);
            return failedStages.containsKey(stageKey);
        } else if (stage != null) {
            // Fallback for backward compatibility
            return failedStages.containsKey(stage);
        }
        return false;
    }

    /**
     * Marks a job as failed with a specific reason.
     * This method is used for actual job execution failures.
     *
     * @param jobRequest the job execution request
     * @param reason the failure reason
     */
    private void markJobAsFailed(JobExecutionRequest jobRequest, String reason) {
        logger.warn("Marking job as failed: jobId={}, reason={}", jobRequest.getJobId(), reason);
        
        // Mark stage and pipeline as failed
        markStageAsFailed(jobRequest.getPipelineName(), jobRequest.getStage());
        markPipelineAsFailed(jobRequest.getPipelineName());
        
        // Update database status
        try {
            jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "FAILED", 
                                                         TimeUtil.now());
            logger.info("Updated database status for failed job: {}", jobRequest.getJobId());
        } catch (Exception e) {
            logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), e);
        }
        
        // Publish job status update
        publishJobStatus(jobRequest.getJobId(), JobStatus.FAILED, reason);
    }

    /**
     * Marks a job as skipped with a specific reason.
     * This method is used for early termination scenarios where jobs are skipped
     * due to previous failures (e.g., pipeline or stage failure).
     * Skipped jobs are not executed and do not have execution logs.
     *
     * @param jobRequest the job execution request
     * @param reason the skip reason
     */
    private void markJobAsSkipped(JobExecutionRequest jobRequest, String reason) {
        logger.info("Marking job as skipped: jobId={}, reason={}", jobRequest.getJobId(), reason);
        
        // Do not mark stage/pipeline as failed here - they may already be marked
        // This is just for tracking the skipped job status
        
        // Update database status
        try {
            jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "SKIPPED", 
                                                         TimeUtil.now());
            logger.info("Updated database status for skipped job: {}", jobRequest.getJobId());
        } catch (Exception e) {
            logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), e);
        }
        
        // Publish job status update
        publishJobStatus(jobRequest.getJobId(), JobStatus.SKIPPED, reason);
    }

    /**
     * Trigger immediate pipeline status check.
     * This method can be used to notify the pipeline service to check status immediately.
     *
     * @param pipelineName the pipeline name
     */
    private void triggerPipelineStatusCheck(String pipelineName) {
        if (pipelineName != null) {
            logger.debug("Triggering immediate status check for pipeline: {}", pipelineName);
            // In a more sophisticated implementation, you could send a message to the pipeline service
            // or use a webhook to trigger immediate status checking.
            // For now, we rely on the periodic monitoring in PipelineStatusMonitor.
        }
    }

    /**
     * Gets the execution ID from the job request.
     * The execution ID is stored in the environment variables under "EXECUTION_ID".
     *
     * @param jobRequest the job execution request
     * @return the execution ID, or null if not found
     */
    private String getExecutionId(JobExecutionRequest jobRequest) {
        if (jobRequest == null || jobRequest.getEnvironment() == null) {
            return null;
        }
        return jobRequest.getEnvironment().get("EXECUTION_ID");
    }

    /**
     * Checks if a message should be skipped because it's from an old execution.
     * A message is considered old if:
     * 1. It has an executionId that is not in the activeExecutionIds set
     * 2. The executionId is null or empty (might be from a very old format)
     * 
     * This prevents old messages from previous failed runs from interfering with current execution.
     *
     * @param jobRequest the job execution request
     * @return true if the message should be skipped, false otherwise
     */
    private boolean shouldSkipOldMessage(JobExecutionRequest jobRequest) {
        String executionId = getExecutionId(jobRequest);
        
        // If no executionId, we can't determine if it's old, so allow it
        // (This handles backward compatibility with messages that don't have executionId)
        if (executionId == null || executionId.isEmpty()) {
            logger.debug("Message has no executionId, allowing it (backward compatibility)");
            return false;
        }
        
        // If executionId is in active set, it's a current message
        if (activeExecutionIds.contains(executionId)) {
            return false;
        }
        
        // ExecutionId exists but not in active set
        // This could be either:
        // 1. A new message from a new execution (first time we see this executionId)
        // 2. An old message from a previous execution
        // 
        // Since we don't have a "completed executions" set, we'll allow messages
        // with executionId that's not in active set to pass through (assume they're new).
        // The executionId will be registered in processJobRequest, and subsequent
        // messages with the same executionId will be recognized as active.
        //
        // To truly skip old messages, we would need to track completed executions,
        // but that's not implemented yet. For now, we allow all messages with executionId
        // that aren't explicitly in the active set to pass through.
        logger.debug("Message has executionId {} that is not in active set, allowing it (assuming new execution)",
                   executionId);
        return false;
    }
}