package com.company.cicd.common.dto.common;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents the result of a job execution.
 * Contains all information about how a job executed.
 */
public class JobResult {

    @JsonProperty("jobName")
    private String jobName;

    @JsonProperty("success")
    private boolean success;

    @JsonProperty("exitCode")
    private int exitCode;

    @JsonProperty("output")
    private String output;

    @JsonProperty("errorOutput")
    private String errorOutput;

    @JsonProperty("duration")
    private long duration; // in milliseconds

    @JsonProperty("startedAt")
    private LocalDateTime startedAt;

    @JsonProperty("completedAt")
    private LocalDateTime completedAt;

    @JsonProperty("image")
    private String image;

    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("command")
    private String command;

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobResult() {
    }

    /**
     * Constructor for creating a job result.
     *
     * @param jobName     the name of the job
     * @param success     whether the job succeeded
     * @param exitCode    the exit code
     * @param output      the standard output
     * @param errorOutput the error output
     * @param duration    the duration in milliseconds
     */
    public JobResult(String jobName, boolean success, int exitCode, String output, String errorOutput, long duration) {
        this.jobName = jobName;
        this.success = success;
        this.exitCode = exitCode;
        this.output = output;
        this.errorOutput = errorOutput;
        this.duration = duration;
        this.completedAt = LocalDateTime.now();
    }

    /**
     * Constructor for creating a successful job result.
     *
     * @param jobName  the name of the job
     * @param output   the standard output
     * @param duration the duration in milliseconds
     * @return a successful job result
     */
    public static JobResult success(String jobName, String output, long duration) {
        return new JobResult(jobName, true, 0, output, null, duration);
    }

    /**
     * Constructor for creating a failed job result.
     *
     * @param jobName     the name of the job
     * @param exitCode    the exit code
     * @param errorOutput the error output
     * @param duration    the duration in milliseconds
     * @return a failed job result
     */
    public static JobResult failure(String jobName, int exitCode, String errorOutput, long duration) {
        return new JobResult(jobName, false, exitCode, null, errorOutput, duration);
    }

    /**
     * Constructor for creating a failed job result with error message.
     *
     * @param jobName      the name of the job
     * @param errorMessage the error message
     * @return a failed job result
     */
    public static JobResult failure(String jobName, String errorMessage) {
        return new JobResult(jobName, false, 1, null, errorMessage, 0);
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
     * Checks if the job was successful.
     *
     * @return true if successful, false otherwise
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * Sets the success status.
     *
     * @param success the success status
     */
    public void setSuccess(boolean success) {
        this.success = success;
    }

    /**
     * Gets the exit code.
     *
     * @return the exit code
     */
    public int getExitCode() {
        return exitCode;
    }

    /**
     * Sets the exit code.
     *
     * @param exitCode the exit code
     */
    public void setExitCode(int exitCode) {
        this.exitCode = exitCode;
    }

    /**
     * Gets the standard output.
     *
     * @return the standard output
     */
    public String getOutput() {
        return output;
    }

    /**
     * Sets the standard output.
     *
     * @param output the standard output
     */
    public void setOutput(String output) {
        this.output = output;
    }

    /**
     * Gets the error output.
     *
     * @return the error output
     */
    public String getErrorOutput() {
        return errorOutput;
    }

    /**
     * Sets the error output.
     *
     * @param errorOutput the error output
     */
    public void setErrorOutput(String errorOutput) {
        this.errorOutput = errorOutput;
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
     * Gets the Docker image used.
     *
     * @return the Docker image
     */
    public String getImage() {
        return image;
    }

    /**
     * Sets the Docker image used.
     *
     * @param image the Docker image
     */
    public void setImage(String image) {
        this.image = image;
    }

    /**
     * Gets the working directory.
     *
     * @return the working directory
     */
    public String getWorkingDirectory() {
        return workingDirectory;
    }

    /**
     * Sets the working directory.
     *
     * @param workingDirectory the working directory
     */
    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }

    /**
     * Gets the command executed.
     *
     * @return the command
     */
    public String getCommand() {
        return command;
    }

    /**
     * Sets the command executed.
     *
     * @param command the command
     */
    public void setCommand(String command) {
        this.command = command;
    }

    /**
     * Checks if the job failed.
     *
     * @return true if failed, false otherwise
     */
    @JsonIgnore
    public boolean isFailed() {
        return !success;
    }

    /**
     * Gets the status as a string.
     *
     * @return "SUCCESS" or "FAILED"
     */
    @JsonIgnore
    public String getStatusString() {
        if (success) {
            return "SUCCESS";
        } else {
            return "FAILED";
        }
    }

    /**
     * Calculates and sets the duration based on start and end times.
     */
    public void calculateDuration() {
        if (startedAt != null && completedAt != null) {
            this.duration = java.time.Duration.between(startedAt, completedAt).toMillis();
        }
    }

    /**
     * Gets a summary of the job result.
     *
     * @return a summary string
     */
    @JsonIgnore
    public String getSummary() {
        String statusText;
        if (success) {
            statusText = "succeeded";
        } else {
            statusText = "failed";
        }
        return String.format("Job '%s' %s (exit code: %d, duration: %dms)",
                jobName, statusText, exitCode, duration);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        JobResult jobResult = (JobResult) o;
        return success == jobResult.success &&
                exitCode == jobResult.exitCode &&
                duration == jobResult.duration &&
                Objects.equals(jobName, jobResult.jobName) &&
                Objects.equals(output, jobResult.output) &&
                Objects.equals(errorOutput, jobResult.errorOutput) &&
                Objects.equals(startedAt, jobResult.startedAt) &&
                Objects.equals(completedAt, jobResult.completedAt) &&
                Objects.equals(image, jobResult.image) &&
                Objects.equals(workingDirectory, jobResult.workingDirectory) &&
                Objects.equals(command, jobResult.command);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobName, success, exitCode, output, errorOutput, duration,
                startedAt, completedAt, image, workingDirectory, command);
    }

    @Override
    public String toString() {
        return "JobResult{" +
                "jobName='" + jobName + '\'' +
                ", success=" + success +
                ", exitCode=" + exitCode +
                ", output='" + output + '\'' +
                ", errorOutput='" + errorOutput + '\'' +
                ", duration=" + duration +
                ", startedAt=" + startedAt +
                ", completedAt=" + completedAt +
                ", image='" + image + '\'' +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", command='" + command + '\'' +
                '}';
    }
}
