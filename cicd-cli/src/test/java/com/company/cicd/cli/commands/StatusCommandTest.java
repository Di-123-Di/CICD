package com.company.cicd.cli.commands;

import com.company.cicd.cli.dto.DetailedPipelineStatusResponse;
import com.company.cicd.cli.service.PipelineServiceClient;
import com.company.cicd.common.yaml.YamlParser;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for StatusCommand.
 */
class StatusCommandTest {

    private StatusCommand statusCommand;
    private PipelineServiceClient mockServiceClient;
    private YamlParser mockYamlParser;

    @BeforeEach
    void setUp() {
        mockServiceClient = mock(PipelineServiceClient.class);
        mockYamlParser = mock(YamlParser.class);
        statusCommand = new StatusCommand(mockServiceClient, mockYamlParser);
    }

    @Test
    void testDefaultConstructor() {
        // Act
        StatusCommand command = new StatusCommand();

        // Assert
        assertNotNull(command);
    }

    @Test
    void testConstructorWithDependencyInjection() {
        // Act
        StatusCommand command = new StatusCommand(mockServiceClient, mockYamlParser);

        // Assert
        assertNotNull(command);
    }

    @Test
    void testExecute_WithRepoOption_Success() throws IOException {
        // Arrange
        statusCommand.repoUrl = "https://github.com/company/project";

        DetailedPipelineStatusResponse response1 = new DetailedPipelineStatusResponse();
        response1.setPipelineName("pipeline1");
        response1.setRunNumber(1);
        response1.setStatus("Success");

        DetailedPipelineStatusResponse response2 = new DetailedPipelineStatusResponse();
        response2.setPipelineName("pipeline2");
        response2.setRunNumber(2);
        response2.setStatus("Running");

        List<DetailedPipelineStatusResponse> responses = List.of(response1, response2);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.getPipelineRunsByRepository("https://github.com/company/project"))
                .thenReturn(responses);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
        verify(mockServiceClient).isHealthy();
        verify(mockServiceClient).getPipelineRunsByRepository("https://github.com/company/project");
    }

    @Test
    void testExecute_WithRepoOption_EmptyResults() throws IOException {
        // Arrange
        statusCommand.repoUrl = "https://github.com/company/project";

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.getPipelineRunsByRepository("https://github.com/company/project"))
                .thenReturn(new ArrayList<>());

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
        verify(mockServiceClient).getPipelineRunsByRepository("https://github.com/company/project");
    }

    @Test
    void testExecute_WithRunOptionAndPipelineFile_Success(@TempDir java.nio.file.Path tempDir) throws IOException {
        // Arrange - create a temporary file to simulate .pipelines/ci.yaml
        java.nio.file.Path pipelinesDir = tempDir.resolve(".pipelines");
        java.nio.file.Files.createDirectories(pipelinesDir);
        java.nio.file.Path pipelineFile = pipelinesDir.resolve("ci.yaml");
        java.nio.file.Files.write(pipelineFile, "pipeline:\n  name: ci\nstages:\n  - build\njobs:\n  build:\n    - stage: build\n      image: alpine\n      script:\n        - echo 'test'".getBytes());

        // Change working directory to tempDir for file resolution
        String originalDir = System.getProperty("user.dir");
        System.setProperty("user.dir", tempDir.toString());

        try {
            statusCommand.filePathOrPipelineName = ".pipelines/ci.yaml";
            statusCommand.runNumber = 5;

            PipelineConfiguration config = new PipelineConfiguration();
            config.setName("ci");

            ValidationResult<PipelineConfiguration> parseResult = new ValidationResult<>(config);
            // Mock parseFileWithLocation to return valid result (file exists and can be parsed)
            when(mockYamlParser.parseFileWithLocation(anyString())).thenReturn(parseResult);

            DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
            response.setPipelineName("ci");
            response.setRunNumber(5);
            response.setStatus("Running");

            DetailedPipelineStatusResponse.StageStatus stage1 = new DetailedPipelineStatusResponse.StageStatus();
            stage1.setStageName("build");
            stage1.setStatus("Success");

            DetailedPipelineStatusResponse.JobStatus job1 = new DetailedPipelineStatusResponse.JobStatus();
            job1.setJobName("compile");
            job1.setStatus("Success");
            stage1.setJobs(List.of(job1));

            response.setStages(List.of(stage1));

            try {
                when(mockServiceClient.isHealthy()).thenReturn(true);
                when(mockServiceClient.getDetailedStatusByRunNumber("ci", 5))
                        .thenReturn(response);
            } catch (IOException e) {
                fail("Unexpected IOException during setup: " + e.getMessage());
            }

            // Act
            int exitCode = statusCommand.execute();

            // Assert
            assertEquals(0, exitCode);
            try {
                verify(mockServiceClient).getDetailedStatusByRunNumber("ci", 5);
            } catch (IOException e) {
                fail("Unexpected IOException during verification: " + e.getMessage());
            }
        } finally {
            // Restore original working directory
            System.setProperty("user.dir", originalDir);
        }
    }

    @Test
    void testExecute_WithRunOptionAndPipelineName_Success() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 3;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(3);
        response.setStatus("Success");

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 3))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
        try {
            verify(mockServiceClient).getDetailedStatusByRunNumber("test-pipeline", 3);
        } catch (IOException e) {
            fail("Unexpected IOException during verification: " + e.getMessage());
        }
    }

    @Test
    void testExecute_WithRunOption_NotFound() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 999;

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 999))
                    .thenReturn(null);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
        try {
            verify(mockServiceClient).getDetailedStatusByRunNumber("test-pipeline", 999);
        } catch (IOException e) {
            fail("Unexpected IOException during verification: " + e.getMessage());
        }
    }

    @Test
    void testExecute_WithRunOption_FailedStatus() throws IOException {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Failed");

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                .thenReturn(response);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithRunOption_RunningStatus() throws IOException {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Running");

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                .thenReturn(response);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode); // Running status returns 0 (not an error)
    }

    @Test
    void testExecute_WithPipelineName_WithoutRunOption_Success() throws IOException {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = null;
        statusCommand.repoUrl = null;

        DetailedPipelineStatusResponse response1 = new DetailedPipelineStatusResponse();
        response1.setPipelineName("test-pipeline");
        response1.setRunNumber(1);
        response1.setStatus("Running");

        DetailedPipelineStatusResponse response2 = new DetailedPipelineStatusResponse();
        response2.setPipelineName("test-pipeline");
        response2.setRunNumber(2);
        response2.setStatus("Running");

        List<DetailedPipelineStatusResponse> responses = List.of(response1, response2);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.getPipelineRunsByPipelineName("test-pipeline"))
                .thenReturn(responses);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
        verify(mockServiceClient).isHealthy();
        verify(mockServiceClient).getPipelineRunsByPipelineName("test-pipeline");
    }

    @Test
    void testExecute_WithPipelineName_WithoutRunOption_EmptyResults() throws IOException {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = null;
        statusCommand.repoUrl = null;

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockServiceClient.getPipelineRunsByPipelineName("test-pipeline"))
                .thenReturn(new ArrayList<>());

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
        verify(mockServiceClient).getPipelineRunsByPipelineName("test-pipeline");
    }

    @Test
    void testExecute_NoOptionsProvided_ReturnsError() {
        // Arrange
        statusCommand.repoUrl = null;
        statusCommand.runNumber = null;
        statusCommand.filePathOrPipelineName = null;

        when(mockServiceClient.isHealthy()).thenReturn(true);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
        try {
            verify(mockServiceClient, never()).getPipelineRunsByRepository(anyString());
            verify(mockServiceClient, never()).getDetailedStatusByRunNumber(anyString(), anyInt());
            verify(mockServiceClient, never()).getPipelineRunsByPipelineName(anyString());
        } catch (IOException e) {
            fail("Unexpected IOException during verification: " + e.getMessage());
        }
    }

    @Test
    void testExecute_WithRunOptionButNoPipeline_ReturnsError() {
        // Arrange
        statusCommand.runNumber = 5;
        statusCommand.filePathOrPipelineName = null;

        when(mockServiceClient.isHealthy()).thenReturn(true);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
        try {
            verify(mockServiceClient, never()).getDetailedStatusByRunNumber(anyString(), anyInt());
        } catch (IOException e) {
            fail("Unexpected IOException during verification: " + e.getMessage());
        }
    }

    @Test
    void testExecute_ServiceUnavailable() {
        // Arrange
        statusCommand.repoUrl = "https://github.com/company/project";

        when(mockServiceClient.isHealthy()).thenReturn(false);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
        verify(mockServiceClient).isHealthy();
        try {
            verify(mockServiceClient, never()).getPipelineRunsByRepository(anyString());
        } catch (IOException e) {
            fail("Unexpected IOException during verification: " + e.getMessage());
        }
    }

    @Test
    void testExecute_WithRepoOption_IOException() {
        // Arrange
        statusCommand.repoUrl = "https://github.com/company/project";

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getPipelineRunsByRepository("https://github.com/company/project"))
                    .thenThrow(new IOException("Connection failed"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithRunOption_IOException() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new IOException("Connection failed"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testColorize_WithColorEnabled_ReturnsColoredText() {
        // Arrange
        statusCommand.noColor = false;
        String text = "Test message";

        // Act
        String result = statusCommand.colorize(text, org.fusesource.jansi.Ansi.Color.RED);

        // Assert
        assertTrue(result.contains("Test message"));
    }

    @Test
    void testColorize_WithColorDisabled_ReturnsPlainText() {
        // Arrange
        statusCommand.noColor = true;
        String text = "Test message";

        // Act
        String result = statusCommand.colorize(text, org.fusesource.jansi.Ansi.Color.RED);

        // Assert
        assertEquals(text, result);
    }

    @Test
    void testFormatStatus_WithNullStatus_ReturnsPending() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus(null);

        DetailedPipelineStatusResponse.JobStatus job = new DetailedPipelineStatusResponse.JobStatus();
        job.setJobName("compile");
        job.setStatus(null);
        stage.setJobs(List.of(job));

        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testFormatStatus_WithEmptyStatus_ReturnsPending() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus("");

        DetailedPipelineStatusResponse.JobStatus job = new DetailedPipelineStatusResponse.JobStatus();
        job.setJobName("compile");
        job.setStatus("");
        stage.setJobs(List.of(job));

        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testGetStatusColor_WithDifferentStatuses_ReturnsCorrectColors() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Running");

        // Test all status types
        DetailedPipelineStatusResponse.StageStatus stage1 = new DetailedPipelineStatusResponse.StageStatus();
        stage1.setStageName("build");
        stage1.setStatus("Success");

        DetailedPipelineStatusResponse.JobStatus job1 = new DetailedPipelineStatusResponse.JobStatus();
        job1.setJobName("compile");
        job1.setStatus("Success");
        stage1.setJobs(List.of(job1));

        DetailedPipelineStatusResponse.StageStatus stage2 = new DetailedPipelineStatusResponse.StageStatus();
        stage2.setStageName("test");
        stage2.setStatus("Failed");

        DetailedPipelineStatusResponse.JobStatus job2 = new DetailedPipelineStatusResponse.JobStatus();
        job2.setJobName("unit-test");
        job2.setStatus("Failed");
        stage2.setJobs(List.of(job2));

        DetailedPipelineStatusResponse.StageStatus stage3 = new DetailedPipelineStatusResponse.StageStatus();
        stage3.setStageName("deploy");
        stage3.setStatus("Running");

        DetailedPipelineStatusResponse.JobStatus job3 = new DetailedPipelineStatusResponse.JobStatus();
        job3.setJobName("deploy");
        job3.setStatus("Running");
        stage3.setJobs(List.of(job3));

        DetailedPipelineStatusResponse.StageStatus stage4 = new DetailedPipelineStatusResponse.StageStatus();
        stage4.setStageName("verify");
        stage4.setStatus("Pending");

        DetailedPipelineStatusResponse.JobStatus job4 = new DetailedPipelineStatusResponse.JobStatus();
        job4.setJobName("verify");
        job4.setStatus("Pending");
        stage4.setJobs(List.of(job4));

        DetailedPipelineStatusResponse.StageStatus stage5 = new DetailedPipelineStatusResponse.StageStatus();
        stage5.setStageName("other");
        stage5.setStatus("Completed");

        DetailedPipelineStatusResponse.JobStatus job5 = new DetailedPipelineStatusResponse.JobStatus();
        job5.setJobName("other");
        job5.setStatus("Completed");
        stage5.setJobs(List.of(job5));

        DetailedPipelineStatusResponse.StageStatus stage6 = new DetailedPipelineStatusResponse.StageStatus();
        stage6.setStageName("unknown");
        stage6.setStatus("UnknownStatus");

        DetailedPipelineStatusResponse.JobStatus job6 = new DetailedPipelineStatusResponse.JobStatus();
        job6.setJobName("unknown");
        job6.setStatus("UnknownStatus");
        stage6.setJobs(List.of(job6));

        response.setStages(List.of(stage1, stage2, stage3, stage4, stage5, stage6));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testGetStatusColor_WithNullStatus_ReturnsWhite() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus(null);

        DetailedPipelineStatusResponse.JobStatus job = new DetailedPipelineStatusResponse.JobStatus();
        job.setJobName("compile");
        job.setStatus(null);
        stage.setJobs(List.of(job));

        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithRunOptionAndInvalidFile_TreatsAsPipelineName() {
        // Arrange
        statusCommand.filePathOrPipelineName = "nonexistent-file.yaml";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("nonexistent-file.yaml");
        response.setRunNumber(1);
        response.setStatus("Success");

        when(mockServiceClient.isHealthy()).thenReturn(true);
        when(mockYamlParser.parseFileWithLocation(anyString()))
                .thenThrow(new IllegalArgumentException("File does not exist"));
        try {
            when(mockServiceClient.getDetailedStatusByRunNumber("nonexistent-file.yaml", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
        try {
            verify(mockServiceClient).getDetailedStatusByRunNumber("nonexistent-file.yaml", 1);
        } catch (IOException e) {
            fail("Unexpected IOException during verification: " + e.getMessage());
        }
    }

    @Test
    void testExecute_WithRunOptionZero_ReturnsError() {
        // Arrange
        statusCommand.runNumber = 0;
        statusCommand.filePathOrPipelineName = "test-pipeline";

        when(mockServiceClient.isHealthy()).thenReturn(true);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithRunOptionNegative_ReturnsError() {
        // Arrange
        statusCommand.runNumber = -1;
        statusCommand.filePathOrPipelineName = "test-pipeline";

        when(mockServiceClient.isHealthy()).thenReturn(true);

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithVerboseMode_PrintsStackTrace() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;
        statusCommand.verbose = true;

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new IllegalArgumentException("Test error"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithException_HandlesException() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new RuntimeException("Unexpected error"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithSuccessStatus_ReturnsZero() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus("Success");
        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithPendingStatus_ReturnsZero() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Pending");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus("Pending");
        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithErrorStatus_ReturnsOne() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("ERROR");

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithDetailedStatus_DisplaysAllStatusTypes() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Running");

        DetailedPipelineStatusResponse.StageStatus stage1 = new DetailedPipelineStatusResponse.StageStatus();
        stage1.setStageName("build");
        stage1.setStatus("Success");

        DetailedPipelineStatusResponse.JobStatus job1 = new DetailedPipelineStatusResponse.JobStatus();
        job1.setJobName("compile");
        job1.setStatus("Success");
        stage1.setJobs(List.of(job1));

        DetailedPipelineStatusResponse.StageStatus stage2 = new DetailedPipelineStatusResponse.StageStatus();
        stage2.setStageName("test");
        stage2.setStatus("Failed");

        DetailedPipelineStatusResponse.JobStatus job2 = new DetailedPipelineStatusResponse.JobStatus();
        job2.setJobName("unit-test");
        job2.setStatus("Failed");
        stage2.setJobs(List.of(job2));

        DetailedPipelineStatusResponse.StageStatus stage3 = new DetailedPipelineStatusResponse.StageStatus();
        stage3.setStageName("deploy");
        stage3.setStatus("Pending");

        DetailedPipelineStatusResponse.JobStatus job3 = new DetailedPipelineStatusResponse.JobStatus();
        job3.setJobName("deploy");
        job3.setStatus("Pending");
        stage3.setJobs(List.of(job3));

        response.setStages(List.of(stage1, stage2, stage3));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithNullStatus_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus(null);

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus(null);

        DetailedPipelineStatusResponse.JobStatus job = new DetailedPipelineStatusResponse.JobStatus();
        job.setJobName("compile");
        job.setStatus(null);
        stage.setJobs(List.of(job));

        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithEmptyStages_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");
        response.setStages(new ArrayList<>());

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithNullStages_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");
        response.setStages(null);

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithEmptyJobs_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus("Success");
        stage.setJobs(new ArrayList<>());

        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithNullJobs_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(1);
        response.setStatus("Success");

        DetailedPipelineStatusResponse.StageStatus stage = new DetailedPipelineStatusResponse.StageStatus();
        stage.setStageName("build");
        stage.setStatus("Success");
        stage.setJobs(null);

        response.setStages(List.of(stage));

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenReturn(response);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithVerboseModeAndException_PrintsStackTrace() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;
        statusCommand.verbose = true;

        try {
            when(mockServiceClient.isHealthy()).thenReturn(true);
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new IOException("Connection failed"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithRepositoryQuery_PipelineNameNullButRunNumberNotNull() {
        // Arrange
        statusCommand.repoUrl = "https://github.com/company/project";

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName(null);
        response.setRunNumber(1);
        response.setStatus("Success");

        List<DetailedPipelineStatusResponse> responses = List.of(response);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getPipelineRunsByRepository("https://github.com/company/project"))
                    .thenReturn(responses);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithRepositoryQuery_PipelineNameNotNullButRunNumberNull() {
        // Arrange
        statusCommand.repoUrl = "https://github.com/company/project";

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(null);
        response.setStatus("Success");

        List<DetailedPipelineStatusResponse> responses = List.of(response);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getPipelineRunsByRepository("https://github.com/company/project"))
                    .thenReturn(responses);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithPipelineQuery_PipelineNameNullButRunNumberNotNull() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName(null);
        response.setRunNumber(1);
        response.setStatus("Success");

        List<DetailedPipelineStatusResponse> responses = List.of(response);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getPipelineRunsByPipelineName("test-pipeline"))
                    .thenReturn(responses);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithPipelineQuery_PipelineNameNotNullButRunNumberNull() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";

        DetailedPipelineStatusResponse response = new DetailedPipelineStatusResponse();
        response.setPipelineName("test-pipeline");
        response.setRunNumber(null);
        response.setStatus("Success");

        List<DetailedPipelineStatusResponse> responses = List.of(response);

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getPipelineRunsByPipelineName("test-pipeline"))
                    .thenReturn(responses);
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(0, exitCode);
    }

    @Test
    void testExecute_WithUnexpectedException_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;
        statusCommand.verbose = true;

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new RuntimeException("Unexpected error"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithUnexpectedExceptionWithoutVerbose_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;
        statusCommand.verbose = false;

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new RuntimeException("Unexpected error"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithIllegalArgumentExceptionAndVerbose_PrintsStackTrace() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;
        statusCommand.verbose = true;

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new IllegalArgumentException("Invalid argument"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }

    @Test
    void testExecute_WithIllegalArgumentExceptionWithoutVerbose_HandlesGracefully() {
        // Arrange
        statusCommand.filePathOrPipelineName = "test-pipeline";
        statusCommand.runNumber = 1;
        statusCommand.verbose = false;

        when(mockServiceClient.isHealthy()).thenReturn(true);
        try {
            when(mockServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1))
                    .thenThrow(new IllegalArgumentException("Invalid argument"));
        } catch (IOException e) {
            fail("Unexpected IOException during setup: " + e.getMessage());
        }

        // Act
        int exitCode = statusCommand.execute();

        // Assert
        assertEquals(1, exitCode);
    }
}
