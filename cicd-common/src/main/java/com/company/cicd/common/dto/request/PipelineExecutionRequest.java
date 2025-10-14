package com.company.cicd.common.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Request DTO for pipeline execution.
 * Contains all necessary information to execute a pipeline.
 */
public class PipelineExecutionRequest {

    @JsonProperty("pipelineFilePath")
    private String pipelineFilePath;

    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("branch")
    private String branch;

    @JsonProperty("commit")
    private String commit;

    @JsonProperty("repositoryType")
    private RepositoryType repositoryType;

    @JsonProperty("gitHubUrl")
    private String gitHubUrl;

    @JsonProperty("executionId")
    private String executionId;

    @JsonProperty("requestedAt")
    private LocalDateTime requestedAt;

    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineExecutionRequest() {
        this.requestedAt = LocalDateTime.now();
    }

    /**
     * Constructor for creating a pipeline execution request.
     *
     * @param pipelineFilePath the path to the pipeline YAML file
     * @param workingDirectory the working directory for execution
     * @param repositoryType   the type of repository (LOCAL or GITHUB)
     */
    public PipelineExecutionRequest(String pipelineFilePath, String workingDirectory, RepositoryType repositoryType) {
        this();
        this.pipelineFilePath = pipelineFilePath;
        this.workingDirectory = workingDirectory;
        this.repositoryType = repositoryType;
    }

    /**
     * Gets the pipeline file path.
     *
     * @return the pipeline file path
     */
    public String getPipelineFilePath() {
        return pipelineFilePath;
    }

    /**
     * Sets the pipeline file path.
     *
     * @param pipelineFilePath the pipeline file path
     */
    public void setPipelineFilePath(String pipelineFilePath) {
        this.pipelineFilePath = pipelineFilePath;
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
        PipelineExecutionRequest that = (PipelineExecutionRequest) o;
        return Objects.equals(pipelineFilePath, that.pipelineFilePath) &&
                Objects.equals(workingDirectory, that.workingDirectory) &&
                Objects.equals(branch, that.branch) &&
                Objects.equals(commit, that.commit) &&
                repositoryType == that.repositoryType &&
                Objects.equals(gitHubUrl, that.gitHubUrl) &&
                Objects.equals(executionId, that.executionId) &&
                Objects.equals(requestedAt, that.requestedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pipelineFilePath, workingDirectory, branch, commit, repositoryType, gitHubUrl, executionId,
                requestedAt);
    }

    @Override
    public String toString() {
        return "PipelineExecutionRequest{" +
                "pipelineFilePath='" + pipelineFilePath + '\'' +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", branch='" + branch + '\'' +
                ", commit='" + commit + '\'' +
                ", repositoryType=" + repositoryType +
                ", gitHubUrl='" + gitHubUrl + '\'' +
                ", executionId='" + executionId + '\'' +
                ", requestedAt=" + requestedAt +
                '}';
    }

    /**
     * Repository type enumeration.
     */
    public enum RepositoryType {
        LOCAL, GITHUB
    }
}
