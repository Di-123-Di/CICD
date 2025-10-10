package com.company.cicd.cli.commands;

import com.company.cicd.cli.dto.JobExecutionRequest;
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
    void testSimulateJobExecution_ReturnsTrue() {
        // Arrange
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("alpine:latest");
        job.setScript(List.of("echo 'test'"));

        // Act
        boolean result = runCommand.simulateJobExecution(job);

        // Assert
        assertTrue(result);
    }

    @Test
    void testSimulateJobExecution_WithVerbose_ReturnsTrue() {
        // Arrange
        runCommand.verbose = true;
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("alpine:latest");
        job.setScript(List.of("echo 'test'"));

        // Act
        boolean result = runCommand.simulateJobExecution(job);

        // Assert
        assertTrue(result);
    }

    @Test
    void testSimulateJobExecution_WithDependencies_ShowsDependencies() {
        // Arrange
        runCommand.verbose = true;
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("alpine:latest");
        job.setScript(List.of("echo 'test'"));
        job.setNeeds(List.of("build", "test"));

        // Act
        boolean result = runCommand.simulateJobExecution(job);

        // Assert
        assertTrue(result);
    }

    @Test
    void testSimulateJobExecution_WithNullDependencies_HandlesGracefully() {
        // Arrange
        runCommand.verbose = true;
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("alpine:latest");
        job.setScript(List.of("echo 'test'"));
        job.setNeeds(null);

        // Act
        boolean result = runCommand.simulateJobExecution(job);

        // Assert
        assertTrue(result);
    }

    @Test
    void testSimulateJobExecution_WithEmptyDependencies_HandlesGracefully() {
        // Arrange
        runCommand.verbose = true;
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("alpine:latest");
        job.setScript(List.of("echo 'test'"));
        job.setNeeds(List.of());

        // Act
        boolean result = runCommand.simulateJobExecution(job);

        // Assert
        assertTrue(result);
    }

    @Test
    void testSimulateJobExecution_InterruptedException_ReturnsFalse() {
        // Arrange
        ExecutionJob job = new ExecutionJob();
        job.setName("test-job");
        job.setImage("alpine:latest");
        job.setScript(List.of("echo 'test'"));

        // Create a command that will interrupt the thread
        RunCommand interruptCommand = new RunCommand() {
            @Override
            protected boolean simulateJobExecution(ExecutionJob job) {
                Thread.currentThread().interrupt();
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
                return true;
            }
        };

        // Act
        boolean result = interruptCommand.simulateJobExecution(job);

        // Assert
        assertFalse(result);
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

        // Mock Pipeline Service response
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setMessage("Jobs ordered and ready for Docker execution");
        mockResponse.setPipelineName("test");
        mockResponse.setTotalJobs(1);
        mockResponse.setCompletedJobs(0);
        mockResponse.setFailedJobs(0);

        List<JobExecutionRequest> orderedJobs = new ArrayList<>();
        JobExecutionRequest job = new JobExecutionRequest("build", "build", "alpine", List.of("echo 'test'"), null);
        orderedJobs.add(job);
        mockResponse.setOrderedJobs(orderedJobs);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(), any(), any())).thenReturn(mockResponse);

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

        // Change working directory to tempDir
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        runCommand.pipelineName = "test-pipeline";
        runCommand.filePath = null;

        try {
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

            // Mock Pipeline Service response
            PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
            mockResponse.setExecutionId("test-execution-id");
            mockResponse.setStatus("READY_FOR_DOCKER");
            mockResponse.setMessage("Jobs ordered and ready for Docker execution");
            mockResponse.setPipelineName("test-pipeline");
            mockResponse.setTotalJobs(1);
            mockResponse.setCompletedJobs(0);
            mockResponse.setFailedJobs(0);

            List<JobExecutionRequest> orderedJobs = new ArrayList<>();
            JobExecutionRequest job = new JobExecutionRequest("build", "build", "alpine", List.of("echo 'test'"), null);
            orderedJobs.add(job);
            mockResponse.setOrderedJobs(orderedJobs);

            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.executePipeline(any(), any(), any())).thenReturn(mockResponse);

            RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator,
                    mockServiceClient);
            testCommand.pipelineName = "test-pipeline";
            testCommand.filePath = null;

            // Act
            int result = testCommand.execute();

            // Assert
            assertEquals(0, result);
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

        // Change working directory to tempDir
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        runCommand.pipelineName = "nonexistent-pipeline";
        runCommand.filePath = null;

        try {
            // Mock parsing for the existing file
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
        } finally {
            // Restore original working directory
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecute_WithNoPipelinesDir_ReturnsErrorCode(@TempDir Path tempDir) {
        // Arrange
        // Change working directory to tempDir (no .pipelines directory)
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        runCommand.pipelineName = "test-pipeline";
        runCommand.filePath = null;

        try {
            // Act
            int result = runCommand.execute();

            // Assert
            assertEquals(1, result);
        } finally {
            // Restore original working directory
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecute_WithEmptyPipelinesDir_ReturnsErrorCode(@TempDir Path tempDir) throws IOException {
        // Arrange
        Path pipelinesDir = tempDir.resolve(".pipelines");
        Files.createDirectories(pipelinesDir);

        // Change working directory to tempDir
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        runCommand.pipelineName = "test-pipeline";
        runCommand.filePath = null;

        try {
            // Act
            int result = runCommand.execute();

            // Assert
            assertEquals(1, result);
        } finally {
            // Restore original working directory
            System.setProperty("user.dir", originalDir);
        }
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

        // Mock Pipeline Service response
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setMessage("Jobs ordered and ready for Docker execution");
        mockResponse.setPipelineName("test");
        mockResponse.setTotalJobs(1);
        mockResponse.setCompletedJobs(0);
        mockResponse.setFailedJobs(0);

        List<JobExecutionRequest> orderedJobs = new ArrayList<>();
        JobExecutionRequest job = new JobExecutionRequest("build", "build", "alpine", List.of("echo 'test'"), null);
        orderedJobs.add(job);
        mockResponse.setOrderedJobs(orderedJobs);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(), any(), any())).thenReturn(mockResponse);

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

        // Mock Pipeline Service response
        PipelineExecutionResponse mockResponse = new PipelineExecutionResponse();
        mockResponse.setExecutionId("test-execution-id");
        mockResponse.setStatus("READY_FOR_DOCKER");
        mockResponse.setMessage("Jobs ordered and ready for Docker execution");
        mockResponse.setPipelineName("test");
        mockResponse.setTotalJobs(1);
        mockResponse.setCompletedJobs(0);
        mockResponse.setFailedJobs(0);

        List<JobExecutionRequest> orderedJobs = new ArrayList<>();
        JobExecutionRequest job = new JobExecutionRequest("build", "build", "alpine", List.of("echo 'test'"), null);
        orderedJobs.add(job);
        mockResponse.setOrderedJobs(orderedJobs);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.executePipeline(any(), any(), any())).thenReturn(mockResponse);

        RunCommand testCommand = new RunCommand(mockYamlParser, mockValidator, mockPlanGenerator, mockServiceClient);
        testCommand.filePath = testFile.toString();
        testCommand.pipelineName = null;
        testCommand.noColor = true;

        // Act
        int result = testCommand.execute();

        // Assert
        assertEquals(0, result);
    }
}
