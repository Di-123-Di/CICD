package com.company.cicd.cli.commands;

import com.company.cicd.cli.dto.JobExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionResponse;
import com.company.cicd.cli.service.PipelineServiceClient;
import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.execution.ExecutionPlanGenerator;
import com.company.cicd.common.model.*;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.YamlParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for RunCommand.
 */
class RunCommandTest {

    private RunCommand runCommand;
    private YamlParser mockYamlParser;
    private PipelineValidator mockValidator;
    private ExecutionPlanGenerator mockPlanGenerator;
    private PipelineServiceClient mockServiceClient;

    @BeforeEach
    void setUp() {
        runCommand = new RunCommand();
        mockYamlParser = mock(YamlParser.class);
        mockValidator = mock(PipelineValidator.class);
        mockPlanGenerator = mock(ExecutionPlanGenerator.class);
        mockServiceClient = mock(PipelineServiceClient.class);
    }

    @Test
    void testDefaultConstructor() {
        // Act
        RunCommand command = new RunCommand();

        // Assert
        assertNotNull(command);
    }

    @Test
    void testConstructorWithDependencyInjection() {
        // Act
        RunCommand command = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);

        // Assert
        assertNotNull(command);
    }

    @Test
    void testColorize_WithColorEnabled_ReturnsColoredText() {
        // Arrange
        runCommand.noColor = false;
        String text = "Test message";

        // Act
        String result = runCommand.colorize(text, org.fusesource.jansi.Ansi.Color.RED);

        // Assert
        assertTrue(result.contains("Test message"));
        assertTrue(result.contains("\u001B[31m")); // Red color code
    }

    @Test
    void testColorize_WithColorDisabled_ReturnsPlainText() {
        // Arrange
        runCommand.noColor = true;
        String text = "Test message";

        // Act
        String result = runCommand.colorize(text, org.fusesource.jansi.Ansi.Color.RED);

        // Assert
        assertEquals(text, result);
    }

    @Test
    void testPrintValidationErrors_WithNullErrors_DoesNothing() {
        // Act & Assert - should not throw exception
        runCommand.printValidationErrors(null);
    }

    @Test
    void testPrintValidationErrors_WithEmptyErrors_DoesNothing() {
        // Act & Assert - should not throw exception
        runCommand.printValidationErrors(new ArrayList<>());
    }

    @Test
    void testPrintValidationErrors_WithErrors_PrintsErrors() {
        // Arrange
        List<ValidationError> errors = new ArrayList<>();
        ValidationError error1 = new ValidationError("test.yaml", 1, 1, "Error message 1",
                ValidationError.ErrorType.INVALID_VALUE);
        ValidationError error2 = new ValidationError("test.yaml", 2, 1, "Error message 2",
                ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
        errors.add(error1);
        errors.add(error2);

        // Act & Assert - should not throw exception
        runCommand.printValidationErrors(errors);
    }

    @Test
    void testPrintVerboseInfo_PrintsMessage() {
        // Act & Assert - should not throw exception
        runCommand.printVerboseInfo("Test verbose message");
    }

    @Test
    void testExecute_WithFileOption_ResolvesFilePath(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\n  description: test pipeline\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");
        config.setDescription("test pipeline");

        // Set up stages with jobs
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("test");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecute_WithParseError_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("invalid-pipeline.yaml");
        Files.write(testFile, "invalid: yaml: content: [".getBytes());

        runCommand.filePath = testFile.toString();
        runCommand.pipelineName = null;

        // Mock parsing failure
        ValidationError error = new ValidationError("invalid-pipeline.yaml", 1, 1, "Invalid YAML syntax",
                ValidationError.ErrorType.YAML_PARSE_ERROR);
        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(error);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithValidationError_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        runCommand.filePath = testFile.toString();
        runCommand.pipelineName = null;

        // Mock successful parsing but validation failure
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationError validationError = new ValidationError("test-pipeline.yaml", 1, 1, "Missing required jobs",
                ValidationError.ErrorType.MISSING_REQUIRED_FIELD);
        ValidationResult<Void> validationResult = new ValidationResult<>(validationError);
        when(mockValidator.validate(any())).thenReturn(validationResult);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithEmptyExecutionPlan_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation but empty execution plan
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        ExecutionPlan emptyExecutionPlan = new ExecutionPlan();
        emptyExecutionPlan.setStages(new ArrayList<>());

        when(mockPlanGenerator.generateExecutionPlan(any())).thenReturn(emptyExecutionPlan);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithFileNotFound_ReturnsErrorCode() {
        // Arrange
        runCommand.filePath = "nonexistent-file.yaml";
        runCommand.pipelineName = null;

        // Act
        int result = runCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithPipelineName_ResolvesFromPipelinesDir(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        Path pipelineFile = pipelinesDir.resolve("test-pipeline.yaml");
        Files.write(pipelineFile,
                "pipeline:\n  name: test-pipeline\n  description: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Change working directory to tempDir for .pipelines resolution
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test-pipeline");
        config.setDescription("test");

        // Set up stages with jobs
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service response - async execution returns immediately with run number
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER"); // Initial status for async execution
        mockResponse.setPipelineName("test-pipeline");
        mockResponse.setRunNumber(1); // Run number is returned immediately

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                    mockServiceClient);
            testCommand.pipelineName = "test-pipeline";
            testCommand.filePath = null;

            // Act
            int result = testCommand.execute();

            // Assert
            assertEquals(0, result);
            // Verify that getExecutionStatus is NOT called (async execution doesn't poll)
            verify(mockServiceClient, never()).getExecutionStatus(anyString());
        } finally {
            // Restore original working directory
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecute_WithPipelineNameNotFound_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        Path pipelineFile = pipelinesDir.resolve("other-pipeline.yaml");
        Files.write(pipelineFile,
                "pipeline:\n  name: other-pipeline\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());
        runCommand.pipelineName = "nonexistent-pipeline";
        runCommand.filePath = null; // Mock parsing for the existing file
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("other-pipeline");

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                mockServiceClient);
        testCommand.pipelineName = "nonexistent-pipeline";
        testCommand.filePath = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithNoPipelinesDir_ReturnsErrorCode(@TempDir Path tempDir) {
        // Arrange runCommand.pipelineName = "test-pipeline";
        runCommand.filePath = null; // Act
        int result = runCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithEmptyPipelinesDir_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        runCommand.pipelineName = "test-pipeline";
        runCommand.filePath = null; // Act
        int result = runCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithVerboseMode_ShowsVerboseOutput(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        runCommand.filePath = testFile.toString();
        runCommand.pipelineName = null;
        runCommand.verbose = true;

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set up stages with jobs
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("test");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecute_WithNoColorMode_DisablesColorOutput(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        runCommand.filePath = testFile.toString();
        runCommand.pipelineName = null;
        runCommand.noColor = true;

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set up stages with jobs
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("test");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.noColor = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecute_WithServiceUnhealthy_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set up stages with jobs
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service is not healthy
        when(mockServiceClient.isHealthy()).thenReturn(false);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithNullServiceResponse_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set up stages with jobs
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service returns null response
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(), any(), any(), any())).thenReturn(null);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithIllegalArgumentException_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        // Mock validation throws IllegalArgumentException
        when(mockValidator.validate(any())).thenThrow(new IllegalArgumentException("Invalid configuration"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithIllegalArgumentExceptionVerbose_PrintsStackTrace(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        // Mock validation throws IllegalArgumentException
        when(mockValidator.validate(any())).thenThrow(new IllegalArgumentException("Invalid configuration"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithUnexpectedException_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock parsing throws generic exception
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new RuntimeException("Unexpected error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithUnexpectedExceptionVerbose_PrintsStackTrace(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock parsing throws generic exception
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new RuntimeException("Unexpected error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithResponseMessage_PrintsMessage(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setMessage("Pipeline completed with custom message");
        mockResponse.setPipelineName("test");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecute_AsyncExecution_ReturnsImmediately(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setExecutionId("test-execution-id");
        response.setStatus("READY_FOR_DOCKER");
        response.setPipelineName("test");
        response.setRunNumber(2);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(response);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
        // Verify that getExecutionStatus is NOT called (async execution doesn't poll)
        verify(mockServiceClient, never()).getExecutionStatus(anyString());
    }

    @Test
    void testExecute_AsyncExecutionWithRunNumber_ReturnsSuccess(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setExecutionId("test-execution-id");
        response.setStatus("READY_FOR_DOCKER");
        response.setPipelineName("test");
        response.setRunNumber(3);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(response);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecute_WithFailedStatus_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service response with FAILED status (request error)
        PipelineExecutionResponse failedResponse = new PipelineExecutionResponse();
        failedResponse.setExecutionId("test-execution-id");
        failedResponse.setStatus("FAILED");
        failedResponse.setPipelineName("test");
        failedResponse.setMessage("Invalid request");

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(failedResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithErrorStatus_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service response with ERROR status (request error)
        PipelineExecutionResponse errorResponse = new PipelineExecutionResponse();
        errorResponse.setExecutionId("test-execution-id");
        errorResponse.setStatus("ERROR");
        errorResponse.setPipelineName("test");
        errorResponse.setMessage("Internal server error");

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(errorResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_AsyncExecution_ReturnsRunNumber(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service async response - returns immediately with run number
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setExecutionId("test-execution-id");
        response.setStatus("READY_FOR_DOCKER");
        response.setPipelineName("test");
        response.setRunNumber(5);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(response);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
        // Verify that getExecutionStatus is NOT called (async execution doesn't poll)
        verify(mockServiceClient, never()).getExecutionStatus(anyString());
    }

    @Test
    void testExecute_WithIOExceptionDuringServiceCall_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock IOException when calling Pipeline Service
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new IOException("Network error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithIOExceptionDuringServiceCallVerbose_PrintsStackTrace(@TempDir Path tempDir)
            throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock IOException when calling Pipeline Service
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new IOException("Network error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithGenericExceptionDuringServiceCall_ReturnsErrorCode(@TempDir Path tempDir)
            throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock generic exception when calling Pipeline Service
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new RuntimeException("Unexpected error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithInternalError_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock Pipeline Service response with missing run number (internal error)
        PipelineExecutionResponse errorResponse = new PipelineExecutionResponse();
        errorResponse.setExecutionId("test-execution-id");
        errorResponse.setStatus("READY_FOR_DOCKER");
        errorResponse.setPipelineName("test");
        // runNumber is null - indicates internal error

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(errorResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
        // Verify that getExecutionStatus is NOT called (async execution doesn't poll)
        verify(mockServiceClient, never()).getExecutionStatus(anyString());
    }

    @Test
    void testExecute_WithVerboseModeAndException_PrintsStackTrace(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock IOException when calling Pipeline Service
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new IOException("Network error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithException_HandlesException(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock RuntimeException when calling Pipeline Service
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new RuntimeException("Unexpected error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecute_WithVerboseModeAndGenericException_PrintsStackTrace(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Mock successful parsing and validation
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");

        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);

        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        // Mock RuntimeException when calling Pipeline Service
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new RuntimeException("Unexpected error"));

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }
}
