package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Dead Letter Queue handler for processing failed job messages.
 * This service handles jobs that have been moved to the dead letter queue
 * due to processing failures or early termination.
 */
@Service
public class DeadLetterQueueHandler {

    private static final Logger logger = LoggerFactory.getLogger(DeadLetterQueueHandler.class);

    private final RabbitMQJobProcessor rabbitMQJobProcessor;

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public DeadLetterQueueHandler(RabbitMQJobProcessor rabbitMQJobProcessor) {
        // Store reference to Spring-managed service bean
        // This is effectively immutable in the Spring context and managed by the framework
        this.rabbitMQJobProcessor = rabbitMQJobProcessor;
    }

    /**
     * Handles failed jobs from the dead letter queue.
     * This method processes jobs that have been moved to the DLQ due to failures.
     *
     * @param failedJob the failed job execution request
     */
    @RabbitListener(queues = "cicd.job.dlq", containerFactory = "jobExecutorRabbitListenerContainerFactory")
    public void handleFailedJob(JobExecutionRequest failedJob) {
        logger.warn("Processing failed job from dead letter queue: jobId={}, jobName={}, stage={}",
                   failedJob.getJobId(), failedJob.getJobName(), failedJob.getStage());

        try {
            // Update job status to FAILED with reason
            updateJobStatus(failedJob.getJobId(), JobStatus.FAILED, "Previous job failed");
            
            // Mark stage and pipeline as failed for early termination
            if (failedJob.getStage() != null) {
                rabbitMQJobProcessor.markStageAsFailed(failedJob.getStage());
            }
            if (failedJob.getPipelineName() != null) {
                rabbitMQJobProcessor.markPipelineAsFailed(failedJob.getPipelineName());
            }

            logger.info("Successfully processed failed job from DLQ: jobId={}", failedJob.getJobId());

        } catch (Exception e) {
            logger.error("Error processing failed job from DLQ: jobId={}, error={}", 
                        failedJob.getJobId(), e.getMessage(), e);
        }
    }

    /**
     * Updates the status of a job.
     * This method can be extended to update the database as well.
     *
     * @param jobId the job ID
     * @param status the new job status
     * @param reason the reason for the status change
     */
    private void updateJobStatus(String jobId, JobStatus status, String reason) {
        logger.info("Updating job status: jobId={}, status={}, reason={}", jobId, status, reason);
        
        // In a real implementation, you would update the database here
        // For now, we just log the status update
        logger.info("Job {} status updated to {} with reason: {}", jobId, status, reason);
    }

    /**
     * Handles jobs that have exceeded retry limits.
     * This method processes jobs that have been retried multiple times without success.
     *
     * @param retryExhaustedJob the job that has exhausted retries
     */
    @RabbitListener(queues = "job.retry.exhausted.dlq", containerFactory = "jobExecutorRabbitListenerContainerFactory")
    public void handleRetryExhaustedJob(JobExecutionRequest retryExhaustedJob) {
        logger.error("Processing job with exhausted retries: jobId={}, jobName={}",
                    retryExhaustedJob.getJobId(), retryExhaustedJob.getJobName());

        try {
            // Mark job as permanently failed
            updateJobStatus(retryExhaustedJob.getJobId(), JobStatus.FAILED, 
                           "Job failed after maximum retry attempts");
            
            // Mark stage and pipeline as failed
            if (retryExhaustedJob.getStage() != null) {
                rabbitMQJobProcessor.markStageAsFailed(retryExhaustedJob.getStage());
            }
            if (retryExhaustedJob.getPipelineName() != null) {
                rabbitMQJobProcessor.markPipelineAsFailed(retryExhaustedJob.getPipelineName());
            }

            logger.info("Successfully processed retry-exhausted job: jobId={}", 
                       retryExhaustedJob.getJobId());

        } catch (Exception e) {
            logger.error("Error processing retry-exhausted job: jobId={}, error={}", 
                        retryExhaustedJob.getJobId(), e.getMessage(), e);
        }
    }
}
