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
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import com.company.cicd.common.util.TimeUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity representing a pipeline execution.
 * Stores information about each execution of a pipeline including timing,
 * status, and Git information.
 */
@Entity
@Table(name = "pipeline_executions", indexes = {
        @Index(name = "idx_pipeline_executions_pipeline_name", columnList = "pipeline_name"),
        @Index(name = "idx_pipeline_executions_run_no", columnList = "pipeline_name, run_no"),
        @Index(name = "idx_pipeline_executions_status", columnList = "status"),
        @Index(name = "idx_pipeline_executions_git_hash", columnList = "git_hash"),
        @Index(name = "idx_pipeline_executions_git_branch", columnList = "git_branch"),
        @Index(name = "idx_pipeline_executions_start_time", columnList = "start_time")
}, uniqueConstraints = {
        @UniqueConstraint(name = "idx_pipeline_executions_unique_run", columnNames = { "pipeline_name", "run_no" })
})
public class PipelineExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    @NotNull(message = "Run number cannot be null")
    @Positive(message = "Run number must be positive")
    @Column(name = "run_no", nullable = false)
    private Integer runNo;

    @Column(name = "git_hash", length = 40)
    private String gitHash;

    @Column(name = "git_branch")
    private String gitBranch;

    @Column(name = "git_repo", length = 500)
    private String gitRepo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "pipelineExecution", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<StageExecution> stageExecutions = new ArrayList<>();

    // Default constructor
    public PipelineExecution() {
    }

    // JPA lifecycle callbacks for UTC timestamp management
    @PrePersist
    protected void onCreate() {
        createdAt = TimeUtil.now();
        updatedAt = TimeUtil.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = TimeUtil.now();
    }

    // Constructor with required fields
    public PipelineExecution(String pipelineName, LocalDateTime startTime, ExecutionStatus status, Integer runNo) {
        this.pipelineName = pipelineName;
        this.startTime = startTime;
        this.status = status;
        this.runNo = runNo;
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

    public Integer getRunNo() {
        return runNo;
    }

    public void setRunNo(Integer runNo) {
        this.runNo = runNo;
    }

    public String getGitHash() {
        return gitHash;
    }

    public void setGitHash(String gitHash) {
        this.gitHash = gitHash;
    }

    public String getGitBranch() {
        return gitBranch;
    }

    public void setGitBranch(String gitBranch) {
        this.gitBranch = gitBranch;
    }

    public String getGitRepo() {
        return gitRepo;
    }

    public void setGitRepo(String gitRepo) {
        this.gitRepo = gitRepo;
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
    
    @SuppressFBWarnings("EI_EXPOSE_REP")
    public List<StageExecution> getStageExecutions() {
        if (stageExecutions != null) {
            return new ArrayList<>(stageExecutions);
        } else {
            return new ArrayList<>();
        }
    }
    
    @SuppressFBWarnings("EI_EXPOSE_REP2")
    public void setStageExecutions(List<StageExecution> stageExecutions) {
        if (stageExecutions != null) {
            this.stageExecutions = new ArrayList<>(stageExecutions);
        } else {
            this.stageExecutions = new ArrayList<>();
        }
    }

    public void addStageExecution(StageExecution stageExecution) {
        stageExecutions.add(stageExecution);
        stageExecution.setPipelineExecution(this);
    }

    public void removeStageExecution(StageExecution stageExecution) {
        stageExecutions.remove(stageExecution);
        stageExecution.setPipelineExecution(null);
    }

    @Override
    public String toString() {
        return "PipelineExecution{" +
                "id=" + id +
                ", pipelineName='" + pipelineName + '\'' +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                ", status=" + status +
                ", runNo=" + runNo +
                ", gitHash='" + gitHash + '\'' +
                ", gitBranch='" + gitBranch + '\'' +
                ", gitRepo='" + gitRepo + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
