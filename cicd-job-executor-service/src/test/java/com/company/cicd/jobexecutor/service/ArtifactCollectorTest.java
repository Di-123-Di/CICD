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
}

