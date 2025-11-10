package com.company.cicd.database.service;

import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.company.cicd.common.util.TimeUtil;

/**
 * Service class for managing pipeline, stage, and job execution tracking.
 * Provides high-level operations for creating, updating, and querying execution records.
 */
@Service
@Transactional
public class ExecutionTrackingService {
    
    /**
     * Get current time in UTC.
     */
    private LocalDateTime getCurrentUtcTime() {
        return TimeUtil.now();
    }
    
    /**
     * Validate Git hash format.
     * 
     * @param gitHash the Git hash to validate
     * @return true if valid or null, false otherwise
     */
    private boolean isValidGitHash(String gitHash) {
        if (gitHash == null) {
            return true; // null is acceptable
        }
        // Accept 4-40 hexadecimal characters (short or full hashes)
        return gitHash.matches("^[0-9a-fA-F]{4,40}$");
    }
    
    /**
     * Validate Git repository URL format.
     * 
     * @param gitRepo the Git repository URL to validate
     * @return true if valid or null, false otherwise
     */
    private boolean isValidGitRepoUrl(String gitRepo) {
        if (gitRepo == null) {
            return true; // null is acceptable
        }
        // Accept HTTPS, SSH, file URLs, or local paths
        return gitRepo.matches("^(https?://.*|git@.*|file://.*|/.*)$");
    }
    
    private final PipelineExecutionRepository pipelineExecutionRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobExecutionRepository jobExecutionRepository;
    
    @Autowired
    public ExecutionTrackingService(
            PipelineExecutionRepository pipelineExecutionRepository,
            StageExecutionRepository stageExecutionRepository,
            JobExecutionRepository jobExecutionRepository) {
        this.pipelineExecutionRepository = pipelineExecutionRepository;
        this.stageExecutionRepository = stageExecutionRepository;
        this.jobExecutionRepository = jobExecutionRepository;
    }
    
    // Pipeline Execution Operations
    
    /**
     * Create a new pipeline execution.
     *
     * @param pipelineName the pipeline name
     * @param gitHash the git commit hash
     * @param gitBranch the git branch
     * @param gitRepo the git repository URL
     * @return the created pipeline execution
     * @throws IllegalArgumentException if Git metadata validation fails
     */
    public PipelineExecution createPipelineExecution(String pipelineName, String gitHash, String gitBranch, String gitRepo) {
        // Validate input
        if (pipelineName == null || pipelineName.trim().isEmpty()) {
            throw new IllegalArgumentException("Pipeline name cannot be null or empty");
        }
        
        // Validate Git metadata
        if (gitHash != null && !gitHash.isEmpty() && !isValidGitHash(gitHash)) {
            throw new IllegalArgumentException("Invalid Git hash format: " + gitHash);
        }
        if (gitRepo != null && !gitRepo.isEmpty() && !isValidGitRepoUrl(gitRepo)) {
            throw new IllegalArgumentException("Invalid Git repository URL format: " + gitRepo);
        }
        
        Integer nextRunNo = pipelineExecutionRepository.findLatestRunNoByPipelineName(pipelineName) + 1;
        
        PipelineExecution pipelineExecution = new PipelineExecution(
                pipelineName,
                getCurrentUtcTime(),
                ExecutionStatus.PENDING, // Initially set to PENDING, will be updated based on stage results
                nextRunNo
        );
        
        pipelineExecution.setGitHash(gitHash);
        pipelineExecution.setGitBranch(gitBranch);
        pipelineExecution.setGitRepo(gitRepo);
        
        return pipelineExecutionRepository.save(pipelineExecution);
    }
    
