package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a job in the pipeline configuration.
 * A job defines the work to be done and its dependencies.
 */
public class Job {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty(value = "stage", required = false)
    private String stage;
    
    @JsonProperty("script")
    private List<String> script;
    
    @JsonProperty("needs")
    private List<String> needs;
    
    @JsonProperty("image")
    private String image;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public Job() {
    }
    
    /**
     * Constructor for creating a job.
     *
     * @param name the name of the job
     * @param stage the stage this job belongs to
     * @param script the script commands to execute
     */
    public Job(String name, String stage, List<String> script) {
        this.name = name;
        this.stage = stage;
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
    }
    
    /**
     * Gets the name of the job.
     *
     * @return the job name
     */
    public String getName() {
        return name;
    }
    
    /**
     * Sets the name of the job.
     *
     * @param name the job name
     */
    public void setName(String name) {
        this.name = name;
    }
    
    /**
     * Gets the stage this job belongs to.
     *
     * @return the stage name
     */
    public String getStage() {
        return stage;
    }
    
    /**
     * Sets the stage this job belongs to.
     *
     * @param stage the stage name
     */
    public void setStage(String stage) {
        this.stage = stage;
    }
    
    /**
     * Gets the script commands to execute.
     *
     * @return the script list
     */
    public List<String> getScript() {
        if (script != null) {
            return new ArrayList<>(script);
        } else {
            return null;
        }
    }
    
    /**
     * Sets the script commands to execute.
     *
     * @param script the script list
     */
    public void setScript(List<String> script) {
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
    }
    
    /**
     * Gets the list of job dependencies (jobs that must complete before this job).
     *
     * @return the needs list
     */
    public List<String> getNeeds() {
        if (needs != null) {
            return new ArrayList<>(needs);
        } else {
            return null;
        }
    }
    
    /**
     * Sets the list of job dependencies.
     *
     * @param needs the needs list
     */
    public void setNeeds(List<String> needs) {
        if (needs != null) {
            this.needs = new ArrayList<>(needs);
        } else {
            this.needs = null;
        }
    }
    
    /**
     * Gets the Docker image to use for this job.
     *
     * @return the image name
     */
    public String getImage() {
        return image;
    }
    
    /**
     * Sets the Docker image to use for this job.
     *
     * @param image the image name
     */
    public void setImage(String image) {
        this.image = image;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Job job = (Job) o;
        return Objects.equals(name, job.name) &&
               Objects.equals(stage, job.stage) &&
               Objects.equals(script, job.script) &&
               Objects.equals(needs, job.needs) &&
               Objects.equals(image, job.image);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, stage, script, needs, image);
    }
    
    @Override
    public String toString() {
        return "Job{" +
               "name='" + name + '\'' +
               ", stage='" + stage + '\'' +
               ", script=" + script +
               ", needs=" + needs +
               ", image='" + image + '\'' +
               '}';
    }
}
