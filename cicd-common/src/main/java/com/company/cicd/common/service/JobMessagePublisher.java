package com.company.cicd.common.service;

import com.company.cicd.common.message.JobMessage;
import com.company.cicd.common.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Service for publishing job messages to RabbitMQ.
 * Handles job queuing and message routing for asynchronous job execution.
 */
@Service
public class JobMessagePublisher {

    private static final Logger logger = LoggerFactory.getLogger(JobMessagePublisher.class);
    
    // Constants for magic numbers
    private static final int RETRY_DELAY_MS = 1000;

    private final RabbitTemplate rabbitTemplate;

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobMessagePublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Publishes a job message to the job execution queue.
     *
     * @param jobMessage the job message to publish
     * @return true if published successfully, false otherwise
     */
    public boolean publishJob(JobMessage jobMessage) {
        try {
            // Set message metadata if not already set
            if (jobMessage.getMessageId() == null) {
                jobMessage.setMessageId(UUID.randomUUID().toString());
            }
            if (jobMessage.getCorrelationId() == null) {
                jobMessage.setCorrelationId(jobMessage.getExecutionId());
            }

            logger.info("Publishing job message: jobId={}, executionId={}, pipelineName={}, stage={}",
                    jobMessage.getJobId(), jobMessage.getExecutionId(), 
                    jobMessage.getPipelineName(), jobMessage.getStage());

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.JOB_EXCHANGE_NAME,
                    RabbitMQConfig.JOB_ROUTING_KEY,
                    jobMessage
            );

            logger.info("Successfully published job message: jobId={}, messageId={}",
                    jobMessage.getJobId(), jobMessage.getMessageId());
            return true;

        } catch (Exception e) {
            logger.error("Failed to publish job message: jobId={}, error={}",
                    jobMessage.getJobId(), e.getMessage(), e);
            return false;
        }
    }

    /**
     * Publishes a job message with retry logic.
     *
     * @param jobMessage the job message to publish
     * @param maxRetries the maximum number of retries
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobWithRetry(JobMessage jobMessage, int maxRetries) {
        int attempts = 0;
        boolean success = false;

        while (attempts < maxRetries && !success) {
            attempts++;
            success = publishJob(jobMessage);

            if (!success && attempts < maxRetries) {
                logger.warn("Failed to publish job message, retrying... attempt={}/{}", attempts, maxRetries);
                try {
                    // Cast to long to avoid integer multiplication overflow
                    long delayMs = (long) RETRY_DELAY_MS * attempts; // Exponential backoff
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.error("Interrupted while waiting for retry", e);
                    break;
                }
            }
        }

        if (!success) {
            logger.error("Failed to publish job message after {} attempts: jobId={}",
                    maxRetries, jobMessage.getJobId());
        }

        return success;
    }

    /**
     * Publishes a job message with priority.
     *
     * @param jobMessage the job message to publish
     * @param priority the priority (higher number = higher priority)
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobWithPriority(JobMessage jobMessage, int priority) {
        try {
            jobMessage.setPriority(priority);
            return publishJob(jobMessage);
        } catch (Exception e) {
            logger.error("Failed to publish job message with priority: jobId={}, priority={}, error={}",
                    jobMessage.getJobId(), priority, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Publishes multiple job messages in batch.
     *
     * @param jobMessages the job messages to publish
     * @return the number of successfully published messages
     */
    public int publishJobBatch(JobMessage[] jobMessages) {
        int successCount = 0;
        
        for (JobMessage jobMessage : jobMessages) {
            if (publishJob(jobMessage)) {
                successCount++;
            }
        }

        logger.info("Published job batch: {}/{} messages successful", successCount, jobMessages.length);
        return successCount;
    }

    /**
     * Checks if the job queue is available for publishing.
     *
     * @return true if available, false otherwise
     */
    public boolean isQueueAvailable() {
        try {
            // Simple health check by attempting to get connection info
            rabbitTemplate.getConnectionFactory().createConnection();
            return true;
        } catch (Exception e) {
            logger.warn("Job queue is not available: {}", e.getMessage());
            return false;
        }
    }
}
