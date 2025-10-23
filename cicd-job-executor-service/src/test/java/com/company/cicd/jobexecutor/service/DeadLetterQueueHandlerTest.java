package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DeadLetterQueueHandler.
 */
@ExtendWith(MockitoExtension.class)
class DeadLetterQueueHandlerTest {

    @Mock
    private RabbitMQJobProcessor rabbitMQJobProcessor;

    private DeadLetterQueueHandler deadLetterQueueHandler;

    @BeforeEach
    void setUp() {
        deadLetterQueueHandler = new DeadLetterQueueHandler(rabbitMQJobProcessor);
    }

    @Test
    void testHandleFailedJob_WithAllFields_ShouldProcessSuccessfully() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("job-123", "test-job", "build", "test-pipeline");

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("build");
        verify(rabbitMQJobProcessor).markPipelineAsFailed("test-pipeline");
    }

    @Test
    void testHandleFailedJob_WithNullStage_ShouldNotCallMarkStageAsFailed() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("job-123", "test-job", null, "test-pipeline");

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor, never()).markStageAsFailed(anyString());
        verify(rabbitMQJobProcessor).markPipelineAsFailed("test-pipeline");
    }

    @Test
    void testHandleFailedJob_WithNullPipelineName_ShouldNotCallMarkPipelineAsFailed() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("job-123", "test-job", "build", null);

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("build");
        verify(rabbitMQJobProcessor, never()).markPipelineAsFailed(anyString());
    }

    @Test
    void testHandleFailedJob_WithNullStageAndPipeline_ShouldNotCallAnyMarkMethods() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("job-123", "test-job", null, null);

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor, never()).markStageAsFailed(anyString());
        verify(rabbitMQJobProcessor, never()).markPipelineAsFailed(anyString());
    }

    @Test
    void testHandleFailedJob_WhenMarkStageAsFailedThrowsException_ShouldCatchAndLog() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("job-123", "test-job", "build", "test-pipeline");
        doThrow(new RuntimeException("Database error")).when(rabbitMQJobProcessor).markStageAsFailed("build");

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("build");
        verify(rabbitMQJobProcessor, never()).markPipelineAsFailed(anyString());
    }

    @Test
    void testHandleFailedJob_WhenMarkPipelineAsFailedThrowsException_ShouldCatchAndLog() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("job-123", "test-job", "build", "test-pipeline");
        doThrow(new RuntimeException("Database error")).when(rabbitMQJobProcessor).markPipelineAsFailed("test-pipeline");

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("build");
        verify(rabbitMQJobProcessor).markPipelineAsFailed("test-pipeline");
    }

    @Test
    void testHandleRetryExhaustedJob_WithAllFields_ShouldProcessSuccessfully() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("job-456", "retry-job", "test", "retry-pipeline");

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("test");
        verify(rabbitMQJobProcessor).markPipelineAsFailed("retry-pipeline");
    }

    @Test
    void testHandleRetryExhaustedJob_WithNullStage_ShouldNotCallMarkStageAsFailed() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("job-456", "retry-job", null, "retry-pipeline");

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor, never()).markStageAsFailed(anyString());
        verify(rabbitMQJobProcessor).markPipelineAsFailed("retry-pipeline");
    }

    @Test
    void testHandleRetryExhaustedJob_WithNullPipelineName_ShouldNotCallMarkPipelineAsFailed() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("job-456", "retry-job", "test", null);

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("test");
        verify(rabbitMQJobProcessor, never()).markPipelineAsFailed(anyString());
    }

    @Test
    void testHandleRetryExhaustedJob_WithNullStageAndPipeline_ShouldNotCallAnyMarkMethods() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("job-456", "retry-job", null, null);

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor, never()).markStageAsFailed(anyString());
        verify(rabbitMQJobProcessor, never()).markPipelineAsFailed(anyString());
    }

    @Test
    void testHandleRetryExhaustedJob_WhenMarkStageAsFailedThrowsException_ShouldCatchAndLog() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("job-456", "retry-job", "test", "retry-pipeline");
        doThrow(new RuntimeException("Database error")).when(rabbitMQJobProcessor).markStageAsFailed("test");

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("test");
        verify(rabbitMQJobProcessor, never()).markPipelineAsFailed(anyString());
    }

    @Test
    void testHandleRetryExhaustedJob_WhenMarkPipelineAsFailedThrowsException_ShouldCatchAndLog() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("job-456", "retry-job", "test", "retry-pipeline");
        doThrow(new RuntimeException("Database error")).when(rabbitMQJobProcessor).markPipelineAsFailed("retry-pipeline");

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("test");
        verify(rabbitMQJobProcessor).markPipelineAsFailed("retry-pipeline");
    }

    @Test
    void testHandleFailedJob_WithEmptyJobId_ShouldProcessSuccessfully() {
        // Given
        JobExecutionRequest failedJob = createJobRequest("", "test-job", "build", "test-pipeline");

        // When
        deadLetterQueueHandler.handleFailedJob(failedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("build");
        verify(rabbitMQJobProcessor).markPipelineAsFailed("test-pipeline");
    }

    @Test
    void testHandleRetryExhaustedJob_WithEmptyJobId_ShouldProcessSuccessfully() {
        // Given
        JobExecutionRequest retryExhaustedJob = createJobRequest("", "retry-job", "test", "retry-pipeline");

        // When
        deadLetterQueueHandler.handleRetryExhaustedJob(retryExhaustedJob);

        // Then
        verify(rabbitMQJobProcessor).markStageAsFailed("test");
        verify(rabbitMQJobProcessor).markPipelineAsFailed("retry-pipeline");
    }

    private JobExecutionRequest createJobRequest(String jobId, String jobName, String stage, String pipelineName) {
        JobExecutionRequest job = new JobExecutionRequest();
        job.setJobId(jobId);
        job.setJobName(jobName);
        job.setStage(stage);
        job.setPipelineName(pipelineName);
        return job;
    }
}
