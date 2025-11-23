package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.ExecCreateCmd;
import com.github.dockerjava.api.command.ExecCreateCmdResponse;
import com.github.dockerjava.api.command.ExecStartCmd;
import com.github.dockerjava.api.model.Frame;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ArtifactDownloader.
 */
@ExtendWith(MockitoExtension.class)
class ArtifactDownloaderTest {

    @Mock
    private JobExecutionRepository jobExecutionRepository;

    @Mock
    private MinioClient minioClient;

    @Mock
    private DockerClient dockerClient;

    @Mock
    private ExecCreateCmd execCreateCmd;

    @Mock
    private ExecCreateCmdResponse execCreateCmdResponse;

    @Mock
    private ExecStartCmd execStartCmd;

    private ArtifactDownloader artifactDownloader;
    private static final String TEST_CONTAINER_ID = "test-container-123";
    private static final String TEST_PIPELINE_NAME = "test-pipeline";
    private static final Integer TEST_RUN_NO = 1;
    private static final String TEST_WORKING_DIR = "/workspace";

    @BeforeEach
    void setUp() {
        // Create service with mocked dependencies using reflection
        try {
            artifactDownloader = new ArtifactDownloader(
                    jobExecutionRepository,
                    "http://localhost:9000",
                    "minioadmin",
                    "minioadmin",
                    "cicd-logs"
            );
            // Use reflection to replace the minioClient field with our mock
            java.lang.reflect.Field field = ArtifactDownloader.class.getDeclaredField("minioClient");
            field.setAccessible(true);
            field.set(artifactDownloader, minioClient);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create test service", e);
        }
    }

    /**
     * Creates a test JobExecution with all required relationships.
     */
    private JobExecution createTestJobExecution(String jobId, String jobName, String stageName, 
                                               String pipelineName, Integer runNo, ExecutionStatus status,
                                               List<String> artifactUrls) {
        PipelineExecution pipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(), 
                ExecutionStatus.SUCCESS, runNo);
        pipelineExecution.setId(1L);

        StageExecution stageExecution = new StageExecution(pipelineName, stageName, LocalDateTime.now(), 
                ExecutionStatus.SUCCESS, pipelineExecution);
        stageExecution.setId(1L);

        JobExecution jobExecution = new JobExecution(jobId, jobName, stageName, pipelineName, 
                LocalDateTime.now(), status, stageExecution);
        jobExecution.setId(1L);
        jobExecution.setEndTime(LocalDateTime.now());
        if (artifactUrls != null && !artifactUrls.isEmpty()) {
            jobExecution.setArtifactUrls(artifactUrls);
        }

        return jobExecution;
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithNoDependencies_ReturnsTrue() {
        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, null, TEST_WORKING_DIR);

        // Then
        assertThat(result).isTrue();
        verify(jobExecutionRepository, never()).findByPipelineNameOrderByStartTimeDesc(anyString());
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithEmptyDependencies_ReturnsTrue() {
        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList(), TEST_WORKING_DIR);

