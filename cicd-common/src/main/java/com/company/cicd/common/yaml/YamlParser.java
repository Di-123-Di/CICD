package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.PipelineWrapper;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.model.Job;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * YAML parser that provides location-aware error reporting.
 * This parser can report line and column information for validation errors.
 */
public class YamlParser {
    
    private static final Logger logger = LoggerFactory.getLogger(YamlParser.class);
    
    private final ObjectMapper yamlMapper;
    private final YAMLFactory yamlFactory;
    
    /**
     * Default constructor.
     */
    public YamlParser() {
        this.yamlFactory = new YAMLFactory();
        this.yamlMapper = new ObjectMapper(yamlFactory);
    }
    
    /**
     * Constructor for dependency injection (useful for testing).
     *
     * @param yamlMapper the ObjectMapper to use
     */
    public YamlParser(ObjectMapper yamlMapper) {
        // Create a defensive copy to avoid exposing internal representation
        this.yamlMapper = yamlMapper.copy();
        com.fasterxml.jackson.core.JsonFactory factory = this.yamlMapper.getFactory();
        if (factory instanceof YAMLFactory) {
            this.yamlFactory = (YAMLFactory) factory;
        } else {
            throw new IllegalArgumentException("ObjectMapper must use YAMLFactory, but got: " + factory.getClass().getName());
        }
    }
    
    /**
     * Parses a YAML file and returns a validation result with location information.
     *
     * @param filePath the path to the YAML file
     * @return ValidationResult containing the parsed configuration or error information
     */
    public ValidationResult<PipelineConfiguration> parseFileWithLocation(String filePath) {
        try {
            Path path = Path.of(filePath);
            String yamlContent = Files.readString(path);
            return parseYamlWithLocation(yamlContent, filePath);
        } catch (IOException e) {
            logger.error("Failed to read file: {}", filePath, e);
            ValidationError error = new ValidationError(
                filePath, 1, 1, 
                "Failed to read file: " + e.getMessage(),
                ValidationError.ErrorType.YAML_PARSE_ERROR
            );
            return new ValidationResult<>(error);
        }
    }
    
