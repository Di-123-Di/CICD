package com.company.cicd.common.yaml;

import com.company.cicd.common.model.PipelineConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Utility class for parsing YAML files into PipelineConfiguration objects.
 * Uses Jackson YAML for parsing with proper error handling.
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
     * Constructor for dependency injection (useful for testing).
     *
     * @param yamlMapper the ObjectMapper to use
     */
    public YamlParser(ObjectMapper yamlMapper) {
        if (yamlMapper != null) {
            // Create a defensive copy to avoid exposing internal representation
            this.yamlMapper = yamlMapper.copy();
        } else {
            this.yamlMapper = new ObjectMapper(new YAMLFactory());
        }
    }
    
    /**
     * Parses a YAML file into a PipelineConfiguration object.
     *
     * @param filePath the path to the YAML file
     * @return ParseResult containing the parsed configuration or failure information
     */
    public ParseResult<PipelineConfiguration> parseFile(String filePath) {
        try {
            Path path = Path.of(filePath);
            String yamlContent = Files.readString(path);
            return parseYaml(yamlContent);
        } catch (IOException e) {
            logger.error("Failed to read file: {}", filePath, e);
            return new ParseResult<>();
        }
    }
    
    /**
     * Parses YAML content into a PipelineConfiguration object.
     *
     * @param yamlContent the YAML content as a string
     * @return ParseResult containing the parsed configuration or failure information
     */
    public ParseResult<PipelineConfiguration> parseYaml(String yamlContent) {
        try {
            PipelineConfiguration config = yamlMapper.readValue(yamlContent, PipelineConfiguration.class);
            logger.debug("Successfully parsed YAML content");
            return new ParseResult<>(config);
        } catch (Exception e) {
            logger.error("Failed to parse YAML content", e);
            return new ParseResult<>();
        }
    }
}