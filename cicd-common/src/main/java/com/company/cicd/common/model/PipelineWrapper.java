package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Wrapper class for the new YAML structure that contains a pipeline field and jobs.
 * This class maps to the root YAML configuration file with the new format.
 */
public class PipelineWrapper {
    
    @JsonProperty("pipeline")
    private PipelineConfiguration pipeline;
    
    // Store all other fields (jobs) as a map
    private Map<String, Object> jobs = new HashMap<>();
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineWrapper() {
    }
    
    /**
     * Constructor for creating a pipeline wrapper.
     *
     * @param pipeline the pipeline configuration
     */
    public PipelineWrapper(PipelineConfiguration pipeline) {
        this.pipeline = pipeline;
    }
    
    /**
     * Gets the pipeline configuration.
     *
     * @return the pipeline configuration
     */
    public PipelineConfiguration getPipeline() {
        return pipeline;
    }
    
    /**
     * Sets the pipeline configuration.
     *
     * @param pipeline the pipeline configuration
     */
    public void setPipeline(PipelineConfiguration pipeline) {
        this.pipeline = pipeline;
    }
    
    /**
     * Gets all jobs as a map.
     *
     * @return the jobs map
     */
    public Map<String, Object> getJobs() {
        return jobs;
    }
    
    /**
     * Sets all jobs from a map.
     *
     * @param jobs the jobs map
     */
    public void setJobs(Map<String, Object> jobs) {
        this.jobs = jobs != null ? new HashMap<>(jobs) : new HashMap<>();
    }
    
    /**
     * Handles any additional properties (jobs) that are not explicitly mapped.
     * This allows Jackson to capture job definitions that are at the root level.
     */
    @JsonAnySetter
    public void setAdditionalProperty(String key, Object value) {
        // Skip the pipeline field as it's handled by @JsonProperty
        if (!"pipeline".equals(key)) {
            jobs.put(key, value);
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
        PipelineWrapper that = (PipelineWrapper) o;
        return Objects.equals(pipeline, that.pipeline) &&
               Objects.equals(jobs, that.jobs);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(pipeline, jobs);
    }
    
    @Override
    public String toString() {
        return "PipelineWrapper{" +
               "pipeline=" + pipeline +
               ", jobs=" + jobs +
               '}';
    }
}
