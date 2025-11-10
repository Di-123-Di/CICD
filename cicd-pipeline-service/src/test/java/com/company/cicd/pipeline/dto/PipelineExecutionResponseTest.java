package com.company.cicd.pipeline.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PipelineExecutionResponseTest {

    @Test
    void defaultConstructor_ShouldInitializeWithDefaults() {
        // When
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Then
        assertThat(response.getExecutionId()).isNull();
        assertThat(response.getStatus()).isNull();
        assertThat(response.getMessage()).isNull();
        assertThat(response.getPipelineName()).isNull();
        assertThat(response.getTotalJobs()).isNull();
        assertThat(response.getCompletedJobs()).isEqualTo(0);
        assertThat(response.getFailedJobs()).isEqualTo(0);
        assertThat(response.getStartedAt()).isNotNull();
        assertThat(response.getCompletedAt()).isNull();
        assertThat(response.getOrderedJobs()).isNull();
        assertThat(response.getRunNumber()).isNull();
    }

    @Test
    void parameterizedConstructor_ShouldSetBasicFields() {
        // Given
        String executionId = "exec-1";
        String status = "RUNNING";
        String message = "Pipeline is running";

        // When
        PipelineExecutionResponse response = new PipelineExecutionResponse(executionId, status, message);

        // Then
        assertThat(response.getExecutionId()).isEqualTo(executionId);
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getMessage()).isEqualTo(message);
        assertThat(response.getCompletedJobs()).isEqualTo(0);
        assertThat(response.getFailedJobs()).isEqualTo(0);
        assertThat(response.getStartedAt()).isNotNull();
    }

    @Test
    void copyConstructor_ShouldCreateDefensiveCopy() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        PipelineExecutionResponse original = new PipelineExecutionResponse();
        original.setExecutionId("exec-1");
        original.setStatus("SUCCESS");
        original.setMessage("Completed");
        original.setPipelineName("Test Pipeline");
        original.setTotalJobs(5);
        original.setCompletedJobs(5);
        original.setFailedJobs(0);
        original.setStartedAt(now);
        original.setCompletedAt(now.plusMinutes(10));

        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        JobExecutionRequest job2 = new JobExecutionRequest();
        job2.setJobId("job-2");
        original.setOrderedJobs(Arrays.asList(job1, job2));

        // When
        PipelineExecutionResponse copy = new PipelineExecutionResponse(original);

        // Then
        assertThat(copy.getExecutionId()).isEqualTo(original.getExecutionId());
        assertThat(copy.getStatus()).isEqualTo(original.getStatus());
        assertThat(copy.getMessage()).isEqualTo(original.getMessage());
        assertThat(copy.getPipelineName()).isEqualTo(original.getPipelineName());
        assertThat(copy.getTotalJobs()).isEqualTo(original.getTotalJobs());
        assertThat(copy.getCompletedJobs()).isEqualTo(original.getCompletedJobs());
        assertThat(copy.getFailedJobs()).isEqualTo(original.getFailedJobs());
        assertThat(copy.getStartedAt()).isEqualTo(original.getStartedAt());
        assertThat(copy.getCompletedAt()).isEqualTo(original.getCompletedAt());
        assertThat(copy.getRunNumber()).isEqualTo(original.getRunNumber());
        assertThat(copy.getOrderedJobs()).isNotSameAs(original.getOrderedJobs());
        assertThat(copy.getOrderedJobs()).hasSameSizeAs(original.getOrderedJobs());
        assertThat(copy).isNotSameAs(original);
    }

    @Test
    void copyConstructor_WithNullOrderedJobs_ShouldHandleCorrectly() {
        // Given
        PipelineExecutionResponse original = new PipelineExecutionResponse();
        original.setExecutionId("exec-1");
        original.setOrderedJobs(null);

        // When
        PipelineExecutionResponse copy = new PipelineExecutionResponse(original);

        // Then
        assertThat(copy.getOrderedJobs()).isNull();
    }

    @Test
    void builder_ShouldCreateResponseWithAllFields() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        String executionId = "exec-1";
        String status = "SUCCESS";
        String message = "Pipeline completed successfully";
        String pipelineName = "Test Pipeline";
        Integer totalJobs = 3;
        Integer completedJobs = 3;
        Integer failedJobs = 0;
        LocalDateTime completedAt = now.plusMinutes(15);

        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        JobExecutionRequest job2 = new JobExecutionRequest();
        job2.setJobId("job-2");
        List<JobExecutionRequest> orderedJobs = Arrays.asList(job1, job2);

        // When
        PipelineExecutionResponse response = PipelineExecutionResponse.builder()
                .executionId(executionId)
                .status(status)
                .message(message)
                .pipelineName(pipelineName)
                .totalJobs(totalJobs)
                .completedJobs(completedJobs)
                .failedJobs(failedJobs)
                .startedAt(now)
                .completedAt(completedAt)
                .orderedJobs(orderedJobs)
                .runNumber(1)
                .build();

        // Then
        assertThat(response.getExecutionId()).isEqualTo(executionId);
        assertThat(response.getStatus()).isEqualTo(status);
        assertThat(response.getMessage()).isEqualTo(message);
        assertThat(response.getPipelineName()).isEqualTo(pipelineName);
        assertThat(response.getTotalJobs()).isEqualTo(totalJobs);
        assertThat(response.getCompletedJobs()).isEqualTo(completedJobs);
        assertThat(response.getFailedJobs()).isEqualTo(failedJobs);
        assertThat(response.getStartedAt()).isEqualTo(now);
        assertThat(response.getCompletedAt()).isEqualTo(completedAt);
        assertThat(response.getOrderedJobs()).isNotSameAs(orderedJobs);
        assertThat(response.getOrderedJobs()).hasSameSizeAs(orderedJobs);
    }

    @Test
    void builder_ShouldCreatePartialResponse() {
        // When
        PipelineExecutionResponse response = PipelineExecutionResponse.builder()
                .executionId("exec-1")
                .status("RUNNING")
                .build();

        // Then
        assertThat(response.getExecutionId()).isEqualTo("exec-1");
        assertThat(response.getStatus()).isEqualTo("RUNNING");
        assertThat(response.getMessage()).isNull();
        assertThat(response.getCompletedJobs()).isEqualTo(0);
        assertThat(response.getFailedJobs()).isEqualTo(0);
    }

    @Test
    void settersAndGetters_ShouldWorkCorrectly() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        LocalDateTime now = LocalDateTime.now();

        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> orderedJobs = Arrays.asList(job1);

        // When
        response.setExecutionId("exec-1");
        response.setStatus("SUCCESS");
        response.setMessage("Completed");
        response.setPipelineName("Test Pipeline");
        response.setTotalJobs(1);
        response.setCompletedJobs(1);
        response.setFailedJobs(0);
        response.setStartedAt(now);
        response.setCompletedAt(now.plusMinutes(5));
        response.setOrderedJobs(orderedJobs);
        response.setRunNumber(1);

        // Then
        assertThat(response.getExecutionId()).isEqualTo("exec-1");
        assertThat(response.getStatus()).isEqualTo("SUCCESS");
        assertThat(response.getMessage()).isEqualTo("Completed");
        assertThat(response.getPipelineName()).isEqualTo("Test Pipeline");
        assertThat(response.getTotalJobs()).isEqualTo(1);
        assertThat(response.getCompletedJobs()).isEqualTo(1);
        assertThat(response.getFailedJobs()).isEqualTo(0);
        assertThat(response.getStartedAt()).isEqualTo(now);
        assertThat(response.getCompletedAt()).isEqualTo(now.plusMinutes(5));
        assertThat(response.getRunNumber()).isEqualTo(1);
        assertThat(response.getOrderedJobs()).isNotSameAs(orderedJobs);
        assertThat(response.getOrderedJobs()).hasSameSizeAs(orderedJobs);
    }

    @Test
    void setOrderedJobs_WithNull_ShouldSetToNull() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setOrderedJobs(Arrays.asList(new JobExecutionRequest()));

        // When
        response.setOrderedJobs(null);

        // Then
        assertThat(response.getOrderedJobs()).isNull();
    }

    @Test
    void getOrderedJobs_WithNull_ShouldReturnNull() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setOrderedJobs(null);

        // When
        List<JobExecutionRequest> result = response.getOrderedJobs();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getOrderedJobs_WithNonNull_ShouldReturnDefensiveCopy() {
        // Given
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        List<JobExecutionRequest> originalJobs = Arrays.asList(job1);
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setOrderedJobs(originalJobs);

        // When
        List<JobExecutionRequest> result = response.getOrderedJobs();

        // Then
        assertThat(result).isNotSameAs(originalJobs);
        assertThat(result).hasSameSizeAs(originalJobs);
    }

    @Test
    void equals_WithSameObject_ShouldReturnTrue() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");

        // When & Then
        assertThat(response.equals(response)).isTrue();
    }

    @Test
    void equals_WithNull_ShouldReturnFalse() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");

        // When & Then
        assertThat(response.equals(null)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    void equals_WithDifferentClass_ShouldReturnFalse() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        String other = "not a PipelineExecutionResponse";

        // When & Then
        assertThat(response.equals(other)).isFalse();
    }

    @Test
    void equals_WithEqualObjects_ShouldReturnTrue() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        PipelineExecutionResponse response1 = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        response1.setPipelineName("Test Pipeline");
        response1.setTotalJobs(1);
        response1.setCompletedJobs(1);
        response1.setFailedJobs(0);
        response1.setStartedAt(now);
        response1.setCompletedAt(now.plusMinutes(5));
        response1.setRunNumber(1);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        response2.setPipelineName("Test Pipeline");
        response2.setTotalJobs(1);
        response2.setCompletedJobs(1);
        response2.setFailedJobs(0);
        response2.setStartedAt(now);
        response2.setCompletedAt(now.plusMinutes(5));
        response2.setRunNumber(1);

        // When & Then
        assertThat(response1.equals(response2)).isTrue();
    }

    @Test
    void equals_WithDifferentExecutionId_ShouldReturnFalse() {
        // Given
        PipelineExecutionResponse response1 = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        PipelineExecutionResponse response2 = new PipelineExecutionResponse("exec-2", "SUCCESS", "Completed");

        // When & Then
        assertThat(response1.equals(response2)).isFalse();
    }

    @Test
    void equals_WithDifferentStatus_ShouldReturnFalse() {
        // Given
        PipelineExecutionResponse response1 = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        PipelineExecutionResponse response2 = new PipelineExecutionResponse("exec-1", "FAILED", "Completed");

        // When & Then
        assertThat(response1.equals(response2)).isFalse();
    }

    @Test
    void hashCode_WithEqualObjects_ShouldReturnSameHashCode() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setExecutionId("exec-1");
        response1.setStatus("SUCCESS");
        response1.setMessage("Completed");
        response1.setPipelineName("Test Pipeline");
        response1.setTotalJobs(1);
        response1.setCompletedJobs(1);
        response1.setFailedJobs(0);
        response1.setStartedAt(now);
        response1.setCompletedAt(now.plusMinutes(5));
        response1.setRunNumber(1);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setExecutionId("exec-1");
        response2.setStatus("SUCCESS");
        response2.setMessage("Completed");
        response2.setPipelineName("Test Pipeline");
        response2.setTotalJobs(1);
        response2.setCompletedJobs(1);
        response2.setFailedJobs(0);
        response2.setStartedAt(now);
        response2.setCompletedAt(now.plusMinutes(5));
        response2.setRunNumber(1);

        // When & Then
        assertThat(response1.hashCode()).isEqualTo(response2.hashCode());
    }

    @Test
    void hashCode_WithDifferentObjects_ShouldReturnDifferentHashCodes() {
        // Given
        PipelineExecutionResponse response1 = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        PipelineExecutionResponse response2 = new PipelineExecutionResponse("exec-2", "SUCCESS", "Completed");

        // When & Then
        assertThat(response1.hashCode()).isNotEqualTo(response2.hashCode());
    }

    @Test
    void toString_ShouldContainAllFields() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        PipelineExecutionResponse response = new PipelineExecutionResponse("exec-1", "SUCCESS", "Completed");
        response.setPipelineName("Test Pipeline");
        response.setTotalJobs(1);
        response.setCompletedJobs(1);
        response.setFailedJobs(0);
        response.setStartedAt(now);
        response.setCompletedAt(now.plusMinutes(5));
        response.setRunNumber(1);

        // When
        String result = response.toString();

        // Then
        assertThat(result).contains("exec-1");
        assertThat(result).contains("SUCCESS");
        assertThat(result).contains("Completed");
        assertThat(result).contains("Test Pipeline");
        assertThat(result).contains("1");
        assertThat(result).contains("0");
        assertThat(result).contains("runNumber=1");
    }

    @Test
    void runNumber_GetterAndSetter_ShouldWorkCorrectly() {
        // Given
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // When
        response.setRunNumber(5);

        // Then
        assertThat(response.getRunNumber()).isEqualTo(5);
    }

    @Test
    void runNumber_Builder_ShouldSetCorrectly() {
        // When
        PipelineExecutionResponse response = PipelineExecutionResponse.builder()
                .runNumber(10)
                .build();

        // Then
        assertThat(response.getRunNumber()).isEqualTo(10);
    }
}
