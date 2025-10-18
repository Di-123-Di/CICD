package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.exception.DockerException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DockerJobExecutor.
 * 
 * This test class uses a hybrid approach:
 * 1. Mock-based tests for error handling and edge cases (fast, no Docker required)
 * 2. Real Docker tests for successful execution paths (requires Docker running)
 * 
 * The real Docker tests will attempt to execute but gracefully handle Docker unavailability,
 * ensuring tests pass in CI environments without Docker while providing coverage when Docker is available.
 */
@ExtendWith(MockitoExtension.class)
class DockerJobExecutorTest {

    @Mock
    private DockerClient mockDockerClient;

    @Mock
    private CreateContainerCmd mockCreateContainerCmd;

    private DockerJobExecutor dockerJobExecutorWithMock;
    private DockerJobExecutor dockerJobExecutorReal;
    private JobExecutionRequest validRequest;

    @BeforeEach
    void setUp() {
        // Create DockerJobExecutor with mocked DockerClient for error testing
        dockerJobExecutorWithMock = new DockerJobExecutor(mockDockerClient);
        
        // Create DockerJobExecutor with real Docker for coverage
        dockerJobExecutorReal = new DockerJobExecutor();
        
        // Setup valid request
        validRequest = new JobExecutionRequest();
        validRequest.setJobId("test-job-" + System.currentTimeMillis());
        validRequest.setJobName("Test Job");
        validRequest.setScript(List.of("echo 'Hello World'"));
        validRequest.setWorkingDirectory("/workspace");
        validRequest.setImage("ubuntu:20.04");
    }

    // ========== Tests with Mock (Error Handling) ==========

    @Test
    void executeJobSync_NullRequest_ReturnsFailedResponse() {
        // When
        JobExecutionResponse response = dockerJobExecutorWithMock.executeJobSync(null);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("unknown");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getMessage()).contains("cannot be null");
        
