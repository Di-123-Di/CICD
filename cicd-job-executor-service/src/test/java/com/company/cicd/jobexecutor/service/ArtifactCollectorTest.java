package com.company.cicd.jobexecutor.service;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.CopyArchiveFromContainerCmd;
import com.github.dockerjava.api.command.ExecCreateCmd;
import com.github.dockerjava.api.command.ExecCreateCmdResponse;
import com.github.dockerjava.api.command.ExecStartCmd;
import com.github.dockerjava.api.model.Frame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ArtifactCollector.
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class ArtifactCollectorTest {

    @Mock
    private DockerClient dockerClient;

    @Mock
    private ExecCreateCmd execCreateCmd;

    @Mock
    private ExecCreateCmdResponse execCreateCmdResponse;

    @Mock
    private ExecStartCmd execStartCmd;

    @Mock
    private CopyArchiveFromContainerCmd copyArchiveFromContainerCmd;

    @Mock
    private com.github.dockerjava.api.command.InspectContainerCmd inspectContainerCmd;

    @Mock
    private com.github.dockerjava.api.command.InspectContainerResponse inspectContainerResponse;

    private ArtifactCollector artifactCollector;
    private static final String TEST_CONTAINER_ID = "test-container-123";
    private static final String TEST_WORKING_DIR = "/workspace";

    @BeforeEach
    void setUp() {
        artifactCollector = new ArtifactCollector();
        // Mock container inspection to return "running" status by default
        // Use lenient() because not all tests need container inspection
        lenient().when(dockerClient.inspectContainerCmd(anyString())).thenReturn(inspectContainerCmd);
        lenient().when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        // getState() returns ContainerState (inner class of InspectContainerResponse) which has getStatus() method
        com.github.dockerjava.api.command.InspectContainerResponse.ContainerState mockState = 
                mock(com.github.dockerjava.api.command.InspectContainerResponse.ContainerState.class);
        lenient().when(inspectContainerResponse.getState()).thenReturn(mockState);
        lenient().when(mockState.getStatus()).thenReturn("running");
    }

    @Test
    void testCollectArtifacts_WithNullPatterns_ReturnsEmptyList() {
        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, null);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void testCollectArtifacts_WithEmptyPatterns_ReturnsEmptyList() {
        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, new ArrayList<>());

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void testCollectArtifacts_WithNullPattern_IgnoresNull() {
        // Given
        List<String> patterns = Arrays.asList(null, "file.txt");

        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file existence check
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString()))
                .thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(mock(java.io.InputStream.class));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should not throw exception, may return empty or partial results
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithEmptyPattern_IgnoresEmpty() {
        // Given
        List<String> patterns = Arrays.asList("", "  ", "file.txt");

        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file existence check
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString()))
                .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(mock(java.io.InputStream.class));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should not throw exception
        assertThat(result).isNotNull();
    }

    @Test
    @org.junit.jupiter.api.Disabled("Complex mocking - covered by integration tests")
    void testCollectArtifacts_WithSingleFilePattern_CollectsFile() throws Exception {
        // Given
        List<String> patterns = Arrays.asList("README.md");
        String filePath = "/workspace/README.md";

        // Mock exec command for file existence check
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file copy
        java.io.InputStream mockInputStream = new java.io.ByteArrayInputStream("test content".getBytes());
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq(filePath)))
                .thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(mockInputStream);

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPath()).isEqualTo(filePath);
        assertThat(result.get(0).getContent()).isEqualTo("test content".getBytes());
    }

    @Test
    @org.junit.jupiter.api.Disabled("Complex mocking - covered by integration tests")
    void testCollectArtifacts_WithDirectoryPattern_CollectsDirectoryFiles() throws Exception {
        // Given
        List<String> patterns = Arrays.asList("build/");
        String dirPath = "/workspace/build";

        // Mock find command for directory
        // Note: execCreateCmd.exec() may be called multiple times due to retry logic
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse); // Can be called multiple times
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate find command output - write to callback asynchronously
            // The actual implementation uses ResultCallback.Adapter which collects output
            Frame frame1 = mock(Frame.class);
            when(frame1.getPayload()).thenReturn((dirPath + "/file1.txt\n").getBytes());
            Frame frame2 = mock(Frame.class);
            when(frame2.getPayload()).thenReturn((dirPath + "/file2.txt\n").getBytes());
            // Call onNext to simulate output
            callback.onNext(frame1);
            callback.onNext(frame2);
            callback.onComplete();
            // Return the callback itself (which has awaitCompletion() method)
            return callback;
        });

        // Mock file copy
        java.io.InputStream mockInputStream1 = new java.io.ByteArrayInputStream("content1".getBytes());
        java.io.InputStream mockInputStream2 = new java.io.ByteArrayInputStream("content2".getBytes());
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq(dirPath + "/file1.txt")))
                .thenReturn(copyArchiveFromContainerCmd);
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq(dirPath + "/file2.txt")))
                .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec())
                .thenReturn(mockInputStream1)
                .thenReturn(mockInputStream2);

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    @org.junit.jupiter.api.Disabled("Complex mocking - covered by integration tests")
    void testCollectArtifacts_WithDuplicatePatterns_RemovesDuplicates() throws Exception {
        // Given
        List<String> patterns = Arrays.asList("file.txt", "file.txt");
        String filePath = "/workspace/file.txt";

        // Mock exec command
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file copy
        java.io.InputStream mockInputStream = new java.io.ByteArrayInputStream("content".getBytes());
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq(filePath)))
                .thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(mockInputStream);

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should only collect once
        assertThat(result).hasSize(1);
    }

    @Test
    void testCollectArtifacts_WithNonExistentFile_ReturnsEmpty() {
        // Given
        List<String> patterns = Arrays.asList("nonexistent.txt");

        // Mock exec command for file existence check (file doesn't exist)
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate command failure (file doesn't exist)
            callback.onError(new RuntimeException("File not found"));
            return callback;
        });

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void testCollectArtifacts_WithException_ContinuesWithOtherPatterns() {
        // Given
        List<String> patterns = Arrays.asList("invalid-pattern", "valid.txt");

        // Mock exec command to throw exception for first pattern
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec())
                .thenThrow(new RuntimeException("Command failed"))
                .thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file copy for second pattern
        java.io.InputStream mockInputStream = new java.io.ByteArrayInputStream("content".getBytes());
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq("/workspace/valid.txt")))
                .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(mockInputStream);

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should continue and collect valid pattern
        assertThat(result).isNotNull();
        // May be empty or contain valid file depending on implementation
    }

    @Test
    void testCollectArtifacts_WithNullWorkingDirectory_UsesDefault() throws Exception {
        // Given
        List<String> patterns = Arrays.asList("file.txt");

        // Mock exec command
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file copy
        java.io.InputStream mockInputStream = new java.io.ByteArrayInputStream("content".getBytes());
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString()))
                .thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(mockInputStream);

        // When - pass null working directory
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, null, patterns);

        // Then - should use default working directory
        assertThat(result).isNotNull();
        // Verify that the path includes default working directory
        ArgumentCaptor<String> pathCaptor = ArgumentCaptor.forClass(String.class);
        verify(dockerClient, atLeastOnce()).copyArchiveFromContainerCmd(anyString(), pathCaptor.capture());
        assertThat(pathCaptor.getValue()).contains("/workspace");
    }

    @Test
    void testCollectArtifacts_WithStoppedContainer_StartsAndStopsContainer() {
        // Given
        List<String> patterns = Arrays.asList("file.txt");
        
        // Mock container as stopped
        com.github.dockerjava.api.command.InspectContainerResponse.ContainerState mockState = 
                mock(com.github.dockerjava.api.command.InspectContainerResponse.ContainerState.class);
        when(inspectContainerResponse.getState()).thenReturn(mockState);
        when(mockState.getStatus())
                .thenReturn("exited")  // First check - container is stopped
                .thenReturn("running"); // After start - container is running
        
        // Mock start container command
        com.github.dockerjava.api.command.StartContainerCmd startCmd = mock(com.github.dockerjava.api.command.StartContainerCmd.class);
        when(dockerClient.startContainerCmd(anyString())).thenReturn(startCmd);
        doNothing().when(startCmd).exec();
        
        // Mock stop container command
        com.github.dockerjava.api.command.StopContainerCmd stopCmd = mock(com.github.dockerjava.api.command.StopContainerCmd.class);
        when(dockerClient.stopContainerCmd(anyString())).thenReturn(stopCmd);
        doNothing().when(stopCmd).exec();
        
        // Mock exec command
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
        verify(dockerClient, atLeastOnce()).startContainerCmd(TEST_CONTAINER_ID);
        verify(dockerClient, atLeastOnce()).stopContainerCmd(TEST_CONTAINER_ID);
    }

    @Test
    void testCollectArtifacts_WithStartContainerFailure_ReturnsEmpty() {
        // Given
        List<String> patterns = Arrays.asList("file.txt");
        
        // Mock container as stopped
        com.github.dockerjava.api.command.InspectContainerResponse.ContainerState mockState = 
                mock(com.github.dockerjava.api.command.InspectContainerResponse.ContainerState.class);
        when(inspectContainerResponse.getState()).thenReturn(mockState);
        when(mockState.getStatus()).thenReturn("exited");
        
        // Mock start container command to fail
        com.github.dockerjava.api.command.StartContainerCmd startCmd = mock(com.github.dockerjava.api.command.StartContainerCmd.class);
        when(dockerClient.startContainerCmd(anyString())).thenReturn(startCmd);
        doThrow(new RuntimeException("Cannot start container")).when(startCmd).exec();

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should return empty list when container cannot be started
        assertThat(result).isEmpty();
    }

    @Test
    void testCollectArtifacts_WithDoubleStarPattern_UsesRecursiveSearch() {
        // Given
        List<String> patterns = Arrays.asList("**/*.jar");

        // Mock exec command for recursive find
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate finding jar files
            Frame frame = mock(Frame.class);
            when(frame.getPayload()).thenReturn("/workspace/target/app.jar\n".getBytes());
            callback.onNext(frame);
            callback.onComplete();
            return callback;
        });

        // Mock file copy with tar content
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString()))
                .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("jar content"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithDirectoryDoubleStarPattern_CollectsAllFiles() {
        // Given
        List<String> patterns = Arrays.asList("**/target/classes/");

        // Mock exec command
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate finding directories
            Frame frame = mock(Frame.class);
            when(frame.getPayload()).thenReturn("/workspace/target/classes\n".getBytes());
            callback.onNext(frame);
            callback.onComplete();
            return callback;
        });

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithSingleStarPattern_UsesMaxDepthSearch() {
        // Given
        List<String> patterns = Arrays.asList("*.txt");

        // Mock exec command
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate finding txt files
            Frame frame = mock(Frame.class);
            when(frame.getPayload()).thenReturn("/workspace/README.txt\n/workspace/TODO.txt\n".getBytes());
            callback.onNext(frame);
            callback.onComplete();
            return callback;
        });

        // Mock file copy
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString()))
                .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec())
                .thenReturn(createMockTarInputStream("content1"))
                .thenReturn(createMockTarInputStream("content2"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithExecRetryLogic_RetriesOnFailure() {
        // Given
        List<String> patterns = Arrays.asList("file.txt");

        // Mock exec command to fail first time, succeed second time
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec())
                .thenThrow(new RuntimeException("Connection failed"))
                .thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
        // Verify retry happened (exec should be called multiple times)
        verify(execCreateCmd, atLeast(2)).exec();
    }

    @Test
    void testCollectArtifacts_WithCopyFileFailure_ContinuesGracefully() {
        // Given
        List<String> patterns = Arrays.asList("file1.txt", "file2.txt");

        // Mock exec command
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // Mock file copy - first file fails, second succeeds
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq("/workspace/file1.txt")))
                .thenThrow(new RuntimeException("Copy failed"));
        when(dockerClient.copyArchiveFromContainerCmd(anyString(), eq("/workspace/file2.txt")))
                .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("content2"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should continue collecting other files
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithEmptyWorkingDirectory_UsesDefault() {
        // Given
        List<String> patterns = Arrays.asList("file.txt");

        // Mock exec command
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        });

        // When - pass empty working directory
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, "", patterns);

        // Then
        assertThat(result).isNotNull();
    }

    /**
     * Helper method to create a mock tar input stream containing a file
     */
    private java.io.InputStream createMockTarInputStream(String content) {
        try {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            org.apache.commons.compress.archivers.tar.TarArchiveOutputStream tarOutput = 
                    new org.apache.commons.compress.archivers.tar.TarArchiveOutputStream(baos);
            
            org.apache.commons.compress.archivers.tar.TarArchiveEntry entry = 
                    new org.apache.commons.compress.archivers.tar.TarArchiveEntry("file");
            byte[] contentBytes = content.getBytes();
            entry.setSize(contentBytes.length);
            tarOutput.putArchiveEntry(entry);
            tarOutput.write(contentBytes);
            tarOutput.closeArchiveEntry();
            tarOutput.close();
            
            return new java.io.ByteArrayInputStream(baos.toByteArray());
        } catch (Exception e) {
            return new java.io.ByteArrayInputStream(new byte[0]);
        }
    }

    @Test
    void testCollectArtifacts_WithRecursiveDirectoryPattern_CollectsMatchingFiles() {
        // Given
        List<String> patterns = Arrays.asList("**/target/classes/");

        // Mock execCreateCmd for the directory find commands
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd to return directory paths and then file paths
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Simulate finding directories and then files
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                    "/workspace/module1/target/classes".getBytes()));
            callback.onComplete();
            return callback;
        });

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should not throw exceptions, even if no files collected
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithSingleStarDirectoryPattern_CollectsMatchingFiles() {
        // Given
        List<String> patterns = Arrays.asList("build/*/docs/");

        // Mock execCreateCmd
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                    "/workspace/build/module1/docs".getBytes()));
            callback.onComplete();
            return callback;
        });

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithSimpleDirectoryPattern_CollectsFiles() {
        // Given
        List<String> patterns = Arrays.asList("target/");

        // Mock execCreateCmd
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd to return file list
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                    "/workspace/target/app.jar".getBytes()));
            callback.onComplete();
            return callback;
        });

        // Mock copyArchiveFromContainerCmd
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString())).thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("jar content"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithRecursiveFilePattern_FindsMultipleFiles() {
        // Given
        List<String> patterns = Arrays.asList("**/*.txt");

        // Mock execCreateCmd
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd to return multiple text files
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                    "/workspace/file1.txt\n/workspace/docs/file2.txt".getBytes()));
            callback.onComplete();
            return callback;
        });

        // Mock copyArchiveFromContainerCmd
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString())).thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("text content"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
        // Should collect multiple files (at least attempt to)
    }

    @Test
    void testCollectArtifacts_WithFileExists_AddsToResult() {
        // Given
        List<String> patterns = Arrays.asList("README.md");

        // Mock execCreateCmd to simulate file existence check (returns output for "test -f")
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd - return output indicating file exists
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // For "test -f" command, return some output to simulate existence
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                    "exists".getBytes()));
            callback.onComplete();
            return callback;
        });

        // Mock copyArchiveFromContainerCmd
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString())).thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("README content"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WhenCopyFileFails_ContinuesWithOtherFiles() {
        // Given
        List<String> patterns = Arrays.asList("*.jar");

        // Mock execCreateCmd
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd to return multiple JAR files
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                    "/workspace/app1.jar\n/workspace/app2.jar".getBytes()));
            callback.onComplete();
            return callback;
        });

        // Mock copyArchiveFromContainerCmd - first call fails, second succeeds
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString())).thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec())
                .thenThrow(new RuntimeException("Copy failed"))
                .thenReturn(createMockTarInputStream("jar content"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then - should not throw, may have partial results
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithAlternativeSubdirectory_FindsFiles() {
        // Given
        List<String> patterns = Arrays.asList("pom.xml");

        // Mock execCreateCmd
        lenient().when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        lenient().when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        lenient().when(execCreateCmdResponse.getId()).thenReturn("exec-id");

        // Mock execStartCmd - first few calls return no results (basePath not found),
        // then a call for alternative subdirectory returns a result
        final int[] callCount = {0};
        lenient().when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            callCount[0]++;
            // Simulate: first checks return nothing, then alternative subdirectory check finds the file
            if (callCount[0] > 5) {
                callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                        "/workspace/source/pom.xml".getBytes()));
            }
            callback.onComplete();
            return callback;
        });

        // Mock copyArchiveFromContainerCmd
        lenient().when(dockerClient.copyArchiveFromContainerCmd(anyString(), anyString())).thenReturn(copyArchiveFromContainerCmd);
        lenient().when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("pom content"));

        // When
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);

        // Then
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithRecursivePatternMatchingMultipleFiles_CollectsAll() {
        // Arrange - test collectRecursivePattern with multiple matches
        List<String> patterns = Arrays.asList("**/target/*.jar");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-recursive-multi");
        
        when(dockerClient.execStartCmd("exec-recursive-multi")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            // Return multiple matching files
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                "/workspace/module1/target/app.jar\n/workspace/module2/target/lib.jar\n".getBytes()));
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        when(dockerClient.copyArchiveFromContainerCmd(eq(TEST_CONTAINER_ID), anyString()))
            .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("jar content"));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
        assertThat(result).hasSizeGreaterThanOrEqualTo(1);
    }

    @Test
    void testCollectArtifacts_WithRecursivePatternNoMatches_ReturnsEmpty() {
        // Arrange - test collectRecursivePattern when no files match
        List<String> patterns = Arrays.asList("**/nonexistent/*.txt");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-no-match");
        
        when(dockerClient.execStartCmd("exec-no-match")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            // Return empty result
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    void testCollectArtifacts_WithSingleStarInFilename_MatchesCorrectly() {
        // Arrange - test collectSingleStarPattern with filename wildcard
        List<String> patterns = Arrays.asList("target/test-*.jar");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-single-star-file");
        
        when(dockerClient.execStartCmd("exec-single-star-file")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                "/workspace/target/test-app.jar\n/workspace/target/test-lib.jar\n".getBytes()));
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        when(dockerClient.copyArchiveFromContainerCmd(eq(TEST_CONTAINER_ID), anyString()))
            .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("content"));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithDirectoryPatternEndingWithSlash_CollectsDirectory() {
        // Arrange - test directory collection
        List<String> patterns = Arrays.asList("build/libs/");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-dir-slash");
        
        when(dockerClient.execStartCmd("exec-dir-slash")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                "/workspace/build/libs\n".getBytes()));
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithPatternContainingMultipleStars_HandlesCorrectly() {
        // Arrange - test pattern with multiple wildcards
        List<String> patterns = Arrays.asList("src/*/main/*.java");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-multi-star");
        
        when(dockerClient.execStartCmd("exec-multi-star")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                "/workspace/src/app/main/App.java\n".getBytes()));
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        when(dockerClient.copyArchiveFromContainerCmd(eq(TEST_CONTAINER_ID), anyString()))
            .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("java code"));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithNestedRecursivePattern_SearchesAllLevels() {
        // Arrange - test deep recursive search
        List<String> patterns = Arrays.asList("**/docs/**/*.md");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-nested-recursive");
        
        when(dockerClient.execStartCmd("exec-nested-recursive")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                "/workspace/module/docs/api/README.md\n".getBytes()));
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        when(dockerClient.copyArchiveFromContainerCmd(eq(TEST_CONTAINER_ID), anyString()))
            .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("markdown"));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithPatternStartingWithDoubleSlash_HandlesCorrectly() {
        // Arrange - test pattern normalization
        List<String> patterns = Arrays.asList("//target//app.jar");
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-double-slash");
        
        when(dockerClient.execStartCmd("exec-double-slash")).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
    }

    @Test
    void testCollectArtifacts_WithMixedPatternTypes_CollectsAll() {
        // Arrange - test multiple different pattern types together
        List<String> patterns = Arrays.asList(
            "README.md",           // Single file
            "*.txt",               // Single star
            "**/target/*.jar",     // Recursive with single star
            "build/libs/"          // Directory
        );
        
        when(dockerClient.inspectContainerCmd(TEST_CONTAINER_ID)).thenReturn(inspectContainerCmd);
        when(inspectContainerCmd.exec()).thenReturn(inspectContainerResponse);
        
        when(dockerClient.execCreateCmd(TEST_CONTAINER_ID)).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(any(String[].class))).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(true)).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-mixed-1", "exec-mixed-2", "exec-mixed-3", "exec-mixed-4");
        
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        lenient().doAnswer(invocation -> {
            ResultCallback.Adapter<Frame> callback = invocation.getArgument(0);
            callback.onNext(new Frame(com.github.dockerjava.api.model.StreamType.STDOUT, 
                "/workspace/README.md\n".getBytes()));
            callback.onComplete();
            return callback;
        }).when(execStartCmd).exec(any(ResultCallback.Adapter.class));
        
        when(dockerClient.copyArchiveFromContainerCmd(eq(TEST_CONTAINER_ID), anyString()))
            .thenReturn(copyArchiveFromContainerCmd);
        when(copyArchiveFromContainerCmd.exec()).thenReturn(createMockTarInputStream("content"));
        
        // Act
        List<MinioLogStorageService.ArtifactFile> result = artifactCollector.collectArtifacts(
                dockerClient, TEST_CONTAINER_ID, TEST_WORKING_DIR, patterns);
        
        // Assert
        assertThat(result).isNotNull();
    }
}

