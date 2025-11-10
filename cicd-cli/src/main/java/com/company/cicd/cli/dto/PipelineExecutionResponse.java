package com.company.cicd.cli.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Response DTO for pipeline execution status.
 * This matches the Pipeline Service API.
 */
public class PipelineExecutionResponse {

    @JsonProperty("executionId")
    private String executionId;

    @JsonProperty("status")
    private String status;

    @JsonProperty("message")
    private String message;

    @JsonProperty("pipelineName")
    private String pipelineName;

    @JsonProperty("totalJobs")
    private Integer totalJobs;

    @JsonProperty("completedJobs")
    private Integer completedJobs;

    @JsonProperty("failedJobs")
    private Integer failedJobs;

    @JsonProperty("orderedJobs")
    private List<JobExecutionRequest> orderedJobs;

    @JsonProperty("runNumber")
    private Integer runNumber;

    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineExecutionResponse() {
        this.completedJobs = 0;
        this.failedJobs = 0;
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
                Objects.equals(orderedJobs, that.orderedJobs) &&
                Objects.equals(runNumber, that.runNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(executionId, status, message, pipelineName, totalJobs, completedJobs, failedJobs,
                orderedJobs, runNumber);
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
                ", orderedJobs=" + orderedJobs +
                ", runNumber=" + runNumber +
                '}';
    }
}