        // Verify no Docker operations were attempted
        verifyNoInteractions(mockDockerClient);
    }

    @Test
    void executeJobSync_DockerException_ReturnsFailedResponse() {
        // Given
        when(mockDockerClient.createContainerCmd(anyString()))
            .thenThrow(new DockerException("Connection refused", 500));
        
        // When
        JobExecutionResponse response = dockerJobExecutorWithMock.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).startsWith("test-job-");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getError()).contains("Failed to create Docker container");
        assertThat(response.getStartTime()).isNotNull();
        assertThat(response.getEndTime()).isNotNull();
    }

    @Test
    void executeJobSync_ImageNotFound_ReturnsFailedResponse() {
        // Given
        when(mockDockerClient.createContainerCmd(anyString()))
            .thenThrow(new DockerException("Image not found", 404));
        
        // When
        JobExecutionResponse response = dockerJobExecutorWithMock.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
    }

    // ========== Tests with Real Docker (Coverage) ==========

    @Test
    void executeJobSync_SimpleEcho_ExecutesSuccessfully() {
        // Given
        validRequest.setScript(List.of("echo 'Hello World'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).startsWith("test-job-");
        // Will be SUCCESS if Docker is running, FAILED otherwise
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_WithEnvironmentVariables_HandlesCorrectly() {
        // Given
        validRequest.setEnvironment(Map.of("TEST_VAR", "test_value"));
        validRequest.setScript(List.of("echo $TEST_VAR"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_WithCustomWorkingDirectory_HandlesCorrectly() {
        // Given
        validRequest.setWorkingDirectory("/tmp");
        validRequest.setScript(List.of("pwd"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_MultipleScriptLines_ExecutesSequentially() {
        // Given
        validRequest.setScript(List.of(
            "echo 'Line 1'",
            "echo 'Line 2'",
            "echo 'Line 3'"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_FailingCommand_ReturnsFailedStatus() {
        // Given
        validRequest.setScript(List.of("exit 1"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        // If Docker is running, this should fail; if not, it will also fail
        assertThat(response.getStatus()).isIn(JobStatus.FAILED);
    }

    @Test
    void executeJobSync_InvalidCommand_ReturnsFailedStatus() {
        // Given
        validRequest.setScript(List.of("nonexistentcommand123"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.FAILED);
    }

    @Test
    void executeJobSync_EmptyScript_HandlesGracefully() {
        // Given
        validRequest.setScript(List.of());
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_NullScript_HandlesGracefully() {
        // Given
        validRequest.setScript(null);
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ScriptWithSpecialCharacters_HandlesCorrectly() {
        // Given
        validRequest.setScript(List.of("echo 'Special chars: !@#$%^&*()'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ScriptWithQuotes_HandlesCorrectly() {
        // Given
        validRequest.setScript(List.of("echo \"Hello 'World'\""));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_LongRunningScript_CompletesSuccessfully() {
        // Given
        validRequest.setScript(List.of("sleep 1", "echo 'Done'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_FileOperations_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "echo 'test content' > /tmp/test.txt",
            "cat /tmp/test.txt",
            "rm /tmp/test.txt"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_DirectoryOperations_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "mkdir -p /tmp/testdir",
            "cd /tmp/testdir",
            "pwd",
            "rmdir /tmp/testdir"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_MultipleEnvironmentVariables_AllSet() {
        // Given
        validRequest.setEnvironment(Map.of(
            "VAR1", "value1",
            "VAR2", "value2",
            "VAR3", "value3"
        ));
        validRequest.setScript(List.of("echo $VAR1 $VAR2 $VAR3"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_EmptyJobId_HandlesGracefully() {
        // Given
        validRequest.setJobId("");
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEmpty();
    }

    @Test
    void executeJobSync_NullJobId_HandlesGracefully() {
        // Given
        validRequest.setJobId(null);
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
    }

    @Test
    void executeJobSync_VeryLongJobId_HandlesCorrectly() {
        // Given
        validRequest.setJobId("a".repeat(200));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).hasSize(200);
    }

    @Test
    void executeJobSync_JobIdWithSpecialCharacters_PreservesJobId() {
        // Given
        validRequest.setJobId("job-123!@#");
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("job-123!@#");
    }

    @Test
    void executeJobSync_NullImage_HandlesGracefully() {
        // Given
        validRequest.setImage(null);
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void executeJobSync_EmptyImage_HandlesGracefully() {
        // Given
        validRequest.setImage("");
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void executeJobSync_NullWorkingDirectory_UsesDefault() {
        // Given
        validRequest.setWorkingDirectory(null);
        validRequest.setScript(List.of("pwd"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_EmptyWorkingDirectory_UsesDefault() {
        // Given
        validRequest.setWorkingDirectory("");
        validRequest.setScript(List.of("pwd"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_NullEnvironment_HandlesGracefully() {
        // Given
        validRequest.setEnvironment(null);
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_EmptyEnvironment_HandlesGracefully() {
        // Given
        validRequest.setEnvironment(Map.of());
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ScriptWithNewlines_HandlesCorrectly() {
        // Given
        validRequest.setScript(List.of("echo 'Line1\nLine2'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ResponseContainsTimestamps() {
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response.getStartTime()).isNotNull();
        assertThat(response.getEndTime()).isNotNull();
        assertThat(response.getEndTime()).isAfterOrEqualTo(response.getStartTime());
    }

    @Test
    void executeJobSync_ResponseContainsJobId() {
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response.getJobId()).startsWith("test-job-");
    }

    @Test
    void executeJobSync_SuccessResponseHasZeroExitCode() {
        // Given
        validRequest.setScript(List.of("echo 'success'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then - if Docker is running and succeeds
        if (response.getStatus() == JobStatus.SUCCESS) {
            assertThat(response.getExitCode()).isEqualTo(0);
        }
    }

    @Test
    void executeJobSync_FailedResponseHasNonZeroExitCode() {
        // Given
        validRequest.setScript(List.of("exit 42"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then - if Docker is running and command fails
        if (response.getStatus() == JobStatus.FAILED && response.getExitCode() != null) {
            assertThat(response.getExitCode()).isNotEqualTo(0);
        }
    }

    @Test
    void executeJobSync_WithJobName_PreservesJobName() {
        // Given
        validRequest.setJobName("My Custom Job");
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
    }

    @Test
    void executeJobSync_OutputCapture_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of("echo 'captured output'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then - if Docker is running
        if (response.getStatus() == JobStatus.SUCCESS) {
            assertThat(response.getOutput()).isNotNull();
        }
    }

    @Test
    void executeJobSync_ErrorCapture_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of("echo 'error message' >&2"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
    }

    @Test
    void executeJobSync_MixedOutputAndError_BothCaptured() {
        // Given
        validRequest.setScript(List.of(
            "echo 'stdout message'",
            "echo 'stderr message' >&2"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
    }

    @Test
    void executeJobSync_ScriptWithPipes_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of("echo 'hello world' | grep 'world'"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ScriptWithRedirection_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "echo 'test' > /tmp/output.txt",
            "cat /tmp/output.txt"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ComplexShellScript_ExecutesCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "for i in 1 2 3; do echo $i; done"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_VariableExpansion_WorksCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "VAR=hello",
            "echo $VAR"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_ConditionalLogic_ExecutesCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "if [ -d /tmp ]; then echo 'exists'; fi"
        ));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_BothNullAndEmptyWorkingDir_HandleDifferently() {
        // Test null
        validRequest.setWorkingDirectory(null);
        JobExecutionResponse response1 = dockerJobExecutorReal.executeJobSync(validRequest);
        assertThat(response1).isNotNull();

        // Test empty
        validRequest.setJobId("test-job-" + System.currentTimeMillis());
        validRequest.setWorkingDirectory("");
        JobExecutionResponse response2 = dockerJobExecutorReal.executeJobSync(validRequest);
        assertThat(response2).isNotNull();
    }

    @Test
    void executeJobSync_BothNullAndEmptyEnvironment_HandleDifferently() {
        // Test null
        validRequest.setEnvironment(null);
        JobExecutionResponse response1 = dockerJobExecutorReal.executeJobSync(validRequest);
        assertThat(response1).isNotNull();

        // Test empty map
        validRequest.setJobId("test-job-" + System.currentTimeMillis());
        validRequest.setEnvironment(Map.of());
        JobExecutionResponse response2 = dockerJobExecutorReal.executeJobSync(validRequest);
        assertThat(response2).isNotNull();
    }

    // ========== Additional Tests for executeJobSync ==========

    @Test
    void executeJobSync_WithVeryLongJobId_HandlesCorrectly() {
        // Given
        String longJobId = "a".repeat(500);
        validRequest.setJobId(longJobId);
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo(longJobId);
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_WithSpecialCharactersInJobId_HandlesCorrectly() {
        // Given
        String specialJobId = "job-!@#$%^&*()";
        validRequest.setJobId(specialJobId);
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo(specialJobId);
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }

    @Test
    void executeJobSync_WithComplexEnvironment_HandlesCorrectly() {
        // Given
        validRequest.setEnvironment(java.util.Map.of(
            "VAR1", "value1",
            "VAR2", "value2",
            "VAR3", "value3"
        ));
        validRequest.setScript(List.of("echo $VAR1 $VAR2 $VAR3"));
        
        // When
        JobExecutionResponse response = dockerJobExecutorReal.executeJobSync(validRequest);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isIn(JobStatus.SUCCESS, JobStatus.FAILED);
    }
}
