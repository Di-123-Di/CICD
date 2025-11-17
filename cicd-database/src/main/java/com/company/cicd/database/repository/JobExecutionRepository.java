package com.company.cicd.database.repository;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.StageExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for JobExecution entity.
 * Provides database operations for job execution tracking.
 */
@Repository
public interface JobExecutionRepository extends JpaRepository<JobExecution, Long> {
    
    /**
     * Find job execution by stage execution and job name.
     *
     * @param stageExecution the stage execution
     * @param jobName the job name
     * @return Optional containing the job execution if found
     */
    Optional<JobExecution> findByStageExecutionAndJobName(StageExecution stageExecution, String jobName);
    
    /**
     * Find job execution by job ID.
     *
     * @param jobId the job ID
     * @return Optional containing the job execution if found
     */
    Optional<JobExecution> findByJobId(String jobId);
    
    /**
     * Find all job executions by stage execution.
     *
     * @param stageExecution the stage execution
     * @return list of job executions
     */
    List<JobExecution> findByStageExecutionOrderByStartTime(StageExecution stageExecution);
    
    /**
     * Find all job executions by pipeline name.
     *
     * @param pipelineName the pipeline name
     * @return list of job executions
     */
    List<JobExecution> findByPipelineNameOrderByStartTimeDesc(String pipelineName);
    
    /**
     * Find all job executions by pipeline name and stage name.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @return list of job executions
     */
    List<JobExecution> findByPipelineNameAndStageNameOrderByStartTimeDesc(String pipelineName, String stageName);
    
    /**
     * Find all job executions by pipeline name, stage name and job name.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @param jobName the job name
     * @return list of job executions
     */
    List<JobExecution> findByPipelineNameAndStageNameAndJobNameOrderByStartTimeDesc(String pipelineName, String stageName, String jobName);
    
    /**
     * Find all job executions by status.
     *
     * @param status the execution status
     * @return list of job executions
     */
    List<JobExecution> findByStatus(ExecutionStatus status);
    
    /**
     * Find all job executions by status list.
     *
     * @param statuses the list of execution statuses
     * @return list of job executions
     */
    List<JobExecution> findByStatusIn(List<ExecutionStatus> statuses);
    
    /**
     * Find all job executions by stage execution ID.
     *
     * @param stageExecutionId the stage execution ID
     * @return list of job executions
     */
    List<JobExecution> findByStageExecutionId(Long stageExecutionId);
    
    /**
     * Find all job executions within a time range.
     *
     * @param startTime the start time (inclusive)
     * @param endTime the end time (inclusive)
     * @return list of job executions
     */
    List<JobExecution> findByStartTimeBetween(LocalDateTime startTime, LocalDateTime endTime);
    
    /**
     * Find all job executions that are currently running (no end time).
     *
     * @return list of running job executions
     */
    @Query("SELECT j FROM JobExecution j WHERE j.endTime IS NULL")
    List<JobExecution> findRunningExecutions();
    
    /**
     * Find all job executions that are currently running for a specific pipeline.
     *
     * @param pipelineName the pipeline name
     * @return list of running job executions
     */
    @Query("SELECT j FROM JobExecution j WHERE j.pipelineName = :pipelineName AND j.endTime IS NULL")
    List<JobExecution> findRunningExecutionsByPipelineName(@Param("pipelineName") String pipelineName);
    
    /**
     * Find all job executions that are currently running for a specific stage.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @return list of running job executions
     */
    @Query("SELECT j FROM JobExecution j WHERE j.pipelineName = :pipelineName AND j.stageName = :stageName AND j.endTime IS NULL")
    List<JobExecution> findRunningExecutionsByPipelineNameAndStageName(@Param("pipelineName") String pipelineName, @Param("stageName") String stageName);
    
    /**
     * Count job executions by pipeline name and status.
     *
     * @param pipelineName the pipeline name
     * @param status the execution status
     * @return count of job executions
     */
    long countByPipelineNameAndStatus(String pipelineName, ExecutionStatus status);
    
    /**
     * Count job executions by pipeline name, stage name and status.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @param status the execution status
     * @return count of job executions
     */
    long countByPipelineNameAndStageNameAndStatus(String pipelineName, String stageName, ExecutionStatus status);
    
    /**
     * Count job executions by pipeline name, stage name, job name and status.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @param jobName the job name
     * @param status the execution status
     * @return count of job executions
     */
    long countByPipelineNameAndStageNameAndJobNameAndStatus(String pipelineName, String stageName, String jobName, ExecutionStatus status);
    
    /**
     * Find the latest job execution for a given pipeline, stage and job.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @param jobName the job name
     * @return Optional containing the latest job execution if found
     */
    @Query("SELECT j FROM JobExecution j WHERE j.pipelineName = :pipelineName AND j.stageName = :stageName AND j.jobName = :jobName ORDER BY j.startTime DESC")
    Optional<JobExecution> findLatestByPipelineNameAndStageNameAndJobName(@Param("pipelineName") String pipelineName, @Param("stageName") String stageName, @Param("jobName") String jobName);
    
    /**
     * Find job execution by ID with stage execution details.
     *
     * @param id the job execution ID
     * @return Optional containing the job execution with stage execution details if found
     */
    @Query("SELECT j FROM JobExecution j LEFT JOIN FETCH j.stageExecution se LEFT JOIN FETCH se.pipelineExecution pe WHERE j.id = :id")
    Optional<JobExecution> findByIdWithDetails(@Param("id") Long id);
    
    /**
     * Find job execution by job ID with stage execution and pipeline execution details.
     * This method eagerly fetches the relationships to avoid lazy loading issues.
     *
     * @param jobId the job ID
     * @return Optional containing the job execution with stage execution and pipeline execution details if found
     */
    @Query("SELECT j FROM JobExecution j LEFT JOIN FETCH j.stageExecution se LEFT JOIN FETCH se.pipelineExecution pe WHERE j.jobId = :jobId")
    Optional<JobExecution> findByJobIdWithDetails(@Param("jobId") String jobId);
}
