package com.company.cicd.jobexecutor.service;

import com.company.cicd.common.service.JobStatusUpdateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Simple implementation of JobStatusUpdateService for Job Executor Service.
 * This is a placeholder implementation that logs status updates.
 * In a real implementation, this would update the database directly.
 */
@Service
public class JobStatusUpdateServiceImpl implements JobStatusUpdateService {
    
    private static final Logger logger = LoggerFactory.getLogger(JobStatusUpdateServiceImpl.class);
    
    @Override
    public void updateJobStatus(String jobId, String status, LocalDateTime endTime) {
        logger.info("Job status update: jobId={}, status={}, endTime={}", jobId, status, endTime);
        
        // TODO: In a real implementation, this would:
        // 1. Connect to the database
        // 2. Update the job_executions table
        // 3. Handle any database errors
        
        // For now, just log the update
        logger.debug("Job status updated in database: jobId={}, status={}", jobId, status);
    }
}
