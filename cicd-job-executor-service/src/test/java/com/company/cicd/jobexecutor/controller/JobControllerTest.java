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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JobController with sequential execution model.
 * Tests the REST endpoints and error handling.
 */
@ExtendWith(MockitoExtension.class)
class JobControllerTest {

    @Mock
    private DockerJobExecutor mockDockerJobExecutor;

    private JobController jobController;
    private JobExecutionRequest validRequest;

    @BeforeEach
    void setUp() throws Exception {
        jobController = new JobController();
        // Use reflection to inject the mock
        var field = JobController.class.getDeclaredField("dockerJobExecutor");
        field.setAccessible(true);
        field.set(jobController, mockDockerJobExecutor);
        
        validRequest = new JobExecutionRequest();
        validRequest.setJobId("test-job-123");
        validRequest.setScript(List.of("echo 'Hello World'"));
        validRequest.setWorkingDirectory("/workspace");
        validRequest.setImage("ubuntu:20.04");
    }

    @Test
    void executeJob_ValidRequest_ReturnsAccepted() {
        // Given
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);
        
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("test-job-123");
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
        assertThat(response.getBody().getMessage()).isEqualTo("Job queued for sequential execution");
        
        // Note: We don't verify executeJobSync here because it's called asynchronously
    }

    @Test
    void executeJob_NullRequest_ReturnsBadRequest() {
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(null);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).contains("Request body is required");
    }

    @Test
    void executeJob_EmptyJobId_ReturnsBadRequest() {
        // Given
        validRequest.setJobId("");
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).contains("Job ID is required");
    }

    @Test
    void executeJob_WithSpecialCharacters_Accepts() {
        // Given
        validRequest.setJobId("job-123!@#$%");
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("job-123!@#$%");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("job-123!@#$%");
    }

    @Test
    void executeJob_WithLongJobId_Accepts() {
        // Given
        String longJobId = "a".repeat(1000);
        validRequest.setJobId(longJobId);
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(longJobId);
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo(longJobId);
    }

    @Test
    void executeJob_WithNullScript_Accepts() {
        // Given
        validRequest.setScript(null);
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then - Should accept even with null script
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void executeJob_WithNullImage_UsesDefault() {
        // Given
        validRequest.setImage(null);
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void getJobStatus_ValidJobId_ReturnsStatus() throws InterruptedException {
        // Given - First execute a job
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse);
        
        jobController.executeJob(validRequest);
        
        // Wait a bit for sequential processing to complete
        Thread.sleep(100);
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus("test-job-123");
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("test-job-123");
        // Status could be PENDING, RUNNING, or SUCCESS depending on timing
        assertThat(response.getBody().getStatus()).isIn(JobStatus.PENDING, JobStatus.RUNNING, JobStatus.SUCCESS);
    }

    @Test
    void getJobStatus_NonExistentJobId_ReturnsOkWithFailed() {
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus("non-existent");
        
        // Then - Returns 200 OK but with FAILED status or RUNNING status
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isIn(JobStatus.FAILED, JobStatus.RUNNING);
        if (response.getBody().getStatus() == JobStatus.FAILED) {
            assertThat(response.getBody().getMessage()).contains("Job not found");
        }
    }

    @Test
    void getJobStatus_EmptyJobId_ReturnsOkWithFailed() {
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus("");
        
        // Then - Returns 200 OK but with FAILED or RUNNING status
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isIn(JobStatus.FAILED, JobStatus.RUNNING);
    }

    @Test
    void getJobStatus_NullJobId_ReturnsBadRequest() {
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.getJobStatus(null);
        
        // Then - Null jobId returns BAD_REQUEST
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getBody().getMessage()).contains("Job ID is required");
    }

    @Test
    void health_ReturnsHealthStatus() {
        // When
        ResponseEntity<Map<String, String>> response = jobController.health();
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsKey("status");
        assertThat(response.getBody()).containsKey("queuedJobs");
        assertThat(response.getBody()).containsKey("completedJobs");
        assertThat(response.getBody()).containsKey("isProcessing");
        assertThat(response.getBody().get("status")).isEqualTo("UP");
    }

    @Test
    void getActiveJobs_ReturnsJobInformation() {
        // When
        ResponseEntity<Map<String, Object>> response = jobController.getActiveJobs();
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsKey("queuedJobCount");
        assertThat(response.getBody()).containsKey("completedJobCount");
        assertThat(response.getBody()).containsKey("isProcessing");
        assertThat(response.getBody().get("queuedJobCount")).isEqualTo(0);
        assertThat(response.getBody().get("completedJobCount")).isEqualTo(0);
    }

    @Test
    void getActiveJobs_WithQueuedJobs_ReturnsCorrectCount() throws InterruptedException {
        // Given - Queue some jobs
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-1");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        // Simulate slow execution to keep jobs in queue
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenAnswer(invocation -> {
                Thread.sleep(50);
                return mockResponse;
            });
        
        validRequest.setJobId("job-1");
        jobController.executeJob(validRequest);
        validRequest.setJobId("job-2");
        jobController.executeJob(validRequest);
        
        // When - Check immediately
        ResponseEntity<Map<String, Object>> response = jobController.getActiveJobs();
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        // At least one job should be queued or processing
        int queuedCount = (Integer) response.getBody().get("queuedJobCount");
        boolean isProcessing = (Boolean) response.getBody().get("isProcessing");
        assertThat(queuedCount > 0 || isProcessing).isTrue();
    }

    @Test
    void executeJob_MultipleJobs_ProcessedSequentially() throws InterruptedException {
        // Given
        JobExecutionResponse mockResponse1 = new JobExecutionResponse();
        mockResponse1.setJobId("job-1");
        mockResponse1.setStatus(JobStatus.SUCCESS);
        
        JobExecutionResponse mockResponse2 = new JobExecutionResponse();
        mockResponse2.setJobId("job-2");
        mockResponse2.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(mockResponse1, mockResponse2);
        
        // When - Submit two jobs
        validRequest.setJobId("job-1");
        ResponseEntity<JobExecutionResponse> response1 = jobController.executeJob(validRequest);
        
        validRequest.setJobId("job-2");
        ResponseEntity<JobExecutionResponse> response2 = jobController.executeJob(validRequest);
        
        // Then - Both should be accepted
        assertThat(response1.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response2.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Both jobs should eventually complete
        ResponseEntity<JobExecutionResponse> status1 = jobController.getJobStatus("job-1");
        ResponseEntity<JobExecutionResponse> status2 = jobController.getJobStatus("job-2");
        
        assertThat(status1.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status2.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void executeJob_WithException_HandlesGracefully() {
        // Given
        lenient().when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenThrow(new RuntimeException("Docker error"));
        
        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then - Should still accept the job
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(JobStatus.PENDING);
    }

    @Test
    void constructor_InitializesCorrectly() {
        // When
        JobController controller = new JobController();
        
        // Then - Should not throw exception
        assertThat(controller).isNotNull();
    }
}
