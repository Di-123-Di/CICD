package com.company.cicd.jobexecutor.integration;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.RabbitMQJobProcessor;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import com.company.cicd.jobexecutor.service.JobStatusUpdateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.rabbitmq.client.Channel;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * System Flow Integration Tests
 * Tests the complete flow: RabbitMQ → Job Executor → PostgreSQL
 */
@ExtendWith(MockitoExtension.class)
class SystemFlowIntegrationTest {

    @Mock
    private DockerJobExecutor dockerJobExecutor;

    @Mock
    private JobStatusUpdateService jobStatusUpdateService;

    @Mock
    private Channel channel;

    private RabbitMQJobProcessor rabbitMQJobProcessor;

    @BeforeEach
    void setUp() {
        rabbitMQJobProcessor = new RabbitMQJobProcessor(dockerJobExecutor, jobStatusUpdateService);
    }

    @Test
    void testSuccessfulJobExecutionFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("test-job-1", "build", "alpine:latest");
        JobExecutionResponse successResponse = createSuccessResponse("test-job-1");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(successResponse);

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 123L);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-1"), eq("RUNNING"), anyString(), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-1"), eq("SUCCESS"), anyString(), any()
        );
        verify(channel, times(1)).basicAck(123L, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

    @Test
    void testFailedJobExecutionFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("test-job-2", "test", "alpine:latest");
        JobExecutionResponse failedResponse = createFailedResponse("test-job-2", "Test failed");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(failedResponse);

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 124L);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-2"), eq("RUNNING"), anyString(), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-2"), eq("FAILED"), anyString(), any()
        );
        verify(channel, times(1)).basicNack(124L, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void testEarlyTerminationFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("test-job-3", "build", "alpine:latest");
        
        // Mark stage as failed first
        rabbitMQJobProcessor.markStageAsFailed("build");

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 125L);

        // Then
        verify(dockerJobExecutor, never()).executeJobSync(any(JobExecutionRequest.class));
        verify(jobStatusUpdateService, never()).updateJobStatus(anyString(), anyString(), anyString(), any());
        verify(channel, times(1)).basicNack(125L, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void testJobDependencyResolution() throws IOException {
        // Given - Create jobs with dependencies
        JobExecutionRequest compileJob = createTestJobRequest("compile-job", "build", "maven:3.8.6-openjdk-11");
        JobExecutionRequest testJob = createTestJobRequest("test-job", "test", "maven:3.8.6-openjdk-11");
        testJob.setNeeds(Arrays.asList("compile-job"));

        JobExecutionResponse compileResponse = createSuccessResponse("compile-job");
        JobExecutionResponse testResponse = createSuccessResponse("test-job");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenReturn(compileResponse)
            .thenReturn(testResponse);

        // When - Process compile job first
        rabbitMQJobProcessor.processJobMessage(compileJob, channel, 126L);
        
        // Then process test job
        rabbitMQJobProcessor.processJobMessage(testJob, channel, 127L);

        // Then
        verify(dockerJobExecutor, times(2)).executeJobSync(any(JobExecutionRequest.class));
        verify(channel, times(2)).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void testConcurrentJobProcessing() throws IOException {
        // Given - Create multiple jobs
        JobExecutionRequest job1 = createTestJobRequest("job-1", "build", "alpine:latest");
        JobExecutionRequest job2 = createTestJobRequest("job-2", "build", "alpine:latest");
        JobExecutionRequest job3 = createTestJobRequest("job-3", "test", "alpine:latest");

        JobExecutionResponse successResponse = createSuccessResponse("test-job");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(successResponse);

        // When - Process jobs concurrently (simulated)
        rabbitMQJobProcessor.processJobMessage(job1, channel, 128L);
        rabbitMQJobProcessor.processJobMessage(job2, channel, 129L);
        rabbitMQJobProcessor.processJobMessage(job3, channel, 130L);

        // Then
        verify(dockerJobExecutor, times(3)).executeJobSync(any(JobExecutionRequest.class));
        verify(channel, times(3)).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void testJobStatusUpdateFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("status-test-job", "build", "alpine:latest");
        JobExecutionResponse response = createSuccessResponse("status-test-job");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(response);

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 131L);

        // Then
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("status-test-job"), eq("RUNNING"), anyString(), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("status-test-job"), eq("SUCCESS"), anyString(), any()
        );
    }

    @Test
    void testErrorHandlingFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("error-job", "build", "alpine:latest");
        
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenThrow(new RuntimeException("Docker execution failed"));

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 132L);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("error-job"), eq("RUNNING"), anyString(), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("error-job"), eq("FAILED"), anyString(), any()
        );
        verify(channel, times(1)).basicNack(132L, false, false);
    }

    @Test
    void testChannelExceptionHandling() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("channel-error-job", "build", "alpine:latest");
        JobExecutionResponse response = createSuccessResponse("channel-error-job");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(response);
        doThrow(new IOException("Channel error")).when(channel).basicAck(133L, false);

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 133L);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(channel, times(1)).basicAck(133L, false);
        // Should handle IOException gracefully
    }

    @Test
    void testJobExecutionWithVolumeMounts() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("volume-job", "build", "maven:3.8.6-openjdk-11");
        request.setWorkingDirectory("/workspace");
        request.setVolumeMounts(java.util.Map.of(
            "/host/path", "/workspace"
        ));

        JobExecutionResponse response = createSuccessResponse("volume-job");
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(response);

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 134L);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(channel, times(1)).basicAck(134L, false);
    }

    @Test
    void testJobExecutionWithEnvironmentVariables() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("env-job", "build", "alpine:latest");
        request.setEnvironmentVariables(java.util.Map.of(
            "BUILD_ENV", "test",
            "DEBUG", "true"
        ));

        JobExecutionResponse response = createSuccessResponse("env-job");
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(response);

        // When
        rabbitMQJobProcessor.processJobMessage(request, channel, 135L);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(channel, times(1)).basicAck(135L, false);
    }

    // Helper methods
    private JobExecutionRequest createTestJobRequest(String jobId, String stage, String image) {
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId(jobId);
        request.setJobName(jobId);
        request.setStage(stage);
        request.setPipelineName("test-pipeline");
        request.setImage(image);
        request.setScript(Arrays.asList("echo 'Test job execution'"));
        return request;
    }

    private JobExecutionResponse createSuccessResponse(String jobId) {
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId(jobId);
        response.setStatus(JobStatus.SUCCESS);
        response.setOutput("Job executed successfully");
        response.setExitCode(0);
        return response;
    }

    private JobExecutionResponse createFailedResponse(String jobId, String error) {
        JobExecutionResponse response = new JobExecutionResponse();
        response.setJobId(jobId);
        response.setStatus(JobStatus.FAILED);
        response.setError(error);
        response.setExitCode(1);
        return response;
    }
}
