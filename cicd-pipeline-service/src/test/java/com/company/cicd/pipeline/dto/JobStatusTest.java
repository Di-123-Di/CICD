package com.company.cicd.pipeline.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class JobStatusTest {

    @Test
    void defaultConstructor_ShouldCreateEmptyJobStatus() {
        // When
        JobStatus jobStatus = new JobStatus();

        // Then
        assertThat(jobStatus.getJobId()).isNull();
        assertThat(jobStatus.getJobName()).isNull();
        assertThat(jobStatus.getStatus()).isNull();
        assertThat(jobStatus.getMessage()).isNull();
        assertThat(jobStatus.getStartedAt()).isNull();
        assertThat(jobStatus.getCompletedAt()).isNull();
        assertThat(jobStatus.getExitCode()).isNull();
        assertThat(jobStatus.getLogs()).isNull();
    }

    @Test
    void copyConstructor_ShouldCreateDefensiveCopy() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        JobStatus original = new JobStatus();
        original.setJobId("job-1");
        original.setJobName("Test Job");
        original.setStatus(JobStatus.Status.RUNNING);
        original.setMessage("Running");
        original.setStartedAt(now);
        original.setCompletedAt(now.plusMinutes(5));
        original.setExitCode(0);
        original.setLogs("Test logs");

        // When
        JobStatus copy = new JobStatus(original);

        // Then
        assertThat(copy.getJobId()).isEqualTo(original.getJobId());
        assertThat(copy.getJobName()).isEqualTo(original.getJobName());
        assertThat(copy.getStatus()).isEqualTo(original.getStatus());
        assertThat(copy.getMessage()).isEqualTo(original.getMessage());
        assertThat(copy.getStartedAt()).isEqualTo(original.getStartedAt());
        assertThat(copy.getCompletedAt()).isEqualTo(original.getCompletedAt());
        assertThat(copy.getExitCode()).isEqualTo(original.getExitCode());
        assertThat(copy.getLogs()).isEqualTo(original.getLogs());
        assertThat(copy).isNotSameAs(original);
    }

    @Test
    void parameterizedConstructor_ShouldSetAllFields() {
        // Given
        String jobId = "job-1";
        String jobName = "Test Job";
        JobStatus.Status status = JobStatus.Status.SUCCESS;
        String message = "Completed successfully";

        // When
        JobStatus jobStatus = new JobStatus(jobId, jobName, status, message);

        // Then
        assertThat(jobStatus.getJobId()).isEqualTo(jobId);
        assertThat(jobStatus.getJobName()).isEqualTo(jobName);
        assertThat(jobStatus.getStatus()).isEqualTo(status);
        assertThat(jobStatus.getMessage()).isEqualTo(message);
    }

    @Test
    void builder_ShouldCreateJobStatusWithAllFields() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        String jobId = "job-1";
        String jobName = "Test Job";
        JobStatus.Status status = JobStatus.Status.FAILED;
        String message = "Failed";
        LocalDateTime startedAt = now;
        LocalDateTime completedAt = now.plusMinutes(10);
        Integer exitCode = 1;
        String logs = "Error logs";

        // When
        JobStatus jobStatus = JobStatus.builder()
                .jobId(jobId)
                .jobName(jobName)
                .status(status)
                .message(message)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .exitCode(exitCode)
                .logs(logs)
                .build();

        // Then
        assertThat(jobStatus.getJobId()).isEqualTo(jobId);
        assertThat(jobStatus.getJobName()).isEqualTo(jobName);
        assertThat(jobStatus.getStatus()).isEqualTo(status);
        assertThat(jobStatus.getMessage()).isEqualTo(message);
        assertThat(jobStatus.getStartedAt()).isEqualTo(startedAt);
        assertThat(jobStatus.getCompletedAt()).isEqualTo(completedAt);
        assertThat(jobStatus.getExitCode()).isEqualTo(exitCode);
        assertThat(jobStatus.getLogs()).isEqualTo(logs);
    }

    @Test
    void builder_ShouldCreatePartialJobStatus() {
        // When
        JobStatus jobStatus = JobStatus.builder()
                .jobId("job-1")
                .status(JobStatus.Status.PENDING)
                .build();

        // Then
        assertThat(jobStatus.getJobId()).isEqualTo("job-1");
        assertThat(jobStatus.getStatus()).isEqualTo(JobStatus.Status.PENDING);
        assertThat(jobStatus.getJobName()).isNull();
        assertThat(jobStatus.getMessage()).isNull();
    }

    @Test
    void settersAndGetters_ShouldWorkCorrectly() {
        // Given
        JobStatus jobStatus = new JobStatus();
        LocalDateTime now = LocalDateTime.now();

        // When
        jobStatus.setJobId("job-1");
        jobStatus.setJobName("Test Job");
        jobStatus.setStatus(JobStatus.Status.RUNNING);
        jobStatus.setMessage("Running");
        jobStatus.setStartedAt(now);
        jobStatus.setCompletedAt(now.plusMinutes(5));
        jobStatus.setExitCode(0);
        jobStatus.setLogs("Test logs");

        // Then
        assertThat(jobStatus.getJobId()).isEqualTo("job-1");
        assertThat(jobStatus.getJobName()).isEqualTo("Test Job");
        assertThat(jobStatus.getStatus()).isEqualTo(JobStatus.Status.RUNNING);
        assertThat(jobStatus.getMessage()).isEqualTo("Running");
        assertThat(jobStatus.getStartedAt()).isEqualTo(now);
        assertThat(jobStatus.getCompletedAt()).isEqualTo(now.plusMinutes(5));
        assertThat(jobStatus.getExitCode()).isEqualTo(0);
        assertThat(jobStatus.getLogs()).isEqualTo("Test logs");
    }

    @Test
    void equals_WithSameObject_ShouldReturnTrue() {
        // Given
        JobStatus jobStatus = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");

        // When & Then
        assertThat(jobStatus.equals(jobStatus)).isTrue();
    }

    @Test
    void equals_WithNull_ShouldReturnFalse() {
        // Given
        JobStatus jobStatus = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");

        // When & Then
        assertThat(jobStatus.equals(null)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    void equals_WithDifferentClass_ShouldReturnFalse() {
        // Given
        JobStatus jobStatus = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        String other = "not a JobStatus";

        // When & Then
        assertThat(jobStatus.equals(other)).isFalse();
    }

    @Test
    void equals_WithEqualObjects_ShouldReturnTrue() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        JobStatus jobStatus1 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        jobStatus1.setStartedAt(now);
        jobStatus1.setCompletedAt(now.plusMinutes(5));
        jobStatus1.setExitCode(0);
        jobStatus1.setLogs("Test logs");

        JobStatus jobStatus2 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        jobStatus2.setStartedAt(now);
        jobStatus2.setCompletedAt(now.plusMinutes(5));
        jobStatus2.setExitCode(0);
        jobStatus2.setLogs("Test logs");

        // When & Then
        assertThat(jobStatus1.equals(jobStatus2)).isTrue();
    }

    @Test
    void equals_WithDifferentJobId_ShouldReturnFalse() {
        // Given
        JobStatus jobStatus1 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        JobStatus jobStatus2 = new JobStatus("job-2", "Test Job", JobStatus.Status.SUCCESS, "Success");

        // When & Then
        assertThat(jobStatus1.equals(jobStatus2)).isFalse();
    }

    @Test
    void equals_WithDifferentStatus_ShouldReturnFalse() {
        // Given
        JobStatus jobStatus1 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        JobStatus jobStatus2 = new JobStatus("job-1", "Test Job", JobStatus.Status.FAILED, "Success");

        // When & Then
        assertThat(jobStatus1.equals(jobStatus2)).isFalse();
    }

    @Test
    void hashCode_WithEqualObjects_ShouldReturnSameHashCode() {
        // Given
        JobStatus jobStatus1 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        JobStatus jobStatus2 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");

        // When & Then
        assertThat(jobStatus1.hashCode()).isEqualTo(jobStatus2.hashCode());
    }

    @Test
    void hashCode_WithDifferentObjects_ShouldReturnDifferentHashCodes() {
        // Given
        JobStatus jobStatus1 = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        JobStatus jobStatus2 = new JobStatus("job-2", "Test Job", JobStatus.Status.SUCCESS, "Success");

        // When & Then
        assertThat(jobStatus1.hashCode()).isNotEqualTo(jobStatus2.hashCode());
    }

    @Test
    void toString_ShouldContainAllFields() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        JobStatus jobStatus = new JobStatus("job-1", "Test Job", JobStatus.Status.SUCCESS, "Success");
        jobStatus.setStartedAt(now);
        jobStatus.setCompletedAt(now.plusMinutes(5));
        jobStatus.setExitCode(0);

        // When
        String result = jobStatus.toString();

        // Then
        assertThat(result).contains("job-1");
        assertThat(result).contains("Test Job");
        assertThat(result).contains("SUCCESS");
        assertThat(result).contains("Success");
        assertThat(result).contains("0");
    }

    @Test
    void statusEnum_ShouldHaveAllExpectedValues() {
        // When & Then
        assertThat(JobStatus.Status.values()).containsExactly(
                JobStatus.Status.PENDING,
                JobStatus.Status.RUNNING,
                JobStatus.Status.SUCCESS,
                JobStatus.Status.FAILED,
                JobStatus.Status.SKIPPED
        );
    }

    @Test
    void statusEnum_ValueOf_ShouldWorkCorrectly() {
        // When & Then
        assertThat(JobStatus.Status.valueOf("PENDING")).isEqualTo(JobStatus.Status.PENDING);
        assertThat(JobStatus.Status.valueOf("RUNNING")).isEqualTo(JobStatus.Status.RUNNING);
        assertThat(JobStatus.Status.valueOf("SUCCESS")).isEqualTo(JobStatus.Status.SUCCESS);
        assertThat(JobStatus.Status.valueOf("FAILED")).isEqualTo(JobStatus.Status.FAILED);
    }
}
