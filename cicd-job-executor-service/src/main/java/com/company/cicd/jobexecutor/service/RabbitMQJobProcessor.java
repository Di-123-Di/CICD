package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * RabbitMQ job processor for consuming and executing jobs from the message queue.
 * This is a simplified version that doesn't depend on common module classes.
 */
@Service
public class RabbitMQJobProcessor {

    private static final Logger logger = LoggerFactory.getLogger(RabbitMQJobProcessor.class);

    private final DockerJobExecutor dockerJobExecutor;

    @Autowired
    public RabbitMQJobProcessor(DockerJobExecutor dockerJobExecutor) {
        this.dockerJobExecutor = dockerJobExecutor;
    }

    /**
     * Processes a job execution request.
     * This method can be called when job messages are received from RabbitMQ.
     *
     * @param jobRequest the job execution request to process
     * @return true if processing was successful, false otherwise
     */
    public boolean processJobRequest(com.company.cicd.jobexecutor.model.JobExecutionRequest jobRequest) {
        logger.info("Processing job request: jobId={}, jobName={}",
                   jobRequest.getJobId(), jobRequest.getJobName());

        try {
            // Execute the job using DockerJobExecutor
            JobExecutionResponse response = dockerJobExecutor.executeJobSync(jobRequest);
            
            if (response != null && response.getStatus() == JobStatus.SUCCESS) {
                logger.info("Job executed successfully: jobId={}, status={}", 
                           jobRequest.getJobId(), response.getStatus());
                return true;
            } else {
                logger.warn("Job execution failed or returned unexpected status: jobId={}, status={}", 
                           jobRequest.getJobId(), response != null ? response.getStatus() : "null");
                return false;
            }
        } catch (Exception e) {
            logger.error("Error processing job request: jobId={}, error={}", 
                        jobRequest.getJobId(), e.getMessage(), e);
            return false;
        }
    }

    /**
     * Publishes job status update.
     * This method can be used to send status updates back to the pipeline service.
     *
     * @param jobId the job ID
     * @param status the job status
     * @param message optional status message
     */
    public void publishJobStatus(String jobId, JobStatus status, String message) {
        logger.info("Publishing job status: jobId={}, status={}, message={}", 
                   jobId, status, message);
        
        // TODO: Implement actual status publishing to RabbitMQ
        // For now, just log the status update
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
}