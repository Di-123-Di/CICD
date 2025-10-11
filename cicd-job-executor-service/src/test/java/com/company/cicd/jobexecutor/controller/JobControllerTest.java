package com.company.cicd.jobexecutor.controller;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JobController using Mockito.
 * Tests the REST endpoints and error handling to achieve 100% coverage.
 */
@ExtendWith(MockitoExtension.class)
class JobControllerTest {

    @Mock
    private DockerJobExecutor mockDockerJobExecutor;

    private JobController jobController;
    private JobExecutionRequest validRequest;

    @BeforeEach
    void setUp() {
        jobController = new JobController();
        // Use reflection to inject the mock
        try {
            var field = JobController.class.getDeclaredField("dockerJobExecutor");
            field.setAccessible(true);
            field.set(jobController, mockDockerJobExecutor);
        } catch (Exception e) {
            throw new RuntimeException("Failed to inject mock DockerJobExecutor", e);
        }
        
        validRequest = new JobExecutionRequest();
        validRequest.setJobId("test-job-123");
        validRequest.setScript(java.util.List.of("echo 'Hello World'"));
        validRequest.setWorkingDirectory("/workspace");
        validRequest.setImage("ubuntu:20.04");
    }

    @Test
    void executeJob_ValidRequest_ReturnsResponse() {
        // Given
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("test-job-123");
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
        assertThat(response.getBody().getMessage()).isEqualTo("Job execution started");
        
        verify(mockDockerJobExecutor).executeJob(validRequest);
    }

    @Test
    void executeJob_NullRequest_HandlesGracefully() {
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(null);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).isEqualTo("Request body is required");
    }

    @Test
    void executeJob_EmptyJobId_HandlesGracefully() {
        // Given
        validRequest.setJobId("");
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("unknown");
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).isEqualTo("Job ID is required");
    }

    @Test
    void executeJob_WithSpecialCharactersInJobId_HandlesGracefully() {
        // Given
        validRequest.setJobId("job-with-special-chars-123!@#$%");
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("job-with-special-chars-123!@#$%");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("job-with-special-chars-123!@#$%");
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void executeJob_WithLongJobId_HandlesGracefully() {
        // Given
        String longJobId = "a".repeat(1000);
        validRequest.setJobId(longJobId);
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(longJobId);
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo(longJobId);
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void executeJob_ExecutionFails_ReturnsErrorResponse() {
        // Given
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenThrow(new RuntimeException("Docker execution failed"));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).contains("Docker execution failed");
    }

    @Test
    void getJobStatus_ValidJobId_ReturnsStatus() {
        // Given
        String jobId = "test-job-123";
        JobExecutionResponse mockResponse = new JobExecutionResponse(jobId, JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.getJobStatus(jobId)).thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus(jobId);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo(jobId);
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.SUCCESS);
        
        verify(mockDockerJobExecutor).getJobStatus(jobId);
    }

    @Test
    void getJobStatus_NullJobId_HandlesGracefully() {
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus(null);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).isEqualTo("Job ID is required");
    }

    @Test
    void getJobStatus_EmptyJobId_HandlesGracefully() {
        // Given
        JobExecutionResponse mockResponse = new JobExecutionResponse("", JobStatus.FAILED);
        when(mockDockerJobExecutor.getJobStatus("")).thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus("");
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void getJobStatus_WithSpecialCharacters_HandlesGracefully() {
        // Given
        String jobId = "job-with-special-chars-123!@#$%";
        JobExecutionResponse mockResponse = new JobExecutionResponse(jobId, JobStatus.RUNNING);
        when(mockDockerJobExecutor.getJobStatus(jobId)).thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus(jobId);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo(jobId);
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.RUNNING);
    }

    @Test
    void getJobStatus_WithLongJobId_HandlesGracefully() {
        // Given
        String longJobId = "a".repeat(1000);
        JobExecutionResponse mockResponse = new JobExecutionResponse(longJobId, JobStatus.PENDING);
        when(mockDockerJobExecutor.getJobStatus(longJobId)).thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus(longJobId);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo(longJobId);
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void getJobStatus_ExecutionThrowsException_ReturnsFailed() {
        // Given
        String jobId = "test-job-123";
        when(mockDockerJobExecutor.getJobStatus(jobId))
            .thenThrow(new RuntimeException("Docker status check failed"));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus(jobId);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).contains("Docker status check failed");
    }

    @Test
    void executeJob_WithNullScript_HandlesGracefully() {
        // Given
        validRequest.setScript(null);
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void executeJob_WithNullWorkingDirectory_HandlesGracefully() {
        // Given
        validRequest.setWorkingDirectory(null);
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void executeJob_WithNullEnvironment_HandlesGracefully() {
        // Given
        validRequest.setEnvironment(null);
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void executeJob_WithNullImage_HandlesGracefully() {
        // Given
        validRequest.setImage(null);
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJob(any(JobExecutionRequest.class)))
            .thenReturn(CompletableFuture.completedFuture(mockResponse));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void health_ReturnsHealthStatus() {
        // When
        ResponseEntity<java.util.Map<String, String>> response = jobController.health();
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("UP");
        assertThat(response.getBody().get("service")).isEqualTo("Job Executor Service");
        assertThat(response.getBody().get("activeJobs")).isEqualTo("0");
    }

    @Test
    void getActiveJobs_ReturnsActiveJobs() {
        // When
        ResponseEntity<java.util.Map<String, Object>> response = jobController.getActiveJobs();
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("activeJobCount")).isEqualTo(0);
        assertThat(response.getBody().get("activeJobIds")).isInstanceOf(java.util.Set.class);
    }
}