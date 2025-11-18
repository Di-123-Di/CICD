package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * DTO for individual job execution status.
 */
public class JobStatus {

    /**
     * Enum representing the status of a job execution.
     */
    public enum Status {
        PENDING, RUNNING, SUCCESS, FAILED, SKIPPED
    }

    @JsonProperty("jobId")
    private String jobId;

    @JsonProperty("jobName")
    private String jobName;

    @JsonProperty("status")
    private Status status;

    @JsonProperty("message")
    private String message;

    @JsonProperty("startedAt")
    private LocalDateTime startedAt;

    @JsonProperty("completedAt")
    private LocalDateTime completedAt;

    @JsonProperty("exitCode")
    private Integer exitCode;

    @JsonProperty("logs")
    private String logs;

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobStatus() {
    }

    /**
     * Copy constructor for defensive copying.
     */
    public JobStatus(JobStatus other) {
        this.jobId = other.jobId;
        this.jobName = other.jobName;
        this.status = other.status;
        this.message = other.message;
        this.startedAt = other.startedAt;
        this.completedAt = other.completedAt;
        this.exitCode = other.exitCode;
        this.logs = other.logs;
    }

    /**
     * Constructor for creating a job status.
     *
     * @param jobId   the job ID
     * @param jobName the job name
     * @param status  the job status
     * @param message the status message
     */
    public JobStatus(String jobId, String jobName, Status status, String message) {
        this.jobId = jobId;
        this.jobName = jobName;
        this.status = status;
        this.message = message;
    }

    /**
     * Builder pattern for creating job status.
     */
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private JobStatus jobStatus = new JobStatus();

        public Builder jobId(String jobId) {
            jobStatus.jobId = jobId;
            return this;
        }

        public Builder jobName(String jobName) {
            jobStatus.jobName = jobName;
            return this;
        }

        public Builder status(Status status) {
            jobStatus.status = status;
            return this;
        }

        public Builder message(String message) {
            jobStatus.message = message;
            return this;
        }

        public Builder startedAt(LocalDateTime startedAt) {
            jobStatus.startedAt = startedAt;
            return this;
        }

        public Builder completedAt(LocalDateTime completedAt) {
            jobStatus.completedAt = completedAt;
            return this;
        }

        public Builder exitCode(Integer exitCode) {
            jobStatus.exitCode = exitCode;
            return this;
        }

        public Builder logs(String logs) {
            jobStatus.logs = logs;
            return this;
        }

        public JobStatus build() {
            return new JobStatus(jobStatus);
        }
    }

    // Getters and setters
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

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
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

    public Integer getExitCode() {
        return exitCode;
    }

    public void setExitCode(Integer exitCode) {
        this.exitCode = exitCode;
    }

    public String getLogs() {
        return logs;
    }

    public void setLogs(String logs) {
        this.logs = logs;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        JobStatus jobStatus = (JobStatus) o;
        return Objects.equals(jobId, jobStatus.jobId) &&
                Objects.equals(jobName, jobStatus.jobName) &&
                Objects.equals(status, jobStatus.status) &&
                Objects.equals(message, jobStatus.message) &&
                Objects.equals(startedAt, jobStatus.startedAt) &&
                Objects.equals(completedAt, jobStatus.completedAt) &&
                Objects.equals(exitCode, jobStatus.exitCode) &&
                Objects.equals(logs, jobStatus.logs);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, jobName, status, message, startedAt, completedAt, exitCode, logs);
    }

    @Override
    public String toString() {
        return "JobStatus{" +
                "jobId='" + jobId + '\'' +
                ", jobName='" + jobName + '\'' +
                ", status='" + status + '\'' +
                ", message='" + message + '\'' +
                ", startedAt=" + startedAt +
                ", completedAt=" + completedAt +
                ", exitCode=" + exitCode +
                '}';
    }
}
