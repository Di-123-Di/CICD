package com.company.cicd.common.service;

import com.company.cicd.common.message.JobStatusMessage;
import com.company.cicd.common.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.UUID;
import com.company.cicd.common.util.TimeUtil;

/**
 * Service for publishing job status messages to RabbitMQ.
 * Handles status updates and result communication back to the pipeline service.
 */
@Service
public class JobStatusPublisher {

    private static final Logger logger = LoggerFactory.getLogger(JobStatusPublisher.class);
    
    // Constants for magic numbers
    private static final int RETRY_DELAY_MS = 1000;

    private final RabbitTemplate rabbitTemplate;

    @Autowired
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobStatusPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Publishes a job status message to the status queue.
     *
     * @param statusMessage the status message to publish
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobStatus(JobStatusMessage statusMessage) {
        try {
            // Validate input
            if (statusMessage == null) {
                logger.warn("Cannot publish null job status message");
                return false;
            }
            
            if (statusMessage.getJobId() == null || statusMessage.getJobId().trim().isEmpty()) {
                logger.warn("Cannot publish job status message with null or empty jobId");
                return false;
            }
            
            if (statusMessage.getStatus() == null || statusMessage.getStatus().trim().isEmpty()) {
                logger.warn("Cannot publish job status message with null or empty status");
                return false;
            }

            // Set message metadata if not already set
            if (statusMessage.getMessageId() == null) {
                statusMessage.setMessageId(UUID.randomUUID().toString());
            }
            if (statusMessage.getCorrelationId() == null) {
                statusMessage.setCorrelationId(statusMessage.getExecutionId());
            }

            logger.info("Publishing job status message: jobId={}, executionId={}, status={}",
                    statusMessage.getJobId(), statusMessage.getExecutionId(), statusMessage.getStatus());

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.JOB_STATUS_EXCHANGE_NAME,
                    RabbitMQConfig.JOB_STATUS_ROUTING_KEY,
                    statusMessage
            );

            logger.info("Successfully published job status message: jobId={}, messageId={}",
                    statusMessage.getJobId(), statusMessage.getMessageId());
            return true;

        } catch (Exception e) {
            String jobId;
            if (statusMessage != null) {
                jobId = statusMessage.getJobId();
            } else {
                jobId = "null";
            }
            logger.error("Failed to publish job status message: jobId={}, error={}",
                    jobId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Publishes a job status message with retry logic.
     *
     * @param statusMessage the status message to publish
     * @param maxRetries the maximum number of retries
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobStatusWithRetry(JobStatusMessage statusMessage, int maxRetries) {
        int attempts = 0;
        boolean success = false;

        while (attempts < maxRetries && !success) {
            attempts++;
            success = publishJobStatus(statusMessage);

            if (!success && attempts < maxRetries) {
                logger.warn("Failed to publish job status message, retrying... attempt={}/{}", attempts, maxRetries);
                try {
                    Thread.sleep(RETRY_DELAY_MS * attempts); // Exponential backoff
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.error("Interrupted while waiting for retry", e);
                    break;
                }
            }
        }

        if (!success) {
            logger.error("Failed to publish job status message after {} attempts: jobId={}",
                    maxRetries, statusMessage.getJobId());
        }

        return success;
    }

    /**
     * Publishes a job start status.
     *
     * @param jobId the job ID
     * @param executionId the execution ID
     * @param pipelineName the pipeline name
     * @param stage the stage
     * @param message the status message
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobStart(String jobId, String executionId, String pipelineName, String stage, String message) {
        JobStatusMessage statusMessage = new JobStatusMessage(jobId, executionId, "RUNNING", message);
        statusMessage.setPipelineName(pipelineName);
        statusMessage.setStage(stage);
        statusMessage.setStartTime(TimeUtil.now());
        return publishJobStatus(statusMessage);
    }

    /**
     * Publishes a job success status.
     *
     * @param jobId the job ID
     * @param executionId the execution ID
     * @param pipelineName the pipeline name
     * @param stage the stage
     * @param output the job output
     * @param exitCode the exit code
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobSuccess(String jobId, String executionId, String pipelineName, String stage, 
                                   String output, Integer exitCode) {
        JobStatusMessage statusMessage = new JobStatusMessage(jobId, executionId, "SUCCESS", "Job completed successfully");
        statusMessage.setPipelineName(pipelineName);
        statusMessage.setStage(stage);
        statusMessage.setEndTime(TimeUtil.now());
        statusMessage.setOutput(output);
        statusMessage.setExitCode(exitCode);
        return publishJobStatus(statusMessage);
    }

    /**
     * Publishes a job failure status.
     *
     * @param jobId the job ID
     * @param executionId the execution ID
     * @param pipelineName the pipeline name
     * @param stage the stage
     * @param error the error message
     * @param exitCode the exit code
     * @return true if published successfully, false otherwise
     */
    public boolean publishJobFailure(String jobId, String executionId, String pipelineName, String stage, 
                                   String error, Integer exitCode) {
        JobStatusMessage statusMessage = new JobStatusMessage(jobId, executionId, "FAILED", "Job failed: " + error);
        statusMessage.setPipelineName(pipelineName);
        statusMessage.setStage(stage);
        statusMessage.setEndTime(TimeUtil.now());
        statusMessage.setError(error);
        statusMessage.setExitCode(exitCode);
        return publishJobStatus(statusMessage);
    }

    /**
     * Checks if the status queue is available for publishing.
     *
     * @return true if available, false otherwise
     */
    public boolean isQueueAvailable() {
        try {
            // Simple health check by attempting to get connection info
            rabbitTemplate.getConnectionFactory().createConnection();
            return true;
        } catch (Exception e) {
            logger.warn("Job status queue is not available: {}", e.getMessage());
            return false;
        }
    }
}