    /**
     * Parses YAML content and returns a validation result with location information.
     *
     * @param yamlContent the YAML content as a string
     * @param filename the filename for error reporting
     * @return ValidationResult containing the parsed configuration or error information
     */
    public ValidationResult<PipelineConfiguration> parseYamlWithLocation(String yamlContent, String filename) {
        // Check for duplicate keys in YAML content before parsing
        List<ValidationError> duplicateKeyErrors = checkDuplicateKeys(yamlContent, filename);
        
        try {
            // Parse using YAMLParser to get location information
            YAMLParser parser = yamlFactory.createParser(yamlContent);
            PipelineWrapper wrapper = yamlMapper.readValue(parser, PipelineWrapper.class);
            
            if (wrapper.getPipeline() == null) {
                ValidationError error = new ValidationError(
                    filename, 1, 1,
                    "Missing required field 'pipeline'",
                    ValidationError.ErrorType.YAML_PARSE_ERROR
                );
                return new ValidationResult<>(error);
            }
            
                       // Get the pipeline configuration
                       PipelineConfiguration config = wrapper.getPipeline();
                       
                       // Preserve the original stages order from YAML (as string list) in stagesRaw
                       // This is critical for maintaining the correct stage execution order
                       if (wrapper.getStages() != null && !wrapper.getStages().isEmpty()) {
                           config.setStagesRaw(wrapper.getStages());
                       }
                       
                       // Check if this is the teacher's format (stages as string list, jobs at root level)
                       if (wrapper.getStages() != null && !wrapper.getStages().isEmpty() && 
                           wrapper.getJobs() != null && !wrapper.getJobs().isEmpty()) {
                           // This is the teacher's format: stages as string list, jobs at root level
                           List<Stage> stages = convertJobsToStages(wrapper.getJobs(), wrapper.getStages());
                           config.setStages(stages);
                       } else if (config.getStagesRaw() instanceof List) {
                           // Check if stages is a list of Stage objects
                           List<?> stagesList = (List<?>) config.getStagesRaw();
                           if (!stagesList.isEmpty() && stagesList.get(0) instanceof Stage) {
                               // This is the nested format: stages with embedded jobs
                               // Set stage names for jobs that don't have them
                               for (Stage stage : config.getStages()) {
                                   if (stage.getJobs() != null) {
                                       for (Job job : stage.getJobs()) {
                                           if (job.getStage() == null) {
                                               job.setStage(stage.getName());
                                           }
                                       }
                                   }
                               }
                           }
                       } else if (config.getStages() != null && !config.getStages().isEmpty()) {
                           // This is the nested format: stages with embedded jobs
                           // Set stage names for jobs that don't have them
                           for (Stage stage : config.getStages()) {
                               if (stage.getJobs() != null) {
                                   for (Job job : stage.getJobs()) {
                                       if (job.getStage() == null) {
                                           job.setStage(stage.getName());
                                       }
                                   }
                               }
                           }
                       } else {
                           // Fallback: Extract jobs from the wrapper and convert them to proper Stage/Job objects
                           List<Stage> stages = convertJobsToStages(wrapper.getJobs(), wrapper.getStages());
                           config.setStages(stages);
                       }
            
            // Check for duplicate job names
            List<ValidationError> duplicateErrors = checkDuplicateJobNames(wrapper.getJobs());
            
            // Combine all parsing errors
            List<ValidationError> parsingErrors = new ArrayList<>();
            parsingErrors.addAll(duplicateKeyErrors);
            parsingErrors.addAll(duplicateErrors);
            
            // If there are parsing errors, we still want to continue with validation
            // to catch other types of errors. We'll mark as invalid but still return the config.
            if (!parsingErrors.isEmpty()) {
                // Return the config but mark as invalid due to parsing errors
                // This allows the validator to continue and find additional errors
                return new ValidationResult<>(config, parsingErrors);
            }
            
            logger.debug("Successfully parsed YAML content");
            return new ValidationResult<>(config);
            
        } catch (JsonMappingException e) {
            logger.error("Failed to map YAML content", e);
            return handleMappingException(e, filename);
            
        } catch (JsonProcessingException e) {
            logger.error("Failed to parse YAML content", e);
            return handleProcessingException(e, filename);
            
        } catch (Exception e) {
            logger.error("Unexpected error parsing YAML", e);
            ValidationError error = new ValidationError(
                filename, 1, 1,
                "Unexpected error: " + e.getMessage(),
                ValidationError.ErrorType.YAML_PARSE_ERROR
            );
            return new ValidationResult<>(error);
        }
    }
    
