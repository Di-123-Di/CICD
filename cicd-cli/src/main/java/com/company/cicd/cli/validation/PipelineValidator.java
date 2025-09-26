package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import org.jgrapht.Graph;
import org.jgrapht.alg.cycle.CycleDetector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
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
     * @return true if valid, false otherwise
     */
    public boolean validate(PipelineConfiguration config) {
        if (config == null) {
            logger.debug("Pipeline configuration is null");
            return false;
        }
        
        logger.debug("Starting validation of pipeline configuration");
        
        // Validate stages
        if (!validateStages(config)) {
            return false;
        }
        
        // Validate jobs
        if (!validateJobs(config)) {
            return false;
        }
        
        // Validate job references
        if (!validateJobReferences(config)) {
            return false;
        }
        
        // Validate circular dependencies
        if (!validateCircularDependencies(config)) {
            return false;
        }
        
        logger.debug("Validation completed successfully");
        return true;
    }
    
    /**
     * Validates stage-level rules.
     */
    private boolean validateStages(PipelineConfiguration config) {
        List<Stage> stages = config.getStages();
        
        if (stages == null || stages.isEmpty()) {
            logger.debug("At least 1 stage must be defined");
            return false;
        }
        
        // Check for null stages
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i) == null) {
                logger.debug("Stage at index {} is null", i);
                return false;
            }
        }
        
        // Check for duplicate stage names
        Set<String> stageNames = new HashSet<>();
        for (Stage stage : stages) {
            if (stage.getName() != null) {
                if (!stageNames.add(stage.getName())) {
                    logger.debug("Duplicate stage name: {}", stage.getName());
                    return false;
                }
            }
        }
        
        // Check for empty stages
        for (Stage stage : stages) {
            if (stage.isEmpty()) {
                logger.debug("Stage '{}' is empty", stage.getName());
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * Validates job-level rules.
     */
    private boolean validateJobs(PipelineConfiguration config) {
        List<Stage> stages = config.getStages();
        Set<String> allJobNames = new HashSet<>();
        
        for (Stage stage : stages) {
            if (stage.getJobs() != null) {
                // Check for null jobs
                for (int i = 0; i < stage.getJobs().size(); i++) {
                    if (stage.getJobs().get(i) == null) {
                        logger.debug("Job at index {} in stage '{}' is null", i, stage.getName());
                        return false;
                    }
                }
                
                // Check for duplicate job names
                for (Job job : stage.getJobs()) {
                    if (job.getName() != null) {
                        if (!allJobNames.add(job.getName())) {
                            logger.debug("Duplicate job name: {}", job.getName());
                            return false;
                        }
                    }
                }
            }
        }
        
        return true;
    }
    
    /**
     * Validates job references in 'needs' field.
     */
    private boolean validateJobReferences(PipelineConfiguration config) {
        Set<String> allJobNames = getAllJobNames(config);
        
        for (Stage stage : config.getStages()) {
            if (stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job.getNeeds() != null) {
                        for (String neededJob : job.getNeeds()) {
                            if (!allJobNames.contains(neededJob)) {
                                logger.debug("Job '{}' references non-existent job: {}", job.getName(), neededJob);
                                return false;
                            }
                        }
                    }
                }
            }
        }
        
        return true;
    }
    
    /**
     * Validates circular dependencies in job 'needs' field.
     */
    private boolean validateCircularDependencies(PipelineConfiguration config) {
        Graph<String, DefaultEdge> dependencyGraph = new DefaultDirectedGraph<>(DefaultEdge.class);
        
        // Add all jobs as vertices
        Set<String> allJobNames = getAllJobNames(config);
        for (String jobName : allJobNames) {
            dependencyGraph.addVertex(jobName);
        }
        
        // Add edges for dependencies
        for (Stage stage : config.getStages()) {
            if (stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job.getNeeds() != null) {
                        for (String neededJob : job.getNeeds()) {
                            dependencyGraph.addEdge(neededJob, job.getName());
                        }
                    }
                }
            }
        }
        
        // Check for cycles
        CycleDetector<String, DefaultEdge> cycleDetector = new CycleDetector<>(dependencyGraph);
        if (cycleDetector.detectCycles()) {
            Set<String> cycleVertices = cycleDetector.findCycles();
            logger.warn("Circular dependency detected: {}", cycleVertices);
            return false;
        }
        
        return true;
    }
    
    /**
     * Gets all job names from the configuration.
     */
    private Set<String> getAllJobNames(PipelineConfiguration config) {
        Set<String> jobNames = new HashSet<>();
        
        for (Stage stage : config.getStages()) {
            if (stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job.getName() != null) {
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
                .map(Stage::getName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
}