package com.company.cicd.common.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.company.cicd.common.dto.common.JobResult;
import com.company.cicd.common.dto.common.ExecutionStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Response DTO for pipeline execution.
 * Contains the execution results and status information.
 */
public class PipelineExecutionResponse {

    @JsonProperty("executionId")
    private String executionId;

    @JsonProperty("status")
    private ExecutionStatus status;

    @JsonProperty("results")
    private List<JobResult> results;

    @JsonProperty("startedAt")
    private LocalDateTime startedAt;

    @JsonProperty("completedAt")
    private LocalDateTime completedAt;

    @JsonProperty("totalDuration")
    private long totalDuration;

    @JsonProperty("message")
    private String message;

    @JsonProperty("error")
    private String error;

    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineExecutionResponse() {
        this.results = new ArrayList<>();
    }

    /**
     * Constructor for creating a pipeline execution response.
     *
     * @param executionId the execution ID
     * @param status      the execution status
     * @param results     the job results
     */
    public PipelineExecutionResponse(String executionId, ExecutionStatus status, List<JobResult> results) {
        this();
        this.executionId = executionId;
        this.status = status;
        if (results != null) {
            this.results = new ArrayList<>(results);
        } else {
            this.results = new ArrayList<>();
        }
        this.startedAt = LocalDateTime.now();
    }

    /**
     * Constructor for creating a successful response.
     *
     * @param executionId the execution ID
     * @param results     the job results
     */
    public static PipelineExecutionResponse success(String executionId, List<JobResult> results) {
        PipelineExecutionResponse response = new PipelineExecutionResponse(executionId, ExecutionStatus.SUCCESS,
                results);
        response.setCompletedAt(LocalDateTime.now());
        response.setMessage("Pipeline execution completed successfully");
        return response;
    }

    /**
     * Constructor for creating a failed response.
     *
     * @param executionId the execution ID
     * @param error       the error message
     */
    public static PipelineExecutionResponse failure(String executionId, String error) {
        PipelineExecutionResponse response = new PipelineExecutionResponse(executionId, ExecutionStatus.FAILED,
                new ArrayList<>());
        response.setCompletedAt(LocalDateTime.now());
        response.setError(error);
        response.setMessage("Pipeline execution failed");
        return response;
    }

    /**
     * Gets the execution ID.
     *
     * @return the execution ID
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * Sets the execution ID.
     *
     * @param executionId the execution ID
     */
    public void setExecutionId(String executionId) {
        this.executionId = executionId;
    }

    /**
     * Gets the execution status.
     *
     * @return the execution status
     */
    public ExecutionStatus getStatus() {
        return status;
    }

    /**
     * Sets the execution status.
     *
     * @param status the execution status
     */
    public void setStatus(ExecutionStatus status) {
        this.status = status;
    }

    /**
     * Gets the job results.
     *
     * @return the job results
     */
    public List<JobResult> getResults() {
        return new ArrayList<>(results);
    }

    /**
     * Sets the job results.
     *
     * @param results the job results
     */
    public void setResults(List<JobResult> results) {
        if (results != null) {
            this.results = new ArrayList<>(results);
        } else {
            this.results = new ArrayList<>();
        }
    }

    /**
     * Adds a job result.
     *
     * @param result the job result to add
     */
    public void addResult(JobResult result) {
        if (result != null) {
            this.results.add(result);
        }
    }

    /**
     * Gets the started timestamp.
     *
     * @return the started timestamp
     */
    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    /**
     * Sets the started timestamp.
     *
     * @param startedAt the started timestamp
     */
    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    /**
     * Gets the completed timestamp.
     *
     * @return the completed timestamp
     */
    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    /**
     * Sets the completed timestamp.
     *
     * @param completedAt the completed timestamp
     */
    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    /**
     * Gets the total duration in milliseconds.
     *
     * @return the total duration
     */
    public long getTotalDuration() {
        return totalDuration;
    }

    /**
     * Sets the total duration in milliseconds.
     *
     * @param totalDuration the total duration
     */
    public void setTotalDuration(long totalDuration) {
        this.totalDuration = totalDuration;
    }

    /**
     * Gets the message.
     *
     * @return the message
     */
    public String getMessage() {
        return message;
    }

    /**
     * Sets the message.
     *
     * @param message the message
     */
    public void setMessage(String message) {
        this.message = message;
    }

    /**
     * Gets the error message.
     *
     * @return the error message
     */
    public String getError() {
        return error;
    }

    /**
     * Sets the error message.
     *
     * @param error the error message
     */
    public void setError(String error) {
        this.error = error;
    }

    /**
     * Checks if the execution was successful.
     *
     * @return true if successful, false otherwise
     */
    @JsonIgnore
    public boolean isSuccess() {
        return status == ExecutionStatus.SUCCESS;
    }

    /**
     * Checks if the execution failed.
     *
     * @return true if failed, false otherwise
     */
    @JsonIgnore
    public boolean isFailed() {
        return status == ExecutionStatus.FAILED;
    }

    /**
     * Calculates and sets the total duration.
     */
    public void calculateDuration() {
        if (startedAt != null && completedAt != null) {
            this.totalDuration = java.time.Duration.between(startedAt, completedAt).toMillis();
        }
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
        return totalDuration == that.totalDuration &&
                Objects.equals(executionId, that.executionId) &&
                status == that.status &&
                Objects.equals(results, that.results) &&
                Objects.equals(startedAt, that.startedAt) &&
                Objects.equals(completedAt, that.completedAt) &&
                Objects.equals(message, that.message) &&
                Objects.equals(error, that.error);
    }

    @Override
    public int hashCode() {
        return Objects.hash(executionId, status, results, startedAt, completedAt, totalDuration, message, error);
    }

    @Override
    public String toString() {
        return "PipelineExecutionResponse{" +
                "executionId='" + executionId + '\'' +
                ", status=" + status +
                ", results=" + results +
                ", startedAt=" + startedAt +
                ", completedAt=" + completedAt +
                ", totalDuration=" + totalDuration +
                ", message='" + message + '\'' +
                ", error='" + error + '\'' +
                '}';
    }
}
