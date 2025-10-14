package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Wrapper class for the new YAML structure that contains a pipeline field and jobs.
 * This class maps to the root YAML configuration file with the new format.
 */
public class PipelineWrapper {
    
    @JsonProperty("pipeline")
    private PipelineConfiguration pipeline;
    
    @JsonProperty("stages")
    private List<String> stages;
    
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
        if (pipeline != null) {
            this.pipeline = pipeline.deepCopy();
        } else {
            this.pipeline = null;
        }
    }
    
    /**
     * Gets the pipeline configuration.
     *
     * @return the pipeline configuration
     */
    public PipelineConfiguration getPipeline() {
        if (pipeline != null) {
            return pipeline.deepCopy();
        } else {
            return null;
        }
    }
    
    /**
     * Sets the pipeline configuration.
     *
     * @param pipeline the pipeline configuration
     */
    public void setPipeline(PipelineConfiguration pipeline) {
        if (pipeline != null) {
            this.pipeline = pipeline.deepCopy();
        } else {
            this.pipeline = null;
        }
    }
    
    /**
     * Gets the stages list.
     *
     * @return the stages list
     */
    public List<String> getStages() {
        if (stages == null) {
            return null;
        }
        return new ArrayList<>(stages);
    }
    
    /**
     * Sets the stages list.
     *
     * @param stages the stages list
     */
    public void setStages(List<String> stages) {
        if (stages == null) {
            this.stages = null;
        } else {
            this.stages = new ArrayList<>(stages);
        }
    }
    
    /**
     * Gets all jobs as a map.
     *
     * @return the jobs map
     */
    public Map<String, Object> getJobs() {
        if (jobs == null) {
            return null;
        }
        return new HashMap<>(jobs);
    }
    
    /**
     * Sets all jobs from a map.
     *
     * @param jobs the jobs map
     */
    public void setJobs(Map<String, Object> jobs) {
        if (jobs != null) {
            this.jobs = new HashMap<>(jobs);
        } else {
            this.jobs = new HashMap<>();
        }
    }
    
    /**
     * Handles any additional properties (jobs) that are not explicitly mapped.
     * This allows Jackson to capture job definitions that are at the root level.
     */
    @JsonAnySetter
    public void setAdditionalProperty(String key, Object value) {
        // Skip the pipeline and stages fields as they're handled by @JsonProperty
        if (!"pipeline".equals(key) && !"stages".equals(key)) {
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
