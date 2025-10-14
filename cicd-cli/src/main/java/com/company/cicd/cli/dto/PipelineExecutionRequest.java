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
                Objects.equals(workingDirectory, that.workingDirectory);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pipelineName, pipelineDescription, jobs, workingDirectory);
    }

    @Override
    public String toString() {
        return "PipelineExecutionRequest{" +
                "pipelineName='" + pipelineName + '\'' +
                ", pipelineDescription='" + pipelineDescription + '\'' +
                ", jobs=" + jobs +
                ", workingDirectory='" + workingDirectory + '\'' +
                '}';
    }
}
