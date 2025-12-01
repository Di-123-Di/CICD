package com.company.cicd.cli.validation;

import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ArtifactPatternValidator;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import org.jgrapht.Graph;
import org.jgrapht.alg.cycle.CycleDetector;
import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pipeline validator that provides detailed error reporting with location
 * information.
 * This validator implements all validation rules with specific error messages
 * for IDE integration.
 */
public class PipelineValidator {

    private static final Logger logger = LoggerFactory.getLogger(PipelineValidator.class);

    private final String filename;
    private final Map<String, Integer> jobPositions;

    /**
     * Constructor.
     *
     * @param filename the filename for error reporting
     */
    public PipelineValidator(String filename) {
        this.filename = filename;
        this.jobPositions = new HashMap<>();
    }

    /**
     * Constructor with job positions for better error reporting.
     *
     * @param filename     the filename for error reporting
     * @param jobPositions map of job names to their line numbers
     */
    public PipelineValidator(String filename, Map<String, Integer> jobPositions) {
        this.filename = filename;
        if (jobPositions != null) {
            this.jobPositions = new HashMap<>(jobPositions);
        } else {
            this.jobPositions = new HashMap<>();
        }
    }

    /**
     * Gets the line number for a job name, or returns 1 if not found.
     *
     * @param jobName the job name
     * @return the line number (1-based)
     */
    private int getJobLine(String jobName) {
        return jobPositions.getOrDefault(jobName, 1);
    }

