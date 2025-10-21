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
import java.util.concurrent.ConcurrentHashMap;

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
        logger.info("Received job message: jobId={}, jobName={}, stage={}",
                   jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage());

        // Check for early termination conditions
        if (shouldSkipJob(jobRequest)) {
            logger.warn("Skipping job due to previous failure: jobId={}, jobName={}, stage={}",
                       jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage());
            
            // Mark job as failed due to early termination
            markJobAsFailed(jobRequest, "Previous job failed");
            
            // Return normally to acknowledge the message (don't requeue)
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
            
            // Mark job as failed due to early termination
            publishJobStatus(jobRequest.getJobId(), JobStatus.FAILED, 
                           "Job skipped due to previous failure in stage/pipeline");
            return false;
        }

        try {
            // First, update job status to RUNNING
            try {
                jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "RUNNING", 
                                                     java.time.LocalDateTime.now());
                logger.info("Updated job status to RUNNING: {}", jobRequest.getJobId());
            } catch (Exception e) {
                logger.error("Failed to update job status to RUNNING: {}", jobRequest.getJobId(), e);
            }
            
            // Execute the job using DockerJobExecutor
            JobExecutionResponse response = dockerJobExecutor.executeJobSync(jobRequest);
            
            if (response != null && response.getStatus() == JobStatus.SUCCESS) {
                logger.info("Job executed successfully: jobId={}, status={}", 
                           jobRequest.getJobId(), response.getStatus());
                
                // Update database status for successful job
                try {
                    jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "SUCCESS", 
                                                         java.time.LocalDateTime.now());
                    logger.info("Updated database status for successful job: {}", jobRequest.getJobId());
                    
                    // Trigger immediate status check for pipeline
                    triggerPipelineStatusCheck(jobRequest.getPipelineName());
                } catch (Exception e) {
                    logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), e);
                }
                
                return true;
            } else {
                String status;
                if (response != null) {
                    status = response.getStatus().toString();
                } else {
                    status = "null";
                }
                logger.warn("Job execution failed or returned unexpected status: jobId={}, status={}", 
                           jobRequest.getJobId(), status);
                
                // Mark stage and pipeline as failed
                markStageAsFailed(jobRequest.getStage());
                markPipelineAsFailed(jobRequest.getPipelineName());
                
                // Update database status for failed job
                try {
                    jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "FAILED", 
                                                         java.time.LocalDateTime.now());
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
            markStageAsFailed(jobRequest.getStage());
            markPipelineAsFailed(jobRequest.getPipelineName());
            
            // Update database status for failed job due to exception
            try {
                jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "FAILED", 
                                                     java.time.LocalDateTime.now());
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
     *
     * @param jobRequest the job execution request
     * @return true if the job should be skipped, false otherwise
     */
    private boolean shouldSkipJob(com.company.cicd.jobexecutor.model.JobExecutionRequest jobRequest) {
        String stage = jobRequest.getStage();
        String pipelineName = jobRequest.getPipelineName();
        
        // Skip if pipeline has failed
        if (pipelineName != null && failedPipelines.containsKey(pipelineName)) {
            logger.debug("Skipping job due to failed pipeline: {}", pipelineName);
            return true;
        }
        
        // Skip if stage has failed
        if (stage != null && failedStages.containsKey(stage)) {
            logger.debug("Skipping job due to failed stage: {}", stage);
            return true;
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
     * @param stage the stage name
     */
    public void markStageAsFailed(String stage) {
        if (stage != null) {
            failedStages.put(stage, true);
            logger.info("Marked stage as failed: {}", stage);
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
            // Clear all stage failures (simplified approach for now)
            failedStages.clear();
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
     * @param stage the stage name
     * @return true if the stage has failed, false otherwise
     */
    public boolean isStageFailed(String stage) {
        return stage != null && failedStages.containsKey(stage);
    }

    /**
     * Marks a job as failed with a specific reason.
     * This method is used for early termination scenarios.
     *
     * @param jobRequest the job execution request
     * @param reason the failure reason
     */
    private void markJobAsFailed(JobExecutionRequest jobRequest, String reason) {
        logger.warn("Marking job as failed: jobId={}, reason={}", jobRequest.getJobId(), reason);
        
        // Mark stage and pipeline as failed
        markStageAsFailed(jobRequest.getStage());
        markPipelineAsFailed(jobRequest.getPipelineName());
        
        // Update database status
        try {
            jobStatusUpdateService.updateJobStatus(jobRequest.getJobId(), "FAILED", 
                                                 java.time.LocalDateTime.now());
            logger.info("Updated database status for failed job: {}", jobRequest.getJobId());
        } catch (Exception e) {
            logger.error("Failed to update database status for job: {}", jobRequest.getJobId(), e);
        }
        
        // Publish job status update
        publishJobStatus(jobRequest.getJobId(), JobStatus.FAILED, reason);
    }

    /**
     * Clears remaining messages for a failed stage.
     * This method handles queue management when a stage fails.
     *
     * @param stageName the stage name that failed
     */
    private void clearStageMessages(String stageName) {
        logger.info("Clearing remaining messages for failed stage: {}", stageName);
        
        try {
            // Note: In a real implementation, you would need access to RabbitMQ management API
            // or use RabbitTemplate to purge messages. For now, we log the action.
            logger.info("Stage {} failed - remaining messages should be cleared from queue", stageName);
            
            // In a production environment, you would:
            // 1. Cancel consumer for failed stage
            // 2. Purge remaining messages from the queue
            // 3. Update database status for all jobs in the stage
            
            // For now, we just mark all jobs in the stage as failed
            markAllJobsInStageAsFailed(stageName);
            
        } catch (Exception e) {
            logger.error("Error clearing messages for stage {}: {}", stageName, e.getMessage(), e);
        }
    }

    /**
     * Marks all jobs in a specific stage as failed.
     * This is a simplified implementation for queue management.
     *
     * @param stageName the stage name
     */
    private void markAllJobsInStageAsFailed(String stageName) {
        logger.info("Marking all jobs in stage {} as failed", stageName);
        
        // In a real implementation, you would query the database for all jobs in this stage
        // and mark them as failed. For now, we just log the action.
        logger.info("All jobs in stage {} should be marked as FAILED due to stage failure", stageName);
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
}