    /**
     * Update pipeline execution status and end time.
     *
     * @param pipelineExecutionId the pipeline execution ID
     * @param status the new status
     * @param endTime the end time (null for current time)
     * @return the updated pipeline execution
     */
    public PipelineExecution updatePipelineExecution(Long pipelineExecutionId, ExecutionStatus status, LocalDateTime endTime) {
        PipelineExecution pipelineExecution = pipelineExecutionRepository.findById(pipelineExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Pipeline execution not found with ID: " + pipelineExecutionId));
        
        pipelineExecution.setStatus(status);
        LocalDateTime actualEndTime;
        if (endTime != null) {
            actualEndTime = endTime;
        } else {
            actualEndTime = getCurrentUtcTime();
        }
        pipelineExecution.setEndTime(actualEndTime);
        
        return pipelineExecutionRepository.save(pipelineExecution);
    }
    
    /**
     * Find pipeline execution by ID.
     *
     * @param pipelineExecutionId the pipeline execution ID
     * @return the pipeline execution if found
     */
    @Transactional(readOnly = true)
    public Optional<PipelineExecution> findPipelineExecutionById(Long pipelineExecutionId) {
        return pipelineExecutionRepository.findById(pipelineExecutionId);
    }
    
    /**
     * Find pipeline execution by pipeline name and run number.
     *
     * @param pipelineName the pipeline name
     * @param runNo the run number
     * @return the pipeline execution if found
     */
    @Transactional(readOnly = true)
    public Optional<PipelineExecution> findPipelineExecutionByPipelineNameAndRunNo(String pipelineName, Integer runNo) {
        return pipelineExecutionRepository.findByPipelineNameAndRunNo(pipelineName, runNo);
    }
    
    // Stage Execution Operations
    
    /**
     * Create a new stage execution.
     *
     * @param pipelineExecutionId the pipeline execution ID
     * @param stageName the stage name
     * @return the created stage execution
     */
    public StageExecution createStageExecution(Long pipelineExecutionId, String stageName) {
        PipelineExecution pipelineExecution = pipelineExecutionRepository.findById(pipelineExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Pipeline execution not found with ID: " + pipelineExecutionId));
        
        StageExecution stageExecution = new StageExecution(
                pipelineExecution.getPipelineName(),
                stageName,
                getCurrentUtcTime(),
                ExecutionStatus.PENDING, // Initially set to PENDING, will be updated based on job results
                pipelineExecution
        );
        
        return stageExecutionRepository.save(stageExecution);
    }
    
    /**
     * Update stage execution status and end time.
     *
     * @param stageExecutionId the stage execution ID
     * @param status the new status
     * @param endTime the end time (null for current time)
     * @return the updated stage execution
     */
    public StageExecution updateStageExecution(Long stageExecutionId, ExecutionStatus status, LocalDateTime endTime) {
        StageExecution stageExecution = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Stage execution not found with ID: " + stageExecutionId));
        
        stageExecution.setStatus(status);
        LocalDateTime actualEndTime;
        if (endTime != null) {
            actualEndTime = endTime;
        } else {
            actualEndTime = getCurrentUtcTime();
        }
        stageExecution.setEndTime(actualEndTime);
        
        return stageExecutionRepository.save(stageExecution);
    }
    
    /**
     * Find stage execution by ID.
     *
     * @param stageExecutionId the stage execution ID
     * @return the stage execution if found
     */
    @Transactional(readOnly = true)
    public Optional<StageExecution> findStageExecutionById(Long stageExecutionId) {
        return stageExecutionRepository.findById(stageExecutionId);
    }
    
    /**
     * Find stage execution by pipeline execution and stage name.
     *
     * @param pipelineExecutionId the pipeline execution ID
     * @param stageName the stage name
     * @return the stage execution if found
     */
    @Transactional(readOnly = true)
    public Optional<StageExecution> findStageExecutionByPipelineAndStage(Long pipelineExecutionId, String stageName) {
        PipelineExecution pipelineExecution = pipelineExecutionRepository.findById(pipelineExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Pipeline execution not found with ID: " + pipelineExecutionId));
        
        return stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, stageName);
    }
    
    // Job Execution Operations
    
    /**
     * Create a new job execution.
     *
     * @param stageExecutionId the stage execution ID
     * @param jobName the job name
     * @return the created job execution
     */
    public JobExecution createJobExecution(Long stageExecutionId, String jobId, String jobName) {
        StageExecution stageExecution = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Stage execution not found with ID: " + stageExecutionId));
        
        JobExecution jobExecution = new JobExecution(
                jobId,
                jobName,
                stageExecution.getStageName(),
                stageExecution.getPipelineName(),
                getCurrentUtcTime(),
                ExecutionStatus.PENDING, // Initially set to PENDING, will be updated based on actual execution
                stageExecution
        );
        
        return jobExecutionRepository.save(jobExecution);
    }
    
    /**
     * Update job execution status and end time.
     *
     * @param jobExecutionId the job execution ID
     * @param status the new status
     * @param endTime the end time (null for current time)
     * @return the updated job execution
     */
    public JobExecution updateJobExecution(Long jobExecutionId, ExecutionStatus status, LocalDateTime endTime) {
        JobExecution jobExecution = jobExecutionRepository.findById(jobExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Job execution not found with ID: " + jobExecutionId));
        
        jobExecution.setStatus(status);
        LocalDateTime actualEndTime;
        if (endTime != null) {
            actualEndTime = endTime;
        } else {
            actualEndTime = getCurrentUtcTime();
        }
        jobExecution.setEndTime(actualEndTime);
        
        return jobExecutionRepository.save(jobExecution);
    }
    
    /**
     * Find job execution by ID.
     *
     * @param jobExecutionId the job execution ID
     * @return the job execution if found
     */
    @Transactional(readOnly = true)
    public Optional<JobExecution> findJobExecutionById(Long jobExecutionId) {
        return jobExecutionRepository.findById(jobExecutionId);
    }
    
    /**
     * Find jobs by status list.
     *
     * @param statuses the list of statuses to search for
     * @return the list of job executions with the specified statuses
     */
    @Transactional(readOnly = true)
    public List<JobExecution> findJobsByStatus(List<ExecutionStatus> statuses) {
        return jobExecutionRepository.findByStatusIn(statuses);
    }
    
    /**
     * Find job execution by stage execution and job name.
     *
     * @param stageExecutionId the stage execution ID
     * @param jobName the job name
     * @return the job execution if found
     */
    @Transactional(readOnly = true)
    public Optional<JobExecution> findJobExecutionByStageAndJob(Long stageExecutionId, String jobName) {
        StageExecution stageExecution = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Stage execution not found with ID: " + stageExecutionId));
        
        return jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, jobName);
    }
    
    /**
     * Find job execution by job ID.
     *
     * @param jobId the job ID
     * @return the job execution if found
     */
    @Transactional(readOnly = true)
    public Optional<JobExecution> findJobExecutionByJobId(String jobId) {
        return jobExecutionRepository.findByJobId(jobId);
    }
    
    // Query Operations
    
    /**
     * Get all pipeline executions for a given pipeline name.
     *
     * @param pipelineName the pipeline name
     * @return list of pipeline executions
     */
    @Transactional(readOnly = true)
    public List<PipelineExecution> getPipelineExecutions(String pipelineName) {
        return pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc(pipelineName);
    }
    
    /**
     * Get all pipeline executions for a given git repository URL.
     *
     * @param gitRepo the git repository URL
     * @return list of pipeline executions ordered by pipeline name and run number descending
     */
    @Transactional(readOnly = true)
    public List<PipelineExecution> getPipelineExecutionsByGitRepo(String gitRepo) {
        if (gitRepo == null || gitRepo.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return pipelineExecutionRepository.findByGitRepoOrderByPipelineNameAndRunNoDesc(gitRepo);
    }
    
    /**
     * Get all stage executions for a given pipeline execution.
     *
     * @param pipelineExecutionId the pipeline execution ID
     * @return list of stage executions
     */
    @Transactional(readOnly = true)
    public List<StageExecution> getStageExecutions(Long pipelineExecutionId) {
        PipelineExecution pipelineExecution = pipelineExecutionRepository.findById(pipelineExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Pipeline execution not found with ID: " + pipelineExecutionId));
        
        return stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution);
    }
    
    /**
     * Get all job executions for a given stage execution.
     *
     * @param stageExecutionId the stage execution ID
     * @return list of job executions
     */
    @Transactional(readOnly = true)
    public List<JobExecution> getJobExecutions(Long stageExecutionId) {
        StageExecution stageExecution = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(() -> new IllegalArgumentException("Stage execution not found with ID: " + stageExecutionId));
        
        return jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution);
    }
    
    /**
     * Get all running pipeline executions.
     *
     * @return list of running pipeline executions
     */
    @Transactional(readOnly = true)
    public List<PipelineExecution> getRunningPipelineExecutions() {
        return pipelineExecutionRepository.findRunningExecutions();
    }
    
    /**
     * Find pipeline executions by status list.
     *
     * @param statuses the list of statuses to search for
     * @return list of pipeline executions with the specified statuses
     */
    @Transactional(readOnly = true)
    public List<PipelineExecution> findPipelinesByStatus(List<ExecutionStatus> statuses) {
        return pipelineExecutionRepository.findByStatusIn(statuses);
    }
    
    /**
     * Get all running stage executions.
     *
     * @return list of running stage executions
     */
    @Transactional(readOnly = true)
    public List<StageExecution> getRunningStageExecutions() {
        return stageExecutionRepository.findRunningExecutions();
    }
    
    /**
     * Get all running job executions.
     *
     * @return list of running job executions
     */
    @Transactional(readOnly = true)
    public List<JobExecution> getRunningJobExecutions() {
        return jobExecutionRepository.findRunningExecutions();
    }
}
