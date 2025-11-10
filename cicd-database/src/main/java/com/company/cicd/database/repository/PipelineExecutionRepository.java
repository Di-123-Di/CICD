package com.company.cicd.database.repository;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.PipelineExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for PipelineExecution entity.
 * Provides database operations for pipeline execution tracking.
 */
@Repository
public interface PipelineExecutionRepository extends JpaRepository<PipelineExecution, Long> {
    
    /**
     * Find pipeline execution by pipeline name and run number.
     *
     * @param pipelineName the pipeline name
     * @param runNo the run number
     * @return Optional containing the pipeline execution if found
     */
    Optional<PipelineExecution> findByPipelineNameAndRunNo(String pipelineName, Integer runNo);
    
    /**
     * Find all pipeline executions by pipeline name.
     *
     * @param pipelineName the pipeline name
     * @return list of pipeline executions
     */
    List<PipelineExecution> findByPipelineNameOrderByRunNoDesc(String pipelineName);
    
    /**
     * Find all pipeline executions by status.
     *
     * @param status the execution status
     * @return list of pipeline executions
     */
    List<PipelineExecution> findByStatus(ExecutionStatus status);
    
    /**
     * Find all pipeline executions by status list.
     *
     * @param statuses the list of execution statuses
     * @return list of pipeline executions
     */
    List<PipelineExecution> findByStatusIn(List<ExecutionStatus> statuses);
    
    /**
     * Find all pipeline executions by git hash.
     *
     * @param gitHash the git hash
     * @return list of pipeline executions
     */
    List<PipelineExecution> findByGitHash(String gitHash);
    
    /**
     * Find all pipeline executions by git branch.
     *
     * @param gitBranch the git branch
     * @return list of pipeline executions
     */
    List<PipelineExecution> findByGitBranch(String gitBranch);
    
    /**
     * Find all pipeline executions within a time range.
     *
     * @param startTime the start time (inclusive)
     * @param endTime the end time (inclusive)
     * @return list of pipeline executions
     */
    List<PipelineExecution> findByStartTimeBetween(LocalDateTime startTime, LocalDateTime endTime);
    
    /**
     * Find the latest run number for a given pipeline name.
     *
     * @param pipelineName the pipeline name
     * @return the latest run number, or 0 if no executions exist
     */
    @Query("SELECT COALESCE(MAX(p.runNo), 0) FROM PipelineExecution p WHERE p.pipelineName = :pipelineName")
    Integer findLatestRunNoByPipelineName(@Param("pipelineName") String pipelineName);
    
    /**
     * Find all pipeline executions that are currently running (no end time).
     *
     * @return list of running pipeline executions
     */
    @Query("SELECT p FROM PipelineExecution p WHERE p.endTime IS NULL")
    List<PipelineExecution> findRunningExecutions();
    
    /**
     * Count pipeline executions by pipeline name and status.
     *
     * @param pipelineName the pipeline name
     * @param status the execution status
     * @return count of pipeline executions
     */
    long countByPipelineNameAndStatus(String pipelineName, ExecutionStatus status);
    
    /**
     * Find pipeline executions by pipeline name with pagination.
     *
     * @param pipelineName the pipeline name
     * @return list of pipeline executions ordered by run number descending
     */
    @Query("SELECT p FROM PipelineExecution p WHERE p.pipelineName = :pipelineName ORDER BY p.runNo DESC")
    List<PipelineExecution> findLatestExecutionsByPipelineName(@Param("pipelineName") String pipelineName);
    
    /**
     * Find all pipeline executions by git repository URL.
     *
     * @param gitRepo the git repository URL
     * @return list of pipeline executions ordered by run number descending
     */
    @Query("SELECT p FROM PipelineExecution p WHERE p.gitRepo = :gitRepo ORDER BY p.pipelineName, p.runNo DESC")
    List<PipelineExecution> findByGitRepoOrderByPipelineNameAndRunNoDesc(@Param("gitRepo") String gitRepo);
}
