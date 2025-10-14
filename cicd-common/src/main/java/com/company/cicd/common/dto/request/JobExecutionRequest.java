package com.company.cicd.common.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.dto.request.PipelineExecutionRequest.RepositoryType;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Request DTO for job execution.
 * Contains all necessary information to execute a single job.
 */
public class JobExecutionRequest {

    private static final long DEFAULT_TIMEOUT_SECONDS = 300; // 5 minutes default timeout

    @JsonProperty("job")
    private ExecutionJob job;

    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("executionId")
    private String executionId;

    @JsonProperty("jobId")
    private String jobId;

    @JsonProperty("branch")
    private String branch;

    @JsonProperty("commit")
    private String commit;

    @JsonProperty("repositoryType")
    private RepositoryType repositoryType;

    @JsonProperty("gitHubUrl")
    private String gitHubUrl;

    @JsonProperty("environment")
    private Map<String, String> environment;

    @JsonProperty("timeout")
    private long timeout; // in seconds

    @JsonProperty("requestedAt")
    private LocalDateTime requestedAt;

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobExecutionRequest() {
        this.requestedAt = LocalDateTime.now();
        this.timeout = DEFAULT_TIMEOUT_SECONDS;
    }

    /**
     * Constructor for creating a job execution request.
     *
     * @param job              the job to execute
     * @param workingDirectory the working directory
     * @param executionId      the execution ID
     * @param repositoryType   the repository type
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public JobExecutionRequest(ExecutionJob job, String workingDirectory, String executionId,
            RepositoryType repositoryType) {
        this();
        this.job = job;
        this.workingDirectory = workingDirectory;
        this.executionId = executionId;
        this.repositoryType = repositoryType;
    }

    /**
     * Gets the job to execute.
     *
     * @return the job
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP")
    public ExecutionJob getJob() {
        return job;
    }

    /**
     * Sets the job to execute.
     *
     * @param job the job
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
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
     * Gets the branch name.
     *
     * @return the branch name
     */
    public String getBranch() {
        return branch;
    }

    /**
     * Sets the branch name.
     *
     * @param branch the branch name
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
            this.environment = null;
        }
    }

    /**
     * Gets the timeout in seconds.
     *
     * @return the timeout in seconds
     */
    public long getTimeout() {
        return timeout;
    }

    /**
     * Sets the timeout in seconds.
     *
     * @param timeout the timeout in seconds
     */
    public void setTimeout(long timeout) {
        this.timeout = timeout;
    }

    /**
     * Gets the requested timestamp.
     *
     * @return the requested timestamp
     */
    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    /**
     * Sets the requested timestamp.
     *
     * @param requestedAt the requested timestamp
     */
    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        JobExecutionRequest that = (JobExecutionRequest) o;
        return timeout == that.timeout &&
                Objects.equals(job, that.job) &&
                Objects.equals(workingDirectory, that.workingDirectory) &&
                Objects.equals(executionId, that.executionId) &&
                Objects.equals(jobId, that.jobId) &&
                Objects.equals(branch, that.branch) &&
                Objects.equals(commit, that.commit) &&
                repositoryType == that.repositoryType &&
                Objects.equals(gitHubUrl, that.gitHubUrl) &&
                Objects.equals(environment, that.environment) &&
                Objects.equals(requestedAt, that.requestedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(job, workingDirectory, executionId, jobId, branch, commit, repositoryType, gitHubUrl,
                environment, timeout, requestedAt);
    }

    @Override
    public String toString() {
        return "JobExecutionRequest{" +
                "job=" + job +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", executionId='" + executionId + '\'' +
                ", jobId='" + jobId + '\'' +
                ", branch='" + branch + '\'' +
                ", commit='" + commit + '\'' +
                ", repositoryType=" + repositoryType +
                ", gitHubUrl='" + gitHubUrl + '\'' +
                ", environment=" + environment +
                ", timeout=" + timeout +
                ", requestedAt=" + requestedAt +
                '}';
    }
}
