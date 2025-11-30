package com.company.cicd.common.message;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.dto.request.PipelineExecutionRequest.RepositoryType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import com.company.cicd.common.util.TimeUtil;

/**
 * Message structure for job execution in RabbitMQ.
 * Contains all necessary information for Docker execution including metadata,
 * dependencies, and execution context.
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
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("URF_UNREAD_FIELD")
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
    // Constants for magic numbers
    private static final int DEFAULT_MAX_RETRIES = 3;
    private static final long DEFAULT_TIMEOUT = 300L; // 5 minutes default

    public JobMessage() {
        this.timestamp = TimeUtil.now();
        this.retryCount = 0;
        this.maxRetries = DEFAULT_MAX_RETRIES;
        this.priority = 0;
        this.environment = new HashMap<>();
        this.volumeMounts = new HashMap<>();
        this.timeout = DEFAULT_TIMEOUT; // 5 minutes default
    }

    /**
     * Constructor for creating a job message.
     *
     * @param jobId        the unique job identifier
     * @param executionId  the pipeline execution identifier
     * @param pipelineName the name of the pipeline
     * @param stage        the stage this job belongs to
     * @param job          the job execution details
     */
    public JobMessage(String jobId, String executionId, String pipelineName, String stage, ExecutionJob job) {
        this();
        this.jobId = jobId;
        this.executionId = executionId;
        this.pipelineName = pipelineName;
        this.stage = stage;
        if (job != null) {
            this.job = new ExecutionJob(job);
        } else {
            this.job = null;
        }
        if (job != null) {
            this.dependencies = job.getNeeds();
        } else {
            this.dependencies = null;
        }
    }

    /**
     * Constructor for creating a job message with all parameters.
     *
     * @param jobId            the unique job identifier
     * @param jobName          the name of the job
     * @param stage            the stage this job belongs to
     * @param pipelineName     the name of the pipeline
     * @param image            the Docker image to use
     * @param script           the script commands to execute
     * @param needs            the list of job dependencies
     * @param workingDirectory the working directory
     * @param volumeMounts     the volume mounts
     * @param executionId      the pipeline execution identifier
     * @param runNumber        the pipeline run number
     * @param branch           the git branch
     * @param commit           the git commit
     */
    public JobMessage(String jobId, String jobName, String stage, String pipelineName, String image,
            List<String> script, List<String> needs, String workingDirectory, Map<String, String> volumeMounts,
            String executionId, Integer runNumber, String branch, String commit) {
        this();
        this.jobId = jobId;
        this.executionId = executionId;
        this.pipelineName = pipelineName;
        this.stage = stage;
        this.runNumber = runNumber;
        this.workingDirectory = workingDirectory;
        // Create defensive copy to prevent external modification
        if (volumeMounts != null) {
            this.volumeMounts = new HashMap<>(volumeMounts);
        } else {
            this.volumeMounts = new HashMap<>();
        }
        this.branch = branch;
        this.commit = commit;

        // Create ExecutionJob from parameters
        this.job = new ExecutionJob(jobName, image, script, needs);
        // Create defensive copy to prevent external modification
        if (needs != null) {
            this.dependencies = new ArrayList<>(needs);
        } else {
            this.dependencies = null;
        }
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
        if (job != null) {
            return new ExecutionJob(job);
        } else {
            return null;
        }
    }

    /**
     * Sets the job execution details.
     *
     * @param job the job
     */
    public void setJob(ExecutionJob job) {
        if (job != null) {
            this.job = new ExecutionJob(job);
        } else {
            this.job = null;
        }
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
        if (environment != null) {
            return new HashMap<>(environment);
        } else {
            return null;
        }
    }

    /**
     * Sets the environment variables.
     *
     * @param environment the environment variables
     */
    public void setEnvironment(Map<String, String> environment) {
        if (environment != null) {
            this.environment = new HashMap<>(environment);
        } else {
            this.environment = new HashMap<>();
        }
    }

    /**
     * Gets the volume mounts.
     *
     * @return the volume mounts
     */
    public Map<String, String> getVolumeMounts() {
        if (volumeMounts != null) {
            return new HashMap<>(volumeMounts);
        } else {
            return null;
        }
    }

    /**
     * Sets the volume mounts.
     *
     * @param volumeMounts the volume mounts
     */
    public void setVolumeMounts(Map<String, String> volumeMounts) {
        if (volumeMounts != null) {
            this.volumeMounts = new HashMap<>(volumeMounts);
        } else {
            this.volumeMounts = new HashMap<>();
        }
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
        if (dependencies != null) {
            return new ArrayList<>(dependencies);
        } else {
            return null;
        }
    }

    /**
     * Sets the job dependencies.
     *
     * @param dependencies the dependencies
     */
    public void setDependencies(List<String> dependencies) {
        if (dependencies != null) {
            this.dependencies = new ArrayList<>(dependencies);
        } else {
            this.dependencies = null;
        }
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
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        JobMessage that = (JobMessage) o;
        return Objects.equals(this.jobId, that.jobId) &&
                Objects.equals(this.executionId, that.executionId) &&
                Objects.equals(this.messageId, that.messageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobId, executionId, messageId);
    }

    @Override
    public String toString() {
        String jobName = "null";
        if (job != null) {
            jobName = job.getName();
        }
        return "JobMessage{" +
                "jobId='" + jobId + '\'' +
                ", executionId='" + executionId + '\'' +
                ", pipelineName='" + pipelineName + '\'' +
                ", stage='" + stage + '\'' +
                ", jobName='" + jobName + '\'' +
                ", timestamp=" + timestamp +
                ", retryCount=" + retryCount +
                '}';
    }
}
