package com.company.cicd.database.repository;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for StageExecution entity.
 * Provides database operations for stage execution tracking.
 */
@Repository
public interface StageExecutionRepository extends JpaRepository<StageExecution, Long> {
    
    /**
     * Find stage execution by pipeline execution and stage name.
     *
     * @param pipelineExecution the pipeline execution
     * @param stageName the stage name
     * @return Optional containing the stage execution if found
     */
    Optional<StageExecution> findByPipelineExecutionAndStageName(PipelineExecution pipelineExecution, String stageName);
    
    /**
     * Find all stage executions by pipeline execution.
     *
     * @param pipelineExecution the pipeline execution
     * @return list of stage executions
     */
    List<StageExecution> findByPipelineExecutionOrderByStartTime(PipelineExecution pipelineExecution);
    
    /**
     * Find all stage executions by pipeline name.
     *
     * @param pipelineName the pipeline name
     * @return list of stage executions
     */
    List<StageExecution> findByPipelineNameOrderByStartTimeDesc(String pipelineName);
    
    /**
     * Find all stage executions by pipeline name and stage name.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @return list of stage executions
     */
    List<StageExecution> findByPipelineNameAndStageNameOrderByStartTimeDesc(String pipelineName, String stageName);
    
    /**
     * Find all stage executions by status.
     *
     * @param status the execution status
     * @return list of stage executions
     */
    List<StageExecution> findByStatus(ExecutionStatus status);
    
    /**
     * Find all stage executions within a time range.
     *
     * @param startTime the start time (inclusive)
     * @param endTime the end time (inclusive)
     * @return list of stage executions
     */
    List<StageExecution> findByStartTimeBetween(LocalDateTime startTime, LocalDateTime endTime);
    
    /**
     * Find all stage executions that are currently running (no end time).
     *
     * @return list of running stage executions
     */
    @Query("SELECT s FROM StageExecution s WHERE s.endTime IS NULL")
    List<StageExecution> findRunningExecutions();
    
    /**
     * Find all stage executions that are currently running for a specific pipeline.
     *
     * @param pipelineName the pipeline name
     * @return list of running stage executions
     */
    @Query("SELECT s FROM StageExecution s WHERE s.pipelineName = :pipelineName AND s.endTime IS NULL")
    List<StageExecution> findRunningExecutionsByPipelineName(@Param("pipelineName") String pipelineName);
    
    /**
     * Count stage executions by pipeline name and status.
     *
     * @param pipelineName the pipeline name
     * @param status the execution status
     * @return count of stage executions
     */
    long countByPipelineNameAndStatus(String pipelineName, ExecutionStatus status);
    
    /**
     * Count stage executions by pipeline name, stage name and status.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @param status the execution status
     * @return count of stage executions
     */
    long countByPipelineNameAndStageNameAndStatus(String pipelineName, String stageName, ExecutionStatus status);
    
    /**
     * Find the latest stage execution for a given pipeline and stage.
     *
     * @param pipelineName the pipeline name
     * @param stageName the stage name
     * @return Optional containing the latest stage execution if found
     */
    @Query("SELECT s FROM StageExecution s WHERE s.pipelineName = :pipelineName AND s.stageName = :stageName ORDER BY s.startTime DESC")
    Optional<StageExecution> findLatestByPipelineNameAndStageName(@Param("pipelineName") String pipelineName, @Param("stageName") String stageName);
}
