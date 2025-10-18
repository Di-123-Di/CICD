package com.company.cicd.common.service;

import com.company.cicd.common.message.JobStatusMessage;
import com.company.cicd.common.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Service for consuming job status messages from RabbitMQ.
 * Handles status updates and result processing for the pipeline service.
 */
@Service
public class JobStatusConsumer {

    private static final Logger logger = LoggerFactory.getLogger(JobStatusConsumer.class);

    private final JobStatusProcessor jobStatusProcessor;

    @Autowired
    public JobStatusConsumer(JobStatusProcessor jobStatusProcessor) {
        this.jobStatusProcessor = jobStatusProcessor;
    }

    /**
     * Consumes job status messages from the status queue.
     * This method is automatically called by Spring AMQP when messages arrive.
     *
     * @param statusMessage the status message to process
     */
    @RabbitListener(queues = RabbitMQConfig.JOB_STATUS_QUEUE_NAME, containerFactory = "rabbitListenerContainerFactory")
    public void consumeJobStatusMessage(JobStatusMessage statusMessage) {
        if (statusMessage == null) {
            logger.warn("Received null job status message, ignoring");
            return;
        }
        
        logger.info("Received job status message: jobId={}, executionId={}, status={}",
                statusMessage.getJobId(), statusMessage.getExecutionId(), statusMessage.getStatus());

        try {
            // Process the status message
            boolean success = jobStatusProcessor.processJobStatusMessage(statusMessage);

            if (success) {
                logger.info("Successfully processed job status message: jobId={}, status={}",
                        statusMessage.getJobId(), statusMessage.getStatus());
            } else {
                logger.warn("Failed to process job status message: jobId={}, status={}",
                        statusMessage.getJobId(), statusMessage.getStatus());
            }

        } catch (Exception e) {
            logger.error("Error processing job status message: jobId={}, error={}",
                    statusMessage.getJobId(), e.getMessage(), e);
        }
    }

    /**
     * Gets the current status queue status and message count.
     *
     * @return the queue status information
     */
    public String getQueueStatus() {
        try {
            // This is a simplified status check
            // In a real implementation, you might want to use RabbitMQ Management API
            return "Status queue is operational";
        } catch (Exception e) {
            logger.error("Failed to get status queue status: {}", e.getMessage());
            return "Status queue status unavailable: " + e.getMessage();
        }
    }
}
