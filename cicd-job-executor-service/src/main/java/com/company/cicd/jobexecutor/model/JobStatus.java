package com.company.cicd.jobexecutor.model;

/**
 * Enum representing the status of a job execution.
 */
public enum JobStatus {
    /**
     * Job is waiting to be executed.
     */
    PENDING,
    
    /**
     * Job is currently being executed.
     */
    RUNNING,
    
    /**
     * Job has completed successfully.
     */
    SUCCESS,
    
    /**
     * Job has failed during execution.
     */
    FAILED
}
