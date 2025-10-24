package com.company.cicd.common.message;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.Objects;
import com.company.cicd.common.util.TimeUtil;

/**
 * Message structure for job status updates in RabbitMQ.
 * Used to communicate job execution status back to the pipeline service.
 */
public class JobStatusMessage {

    // Job identification
    @JsonProperty("jobId")
    private String jobId;

    @JsonProperty("executionId")
    private String executionId;

    @JsonProperty("pipelineName")
    private String pipelineName;

    @JsonProperty("stage")
    private String stage;

    @JsonProperty("runNumber")
    private Integer runNumber;

    // Status information
    @JsonProperty("status")
    private String status; // PENDING, RUNNING, SUCCESS, FAILED

    @JsonProperty("message")
    private String message;

    @JsonProperty("startTime")
    private LocalDateTime startTime;

    @JsonProperty("endTime")
    private LocalDateTime endTime;

    @JsonProperty("exitCode")
    private Integer exitCode;

    @JsonProperty("output")
    private String output;

    @JsonProperty("error")
    private String error;

    // Message metadata
    @JsonProperty("messageId")
    private String messageId;

    @JsonProperty("correlationId")
    private String correlationId;

    @JsonProperty("timestamp")
    private LocalDateTime timestamp;

    @JsonProperty("retryCount")
    private Integer retryCount;

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobStatusMessage() {
        this.timestamp = TimeUtil.now();
        this.retryCount = 0;
    }

    /**
     * Constructor for creating a job status message.
     *
     * @param jobId the job ID
     * @param executionId the execution ID
     * @param status the job status
     * @param message the status message
     */
    public JobStatusMessage(String jobId, String executionId, String status, String message) {
        this();
        this.jobId = jobId;
        this.executionId = executionId;
        this.status = status;
        this.message = message;
        this.correlationId = executionId;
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
     * Gets the pipeline name.
     *
     * @return the pipeline name
     */
    public String getPipelineName() {
        return pipelineName;
    }

    /**
     * Sets the pipeline name.
     *
     * @param pipelineName the pipeline name
     */
    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }

    /**
     * Gets the stage.
     *
     * @return the stage
     */
    public String getStage() {
        return stage;
    }

    /**
     * Sets the stage.
     *
     * @param stage the stage
     */
    public void setStage(String stage) {
        this.stage = stage;
    }

    /**
     * Gets the run number.
     *
     * @return the run number
     */
    public Integer getRunNumber() {
        return runNumber;
    }

    /**
     * Sets the run number.
     *
     * @param runNumber the run number
     */
    public void setRunNumber(Integer runNumber) {
        this.runNumber = runNumber;
    }

    /**
     * Gets the status.
     *
     * @return the status
     */
    public String getStatus() {
        return status;
    }

    /**
     * Sets the status.
     *
     * @param status the status
     */
    public void setStatus(String status) {
        this.status = status;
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
     * Gets the start time.
     *
     * @return the start time
     */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * Sets the start time.
     *
     * @param startTime the start time
     */
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    /**
     * Gets the end time.
     *
     * @return the end time
     */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /**
     * Sets the end time.
     *
     * @param endTime the end time
     */
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    /**
     * Gets the exit code.
     *
     * @return the exit code
     */
    public Integer getExitCode() {
        return exitCode;
    }

    /**
     * Sets the exit code.
     *
     * @param exitCode the exit code
     */
    public void setExitCode(Integer exitCode) {
        this.exitCode = exitCode;
    }

    /**
     * Gets the output.
     *
     * @return the output
     */
    public String getOutput() {
        return output;
    }

    /**
     * Sets the output.
     *
     * @param output the output
     */
    public void setOutput(String output) {
        this.output = output;
    }

    /**
     * Gets the error.
     *
     * @return the error
     */
    public String getError() {
        return error;
    }

    /**
     * Sets the error.
     *
     * @param error the error
     */
    public void setError(String error) {
        this.error = error;
    }

    /**
     * Gets the message ID.
     *
     * @return the message ID
     */
    public String getMessageId() {
        return messageId;
    }

    /**
     * Sets the message ID.
     *
     * @param messageId the message ID
     */
    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    /**
     * Gets the correlation ID.
     *
     * @return the correlation ID
     */
    public String getCorrelationId() {
        return correlationId;
    }

    /**
     * Sets the correlation ID.
     *
     * @param correlationId the correlation ID
     */
    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    /**
     * Gets the timestamp.
     *
     * @return the timestamp
     */
    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    /**
     * Sets the timestamp.
     *
     * @param timestamp the timestamp
     */
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    /**
     * Gets the retry count.
     *
     * @return the retry count
     */
    public Integer getRetryCount() {
        return retryCount;
    }

    /**
     * Sets the retry count.
     *
     * @param retryCount the retry count
     */
    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        JobStatusMessage that = (JobStatusMessage) o;
        return Objects.equals(jobId, that.jobId) &&
               Objects.equals(executionId, that.executionId) &&
               Objects.equals(messageId, that.messageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, executionId, messageId);
    }

    @Override
    public String toString() {
        return "JobStatusMessage{" +
               "jobId='" + jobId + '\'' +
               ", executionId='" + executionId + '\'' +
               ", pipelineName='" + pipelineName + '\'' +
               ", stage='" + stage + '\'' +
               ", status='" + status + '\'' +
               ", timestamp=" + timestamp +
               '}';
    }
}
