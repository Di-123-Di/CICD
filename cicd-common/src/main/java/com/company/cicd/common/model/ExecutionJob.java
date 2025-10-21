package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a job in the execution plan.
 * This class contains the job details that will be executed.
 */
public class ExecutionJob {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("image")
    private String image;
    
    @JsonProperty("script")
    private List<String> script;
    
    @JsonProperty("needs")
    private List<String> needs;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public ExecutionJob() {
        this.script = new ArrayList<>();
        this.needs = new ArrayList<>();
    }
    
    /**
     * Constructor for creating an execution job.
     *
     * @param name the name of the job
     * @param image the Docker image to use
     * @param script the script commands to execute
     * @param needs the list of job dependencies
     */
    public ExecutionJob(String name, String image, List<String> script, List<String> needs) {
        this.name = name;
        this.image = image;
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = new ArrayList<>();
        }
        if (needs != null) {
            this.needs = new ArrayList<>(needs);
        } else {
            this.needs = new ArrayList<>();
        }
    }
    
    /**
     * Copy constructor for creating a deep copy of an execution job.
     *
     * @param other the execution job to copy
     */
    public ExecutionJob(ExecutionJob other) {
        if (other != null) {
            this.name = other.name;
            this.image = other.image;
            if (other.script != null) {
                this.script = new ArrayList<>(other.script);
            } else {
                this.script = new ArrayList<>();
            }
            if (other.needs != null) {
                this.needs = new ArrayList<>(other.needs);
            } else {
                this.needs = new ArrayList<>();
            }
        } else {
            this.script = new ArrayList<>();
            this.needs = new ArrayList<>();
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
    
    /**
     * Gets the script commands to execute.
     *
     * @return the script list
     */
    public List<String> getScript() {
        return new ArrayList<>(script);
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
            this.script = new ArrayList<>();
        }
    }
    
    /**
     * Gets the list of job dependencies.
     *
     * @return the needs list
     */
    public List<String> getNeeds() {
        return new ArrayList<>(needs);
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
            this.needs = new ArrayList<>();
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
        ExecutionJob that = (ExecutionJob) o;
        return Objects.equals(name, that.name) &&
               Objects.equals(image, that.image) &&
               Objects.equals(script, that.script) &&
               Objects.equals(needs, that.needs);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, image, script, needs);
    }
    
    @Override
    public String toString() {
        return "ExecutionJob{" +
               "name='" + name + '\'' +
               ", image='" + image + '\'' +
               ", script=" + script +
               ", needs=" + needs +
               '}';
    }
}
