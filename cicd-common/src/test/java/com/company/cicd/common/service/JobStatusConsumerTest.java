package com.company.cicd.common.service;

import com.company.cicd.common.message.JobStatusMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobStatusConsumerTest {

    @Mock
    private JobStatusProcessor jobStatusProcessor;

    private JobStatusConsumer jobStatusConsumer;

    @BeforeEach
    void setUp() {
        jobStatusConsumer = new JobStatusConsumer(jobStatusProcessor);
    }

    @Test
    void consumeJobStatusMessage_WithValidMessage_ShouldProcessSuccessfully() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");
        message.setMessage("Job completed successfully");

        when(jobStatusProcessor.processJobStatusMessage(any(JobStatusMessage.class))).thenReturn(true);

        // When
        jobStatusConsumer.consumeJobStatusMessage(message);

        // Then
        verify(jobStatusProcessor).processJobStatusMessage(message);
    }

    @Test
    void consumeJobStatusMessage_WithNullMessage_ShouldNotProcess() {
        // When
        jobStatusConsumer.consumeJobStatusMessage(null);

        // Then
        verifyNoInteractions(jobStatusProcessor);
    }

    @Test
    void consumeJobStatusMessage_WithProcessorReturningFalse_ShouldStillProcess() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("FAILED");
        message.setMessage("Job failed");

        when(jobStatusProcessor.processJobStatusMessage(any(JobStatusMessage.class))).thenReturn(false);

        // When
        jobStatusConsumer.consumeJobStatusMessage(message);

        // Then
        verify(jobStatusProcessor).processJobStatusMessage(message);
    }

    @Test
    void consumeJobStatusMessage_WithProcessorThrowingException_ShouldNotThrow() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");

        when(jobStatusProcessor.processJobStatusMessage(any(JobStatusMessage.class)))
                .thenThrow(new RuntimeException("Processing error"));

        // When & Then
        // Should not throw exception
        jobStatusConsumer.consumeJobStatusMessage(message);
        verify(jobStatusProcessor).processJobStatusMessage(message);
    }

    @Test
    void consumeJobStatusMessage_WithNullProcessor_ShouldNotThrow() {
        // Given
        JobStatusConsumer consumer = new JobStatusConsumer(null);
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus("SUCCESS");

        // When & Then
        // Should not throw exception
        consumer.consumeJobStatusMessage(message);
    }

    @Test
    void consumeJobStatusMessage_WithEmptyJobId_ShouldStillProcess() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("");
        message.setStatus("SUCCESS");

        when(jobStatusProcessor.processJobStatusMessage(any(JobStatusMessage.class))).thenReturn(true);

        // When
        jobStatusConsumer.consumeJobStatusMessage(message);

        // Then
        verify(jobStatusProcessor).processJobStatusMessage(message);
    }

    @Test
    void consumeJobStatusMessage_WithNullStatus_ShouldStillProcess() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-1");
        message.setStatus(null);

        when(jobStatusProcessor.processJobStatusMessage(any(JobStatusMessage.class))).thenReturn(true);

        // When
        jobStatusConsumer.consumeJobStatusMessage(message);

        // Then
        verify(jobStatusProcessor).processJobStatusMessage(message);
    }

    @Test
    void consumeJobStatusMessage_WithComplexMessage_ShouldProcessSuccessfully() {
        // Given
        JobStatusMessage message = new JobStatusMessage();
        message.setJobId("job-123");
        message.setStatus("RUNNING");
        message.setMessage("Job is currently running");
        message.setTimestamp(java.time.LocalDateTime.now());
        message.setExecutionId("exec-456");

        when(jobStatusProcessor.processJobStatusMessage(any(JobStatusMessage.class))).thenReturn(true);

        // When
        jobStatusConsumer.consumeJobStatusMessage(message);

        // Then
        verify(jobStatusProcessor).processJobStatusMessage(message);
    }
}
