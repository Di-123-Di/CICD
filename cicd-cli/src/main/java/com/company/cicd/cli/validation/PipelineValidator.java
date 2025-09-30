package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import org.jgrapht.Graph;
import org.jgrapht.alg.cycle.CycleDetector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pipeline validator that provides detailed error reporting with location information.
 * This validator implements all validation rules with specific error messages for IDE integration.
 */
public class PipelineValidator {
    
    private static final Logger logger = LoggerFactory.getLogger(PipelineValidator.class);
    
    private final String filename;
    
    /**
     * Constructor.
     *
     * @param filename the filename for error reporting
     */
    public PipelineValidator(String filename) {
        this.filename = filename;
    }
    
    /**
     * Validates a pipeline configuration and returns detailed validation results.
     *
     * @param config the pipeline configuration to validate
     * @return ValidationResult with detailed error information
     */
    public ValidationResult<Void> validate(PipelineConfiguration config) {
        if (config == null) {
            ValidationError error = new ValidationError(
                filename, 1, 1,
                "Pipeline configuration is null",
                ValidationError.ErrorType.INVALID_VALUE
            );
            return new ValidationResult<>(error);
        }
        
        logger.debug("Starting enhanced validation of pipeline configuration");
        
        List<ValidationError> errors = new ArrayList<>();
        
        // Validate stages
        errors.addAll(validateStages(config));
        
        // Validate jobs
        errors.addAll(validateJobs(config));
        
        // Validate type mismatches
        errors.addAll(validateTypeMismatches(config));
        
        // Validate job references
        errors.addAll(validateJobReferences(config));
        
        // Validate circular dependencies
        errors.addAll(validateCircularDependencies(config));
        
        boolean isValid = errors.isEmpty();
        logger.debug("Enhanced validation completed. Valid: {}, Errors: {}", isValid, errors.size());
        
        return new ValidationResult<>(isValid, errors);
    }
    
