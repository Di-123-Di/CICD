package com.company.cicd.cli.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * DTO for a single job within a pipeline execution request.
 * This matches the Pipeline Service API.
 */
public class JobExecutionRequest {

    @JsonProperty("jobName")
    private String jobName;

    @JsonProperty("stage")
    private String stage;

    @JsonProperty("image")
    private String image;

    @JsonProperty("script")
    private List<String> script;

    @JsonProperty("needs")
    private List<String> needs;

    /**
     * Default constructor for Jackson deserialization.
     */
    public JobExecutionRequest() {
    }

    /**
     * Constructor for creating a job execution request.
     *
     * @param jobName the name of the job
     * @param stage   the stage the job belongs to
     * @param image   the Docker image to use for the job
     * @param script  the list of script commands to execute
     * @param needs   the list of job dependencies
     */
    public JobExecutionRequest(String jobName, String stage, String image, List<String> script, List<String> needs) {
        this.jobName = jobName;
        this.stage = stage;
        this.image = image;
        this.script = script != null ? new ArrayList<>(script) : null;
        this.needs = needs != null ? new ArrayList<>(needs) : null;
    }

    // Getters and setters
    public String getJobName() {
        return jobName;
    }

    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    public String getStage() {
        return stage;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public List<String> getScript() {
        return script != null ? new ArrayList<>(script) : null;
    }

    public void setScript(List<String> script) {
        this.script = script != null ? new ArrayList<>(script) : null;
    }

    public List<String> getNeeds() {
        return needs != null ? new ArrayList<>(needs) : null;
    }

    public void setNeeds(List<String> needs) {
        this.needs = needs != null ? new ArrayList<>(needs) : null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        JobExecutionRequest that = (JobExecutionRequest) o;
        return Objects.equals(jobName, that.jobName) &&
                Objects.equals(stage, that.stage) &&
                Objects.equals(image, that.image) &&
                Objects.equals(script, that.script) &&
                Objects.equals(needs, that.needs);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobName, stage, image, script, needs);
    }

    @Override
    public String toString() {
        return "JobExecutionRequest{" +
                "jobName='" + jobName + '\'' +
                ", stage='" + stage + '\'' +
                ", image='" + image + '\'' +
                ", script=" + script +
                ", needs=" + needs +
                '}';
    }
}
