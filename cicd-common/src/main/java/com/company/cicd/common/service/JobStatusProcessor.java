package com.company.cicd.common.service;

import com.company.cicd.common.message.JobStatusMessage;

/**
 * Interface for processing job status messages from RabbitMQ.
 * Implementations should handle the actual status update logic.
 */
public interface JobStatusProcessor {

    /**
     * Processes a job status message.
     *
     * @param statusMessage the status message to process
     * @return true if processing was successful, false otherwise
     */
    boolean processJobStatusMessage(JobStatusMessage statusMessage);

    /**
     * Checks if the processor is ready to handle status messages.
     *
     * @return true if ready, false otherwise
     */
    boolean isReady();

    /**
     * Gets the processor name for logging and identification.
     *
     * @return the processor name
     */
    String getProcessorName();
}