    /**
     * Converts job definitions from the wrapper to proper Stage/Job objects.
     * This method groups jobs by their stage and creates appropriate Stage objects.
     * Supports both teacher's format (jobs as objects) and nested format (jobs as lists).
     */
    private List<Stage> convertJobsToStages(Map<String, Object> jobs, List<String> stageNames) {
        if (jobs == null || jobs.isEmpty()) {
            return new ArrayList<>();
        }

        // Create a map to group jobs by stage
        Map<String, List<Job>> stageJobs = new HashMap<>();

        for (Map.Entry<String, Object> entry : jobs.entrySet()) {
            String jobName = entry.getKey();
            Object jobData = entry.getValue();

            // Handle teacher's format: job is a direct object
            if (jobData instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> jobMap = (Map<String, Object>) jobData;
                
                String stageName = (String) jobMap.get("stage");
                String image = (String) jobMap.get("image");
                Object scriptObj = jobMap.get("script");
                Object needsObj = jobMap.get("needs");
                String workingDirectory = (String) jobMap.get("workingDirectory");
                Object volumeMountsObj = jobMap.get("volumeMounts");
                Object artifactsObj = jobMap.get("artifacts");
                
                List<String> script = null;
                List<String> needs = null;
                Map<String, String> volumeMounts = null;
                List<String> artifacts = null;
                
                if (scriptObj instanceof String) {
                    // Single script command
                    script = List.of((String) scriptObj);
                } else if (scriptObj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> scriptList = (List<String>) scriptObj;
                    script = scriptList;
                }
                
                if (needsObj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> needsList = (List<String>) needsObj;
                    needs = needsList;
                }
                
                if (volumeMountsObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, String> volumeMountsMap = (Map<String, String>) volumeMountsObj;
                    volumeMounts = volumeMountsMap;
                }
                
                if (artifactsObj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> artifactsList = (List<String>) artifactsObj;
                    artifacts = artifactsList;
                }
                
                if (stageName != null) {
                    // Create Job object
                    Job job = new Job(jobName, stageName, script);
                    if (image != null) {
                        job.setImage(image);
                    }
                    if (needs != null) {
                        job.setNeeds(needs);
                    }
                    if (workingDirectory != null) {
                        job.setWorkingDirectory(workingDirectory);
                    }
                    if (volumeMounts != null) {
                        job.setVolumeMounts(volumeMounts);
                    }
                    if (artifacts != null) {
                        job.setArtifacts(artifacts);
                    }

                    // Add to stage
                    stageJobs.computeIfAbsent(stageName, k -> new ArrayList<>()).add(job);
                }
            } else if (jobData instanceof List) {
                // Handle nested format: job is a list (legacy support)
                @SuppressWarnings("unchecked")
                List<Object> jobList = (List<Object>) jobData;

                // Extract job properties
                String stageName = null;
                String image = null;
                List<String> script = null;
                List<String> needs = null;
                List<String> artifacts = null;

                for (Object item : jobList) {
                    if (item instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> jobMap = (Map<String, Object>) item;

                        if (jobMap.containsKey("stage")) {
                            stageName = (String) jobMap.get("stage");
                        }
                        if (jobMap.containsKey("image")) {
                            image = (String) jobMap.get("image");
                        }
                        if (jobMap.containsKey("script")) {
                            Object scriptObj = jobMap.get("script");
                            if (scriptObj instanceof List) {
                                @SuppressWarnings("unchecked")
                                List<String> scriptList = (List<String>) scriptObj;
                                script = scriptList;
                            }
                        }
                        if (jobMap.containsKey("needs")) {
                            Object needsObj = jobMap.get("needs");
                            if (needsObj instanceof List) {
                                @SuppressWarnings("unchecked")
                                List<String> needsList = (List<String>) needsObj;
                                needs = needsList;
                            }
                        }
                        if (jobMap.containsKey("artifacts")) {
                            Object artifactsObj = jobMap.get("artifacts");
                            if (artifactsObj instanceof List) {
                                @SuppressWarnings("unchecked")
                                List<String> artifactsList = (List<String>) artifactsObj;
                                artifacts = artifactsList;
                            }
                        }
                    }
                }

                if (stageName != null) {
                    // Create Job object
                    Job job = new Job(jobName, stageName, script);
                    if (image != null) {
                        job.setImage(image);
                    }
                    if (needs != null) {
                        job.setNeeds(needs);
                    }
                    if (artifacts != null) {
                        job.setArtifacts(artifacts);
                    }

                    // Add to stage
                    stageJobs.computeIfAbsent(stageName, k -> new ArrayList<>()).add(job);
                }
            }
        }

        // Create Stage objects in the order specified in stageNames (YAML-defined order)
        // This ensures stages are created in the correct order, which is important for sequential execution
        List<Stage> stages = new ArrayList<>();
        if (stageNames != null && !stageNames.isEmpty()) {
            // Create stages in YAML-defined order
            for (String stageName : stageNames) {
                List<Job> stageJobList = stageJobs.get(stageName);
                if (stageJobList != null && !stageJobList.isEmpty()) {
                    Stage stage = new Stage(stageName, stageJobList);
                    stages.add(stage);
                }
            }
        } else {
            // Fallback: create stages in the order they appear in stageJobs
            // (This should not happen if YAML parsing is correct, but provides a fallback)
        for (Map.Entry<String, List<Job>> entry : stageJobs.entrySet()) {
            String stageName = entry.getKey();
            List<Job> stageJobList = entry.getValue();
            Stage stage = new Stage(stageName, stageJobList);
            stages.add(stage);
            }
        }

        return stages;
    }
    
