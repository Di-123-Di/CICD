package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Response DTO for pipeline execution status.
 */
@Schema(description = "Response model containing pipeline execution status and results")
public class PipelineExecutionResponse {

    @Schema(description = "Unique execution ID", example = "exec-123")
    @JsonProperty("executionId")
    private String executionId;

    @Schema(description = "Current execution status", example = "RUNNING", allowableValues = {"PENDING", "RUNNING", "SUCCESS", "FAILED", "CANCELLED"})
    @JsonProperty("status")
    private String status;

    @Schema(description = "Status message", example = "Pipeline execution in progress")
    @JsonProperty("message")
    private String message;

    @Schema(description = "Name of the pipeline", example = "my-pipeline")
    @JsonProperty("pipelineName")
    private String pipelineName;

    @Schema(description = "Total number of jobs in the pipeline", example = "10")
    @JsonProperty("totalJobs")
    private Integer totalJobs;

    @Schema(description = "Number of completed jobs", example = "5")
    @JsonProperty("completedJobs")
    private Integer completedJobs;

    @Schema(description = "Number of failed jobs", example = "0")
    @JsonProperty("failedJobs")
    private Integer failedJobs;

    @Schema(description = "Timestamp when execution started", example = "2024-01-15T10:30:00")
    @JsonProperty("startedAt")
    private LocalDateTime startedAt;

    @Schema(description = "Timestamp when execution completed", example = "2024-01-15T10:35:00")
    @JsonProperty("completedAt")
    private LocalDateTime completedAt;

    @Schema(description = "List of jobs ordered for execution")
    @JsonProperty("orderedJobs")
    private List<JobExecutionRequest> orderedJobs;

    @Schema(description = "Run number for this pipeline execution", example = "1")
    @JsonProperty("runNumber")
    private Integer runNumber;

    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineExecutionResponse() {
        this.startedAt = LocalDateTime.now();
        this.completedJobs = 0;
        this.failedJobs = 0;
    }

    /**
     * Constructor for creating a pipeline execution response.
     *
     * @param executionId the execution ID
     * @param status the execution status
     * @param message the status message
     */
    public PipelineExecutionResponse(String executionId, String status, String message) {
        this();
        this.executionId = executionId;
        this.status = status;
        this.message = message;
    }

    /**
     * Copy constructor for defensive copying.
     */
    public PipelineExecutionResponse(PipelineExecutionResponse other) {
        this.executionId = other.executionId;
        this.status = other.status;
        this.message = other.message;
        this.pipelineName = other.pipelineName;
        this.totalJobs = other.totalJobs;
        this.completedJobs = other.completedJobs;
        this.failedJobs = other.failedJobs;
        this.startedAt = other.startedAt;
        this.completedAt = other.completedAt;
        this.runNumber = other.runNumber;
        if (other.orderedJobs != null) {
            this.orderedJobs = new ArrayList<>(other.orderedJobs);
        } else {
            this.orderedJobs = null;
        }
    }

    /**
     * Builder pattern for creating responses.
     */
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private PipelineExecutionResponse response = new PipelineExecutionResponse();

        public Builder executionId(String executionId) {
            response.executionId = executionId;
            return this;
        }

        public Builder status(String status) {
            response.status = status;
            return this;
        }

        public Builder message(String message) {
            response.message = message;
            return this;
        }

        public Builder pipelineName(String pipelineName) {
            response.pipelineName = pipelineName;
            return this;
        }

        public Builder totalJobs(Integer totalJobs) {
            response.totalJobs = totalJobs;
            return this;
        }

        public Builder completedJobs(Integer completedJobs) {
            response.completedJobs = completedJobs;
            return this;
        }

        public Builder failedJobs(Integer failedJobs) {
            response.failedJobs = failedJobs;
            return this;
        }

        public Builder startedAt(LocalDateTime startedAt) {
            response.startedAt = startedAt;
            return this;
        }

        public Builder completedAt(LocalDateTime completedAt) {
            response.completedAt = completedAt;
            return this;
        }

        public Builder orderedJobs(List<JobExecutionRequest> orderedJobs) {
            response.orderedJobs = orderedJobs;
            return this;
        }

        public Builder runNumber(Integer runNumber) {
            response.runNumber = runNumber;
            return this;
        }

        public PipelineExecutionResponse build() {
            return new PipelineExecutionResponse(response);
        }
    }

    // Getters and setters
    public String getExecutionId() {
        return executionId;
    }

    public void setExecutionId(String executionId) {
        this.executionId = executionId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPipelineName() {
        return pipelineName;
    }

    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }

    public Integer getTotalJobs() {
        return totalJobs;
    }

    public void setTotalJobs(Integer totalJobs) {
        this.totalJobs = totalJobs;
    }

    public Integer getCompletedJobs() {
        return completedJobs;
    }

    public void setCompletedJobs(Integer completedJobs) {
        this.completedJobs = completedJobs;
    }

    public Integer getFailedJobs() {
        return failedJobs;
    }

    public void setFailedJobs(Integer failedJobs) {
        this.failedJobs = failedJobs;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public List<JobExecutionRequest> getOrderedJobs() {
        if (orderedJobs != null) {
            return new ArrayList<>(orderedJobs);
        } else {
            return null;
        }
    }

    public void setOrderedJobs(List<JobExecutionRequest> orderedJobs) {
        if (orderedJobs != null) {
            this.orderedJobs = new ArrayList<>(orderedJobs);
        } else {
            this.orderedJobs = null;
        }
    }

    public Integer getRunNumber() {
        return runNumber;
    }

    public void setRunNumber(Integer runNumber) {
        this.runNumber = runNumber;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        PipelineExecutionResponse that = (PipelineExecutionResponse) o;
        return Objects.equals(executionId, that.executionId) &&
               Objects.equals(status, that.status) &&
               Objects.equals(message, that.message) &&
               Objects.equals(pipelineName, that.pipelineName) &&
               Objects.equals(totalJobs, that.totalJobs) &&
               Objects.equals(completedJobs, that.completedJobs) &&
               Objects.equals(failedJobs, that.failedJobs) &&
               Objects.equals(startedAt, that.startedAt) &&
               Objects.equals(completedAt, that.completedAt) &&
               Objects.equals(runNumber, that.runNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(executionId, status, message, pipelineName, totalJobs, completedJobs, failedJobs, startedAt, completedAt, runNumber);
    }

    @Override
    public String toString() {
        return "PipelineExecutionResponse{" +
                "executionId='" + executionId + '\'' +
                ", status='" + status + '\'' +
                ", message='" + message + '\'' +
                ", pipelineName='" + pipelineName + '\'' +
                ", totalJobs=" + totalJobs +
                ", completedJobs=" + completedJobs +
                ", failedJobs=" + failedJobs +
                ", startedAt=" + startedAt +
                ", completedAt=" + completedAt +
                ", runNumber=" + runNumber +
                '}';
    }
}
