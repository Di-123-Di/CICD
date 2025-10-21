package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.common.service.JobStatusUpdateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;
import com.rabbitmq.client.Channel;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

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
     * RabbitMQ message listener for job execution requests with message acknowledgment.
     * This method handles message acknowledgment based on early termination logic.
     *
     * @param jobRequest the job execution request
     * @param channel the RabbitMQ channel for acknowledgment
     * @param deliveryTag the message delivery tag
     */
    @RabbitListener(queues = "cicd.job.queue", containerFactory = "jobExecutorRabbitListenerContainerFactory")
    public void processJobMessage(JobExecutionRequest jobRequest, 
                                Channel channel, 
                                @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        logger.info("Received job message: jobId={}, jobName={}, stage={}",
                   jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage());

        try {
            // Check for early termination conditions
            if (shouldSkipJob(jobRequest)) {
                logger.warn("Skipping job due to previous failure: jobId={}, jobName={}, stage={}",
                           jobRequest.getJobId(), jobRequest.getJobName(), jobRequest.getStage());
                
                // Reject message without requeueing
                channel.basicNack(deliveryTag, false, false);
                
                // Mark job as failed due to early termination
                markJobAsFailed(jobRequest, "Previous job failed");
                return;
            }

            // Process the job
            boolean success = processJobRequest(jobRequest);
            
            if (success) {
                // Acknowledge successful processing
                channel.basicAck(deliveryTag, false);
                logger.info("Job processed successfully and acknowledged: jobId={}", jobRequest.getJobId());
            } else {
                // Reject failed processing without requeueing
                channel.basicNack(deliveryTag, false, false);
                logger.warn("Job processing failed and rejected: jobId={}", jobRequest.getJobId());
            }
            
        } catch (Exception e) {
            logger.error("Error processing job message: jobId={}, error={}", 
                        jobRequest.getJobId(), e.getMessage(), e);
            
            try {
                // Reject message on exception
                channel.basicNack(deliveryTag, false, false);
            } catch (IOException ioException) {
                logger.error("Failed to reject message: {}", ioException.getMessage());
            }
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
     * Checks if a job should be skipped due to early termination logic.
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
        
        return false;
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
}