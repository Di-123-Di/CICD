package com.company.cicd.common.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.company.cicd.common.dto.common.JobResult;
import com.company.cicd.common.dto.common.JobStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Response DTO for job execution.
 * Contains the job execution result and status information.
 */
public class JobExecutionResponse {

    @JsonProperty("jobId")
    private String jobId;

    @JsonProperty("jobName")
    private String jobName;

    @JsonProperty("status")
    private JobStatus status;

    @JsonProperty("result")
    private JobResult result;

    @JsonProperty("startedAt")
    private LocalDateTime startedAt;

    @JsonProperty("completedAt")
    private LocalDateTime completedAt;

    @JsonProperty("duration")
    private long duration; // in milliseconds

    @JsonProperty("message")
    private String message;

    @JsonProperty("error")
    private String error;

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobExecutionResponse() {
    }

    /**
     * Constructor for creating a job execution response.
     *
     * @param jobId   the job ID
     * @param jobName the job name
     * @param status  the job status
     * @param result  the job result
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobExecutionResponse(String jobId, String jobName, JobStatus status, JobResult result) {
        this.jobId = jobId;
        this.jobName = jobName;
        this.status = status;
        this.result = result;
        this.startedAt = LocalDateTime.now();
    }

    /**
     * Constructor for creating a successful response.
     *
     * @param jobId   the job ID
     * @param jobName the job name
     * @param result  the job result
     */
    public static JobExecutionResponse success(String jobId, String jobName, JobResult result) {
        JobExecutionResponse response = new JobExecutionResponse(jobId, jobName, JobStatus.SUCCESS, result);
        response.setCompletedAt(LocalDateTime.now());
        response.setMessage("Job executed successfully");
        response.calculateDuration();
        return response;
    }

    /**
     * Constructor for creating a failed response.
     *
     * @param jobId   the job ID
     * @param jobName the job name
     * @param error   the error message
     */
    public static JobExecutionResponse failure(String jobId, String jobName, String error) {
        JobExecutionResponse response = new JobExecutionResponse(jobId, jobName, JobStatus.FAILED, null);
        response.setCompletedAt(LocalDateTime.now());
        response.setError(error);
        response.setMessage("Job execution failed");
        response.calculateDuration();
        return response;
    }

    /**
     * Constructor for creating a running response.
     *
     * @param jobId   the job ID
     * @param jobName the job name
     */
    public static JobExecutionResponse running(String jobId, String jobName) {
        JobExecutionResponse response = new JobExecutionResponse(jobId, jobName, JobStatus.RUNNING, null);
        response.setStartedAt(LocalDateTime.now());
        response.setMessage("Job is running");
        return response;
    }

    /**
     * Gets the job ID.
     *
     * @return the job ID
     */
    public String getJobId() {
        return jobId;
    }

    /**
     * Sets the job ID.
     *
     * @param jobId the job ID
     */
    public void setJobId(String jobId) {
        this.jobId = jobId;
    }

    /**
     * Gets the job name.
     *
     * @return the job name
     */
    public String getJobName() {
        return jobName;
    }

    /**
     * Sets the job name.
     *
     * @param jobName the job name
     */
    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    /**
     * Gets the job status.
     *
     * @return the job status
     */
    public JobStatus getStatus() {
        return status;
    }

    /**
     * Sets the job status.
     *
     * @param status the job status
     */
    public void setStatus(JobStatus status) {
        this.status = status;
    }

    /**
     * Gets the job result.
     *
     * @return the job result
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP")
    public JobResult getResult() {
        return result;
    }

    /**
     * Sets the job result.
     *
     * @param result the job result
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public void setResult(JobResult result) {
        this.result = result;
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
     * Gets the duration in milliseconds.
     *
     * @return the duration in milliseconds
     */
    public long getDuration() {
        return duration;
    }

    /**
     * Sets the duration in milliseconds.
     *
     * @param duration the duration in milliseconds
     */
    public void setDuration(long duration) {
        this.duration = duration;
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
     * Checks if the job was successful.
     *
     * @return true if successful, false otherwise
     */
    @JsonIgnore
    public boolean isSuccess() {
        return status == JobStatus.SUCCESS;
    }

    /**
     * Checks if the job failed.
     *
     * @return true if failed, false otherwise
     */
    @JsonIgnore
    public boolean isFailed() {
        return status == JobStatus.FAILED;
    }

    /**
     * Checks if the job is running.
     *
     * @return true if running, false otherwise
     */
    @JsonIgnore
    public boolean isRunning() {
        return status == JobStatus.RUNNING;
    }

    /**
     * Calculates and sets the duration.
     */
    public void calculateDuration() {
        if (startedAt != null && completedAt != null) {
            this.duration = java.time.Duration.between(startedAt, completedAt).toMillis();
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
        JobExecutionResponse that = (JobExecutionResponse) o;
        return duration == that.duration &&
                Objects.equals(jobId, that.jobId) &&
                Objects.equals(jobName, that.jobName) &&
                status == that.status &&
                Objects.equals(result, that.result) &&
                Objects.equals(startedAt, that.startedAt) &&
                Objects.equals(completedAt, that.completedAt) &&
                Objects.equals(message, that.message) &&
                Objects.equals(error, that.error);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, jobName, status, result, startedAt, completedAt, duration, message, error);
    }

    @Override
    public String toString() {
        return "JobExecutionResponse{" +
                "jobId='" + jobId + '\'' +
                ", jobName='" + jobName + '\'' +
                ", status=" + status +
                ", result=" + result +
                ", startedAt=" + startedAt +
                ", completedAt=" + completedAt +
                ", duration=" + duration +
                ", message='" + message + '\'' +
                ", error='" + error + '\'' +
                '}';
    }
}
