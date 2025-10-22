package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import com.company.cicd.common.util.TimeUtil;

/**
 * Service to handle job recovery on service startup.
 * This service checks for pending jobs and marks them as failed if they've been running too long.
 */
@Service
public class JobRecoveryService {
    
    private static final Logger logger = LoggerFactory.getLogger(JobRecoveryService.class);
    
    /**
     * Maximum time in minutes for a job to be considered as timed out.
     */
    private static final int JOB_TIMEOUT_MINUTES = 30;
    
    @Autowired
    private ExecutionTrackingService executionTrackingService;
    
    /**
     * Recover jobs on service startup.
     * This method is called when the application is ready.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverJobsOnStartup() {
        logger.info("Starting job recovery process...");
        
        try {
            // Find all jobs that are in RUNNING or PENDING state
            List<JobExecution> pendingJobs = executionTrackingService.findJobsByStatus(
                List.of(ExecutionStatus.RUNNING, ExecutionStatus.PENDING)
            );
            
            if (pendingJobs.isEmpty()) {
                logger.info("No pending jobs found for recovery");
                return;
            }
            
            logger.info("Found {} pending jobs for recovery", pendingJobs.size());
            
            int recoveredCount = 0;
            int failedCount = 0;
            
            for (JobExecution job : pendingJobs) {
                try {
                    // Check if job has been running too long (more than 30 minutes)
                    LocalDateTime startTime = job.getStartTime();
                    if (startTime != null && startTime.isBefore(TimeUtil.now().minusMinutes(JOB_TIMEOUT_MINUTES))) {
                        // Mark as failed due to timeout
                        executionTrackingService.updateJobExecution(
                            job.getId(), 
                            ExecutionStatus.FAILED, 
                            TimeUtil.now()
                        );
                        logger.warn("Marked job as failed due to timeout: jobId={}, jobName={}", 
                                   job.getJobId(), job.getJobName());
                        failedCount++;
                    } else {
                        // Reset to PENDING for retry
                        executionTrackingService.updateJobExecution(
                            job.getId(), 
                            ExecutionStatus.PENDING, 
                            null
                        );
                        logger.info("Reset job to PENDING for retry: jobId={}, jobName={}", 
                                   job.getJobId(), job.getJobName());
                        recoveredCount++;
                    }
                } catch (Exception e) {
                    logger.error("Error recovering job: jobId={}", job.getJobId(), e);
                }
            }
            
            logger.info("Job recovery completed: {} recovered, {} failed", recoveredCount, failedCount);
            
        } catch (Exception e) {
            logger.error("Error during job recovery", e);
        }
    }
}
