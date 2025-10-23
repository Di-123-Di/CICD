package com.company.cicd.database.entity;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity representing a stage execution within a pipeline.
 * Stores information about each execution of a stage including timing, status,
 * and pipeline reference.
 */
@Entity
@Table(name = "stage_executions", indexes = {
        @Index(name = "idx_stage_executions_pipeline_name", columnList = "pipeline_name"),
        @Index(name = "idx_stage_executions_stage_name", columnList = "stage_name"),
        @Index(name = "idx_stage_executions_pipeline_execution_id", columnList = "pipeline_execution_id"),
        @Index(name = "idx_stage_executions_status", columnList = "status"),
        @Index(name = "idx_stage_executions_start_time", columnList = "start_time"),
        @Index(name = "idx_stage_executions_pipeline_stage", columnList = "pipeline_name, stage_name")
})
public class StageExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Pipeline name cannot be blank")
    @Column(name = "pipeline_name", nullable = false)
    private String pipelineName;

    @NotBlank(message = "Stage name cannot be blank")
    @Column(name = "stage_name", nullable = false)
    private String stageName;

    @NotNull(message = "Start time cannot be null")
    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @NotNull(message = "Status cannot be null")
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ExecutionStatus status;

    @NotNull(message = "Pipeline execution cannot be null")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pipeline_execution_id", nullable = false)
    private PipelineExecution pipelineExecution;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "stageExecution", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<JobExecution> jobExecutions = new ArrayList<>();

    // Default constructor
    public StageExecution() {
    }

    // Constructor with required fields
<<<<<<< HEAD
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public StageExecution(String pipelineName, String stageName, LocalDateTime startTime, ExecutionStatus status,
            PipelineExecution pipelineExecution) {
=======
    @SuppressFBWarnings("EI_EXPOSE_REP2")
    public StageExecution(String pipelineName, String stageName, LocalDateTime startTime, ExecutionStatus status, PipelineExecution pipelineExecution) {
>>>>>>> rabbitmq-test
        this.pipelineName = pipelineName;
        this.stageName = stageName;
        this.startTime = startTime;
        this.status = status;
        this.pipelineExecution = pipelineExecution;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPipelineName() {
        return pipelineName;
    }

    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }

    public String getStageName() {
        return stageName;
    }

    public void setStageName(String stageName) {
        this.stageName = stageName;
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
    public PipelineExecution getPipelineExecution() {
        return pipelineExecution;
    }

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
=======
    
    @SuppressFBWarnings("EI_EXPOSE_REP")
    public PipelineExecution getPipelineExecution() {
        return pipelineExecution;
    }
    
    @SuppressFBWarnings("EI_EXPOSE_REP2")
>>>>>>> rabbitmq-test
    public void setPipelineExecution(PipelineExecution pipelineExecution) {
        this.pipelineExecution = pipelineExecution;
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
    
    @SuppressFBWarnings("EI_EXPOSE_REP")
>>>>>>> rabbitmq-test
    public List<JobExecution> getJobExecutions() {
        return jobExecutions != null ? new ArrayList<>(jobExecutions) : new ArrayList<>();
    }
<<<<<<< HEAD

=======
    
    @SuppressFBWarnings("EI_EXPOSE_REP2")
>>>>>>> rabbitmq-test
    public void setJobExecutions(List<JobExecution> jobExecutions) {
        this.jobExecutions = jobExecutions != null ? new ArrayList<>(jobExecutions) : new ArrayList<>();
    }

    public void addJobExecution(JobExecution jobExecution) {
        jobExecutions.add(jobExecution);
        jobExecution.setStageExecution(this);
    }

    public void removeJobExecution(JobExecution jobExecution) {
        jobExecutions.remove(jobExecution);
        jobExecution.setStageExecution(null);
    }

<<<<<<< HEAD
=======
    /**
     * Gets the pipeline execution ID for toString method.
     *
     * @return the pipeline execution ID or null
     */
    private Long getPipelineExecutionId() {
        if (pipelineExecution != null) {
            return pipelineExecution.getId();
        } else {
            return null;
        }
    }
    
>>>>>>> rabbitmq-test
    @Override
    public String toString() {
        return "StageExecution{" +
                "id=" + id +
                ", pipelineName='" + pipelineName + '\'' +
                ", stageName='" + stageName + '\'' +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                ", status=" + status +
                ", pipelineExecutionId=" + getPipelineExecutionId() +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
