package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a stage in the execution plan.
 * This class contains the ordered jobs that will be executed in this stage.
 */
public class ExecutionStage {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("jobs")
    private List<ExecutionJob> jobs;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public ExecutionStage() {
        this.jobs = new ArrayList<>();
    }
    
    /**
     * Constructor for creating an execution stage.
     *
     * @param name the name of the stage
     * @param jobs the list of execution jobs
     */
    public ExecutionStage(String name, List<ExecutionJob> jobs) {
        this.name = name;
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = new ArrayList<>();
        }
    }
    
    /**
     * Gets the name of the stage.
     *
     * @return the stage name
     */
    public String getName() {
        return name;
    }
    
    /**
     * Sets the name of the stage.
     *
     * @param name the stage name
     */
    public void setName(String name) {
        this.name = name;
    }
    
    /**
     * Gets the list of execution jobs.
     *
     * @return the jobs list
     */
    public List<ExecutionJob> getJobs() {
        return new ArrayList<>(jobs);
    }
    
    /**
     * Sets the list of execution jobs.
     *
     * @param jobs the jobs list
     */
    public void setJobs(List<ExecutionJob> jobs) {
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = new ArrayList<>();
        }
    }
    
    /**
     * Adds a job to the execution stage.
     *
     * @param job the job to add
     */
    public void addJob(ExecutionJob job) {
        if (job != null) {
            this.jobs.add(job);
        }
    }
    
    /**
     * Checks if the stage is empty.
     *
     * @return true if the stage has no jobs
     */
    @JsonIgnore
    public boolean isEmpty() {
        return jobs == null || jobs.isEmpty();
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ExecutionStage that = (ExecutionStage) o;
        return Objects.equals(name, that.name) &&
               Objects.equals(jobs, that.jobs);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, jobs);
    }
    
    @Override
    public String toString() {
        return "ExecutionStage{" +
               "name='" + name + '\'' +
               ", jobs=" + jobs +
               '}';
    }
}
