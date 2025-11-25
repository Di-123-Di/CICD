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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import com.company.cicd.common.util.TimeUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;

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

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "log_location", length = 500)
    private String logLocation;

    @Column(name = "artifact_urls", columnDefinition = "TEXT")
    private String artifactUrls; // Stored as JSON array string

    // Default constructor
    public JobExecution() {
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
    @SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobExecution(String jobId, String jobName, String stageName, String pipelineName, LocalDateTime startTime,
            ExecutionStatus status, StageExecution stageExecution) {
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

    @SuppressFBWarnings("EI_EXPOSE_REP")
    public StageExecution getStageExecution() {
        return stageExecution;
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2")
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

    public String getLogLocation() {
        return logLocation;
    }

    public void setLogLocation(String logLocation) {
        this.logLocation = logLocation;
    }

    /**
     * Gets the artifact URLs as a list.
     * 
     * @return list of artifact URLs, or empty list if none
     */
    public List<String> getArtifactUrls() {
        if (artifactUrls == null || artifactUrls.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            // Simple JSON array parsing (e.g., ["url1", "url2"])
            // Remove brackets and split by comma
            String content = artifactUrls.trim();
            if (content.startsWith("[") && content.endsWith("]")) {
                content = content.substring(1, content.length() - 1);
            }
            if (content.isEmpty()) {
                return new ArrayList<>();
            }
            List<String> urls = new ArrayList<>();
            // Split by comma and remove quotes
            String[] parts = content.split(",");
            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                    trimmed = trimmed.substring(1, trimmed.length() - 1);
                }
                if (!trimmed.isEmpty()) {
                    urls.add(trimmed);
                }
            }
            return urls;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * Sets the artifact URLs from a list.
     * 
     * @param artifactUrls list of artifact URLs
     */
    public void setArtifactUrls(List<String> artifactUrls) {
        if (artifactUrls == null || artifactUrls.isEmpty()) {
            this.artifactUrls = null;
            return;
        }
        // Convert list to JSON array string
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < artifactUrls.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append("\"").append(artifactUrls.get(i).replace("\"", "\\\"")).append("\"");
        }
        sb.append("]");
        this.artifactUrls = sb.toString();
    }

    /**
     * Gets the artifact URLs as raw JSON string.
     * 
     * @return JSON string representation of artifact URLs
     */
    public String getArtifactUrlsJson() {
        return artifactUrls;
    }

    /**
     * Sets the artifact URLs from raw JSON string.
     * 
     * @param artifactUrlsJson JSON string representation of artifact URLs
     */
    public void setArtifactUrlsJson(String artifactUrlsJson) {
        this.artifactUrls = artifactUrlsJson;
    }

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
                ", logLocation='" + logLocation + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
