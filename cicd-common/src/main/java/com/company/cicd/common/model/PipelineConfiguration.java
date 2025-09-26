package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents the complete pipeline configuration structure.
 * This class maps to the root YAML configuration file.
 */
public class PipelineConfiguration {
    
    @JsonProperty("stages")
    private List<Stage> stages;
    
    @JsonProperty("variables")
    private Map<String, String> variables;
    
    @JsonProperty("default")
    private Map<String, Object> defaultConfig;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public PipelineConfiguration() {
    }
    
    /**
     * Constructor for creating a pipeline configuration.
     *
     * @param stages the list of stages in the pipeline
     */
    public PipelineConfiguration(List<Stage> stages) {
        this.stages = stages;
    }
    
    /**
     * Gets the list of stages in the pipeline.
     *
     * @return the stages list
     */
    public List<Stage> getStages() {
        return stages;
    }
    
    /**
     * Sets the list of stages in the pipeline.
     *
     * @param stages the stages list
     */
    public void setStages(List<Stage> stages) {
        this.stages = stages;
    }
    
    /**
     * Gets the global variables for the pipeline.
     *
     * @return the variables map
     */
    public Map<String, String> getVariables() {
        return variables;
    }
    
    /**
     * Sets the global variables for the pipeline.
     *
     * @param variables the variables map
     */
    public void setVariables(Map<String, String> variables) {
        this.variables = variables;
    }
    
    /**
     * Gets the default configuration values.
     *
     * @return the default configuration map
     */
    public Map<String, Object> getDefaultConfig() {
        return defaultConfig;
    }
    
    /**
     * Sets the default configuration values.
     *
     * @param defaultConfig the default configuration map
     */
    public void setDefaultConfig(Map<String, Object> defaultConfig) {
        this.defaultConfig = defaultConfig;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PipelineConfiguration that = (PipelineConfiguration) o;
        return Objects.equals(stages, that.stages) &&
               Objects.equals(variables, that.variables) &&
               Objects.equals(defaultConfig, that.defaultConfig);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(stages, variables, defaultConfig);
    }
    
    @Override
    public String toString() {
        return "PipelineConfiguration{" +
               "stages=" + stages +
               ", variables=" + variables +
               ", defaultConfig=" + defaultConfig +
               '}';
    }
}
