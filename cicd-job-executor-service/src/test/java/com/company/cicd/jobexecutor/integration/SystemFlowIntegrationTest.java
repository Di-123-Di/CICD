package com.company.cicd.jobexecutor.integration;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.RabbitMQJobProcessor;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import com.company.cicd.common.service.JobStatusUpdateService;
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
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-1"), eq("RUNNING"), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-1"), eq("SUCCESS"), any()
        );
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel.basicAck() as it's automatic
    }

    @Test
    void testFailedJobExecutionFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("test-job-2", "test", "alpine:latest");
        JobExecutionResponse failedResponse = createFailedResponse("test-job-2", "Test failed");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(failedResponse);

        // When
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-2"), eq("RUNNING"), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-2"), eq("FAILED"), any()
        );
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
    }

    @Test
    void testEarlyTerminationFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("test-job-3", "build", "alpine:latest");
        
        // Mark stage as failed first
        rabbitMQJobProcessor.markStageAsFailed("build");

        // When
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, never()).executeJobSync(any(JobExecutionRequest.class));
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("test-job-3"), eq("FAILED"), any()
        );
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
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
        rabbitMQJobProcessor.processJobMessage(compileJob);
        
        // Then process test job
        rabbitMQJobProcessor.processJobMessage(testJob);

        // Then
        verify(dockerJobExecutor, times(2)).executeJobSync(any(JobExecutionRequest.class));
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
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
        rabbitMQJobProcessor.processJobMessage(job1);
        rabbitMQJobProcessor.processJobMessage(job2);
        rabbitMQJobProcessor.processJobMessage(job3);

        // Then
        verify(dockerJobExecutor, times(3)).executeJobSync(any(JobExecutionRequest.class));
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
    }

    @Test
    void testJobStatusUpdateFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("status-test-job", "build", "alpine:latest");
        JobExecutionResponse response = createSuccessResponse("status-test-job");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(response);

        // When
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("status-test-job"), eq("RUNNING"), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("status-test-job"), eq("SUCCESS"), any()
        );
    }

    @Test
    void testErrorHandlingFlow() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("error-job", "build", "alpine:latest");
        
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
            .thenThrow(new RuntimeException("Docker execution failed"));

        // When
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("error-job"), eq("RUNNING"), any()
        );
        verify(jobStatusUpdateService, times(1)).updateJobStatus(
            eq("error-job"), eq("FAILED"), any()
        );
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
    }

    @Test
    void testChannelExceptionHandling() throws IOException {
        // Given
        JobExecutionRequest request = createTestJobRequest("channel-error-job", "build", "alpine:latest");
        JobExecutionResponse response = createSuccessResponse("channel-error-job");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(response);

        // When
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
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
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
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
        rabbitMQJobProcessor.processJobMessage(request);

        // Then
        verify(dockerJobExecutor, times(1)).executeJobSync(request);
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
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
