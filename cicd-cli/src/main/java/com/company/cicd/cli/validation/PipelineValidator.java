package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ErrorType;
import com.company.cicd.common.validation.ValidationResult;
import org.jgrapht.Graph;
import org.jgrapht.alg.cycle.CycleDetector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Main validator for pipeline configuration files.
 * Implements all validation rules as specified in the requirements.
 */
public class PipelineValidator {
    
    private static final Logger logger = LoggerFactory.getLogger(PipelineValidator.class);
    
    /**
     * Validates a pipeline configuration.
     *
     * @param config the pipeline configuration to validate
     * @param filePath the file path for error reporting
     * @return the validation result
     */
    public ValidationResult validate(PipelineConfiguration config, String filePath) {
        ValidationResult result = new ValidationResult(filePath);
        
        if (config == null) {
            result.addError(0, 0, "Pipeline configuration is null", ErrorType.VALIDATION_ERROR);
            return result;
        }
        
        logger.debug("Starting validation of pipeline configuration for file: {}", filePath);
        
        // Validate stages
        validateStages(config, result);
        
        // Validate jobs
        validateJobs(config, result);
        
        // Validate job dependencies (needs references and cycles)
        validateJobDependencies(config, result);
        
        logger.debug("Validation completed for file: {} with {} errors", 
                    filePath, result.getErrorCount());
        
        return result;
    }
    
    /**
     * Validates stage-level rules.
     *
     * @param config the pipeline configuration
     * @param result the validation result to add errors to
     */
    private void validateStages(PipelineConfiguration config, ValidationResult result) {
        List<Stage> stages = config.getStages();
        
        // Rule 1: There must be at least 1 stage defined
        if (stages == null || stages.isEmpty()) {
            result.addError(0, 0, "At least 1 stage must be defined in the pipeline", 
                          ErrorType.MISSING_FIELD);
            return;
        }
        
        // Rule 2: Stage names must be unique
        Set<String> stageNames = new HashSet<>();
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            if (stage == null) {
                result.addError(i + 1, 0, "Stage at index " + i + " is null", 
                              ErrorType.INVALID_VALUE);
                continue;
            }
            
            String stageName = stage.getName();
            if (stageName == null || stageName.trim().isEmpty()) {
                result.addError(i + 1, 0, "Stage name cannot be null or empty", 
                              ErrorType.INVALID_VALUE);
                continue;
            }
            
            if (stageNames.contains(stageName)) {
                result.addError(i + 1, 0, "Duplicate stage name: " + stageName, 
                              ErrorType.DUPLICATE_VALUE);
            } else {
                stageNames.add(stageName);
            }
        }
        
