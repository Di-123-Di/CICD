package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents a stage in the pipeline configuration.
 * A stage contains a list of jobs that can run in parallel.
 */
public class Stage {

    @JsonProperty("name")
    private String name;

    @JsonProperty("jobs")
    private List<Job> jobs;

    /**
     * Default constructor for Jackson deserialization.
     */
    public Stage() {
    }

    /**
     * Constructor for creating a stage.
     *
     * @param name the name of the stage
     * @param jobs the list of jobs in this stage
     */
    public Stage(String name, List<Job> jobs) {
        this.name = name;
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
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
     * Gets the list of jobs in this stage.
     *
     * @return the jobs list
     */
    public List<Job> getJobs() {
        if (jobs != null) {
            return new ArrayList<>(jobs);
        } else {
            return null;
        }
    }

    /**
     * Sets the list of jobs in this stage.
     *
     * @param jobs the jobs list
     */
    public void setJobs(List<Job> jobs) {
        if (jobs != null) {
            this.jobs = new ArrayList<>(jobs);
        } else {
            this.jobs = null;
        }
    }

    /**
     * Checks if this stage is empty (has no jobs).
     *
     * @return true if the stage has no jobs or null jobs list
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
        Stage stage = (Stage) o;
        return Objects.equals(name, stage.name) &&
                Objects.equals(jobs, stage.jobs);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, jobs);
    }

    @Override
    public String toString() {
        return "Stage{" +
                "name='" + name + '\'' +
                ", jobs=" + jobs +
                '}';
    }
}
