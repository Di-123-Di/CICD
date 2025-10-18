package com.company.cicd.common.message;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.dto.request.PipelineExecutionRequest.RepositoryType;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Message structure for job execution in RabbitMQ.
 * Contains all necessary information for Docker execution including metadata, dependencies, and execution context.
 */
public class JobMessage {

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

    // Job execution details
    @JsonProperty("job")
    private ExecutionJob job;

    // Docker execution parameters
    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("environment")
    private Map<String, String> environment;

    @JsonProperty("volumeMounts")
    private Map<String, String> volumeMounts;

    @JsonProperty("timeout")
    private Long timeout; // in seconds

    // Git metadata
    @JsonProperty("branch")
    private String branch;

    @JsonProperty("commit")
    private String commit;

    @JsonProperty("repositoryType")
    private RepositoryType repositoryType;

    @JsonProperty("gitHubUrl")
    private String gitHubUrl;

    // Job dependencies
    @JsonProperty("dependencies")
    private List<String> dependencies;

    // Message metadata
    @JsonProperty("messageId")
    private String messageId;

    @JsonProperty("correlationId")
    private String correlationId;

    @JsonProperty("timestamp")
    private LocalDateTime timestamp;

    @JsonProperty("retryCount")
    private Integer retryCount;

    @JsonProperty("maxRetries")
    private Integer maxRetries;

    @JsonProperty("priority")
    private Integer priority; // Higher number = higher priority

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobMessage() {
        this.timestamp = LocalDateTime.now();
        this.retryCount = 0;
        this.maxRetries = 3;
        this.priority = 0;
        this.environment = new HashMap<>();
        this.volumeMounts = new HashMap<>();
        this.timeout = 300L; // 5 minutes default
    }

    /**
     * Constructor for creating a job message.
     *
     * @param jobId the unique job identifier
     * @param executionId the pipeline execution identifier
     * @param pipelineName the name of the pipeline
     * @param stage the stage this job belongs to
     * @param job the job execution details
     */
    public JobMessage(String jobId, String executionId, String pipelineName, String stage, ExecutionJob job) {
        this();
        this.jobId = jobId;
        this.executionId = executionId;
        this.pipelineName = pipelineName;
        this.stage = stage;
        this.job = job;
        this.dependencies = job != null ? job.getNeeds() : null;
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
     * Gets the job execution details.
     *
     * @return the job
     */
    public ExecutionJob getJob() {
        return job;
    }

    /**
     * Sets the job execution details.
     *
     * @param job the job
     */
    public void setJob(ExecutionJob job) {
        this.job = job;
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
     * Gets the environment variables.
     *
     * @return the environment variables
     */
    public Map<String, String> getEnvironment() {
        return environment;
    }

    /**
     * Sets the environment variables.
     *
     * @param environment the environment variables
     */
    public void setEnvironment(Map<String, String> environment) {
        this.environment = environment != null ? new HashMap<>(environment) : new HashMap<>();
    }

    /**
     * Gets the volume mounts.
     *
     * @return the volume mounts
     */
    public Map<String, String> getVolumeMounts() {
        return volumeMounts;
    }

    /**
     * Sets the volume mounts.
     *
     * @param volumeMounts the volume mounts
     */
    public void setVolumeMounts(Map<String, String> volumeMounts) {
        this.volumeMounts = volumeMounts != null ? new HashMap<>(volumeMounts) : new HashMap<>();
    }

    /**
     * Gets the timeout in seconds.
     *
     * @return the timeout
     */
    public Long getTimeout() {
        return timeout;
    }

    /**
     * Sets the timeout in seconds.
     *
     * @param timeout the timeout
     */
    public void setTimeout(Long timeout) {
        this.timeout = timeout;
    }

    /**
     * Gets the branch.
     *
     * @return the branch
     */
    public String getBranch() {
        return branch;
    }

    /**
     * Sets the branch.
     *
     * @param branch the branch
     */
    public void setBranch(String branch) {
        this.branch = branch;
    }

    /**
     * Gets the commit hash.
     *
     * @return the commit hash
     */
    public String getCommit() {
        return commit;
    }

    /**
     * Sets the commit hash.
     *
     * @param commit the commit hash
     */
    public void setCommit(String commit) {
        this.commit = commit;
    }

    /**
     * Gets the repository type.
     *
     * @return the repository type
     */
    public RepositoryType getRepositoryType() {
        return repositoryType;
    }

    /**
     * Sets the repository type.
     *
     * @param repositoryType the repository type
     */
    public void setRepositoryType(RepositoryType repositoryType) {
        this.repositoryType = repositoryType;
    }

    /**
     * Gets the GitHub URL.
     *
     * @return the GitHub URL
     */
    public String getGitHubUrl() {
        return gitHubUrl;
    }

    /**
     * Sets the GitHub URL.
     *
     * @param gitHubUrl the GitHub URL
     */
    public void setGitHubUrl(String gitHubUrl) {
        this.gitHubUrl = gitHubUrl;
    }

    /**
     * Gets the job dependencies.
     *
     * @return the dependencies
     */
    public List<String> getDependencies() {
        return dependencies;
    }

    /**
     * Sets the job dependencies.
     *
     * @param dependencies the dependencies
     */
    public void setDependencies(List<String> dependencies) {
        this.dependencies = dependencies;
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

    /**
     * Gets the max retries.
     *
     * @return the max retries
     */
    public Integer getMaxRetries() {
        return maxRetries;
    }

    /**
     * Sets the max retries.
     *
     * @param maxRetries the max retries
     */
    public void setMaxRetries(Integer maxRetries) {
        this.maxRetries = maxRetries;
    }

    /**
     * Gets the priority.
     *
     * @return the priority
     */
    public Integer getPriority() {
        return priority;
    }

    /**
     * Sets the priority.
     *
     * @param priority the priority
     */
    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    /**
     * Increments the retry count.
     */
    public void incrementRetryCount() {
        this.retryCount++;
    }

    /**
     * Checks if the message can be retried.
     *
     * @return true if can retry, false otherwise
     */
    public boolean canRetry() {
        return retryCount < maxRetries;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        JobMessage that = (JobMessage) o;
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
        return "JobMessage{" +
               "jobId='" + jobId + '\'' +
               ", executionId='" + executionId + '\'' +
               ", pipelineName='" + pipelineName + '\'' +
               ", stage='" + stage + '\'' +
               ", jobName='" + (job != null ? job.getName() : null) + '\'' +
               ", timestamp=" + timestamp +
               ", retryCount=" + retryCount +
               '}';
    }
}
