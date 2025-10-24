package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.common.service.JobStatusUpdateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for RabbitMQJobProcessor.
 */
@ExtendWith(MockitoExtension.class)
class RabbitMQJobProcessorTest {

    @Mock
    private DockerJobExecutor mockDockerJobExecutor;
    
    @Mock
    private JobStatusUpdateService mockJobStatusUpdateService;

    private RabbitMQJobProcessor rabbitMQJobProcessor;
    private JobExecutionRequest validRequest;

    @BeforeEach
    void setUp() {
        rabbitMQJobProcessor = new RabbitMQJobProcessor(mockDockerJobExecutor, mockJobStatusUpdateService);
        
        validRequest = new JobExecutionRequest();
        validRequest.setJobId("test-job-123");
        validRequest.setJobName("Test Job");
        validRequest.setScript(List.of("echo 'Hello World'"));
        validRequest.setImage("ubuntu:20.04");
        validRequest.setWorkingDirectory("/workspace");
    }

    @Test
    void processJobRequest_SuccessfulExecution_ReturnsTrue() {
        // Given
        JobExecutionResponse successResponse = new JobExecutionResponse();
        successResponse.setJobId("test-job-123");
        successResponse.setStatus(JobStatus.SUCCESS);
        successResponse.setMessage("Job completed successfully");
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(successResponse);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_FailedExecution_ReturnsFalse() {
        // Given
        JobExecutionResponse failedResponse = new JobExecutionResponse();
        failedResponse.setJobId("test-job-123");
        failedResponse.setStatus(JobStatus.FAILED);
        failedResponse.setMessage("Job execution failed");
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(failedResponse);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isFalse();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_NullResponse_ReturnsFalse() {
        // Given
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(null);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isFalse();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_RunningStatus_ReturnsFalse() {
        // Given
        JobExecutionResponse runningResponse = new JobExecutionResponse();
        runningResponse.setJobId("test-job-123");
        runningResponse.setStatus(JobStatus.RUNNING);
        runningResponse.setMessage("Job is running");
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(runningResponse);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isFalse();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_DockerExecutorThrowsException_ReturnsFalse() {
        // Given
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenThrow(new RuntimeException("Docker execution failed"));

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isFalse();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithNullJobId_HandlesGracefully() {
        // Given
        validRequest.setJobId(null);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId(null);
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEmptyJobId_HandlesGracefully() {
        // Given
        validRequest.setJobId("");
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithNullJobName_HandlesGracefully() {
        // Given
        validRequest.setJobName(null);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEmptyJobName_HandlesGracefully() {
        // Given
        validRequest.setJobName("");
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithNullScript_HandlesGracefully() {
        // Given
        validRequest.setScript(null);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEmptyScript_HandlesGracefully() {
        // Given
        validRequest.setScript(List.of());
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithNullImage_HandlesGracefully() {
        // Given
        validRequest.setImage(null);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEmptyImage_HandlesGracefully() {
        // Given
        validRequest.setImage("");
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithNullWorkingDirectory_HandlesGracefully() {
        // Given
        validRequest.setWorkingDirectory(null);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEmptyWorkingDirectory_HandlesGracefully() {
        // Given
        validRequest.setWorkingDirectory("");
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEnvironmentVariables_HandlesCorrectly() {
        // Given
        validRequest.setEnvironment(java.util.Map.of("TEST_VAR", "test_value"));
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithNullEnvironment_HandlesGracefully() {
        // Given
        validRequest.setEnvironment(null);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithEmptyEnvironment_HandlesGracefully() {
        // Given
        validRequest.setEnvironment(java.util.Map.of());
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithSpecialCharactersInJobId_HandlesCorrectly() {
        // Given
        validRequest.setJobId("job-123!@#$%^&*()");
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("job-123!@#$%^&*()");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithVeryLongJobId_HandlesCorrectly() {
        // Given
        String longJobId = "a".repeat(200);
        validRequest.setJobId(longJobId);
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId(longJobId);
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithComplexScript_HandlesCorrectly() {
        // Given
        validRequest.setScript(List.of(
            "echo 'Line 1'",
            "echo 'Line 2'",
            "echo 'Line 3'"
        ));
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_WithMultipleEnvironmentVariables_HandlesCorrectly() {
        // Given
        validRequest.setEnvironment(java.util.Map.of(
            "VAR1", "value1",
            "VAR2", "value2",
            "VAR3", "value3"
        ));
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        verify(mockDockerJobExecutor).executeJobSync(validRequest);
    }

    @Test
    void processJobRequest_VerifyLoggingBehavior() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId("test-job-123");
        response.setStatus(JobStatus.SUCCESS);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(response);

        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(validRequest);

        // Then
        assertThat(result).isTrue();
        // Note: We can't easily test logging without additional setup,
        // but the method should complete without throwing exceptions
    }

    @Test
    void processJobRequest_WithDifferentJobStatuses_HandlesCorrectly() {
        // Test with PENDING status
        JobExecutionResponse pendingResponse = new JobExecutionResponse();
        pendingResponse.setJobId("test-job-123");
        pendingResponse.setStatus(JobStatus.PENDING);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(pendingResponse);

        boolean result1 = rabbitMQJobProcessor.processJobRequest(validRequest);
        assertThat(result1).isFalse();

        // Test with RUNNING status
        JobExecutionResponse runningResponse = new JobExecutionResponse();
        runningResponse.setJobId("test-job-123");
        runningResponse.setStatus(JobStatus.RUNNING);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(runningResponse);

        boolean result2 = rabbitMQJobProcessor.processJobRequest(validRequest);
        assertThat(result2).isFalse();

        // Test with FAILED status
        JobExecutionResponse failedResponse = new JobExecutionResponse();
        failedResponse.setJobId("test-job-123");
        failedResponse.setStatus(JobStatus.FAILED);
        
        when(mockDockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(failedResponse);

        boolean result3 = rabbitMQJobProcessor.processJobRequest(validRequest);
        assertThat(result3).isFalse();
    }
}
