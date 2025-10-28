package com.company.cicd.common.service;

import com.company.cicd.common.message.JobStatusMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobStatusPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private JobStatusPublisher jobStatusPublisher;

    @BeforeEach
    void setUp() {
        jobStatusPublisher = new JobStatusPublisher(rabbitTemplate);
    }

    @Test
    void publishJobStatus_WithValidMessage_ShouldPublishSuccessfully() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");
        message.setMessage("Job completed successfully");

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                eq(message)
        );
    }

    @Test
    void publishJobStatus_WithNullMessage_ShouldReturnFalse() {
        // When
        boolean result = jobStatusPublisher.publishJobStatus(null);

        // Then
        assertThat(result).isFalse();
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void publishJobStatus_WithRabbitMQError_ShouldReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("FAILED");
        message.setMessage("Job failed");

        doThrow(new RuntimeException("RabbitMQ error"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(JobStatusMessage.class));

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void publishJobStatus_WithEmptyJobId_ShouldReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("");
        message.setStatus("SUCCESS");

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void publishJobStatus_WithNullJobId_ShouldReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId(null);
        message.setStatus("SUCCESS");

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void publishJobStatus_WithNullStatus_ShouldReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus(null);

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void publishJobStatus_WithEmptyStatus_ShouldReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("");

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void publishJobStatus_WithValidMessageAndNullRabbitTemplate_ShouldReturnFalse() {
        // Given
        JobStatusPublisher publisher = new JobStatusPublisher(null);
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");

        // When
        boolean result = publisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void publishJobStatus_WithValidMessageAndException_ShouldLogErrorAndReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");
        message.setMessage("Test message");

        doThrow(new RuntimeException("Connection failed"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(JobStatusMessage.class));

        // When
        boolean result = jobStatusPublisher.publishJobStatus(message);

        // Then
        assertThat(result).isFalse();
        verify(rabbitTemplate).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                eq(message)
        );
    }

    @Test
    void publishJobStatusWithRetry_WithValidMessage_ShouldSuccessfullyPublish() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");
        message.setMessage("Job completed");

        // When
        boolean result = jobStatusPublisher.publishJobStatusWithRetry(message, 3);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                eq(message)
        );
    }

    @Test
    void publishJobStatusWithRetry_WithFailureShouldRetry_ShouldEventuallySucceed() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");
        message.setMessage("Test message");

        // First call fails, second succeeds
        doThrow(new RuntimeException("Connection failed"))
                .doNothing()
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(JobStatusMessage.class));

        // When
        boolean result = jobStatusPublisher.publishJobStatusWithRetry(message, 3);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate, times(2)).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                eq(message)
        );
    }

    @Test
    void publishJobStatusWithRetry_WithMaxRetriesExceeded_ShouldReturnFalse() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");
        message.setMessage("Test message");

        doThrow(new RuntimeException("Connection failed"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(JobStatusMessage.class));

        // When
        boolean result = jobStatusPublisher.publishJobStatusWithRetry(message, 2);

        // Then
        assertThat(result).isFalse();
        verify(rabbitTemplate, times(2)).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                eq(message)
        );
    }

    @Test
    void publishJobStart_WithValidParams_ShouldPublishSuccessfully() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "test-pipeline";
        String stage = "build";
        String message = "Job started";

        // When
        boolean result = jobStatusPublisher.publishJobStart(jobId, executionId, pipelineName, stage, message);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                any(JobStatusMessage.class)
        );
    }

    @Test
    void publishJobSuccess_WithValidParams_ShouldPublishSuccessfully() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "test-pipeline";
        String stage = "build";
        String output = "Build successful";
        Integer exitCode = 0;

        // When
        boolean result = jobStatusPublisher.publishJobSuccess(jobId, executionId, pipelineName, stage, output, exitCode);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                any(JobStatusMessage.class)
        );
    }

    @Test
    void publishJobFailure_WithValidParams_ShouldPublishSuccessfully() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "test-pipeline";
        String stage = "build";
        String error = "Build failed";
        Integer exitCode = 1;

        // When
        boolean result = jobStatusPublisher.publishJobFailure(jobId, executionId, pipelineName, stage, error, exitCode);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate).convertAndSend(
                eq("cicd.job.status.exchange"),
                eq("job.status"),
                any(JobStatusMessage.class)
        );
    }

    @Test
    void isQueueAvailable_WhenRabbitTemplateWorks_ShouldReturnTrue() {
        // Given
        org.springframework.amqp.rabbit.connection.ConnectionFactory connectionFactory = 
            mock(org.springframework.amqp.rabbit.connection.ConnectionFactory.class);
        when(rabbitTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        try {
            org.springframework.amqp.rabbit.connection.Connection connection = 
                mock(org.springframework.amqp.rabbit.connection.Connection.class);
            when(connectionFactory.createConnection()).thenReturn(connection);
        } catch (Exception e) {
            // Ignore
        }

        // When
        boolean result = jobStatusPublisher.isQueueAvailable();

        // Then
        assertThat(result).isTrue();
    }

    @Test
    void isQueueAvailable_WhenRabbitTemplateFails_ShouldReturnFalse() {
        // Given
        org.springframework.amqp.rabbit.connection.ConnectionFactory connectionFactory = 
            mock(org.springframework.amqp.rabbit.connection.ConnectionFactory.class);
        when(rabbitTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        try {
            when(connectionFactory.createConnection()).thenThrow(new RuntimeException("Connection failed"));
        } catch (Exception e) {
            // Ignore
        }

        // When
        boolean result = jobStatusPublisher.isQueueAvailable();

        // Then
        assertThat(result).isFalse();
    }
}
