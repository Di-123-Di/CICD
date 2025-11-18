package com.company.cicd.jobexecutor.service;

import com.company.cicd.common.service.JobStatusUpdateService;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Implementation of JobStatusUpdateService for Job Executor Service.
 * This implementation updates the database directly.
 */
@Service
public class JobStatusUpdateServiceImpl implements JobStatusUpdateService {
    
    private static final Logger logger = LoggerFactory.getLogger(JobStatusUpdateServiceImpl.class);
    
    private final ExecutionTrackingService executionTrackingService;
    
    @Autowired
    public JobStatusUpdateServiceImpl(ExecutionTrackingService executionTrackingService) {
        this.executionTrackingService = executionTrackingService;
    }
    
    @Override
    public void updateJobStatus(String jobId, String status, LocalDateTime endTime) {
        logger.info("Job status update: jobId={}, status={}, endTime={}", jobId, status, endTime);
        
        try {
            // Find the job execution by jobId
            Optional<JobExecution> jobExecutionOpt = executionTrackingService.findJobExecutionByJobId(jobId);
            
            if (jobExecutionOpt.isPresent()) {
                JobExecution jobExecution = jobExecutionOpt.get();
                
                // Convert string status to ExecutionStatus enum
                com.company.cicd.database.entity.ExecutionStatus executionStatus;
                try {
                    executionStatus = com.company.cicd.database.entity.ExecutionStatus.valueOf(status.toUpperCase(java.util.Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    logger.error("Invalid status string: {}", status, e);
                    return;
                }
                
                // Update the job execution status
                executionTrackingService.updateJobExecution(jobExecution.getId(), executionStatus, endTime);
                logger.info("Successfully updated job status in database: jobId={}, status={}", jobId, status);
                
            } else {
                logger.warn("Job execution not found for jobId: {}", jobId);
            }
            
        } catch (Exception e) {
            logger.error("Failed to update job status in database: jobId={}, status={}", jobId, status, e);
        }
    }
}
