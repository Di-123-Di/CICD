package com.company.cicd.common.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Represents the execution plan for a pipeline.
 * This class contains the ordered stages and jobs that will be executed.
 */
public class ExecutionPlan {
    
    @JsonProperty("stages")
    private List<ExecutionStage> stages;
    
    /**
     * Default constructor for Jackson deserialization.
     */
    public ExecutionPlan() {
        this.stages = new ArrayList<>();
    }
    
    /**
     * Constructor for creating an execution plan.
     *
     * @param stages the list of execution stages
     */
    public ExecutionPlan(List<ExecutionStage> stages) {
        if (stages != null) {
            this.stages = new ArrayList<>(stages);
        } else {
            this.stages = new ArrayList<>();
        }
    }
    
    /**
     * Gets the list of execution stages.
     *
     * @return the stages list
     */
    public List<ExecutionStage> getStages() {
        return new ArrayList<>(stages);
    }
    
    /**
     * Sets the list of execution stages.
     *
     * @param stages the stages list
     */
    public void setStages(List<ExecutionStage> stages) {
        if (stages != null) {
            this.stages = new ArrayList<>(stages);
        } else {
            this.stages = new ArrayList<>();
        }
    }
    
    /**
     * Adds a stage to the execution plan.
     *
     * @param stage the stage to add
     */
    public void addStage(ExecutionStage stage) {
        if (stage != null) {
            this.stages.add(stage);
        }
    }
    
    /**
     * Checks if the execution plan is empty.
     *
     * @return true if the plan has no stages
     */
    @JsonIgnore
    public boolean isEmpty() {
        return stages == null || stages.isEmpty();
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ExecutionPlan that = (ExecutionPlan) o;
        return Objects.equals(stages, that.stages);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(stages);
    }
    
    @Override
    public String toString() {
        return "ExecutionPlan{" +
               "stages=" + stages +
               '}';
    }
}
