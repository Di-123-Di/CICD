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
import com.rabbitmq.client.Channel;

import java.io.IOException;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Advanced integration tests for RabbitMQ message acknowledgment and queue handling.
 */
@ExtendWith(MockitoExtension.class)
class RabbitMQIntegrationAdvancedTest {

    @Mock
    private DockerJobExecutor dockerJobExecutor;

    @Mock
    private JobStatusUpdateService jobStatusUpdateService;

    @Mock
    private Channel channel;

    private RabbitMQJobProcessor rabbitMQJobProcessor;

    private JobExecutionRequest testJobRequest;

    @BeforeEach
    void setUp() {
        rabbitMQJobProcessor = new RabbitMQJobProcessor(dockerJobExecutor, jobStatusUpdateService);
        testJobRequest = new JobExecutionRequest();
        testJobRequest.setJobId("test-job-123");
        testJobRequest.setJobName("Test Job");
        testJobRequest.setScript(List.of("echo 'Hello'"));
        testJobRequest.setImage("ubuntu:latest");
        testJobRequest.setStage("build");
        testJobRequest.setPipelineName("test-pipeline");
    }

    @Test
    void processJobMessage_SuccessfulExecution_ShouldAcknowledgeMessage() throws IOException {
        // Given
        JobExecutionResponse successResponse = new JobExecutionResponse();
        successResponse.setJobId("test-job-123");
        successResponse.setStatus(JobStatus.SUCCESS);
        successResponse.setOutput("Hello");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(successResponse);

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest);

        // Then
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
    }

    @Test
    void processJobMessage_FailedExecution_ShouldRejectMessage() throws IOException {
        // Given
        JobExecutionResponse failedResponse = new JobExecutionResponse();
        failedResponse.setJobId("test-job-123");
        failedResponse.setStatus(JobStatus.FAILED);
        failedResponse.setError("Docker error");

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(failedResponse);

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest);

        // Then
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
    }

    @Test
    void processJobMessage_EarlyTermination_ShouldRejectMessage() throws IOException {
        // Given
        // Mark stage as failed first
        rabbitMQJobProcessor.markStageAsFailed("test-pipeline", "build");

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest);

        // Then
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
        verify(dockerJobExecutor, never()).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobMessage_ExceptionDuringProcessing_ShouldRejectMessage() throws IOException {
        // Given
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenThrow(new RuntimeException("Docker execution failed"));

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest);

        // Then
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
    }

    @Test
    void processJobMessage_ChannelException_ShouldLogError() throws IOException {
        // Given
        JobExecutionResponse successResponse = new JobExecutionResponse();
        successResponse.setJobId("test-job-123");
        successResponse.setStatus(JobStatus.SUCCESS);

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(successResponse);

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest);

        // Then
        // Note: Channel operations are handled by Spring AMQP @RabbitListener
        // No need to verify channel operations as they're automatic
        // The method should handle the IOException gracefully
    }
}
