package com.company.cicd.common.service;

import java.time.LocalDateTime;

/**
 * Service interface for updating job execution status in the database.
 * This interface allows the job executor service to update job status
 * without directly depending on the pipeline service.
 */
public interface JobStatusUpdateService {
    
    /**
     * Update job execution status in the database.
     * 
     * @param jobId the job ID
     * @param status the new job status
     * @param endTime the end time (null for current time)
     */
    void updateJobStatus(String jobId, String status, LocalDateTime endTime);
}
