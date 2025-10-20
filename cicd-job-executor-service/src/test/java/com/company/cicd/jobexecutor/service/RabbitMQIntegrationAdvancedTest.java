package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.rabbitmq.client.Channel;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Advanced integration tests for RabbitMQ message acknowledgment and dead letter handling.
 */
@ExtendWith(MockitoExtension.class)
class RabbitMQIntegrationAdvancedTest {

    @Mock
    private DockerJobExecutor dockerJobExecutor;

    @Mock
    private Channel channel;

    @InjectMocks
    private RabbitMQJobProcessor rabbitMQJobProcessor;

    private JobExecutionRequest testJobRequest;

    @BeforeEach
    void setUp() {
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
        rabbitMQJobProcessor.processJobMessage(testJobRequest, channel, 123L);

        // Then
        verify(channel, times(1)).basicAck(123L, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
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
        rabbitMQJobProcessor.processJobMessage(testJobRequest, channel, 123L);

        // Then
        verify(channel, times(1)).basicNack(123L, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void processJobMessage_EarlyTermination_ShouldRejectMessage() throws IOException {
        // Given
        // Mark stage as failed first
        rabbitMQJobProcessor.markStageAsFailed("build");

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest, channel, 123L);

        // Then
        verify(channel, times(1)).basicNack(123L, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
        verify(dockerJobExecutor, never()).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobMessage_ExceptionDuringProcessing_ShouldRejectMessage() throws IOException {
        // Given
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenThrow(new RuntimeException("Docker execution failed"));

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest, channel, 123L);

        // Then
        verify(channel, times(1)).basicNack(123L, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void processJobMessage_ChannelException_ShouldLogError() throws IOException {
        // Given
        JobExecutionResponse successResponse = new JobExecutionResponse();
        successResponse.setJobId("test-job-123");
        successResponse.setStatus(JobStatus.SUCCESS);

        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(successResponse);
        doThrow(new IOException("Channel error")).when(channel).basicAck(123L, false);

        // When
        rabbitMQJobProcessor.processJobMessage(testJobRequest, channel, 123L);

        // Then
        verify(channel, times(1)).basicAck(123L, false);
        // The method should handle the IOException gracefully
    }
}
