package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Utility class for parsing YAML configuration files.
 * Handles YAML parsing and provides error reporting with line/column information.
 */
public class YamlParser {
    
    private static final Logger logger = LoggerFactory.getLogger(YamlParser.class);
    
    private final ObjectMapper yamlMapper;
    
    /**
     * Default constructor.
     */
    public YamlParser() {
        this.yamlMapper = new ObjectMapper(new YAMLFactory());
    }
    
    /**
     * Parses a YAML file and returns a PipelineConfiguration object.
     *
     * @param filePath the path to the YAML file
     * @return a ParseResult containing the parsed configuration or errors
     */
    public ParseResult<PipelineConfiguration> parseFile(String filePath) {
        ValidationResult validationResult = new ValidationResult(filePath);
        
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                validationResult.addError(0, 0, "File does not exist: " + filePath, 
                                        com.company.cicd.common.validation.ErrorType.FILE_ERROR);
                return new ParseResult<>(null, validationResult);
            }
            
            if (!file.canRead()) {
                validationResult.addError(0, 0, "Cannot read file: " + filePath, 
                                        com.company.cicd.common.validation.ErrorType.FILE_ERROR);
                return new ParseResult<>(null, validationResult);
            }
            
            // Read file content for line tracking
            List<String> lines = Files.readAllLines(Path.of(filePath));
            
            // Parse YAML
            PipelineConfiguration config = yamlMapper.readValue(file, PipelineConfiguration.class);
            
            if (config == null) {
                validationResult.addError(0, 0, "Failed to parse YAML file", 
                                        com.company.cicd.common.validation.ErrorType.PARSE_ERROR);
                return new ParseResult<>(null, validationResult);
            }
            
            logger.debug("Successfully parsed YAML file: {}", filePath);
            return new ParseResult<>(config, validationResult);
            
        } catch (IOException e) {
            logger.error("Error parsing YAML file: {}", filePath, e);
            
            // Try to extract line information from the error message
            int lineNumber = extractLineNumber(e.getMessage());
            int columnNumber = extractColumnNumber(e.getMessage());
            
            String errorMessage = "Failed to parse YAML file: " + e.getMessage();
            validationResult.addError(lineNumber, columnNumber, errorMessage, 
                                    com.company.cicd.common.validation.ErrorType.PARSE_ERROR);
            
            return new ParseResult<>(null, validationResult);
        }
    }
    
    /**
     * Parses YAML content from a string.
     *
     * @param yamlContent the YAML content as a string
     * @param filePath the file path for error reporting (can be a virtual path)
     * @return a ParseResult containing the parsed configuration or errors
     */
    public ParseResult<PipelineConfiguration> parseContent(String yamlContent, String filePath) {
        ValidationResult validationResult = new ValidationResult(filePath);
        
        try {
            PipelineConfiguration config = yamlMapper.readValue(yamlContent, PipelineConfiguration.class);
            
            if (config == null) {
                validationResult.addError(0, 0, "Failed to parse YAML content", 
                                        com.company.cicd.common.validation.ErrorType.PARSE_ERROR);
                return new ParseResult<>(null, validationResult);
            }
            
            logger.debug("Successfully parsed YAML content for file: {}", filePath);
            return new ParseResult<>(config, validationResult);
            
        } catch (IOException e) {
            logger.error("Error parsing YAML content for file: {}", filePath, e);
            
            // Try to extract line information from the error message
            int lineNumber = extractLineNumber(e.getMessage());
            int columnNumber = extractColumnNumber(e.getMessage());
            
            String errorMessage = "Failed to parse YAML content: " + e.getMessage();
            validationResult.addError(lineNumber, columnNumber, errorMessage, 
                                    com.company.cicd.common.validation.ErrorType.PARSE_ERROR);
            
            return new ParseResult<>(null, validationResult);
        }
    }
    
    /**
     * Extracts line number from error message if available.
     *
     * @param errorMessage the error message
     * @return the line number, or 0 if not found
     */
    private int extractLineNumber(String errorMessage) {
        if (errorMessage == null) {
            return 0;
        }
        
        // Look for patterns like "line 5" or "at line 5"
        String[] patterns = {"line ", "at line ", "line:"};
        for (String pattern : patterns) {
            int index = errorMessage.toLowerCase().indexOf(pattern);
            if (index != -1) {
                try {
                    String numberPart = errorMessage.substring(index + pattern.length()).trim();
                    // Extract just the number part
                    StringBuilder number = new StringBuilder();
                    for (char c : numberPart.toCharArray()) {
                        if (Character.isDigit(c)) {
                            number.append(c);
                        } else {
                            break;
                        }
                    }
                    if (number.length() > 0) {
                        return Integer.parseInt(number.toString());
                    }
                } catch (NumberFormatException e) {
                    // Ignore and continue
                }
            }
        }
        
        return 0;
    }
    
    /**
     * Extracts column number from error message if available.
     *
     * @param errorMessage the error message
     * @return the column number, or 0 if not found
     */
    private int extractColumnNumber(String errorMessage) {
        if (errorMessage == null) {
            return 0;
        }
        
        // Look for patterns like "column 10" or "at column 10"
        String[] patterns = {"column ", "at column ", "column:"};
        for (String pattern : patterns) {
            int index = errorMessage.toLowerCase().indexOf(pattern);
            if (index != -1) {
                try {
                    String numberPart = errorMessage.substring(index + pattern.length()).trim();
                    // Extract just the number part
                    StringBuilder number = new StringBuilder();
                    for (char c : numberPart.toCharArray()) {
                        if (Character.isDigit(c)) {
                            number.append(c);
                        } else {
                            break;
                        }
                    }
                    if (number.length() > 0) {
                        return Integer.parseInt(number.toString());
                    }
                } catch (NumberFormatException e) {
                    // Ignore and continue
                }
            }
        }
        
        return 0;
    }
}
