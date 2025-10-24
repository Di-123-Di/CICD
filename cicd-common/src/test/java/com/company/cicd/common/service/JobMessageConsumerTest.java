package com.company.cicd.common.service;

import com.company.cicd.common.message.JobMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobMessageConsumerTest {

    @Mock
    private JobMessageProcessor jobMessageProcessor;

    private JobMessageConsumer jobMessageConsumer;

    @BeforeEach
    void setUp() {
        jobMessageConsumer = new JobMessageConsumer(mock(org.springframework.amqp.rabbit.core.RabbitTemplate.class), jobMessageProcessor);
    }

    @Test
    void consumeJobMessage_WithValidMessage_ShouldProcessSuccessfully() {
        // Given
        JobMessage message = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);
        message.setMessageId("msg-123");

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class))).thenReturn(true);

        // When
        jobMessageConsumer.consumeJobMessage(message);

        // Then
        verify(jobMessageProcessor).processJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithNullMessage_ShouldNotProcess() {
        // When
        jobMessageConsumer.consumeJobMessage(null);

        // Then
        verifyNoInteractions(jobMessageProcessor);
    }

    @Test
    void consumeJobMessage_WithProcessorReturningFalse_ShouldStillProcess() {
        // Given
        JobMessage message = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class))).thenReturn(false);

        // When
        jobMessageConsumer.consumeJobMessage(message);

        // Then
        verify(jobMessageProcessor).processJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithProcessorThrowingException_ShouldNotThrow() {
        // Given
        JobMessage message = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class)))
                .thenThrow(new RuntimeException("Processing error"));

        // When & Then
        // Should not throw exception
        jobMessageConsumer.consumeJobMessage(message);
        verify(jobMessageProcessor).processJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithNullProcessor_ShouldNotThrow() {
        // Given
        JobMessageConsumer consumer = new JobMessageConsumer(mock(org.springframework.amqp.rabbit.core.RabbitTemplate.class), null);
        JobMessage message = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);

        // When & Then
        // Should not throw exception
        consumer.consumeJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithEmptyJobId_ShouldStillProcess() {
        // Given
        JobMessage message = new JobMessage("", "exec-1", "Test Pipeline", "build", null);

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class))).thenReturn(true);

        // When
        jobMessageConsumer.consumeJobMessage(message);

        // Then
        verify(jobMessageProcessor).processJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithNullJobId_ShouldStillProcess() {
        // Given
        JobMessage message = new JobMessage(null, "exec-1", "Test Pipeline", "build", null);

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class))).thenReturn(true);

        // When
        jobMessageConsumer.consumeJobMessage(message);

        // Then
        verify(jobMessageProcessor).processJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithComplexMessage_ShouldProcessSuccessfully() {
        // Given
        JobMessage message = new JobMessage("job-123", "exec-456", "Complex Pipeline", "deploy", null);
        message.setMessageId("msg-789");
        message.setRetryCount(2);
        message.setMaxRetries(3);
        message.setPriority(1);

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class))).thenReturn(true);

        // When
        jobMessageConsumer.consumeJobMessage(message);

        // Then
        verify(jobMessageProcessor).processJobMessage(message);
    }

    @Test
    void consumeJobMessage_WithMessageContainingJobDetails_ShouldProcessSuccessfully() {
        // Given
        JobMessage message = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);
        message.setMessageId("msg-123");
        message.setTimeout(300L);
        message.setEnvironment(java.util.Map.of("ENV", "test", "VERSION", "1.0"));

        when(jobMessageProcessor.processJobMessage(any(JobMessage.class))).thenReturn(true);

        // When
        jobMessageConsumer.consumeJobMessage(message);

        // Then
        verify(jobMessageProcessor).processJobMessage(message);
    }
}
