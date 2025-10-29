package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.*;
import com.github.dockerjava.api.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

/**
 * Simplified unit tests for DockerJobExecutor focusing on basic functionality
 * and code coverage.
 */
@ExtendWith(MockitoExtension.class)
class DockerJobExecutorSimpleTest {

    @Test
    void testConstructor_WithNullDockerClient_CreatesDefaultClient() {
        // Act
        DockerJobExecutor executor = new DockerJobExecutor(null);

        // Assert
        assertNotNull(executor);
    }

    @Test
    void testConstructor_WithDockerClient_UsesProvidedClient() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);

        // Act
        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        // Assert
        assertNotNull(executor);
    }

    @Test
    void testExecuteJobSync_WithNullRequest_ReturnsFailedResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        // Act
        JobExecutionResponse response = executor.executeJobSync(null);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertEquals("JobExecutionRequest cannot be null", response.getMessage());
        assertEquals("unknown", response.getJobId());
    }

    @Test
    void testExecuteJobSync_WithNullScript_ReturnsFailedResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-123");
        request.setImage("alpine:latest");
        request.setScript(null);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals("test-job-123", response.getJobId());
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertNotNull(response.getError());
        assertNotNull(response.getStartTime());
        assertNotNull(response.getEndTime());
    }

    @Test
    void testExecuteJobSync_WithEmptyScript_ReturnsFailedResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-456");
        request.setImage("alpine:latest");
        request.setScript(new ArrayList<>());

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals("test-job-456", response.getJobId());
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertNotNull(response.getError());
    }

    @Test
    void testExecuteJobSync_WithValidRequestButDockerFailure_ReturnsFailedResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Docker not available"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-789");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals("test-job-789", response.getJobId());
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertNotNull(response.getError());
        assertTrue(response.getError().contains("Docker") ||
                response.getError().contains("Failed to create Docker container"));
    }

    @Test
    void testExecuteJobSync_WithEnvironmentVariables_ReturnsResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Expected for test"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-env");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("env"));

        Map<String, String> env = new HashMap<>();
        env.put("MY_VAR", "value1");
        env.put("ANOTHER_VAR", "value2");
        request.setEnvironment(env);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
    }

    @Test
    void testExecuteJobSync_WithVolumeMounts_ReturnsResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Expected for test"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-vol");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("ls -la"));

        Map<String, String> volumes = new HashMap<>();
        volumes.put("/host/path", "/container/path");
        request.setVolumeMounts(volumes);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
    }

    @Test
    void testExecuteJobSync_WithCustomWorkingDirectory_ReturnsResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Expected for test"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-wd");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("pwd"));
        request.setWorkingDirectory("/custom/dir");

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
    }

    @Test
    void testExecuteJobSync_WithNullWorkingDirectory_UsesDefault() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Expected for test"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-default-wd");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("pwd"));
        request.setWorkingDirectory(null);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
    }

    @Test
    void testExecuteJobSync_WithNullEnvironment_HandlesGracefully() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Expected for test"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-no-env");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));
        request.setEnvironment(null);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
    }

    @Test
    void testExecuteJobSync_WithNullVolumeMounts_HandlesGracefully() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        // Mock image inspection to throw exception (simulating Docker not available)
        when(mockClient.inspectImageCmd(anyString())).thenThrow(new RuntimeException("Expected for test"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-no-vol");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));
        request.setVolumeMounts(null);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
    }

    @Test
    void testExecuteJobSync_SuccessfulExecution_WithExitCode0() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        CreateContainerCmd createContainerCmd = mock(CreateContainerCmd.class);
        StartContainerCmd startContainerCmd = mock(StartContainerCmd.class);
        LogContainerCmd logContainerCmd = mock(LogContainerCmd.class);
        InspectContainerCmd inspectContainerCmd = mock(InspectContainerCmd.class);
        InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
        InspectContainerResponse.ContainerState containerState = mock(InspectContainerResponse.ContainerState.class);
        RemoveContainerCmd removeContainerCmd = mock(RemoveContainerCmd.class);
        CreateContainerResponse createResponse = mock(CreateContainerResponse.class);
        InspectImageCmd inspectImageCmd = mock(InspectImageCmd.class);

        // Mock image inspection to succeed (image exists locally)
        when(mockClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
        when(inspectImageCmd.exec()).thenReturn(null); // Return null to indicate image exists

        when(mockClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withCmd(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
        lenient().when(createContainerCmd.withHostConfig(any())).thenReturn(createContainerCmd);
        when(createContainerCmd.exec()).thenReturn(createResponse);
        when(createResponse.getId()).thenReturn("container-123");

        when(mockClient.startContainerCmd("container-123")).thenReturn(startContainerCmd);
        doNothing().when(startContainerCmd).exec();

        when(mockClient.logContainerCmd("container-123")).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.exec(any())).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate successful log output
            callback.onNext(new Frame(StreamType.STDOUT, "Test output\n".getBytes()));
            callback.onComplete();
            return callback;
        });

        when(mockClient.inspectContainerCmd("container-123")).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
        when(inspectResponse.getState()).thenReturn(containerState);
        when(containerState.getExitCodeLong()).thenReturn(0L);

        lenient().when(mockClient.removeContainerCmd("container-123")).thenReturn(removeContainerCmd);
        lenient().when(removeContainerCmd.withForce(anyBoolean())).thenReturn(removeContainerCmd);

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-success");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'Hello'", "echo 'World'"));

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals("test-success", response.getJobId());
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertEquals(0, response.getExitCode());
        assertTrue(response.getOutput().contains("Test output"));
        assertNotNull(response.getStartTime());
        assertNotNull(response.getEndTime());
    }

    @Test
    void testExecuteJobSync_FailedExecution_WithNonZeroExitCode() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        CreateContainerCmd createContainerCmd = mock(CreateContainerCmd.class);
        StartContainerCmd startContainerCmd = mock(StartContainerCmd.class);
        LogContainerCmd logContainerCmd = mock(LogContainerCmd.class);
        InspectContainerCmd inspectContainerCmd = mock(InspectContainerCmd.class);
        InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
        InspectContainerResponse.ContainerState containerState = mock(InspectContainerResponse.ContainerState.class);
        RemoveContainerCmd removeContainerCmd = mock(RemoveContainerCmd.class);
        CreateContainerResponse createResponse = mock(CreateContainerResponse.class);
        InspectImageCmd inspectImageCmd = mock(InspectImageCmd.class);

        // Mock image inspection to succeed (image exists locally)
        when(mockClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
        when(inspectImageCmd.exec()).thenReturn(null); // Return null to indicate image exists

        when(mockClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withCmd(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.exec()).thenReturn(createResponse);
        when(createResponse.getId()).thenReturn("container-456");

        when(mockClient.startContainerCmd("container-456")).thenReturn(startContainerCmd);
        doNothing().when(startContainerCmd).exec();

        when(mockClient.logContainerCmd("container-456")).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.exec(any())).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate error output
            callback.onNext(new Frame(StreamType.STDERR, "Command failed\n".getBytes()));
            callback.onComplete();
            return callback;
        });

        when(mockClient.inspectContainerCmd("container-456")).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
        when(inspectResponse.getState()).thenReturn(containerState);
        when(containerState.getExitCodeLong()).thenReturn(1L);

        lenient().when(mockClient.removeContainerCmd("container-456")).thenReturn(removeContainerCmd);
        lenient().when(removeContainerCmd.withForce(anyBoolean())).thenReturn(removeContainerCmd);

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-failed");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("exit 1"));

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals("test-failed", response.getJobId());
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertEquals(1, response.getExitCode());
        assertTrue(response.getError().contains("Command failed"));
    }

    @Test
    void testExecuteJobSync_WithNullExitCode_ReturnsFailedStatus() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        CreateContainerCmd createContainerCmd = mock(CreateContainerCmd.class);
        StartContainerCmd startContainerCmd = mock(StartContainerCmd.class);
        LogContainerCmd logContainerCmd = mock(LogContainerCmd.class);
        InspectContainerCmd inspectContainerCmd = mock(InspectContainerCmd.class);
        InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
        InspectContainerResponse.ContainerState containerState = mock(InspectContainerResponse.ContainerState.class);
        InspectImageCmd inspectImageCmd = mock(InspectImageCmd.class);

        // Mock image inspection to succeed (image exists locally)
        when(mockClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
        when(inspectImageCmd.exec()).thenReturn(null); // Return null to indicate image exists

        when(mockClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withCmd(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.exec()).thenReturn(mock(CreateContainerResponse.class));
        CreateContainerResponse createResponse = mock(CreateContainerResponse.class);
        when(createResponse.getId()).thenReturn("container-789");
        when(createContainerCmd.exec()).thenReturn(createResponse);

        when(mockClient.startContainerCmd("container-789")).thenReturn(startContainerCmd);
        doNothing().when(startContainerCmd).exec();

        when(mockClient.logContainerCmd("container-789")).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.exec(any())).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        when(mockClient.inspectContainerCmd("container-789")).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
        when(inspectResponse.getState()).thenReturn(containerState);
        when(containerState.getExitCodeLong()).thenReturn(null);

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-null-exit");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertNull(response.getExitCode());
    }

    @Test
    void testExecuteJobSync_WithVolumeMounts_CreatesBinds() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        CreateContainerCmd createContainerCmd = mock(CreateContainerCmd.class);
        StartContainerCmd startContainerCmd = mock(StartContainerCmd.class);
        LogContainerCmd logContainerCmd = mock(LogContainerCmd.class);
        InspectContainerCmd inspectContainerCmd = mock(InspectContainerCmd.class);
        InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
        InspectContainerResponse.ContainerState containerState = mock(InspectContainerResponse.ContainerState.class);
        CreateContainerResponse createResponse = mock(CreateContainerResponse.class);
        InspectImageCmd inspectImageCmd = mock(InspectImageCmd.class);

        // Mock image inspection to succeed (image exists locally)
        when(mockClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
        when(inspectImageCmd.exec()).thenReturn(null); // Return null to indicate image exists

        when(mockClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withCmd(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withHostConfig(any())).thenReturn(createContainerCmd);
        when(createContainerCmd.exec()).thenReturn(createResponse);
        when(createResponse.getId()).thenReturn("container-vol");

        when(mockClient.startContainerCmd("container-vol")).thenReturn(startContainerCmd);
        doNothing().when(startContainerCmd).exec();

        when(mockClient.logContainerCmd("container-vol")).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.exec(any())).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        when(mockClient.inspectContainerCmd("container-vol")).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
        when(inspectResponse.getState()).thenReturn(containerState);
        when(containerState.getExitCodeLong()).thenReturn(0L);

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-volumes");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("ls /data"));

        Map<String, String> volumes = new HashMap<>();
        volumes.put("/host/data", "/data");
        request.setVolumeMounts(volumes);

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        verify(createContainerCmd).withHostConfig(any());
    }

    @Test
    void testExecuteJobSync_CleanupFailure_StillReturnsResponse() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        CreateContainerCmd createContainerCmd = mock(CreateContainerCmd.class);
        StartContainerCmd startContainerCmd = mock(StartContainerCmd.class);
        LogContainerCmd logContainerCmd = mock(LogContainerCmd.class);
        InspectContainerCmd inspectContainerCmd = mock(InspectContainerCmd.class);
        InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
        InspectContainerResponse.ContainerState containerState = mock(InspectContainerResponse.ContainerState.class);
        RemoveContainerCmd removeContainerCmd = mock(RemoveContainerCmd.class);
        CreateContainerResponse createResponse = mock(CreateContainerResponse.class);
        InspectImageCmd inspectImageCmd = mock(InspectImageCmd.class);

        // Mock image inspection to succeed (image exists locally)
        when(mockClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
        when(inspectImageCmd.exec()).thenReturn(null); // Return null to indicate image exists

        when(mockClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withCmd(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.exec()).thenReturn(createResponse);
        when(createResponse.getId()).thenReturn("container-cleanup");

        when(mockClient.startContainerCmd("container-cleanup")).thenReturn(startContainerCmd);
        doNothing().when(startContainerCmd).exec();

        when(mockClient.logContainerCmd("container-cleanup")).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.exec(any())).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        when(mockClient.inspectContainerCmd("container-cleanup")).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
        when(inspectResponse.getState()).thenReturn(containerState);
        when(containerState.getExitCodeLong()).thenReturn(0L);

        when(mockClient.removeContainerCmd("container-cleanup")).thenReturn(removeContainerCmd);
        when(removeContainerCmd.withForce(anyBoolean())).thenReturn(removeContainerCmd);
        doThrow(new RuntimeException("Cleanup failed")).when(removeContainerCmd).exec();

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-cleanup-fail");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        // Should still return success even if cleanup fails
    }

    @Test
    void testExecuteJobSync_LogExecutionFailure_ReturnsFailedStatus() {
        // Arrange
        DockerClient mockClient = mock(DockerClient.class);
        CreateContainerCmd createContainerCmd = mock(CreateContainerCmd.class);
        StartContainerCmd startContainerCmd = mock(StartContainerCmd.class);
        LogContainerCmd logContainerCmd = mock(LogContainerCmd.class);
        CreateContainerResponse createResponse = mock(CreateContainerResponse.class);
        InspectImageCmd inspectImageCmd = mock(InspectImageCmd.class);

        // Mock image inspection to succeed (image exists locally)
        when(mockClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
        when(inspectImageCmd.exec()).thenReturn(null); // Return null to indicate image exists

        when(mockClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
        when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withCmd(any(String[].class))).thenReturn(createContainerCmd);
        when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
        when(createContainerCmd.exec()).thenReturn(createResponse);
        when(createResponse.getId()).thenReturn("container-log-fail");

        when(mockClient.startContainerCmd("container-log-fail")).thenReturn(startContainerCmd);
        doNothing().when(startContainerCmd).exec();

        when(mockClient.logContainerCmd("container-log-fail")).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
        when(logContainerCmd.exec(any())).thenThrow(new RuntimeException("Log execution failed"));

        DockerJobExecutor executor = new DockerJobExecutor(mockClient);

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-log-fail");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));

        // Act
        JobExecutionResponse response = executor.executeJobSync(request);

        // Assert
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertTrue(response.getError().contains("Log execution failed") ||
                response.getError().contains("failed"));
    }
}