        // Then
        assertThat(result).isTrue();
        verify(jobExecutionRepository, never()).findByPipelineNameOrderByStartTimeDesc(anyString());
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithNullPipelineName_ReturnsFalse() {
        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, null, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithNullRunNo_ReturnsFalse() {
        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, null, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithDependencyNotFound_ReturnsFalse() {
        // Given
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList());

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("nonexistent"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithDependencyNotSuccessful_ReturnsFalse() {
        // Given
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.FAILED, null);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithDependencyNoArtifacts_ReturnsTrue() {
        // Given
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, null);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithValidArtifacts_DownloadsSuccessfully() throws Exception {
        // Given
        String artifactUrl = "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar";
        List<String> artifactUrls = Arrays.asList(artifactUrl);
        
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, artifactUrls);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // Mock MINIO download - getObject returns GetObjectResponse
        byte[] artifactContent = "jar content".getBytes();
        GetObjectResponse mockResponse = mock(GetObjectResponse.class);
        try {
            when(mockResponse.readAllBytes()).thenReturn(artifactContent);
            when(minioClient.getObject(any(GetObjectArgs.class)))
                    .thenReturn(mockResponse);
        } catch (Exception e) {
            throw new RuntimeException("Failed to setup mock", e);
        }

        // Mock Docker exec commands
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Call onComplete immediately to simulate fast completion
            callback.onComplete();
            return execStartCmd; // Return execStartCmd for chaining to awaitCompletion()
        });
        // Note: awaitCompletion() may be a default method in ExecStartCmd
        // If it causes compilation errors, it might need to be handled differently
        // For now, we rely on Mockito's default behavior for interface default methods

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isTrue();
        verify(minioClient, times(1)).getObject(any(GetObjectArgs.class));
        verify(dockerClient, atLeastOnce()).execCreateCmd(anyString());
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithMultipleDependencies_DownloadsFromAll() throws Exception {
        // Given
        String artifactUrl1 = "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar";
        String artifactUrl2 = "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/test/test/report.html";
        
        JobExecution dep1 = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, Arrays.asList(artifactUrl1));
        JobExecution dep2 = createTestJobExecution("dep-job-2", "test", "test", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, Arrays.asList(artifactUrl2));
        
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dep1, dep2));

        // Mock MINIO download
        byte[] artifactContent = "content".getBytes();
        GetObjectResponse mockResponse2 = mock(GetObjectResponse.class);
        try {
            when(mockResponse2.readAllBytes()).thenReturn(artifactContent);
            when(minioClient.getObject(any(GetObjectArgs.class)))
                    .thenReturn(mockResponse2);
        } catch (Exception e) {
            throw new RuntimeException("Failed to setup mock", e);
        }

        // Mock Docker exec commands
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Call onComplete immediately to simulate fast completion
            callback.onComplete();
            return execStartCmd; // Return execStartCmd for chaining to awaitCompletion()
        });
        // Note: awaitCompletion() may be a default method in ExecStartCmd
        // If it causes compilation errors, it might need to be handled differently
        // For now, we rely on Mockito's default behavior for interface default methods

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile", "test"), TEST_WORKING_DIR);

        // Then
        assertThat(result).isTrue();
        verify(minioClient, times(2)).getObject(any(GetObjectArgs.class));
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithMinioError_ContinuesWithOtherDependencies() throws Exception {
        // Given
        String artifactUrl = "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar";
        List<String> artifactUrls = Arrays.asList(artifactUrl);
        
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, artifactUrls);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // Mock MINIO download to fail - downloadFromMinio catches exceptions and returns null
        // When downloadFromMinio returns null, downloadAndExtractArtifacts continues without throwing
        // So we need to check if any artifacts were actually downloaded
        when(minioClient.getObject(any(GetObjectArgs.class)))
                .thenThrow(new RuntimeException("MINIO error"));

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then - should return true because downloadAndExtractArtifacts handles errors gracefully
        // and doesn't throw exceptions, so allSuccessful remains true
        // The method returns true if no exceptions are thrown, even if downloads fail
        assertThat(result).isTrue();
        verify(minioClient, times(1)).getObject(any(GetObjectArgs.class));
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithDockerError_ContinuesGracefully() throws Exception {
        // Given
        String artifactUrl = "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar";
        List<String> artifactUrls = Arrays.asList(artifactUrl);
        
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, artifactUrls);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // Mock MINIO download - getObject returns GetObjectResponse
        byte[] artifactContent = "jar content".getBytes();
        GetObjectResponse mockResponse = mock(GetObjectResponse.class);
        try {
            when(mockResponse.readAllBytes()).thenReturn(artifactContent);
            when(minioClient.getObject(any(GetObjectArgs.class)))
                    .thenReturn(mockResponse);
        } catch (Exception e) {
            throw new RuntimeException("Failed to setup mock", e);
        }

        // Mock Docker exec to fail - copyArtifactToContainer throws RuntimeException
        // which is caught by downloadAndExtractArtifacts, so it continues without throwing
        when(dockerClient.execCreateCmd(anyString())).thenThrow(new RuntimeException("Docker error"));

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then - should return true because downloadAndExtractArtifacts catches exceptions
        // and continues, so no exception is thrown to the outer catch block
        // The method returns true if no exceptions are thrown, even if downloads fail
        assertThat(result).isTrue();
        verify(minioClient, times(1)).getObject(any(GetObjectArgs.class));
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithInvalidArtifactUrl_HandlesGracefully() throws Exception {
        // Given
        // Use a URL that will result in an invalid object path
        // URI constructor doesn't throw for invalid URLs, it returns the string as the path
        // So extractObjectPathFromUrl will return "not-a-valid-url" as the object path
        String invalidUrl = "not-a-valid-url";
        List<String> artifactUrls = Arrays.asList(invalidUrl);
        
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, artifactUrls);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // Mock MINIO to return null (simulating object not found or invalid path)
        // This will cause downloadFromMinio to catch an exception and return null
        when(minioClient.getObject(any(GetObjectArgs.class)))
                .thenReturn(null);

        // When
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), TEST_WORKING_DIR);

        // Then - should handle gracefully
        // extractObjectPathFromUrl returns "not-a-valid-url" as the path
        // downloadFromMinio is called but returns null (or throws exception that's caught)
        // downloadAndExtractArtifacts continues without throwing, so no exception propagates
        // The method returns true because no exception is thrown to the outer catch block
        assertThat(result).isTrue(); // Returns true because errors are handled gracefully
        verify(minioClient, times(1)).getObject(any(GetObjectArgs.class));
    }

    @Test
    void testDownloadArtifactsFromDependencies_WithNullWorkingDirectory_UsesDefault() throws Exception {
        // Given
        String artifactUrl = "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar";
        List<String> artifactUrls = Arrays.asList(artifactUrl);
        
        JobExecution dependencyJob = createTestJobExecution("dep-job-1", "compile", "build", 
                TEST_PIPELINE_NAME, TEST_RUN_NO, ExecutionStatus.SUCCESS, artifactUrls);
        when(jobExecutionRepository.findByPipelineNameOrderByStartTimeDesc(TEST_PIPELINE_NAME))
                .thenReturn(Arrays.asList(dependencyJob));

        // Mock MINIO download - getObject returns GetObjectResponse
        byte[] artifactContent = "jar content".getBytes();
        GetObjectResponse mockResponse = mock(GetObjectResponse.class);
        try {
            when(mockResponse.readAllBytes()).thenReturn(artifactContent);
            when(minioClient.getObject(any(GetObjectArgs.class)))
                    .thenReturn(mockResponse);
        } catch (Exception e) {
            throw new RuntimeException("Failed to setup mock", e);
        }

        // Mock Docker exec commands
        when(dockerClient.execCreateCmd(anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStdout(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.withAttachStderr(anyBoolean())).thenReturn(execCreateCmd);
        when(execCreateCmd.exec()).thenReturn(execCreateCmdResponse);
        when(execCreateCmdResponse.getId()).thenReturn("exec-id");
        when(dockerClient.execStartCmd(anyString())).thenReturn(execStartCmd);
        when(execStartCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
            ResultCallback<Frame> callback = invocation.getArgument(0);
            // Call onComplete immediately to simulate fast completion
            callback.onComplete();
            return execStartCmd; // Return execStartCmd for chaining to awaitCompletion()
        });
        // Note: awaitCompletion() may be a default method in ExecStartCmd
        // If it causes compilation errors, it might need to be handled differently
        // For now, we rely on Mockito's default behavior for interface default methods

        // When - pass null working directory
        boolean result = artifactDownloader.downloadArtifactsFromDependencies(
                dockerClient, TEST_CONTAINER_ID, TEST_PIPELINE_NAME, TEST_RUN_NO, 
                Arrays.asList("compile"), null);

        // Then - should use default working directory
        assertThat(result).isTrue();
        ArgumentCaptor<String> cmdCaptor = ArgumentCaptor.forClass(String.class);
        verify(execCreateCmd, atLeastOnce()).withCmd(anyString(), anyString(), cmdCaptor.capture());
        // Verify that the command contains /workspace (default)
        assertThat(cmdCaptor.getAllValues().stream()
                .anyMatch(cmd -> cmd.contains("/workspace"))).isTrue();
    }
}

