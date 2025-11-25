package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Request DTO for individual job execution.
 * Contains all necessary information to execute a single job.
 */
public class JobExecutionRequest {

    @JsonProperty("jobId")
    private String jobId;

    @JsonProperty("jobName")
    @NotBlank(message = "Job name is required")
    private String jobName;

    @JsonProperty("stage")
    @NotBlank(message = "Stage is required")
    private String stage;

    @JsonProperty("image")
    @NotBlank(message = "Docker image is required")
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
     * @param stage the stage this job belongs to
     * @param image the Docker image to use
     * @param script the script commands to execute
     * @param needs the list of job dependencies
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
     * Gets the Docker image.
     *
     * @return the Docker image
     */
    public String getImage() {
        return image;
    }

    /**
     * Sets the Docker image.
     *
     * @param image the Docker image
     */
    public void setImage(String image) {
        this.image = image;
    }

    /**
     * Gets the script commands.
     *
     * @return the script commands
     */
    public List<String> getScript() {
        if (script != null) {
            return new ArrayList<>(script);
        } else {
            return null;
        }
    }

    /**
     * Sets the script commands.
     *
     * @param script the script commands
     */
    public void setScript(List<String> script) {
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
    }

    /**
     * Gets the job dependencies.
     *
     * @return the job dependencies
     */
    public List<String> getNeeds() {
        if (needs != null) {
            return new ArrayList<>(needs);
        } else {
            return null;
        }
    }

    /**
     * Sets the job dependencies.
     *
     * @param needs the job dependencies
     */
    public void setNeeds(List<String> needs) {
        if (needs != null) {
            this.needs = new ArrayList<>(needs);
        } else {
            this.needs = null;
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
            this.environment = null;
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
        return Objects.equals(jobId, that.jobId) &&
               Objects.equals(jobName, that.jobName) &&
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
        return Objects.hash(jobId, jobName, stage, image, script, needs, workingDirectory, environment, volumeMounts, artifacts);
    }

    @Override
    public String toString() {
        return "JobExecutionRequest{" +
                "jobId='" + jobId + '\'' +
                ", jobName='" + jobName + '\'' +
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
