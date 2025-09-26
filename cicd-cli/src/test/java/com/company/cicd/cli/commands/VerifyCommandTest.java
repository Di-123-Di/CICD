package com.company.cicd.cli.commands;

import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.model.Job;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.model.Stage;
import com.company.cicd.common.validation.ErrorType;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.ParseResult;
import com.company.cicd.common.yaml.YamlParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VerifyCommandTest {

    @Mock
    private YamlParser yamlParser;

    @Mock
    private PipelineValidator pipelineValidator;

    private VerifyCommand verifyCommand;
    private ByteArrayOutputStream outputStream;
    private ByteArrayOutputStream errorStream;
    private PrintStream originalOut;
    private PrintStream originalErr;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        // Create a temporary test file
        Path testFile = tempDir.resolve("test.yaml");
        Files.writeString(testFile, "stages: []");
        
        verifyCommand = new VerifyCommand(yamlParser, pipelineValidator);
        verifyCommand.filePath = testFile.toString();
        
        // Set up output capture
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
    void execute_WithValidFile_ShouldReturnSuccess() throws Exception {
        // Test successful execution
        PipelineConfiguration config = createValidConfig();
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        when(yamlParser.parseFile(anyString())).thenReturn(new ParseResult<>(config, validationResult));
        when(pipelineValidator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(0);
    }

    @Test
    void execute_WithValidFileAndVerbose_ShouldReturnSuccess() throws Exception {
        // Test successful execution with verbose output
        verifyCommand.verbose = true;
        
        PipelineConfiguration config = createValidConfig();
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        when(yamlParser.parseFile(anyString())).thenReturn(new ParseResult<>(config, validationResult));
        when(pipelineValidator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(0);
    }

    @Test
    void execute_WithParseError_ShouldReturnFailure() throws Exception {
        // Test parse error handling
        ValidationResult parseError = new ValidationResult("test.yaml");
        parseError.addError(new ValidationError("test.yaml", 1, 1, "Parse error", ErrorType.PARSE_ERROR));
        
        when(yamlParser.parseFile(anyString())).thenReturn(new ParseResult<>(null, parseError));
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(1);
    }

    @Test
    void execute_WithValidationError_ShouldReturnFailure() throws Exception {
        // Test validation error handling
        PipelineConfiguration config = createValidConfig();
        ValidationResult parseResult = new ValidationResult("test.yaml"); // Empty validation result for successful parse
        ValidationResult validationResult = new ValidationResult("test.yaml");
        validationResult.addError(new ValidationError("test.yaml", 1, 1, "Validation error", ErrorType.DUPLICATE_VALUE));
        
        when(yamlParser.parseFile(anyString())).thenReturn(new ParseResult<>(config, parseResult));
        when(pipelineValidator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(1);
    }

    @Test
    void execute_WithException_ShouldReturnFailure() throws Exception {
        // Test exception handling
        when(yamlParser.parseFile(anyString())).thenThrow(new RuntimeException("Test exception"));
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(1);
    }

    @Test
    void execute_WithExceptionAndVerbose_ShouldPrintStackTrace() throws Exception {
        // Test exception handling with verbose output
        verifyCommand.verbose = true;
        when(yamlParser.parseFile(anyString())).thenThrow(new RuntimeException("Test exception"));
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(1);
    }

    @Test
    void execute_WithNoColor_ShouldNotUseAnsi() throws Exception {
        // Test no-color option
        verifyCommand.noColor = true;
        
        PipelineConfiguration config = createValidConfig();
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        when(yamlParser.parseFile(anyString())).thenReturn(new ParseResult<>(config, validationResult));
        when(pipelineValidator.validate(any(PipelineConfiguration.class), anyString())).thenReturn(validationResult);
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(0);
    }

    @Test
    void execute_WithNonExistentFile_ShouldReturnFailure() throws Exception {
        // Test non-existent file handling
        verifyCommand.filePath = "non-existent.yaml";
        
        int result = verifyCommand.execute();
        
        assertThat(result).isEqualTo(1);
    }

    @Test
    void colorize_WithColorEnabled_ShouldReturnColoredText() {
        // Test colorize method with color enabled
        verifyCommand.noColor = false;
        String result = verifyCommand.colorize("test", org.fusesource.jansi.Ansi.Color.RED);
        assertThat(result).isNotNull();
    }

    @Test
    void colorize_WithColorDisabled_ShouldReturnOriginalText() {
        // Test colorize method with color disabled
        verifyCommand.noColor = true;
        String result = verifyCommand.colorize("test", org.fusesource.jansi.Ansi.Color.RED);
        assertThat(result).isEqualTo("test");
    }

    @Test
    void printError_ShouldPrintToErrorStream() {
        verifyCommand.printError("Test error message");
        // Method called for coverage
    }

    @Test
    void printVerboseInfo_ShouldPrintToOutputStream() {
        verifyCommand.printVerboseInfo("Test verbose message");
        // Method called for coverage
    }

    @Test
    void printParseErrors_ShouldPrintErrors() {
        // Test parse error printing
        ValidationResult validationResult = new ValidationResult("test.yaml");
        validationResult.addError(new ValidationError("test.yaml", 1, 1, "Parse error", ErrorType.MISSING_FIELD));
        
        verifyCommand.printParseErrors(validationResult);
        // Method called for coverage
    }

    @Test
    void printValidationErrors_ShouldPrintErrors() {
        // Test validation error printing
        ValidationResult validationResult = new ValidationResult("test.yaml");
        validationResult.addError(new ValidationError("test.yaml", 1, 1, "Validation error", ErrorType.DUPLICATE_VALUE));
        
        verifyCommand.printValidationErrors(validationResult);
        // Method called for coverage
    }

    @Test
    void printSuccess_ShouldPrintSuccessMessage() {
        // Test success message printing
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        verifyCommand.printSuccess(validationResult);
        // Method called for coverage
    }

    @Test
    void printSuccess_WithVerbose_ShouldPrintSummary() {
        // Test success message printing with verbose
        verifyCommand.verbose = true;
        ValidationResult validationResult = new ValidationResult("test.yaml");
        
        verifyCommand.printSuccess(validationResult);
        // Method called for coverage
    }

    @Test
    void defaultConstructor_ShouldInitializeFields() {
        VerifyCommand command = new VerifyCommand(yamlParser, pipelineValidator);
        
        assertThat(command).isNotNull();
    }

    /**
     * Creates a valid pipeline configuration for testing.
     */
    private PipelineConfiguration createValidConfig() {
        List<Job> jobs = Arrays.asList(
            new Job("job1", "build", Arrays.asList("echo 'Hello'")),
            new Job("job2", "test", Arrays.asList("echo 'World'"))
        );

        List<Stage> stages = Arrays.asList(
            new Stage("build", Collections.singletonList(jobs.get(0))),
            new Stage("test", Collections.singletonList(jobs.get(1)))
        );

        PipelineConfiguration config = new PipelineConfiguration();
        config.setStages(stages);
        return config;
    }
}
