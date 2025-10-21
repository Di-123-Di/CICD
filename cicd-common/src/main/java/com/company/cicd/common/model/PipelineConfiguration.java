package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.company.cicd.common.yaml.StagesDeserializer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents the complete pipeline configuration structure.
 * This class maps to the root YAML configuration file.
 */
public class PipelineConfiguration {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("description")
    private String description;
    
    @JsonProperty("stages")
    @JsonDeserialize(using = StagesDeserializer.class)
    private Object stages; // Can be List<String> or List<Stage>
    
    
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
        if (stages != null) {
            this.stages = new ArrayList<>(stages);
        } else {
            this.stages = null;
        }
    }
    
    /**
     * Gets the name of the pipeline.
     *
     * @return the pipeline name
     */
    public String getName() {
        return name;
    }
    
    /**
     * Sets the name of the pipeline.
     *
     * @param name the pipeline name
     */
    public void setName(String name) {
        this.name = name;
    }
    
    /**
     * Gets the description of the pipeline.
     *
     * @return the pipeline description
     */
    public String getDescription() {
        return description;
    }
    
    /**
     * Sets the description of the pipeline.
     *
     * @param description the pipeline description
     */
    public void setDescription(String description) {
        this.description = description;
    }
    
    /**
     * Gets the list of stages in the pipeline.
     *
     * @return the stages list
     */
    @SuppressWarnings("unchecked")
    public List<Stage> getStages() {
        if (stages instanceof List) {
            List<?> stagesList = (List<?>) stages;
            if (!stagesList.isEmpty() && stagesList.get(0) instanceof Stage) {
                return new ArrayList<>((List<Stage>) stages);
            }
        }
        return null;
    }
    
    /**
     * Sets the list of stages in the pipeline.
     *
     * @param stages the stages list
     */
    public void setStages(List<Stage> stages) {
        if (stages != null) {
            this.stages = new ArrayList<>(stages);
        } else {
            this.stages = null;
        }
    }
    
    /**
     * Gets the raw stages object (can be List<String> or List<Stage>).
     *
     * @return the stages object
     */
    public Object getStagesRaw() {
        return stages;
    }
    
    /**
     * Sets the raw stages object.
     *
     * @param stages the stages object
     */
    public void setStagesRaw(Object stagesParam) {
        this.stages = stagesParam;
    }
    
    
    /**
     * Gets the default configuration values.
     *
     * @return the default configuration map
     */
    public Map<String, Object> getDefaultConfig() {
        if (defaultConfig != null) {
            return new HashMap<>(defaultConfig);
        } else {
            return null;
        }
    }
    
    /**
     * Sets the default configuration values.
     *
     * @param defaultConfig the default configuration map
     */
    public void setDefaultConfig(Map<String, Object> defaultConfig) {
        if (defaultConfig != null) {
            this.defaultConfig = new HashMap<>(defaultConfig);
        } else {
            this.defaultConfig = null;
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
        PipelineConfiguration that = (PipelineConfiguration) o;
        return Objects.equals(name, that.name) &&
               Objects.equals(description, that.description) &&
               Objects.equals(stages, that.stages) &&
               Objects.equals(defaultConfig, that.defaultConfig);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, description, stages, defaultConfig);
    }
    
    @Override
    public String toString() {
        return "PipelineConfiguration{" +
               "name='" + name + '\'' +
               ", description='" + description + '\'' +
               ", stages=" + stages +
               ", defaultConfig=" + defaultConfig +
               '}';
    }
    
    /**
     * Creates a deep copy of this PipelineConfiguration.
     * This method uses Jackson ObjectMapper to perform deep copying.
     *
     * @return a deep copy of this PipelineConfiguration
     * @throws RuntimeException if deep copying fails
     */
    public PipelineConfiguration deepCopy() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(this);
            return mapper.readValue(json, PipelineConfiguration.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create deep copy of PipelineConfiguration", e);
        }
    }
}
