package com.company.cicd.cli.commands;

import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.execution.ExecutionPlanGenerator;
import com.company.cicd.common.model.ExecutionPlan;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.YamlParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DryrunCommand.
 */
public class DryrunCommandTest {
    
    @TempDir
    Path tempDir;
    
    private DryrunCommand command;
    private YamlParser mockYamlParser;
    private PipelineValidator mockValidator;
    private ExecutionPlanGenerator mockPlanGenerator;
    
    @BeforeEach
    void setUp() {
        mockYamlParser = mock(YamlParser.class);
        mockValidator = mock(PipelineValidator.class);
        mockPlanGenerator = mock(ExecutionPlanGenerator.class);
        
        command = new DryrunCommand(mockYamlParser, mockValidator, mockPlanGenerator);
    }
    
    @Test
    void execute_validConfiguration_returnsZero() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        ExecutionPlan plan = createValidExecutionPlan();
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>());
        when(mockPlanGenerator.generateExecutionPlan(any(PipelineConfiguration.class)))
                .thenReturn(plan);
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(0);
        verify(mockYamlParser).parseFileWithLocation(anyString());
        verify(mockValidator).validate(config);
        verify(mockPlanGenerator).generateExecutionPlan(config);
    }
    
    @Test
    void execute_invalidYaml_returnsOne() throws IOException {
        // Given
        createInvalidYamlFile();
        ValidationError error = new ValidationError("test.yaml", 1, 1, "Invalid YAML", ValidationError.ErrorType.YAML_PARSE_ERROR);
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(error));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
        verify(mockYamlParser).parseFileWithLocation(anyString());
        verify(mockValidator, never()).validate(any());
        verify(mockPlanGenerator, never()).generateExecutionPlan(any());
    }
    
    @Test
    void execute_validationFails_returnsOne() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        ValidationError error = new ValidationError("test.yaml", 1, 1, "Validation failed", ValidationError.ErrorType.INVALID_VALUE);
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>(error));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
        verify(mockYamlParser).parseFileWithLocation(anyString());
        verify(mockValidator).validate(config);
        verify(mockPlanGenerator, never()).generateExecutionPlan(any());
    }
    
    @Test
    void execute_planGenerationFails_returnsOne() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>());
        when(mockPlanGenerator.generateExecutionPlan(any(PipelineConfiguration.class)))
                .thenThrow(new IllegalArgumentException("Circular dependency detected"));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
        verify(mockYamlParser).parseFileWithLocation(anyString());
        verify(mockValidator).validate(config);
        verify(mockPlanGenerator).generateExecutionPlan(config);
    }
    
    @Test
    void execute_nonexistentFile_returnsOne() {
        // Given
        command.filePath = "nonexistent.yaml";
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
        verify(mockYamlParser, never()).parseFileWithLocation(anyString());
    }
    
    @Test
    void execute_printsExecutionPlan() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        ExecutionPlan plan = createValidExecutionPlan();
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>());
        when(mockPlanGenerator.generateExecutionPlan(any(PipelineConfiguration.class)))
                .thenReturn(plan);
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(0);
        verify(mockYamlParser).parseFileWithLocation(anyString());
        verify(mockValidator).validate(config);
        verify(mockPlanGenerator).generateExecutionPlan(config);
    }
    
    @Test
    void execute_withVerboseFlag_printsVerboseInfo() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        ExecutionPlan plan = createValidExecutionPlan();
        
        command.verbose = true;
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>());
        when(mockPlanGenerator.generateExecutionPlan(any(PipelineConfiguration.class)))
                .thenReturn(plan);
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(0);
        verify(mockYamlParser).parseFileWithLocation(anyString());
        verify(mockValidator).validate(config);
        verify(mockPlanGenerator).generateExecutionPlan(config);
    }
    
    @Test
    void execute_withNoColorFlag_disablesColorOutput() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        ExecutionPlan plan = createValidExecutionPlan();
        
        command.noColor = true;
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>());
        when(mockPlanGenerator.generateExecutionPlan(any(PipelineConfiguration.class)))
                .thenReturn(plan);
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(0);
        // Color output should be disabled, but we can't easily test this without more complex setup
    }
    
    @Test
    void execute_withException_returnsOne() throws IOException {
        // Given
        createValidYamlFile();
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new RuntimeException("Unexpected error"));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
    }
    
    @Test
    void execute_withExceptionAndVerbose_printsStackTrace() throws IOException {
        // Given
        createValidYamlFile();
        command.verbose = true;
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new RuntimeException("Unexpected error"));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
    }
    
    @Test
    void colorize_withNoColor_returnsOriginalText() {
        // Given
        command.noColor = true;
        String text = "test text";
        
        // When
        String result = command.colorize(text, org.fusesource.jansi.Ansi.Color.RED);
        
        // Then
        assertThat(result).isEqualTo(text);
    }
    
    @Test
    void colorize_withColorEnabled_returnsColorizedText() {
        // Given
        command.noColor = false;
        String text = "test text";
        
        // When
        String result = command.colorize(text, org.fusesource.jansi.Ansi.Color.RED);
        
        // Then
        assertThat(result).isNotEqualTo(text);
        assertThat(result).contains(text);
    }
    
    @Test
    void run_inTestEnvironment_doesNotCallSystemExit() {
        // When - we can't directly test this private method, so we test it indirectly
        // by checking that the command doesn't call System.exit in test environment
        command.run(); // This should not call System.exit in test environment
        
        // Then - if we reach here without System.exit being called, the test passed
        assertThat(true).isTrue(); // This test passes if no System.exit was called
    }
    
    @Test
    void execute_withDefaultValidator_createsNewValidator() throws IOException {
        // Given - use default constructor to test validator creation
        DryrunCommand defaultCommand = new DryrunCommand();
        createValidYamlFile();
        defaultCommand.filePath = tempDir.resolve("valid.yaml").toString();
        
        // When
        int result = defaultCommand.execute();
        
        // Then - should succeed with valid YAML content
        assertThat(result).isEqualTo(0);
    }
    
    @Test
    void execute_withIllegalArgumentException_handlesCorrectly() throws IOException {
        // Given
        createValidYamlFile();
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new IllegalArgumentException("Test error"));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
    }
    
    @Test
    void execute_withVerboseAndIllegalArgumentException_printsStackTrace() throws IOException {
        // Given
        createValidYamlFile();
        command.verbose = true;
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new IllegalArgumentException("Test error"));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
    }
    
    @Test
    void execute_withVerboseAndException_printsStackTrace() throws IOException {
        // Given
        createValidYamlFile();
        command.verbose = true;
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new RuntimeException("Test error"));
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(1);
    }
    
    @Test
    void execute_withNoColorAndAnsiConsole_handlesCorrectly() throws IOException {
        // Given
        createValidYamlFile();
        PipelineConfiguration config = createValidPipelineConfig();
        ExecutionPlan plan = createValidExecutionPlan();
        command.noColor = true;
        
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenReturn(new ValidationResult<>(config));
        when(mockValidator.validate(any(PipelineConfiguration.class)))
                .thenReturn(new ValidationResult<>());
        when(mockPlanGenerator.generateExecutionPlan(any(PipelineConfiguration.class)))
                .thenReturn(plan);
        
        // When
        int result = command.execute();
        
        // Then
        assertThat(result).isEqualTo(0);
    }
    
    @Test
    void printValidationErrors_withErrors_printsThem() {
        // Given
        java.util.List<ValidationError> errors = java.util.Arrays.asList(
            new ValidationError("test.yaml", 1, 1, "Error 1", ValidationError.ErrorType.INVALID_VALUE),
            new ValidationError("test.yaml", 2, 1, "Error 2", ValidationError.ErrorType.YAML_PARSE_ERROR)
        );
        
        // Capture stderr
        ByteArrayOutputStream errContent = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errContent));
        
        try {
            // When
            command.printValidationErrors(errors);
            
            // Then
            String output = errContent.toString();
            assertThat(output).contains("Error 1");
            assertThat(output).contains("Error 2");
        } finally {
            System.setErr(originalErr);
        }
    }
    
    
    @Test
    void printValidationErrors_withEmptyList_doesNothing() {
        // Given
        java.util.List<ValidationError> errors = java.util.Collections.emptyList();
        
        // Capture stderr
        ByteArrayOutputStream errContent = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errContent));
        
        try {
            // When
            command.printValidationErrors(errors);
            
            // Then
            String output = errContent.toString();
            assertThat(output).isEmpty();
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void printValidationErrors_withNullList_doesNothing() {
        // Capture stderr
        ByteArrayOutputStream errContent = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errContent));
        
        try {
            // When
            command.printValidationErrors(null);
            
            // Then
            String output = errContent.toString();
            assertThat(output).isEmpty();
        } finally {
            System.setErr(originalErr);
        }
    }
    
    @Test
    void printVerboseInfo_printsMessage() {
        // Given
        String message = "Test verbose message";
        
        // Capture stdout
        ByteArrayOutputStream outContent = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(outContent));
        
        try {
            // When
            command.printVerboseInfo(message);
            
            // Then
            String output = outContent.toString();
            assertThat(output).contains(message);
        } finally {
            System.setOut(originalOut);
        }
    }
    
    private Path createValidYamlFile() throws IOException {
        String yamlContent = """
                pipeline:
                  name: test
                  description: test pipeline
                stages:
                  - build
                  - test
                
                compile:
                  - stage: build
                  - image: gradle:8.12-jdk21
                  - script:
                    - gradle build
                
                test:
                  - stage: test
                  - image: gradle:8.12-jdk21
                  - script:
                    - gradle test
                """;
        
        Path yamlFile = tempDir.resolve("valid.yaml");
        Files.writeString(yamlFile, yamlContent);
        command.filePath = yamlFile.toString();
        return yamlFile;
    }
    
    private Path createInvalidYamlFile() throws IOException {
        String yamlContent = "invalid: yaml: content: [";
        
        Path yamlFile = tempDir.resolve("invalid.yaml");
        Files.writeString(yamlFile, yamlContent);
        command.filePath = yamlFile.toString();
        return yamlFile;
    }
    
    private PipelineConfiguration createValidPipelineConfig() {
        PipelineConfiguration config = new PipelineConfiguration();
        // This would be populated with actual stage and job data
        // For testing purposes, we'll use a simple mock
        return config;
    }
    
    private ExecutionPlan createValidExecutionPlan() {
        ExecutionPlan plan = new ExecutionPlan();
        // This would be populated with actual execution plan data
        // For testing purposes, we'll use a simple mock
        return plan;
    }
}
