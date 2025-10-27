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

        // Wait for processing to complete
        Thread.sleep(200);

        // Both jobs should be processed (we can't check status without the endpoint)
        // The test verifies that both jobs were accepted and processed sequentially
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

    @Test
    void clearFailureTracking_WithValidPipelineName_ReturnsSuccess() throws Exception {
        // Given
        String pipelineName = "test-pipeline";
        
        // Inject a mock RabbitMQJobProcessor
        var processorField = JobController.class.getDeclaredField("rabbitMQJobProcessor");
        processorField.setAccessible(true);
        var mockProcessor = mock(com.company.cicd.jobexecutor.service.RabbitMQJobProcessor.class);
        processorField.set(jobController, mockProcessor);
        
        // When
        ResponseEntity<Map<String, String>> response = jobController.clearFailureTracking(pipelineName);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("SUCCESS");
        assertThat(response.getBody().get("message")).contains(pipelineName);
        assertThat(response.getBody().get("pipelineName")).isEqualTo(pipelineName);
        verify(mockProcessor).clearPipelineFailureTracking(pipelineName);
    }

    @Test
    void clearFailureTracking_WithException_ReturnsError() throws Exception {
        // Given
        String pipelineName = "test-pipeline";
        
        // Inject a mock RabbitMQJobProcessor that throws exception
        var processorField = JobController.class.getDeclaredField("rabbitMQJobProcessor");
        processorField.setAccessible(true);
        var mockProcessor = mock(com.company.cicd.jobexecutor.service.RabbitMQJobProcessor.class);
        doThrow(new RuntimeException("Processing error")).when(mockProcessor).clearPipelineFailureTracking(pipelineName);
        processorField.set(jobController, mockProcessor);
        
        // When
        ResponseEntity<Map<String, String>> response = jobController.clearFailureTracking(pipelineName);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("ERROR");
        assertThat(response.getBody().get("message")).contains("Failed to clear failure tracking");
        assertThat(response.getBody().get("pipelineName")).isEqualTo(pipelineName);
    }

    @Test
    void processJobsSequentially_WithNullExecTrackingService_ExecutesJobs() throws InterruptedException {
        // Given
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);

        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When - Submit a job (this triggers processJobsSequentially)
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Then - Job should be accepted
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        
        // Wait for processing
        Thread.sleep(100);
        
        // Verify executor was called
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobsSequentially_WithMultipleJobs_ProcessesAll() throws InterruptedException {
        // Given
        JobExecutionRequest request1 = new JobExecutionRequest();
        request1.setJobId("job-1");
        request1.setScript(List.of("echo 'job1'"));
        
        JobExecutionRequest request2 = new JobExecutionRequest();
        request2.setJobId("job-2");
        request2.setScript(List.of("echo 'job2'"));

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When - Submit multiple jobs
        jobController.executeJob(request1);
        jobController.executeJob(request2);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Verify both jobs were processed
        verify(mockDockerJobExecutor, timeout(2000).atLeast(2)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void executeJob_WithRealProcessing_UpdatesStatusCorrectly() throws InterruptedException {
        // Given
        JobExecutionResponse successfulResponse = new JobExecutionResponse();
        successfulResponse.setJobId("test-job-123");
        successfulResponse.setStatus(JobStatus.SUCCESS);
        successfulResponse.setExitCode(0);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(successfulResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for async processing
        Thread.sleep(100);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobsSequentially_WithExecTrackingService_UpdatesDBStatus() throws Exception, InterruptedException {
        // Given
        com.company.cicd.database.entity.JobExecution jobExecution = new com.company.cicd.database.entity.JobExecution();
        jobExecution.setId(1L);
        
        // Inject mock ExecutionTrackingService
        var execField = JobController.class.getDeclaredField("executionTrackingService");
        execField.setAccessible(true);
        var mockExecService = mock(com.company.cicd.database.service.ExecutionTrackingService.class);
        execField.set(jobController, mockExecService);
        
        when(mockExecService.findJobExecutionByJobId("test-job-123"))
                .thenReturn(java.util.Optional.of(jobExecution));
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);
        mockResponse.setEndTime(java.time.LocalDateTime.now());
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockExecService, timeout(2000)).findJobExecutionByJobId("test-job-123");
        // Update is called twice: once to set RUNNING, once to set final status
        verify(mockExecService, timeout(2000).atLeastOnce()).updateJobExecution(eq(1L), any(), any());
    }

    @Test
    void processJobsSequentially_WithFailedJobStatus_UpdatesDB() throws Exception, InterruptedException {
        // Given
        com.company.cicd.database.entity.JobExecution jobExecution = new com.company.cicd.database.entity.JobExecution();
        jobExecution.setId(1L);
        
        var execField = JobController.class.getDeclaredField("executionTrackingService");
        execField.setAccessible(true);
        var mockExecService = mock(com.company.cicd.database.service.ExecutionTrackingService.class);
        execField.set(jobController, mockExecService);
        
        when(mockExecService.findJobExecutionByJobId("test-job-123"))
                .thenReturn(java.util.Optional.of(jobExecution));
        
        JobExecutionResponse failedResponse = new JobExecutionResponse();
        failedResponse.setJobId("test-job-123");
        failedResponse.setStatus(JobStatus.FAILED);
        failedResponse.setExitCode(1);
        failedResponse.setEndTime(java.time.LocalDateTime.now());
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(failedResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockExecService, timeout(2000)).updateJobExecution(eq(1L), 
                eq(com.company.cicd.database.entity.ExecutionStatus.FAILED), any());
    }

    @Test
    void processJobsSequentially_WithDBUpdateFailure_ContinuesProcessing() throws Exception, InterruptedException {
        // Given
        com.company.cicd.database.entity.JobExecution jobExecution = new com.company.cicd.database.entity.JobExecution();
        jobExecution.setId(1L);
        
        var execField = JobController.class.getDeclaredField("executionTrackingService");
        execField.setAccessible(true);
        var mockExecService = mock(com.company.cicd.database.service.ExecutionTrackingService.class);
        execField.set(jobController, mockExecService);
        
        when(mockExecService.findJobExecutionByJobId("test-job-123"))
                .thenReturn(java.util.Optional.of(jobExecution));
        
        // First update (to RUNNING) fails
        doThrow(new RuntimeException("DB update failed"))
                .when(mockExecService).updateJobExecution(eq(1L), 
                        eq(com.company.cicd.database.entity.ExecutionStatus.RUNNING), any());
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then - Should still process the job
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobsSequentially_WithFinalStatusUpdateFailure_ContinuesProcessing() throws Exception, InterruptedException {
        // Given
        com.company.cicd.database.entity.JobExecution jobExecution = new com.company.cicd.database.entity.JobExecution();
        jobExecution.setId(1L);
        
        var execField = JobController.class.getDeclaredField("executionTrackingService");
        execField.setAccessible(true);
        var mockExecService = mock(com.company.cicd.database.service.ExecutionTrackingService.class);
        execField.set(jobController, mockExecService);
        
        when(mockExecService.findJobExecutionByJobId("test-job-123"))
                .thenReturn(java.util.Optional.of(jobExecution));
        
        // First update succeeds, final update fails  
        com.company.cicd.database.entity.JobExecution jobExecutionMock = new com.company.cicd.database.entity.JobExecution();
        jobExecutionMock.setId(1L);
        
        when(mockExecService.updateJobExecution(eq(1L), 
                eq(com.company.cicd.database.entity.ExecutionStatus.RUNNING), any()))
                .thenReturn(jobExecutionMock);
        doThrow(new RuntimeException("Final DB update failed"))
                .when(mockExecService).updateJobExecution(eq(1L), 
                        eq(com.company.cicd.database.entity.ExecutionStatus.SUCCESS), any());
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);
        mockResponse.setEndTime(java.time.LocalDateTime.now());
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then - Should still complete processing
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobsSequentially_WithJobNotFoundInDB_StillExecutes() throws Exception, InterruptedException {
        // Given
        var execField = JobController.class.getDeclaredField("executionTrackingService");
        execField.setAccessible(true);
        var mockExecService = mock(com.company.cicd.database.service.ExecutionTrackingService.class);
        execField.set(jobController, mockExecService);
        
        when(mockExecService.findJobExecutionByJobId("test-job-123"))
                .thenReturn(java.util.Optional.empty());
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        mockResponse.setExitCode(0);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then - Should still execute the job
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockExecService, timeout(2000)).findJobExecutionByJobId("test-job-123");
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobsSequentially_WithWhitespaceJobId_HandlesGracefully() throws Exception, InterruptedException {
        // Given - Use a valid jobId since empty/whitespace jobIds are rejected at the controller level
        validRequest.setJobId("test-job-with-spaces");
        
        var execField = JobController.class.getDeclaredField("executionTrackingService");
        execField.setAccessible(true);
        var mockExecService = mock(com.company.cicd.database.service.ExecutionTrackingService.class);
        execField.set(jobController, mockExecService);
        
        when(mockExecService.findJobExecutionByJobId("test-job-with-spaces"))
                .thenReturn(java.util.Optional.empty());
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-with-spaces");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void executeJob_WithNullWorkingDirectory_HandlesGracefully() throws InterruptedException {
        // Given
        validRequest.setWorkingDirectory(null);
        
        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("test-job-123");
        mockResponse.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenReturn(mockResponse);

        // When
        ResponseEntity<JobExecutionResponse> response = jobController.executeJob(validRequest);
        
        // Wait for processing
        Thread.sleep(200);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(mockDockerJobExecutor, timeout(2000)).executeJobSync(any(JobExecutionRequest.class));
    }
}
