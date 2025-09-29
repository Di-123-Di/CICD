package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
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
        this.yamlFactory = (YAMLFactory) this.yamlMapper.getFactory();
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
        try {
            // Parse using YAMLParser to get location information
            YAMLParser parser = yamlFactory.createParser(yamlContent);
            PipelineConfiguration config = yamlMapper.readValue(parser, PipelineConfiguration.class);
            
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
}
