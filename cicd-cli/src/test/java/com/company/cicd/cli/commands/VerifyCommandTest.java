package com.company.cicd.cli.commands;

import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.ParseResult;
import com.company.cicd.common.yaml.YamlParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for VerifyCommand.
 * Tests the CLI command functionality and output formatting.
 */
@ExtendWith(MockitoExtension.class)
class VerifyCommandTest {
    
    @Mock
    private YamlParser yamlParser;
    
    @Mock
    private PipelineValidator validator;
    
    private VerifyCommand verifyCommand;
    private ByteArrayOutputStream outputStream;
    private ByteArrayOutputStream errorStream;
    private PrintStream originalOut;
    private PrintStream originalErr;
    
    @BeforeEach
    void setUp() {
        verifyCommand = new VerifyCommand(yamlParser, validator);
        outputStream = new ByteArrayOutputStream();
        errorStream = new ByteArrayOutputStream();
        originalOut = System.out;
        originalErr = System.err;
        System.setOut(new PrintStream(outputStream));
        System.setErr(new PrintStream(errorStream));
    }
    
    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }
    
    @Test
    void run_WithValidConfiguration_ShouldPrintSuccess() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        ParseResult<PipelineConfiguration> parseResult = new ParseResult<>(config, new ValidationResult("test.yaml"));
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        when(yamlParser.parseFile(anyString())).thenReturn(parseResult);
        when(validator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String output = outputStream.toString();
        assertThat(output).contains("✓ Pipeline configuration is valid");
    }
    
    @Test
    void run_WithParseError_ShouldPrintError() {
        // Given
        ValidationResult parseValidationResult = new ValidationResult("test.yaml");
        parseValidationResult.addError(1, 5, "Invalid YAML syntax", com.company.cicd.common.validation.ErrorType.PARSE_ERROR);
        ParseResult<PipelineConfiguration> parseResult = new ParseResult<>(null, parseValidationResult);
        
        when(yamlParser.parseFile(anyString())).thenReturn(parseResult);
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String errorOutput = errorStream.toString();
        assertThat(errorOutput).contains("Error: Failed to parse YAML file");
        assertThat(errorOutput).contains("test.yaml:1:5: Invalid YAML syntax");
    }
    
    @Test
    void run_WithValidationError_ShouldPrintError() {
        // Given
        PipelineConfiguration config = new PipelineConfiguration();
        ParseResult<PipelineConfiguration> parseResult = new ParseResult<>(config, new ValidationResult("test.yaml"));
        ValidationResult validationResult = new ValidationResult("test.yaml");
        validationResult.addError(2, 10, "Duplicate stage name: build", com.company.cicd.common.validation.ErrorType.DUPLICATE_VALUE);
        
        when(yamlParser.parseFile(anyString())).thenReturn(parseResult);
        when(validator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String errorOutput = errorStream.toString();
        assertThat(errorOutput).contains("Error: Pipeline configuration validation failed");
        assertThat(errorOutput).contains("test.yaml:2:10: Duplicate stage name: build");
        assertThat(errorOutput).contains("Validation failed with 1 error(s)");
    }
    
    @Test
    void run_WithVerboseMode_ShouldPrintAdditionalInfo() {
        // Given
        verifyCommand.verbose = true;
        PipelineConfiguration config = new PipelineConfiguration();
        ParseResult<PipelineConfiguration> parseResult = new ParseResult<>(config, new ValidationResult("test.yaml"));
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        when(yamlParser.parseFile(anyString())).thenReturn(parseResult);
        when(validator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String output = outputStream.toString();
        assertThat(output).contains("Verifying pipeline configuration file:");
        assertThat(output).contains("Validation Summary:");
        assertThat(output).contains("File:");
        assertThat(output).contains("Status: Valid");
        assertThat(output).contains("Errors: 0");
    }
    
    @Test
    void run_WithNoColorMode_ShouldNotUseAnsiCodes() {
        // Given
        verifyCommand.noColor = true;
        PipelineConfiguration config = new PipelineConfiguration();
        ParseResult<PipelineConfiguration> parseResult = new ParseResult<>(config, new ValidationResult("test.yaml"));
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        when(yamlParser.parseFile(anyString())).thenReturn(parseResult);
        when(validator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String output = outputStream.toString();
        // Should not contain ANSI escape codes
        assertThat(output).doesNotContain("\u001B[");
        assertThat(output).contains("Pipeline configuration is valid");
    }
    
    @Test
    void run_WithNonExistentFile_ShouldPrintError() {
        // Given
        when(yamlParser.parseFile(anyString())).thenThrow(new IllegalArgumentException("File does not exist: nonexistent.yaml"));
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String errorOutput = errorStream.toString();
        assertThat(errorOutput).contains("Error: Unexpected error occurred: File does not exist: nonexistent.yaml");
    }
    
    @Test
    void run_WithExceptionInVerboseMode_ShouldPrintStackTrace() {
        // Given
        verifyCommand.verbose = true;
        RuntimeException exception = new RuntimeException("Test exception");
        when(yamlParser.parseFile(anyString())).thenThrow(exception);
        
        // When
        try {
            verifyCommand.run();
        } catch (SecurityException e) {
            // Expected due to System.exit() call
        }
        
        // Then
        String errorOutput = errorStream.toString();
        assertThat(errorOutput).contains("Error: Unexpected error occurred: Test exception");
        assertThat(errorOutput).contains("java.lang.RuntimeException: Test exception");
    }
}
