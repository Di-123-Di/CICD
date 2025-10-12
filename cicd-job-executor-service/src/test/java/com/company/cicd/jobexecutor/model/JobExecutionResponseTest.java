package com.company.cicd.jobexecutor.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for JobExecutionResponse model.
 * Tests all getters, setters, and constructors.
 */
class JobExecutionResponseTest {

    @Test
    void defaultConstructor_CreatesEmptyResponse() {
        // When
        JobExecutionResponse response = new JobExecutionResponse();
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isNull();
        assertThat(response.getStatus()).isNull();
        assertThat(response.getMessage()).isNull();
    }

    @Test
    void parameterizedConstructor_SetsFieldsAndStartTime() {
        // Given
        LocalDateTime before = LocalDateTime.now();
        
        // When
        JobExecutionResponse response = new JobExecutionResponse("job-123", JobStatus.RUNNING);
        
        // Then
        assertThat(response.getJobId()).isEqualTo("job-123");
        assertThat(response.getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(response.getStartTime()).isNotNull();
        assertThat(response.getStartTime()).isAfterOrEqualTo(before);
    }

    @Test
    void allGettersAndSetters_WorkCorrectly() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        LocalDateTime startTime = LocalDateTime.now();
        LocalDateTime endTime = LocalDateTime.now().plusSeconds(10);
        
        // When
        response.setJobId("job-456");
        response.setStatus(JobStatus.SUCCESS);
        response.setMessage("Job completed successfully");
        response.setStartTime(startTime);
        response.setEndTime(endTime);
        response.setExitCode(0);
        response.setOutput("Standard output");
        response.setError("Standard error");
        
        // Then
        assertThat(response.getJobId()).isEqualTo("job-456");
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getMessage()).isEqualTo("Job completed successfully");
        assertThat(response.getStartTime()).isEqualTo(startTime);
        assertThat(response.getEndTime()).isEqualTo(endTime);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).isEqualTo("Standard output");
        assertThat(response.getError()).isEqualTo("Standard error");
    }

    @Test
    void setJobId_WithNullValue_AcceptsNull() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When
        response.setJobId(null);
        
        // Then
        assertThat(response.getJobId()).isNull();
    }

    @Test
    void setStatus_WithAllJobStatuses_WorksCorrectly() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When & Then - Test all enum values
        response.setStatus(JobStatus.PENDING);
        assertThat(response.getStatus()).isEqualTo(JobStatus.PENDING);
        
        response.setStatus(JobStatus.RUNNING);
        assertThat(response.getStatus()).isEqualTo(JobStatus.RUNNING);
        
        response.setStatus(JobStatus.SUCCESS);
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        
        response.setStatus(JobStatus.FAILED);
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void setExitCode_WithVariousValues_WorksCorrectly() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When & Then
        response.setExitCode(0);
        assertThat(response.getExitCode()).isEqualTo(0);
        
        response.setExitCode(1);
        assertThat(response.getExitCode()).isEqualTo(1);
        
        response.setExitCode(127);
        assertThat(response.getExitCode()).isEqualTo(127);
        
        response.setExitCode(-1);
        assertThat(response.getExitCode()).isEqualTo(-1);
        
        response.setExitCode(null);
        assertThat(response.getExitCode()).isNull();
    }

    @Test
    void setOutput_WithEmptyString_AcceptsEmptyString() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When
        response.setOutput("");
        
        // Then
        assertThat(response.getOutput()).isEmpty();
    }

    @Test
    void setOutput_WithLargeString_AcceptsLargeString() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        String largeOutput = "a".repeat(10000);
        
        // When
        response.setOutput(largeOutput);
        
        // Then
        assertThat(response.getOutput()).hasSize(10000);
    }

    @Test
    void setError_WithNullValue_AcceptsNull() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When
        response.setError(null);
        
        // Then
        assertThat(response.getError()).isNull();
    }

    @Test
    void setMessage_WithVariousMessages_WorksCorrectly() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When & Then
        response.setMessage("Job queued");
        assertThat(response.getMessage()).isEqualTo("Job queued");
        
        response.setMessage("Job failed: Docker error");
        assertThat(response.getMessage()).isEqualTo("Job failed: Docker error");
        
        response.setMessage(null);
        assertThat(response.getMessage()).isNull();
    }

    @Test
    void setStartTime_WithNullValue_AcceptsNull() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When
        response.setStartTime(null);
        
        // Then
        assertThat(response.getStartTime()).isNull();
    }

    @Test
    void setEndTime_WithNullValue_AcceptsNull() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        
        // When
        response.setEndTime(null);
        
        // Then
        assertThat(response.getEndTime()).isNull();
    }

    @Test
    void timeDuration_CanBeCalculated() {
        // Given
        JobExecutionResponse response = new JobExecutionResponse();
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusSeconds(5);
        
        // When
        response.setStartTime(start);
        response.setEndTime(end);
        
        // Then
        assertThat(response.getEndTime()).isAfter(response.getStartTime());
        assertThat(java.time.Duration.between(response.getStartTime(), response.getEndTime()).getSeconds())
            .isEqualTo(5);
    }
}