    /**
     * Parses YAML content and extracts job positions for better error reporting.
     * This method analyzes the raw YAML content to find line numbers for each job.
     */
    public Map<String, Integer> extractJobPositions(String yamlContent) {
        Map<String, Integer> jobPositions = new HashMap<>();
        String[] lines = yamlContent.split("\n");
        
        String currentJob = null;
        
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmedLine = line.trim();
            
            // Check if this line looks like a job definition (not indented, ends with colon)
            if (!trimmedLine.isEmpty() && !line.startsWith(" ") && !line.startsWith("\t") && 
                trimmedLine.endsWith(":") && !trimmedLine.equals("pipeline:") && !trimmedLine.equals("stages:")) {
                String jobName = trimmedLine.substring(0, trimmedLine.length() - 1).trim();
                // Skip comments
                if (!jobName.startsWith("#")) {
                    currentJob = jobName;
                    jobPositions.put(jobName, i + 1); // Convert to 1-based line number
                }
            } else if (currentJob != null && line.startsWith("  - ") && !trimmedLine.isEmpty()) {
                // Extract field name before the colon, removing the leading dash
                if (trimmedLine.contains(":")) {
                    String fieldName = trimmedLine.split(":")[0].trim();
                    // Remove leading dash if present
                    if (fieldName.startsWith("- ")) {
                        fieldName = fieldName.substring(2).trim();
                    }
                    String key = currentJob + ":" + fieldName;
                    jobPositions.put(key, i + 1);
                }
            }
        }
        
