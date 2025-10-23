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
}
