package com.company.cicd.common.service;

import com.company.cicd.common.message.JobMessage;

/**
 * Interface for processing job messages from RabbitMQ.
 * Implementations should handle the actual job execution logic.
 */
public interface JobMessageProcessor {

    /**
     * Processes a job message for execution.
     *
     * @param jobMessage the job message to process
     * @return true if processing was successful, false otherwise
     */
    boolean processJobMessage(JobMessage jobMessage);

    /**
     * Checks if the processor is ready to handle job messages.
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
