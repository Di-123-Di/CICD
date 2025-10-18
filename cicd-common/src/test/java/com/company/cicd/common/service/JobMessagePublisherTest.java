package com.company.cicd.common.service;

import com.company.cicd.common.message.JobMessage;
import com.company.cicd.common.config.RabbitMQConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobMessagePublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private ConnectionFactory connectionFactory;

    @InjectMocks
    private JobMessagePublisher jobMessagePublisher;

    private JobMessage jobMessage;

    @BeforeEach
    void setUp() {
        jobMessage = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);
    }

    @Test
    void publishJob_WithValidMessage_ShouldReturnTrue() {
        // When
        boolean result = jobMessagePublisher.publishJob(jobMessage);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJob_WithNullMessageId_ShouldSetMessageId() {
        // Given
        jobMessage.setMessageId(null);

        // When
        jobMessagePublisher.publishJob(jobMessage);

        // Then
        assertThat(jobMessage.getMessageId()).isNotNull();
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJob_WithNullCorrelationId_ShouldSetCorrelationId() {
        // Given
        jobMessage.setCorrelationId(null);

        // When
        jobMessagePublisher.publishJob(jobMessage);

        // Then
        assertThat(jobMessage.getCorrelationId()).isEqualTo(jobMessage.getExecutionId());
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJob_WithExistingMessageId_ShouldNotOverride() {
        // Given
        String originalMessageId = "existing-msg-id";
        jobMessage.setMessageId(originalMessageId);

        // When
        jobMessagePublisher.publishJob(jobMessage);

        // Then
        assertThat(jobMessage.getMessageId()).isEqualTo(originalMessageId);
    }

    @Test
    void publishJob_WithExistingCorrelationId_ShouldNotOverride() {
        // Given
        String originalCorrelationId = "existing-corr-id";
        jobMessage.setCorrelationId(originalCorrelationId);

        // When
        jobMessagePublisher.publishJob(jobMessage);

        // Then
        assertThat(jobMessage.getCorrelationId()).isEqualTo(originalCorrelationId);
    }

    @Test
    void publishJob_WithException_ShouldReturnFalse() {
        // Given
        doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(JobMessage.class));

        // When
        boolean result = jobMessagePublisher.publishJob(jobMessage);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void publishJobWithRetry_WithSuccessfulFirstAttempt_ShouldReturnTrue() {
        // When
        boolean result = jobMessagePublisher.publishJobWithRetry(jobMessage, 3);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate, times(1)).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJobWithRetry_WithFailedFirstAttempt_ShouldRetry() {
        // Given
        doThrow(new RuntimeException("RabbitMQ error"))
                .doNothing()
                .when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(JobMessage.class));

        // When
        boolean result = jobMessagePublisher.publishJobWithRetry(jobMessage, 3);

        // Then
        assertThat(result).isTrue();
        verify(rabbitTemplate, times(2)).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJobWithRetry_WithAllAttemptsFailed_ShouldReturnFalse() {
        // Given
        doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(JobMessage.class));

        // When
        boolean result = jobMessagePublisher.publishJobWithRetry(jobMessage, 2);

        // Then
        assertThat(result).isFalse();
        verify(rabbitTemplate, times(2)).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJobWithRetry_WithInterruptedException_ShouldReturnFalse() {
        // Given
        doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(JobMessage.class));

        // When
        Thread.currentThread().interrupt();
        boolean result = jobMessagePublisher.publishJobWithRetry(jobMessage, 3);

        // Then
        assertThat(result).isFalse();
        assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }

    @Test
    void publishJobWithPriority_WithValidPriority_ShouldSetPriorityAndPublish() {
        // Given
        int priority = 10;

        // When
        boolean result = jobMessagePublisher.publishJobWithPriority(jobMessage, priority);

        // Then
        assertThat(result).isTrue();
        assertThat(jobMessage.getPriority()).isEqualTo(priority);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJobWithPriority_WithException_ShouldReturnFalse() {
        // Given
        int priority = 10;
        doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(JobMessage.class));

        // When
        boolean result = jobMessagePublisher.publishJobWithPriority(jobMessage, priority);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void publishJobBatch_WithAllSuccessful_ShouldReturnCorrectCount() {
        // Given
        JobMessage[] jobMessages = {
                new JobMessage("job-1", "exec-1", "Pipeline", "build", null),
                new JobMessage("job-2", "exec-1", "Pipeline", "test", null),
                new JobMessage("job-3", "exec-1", "Pipeline", "deploy", null)
        };

        // When
        int result = jobMessagePublisher.publishJobBatch(jobMessages);

        // Then
        assertThat(result).isEqualTo(3);
        verify(rabbitTemplate, times(3)).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJobBatch_WithSomeFailed_ShouldReturnPartialCount() {
        // Given
        JobMessage[] jobMessages = {
                new JobMessage("job-1", "exec-1", "Pipeline", "build", null),
                new JobMessage("job-2", "exec-1", "Pipeline", "test", null),
                new JobMessage("job-3", "exec-1", "Pipeline", "deploy", null)
        };

        doNothing()
                .doThrow(new RuntimeException("RabbitMQ error"))
                .doNothing()
                .when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(JobMessage.class));

        // When
        int result = jobMessagePublisher.publishJobBatch(jobMessages);

        // Then
        assertThat(result).isEqualTo(2);
        verify(rabbitTemplate, times(3)).convertAndSend(
                eq(RabbitMQConfig.JOB_EXCHANGE_NAME),
                eq(RabbitMQConfig.JOB_ROUTING_KEY),
                any(JobMessage.class)
        );
    }

    @Test
    void publishJobBatch_WithEmptyArray_ShouldReturnZero() {
        // Given
        JobMessage[] jobMessages = {};

        // When
        int result = jobMessagePublisher.publishJobBatch(jobMessages);

        // Then
        assertThat(result).isEqualTo(0);
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(JobMessage.class));
    }

    @Test
    void isQueueAvailable_WithValidConnection_ShouldReturnTrue() throws Exception {
        // Given
        when(rabbitTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(connectionFactory.createConnection()).thenReturn(mock(org.springframework.amqp.rabbit.connection.Connection.class));

        // When
        boolean result = jobMessagePublisher.isQueueAvailable();

        // Then
        assertThat(result).isTrue();
    }

    @Test
    void isQueueAvailable_WithConnectionException_ShouldReturnFalse() throws Exception {
        // Given
        when(rabbitTemplate.getConnectionFactory()).thenReturn(connectionFactory);
        when(connectionFactory.createConnection()).thenThrow(new RuntimeException("Connection failed"));

        // When
        boolean result = jobMessagePublisher.isQueueAvailable();

        // Then
        assertThat(result).isFalse();
    }

    @Test
    void isQueueAvailable_WithNullConnectionFactory_ShouldReturnFalse() {
        // Given
        when(rabbitTemplate.getConnectionFactory()).thenReturn(null);

        // When
        boolean result = jobMessagePublisher.isQueueAvailable();

        // Then
        assertThat(result).isFalse();
    }
}
