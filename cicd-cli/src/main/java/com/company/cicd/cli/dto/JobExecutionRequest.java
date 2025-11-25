package com.company.cicd.cli.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    @JsonProperty("workingDirectory")
    private String workingDirectory;

    @JsonProperty("environment")
    private Map<String, String> environment;

    @JsonProperty("volumeMounts")
    private Map<String, String> volumeMounts;

    @JsonProperty("artifacts")
    private List<String> artifacts;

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
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
        if (needs != null) {
            this.needs = new ArrayList<>(needs);
        } else {
            this.needs = null;
        }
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
        if (script != null) {
            return new ArrayList<>(script);
        } else {
            return null;
        }
    }

    public void setScript(List<String> script) {
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
    }

    public List<String> getNeeds() {
        if (needs != null) {
            return new ArrayList<>(needs);
        } else {
            return null;
        }
    }

    public void setNeeds(List<String> needs) {
        if (needs != null) {
            this.needs = new ArrayList<>(needs);
        } else {
            this.needs = null;
        }
    }

    public String getWorkingDirectory() {
        return workingDirectory;
    }

    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }

    public Map<String, String> getEnvironment() {
        if (environment != null) {
            return new HashMap<>(environment);
        } else {
            return null;
        }
    }

    public void setEnvironment(Map<String, String> environment) {
        if (environment != null) {
            this.environment = new HashMap<>(environment);
        } else {
            this.environment = null;
        }
    }

    public Map<String, String> getVolumeMounts() {
        if (volumeMounts != null) {
            return new HashMap<>(volumeMounts);
        } else {
            return null;
        }
    }

    public void setVolumeMounts(Map<String, String> volumeMounts) {
        if (volumeMounts != null) {
            this.volumeMounts = new HashMap<>(volumeMounts);
        } else {
            this.volumeMounts = null;
        }
    }

    /**
     * Gets the artifact patterns.
     *
     * @return the artifact patterns
     */
    public List<String> getArtifacts() {
        if (artifacts != null) {
            return new ArrayList<>(artifacts);
        } else {
            return null;
        }
    }

    /**
     * Sets the artifact patterns.
     *
     * @param artifacts the artifact patterns
     */
    public void setArtifacts(List<String> artifacts) {
        if (artifacts != null) {
            this.artifacts = new ArrayList<>(artifacts);
        } else {
            this.artifacts = null;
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
        JobExecutionRequest that = (JobExecutionRequest) o;
        return Objects.equals(jobName, that.jobName) &&
                Objects.equals(stage, that.stage) &&
                Objects.equals(image, that.image) &&
                Objects.equals(script, that.script) &&
                Objects.equals(needs, that.needs) &&
                Objects.equals(workingDirectory, that.workingDirectory) &&
                Objects.equals(environment, that.environment) &&
                Objects.equals(volumeMounts, that.volumeMounts) &&
                Objects.equals(artifacts, that.artifacts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(jobName, stage, image, script, needs, workingDirectory, environment, volumeMounts, artifacts);
    }

    @Override
    public String toString() {
        return "JobExecutionRequest{" +
                "jobName='" + jobName + '\'' +
                ", stage='" + stage + '\'' +
                ", image='" + image + '\'' +
                ", script=" + script +
                ", needs=" + needs +
                ", workingDirectory='" + workingDirectory + '\'' +
                ", environment=" + environment +
                ", volumeMounts=" + volumeMounts +
                ", artifacts=" + artifacts +
                '}';
    }
}
