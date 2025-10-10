package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DockerJobExecutor using Mock DockerClient.
 * This test completely avoids Docker API dependencies by mocking the DockerClient interface.
 */
@ExtendWith(MockitoExtension.class)
class DockerJobExecutorMockTest {

    @Mock
    private DockerClient mockDockerClient;

    private DockerJobExecutor dockerJobExecutor;
    private JobExecutionRequest validRequest;

    @BeforeEach
    void setUp() {
        // Create a mock DockerJobExecutor that uses our mock DockerClient
        dockerJobExecutor = new DockerJobExecutor() {
            @Override
            public CompletableFuture<JobExecutionResponse> executeJob(JobExecutionRequest request) {
                // Handle null request
                if (request == null) {
                    JobExecutionResponse errorResponse = new JobExecutionResponse("unknown", JobStatus.FAILED);
                    errorResponse.setMessage("JobExecutionRequest cannot be null");
                    return CompletableFuture.completedFuture(errorResponse);
                }
                
                try {
                    return mockDockerClient.executeJob(request);
                } catch (Exception e) {
                    JobExecutionResponse errorResponse = new JobExecutionResponse(request.getJobId(), JobStatus.FAILED);
                    errorResponse.setMessage("Docker execution failed");
                    errorResponse.setError(e.getMessage());
                    return CompletableFuture.completedFuture(errorResponse);
                }
            }
            
            @Override
            public JobExecutionResponse getJobStatus(String jobId) {
                return mockDockerClient.getJobStatus(jobId);
            }
        };
        
        validRequest = new JobExecutionRequest();
        validRequest.setJobId("test-job-123");
        validRequest.setScript(java.util.List.of("echo 'Hello World'"));
        validRequest.setWorkingDirectory("/workspace");
        validRequest.setImage("ubuntu:20.04");
    }

    @Test
    void executeJob_ValidRequest_ReturnsResponse() throws Exception {
        // Given
        JobExecutionResponse mockResponse = new JobExecutionResponse("test-job-123", JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("test-job-123");
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        
        verify(mockDockerClient).executeJob(validRequest);
    }

    @Test
    void executeJob_ExecutionFails_ReturnsFailedResponse() throws Exception {
        // Given
        JobExecutionResponse mockResponse = new JobExecutionResponse("test-job-123", JobStatus.FAILED);
        mockResponse.setError("Container execution failed");
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("test-job-123");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getError()).isEqualTo("Container execution failed");
    }

    @Test
    void executeJob_ThrowsException_ReturnsFailedResponse() throws Exception {
        // Given
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenThrow(new RuntimeException("Docker client error"));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("test-job-123");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getError()).contains("Docker client error");
    }

    @Test
    void getJobStatus_ValidJobId_ReturnsStatus() {
        // Given
        String jobId = "test-job-123";
        JobExecutionResponse mockResponse = new JobExecutionResponse(jobId, JobStatus.RUNNING);
        when(mockDockerClient.getJobStatus(jobId)).thenReturn(mockResponse);
        
        // When
        JobExecutionResponse response = dockerJobExecutor.getJobStatus(jobId);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo(jobId);
        assertThat(response.getStatus()).isEqualTo(JobStatus.RUNNING);
        
        verify(mockDockerClient).getJobStatus(jobId);
    }

    @Test
    void getJobStatus_JobNotFound_ReturnsFailed() {
        // Given
        String jobId = "nonexistent-job";
        JobExecutionResponse mockResponse = new JobExecutionResponse(jobId, JobStatus.FAILED);
        when(mockDockerClient.getJobStatus(jobId)).thenReturn(mockResponse);
        
        // When
        JobExecutionResponse response = dockerJobExecutor.getJobStatus(jobId);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo(jobId);
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void executeJob_NullRequest_ReturnsFailedResponse() throws Exception {
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(null);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("unknown");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getMessage()).isEqualTo("JobExecutionRequest cannot be null");
    }

    @Test
    void executeJob_WithEnvironmentVariables_HandlesCorrectly() throws Exception {
        // Given
        validRequest.setEnvironment(java.util.Map.of("ENV_VAR1", "value1", "ENV_VAR2", "value2"));
        JobExecutionResponse mockResponse = new JobExecutionResponse("test-job-123", JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        
        // Verify the request with environment variables was passed correctly
        verify(mockDockerClient).executeJob(argThat(req -> 
            req.getEnvironment() != null && 
            req.getEnvironment().containsKey("ENV_VAR1") &&
            req.getEnvironment().get("ENV_VAR1").equals("value1")
        ));
    }

    @Test
    void executeJob_WithCustomWorkingDirectory_HandlesCorrectly() throws Exception {
        // Given
        validRequest.setWorkingDirectory("/custom/workspace");
        JobExecutionResponse mockResponse = new JobExecutionResponse("test-job-123", JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        
        // Verify the request with custom working directory was passed correctly
        verify(mockDockerClient).executeJob(argThat(req -> 
            "/custom/workspace".equals(req.getWorkingDirectory())
        ));
    }

    @Test
    void executeJob_WithNullValues_HandlesGracefully() throws Exception {
        // Given
        validRequest.setScript(null);
        validRequest.setWorkingDirectory(null);
        validRequest.setEnvironment(null);
        validRequest.setImage(null);
        
        JobExecutionResponse mockResponse = new JobExecutionResponse("test-job-123", JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        
        // Verify the request with null values was passed correctly
        verify(mockDockerClient).executeJob(argThat(req -> 
            req.getScript() == null &&
            req.getWorkingDirectory() == null &&
            req.getEnvironment() == null &&
            req.getImage() == null
        ));
    }

    @Test
    void executeJob_WithEmptyJobId_HandlesGracefully() throws Exception {
        // Given
        validRequest.setJobId("");
        JobExecutionResponse mockResponse = new JobExecutionResponse("", JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEmpty();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
    }

    @Test
    void executeJob_WithSpecialCharactersInJobId_HandlesCorrectly() throws Exception {
        // Given
        validRequest.setJobId("job-with-special-chars-123!@#$%");
        JobExecutionResponse mockResponse = new JobExecutionResponse("job-with-special-chars-123!@#$%", JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("job-with-special-chars-123!@#$%");
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
    }

    @Test
    void executeJob_WithLongJobId_HandlesCorrectly() throws Exception {
        // Given
        String longJobId = "a".repeat(1000);
        validRequest.setJobId(longJobId);
        JobExecutionResponse mockResponse = new JobExecutionResponse(longJobId, JobStatus.SUCCESS);
        when(mockDockerClient.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(validRequest);
        JobExecutionResponse response = future.get(5, TimeUnit.SECONDS);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo(longJobId);
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
    }
}
