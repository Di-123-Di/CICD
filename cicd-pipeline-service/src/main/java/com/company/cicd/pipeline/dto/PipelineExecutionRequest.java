package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import com.company.cicd.common.util.TimeUtil;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * Request DTO for pipeline execution with pre-validated job data.
 * The CLI handles parsing and validation, this service only orchestrates
 * execution.
 */
@Schema(description = "Request model for executing a CI/CD pipeline")
public class PipelineExecutionRequest {

    @Schema(description = "Name of the pipeline", example = "my-pipeline", requiredMode = REQUIRED)
    @JsonProperty("pipelineName")
    @NotBlank(message = "Pipeline name is required")
    private String pipelineName;

    @Schema(description = "Description of the pipeline", example = "Build and test pipeline")
    @JsonProperty("pipelineDescription")
    private String pipelineDescription;

    @Schema(description = "List of jobs to execute in the pipeline", requiredMode = REQUIRED)
    @JsonProperty("jobs")
    @NotEmpty(message = "At least one job is required")
    private List<JobExecutionRequest> jobs;

    @Schema(description = "Timestamp when the execution was requested", example = "2024-01-15T10:30:00")
    @JsonProperty("requestedAt")
    private LocalDateTime requestedAt;

    @Schema(description = "Working directory for pipeline execution", example = "/workspace")
    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @Schema(description = "Type of repository (LOCAL or GITHUB)", example = "GITHUB")
    @JsonProperty("repositoryType")
    private RepositoryType repositoryType;

    @Schema(description = "Git commit hash", example = "abc123def456")
    @JsonProperty("gitHash")
    private String gitHash;

    @Schema(description = "Git branch name", example = "main")
    @JsonProperty("gitBranch")
    private String gitBranch;

    @Schema(description = "Git repository URL", example = "https://github.com/company/repo.git")
    @JsonProperty("gitRepo")
    private String gitRepo;

    @Schema(description = "List of stages in execution order", example = "[\"build\", \"test\", \"deploy\"]")
    @JsonProperty("stages")
    private List<String> stages;

    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineExecutionRequest() {
        this.requestedAt = TimeUtil.now();
    }

    /**
     * Constructor for creating a pipeline execution request.
     *
     * @param pipelineName        the name of the pipeline
     * @param pipelineDescription the description of the pipeline
     * @param jobs                the list of jobs to execute
     */
    public PipelineExecutionRequest(String pipelineName, String pipelineDescription, List<JobExecutionRequest> jobs) {
        this();
        this.pipelineName = pipelineName;
        this.pipelineDescription = pipelineDescription;
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
        }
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
     * Gets the pipeline description.
     *
     * @return the pipeline description
     */
    public String getPipelineDescription() {
        return pipelineDescription;
    }

    /**
     * Sets the pipeline description.
     *
     * @param pipelineDescription the pipeline description
     */
    public void setPipelineDescription(String pipelineDescription) {
        this.pipelineDescription = pipelineDescription;
    }

    /**
     * Gets the list of jobs to execute.
     *
     * @return the list of jobs
     */
    public List<JobExecutionRequest> getJobs() {
        if (jobs != null) {
            return new ArrayList<>(jobs);
        } else {
            return null;
        }
    }

    /**
     * Sets the list of jobs to execute.
     *
     * @param jobs the list of jobs
     */
    public void setJobs(List<JobExecutionRequest> jobs) {
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
        }
    }

    /**
     * Gets the request timestamp.
     *
     * @return the request timestamp
     */
    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    /**
     * Sets the request timestamp.
     *
     * @param requestedAt the request timestamp
     */
    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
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

    public RepositoryType getRepositoryType() {
        return repositoryType;
    }

    public void setRepositoryType(RepositoryType repositoryType) {
        this.repositoryType = repositoryType;
    }

    /**
     * Gets the Git hash.
     *
     * @return the Git hash
     */
    public String getGitHash() {
        return gitHash;
    }

    /**
     * Sets the Git hash.
     *
     * @param gitHash the Git hash
     */
    public void setGitHash(String gitHash) {
        this.gitHash = gitHash;
    }

    /**
     * Gets the Git branch.
     *
     * @return the Git branch
     */
    public String getGitBranch() {
        return gitBranch;
    }

    /**
     * Sets the Git branch.
     *
     * @param gitBranch the Git branch
     */
    public void setGitBranch(String gitBranch) {
        this.gitBranch = gitBranch;
    }

    /**
     * Gets the Git repository URL.
     *
     * @return the Git repository URL
     */
    public String getGitRepo() {
        return gitRepo;
    }

    /**
     * Sets the Git repository URL.
     *
     * @param gitRepo the Git repository URL
     */
    public void setGitRepo(String gitRepo) {
        this.gitRepo = gitRepo;
    }

    /**
     * Gets the list of stages in execution order.
     *
     * @return the stages list
     */
    public List<String> getStages() {
        if (stages != null) {
            return new ArrayList<>(stages);
        }
        return null;
    }

    /**
     * Sets the list of stages in execution order.
     *
     * @param stages the stages list
     */
    public void setStages(List<String> stages) {
        if (stages != null) {
            this.stages = new ArrayList<>(stages);
        } else {
            this.stages = null;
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
        PipelineExecutionRequest that = (PipelineExecutionRequest) o;
        return Objects.equals(pipelineName, that.pipelineName) &&
                Objects.equals(pipelineDescription, that.pipelineDescription) &&
                Objects.equals(jobs, that.jobs) &&
                Objects.equals(requestedAt, that.requestedAt) &&
                Objects.equals(workingDirectory, that.workingDirectory) &&
                Objects.equals(repositoryType, that.repositoryType) &&
                Objects.equals(gitHash, that.gitHash) &&
                Objects.equals(gitBranch, that.gitBranch) &&
                Objects.equals(gitRepo, that.gitRepo) &&
                Objects.equals(stages, that.stages);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pipelineName, pipelineDescription, jobs, requestedAt, workingDirectory, repositoryType, gitHash, gitBranch,
                gitRepo, stages);
    }

    @Override
    public String toString() {
        return "PipelineExecutionRequest{" +
                "pipelineName='" + pipelineName + '\'' +
                ", pipelineDescription='" + pipelineDescription + '\'' +
                ", jobs=" + jobs +
                ", requestedAt=" + requestedAt +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", repositoryType=" + repositoryType +
                ", gitHash='" + gitHash + '\'' +
                ", gitBranch='" + gitBranch + '\'' +
                ", gitRepo='" + gitRepo + '\'' +
                ", stages=" + stages +
                '}';
    }

    /**
     * Repository type enumeration for different source types.
     */
    public enum RepositoryType {
        LOCAL,
        GITHUB
    }
}
