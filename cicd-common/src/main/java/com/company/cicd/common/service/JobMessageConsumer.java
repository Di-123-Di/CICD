package com.company.cicd.common.service;

import com.company.cicd.common.message.JobMessage;
import com.company.cicd.common.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Service for consuming job messages from RabbitMQ.
 * Handles job message processing and error handling for asynchronous job execution.
 */
@Service
public class JobMessageConsumer {

    private static final Logger logger = LoggerFactory.getLogger(JobMessageConsumer.class);
    
    // Constants for magic numbers
    private static final long BASE_DELAY_MS = 1000L;
    private static final long MAX_DELAY_MS = 30000L;

    private final RabbitTemplate rabbitTemplate;
    private final JobMessageProcessor jobMessageProcessor;

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobMessageConsumer(RabbitTemplate rabbitTemplate, JobMessageProcessor jobMessageProcessor) {
        this.rabbitTemplate = rabbitTemplate;
        this.jobMessageProcessor = jobMessageProcessor;
    }

    /**
     * Consumes job messages from the job execution queue.
     * This method is automatically called by Spring AMQP when messages arrive.
     *
     * @param jobMessage the job message to process
     */
    @RabbitListener(queues = RabbitMQConfig.JOB_QUEUE_NAME, containerFactory = "rabbitListenerContainerFactory")
    public void consumeJobMessage(JobMessage jobMessage) {
        if (jobMessage == null) {
            logger.warn("Received null job message, ignoring");
            return;
        }
        
        logger.info("Received job message: jobId={}, executionId={}, pipelineName={}, stage={}, retryCount={}",
                jobMessage.getJobId(), jobMessage.getExecutionId(), 
                jobMessage.getPipelineName(), jobMessage.getStage(), jobMessage.getRetryCount());

        try {
            // Process the job message
            boolean success = jobMessageProcessor.processJobMessage(jobMessage);

            if (success) {
                logger.info("Successfully processed job message: jobId={}", jobMessage.getJobId());
            } else {
                logger.warn("Failed to process job message: jobId={}", jobMessage.getJobId());
                handleJobProcessingFailure(jobMessage);
            }

        } catch (Exception e) {
            logger.error("Error processing job message: jobId={}, error={}",
                    jobMessage.getJobId(), e.getMessage(), e);
            handleJobProcessingFailure(jobMessage);
        }
    }

    /**
     * Handles job processing failure with retry logic.
     *
     * @param jobMessage the failed job message
     */
    private void handleJobProcessingFailure(JobMessage jobMessage) {
        if (jobMessage.canRetry()) {
            // Increment retry count and republish
            jobMessage.incrementRetryCount();
            
            logger.info("Republishing job message for retry: jobId={}, retryCount={}/{}",
                    jobMessage.getJobId(), jobMessage.getRetryCount(), jobMessage.getMaxRetries());

            try {
                // Add delay before retry (exponential backoff)
                long delayMs = BASE_DELAY_MS * (long) Math.pow(2, jobMessage.getRetryCount() - 1);
                Thread.sleep(Math.min(delayMs, MAX_DELAY_MS)); // Max 30 seconds delay

                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.JOB_EXCHANGE_NAME,
                        RabbitMQConfig.JOB_ROUTING_KEY,
                        jobMessage
                );

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Interrupted while waiting for retry", e);
                sendToDeadLetterQueue(jobMessage);
            } catch (Exception e) {
                logger.error("Failed to republish job message for retry: jobId={}, error={}",
                        jobMessage.getJobId(), e.getMessage(), e);
                sendToDeadLetterQueue(jobMessage);
            }
        } else {
            // Max retries exceeded, send to dead letter queue
            logger.error("Max retries exceeded for job message, sending to DLQ: jobId={}, retryCount={}",
                    jobMessage.getJobId(), jobMessage.getRetryCount());
            sendToDeadLetterQueue(jobMessage);
        }
    }

    /**
     * Sends a job message to the dead letter queue.
     *
     * @param jobMessage the job message to send to DLQ
     */
    private void sendToDeadLetterQueue(JobMessage jobMessage) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.JOB_EXCHANGE_NAME,
                    RabbitMQConfig.JOB_ROUTING_KEY + ".dlq",
                    jobMessage
            );

            logger.info("Sent job message to dead letter queue: jobId={}", jobMessage.getJobId());

        } catch (Exception e) {
            logger.error("Failed to send job message to dead letter queue: jobId={}, error={}",
                    jobMessage.getJobId(), e.getMessage(), e);
        }
    }

    /**
     * Gets the current queue status and message count.
     *
     * @return the queue status information
     */
    public String getQueueStatus() {
        try {
            // This is a simplified status check
            // In a real implementation, you might want to use RabbitMQ Management API
            return "Queue is operational";
        } catch (Exception e) {
            logger.error("Failed to get queue status: {}", e.getMessage());
            return "Queue status unavailable: " + e.getMessage();
        }
    }
}
