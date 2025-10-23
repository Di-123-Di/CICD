package com.company.cicd.database.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import java.time.LocalDateTime;

/**
 * Entity representing a job execution within a stage.
 * Stores information about each execution of a job including timing, status,
 * and stage reference.
 */
@Entity
@Table(name = "job_executions", indexes = {
        @Index(name = "idx_job_executions_job_name", columnList = "job_name"),
        @Index(name = "idx_job_executions_stage_name", columnList = "stage_name"),
        @Index(name = "idx_job_executions_pipeline_name", columnList = "pipeline_name"),
        @Index(name = "idx_job_executions_stage_execution_id", columnList = "stage_execution_id"),
        @Index(name = "idx_job_executions_status", columnList = "status"),
        @Index(name = "idx_job_executions_start_time", columnList = "start_time"),
        @Index(name = "idx_job_executions_pipeline_stage_job", columnList = "pipeline_name, stage_name, job_name")
})
public class JobExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Job ID cannot be blank")
    @Column(name = "job_id", nullable = false, unique = true)
    private String jobId;

    @NotBlank(message = "Job name cannot be blank")
    @Column(name = "job_name", nullable = false)
    private String jobName;

    @NotBlank(message = "Stage name cannot be blank")
    @Column(name = "stage_name", nullable = false)
    private String stageName;

    @NotBlank(message = "Pipeline name cannot be blank")
    @Column(name = "pipeline_name", nullable = false)
    private String pipelineName;

    @NotNull(message = "Start time cannot be null")
    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @NotNull(message = "Status cannot be null")
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ExecutionStatus status;

    @NotNull(message = "Stage execution cannot be null")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_execution_id", nullable = false)
    private StageExecution stageExecution;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Default constructor
    public JobExecution() {
    }

    // Constructor with required fields
<<<<<<< HEAD
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobExecution(String jobId, String jobName, String stageName, String pipelineName, LocalDateTime startTime,
            ExecutionStatus status, StageExecution stageExecution) {
=======
    @SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobExecution(String jobId, String jobName, String stageName, String pipelineName, LocalDateTime startTime, ExecutionStatus status, StageExecution stageExecution) {
>>>>>>> rabbitmq-test
        this.jobId = jobId;
        this.jobName = jobName;
        this.stageName = stageName;
        this.pipelineName = pipelineName;
        this.startTime = startTime;
        this.status = status;
        this.stageExecution = stageExecution;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getJobId() {
        return jobId;
    }

    public void setJobId(String jobId) {
        this.jobId = jobId;
    }

    public String getJobName() {
        return jobName;
    }

    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    public String getStageName() {
        return stageName;
    }

    public void setStageName(String stageName) {
        this.stageName = stageName;
    }

    public String getPipelineName() {
        return pipelineName;
    }

    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public void setStatus(ExecutionStatus status) {
        this.status = status;
    }
<<<<<<< HEAD

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP")
    public StageExecution getStageExecution() {
        return stageExecution;
    }

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
=======
    
    @SuppressFBWarnings("EI_EXPOSE_REP")
    public StageExecution getStageExecution() {
        return stageExecution;
    }
    
    @SuppressFBWarnings("EI_EXPOSE_REP2")
>>>>>>> rabbitmq-test
    public void setStageExecution(StageExecution stageExecution) {
        this.stageExecution = stageExecution;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

<<<<<<< HEAD
=======
    /**
     * Gets the stage execution ID for toString method.
     *
     * @return the stage execution ID or null
     */
    private Long getStageExecutionId() {
        if (stageExecution != null) {
            return stageExecution.getId();
        } else {
            return null;
        }
    }
    
>>>>>>> rabbitmq-test
    @Override
    public String toString() {
        return "JobExecution{" +
                "id=" + id +
                ", jobId='" + jobId + '\'' +
                ", jobName='" + jobName + '\'' +
                ", stageName='" + stageName + '\'' +
                ", pipelineName='" + pipelineName + '\'' +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                ", status=" + status +
                ", stageExecutionId=" + getStageExecutionId() +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