        return jobPositions;
    }
    
    /**
     * Handles JsonMappingException and extracts location information.
     */
    private ValidationResult<PipelineConfiguration> handleMappingException(JsonMappingException e, String filename) {
        JsonLocation location = e.getLocation();
        int line = (int) location.getLineNr();
        int column = (int) location.getColumnNr();
        
        // Extract meaningful error message
        String message = extractMeaningfulMessage(e);
        
        ValidationError error = new ValidationError(
            filename, line, column,
            message,
            ValidationError.ErrorType.YAML_PARSE_ERROR
        );
        
        return new ValidationResult<>(error);
    }
    
    /**
     * Handles JsonProcessingException and extracts location information.
     */
    private ValidationResult<PipelineConfiguration> handleProcessingException(JsonProcessingException e, String filename) {
        JsonLocation location = e.getLocation();
        int line = (int) location.getLineNr();
        int column = (int) location.getColumnNr();
        
        String message = extractMeaningfulMessage(e);
        
        ValidationError error = new ValidationError(
            filename, line, column,
            message,
            ValidationError.ErrorType.YAML_PARSE_ERROR
        );
        
        return new ValidationResult<>(error);
    }
    
    /**
     * Extracts a meaningful error message from Jackson exceptions.
     */
    private String extractMeaningfulMessage(Exception e) {
        String message = e.getMessage();
        
        // Handle null message case first
        if (message == null) {
            return "Unknown parsing error";
        }
        
        // Handle common Jackson error patterns
        if (message.contains("Cannot deserialize value")) {
            return extractTypeMismatchMessage(message);
        } else if (message.contains("Unrecognized field")) {
            return extractUnrecognizedFieldMessage(message);
        } else if (message.contains("Missing required creator property")) {
            return extractMissingFieldMessage(message);
        } else if (message.contains("Unexpected character")) {
            return "Invalid YAML syntax";
        } else if (message.contains("Duplicate key")) {
            return "Duplicate key found";
        }
        
        // Return the original message if no pattern matches
        return message;
    }
    
    /**
     * Extracts type mismatch information from Jackson error messages.
     */
    private String extractTypeMismatchMessage(String message) {
        // Example: "Cannot deserialize value of type `java.lang.String` from String "3": not a valid representation"
        if (message.contains("not a valid representation")) {
            // Try to extract the field name and types
            String[] parts = message.split("from String");
            if (parts.length > 1) {
                String value = parts[1].split(":")[0].trim();
                String typeInfo = parts[0].split("type `")[1].split("`")[0];
                return String.format("wrong type of value given. Expected %s, given %s", typeInfo, value);
            }
        }
        return "Type mismatch error";
    }
    
    /**
     * Extracts unrecognized field information from Jackson error messages.
     */
    private String extractUnrecognizedFieldMessage(String message) {
        // Example: "Unrecognized field "invalidField" (class com.company.cicd.common.model.PipelineConfiguration), not marked as ignorable"
        if (message.contains("Unrecognized field")) {
            String[] parts = message.split("Unrecognized field");
            if (parts.length > 1) {
                String fieldName = parts[1].split("\"")[1];
                return String.format("unrecognized field `%s`", fieldName);
            }
        }
        return "Unrecognized field error";
    }
    
    /**
     * Extracts missing field information from Jackson error messages.
     */
    private String extractMissingFieldMessage(String message) {
        // Example: "Missing required creator property 'name' (index 0)"
        if (message.contains("Missing required creator property")) {
            String[] parts = message.split("'");
            if (parts.length > 1) {
                String fieldName = parts[1];
                return String.format("missing required field `%s`", fieldName);
            }
        }
        return "Missing required field error";
    }
    
    /**
     * Checks for duplicate job names in the YAML content.
     */
    private List<ValidationError> checkDuplicateJobNames(Map<String, Object> jobs) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> seenJobNames = new HashSet<>();
        
        logger.debug("Checking for duplicate job names in {} jobs", jobs.size());
        
        for (Map.Entry<String, Object> entry : jobs.entrySet()) {
            String jobName = entry.getKey();
            logger.debug("Processing job: {}", jobName);
            
            if (!seenJobNames.add(jobName)) {
                // This is a duplicate job name
                logger.debug("Found duplicate job name: {}", jobName);
                int jobLine = 1; // Default line number
                errors.add(new ValidationError(
                    "unknown", jobLine, 1,
                    "duplicate job name `" + jobName + "`",
                    ValidationError.ErrorType.DUPLICATE_NAME
                ));
            }
        }
        
        logger.debug("Found {} duplicate job errors", errors.size());
        return errors;
    }
    
    /**
     * Checks for duplicate keys in YAML content by parsing it line by line.
     */
    private List<ValidationError> checkDuplicateKeys(String yamlContent, String filename) {
        List<ValidationError> errors = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        String[] lines = yamlContent.split("\n");
        
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmedLine = line.trim();
            
            // Check if this is a top-level key (not indented)
            if (!trimmedLine.isEmpty() && !line.startsWith(" ") && !line.startsWith("\t") && 
                trimmedLine.endsWith(":") && !trimmedLine.equals("pipeline:") && !trimmedLine.equals("stages:")) {
                
                String key = trimmedLine.substring(0, trimmedLine.length() - 1).trim();
                if (!key.startsWith("#")) {
                    if (!seenKeys.add(key)) {
                        // This is a duplicate key
                        errors.add(new ValidationError(
                            filename, i + 1, 1,
                            "duplicate job name `" + key + "`",
                            ValidationError.ErrorType.DUPLICATE_NAME
                        ));
                    }
                }
            }
        }
        
        return errors;
    }
}
