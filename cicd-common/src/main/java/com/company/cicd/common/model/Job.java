package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a job in the pipeline configuration.
 * A job defines the work to be done and its dependencies.
 */
public class Job {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("stage")
    private String stage;
    
    @JsonProperty("script")
    private List<String> script;
    
    @JsonProperty("needs")
    private List<String> needs;
    
    @JsonProperty("when")
    private String when;
    
    @JsonProperty("only")
    private List<String> only;
    
    @JsonProperty("except")
    private List<String> except;
    
    @JsonProperty("variables")
    private Map<String, String> variables;
    
    @JsonProperty("artifacts")
    private Artifacts artifacts;
    
    @JsonProperty("services")
    private List<Service> services;
    
    @JsonProperty("image")
    private String image;
    
    @JsonProperty("before_script")
    private List<String> beforeScript;
    
    @JsonProperty("after_script")
    private List<String> afterScript;
    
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
        this.script = script;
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
        return script;
    }
    
    /**
     * Sets the script commands to execute.
     *
     * @param script the script list
     */
    public void setScript(List<String> script) {
        this.script = script;
    }
    
    /**
     * Gets the list of job dependencies (jobs that must complete before this job).
     *
     * @return the needs list
     */
    public List<String> getNeeds() {
        return needs;
    }
    
    /**
     * Sets the list of job dependencies.
     *
     * @param needs the needs list
     */
    public void setNeeds(List<String> needs) {
        this.needs = needs;
    }
    
    /**
     * Gets the condition for when this job should run.
     *
     * @return the when condition
     */
    public String getWhen() {
        return when;
    }
    
    /**
     * Sets the condition for when this job should run.
     *
     * @param when the when condition
     */
    public void setWhen(String when) {
        this.when = when;
    }
    
    /**
     * Gets the list of branches/refs this job should run on.
     *
     * @return the only list
     */
    public List<String> getOnly() {
        return only;
    }
    
    /**
     * Sets the list of branches/refs this job should run on.
     *
     * @param only the only list
     */
    public void setOnly(List<String> only) {
        this.only = only;
    }
    
    /**
     * Gets the list of branches/refs this job should not run on.
     *
     * @return the except list
     */
    public List<String> getExcept() {
        return except;
    }
    
    /**
     * Sets the list of branches/refs this job should not run on.
     *
     * @param except the except list
     */
    public void setExcept(List<String> except) {
        this.except = except;
    }
    
    /**
     * Gets the job-specific variables.
     *
     * @return the variables map
     */
    public Map<String, String> getVariables() {
        return variables;
    }
    
    /**
     * Sets the job-specific variables.
     *
     * @param variables the variables map
     */
    public void setVariables(Map<String, String> variables) {
        this.variables = variables;
    }
    
    /**
     * Gets the artifacts configuration for this job.
     *
     * @return the artifacts configuration
     */
    public Artifacts getArtifacts() {
        return artifacts;
    }
    
    /**
     * Sets the artifacts configuration for this job.
     *
     * @param artifacts the artifacts configuration
     */
    public void setArtifacts(Artifacts artifacts) {
        this.artifacts = artifacts;
    }
    
    /**
     * Gets the list of services required by this job.
     *
     * @return the services list
     */
    public List<Service> getServices() {
        return services;
    }
    
    /**
     * Sets the list of services required by this job.
     *
     * @param services the services list
     */
    public void setServices(List<Service> services) {
        this.services = services;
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
     * Gets the before_script commands.
     *
     * @return the before_script list
     */
    public List<String> getBeforeScript() {
        return beforeScript;
    }
    
    /**
     * Sets the before_script commands.
     *
     * @param beforeScript the before_script list
     */
    public void setBeforeScript(List<String> beforeScript) {
        this.beforeScript = beforeScript;
    }
    
    /**
     * Gets the after_script commands.
     *
     * @return the after_script list
     */
    public List<String> getAfterScript() {
        return afterScript;
    }
    
    /**
     * Sets the after_script commands.
     *
     * @param afterScript the after_script list
     */
    public void setAfterScript(List<String> afterScript) {
        this.afterScript = afterScript;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Job job = (Job) o;
        return Objects.equals(name, job.name) &&
               Objects.equals(stage, job.stage) &&
               Objects.equals(script, job.script) &&
               Objects.equals(needs, job.needs) &&
               Objects.equals(when, job.when) &&
               Objects.equals(only, job.only) &&
               Objects.equals(except, job.except) &&
               Objects.equals(variables, job.variables) &&
               Objects.equals(artifacts, job.artifacts) &&
               Objects.equals(services, job.services) &&
               Objects.equals(image, job.image) &&
               Objects.equals(beforeScript, job.beforeScript) &&
               Objects.equals(afterScript, job.afterScript);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, stage, script, needs, when, only, except, 
                           variables, artifacts, services, image, beforeScript, afterScript);
    }
    
    @Override
    public String toString() {
        return "Job{" +
               "name='" + name + '\'' +
               ", stage='" + stage + '\'' +
               ", script=" + script +
               ", needs=" + needs +
               ", when='" + when + '\'' +
               ", only=" + only +
               ", except=" + except +
               ", variables=" + variables +
               ", artifacts=" + artifacts +
               ", services=" + services +
               ", image='" + image + '\'' +
               ", beforeScript=" + beforeScript +
               ", afterScript=" + afterScript +
               '}';
    }
}
