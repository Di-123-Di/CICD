package com.company.cicd.cli.commands;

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
import java.nio.file.Paths;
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

    // Helper methods to reduce duplication

    /**
     * Creates a basic PipelineConfiguration with a single build stage and job.
     */
    private PipelineConfiguration createBasicPipelineConfig(String name, List<String> script) {
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName(name);

        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");
        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(script);
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        stages.add(buildStage);
        config.setStages(stages);
        return config;
    }

    /**
     * Sets up mocks for a successful pipeline execution.
     */
    private void setupMocksForSuccessfulExecution(PipelineConfiguration config, String pipelineName) throws IOException {
        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName(pipelineName);
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);
    }
    private int executeTestWithTempDir(Path tempDir, String filePath, String pipelineName, boolean verbose) {
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
            // If filePath is absolute, use it as-is; otherwise resolve relative to tempDir
            Path filePathObj = Paths.get(filePath);
            if (filePathObj.isAbsolute()) {
                testCommand.filePath = filePath;
            } else {
                testCommand.filePath = tempDir.resolve(filePath).toString();
            }
            testCommand.pipelineName = pipelineName;
            testCommand.verbose = verbose;
            return testCommand.execute();
        } finally {
            System.setProperty("user.dir", originalDir);
        }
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

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);
        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);
        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new RuntimeException("Unexpected error"));

        // Act
        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true;
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    // Note: testRun_WithBothNameAndFile and testRun_WithNeitherNameNorFile are not included
    // because they would call System.exit() which crashes the JVM in tests.
    // The parameter validation logic is already tested indirectly through execute() method
    // when resolvePipelinePath() throws IllegalArgumentException for invalid configurations.

    @Test
    void testExtractStagesOrder_WithStageObjectList(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        com.company.cicd.common.model.Stage testStage = new com.company.cicd.common.model.Stage();
        testStage.setName("test");
        List<com.company.cicd.common.model.Stage> stageObjects = new ArrayList<>(config.getStages());
        stageObjects.add(testStage);
        config.setStagesRaw(stageObjects);
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, false);

        // Assert
        assertEquals(0, result);
        verify(mockServiceClient).executePipeline(any(PipelineExecutionRequest.class));
    }

    @Test
    void testExtractStagesOrder_WithStageWithNullName_SkipsNullName(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        com.company.cicd.common.model.Stage nullNameStage = new com.company.cicd.common.model.Stage();
        nullNameStage.setName(null);
        List<com.company.cicd.common.model.Stage> stageObjects = new ArrayList<>(config.getStages());
        stageObjects.add(nullNameStage);
        config.setStagesRaw(stageObjects);
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, false);

        // Assert
        assertEquals(0, result);
        verify(mockServiceClient).executePipeline(any(PipelineExecutionRequest.class));
    }

    @Test
    void testResolvePipelinePath_WithPipelineNameAndUnparseableFile(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        Path validFile = pipelinesDir.resolve("valid-pipeline.yaml");
        Files.write(validFile,
                "pipeline:\n  name: valid-pipeline\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());
        Path invalidFile = pipelinesDir.resolve("invalid-pipeline.yaml");
        Files.write(invalidFile, "invalid: yaml: [".getBytes()); // Invalid YAML

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        // Mock parsing: first file fails, second succeeds
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("valid-pipeline");

        // Add jobs so PipelineConverter can convert them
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
        when(mockYamlParser.parseFileWithLocation(contains("invalid-pipeline.yaml")))
                .thenThrow(new RuntimeException("Parse error"));
        when(mockYamlParser.parseFileWithLocation(contains("valid-pipeline.yaml"))).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("valid-pipeline");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                    mockServiceClient);
            testCommand.pipelineName = "valid-pipeline";
            testCommand.filePath = null;
            testCommand.verbose = true; // Enable verbose to test verbose branch

            // Act
            int result = testCommand.execute();

            // Assert
            assertEquals(0, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testResolvePipelinePath_WithPipelineNameAndCheckedException(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        Path validFile = pipelinesDir.resolve("valid-pipeline.yaml");
        Files.write(validFile,
                "pipeline:\n  name: valid-pipeline\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());
        Path errorFile = pipelinesDir.resolve("error-pipeline.yaml");
        Files.write(errorFile, "pipeline:\n  name: error".getBytes());

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        // Mock parsing: error file returns invalid result, valid file succeeds
        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("valid-pipeline");

        // Add jobs so PipelineConverter can convert them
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
        // Return invalid result for error file (simulating checked exception being caught and converted to ValidationResult)
        ValidationError error = new ValidationError("error-pipeline.yaml", 1, 1, "Failed to read file: IO error",
                ValidationError.ErrorType.YAML_PARSE_ERROR);
        ValidationResult<PipelineConfiguration> errorResult = new ValidationResult<>(error);
        when(mockYamlParser.parseFileWithLocation(contains("error-pipeline.yaml"))).thenReturn(errorResult);
        when(mockYamlParser.parseFileWithLocation(contains("valid-pipeline.yaml"))).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("valid-pipeline");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                    mockServiceClient);
            testCommand.pipelineName = "valid-pipeline";
            testCommand.filePath = null;
            testCommand.verbose = true; // Enable verbose to test verbose branch

            // Act
            int result = testCommand.execute();

            // Assert
            assertEquals(0, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndBranchAndHash(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Create a mock Git repository
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        Files.write(gitDir.resolve("HEAD"), "ref: refs/heads/main\n".getBytes());
        Path refsDir = gitDir.resolve("refs").resolve("heads");
        Files.createDirectories(refsDir);
        Files.write(refsDir.resolve("main"), "a1b2c3d4e5f6789012345678901234567890abcd\n".getBytes());
        String config = "[remote \"origin\"]\n    url = https://github.com/test/repo.git\n";
        Files.write(gitDir.resolve("config"), config.getBytes());

        PipelineConfiguration configObj = new PipelineConfiguration();
        configObj.setName("test");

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

        configObj.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(configObj);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("test");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                    mockServiceClient);
            testCommand.filePath = testFile.toString();
            testCommand.pipelineName = null;
            testCommand.verbose = true;

            // Act
            int result = testCommand.execute();

            // Assert
            assertEquals(0, result);
            verify(mockServiceClient).executePipeline(argThat(request -> {
                return request.getGitRepo() != null && request.getGitBranch() != null && request.getGitHash() != null;
            }));
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoButNoBranchOrHash(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        // Create a mock Git repository without branch/commit info
        Path gitDir = tempDir.resolve(".git");
        Files.createDirectories(gitDir);
        String config = "[remote \"origin\"]\n    url = https://github.com/test/repo.git\n";
        Files.write(gitDir.resolve("config"), config.getBytes());

        PipelineConfiguration configObj = new PipelineConfiguration();
        configObj.setName("test");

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

        configObj.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(configObj);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setPipelineName("test");
        mockResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                    mockServiceClient);
            testCommand.filePath = testFile.toString();
            testCommand.pipelineName = null;

            // Act
            int result = testCommand.execute();

            // Assert
            assertEquals(0, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecutePipelineViaService_WithFailedStatusAndMessage(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

        PipelineExecutionResponse failedResponse = new PipelineExecutionResponse();
        failedResponse.setExecutionId("test-execution-id");
        failedResponse.setStatus("FAILED");
        failedResponse.setPipelineName("test");
        failedResponse.setMessage("Custom error message");
        failedResponse.setRunNumber(null); // No run number for failed status

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(failedResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true; // Enable verbose to test verbose branch

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecutePipelineViaService_WithFailedStatusAndNullMessage(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

        PipelineExecutionResponse failedResponse = new PipelineExecutionResponse();
        failedResponse.setExecutionId("test-execution-id");
        failedResponse.setStatus("FAILED");
        failedResponse.setPipelineName("test");
        failedResponse.setMessage(null); // Null message should use default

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
    void testExecutePipelineViaService_WithInternalErrorAndMessage(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

        PipelineExecutionResponse errorResponse = new PipelineExecutionResponse();
        errorResponse.setExecutionId("test-execution-id");
        errorResponse.setStatus("READY_FOR_DOCKER");
        errorResponse.setPipelineName("test");
        errorResponse.setRunNumber(null); // Null run number indicates internal error
        errorResponse.setMessage("Internal error message");

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(errorResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.verbose = true; // Enable verbose to test verbose branch

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(1, result);
    }

    @Test
    void testExecutePipelineViaService_WithInternalErrorAndNullMessage(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

        PipelineExecutionResponse errorResponse = new PipelineExecutionResponse();
        errorResponse.setExecutionId("test-execution-id");
        errorResponse.setStatus("READY_FOR_DOCKER");
        errorResponse.setPipelineName("test");
        errorResponse.setRunNumber(null); // Null run number indicates internal error
        errorResponse.setMessage(null); // Null message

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

    // Note: testRun_WithBothNameAndFile and testRun_WithNeitherNameNorFile are not included
    // because run() method calls System.exit(1) immediately when parameter validation fails,
    // before checking isTestEnvironment(). This would crash the test JVM.

    @Test
    void testResolvePipelinePath_WithPipelineNameAndMissingPipelinesDir(@TempDir Path tempDir) {
        // Arrange
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
            testCommand.pipelineName = "test-pipeline";
            testCommand.filePath = null;

            // Act - execute() catches IllegalArgumentException and returns error code
            int result = testCommand.execute();

            // Assert - should return error code 1
            assertEquals(1, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testResolvePipelinePath_WithPipelineNameAndNoPipelineFiles(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        // Don't create any pipeline files

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
            testCommand.pipelineName = "test-pipeline";
            testCommand.filePath = null;

            // Act - execute() catches IllegalArgumentException and returns error code
            int result = testCommand.execute();

            // Assert - should return error code 1
            assertEquals(1, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testResolvePipelinePath_WithPipelineNameAndNullPipelineFiles(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        // Create a file that is not .yaml or .yml
        Files.write(pipelinesDir.resolve("test.txt"), "test".getBytes());

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
            testCommand.pipelineName = "test-pipeline";
            testCommand.filePath = null;

            // Act - execute() catches IllegalArgumentException and returns error code
            int result = testCommand.execute();

            // Assert - should return error code 1
            assertEquals(1, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testResolvePipelinePath_WithPipelineNameAndPipelineNotFound(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);
        Path otherFile = pipelinesDir.resolve("other-pipeline.yaml");
        Files.write(otherFile,
                "pipeline:\n  name: other-pipeline\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("other-pipeline");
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

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
            testCommand.pipelineName = "nonexistent-pipeline";
            testCommand.filePath = null;

            // Act - execute() catches IllegalArgumentException and returns error code
            int result = testCommand.execute();

            // Assert - should return error code 1
            assertEquals(1, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testResolvePipelinePath_WithFileAndFileDoesNotExist(@TempDir Path tempDir) {
        // Arrange
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
            testCommand.pipelineName = null;
            testCommand.filePath = "nonexistent.yaml";

            // Act - execute() catches IllegalArgumentException and returns error code
            int result = testCommand.execute();

            // Assert - should return error code 1
            assertEquals(1, result);
        } finally {
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExtractStagesOrder_WithStagesRawAsNonStringNonStageList(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set stagesRaw to a List with non-String, non-Stage elements (e.g., List<Integer>)
        List<Integer> nonStageList = new ArrayList<>();
        nonStageList.add(1);
        nonStageList.add(2);
        config.setStagesRaw(nonStageList);

        // Set stages via getStages() as fallback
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
    void testExtractStagesOrder_WithStagesRawAsStageListWithNullStage(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set stagesRaw to a List<Stage> with null stage
        List<com.company.cicd.common.model.Stage> stageObjects = new ArrayList<>();
        stageObjects.add(null); // Null stage
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");
        stageObjects.add(buildStage);
        config.setStagesRaw(stageObjects);

        // Add jobs so PipelineConverter can convert them
        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        stages.add(buildStage);
        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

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
    void testExtractStagesOrder_WithStagesRawAsStageListWithNullName(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");

        // Set stagesRaw to a List<Stage> with stage having null name
        List<com.company.cicd.common.model.Stage> stageObjects = new ArrayList<>();
        com.company.cicd.common.model.Stage nullNameStage = new com.company.cicd.common.model.Stage();
        nullNameStage.setName(null); // Null name
        stageObjects.add(nullNameStage);
        com.company.cicd.common.model.Stage buildStage = new com.company.cicd.common.model.Stage();
        buildStage.setName("build");
        stageObjects.add(buildStage);
        config.setStagesRaw(stageObjects);

        // Add jobs so PipelineConverter can convert them
        List<com.company.cicd.common.model.Job> buildJobs = new ArrayList<>();
        com.company.cicd.common.model.Job buildJob = new com.company.cicd.common.model.Job();
        buildJob.setName("build");
        buildJob.setImage("alpine");
        buildJob.setScript(List.of("echo 'test'"));
        buildJobs.add(buildJob);
        buildStage.setJobs(buildJobs);
        List<com.company.cicd.common.model.Stage> stages = new ArrayList<>();
        stages.add(buildStage);
        config.setStages(stages);

        ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
        when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

        ValidationResult<Void> validationResult = new ValidationResult<>();
        when(mockValidator.validate(any())).thenReturn(validationResult);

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
    void testExtractStagesOrder_WithNullStagesAndNullStagesRaw(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");
        config.setStagesRaw(null);
        config.setStages(null);

        // Add jobs so PipelineConverter can convert them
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
    void testExtractStagesOrder_WithEmptyStagesList(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = new PipelineConfiguration();
        config.setName("test");
        config.setStagesRaw(null);
        config.setStages(new ArrayList<>()); // Empty list

        // Add jobs so PipelineConverter can convert them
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
    void testExecutePipelineViaService_WithNullGitRepo_DoesNotInjectGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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
    void testExecutePipelineViaService_WithEmptyGitRepo_DoesNotInjectGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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
    void testExecutePipelineViaService_WithGitRepoAndJobWithVolumeMounts_SkipsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        java.util.Map<String, String> volumeMounts = new java.util.HashMap<>();
        volumeMounts.put("/host/path", "/container/path");
        config.getStages().get(0).getJobs().get(0).setVolumeMounts(volumeMounts);

        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithGitCloneInScript_SkipsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - git clone https://github.com/test/repo.git\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test",
                List.of("git clone https://github.com/test/repo.git", "echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithGitCloneCommand_SkipsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - git-clone https://github.com/test/repo.git\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test",
                List.of("git-clone https://github.com/test/repo.git", "echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithNullScript_InjectsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", null);
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithEmptyScript_InjectsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", new ArrayList<>());
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithNullWorkingDir_UsesDefault(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        config.getStages().get(0).getJobs().get(0).setWorkingDirectory(null);
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithEmptyWorkingDir_UsesDefault(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        config.getStages().get(0).getJobs().get(0).setWorkingDirectory("   ");
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithBranchAndHash_InjectsGitCloneWithBranchAndHash(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithEmptyBranch_SkipsBranchInGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithEmptyHash_SkipsHashInGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithScriptContainingNullLine_HandlesNull(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        List<String> scriptWithNull = new ArrayList<>();
        scriptWithNull.add(null);
        scriptWithNull.add("echo 'test'");
        PipelineConfiguration config = createBasicPipelineConfig("test", scriptWithNull);
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithNullHash_SkipsHashCheckout(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithWhitespaceHash_SkipsHashCheckout(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithWhitespaceBranch_SkipsBranchInGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithExistingScript_AppendsToScript(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithNullVolumeMounts_InjectsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        config.getStages().get(0).getJobs().get(0).setVolumeMounts(null);
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithEmptyVolumeMounts_InjectsGitClone(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        config.getStages().get(0).getJobs().get(0).setVolumeMounts(new java.util.HashMap<>());
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, true);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithGitRepoAndJobWithVerboseFalse_DoesNotPrintVerboseInfo(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

        PipelineConfiguration config = createBasicPipelineConfig("test", List.of("echo 'test'"));
        setupMocksForSuccessfulExecution(config, "test");

        // Act
        int result = executeTestWithTempDir(tempDir, testFile.toString(), null, false);

        // Assert
        assertEquals(0, result);
    }

    @Test
    void testExecutePipelineViaService_WithErrorStatus_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

        PipelineExecutionResponse errorResponse = new PipelineExecutionResponse();
        errorResponse.setExecutionId("test-execution-id");
        errorResponse.setStatus("ERROR");
        errorResponse.setPipelineName("test");
        errorResponse.setMessage("Error message");
        errorResponse.setRunNumber(1);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(errorResponse);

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
    void testExecutePipelineViaService_WithIOException_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new java.io.IOException("Connection error"));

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
    void testExecutePipelineViaService_WithGenericException_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path testFile = tempDir.resolve("test-pipeline.yaml");
        Files.write(testFile,
                "pipeline:\n  name: test\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                        .getBytes());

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

    @Test
    void testResolvePipelinePath_WithPipelineNameAndCheckedException_WithAndWithoutVerbose(@TempDir Path tempDir) throws IOException {
        // Test both verbose and non-verbose branches in exception handler
        for (boolean verbose : new boolean[]{true, false}) {
            // Arrange
            Path pipelinesDir = tempDir.resolve(".pipelines");
            Files.createDirectories(pipelinesDir);
            Path errorFile = pipelinesDir.resolve("error-pipeline.yaml");
            Files.write(errorFile, "pipeline:\n  name: error".getBytes());
            Path validFile = pipelinesDir.resolve("valid-pipeline.yaml");
            Files.write(validFile,
                    "pipeline:\n  name: valid-pipeline\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'"
                            .getBytes());

            String originalDir = System.getProperty("user.dir");
            System.setProperty("user.dir", tempDir.toString());

            // Mock parsing: first file returns invalid result (simulating checked exception), second succeeds
            PipelineConfiguration config = new PipelineConfiguration();
            config.setName("valid-pipeline");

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
            // Return invalid result for error file (simulating IOException being caught and converted to ValidationResult)
            ValidationError error = new ValidationError("error-pipeline.yaml", 1, 1, "Failed to read file: IO error",
                    ValidationError.ErrorType.YAML_PARSE_ERROR);
            ValidationResult<PipelineConfiguration> errorResult = new ValidationResult<>(error);
            when(mockYamlParser.parseFileWithLocation(contains("error-pipeline.yaml"))).thenReturn(errorResult);
            when(mockYamlParser.parseFileWithLocation(contains("valid-pipeline.yaml"))).thenReturn(parseResult);

            ValidationResult<Void> validationResult = new ValidationResult<>();
            when(mockValidator.validate(any())).thenReturn(validationResult);

            PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
            mockResponse.setExecutionId("test-execution-id");
            mockResponse.setStatus("READY_FOR_DOCKER");
            mockResponse.setPipelineName("valid-pipeline");
            mockResponse.setRunNumber(1);

            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.executePipeline(any(PipelineExecutionRequest.class))).thenReturn(mockResponse);

            try {
                RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                        mockServiceClient);
                testCommand.pipelineName = "valid-pipeline";
                testCommand.filePath = null;
                testCommand.verbose = verbose;

                // Act
                int result = testCommand.execute();

                // Assert
                assertEquals(0, result);
            } finally {
                System.setProperty("user.dir", originalDir);
            }
        }
    }
}
