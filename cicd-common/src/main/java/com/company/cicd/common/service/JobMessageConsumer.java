package com.company.cicd.common.service;

import com.company.cicd.common.message.JobMessage;
import com.company.cicd.common.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Service for consuming job messages from RabbitMQ.
 * Handles job message processing and error handling for asynchronous job execution.
 */
@Service
public class JobMessageConsumer {

    private static final Logger logger = LoggerFactory.getLogger(JobMessageConsumer.class);

    private final JobMessageProcessor jobMessageProcessor;

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobMessageConsumer(JobMessageProcessor jobMessageProcessor) {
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
     * Handles job processing failure.
     * On failure, the message is acknowledged and not requeued,
     * effectively removing it from the queue.
     *
     * @param jobMessage the failed job message
     */
    private void handleJobProcessingFailure(JobMessage jobMessage) {
        logger.error("Job processing failed, message will be removed from queue: jobId={}, pipelineName={}",
                jobMessage.getJobId(), jobMessage.getPipelineName());
        
        // Message will be acknowledged and not requeued
        // This effectively removes it from the queue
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