        // Rule 3: No empty stages (stages with no jobs)
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            if (stage != null && stage.isEmpty()) {
                result.addError(i + 1, 0, "Stage '" + stage.getName() + "' is empty (no jobs defined)", 
                              ErrorType.EMPTY_STAGE);
            }
        }
    }
    
    /**
     * Validates job-level rules.
     *
     * @param config the pipeline configuration
     * @param result the validation result to add errors to
     */
    private void validateJobs(PipelineConfiguration config, ValidationResult result) {
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return;
        }
        
        // Collect all jobs from all stages
        List<Job> allJobs = new ArrayList<>();
        for (Stage stage : stages) {
            if (stage != null && stage.getJobs() != null) {
                allJobs.addAll(stage.getJobs());
            }
        }
        
        // Rule 4: Job names must be unique across all stages
        Set<String> jobNames = new HashSet<>();
        for (int i = 0; i < allJobs.size(); i++) {
            Job job = allJobs.get(i);
            if (job == null) {
                result.addError(i + 1, 0, "Job at index " + i + " is null", 
                              ErrorType.INVALID_VALUE);
                continue;
            }
            
            String jobName = job.getName();
            if (jobName == null || jobName.trim().isEmpty()) {
                result.addError(i + 1, 0, "Job name cannot be null or empty", 
                              ErrorType.INVALID_VALUE);
                continue;
            }
            
            if (jobNames.contains(jobName)) {
                result.addError(i + 1, 0, "Duplicate job name: " + jobName, 
                              ErrorType.DUPLICATE_VALUE);
            } else {
                jobNames.add(jobName);
            }
        }
    }
    
    /**
     * Validates job dependencies and detects cycles.
     *
     * @param config the pipeline configuration
     * @param result the validation result to add errors to
     */
    private void validateJobDependencies(PipelineConfiguration config, ValidationResult result) {
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return;
        }
        
        // Collect all jobs and create a map for quick lookup
        Map<String, Job> jobMap = new HashMap<>();
        for (Stage stage : stages) {
            if (stage != null && stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job != null && job.getName() != null) {
                        jobMap.put(job.getName(), job);
                    }
                }
            }
        }
        
        // Rule 5: All needs references must point to existing jobs
        for (Job job : jobMap.values()) {
            List<String> needs = job.getNeeds();
            if (needs != null) {
                for (String neededJob : needs) {
                    if (!jobMap.containsKey(neededJob)) {
                        result.addError(0, 0, "Job '" + job.getName() + "' references non-existent job: " + neededJob, 
                                      ErrorType.INVALID_REFERENCE);
                    }
                }
            }
        }
        
        // Rule 6: Check for circular dependencies using graph algorithms
        validateCircularDependencies(jobMap, result);
    }
    
    /**
     * Validates that there are no circular dependencies in job needs.
     *
     * @param jobMap the map of job names to job objects
     * @param result the validation result to add errors to
     */
    private void validateCircularDependencies(Map<String, Job> jobMap, ValidationResult result) {
        // Create a directed graph for dependency analysis
        Graph<String, DefaultEdge> dependencyGraph = new DefaultDirectedGraph<>(DefaultEdge.class);
        
        // Add all job names as vertices
        for (String jobName : jobMap.keySet()) {
            dependencyGraph.addVertex(jobName);
        }
        
        // Add edges for dependencies
        for (Job job : jobMap.values()) {
            List<String> needs = job.getNeeds();
            if (needs != null) {
                for (String neededJob : needs) {
                    if (jobMap.containsKey(neededJob)) {
                        dependencyGraph.addEdge(neededJob, job.getName());
                    }
                }
            }
        }
        
        // Detect cycles
        CycleDetector<String, DefaultEdge> cycleDetector = new CycleDetector<>(dependencyGraph);
        if (cycleDetector.detectCycles()) {
            Set<String> cycleVertices = cycleDetector.findCycles();
            String cycleDescription = String.join(" -> ", cycleVertices) + " -> " + cycleVertices.iterator().next();
            
            result.addError(0, 0, "Cycle detected in 'needs' requirements. " + cycleDescription, 
                          ErrorType.CIRCULAR_DEPENDENCY);
            
            logger.warn("Circular dependency detected: {}", cycleDescription);
        }
    }
    
    /**
     * Gets all job names from the pipeline configuration.
     *
     * @param config the pipeline configuration
     * @return a set of all job names
     */
    public Set<String> getAllJobNames(PipelineConfiguration config) {
        if (config == null || config.getStages() == null) {
            return Collections.emptySet();
        }
        
        return config.getStages().stream()
                .filter(Objects::nonNull)
                .filter(stage -> stage.getJobs() != null)
                .flatMap(stage -> stage.getJobs().stream())
                .filter(Objects::nonNull)
                .map(Job::getName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
    
    /**
     * Gets all stage names from the pipeline configuration.
     *
     * @param config the pipeline configuration
     * @return a set of all stage names
     */
    public Set<String> getAllStageNames(PipelineConfiguration config) {
        if (config == null || config.getStages() == null) {
            return Collections.emptySet();
        }
        
        return config.getStages().stream()
                .filter(Objects::nonNull)
                .map(Stage::getName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
}
