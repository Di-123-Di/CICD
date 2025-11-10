package com.company.cicd.cli.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Request DTO for pipeline execution.
 * This matches the Pipeline Service API.
 */
public class PipelineExecutionRequest {

    @JsonProperty("pipelineName")
    private String pipelineName;

    @JsonProperty("pipelineDescription")
    private String pipelineDescription;

    @JsonProperty("jobs")
    private List<JobExecutionRequest> jobs;

    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("gitHash")
    private String gitHash;

    @JsonProperty("gitBranch")
    private String gitBranch;

    @JsonProperty("gitRepo")
    private String gitRepo;

    @JsonProperty("stages")
    private List<String> stages;

    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineExecutionRequest() {
    }

    /**
     * Constructor for creating a pipeline execution request.
     *
     * @param pipelineName        the name of the pipeline
     * @param pipelineDescription the description of the pipeline
     * @param jobs                the list of jobs to execute
     */
    public PipelineExecutionRequest(String pipelineName, String pipelineDescription, List<JobExecutionRequest> jobs) {
        this.pipelineName = pipelineName;
        this.pipelineDescription = pipelineDescription;
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
        }
    }

    /**
     * Constructor for creating a pipeline execution request with working directory.
     *
     * @param pipelineName        the name of the pipeline
     * @param pipelineDescription the description of the pipeline
     * @param jobs                the list of jobs to execute
     * @param workingDirectory    the working directory where the pipeline is executed
     */
    public PipelineExecutionRequest(String pipelineName, String pipelineDescription, List<JobExecutionRequest> jobs, String workingDirectory) {
        this.pipelineName = pipelineName;
        this.pipelineDescription = pipelineDescription;
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
        }
        this.workingDirectory = workingDirectory;
    }

    // Getters and setters
    public String getPipelineName() {
        return pipelineName;
    }

    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }

    public String getPipelineDescription() {
        return pipelineDescription;
    }

    public void setPipelineDescription(String pipelineDescription) {
        this.pipelineDescription = pipelineDescription;
    }

    public List<JobExecutionRequest> getJobs() {
        if (jobs != null) {
            return new ArrayList<>(jobs);
        } else {
            return null;
        }
    }

    public void setJobs(List<JobExecutionRequest> jobs) {
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
        }
    }

    public String getWorkingDirectory() {
        return workingDirectory;
    }

    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }

    public String getGitHash() {
        return gitHash;
    }

    public void setGitHash(String gitHash) {
        this.gitHash = gitHash;
    }

    public String getGitBranch() {
        return gitBranch;
    }

    public void setGitBranch(String gitBranch) {
        this.gitBranch = gitBranch;
    }

    public String getGitRepo() {
        return gitRepo;
    }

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
                Objects.equals(workingDirectory, that.workingDirectory) &&
                Objects.equals(gitHash, that.gitHash) &&
                Objects.equals(gitBranch, that.gitBranch) &&
                Objects.equals(gitRepo, that.gitRepo) &&
                Objects.equals(stages, that.stages);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pipelineName, pipelineDescription, jobs, workingDirectory, 
                gitHash, gitBranch, gitRepo, stages);
    }

    @Override
    public String toString() {
        return "PipelineExecutionRequest{" +
                "pipelineName='" + pipelineName + '\'' +
                ", pipelineDescription='" + pipelineDescription + '\'' +
                ", jobs=" + jobs +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", gitHash='" + gitHash + '\'' +
                ", gitBranch='" + gitBranch + '\'' +
                ", gitRepo='" + gitRepo + '\'' +
                ", stages=" + stages +
                '}';
    }
}