    /**
     * Validates stage-level rules.
     */
    private List<ValidationError> validateStages(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        List<Stage> stages = config.getStages();
        
        if (stages == null || stages.isEmpty()) {
            ValidationError error = new ValidationError(
                filename, 1, 1,
                "At least 1 stage must be defined",
                ValidationError.ErrorType.MISSING_REQUIRED_FIELD
            );
            errors.add(error);
            return errors;
        }
        
        // Check for null stages
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i) == null) {
                ValidationError error = new ValidationError(
                    filename, i + 1, 1,
                    "Stage at index " + i + " is null",
                    ValidationError.ErrorType.INVALID_VALUE
                );
                errors.add(error);
            }
        }
        
        // Check for duplicate stage names
        Set<String> stageNames = new HashSet<>();
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            if (stage != null && stage.getName() != null) {
                if (!stageNames.add(stage.getName())) {
                    ValidationError error = new ValidationError(
                        filename, i + 1, 1,
                        "duplicate stage name `" + stage.getName() + "`",
                        ValidationError.ErrorType.DUPLICATE_NAME
                    );
                    errors.add(error);
                }
            }
        }
        
        // Check for empty stages
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            if (stage != null && stage.isEmpty()) {
                ValidationError error = new ValidationError(
                    filename, i + 1, 1,
                    "stage `" + stage.getName() + "` is empty",
                    ValidationError.ErrorType.INVALID_VALUE
                );
                errors.add(error);
            }
        }
        
        return errors;
    }
    
    /**
     * Validates job-level rules.
     */
    private List<ValidationError> validateJobs(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        List<Stage> stages = config.getStages();
        Set<String> allJobNames = new HashSet<>();
        
        for (int stageIndex = 0; stageIndex < stages.size(); stageIndex++) {
            Stage stage = stages.get(stageIndex);
            if (stage != null && stage.getJobs() != null) {
                List<Job> jobs = stage.getJobs();
                
                // Check for null jobs
                for (int jobIndex = 0; jobIndex < jobs.size(); jobIndex++) {
                    if (jobs.get(jobIndex) == null) {
                        ValidationError error = new ValidationError(
                            filename, stageIndex + 1, jobIndex + 1,
                            "Job at index " + jobIndex + " in stage `" + stage.getName() + "` is null",
                            ValidationError.ErrorType.INVALID_VALUE
                        );
                        errors.add(error);
                    }
                }
                
                // Check for duplicate job names
                for (int jobIndex = 0; jobIndex < jobs.size(); jobIndex++) {
                    Job job = jobs.get(jobIndex);
                    if (job != null && job.getName() != null) {
                        if (!allJobNames.add(job.getName())) {
                            ValidationError error = new ValidationError(
                                filename, stageIndex + 1, jobIndex + 1,
                                "duplicate job name `" + job.getName() + "`",
                                ValidationError.ErrorType.DUPLICATE_NAME
                            );
                            errors.add(error);
                        }
                    }
                }
            }
        }
        
        return errors;
    }
    
    /**
     * Validates job references in 'needs' field.
     */
    private List<ValidationError> validateJobReferences(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> allJobNames = getAllJobNames(config);
        
        for (int stageIndex = 0; stageIndex < config.getStages().size(); stageIndex++) {
            Stage stage = config.getStages().get(stageIndex);
            if (stage != null && stage.getJobs() != null) {
                for (int jobIndex = 0; jobIndex < stage.getJobs().size(); jobIndex++) {
                    Job job = stage.getJobs().get(jobIndex);
                    if (job != null && job.getNeeds() != null) {
                        for (String neededJob : job.getNeeds()) {
                            if (!allJobNames.contains(neededJob)) {
                                ValidationError error = new ValidationError(
                                    filename, stageIndex + 1, jobIndex + 1,
                                    "job `" + job.getName() + "` references non-existent job `" + neededJob + "`",
                                    ValidationError.ErrorType.MISSING_REFERENCE
                                );
                                errors.add(error);
                            }
                        }
                    }
                }
            }
        }
        
        return errors;
    }
    
    /**
     * Validates circular dependencies in job 'needs' field.
     */
    private List<ValidationError> validateCircularDependencies(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        Graph<String, DefaultEdge> dependencyGraph = new DefaultDirectedGraph<>(DefaultEdge.class);
        
        // Add all jobs as vertices
        Set<String> allJobNames = getAllJobNames(config);
        for (String jobName : allJobNames) {
            dependencyGraph.addVertex(jobName);
        }
        
        // Add edges for dependencies
        for (Stage stage : config.getStages()) {
            if (stage != null && stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job != null && job.getNeeds() != null) {
                        for (String neededJob : job.getNeeds()) {
                            // Only add edge if both jobs exist in the graph
                            if (allJobNames.contains(neededJob) && allJobNames.contains(job.getName())) {
                                dependencyGraph.addEdge(neededJob, job.getName());
                            }
                        }
                    }
                }
            }
        }
        
        // Check for cycles
        CycleDetector<String, DefaultEdge> cycleDetector = new CycleDetector<>(dependencyGraph);
        if (cycleDetector.detectCycles()) {
            Set<String> cycleVertices = cycleDetector.findCycles();
            List<String> cycleJobs = new ArrayList<>(cycleVertices);
            
            // Try to find a complete cycle path
            List<String> cyclePath = findCyclePath(dependencyGraph, cycleJobs);
            
            ValidationError error = new ValidationError(
                filename, 1, 1,
                formatCycleMessage(cyclePath),
                ValidationError.ErrorType.CYCLE_DETECTED
            );
            errors.add(error);
        }
        
        return errors;
    }
    
    /**
     * Finds a complete cycle path in the dependency graph.
     */
    private List<String> findCyclePath(Graph<String, DefaultEdge> graph, List<String> cycleVertices) {
        if (cycleVertices.isEmpty()) {
            return cycleVertices;
        }
        
        // Start from the first vertex and try to find a path back to itself
        String start = cycleVertices.get(0);
        List<String> path = new ArrayList<>();
        path.add(start);
        
        // Simple cycle detection - find a path from start back to start
        Set<String> visited = new HashSet<>();
        visited.add(start);
        
        String current = start;
        while (path.size() < cycleVertices.size()) {
            Set<DefaultEdge> outgoingEdges = graph.outgoingEdgesOf(current);
            for (DefaultEdge edge : outgoingEdges) {
                String target = graph.getEdgeTarget(edge);
                if (cycleVertices.contains(target) && !visited.contains(target)) {
                    path.add(target);
                    visited.add(target);
                    current = target;
                    break;
                } else if (target.equals(start) && path.size() > 1) {
                    // Found a cycle back to start
                    return path;
                }
            }
            
            // If no outgoing edges or all targets visited, break
            if (outgoingEdges.isEmpty() || visited.containsAll(
                outgoingEdges.stream()
                    .map(graph::getEdgeTarget)
                    .filter(cycleVertices::contains)
                    .collect(Collectors.toSet())
            )) {
                break;
            }
        }
        
        // If we couldn't find a complete cycle, return the vertices we found
        return path;
    }
    
    /**
     * Formats a cycle detection message.
     */
    private String formatCycleMessage(List<String> cyclePath) {
        if (cyclePath.isEmpty()) {
            return "cycle detected in `needs` requirements";
        }
        
        String cycleString = String.join(" -> ", cyclePath);
        if (cyclePath.size() > 1 && !cyclePath.get(0).equals(cyclePath.get(cyclePath.size() - 1))) {
            // Add the first job at the end to show the complete cycle
            cycleString += " -> " + cyclePath.get(0);
        }
        
        return "cycle detected in `needs` requirements. " + cycleString;
    }
    
    /**
     * Gets all job names from the configuration.
     */
    private Set<String> getAllJobNames(PipelineConfiguration config) {
        Set<String> jobNames = new HashSet<>();
        
        for (Stage stage : config.getStages()) {
            if (stage != null && stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job != null && job.getName() != null) {
                        jobNames.add(job.getName());
                    }
                }
            }
        }
        
        return jobNames;
    }
    
    /**
     * Gets all stage names from the configuration.
     */
    private Set<String> getAllStageNames(PipelineConfiguration config) {
        return config.getStages().stream()
                .filter(Objects::nonNull)
                .map(Stage::getName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
    
    /**
     * Validates for type mismatches in the configuration.
     * This method checks for cases where Jackson automatically converts types
     * but the original YAML had type mismatches.
     */
    private List<ValidationError> validateTypeMismatches(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        
        for (Stage stage : config.getStages()) {
            if (stage != null && stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job != null) {
                        // Check if job name is numeric (indicating a type mismatch)
                        if (job.getName() != null && isNumeric(job.getName())) {
                            errors.add(new ValidationError(filename, 1, 1, 
                                "wrong type of value given for `name` key. Expected value of type String, given " + job.getName(),
                                ValidationError.ErrorType.TYPE_MISMATCH));
                        }
                    }
                }
            }
        }
        
        return errors;
    }
    
    /**
     * Checks if a string represents a numeric value.
     */
    private boolean isNumeric(String str) {
        if (str == null || str.isEmpty()) {
            return false;
        }
        try {
            Integer.parseInt(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
