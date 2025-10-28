package com.company.cicd.common.message;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class JobStatusMessageTest {

    @Test
    void defaultConstructor_ShouldInitializeWithDefaults() {
        // When
        JobStatusMessage jobStatusMessage = new JobStatusMessage();

        // Then
        assertThat(jobStatusMessage.getJobId()).isNull();
        assertThat(jobStatusMessage.getExecutionId()).isNull();
        assertThat(jobStatusMessage.getPipelineName()).isNull();
        assertThat(jobStatusMessage.getStage()).isNull();
        assertThat(jobStatusMessage.getRunNumber()).isNull();
        assertThat(jobStatusMessage.getStatus()).isNull();
        assertThat(jobStatusMessage.getMessage()).isNull();
        assertThat(jobStatusMessage.getStartTime()).isNull();
        assertThat(jobStatusMessage.getEndTime()).isNull();
        assertThat(jobStatusMessage.getExitCode()).isNull();
        assertThat(jobStatusMessage.getOutput()).isNull();
        assertThat(jobStatusMessage.getError()).isNull();
        assertThat(jobStatusMessage.getMessageId()).isNull();
        assertThat(jobStatusMessage.getCorrelationId()).isNull();
        assertThat(jobStatusMessage.getTimestamp()).isNotNull();
        assertThat(jobStatusMessage.getRetryCount()).isEqualTo(0);
    }

    @Test
    void parameterizedConstructor_WithValidData_ShouldSetFields() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String status = "SUCCESS";
        String message = "Job completed successfully";

        // When
        JobStatusMessage jobStatusMessage = new JobStatusMessage(jobId, executionId, status, message);

        // Then
        assertThat(jobStatusMessage.getJobId()).isEqualTo(jobId);
        assertThat(jobStatusMessage.getExecutionId()).isEqualTo(executionId);
        assertThat(jobStatusMessage.getStatus()).isEqualTo(status);
        assertThat(jobStatusMessage.getMessage()).isEqualTo(message);
        assertThat(jobStatusMessage.getCorrelationId()).isEqualTo(executionId);
        assertThat(jobStatusMessage.getRetryCount()).isEqualTo(0);
        assertThat(jobStatusMessage.getTimestamp()).isNotNull();
    }

    @Test
    void settersAndGetters_ShouldWorkCorrectly() {
        // Given
        JobStatusMessage jobStatusMessage = new JobStatusMessage();
        LocalDateTime now = LocalDateTime.now();
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "Test Pipeline";
        String stage = "build";
        Integer runNumber = 1;
        String status = "RUNNING";
        String message = "Job is running";
        LocalDateTime startTime = now;
        LocalDateTime endTime = now.plusMinutes(5);
        Integer exitCode = 0;
        String output = "Build completed";
        String error = "No errors";
        String messageId = "msg-1";
        String correlationId = "corr-1";
        Integer retryCount = 1;

        // When
        jobStatusMessage.setJobId(jobId);
        jobStatusMessage.setExecutionId(executionId);
        jobStatusMessage.setPipelineName(pipelineName);
        jobStatusMessage.setStage(stage);
        jobStatusMessage.setRunNumber(runNumber);
        jobStatusMessage.setStatus(status);
        jobStatusMessage.setMessage(message);
        jobStatusMessage.setStartTime(startTime);
        jobStatusMessage.setEndTime(endTime);
        jobStatusMessage.setExitCode(exitCode);
        jobStatusMessage.setOutput(output);
        jobStatusMessage.setError(error);
        jobStatusMessage.setMessageId(messageId);
        jobStatusMessage.setCorrelationId(correlationId);
        jobStatusMessage.setTimestamp(now);
        jobStatusMessage.setRetryCount(retryCount);

        // Then
        assertThat(jobStatusMessage.getJobId()).isEqualTo(jobId);
        assertThat(jobStatusMessage.getExecutionId()).isEqualTo(executionId);
        assertThat(jobStatusMessage.getPipelineName()).isEqualTo(pipelineName);
        assertThat(jobStatusMessage.getStage()).isEqualTo(stage);
        assertThat(jobStatusMessage.getRunNumber()).isEqualTo(runNumber);
        assertThat(jobStatusMessage.getStatus()).isEqualTo(status);
        assertThat(jobStatusMessage.getMessage()).isEqualTo(message);
        assertThat(jobStatusMessage.getStartTime()).isEqualTo(startTime);
        assertThat(jobStatusMessage.getEndTime()).isEqualTo(endTime);
        assertThat(jobStatusMessage.getExitCode()).isEqualTo(exitCode);
        assertThat(jobStatusMessage.getOutput()).isEqualTo(output);
        assertThat(jobStatusMessage.getError()).isEqualTo(error);
        assertThat(jobStatusMessage.getMessageId()).isEqualTo(messageId);
        assertThat(jobStatusMessage.getCorrelationId()).isEqualTo(correlationId);
        assertThat(jobStatusMessage.getTimestamp()).isEqualTo(now);
        assertThat(jobStatusMessage.getRetryCount()).isEqualTo(retryCount);
    }

    @Test
    void equals_WithSameObject_ShouldReturnTrue() {
        // Given
        JobStatusMessage jobStatusMessage = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");

        // When & Then
        assertThat(jobStatusMessage.equals(jobStatusMessage)).isTrue();
    }

    @Test
    void equals_WithNull_ShouldReturnFalse() {
        // Given
        JobStatusMessage jobStatusMessage = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");

        // When & Then
        assertThat(jobStatusMessage.equals(null)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    void equals_WithDifferentClass_ShouldReturnFalse() {
        // Given
        JobStatusMessage jobStatusMessage = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        String other = "not a JobStatusMessage";

        // When & Then
        assertThat(jobStatusMessage.equals(other)).isFalse();
    }

    @Test
    void equals_WithEqualObjects_ShouldReturnTrue() {
        // Given
        JobStatusMessage jobStatusMessage1 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage1.setMessageId("msg-1");

        JobStatusMessage jobStatusMessage2 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobStatusMessage1.equals(jobStatusMessage2)).isTrue();
    }

    @Test
    void equals_WithDifferentJobId_ShouldReturnFalse() {
        // Given
        JobStatusMessage jobStatusMessage1 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage1.setMessageId("msg-1");

        JobStatusMessage jobStatusMessage2 = new JobStatusMessage("job-2", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobStatusMessage1.equals(jobStatusMessage2)).isFalse();
    }

    @Test
    void equals_WithDifferentExecutionId_ShouldReturnFalse() {
        // Given
        JobStatusMessage jobStatusMessage1 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage1.setMessageId("msg-1");

        JobStatusMessage jobStatusMessage2 = new JobStatusMessage("job-1", "exec-2", "SUCCESS", "Completed");
        jobStatusMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobStatusMessage1.equals(jobStatusMessage2)).isFalse();
    }

    @Test
    void equals_WithDifferentMessageId_ShouldReturnFalse() {
        // Given
        JobStatusMessage jobStatusMessage1 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage1.setMessageId("msg-1");

        JobStatusMessage jobStatusMessage2 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage2.setMessageId("msg-2");

        // When & Then
        assertThat(jobStatusMessage1.equals(jobStatusMessage2)).isFalse();
    }

    @Test
    void hashCode_WithEqualObjects_ShouldReturnSameHashCode() {
        // Given
        JobStatusMessage jobStatusMessage1 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage1.setMessageId("msg-1");

        JobStatusMessage jobStatusMessage2 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobStatusMessage1.hashCode()).isEqualTo(jobStatusMessage2.hashCode());
    }

    @Test
    void hashCode_WithDifferentObjects_ShouldReturnDifferentHashCodes() {
        // Given
        JobStatusMessage jobStatusMessage1 = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage1.setMessageId("msg-1");

        JobStatusMessage jobStatusMessage2 = new JobStatusMessage("job-2", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobStatusMessage1.hashCode()).isNotEqualTo(jobStatusMessage2.hashCode());
    }

    @Test
    void toString_ShouldContainAllFields() {
        // Given
        JobStatusMessage jobStatusMessage = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        jobStatusMessage.setPipelineName("Test Pipeline");
        jobStatusMessage.setStage("build");

        // When
        String result = jobStatusMessage.toString();

        // Then
        assertThat(result).contains("job-1");
        assertThat(result).contains("exec-1");
        assertThat(result).contains("Test Pipeline");
        assertThat(result).contains("build");
        assertThat(result).contains("SUCCESS");
    }

    @Test
    void parameterizedConstructor_ShouldSetCorrelationIdToExecutionId() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String status = "SUCCESS";
        String message = "Completed";

        // When
        JobStatusMessage jobStatusMessage = new JobStatusMessage(jobId, executionId, status, message);

        // Then
        assertThat(jobStatusMessage.getCorrelationId()).isEqualTo(executionId);
    }

    @Test
    void setCorrelationId_ShouldOverrideDefaultValue() {
        // Given
        JobStatusMessage jobStatusMessage = new JobStatusMessage("job-1", "exec-1", "SUCCESS", "Completed");
        String customCorrelationId = "custom-corr-1";

        // When
        jobStatusMessage.setCorrelationId(customCorrelationId);

        // Then
        assertThat(jobStatusMessage.getCorrelationId()).isEqualTo(customCorrelationId);
    }
}
