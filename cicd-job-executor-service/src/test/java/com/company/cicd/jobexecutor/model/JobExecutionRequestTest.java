package com.company.cicd.jobexecutor.model;

import org.junit.jupiter.api.Test;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class JobExecutionRequestTest {

    private final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private final Validator validator = factory.getValidator();

    @Test
    void testValidRequest() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-1");
        request.setJobName("Test Job");
        request.setScript(List.of("echo", "Hello World"));

        // When
        Set<ConstraintViolation<JobExecutionRequest>> violations = validator.validate(request);

        // Then
        assertThat(violations).isEmpty();
    }

    @Test
    void testInvalidRequestMissingJobId() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobName("Test Job");
        request.setScript(List.of("echo", "Hello World"));

        // When
        Set<ConstraintViolation<JobExecutionRequest>> violations = validator.validate(request);

        // Then
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).contains("Job ID is required");
    }

    @Test
    void testInvalidRequestMissingJobName() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-1");
        request.setScript(List.of("echo", "Hello World"));

        // When
        Set<ConstraintViolation<JobExecutionRequest>> violations = validator.validate(request);

        // Then
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).contains("Job name is required");
    }

    @Test
    void testInvalidRequestMissingScript() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("test-job-1");
        request.setJobName("Test Job");

        // When
        Set<ConstraintViolation<JobExecutionRequest>> violations = validator.validate(request);

        // Then
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).contains("Script commands are required");
    }

    @Test
    void testConstructor() {
        // Given
        String jobId = "test-job-1";
        String jobName = "Test Job";
        List<String> script = List.of("echo", "Hello World");

        // When
        JobExecutionRequest request = new JobExecutionRequest(jobId, jobName, script);

        // Then
        assertThat(request.getJobId()).isEqualTo(jobId);
        assertThat(request.getJobName()).isEqualTo(jobName);
        assertThat(request.getScript()).isEqualTo(script);
    }

    @Test
    void testSettersAndGetters() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        String jobId = "test-job-1";
        String jobName = "Test Job";
        List<String> script = List.of("echo", "Hello World");
        String workingDirectory = "/workspace";
        Integer timeoutSeconds = 300;
        String image = "openjdk:21-jdk-slim";

        // When
        request.setJobId(jobId);
        request.setJobName(jobName);
        request.setScript(script);
        request.setWorkingDirectory(workingDirectory);
        request.setTimeoutSeconds(timeoutSeconds);
        request.setImage(image);

        // Then
        assertThat(request.getJobId()).isEqualTo(jobId);
        assertThat(request.getJobName()).isEqualTo(jobName);
        assertThat(request.getScript()).isEqualTo(script);
        assertThat(request.getWorkingDirectory()).isEqualTo(workingDirectory);
        assertThat(request.getTimeoutSeconds()).isEqualTo(timeoutSeconds);
        assertThat(request.getImage()).isEqualTo(image);
    }
}
