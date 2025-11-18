package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import com.company.cicd.common.util.TimeUtil;

/**
 * Service to monitor and update pipeline statuses periodically.
 * This helps ensure pipeline statuses are updated even if real-time updates fail.
 */
@Service
public class PipelineStatusMonitor {

    private static final Logger logger = LoggerFactory.getLogger(PipelineStatusMonitor.class);

    @Autowired
    private ExecutionTrackingService executionTrackingService;

    /**
     * Periodically check and update pipeline statuses.
     * Runs every 30 seconds to catch any missed status updates.
     */
    @Scheduled(fixedRate = 30000) // 30 seconds
    public void monitorPipelineStatuses() {
        try {
            logger.debug("Starting periodic pipeline status monitoring");
            
            // Get all running pipeline executions
            List<PipelineExecution> runningPipelines = executionTrackingService.findPipelinesByStatus(
                List.of(ExecutionStatus.RUNNING, ExecutionStatus.PENDING)
            );
            
            logger.debug("Found {} running pipelines to monitor", runningPipelines.size());
            
            for (PipelineExecution pipeline : runningPipelines) {
                try {
                    updatePipelineStatusIfNeeded(pipeline);
                } catch (RuntimeException e) {
                    // For monitoring operations, catch RuntimeException and log
                    // This allows monitoring to continue for other pipelines even if one fails
                    logger.error("Error monitoring pipeline: {}", pipeline.getPipelineName(), e);
                } catch (Exception e) {
                    logger.error("Error monitoring pipeline: {}", pipeline.getPipelineName(), e);
                }
            }
            
        } catch (RuntimeException e) {
            // For monitoring operations, catch RuntimeException and log
            // This allows monitoring to continue even if some operations fail
            logger.error("Error during periodic pipeline status monitoring", e);
        } catch (Exception e) {
            logger.error("Error during periodic pipeline status monitoring", e);
        }
    }

    /**
     * Update pipeline status if all jobs are completed.
     * 
     * @param pipeline the pipeline execution to check
     */
    private void updatePipelineStatusIfNeeded(PipelineExecution pipeline) {
        try {
            Long pipelineId = pipeline.getId();
            String pipelineName = pipeline.getPipelineName();
            
            logger.debug("Checking pipeline status for: {} (ID: {})", pipelineName, pipelineId);
            
            // Get all stage executions for this pipeline
            List<StageExecution> stageExecutions = executionTrackingService.getStageExecutions(pipelineId);
            
            if (stageExecutions.isEmpty()) {
                logger.warn("No stage executions found for pipeline: {}", pipelineName);
                return;
            }
            
            // Check if all stages are completed
            boolean allStagesCompleted = true;
            boolean anyStageFailed = false;
            int completedStages = 0;
            int failedStages = 0;
            
            for (StageExecution stage : stageExecutions) {
                // First, check if stage status needs to be updated based on job statuses
                if (ExecutionStatus.PENDING.equals(stage.getStatus()) || ExecutionStatus.RUNNING.equals(stage.getStatus())) {
                    if (areAllJobsInStageCompleted(stage)) {
                        // Update stage status based on job results
                        ExecutionStatus newStageStatus = determineStageStatus(stage);
                        executionTrackingService.updateStageExecution(stage.getId(), newStageStatus, TimeUtil.now());
                        logger.info("Updated stage {} status to {} based on job completion", stage.getStageName(), newStageStatus);
                        
                        if (ExecutionStatus.SUCCESS.equals(newStageStatus)) {
                            completedStages++;
                        } else if (ExecutionStatus.FAILED.equals(newStageStatus)) {
                            failedStages++;
                            anyStageFailed = true;
                        }
                    } else {
                        allStagesCompleted = false;
                    }
                } else if (ExecutionStatus.SUCCESS.equals(stage.getStatus())) {
                    completedStages++;
                } else if (ExecutionStatus.FAILED.equals(stage.getStatus())) {
                    failedStages++;
                    anyStageFailed = true;
                }
            }
            
            // Update pipeline status if all stages are completed
            if (allStagesCompleted || anyStageFailed) {
                ExecutionStatus newPipelineStatus;
                if (anyStageFailed) {
                    newPipelineStatus = ExecutionStatus.FAILED;
                } else {
                    newPipelineStatus = ExecutionStatus.SUCCESS;
                }
                
                executionTrackingService.updatePipelineExecution(pipelineId, newPipelineStatus, TimeUtil.now());
                logger.info("Pipeline {} status updated to {}: {}/{} stages completed, {} failed", 
                           pipelineName, newPipelineStatus, completedStages, stageExecutions.size(), failedStages);
            }
            
        } catch (RuntimeException e) {
            // For monitoring operations, catch RuntimeException and log
            // This allows monitoring to continue even if status update fails
            logger.error("Error updating pipeline status for: {}", pipeline.getPipelineName(), e);
        } catch (Exception e) {
            logger.error("Error updating pipeline status for: {}", pipeline.getPipelineName(), e);
        }
    }

    /**
     * Check if all jobs in a stage are completed.
     * 
     * @param stage the stage execution to check
     * @return true if all jobs are completed, false otherwise
     */
    private boolean areAllJobsInStageCompleted(StageExecution stage) {
        try {
            List<JobExecution> jobExecutions = executionTrackingService.getJobExecutions(stage.getId());
            
            if (jobExecutions.isEmpty()) {
                return false;
            }
            
            for (JobExecution job : jobExecutions) {
                if (ExecutionStatus.PENDING.equals(job.getStatus()) || 
                    ExecutionStatus.RUNNING.equals(job.getStatus())) {
                    return false;
                }
            }
            
            return true;
            
        } catch (RuntimeException e) {
            // For monitoring operations, catch RuntimeException and log
            // Return false to indicate jobs are not completed if we can't check
            logger.error("Error checking job completion for stage: {}", stage.getStageName(), e);
            return false;
        } catch (Exception e) {
            logger.error("Error checking job completion for stage: {}", stage.getStageName(), e);
            return false;
        }
    }

    /**
     * Determine the status of a stage based on its job executions.
     * 
     * @param stage the stage execution
     * @return the determined stage status
     */
    private ExecutionStatus determineStageStatus(StageExecution stage) {
        try {
            List<JobExecution> jobExecutions = executionTrackingService.getJobExecutions(stage.getId());
            
            boolean anyJobFailed = false;
            
            for (JobExecution job : jobExecutions) {
                if (ExecutionStatus.FAILED.equals(job.getStatus())) {
                    anyJobFailed = true;
                    break;
                }
            }
            
            if (anyJobFailed) {
                return ExecutionStatus.FAILED;
            } else {
                return ExecutionStatus.SUCCESS;
            }
            
        } catch (RuntimeException e) {
            // For monitoring operations, catch RuntimeException and log
            // Return FAILED as a safe default if we can't determine status
            logger.error("Error determining stage status for: {}", stage.getStageName(), e);
            return ExecutionStatus.FAILED;
        } catch (Exception e) {
            logger.error("Error determining stage status for: {}", stage.getStageName(), e);
            return ExecutionStatus.FAILED;
        }
    }
}