    /**
     * Gets the line number for a specific field within a job.
     */
    private int getJobFieldLine(String jobName, String fieldName) {
        String key = jobName + ":" + fieldName;
        return jobPositions.getOrDefault(key, getJobLine(jobName));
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
                    ValidationError.ErrorType.INVALID_VALUE);
            return new ValidationResult<>(error);
        }

        logger.debug("Starting enhanced validation of pipeline configuration");

        List<ValidationError> errors = new ArrayList<>();

        // Validate stages
        errors.addAll(validateStages(config));

        // Validate jobs
        errors.addAll(validateJobs(config));

        // Validate duplicate job names across all jobs
        errors.addAll(validateDuplicateJobNames(config));

        // Validate type mismatches
        errors.addAll(validateTypeMismatches(config));

        // Validate job references
        errors.addAll(validateJobReferences(config));

        // Validate circular dependencies
        errors.addAll(validateCircularDependencies(config));

        // Validate artifacts
        errors.addAll(validateArtifacts(config));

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

        if (stages == null) {
            ValidationError error = new ValidationError(
                    filename, 1, 1,
                    "At least 1 stage must be defined",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
            return errors;
        }

        if (stages.isEmpty()) {
            ValidationError error = new ValidationError(
                    filename, 1, 1,
                    "At least 1 stage must be defined",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
            return errors;
        }

        // Check for null stages
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i) == null) {
                ValidationError error = new ValidationError(
                        filename, i + 1, 1,
                        "Stage at index " + i + " is null",
                        ValidationError.ErrorType.INVALID_VALUE);
                errors.add(error);
            }
        }

        // Check for duplicate stage names and validate required fields
        Set<String> stageNames = new HashSet<>();
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            if (stage != null) {
                // Validate required fields
                validateStageRequiredFields(stage, i + 1, 1, errors);

                // Check for duplicate stage names
                if (stage.getName() != null) {
                    if (!stageNames.add(stage.getName())) {
                        ValidationError error = new ValidationError(
                                filename, i + 1, 1,
                                "duplicate stage name `" + stage.getName() + "`",
                                ValidationError.ErrorType.DUPLICATE_NAME);
                        errors.add(error);
                    }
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
                        ValidationError.ErrorType.INVALID_VALUE);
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
        
        // Add null check for stages
        if (stages == null) {
            return errors; // No stages to validate
        }
        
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
                                ValidationError.ErrorType.INVALID_VALUE);
                        errors.add(error);
                    }
                }

                // Check for duplicate job names and validate required fields
                for (int jobIndex = 0; jobIndex < jobs.size(); jobIndex++) {
                    Job job = jobs.get(jobIndex);
                    if (job != null) {
                        // Check for duplicate job names first
                        if (job.getName() != null) {
                            if (!allJobNames.add(job.getName())) {
                                ValidationError error = new ValidationError(
                                        filename, stageIndex + 1, jobIndex + 1,
                                        "duplicate job name `" + job.getName() + "`",
                                        ValidationError.ErrorType.DUPLICATE_NAME);
                                errors.add(error);
                            }
                        }

                        // Validate required fields only if job name is not null and not numeric (to
                        // avoid duplicate errors)
                        if (job.getName() != null && !isNumeric(job.getName())) {
                            validateJobRequiredFields(job, stageIndex + 1, jobIndex + 1, errors);
                        }
                    }
                }
            }
        }

        return errors;
    }

    /**
     * Validates required fields for a stage.
     */
    private void validateStageRequiredFields(Stage stage, int line, int column, List<ValidationError> errors) {
        // Validate stage name
        if (stage.getName() == null || stage.getName().trim().isEmpty()) {
            ValidationError error = new ValidationError(
                    filename, line, column,
                    "missing required field `name` in stage",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
        }
    }

    /**
     * Validates required fields for a job.
     */
    private void validateJobRequiredFields(Job job, int line, int column, List<ValidationError> errors) {
        // Validate job name
        if (job.getName() == null || job.getName().trim().isEmpty()) {
            ValidationError error = new ValidationError(
                    filename, line, column,
                    "missing required field `name` in job",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
        }

        // Validate job stage
        if (job.getStage() == null || job.getStage().trim().isEmpty()) {
            ValidationError error = new ValidationError(
                    filename, line, column,
                    "missing required field `stage` in job",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
        }

        // Validate job script
        if (job.getScript() == null || job.getScript().isEmpty()) {
            ValidationError error = new ValidationError(
                    filename, line, column,
                    "missing required field `script` in job",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
        }

        // Validate job image
        if (job.getImage() == null || job.getImage().trim().isEmpty()) {
            ValidationError error = new ValidationError(
                    filename, line, column,
                    "missing required field `image` in job",
                    ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
            errors.add(error);
        }
    }

    /**
     * Validates job references in 'needs' field.
     * A job name in a needs list must be a job name that is also part of the same stage.
     */
    private List<ValidationError> validateJobReferences(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> allJobNames = getAllJobNames(config);

        
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return errors; // No stages to validate
        }

        
        for (int stageIndex = 0; stageIndex < stages.size(); stageIndex++) {
            Stage stage = stages.get(stageIndex);
            if (stage != null && stage.getJobs() != null) {
                // Get all job names in the current stage
                Set<String> stageJobNames = new HashSet<>();
                for (Job stageJob : stage.getJobs()) {
                    if (stageJob != null && stageJob.getName() != null) {
                        stageJobNames.add(stageJob.getName());
                    }
                }
                
                for (int jobIndex = 0; jobIndex < stage.getJobs().size(); jobIndex++) {
                    Job job = stage.getJobs().get(jobIndex);
                    if (job != null && job.getNeeds() != null) {
                        for (String neededJob : job.getNeeds()) {
                            // First check if the job exists at all
                            if (!allJobNames.contains(neededJob)) {
                                int needsLine = getJobFieldLine(job.getName(), "needs");
                                ValidationError error = new ValidationError(
                                        filename, needsLine, 1,
                                        "job `" + job.getName() + "` references non-existent job `" + neededJob + "`",
                                        ValidationError.ErrorType.MISSING_REFERENCE);
                                errors.add(error);
                            } else if (!stageJobNames.contains(neededJob)) {
                                // Check if the needed job is in the same stage
                                int needsLine = getJobFieldLine(job.getName(), "needs");
                                ValidationError error = new ValidationError(
                                        filename, needsLine, 1,
                                        "job `" + job.getName() + "` in stage `" + stage.getName() 
                                        + "` references job `" + neededJob + "` which is not in the same stage",
                                        ValidationError.ErrorType.MISSING_REFERENCE);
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
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return errors; // No stages to validate
        }

        
        for (Stage stage : stages) {
            if (stage != null && stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job != null && job.getNeeds() != null) {
                        for (String neededJob : job.getNeeds()) {
                            // Only add edge if both jobs exist in the graph
                            if (allJobNames.contains(neededJob) && allJobNames.contains(job.getName())) {
                                // Add edge in the direction of dependency: job.getName() -> neededJob
                                dependencyGraph.addEdge(job.getName(), neededJob);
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

            // Use the first job in the cycle for line number
            int cycleLine;
            if (cyclePath.isEmpty()) {
                cycleLine = 1;
            } else {
                cycleLine = getJobLine(cyclePath.get(0));
            }
            ValidationError error = new ValidationError(
                    filename, cycleLine, 1,
                    formatCycleMessage(cyclePath),
                    ValidationError.ErrorType.CYCLE_DETECTED);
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

        // Try to find a cycle starting from each vertex
        for (String start : cycleVertices) {
            List<String> cycle = findCycleFromStart(graph, start, cycleVertices);
            if (cycle.size() > 1 && cycle.get(0).equals(cycle.get(cycle.size() - 1))) {
                return cycle;
            }
        }

        // If no complete cycle found, return the vertices we have
        return cycleVertices;
    }

    /**
     * Finds a cycle starting from a specific vertex.
     */
    private List<String> findCycleFromStart(Graph<String, DefaultEdge> graph, String start,
            List<String> cycleVertices) {
        List<String> path = new ArrayList<>();
        Set<String> visited = new HashSet<>();

        return findCycleDFS(graph, start, start, path, visited, cycleVertices);
    }

    /**
     * DFS to find a cycle.
     */
    private List<String> findCycleDFS(Graph<String, DefaultEdge> graph, String current, String start,
            List<String> path, Set<String> visited, List<String> cycleVertices) {
        if (path.contains(current)) {
            // Found a cycle
            int cycleStart = path.indexOf(current);
            List<String> cycle = new ArrayList<>(path.subList(cycleStart, path.size()));
            cycle.add(current); // Complete the cycle
            return cycle;
        }

        if (visited.contains(current)) {
            return new ArrayList<>(); // Already visited, no cycle here
        }

        visited.add(current);
        path.add(current);

        // Check all outgoing edges
        Set<DefaultEdge> outgoingEdges = graph.outgoingEdgesOf(current);
        for (DefaultEdge edge : outgoingEdges) {
            String target = graph.getEdgeTarget(edge);
            if (cycleVertices.contains(target)) {
                List<String> result = findCycleDFS(graph, target, start, path, visited, cycleVertices);
                if (!result.isEmpty()) {
                    return result;
                }
            }
        }

        path.remove(path.size() - 1);
        return new ArrayList<>();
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

        
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return jobNames; // No stages to process
        }

        
        for (Stage stage : stages) {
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
     * Validates for type mismatches in the configuration.
     * This method checks for cases where Jackson automatically converts types
     * but the original YAML had type mismatches.
     */
    private List<ValidationError> validateTypeMismatches(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();

        // Validate pipeline-level fields
        validatePipelineTypeMismatches(config, errors);

        
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return errors; // No stages to validate
        }

        
        for (Stage stage : stages) {
            if (stage != null) {
                // Validate stage-level fields
                validateStageTypeMismatches(stage, errors);

                if (stage.getJobs() != null) {
                    for (Job job : stage.getJobs()) {
                        if (job != null) {
                            // Validate job-level fields
                            validateJobTypeMismatches(job, errors);
                        }
                    }
                }
            }
        }

        return errors;
    }

    /**
     * Validates for duplicate job names across all jobs in the pipeline.
     */
    private List<ValidationError> validateDuplicateJobNames(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> jobNames = new HashSet<>();
        List<String> duplicateJobs = new ArrayList<>();
        
        // Check if stages is null
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return errors; // No stages to validate
        }
        
        // Collect all job names from all stages
        for (Stage stage : stages) {
            if (stage != null && stage.getJobs() != null) {
                for (Job job : stage.getJobs()) {
                    if (job != null && job.getName() != null) {
                        if (!jobNames.add(job.getName())) {
                            duplicateJobs.add(job.getName());
                        }
                    }
                }
            }
        }

        // Report duplicate job names
        for (String duplicateJob : duplicateJobs) {
            int jobLine = getJobLine(duplicateJob);
            errors.add(new ValidationError(
                    filename, jobLine, 1,
                    "duplicate job name `" + duplicateJob + "`",
                    ValidationError.ErrorType.DUPLICATE_NAME));
        }

        return errors;
    }

    /**
     * Validates type mismatches for pipeline-level fields.
     */
    private void validatePipelineTypeMismatches(PipelineConfiguration config, List<ValidationError> errors) {
        final int pipelineNameLine = 2;
        final int pipelineDescriptionLine = 3;

        // Check if pipeline name is numeric (indicating a type mismatch)
        if (config.getName() != null && isNumeric(config.getName())) {
            errors.add(new ValidationError(filename, pipelineNameLine, 1,
                    "wrong type of value given for `name` key. Expected value of type String, given "
                            + config.getName(),
                    ValidationError.ErrorType.TYPE_MISMATCH));
        }

        // Check if pipeline description is numeric (indicating a type mismatch)
        if (config.getDescription() != null && isNumeric(config.getDescription())) {
            errors.add(new ValidationError(filename, pipelineDescriptionLine, 1,
                    "wrong type of value given for `description` key. Expected value of type String, given "
                            + config.getDescription(),
                    ValidationError.ErrorType.TYPE_MISMATCH));
        }
    }

    /**
     * Validates type mismatches for stage-level fields.
     */
    private void validateStageTypeMismatches(Stage stage, List<ValidationError> errors) {
        // Check if stage name is numeric (indicating a type mismatch)
        if (stage.getName() != null && isNumeric(stage.getName())) {
            errors.add(new ValidationError(filename, 1, 1,
                    "wrong type of value given for `name` key. Expected value of type String, given " + stage.getName(),
                    ValidationError.ErrorType.TYPE_MISMATCH));
        }
    }

    /**
     * Validates type mismatches for job-level fields.
     */
    private void validateJobTypeMismatches(Job job, List<ValidationError> errors) {
        int jobLine = getJobLine(job.getName());

        // Check if job name is numeric (indicating a type mismatch)
        if (job.getName() != null && isNumeric(job.getName())) {
            errors.add(new ValidationError(filename, jobLine, 1,
                    "wrong type of value given for job name. Expected value of type String, given " + job.getName(),
                    ValidationError.ErrorType.TYPE_MISMATCH));
        }

        // Check if job stage is numeric (indicating a type mismatch)
        if (job.getStage() != null && isNumeric(job.getStage())) {
            int stageLine = getJobFieldLine(job.getName(), "stage");
            errors.add(new ValidationError(filename, stageLine, 1,
                    "wrong type of value given for `stage` key. Expected value of type String, given " + job.getStage(),
                    ValidationError.ErrorType.TYPE_MISMATCH));
        }

        // Check if job image is numeric (indicating a type mismatch)
        if (job.getImage() != null && isNumeric(job.getImage())) {
            int imageLine = getJobFieldLine(job.getName(), "image");
            errors.add(new ValidationError(filename, imageLine, 1,
                    "wrong type of value given for `image` key. Expected value of type String, given " + job.getImage(),
                    ValidationError.ErrorType.TYPE_MISMATCH));
        }

        // Check if job script is a single string instead of a list
        if (job.getScript() != null && job.getScript().size() == 1) {
            String scriptItem = job.getScript().get(0);
            if (scriptItem != null && isNumeric(scriptItem)) {
                int scriptLine = getJobFieldLine(job.getName(), "script");
                errors.add(new ValidationError(filename, scriptLine, 1,
                        "wrong type of value given for `script` key. Expected value of type List<String>, given "
                                + scriptItem,
                        ValidationError.ErrorType.TYPE_MISMATCH));
            }
        }

        // Check if job needs is a single string instead of a list
        if (job.getNeeds() != null && job.getNeeds().size() == 1) {
            String needItem = job.getNeeds().get(0);
            if (needItem != null && isNumeric(needItem)) {
                int needsLine = getJobFieldLine(job.getName(), "needs");
                errors.add(new ValidationError(filename, needsLine, 1,
                        "wrong type of value given for `needs` key. Expected value of type List<String>, given "
                                + needItem,
                        ValidationError.ErrorType.TYPE_MISMATCH));
            }
        }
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

    /**
     * Validates artifact specifications for all jobs.
     */
    private List<ValidationError> validateArtifacts(PipelineConfiguration config) {
        List<ValidationError> errors = new ArrayList<>();
        ArtifactPatternValidator patternValidator = new ArtifactPatternValidator();
        
        List<Stage> stages = config.getStages();
        if (stages == null) {
            return errors; // No stages to validate
        }

        for (int stageIndex = 0; stageIndex < stages.size(); stageIndex++) {
            Stage stage = stages.get(stageIndex);
            if (stage == null || stage.getJobs() == null) {
                continue; // Skip null stages or stages without jobs
            }
            
                List<Job> jobs = stage.getJobs();
                for (int jobIndex = 0; jobIndex < jobs.size(); jobIndex++) {
                    Job job = jobs.get(jobIndex);
                if (job == null) {
                    continue; // Skip null jobs
                }
                
                        List<String> artifacts = job.getArtifacts();
                if (artifacts == null) {
                    continue; // Skip jobs without artifacts
                }
                
                            // Validate that artifacts is a list with at least one element
                            if (artifacts.isEmpty()) {
                                int artifactsLine = getJobFieldLine(job.getName(), "artifacts");
                                ValidationError error = new ValidationError(
                                    filename, artifactsLine, 1,
                                    "job `" + job.getName() + "` has empty `artifacts` list. Must contain at least one specification",
                                    ValidationError.ErrorType.INVALID_VALUE
                                );
                                errors.add(error);
                    continue;
                }
                
                                // Validate each artifact specification
                validateArtifactSpecifications(job, artifacts, patternValidator, errors);
            }
        }

        return errors;
    }

    /**
     * Validates individual artifact specifications for a job.
     * This method is extracted to reduce nesting depth.
     */
    private void validateArtifactSpecifications(Job job, List<String> artifacts,
            ArtifactPatternValidator patternValidator, List<ValidationError> errors) {
                                for (int artifactIndex = 0; artifactIndex < artifacts.size(); artifactIndex++) {
                                    String artifact = artifacts.get(artifactIndex);
                                    if (artifact == null || artifact.trim().isEmpty()) {
                                        int artifactsLine = getJobFieldLine(job.getName(), "artifacts");
                                        ValidationError error = new ValidationError(
                                            filename, artifactsLine, 1,
                                            "job `" + job.getName() + "` has empty artifact specification at index " + artifactIndex,
                                            ValidationError.ErrorType.INVALID_VALUE
                                        );
                                        errors.add(error);
                continue;
            }
            
                                        // Validate pattern syntax
                                        ValidationResult<Void> patternResult = patternValidator.validatePattern(artifact);
                                        if (!patternResult.isValid()) {
                                            int artifactsLine = getJobFieldLine(job.getName(), "artifacts");
                                            for (ValidationError patternError : patternResult.getErrors()) {
                                                ValidationError error = new ValidationError(
                                                    filename, artifactsLine, 1,
                                                    "job `" + job.getName() + "` has invalid artifact pattern `" + artifact + "`: " + patternError.getMessage(),
                                                    ValidationError.ErrorType.INVALID_VALUE
                                                );
                                                errors.add(error);
                                            }
                                        }
                                    }
    }
}
