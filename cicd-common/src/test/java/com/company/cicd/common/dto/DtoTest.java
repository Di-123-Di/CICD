package com.company.cicd.common.dto;

import com.company.cicd.common.dto.request.PipelineExecutionRequest;
import com.company.cicd.common.dto.request.JobExecutionRequest;
import com.company.cicd.common.dto.response.PipelineExecutionResponse;
import com.company.cicd.common.dto.response.JobExecutionResponse;
import com.company.cicd.common.dto.common.JobStatus;
import com.company.cicd.common.dto.common.ExecutionStatus;
import com.company.cicd.common.dto.common.JobResult;
import com.company.cicd.common.dto.common.DockerExecutionConfig;
import com.company.cicd.common.model.ExecutionJob;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Basic unit tests for DTOs to ensure serialization/deserialization works
 * correctly.
 */
public class DtoTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    public void testPipelineExecutionRequestSerialization() throws Exception {
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineFilePath(".pipelines/pipeline.yaml");
        request.setWorkingDirectory("/path/to/repo");
        request.setBranch("main");
        request.setCommit("abc123");
        request.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        request.setExecutionId("exec-123");
        request.setRequestedAt(null); // Avoid LocalDateTime serialization

        String json = objectMapper.writeValueAsString(request);
        assertNotNull(json);
        assertTrue(json.contains("pipelineFilePath"));
        assertTrue(json.contains("workingDirectory"));
        assertTrue(json.contains("LOCAL"));

        PipelineExecutionRequest deserialized = objectMapper.readValue(json, PipelineExecutionRequest.class);
        assertEquals(request.getPipelineFilePath(), deserialized.getPipelineFilePath());
        assertEquals(request.getWorkingDirectory(), deserialized.getWorkingDirectory());
        assertEquals(request.getBranch(), deserialized.getBranch());
        assertEquals(request.getCommit(), deserialized.getCommit());
        assertEquals(request.getRepositoryType(), deserialized.getRepositoryType());
        assertEquals(request.getExecutionId(), deserialized.getExecutionId());
    }

    @Test
    public void testPipelineExecutionResponseSerialization() throws Exception {
        JobResult jobResult1 = JobResult.success("compile", "Build successful", 2000);
        jobResult1.setStartedAt(null); // Avoid LocalDateTime serialization
        jobResult1.setCompletedAt(null);
        JobResult jobResult2 = JobResult.success("test", "Tests passed", 1500);
        jobResult2.setStartedAt(null);
        jobResult2.setCompletedAt(null);
        List<JobResult> results = Arrays.asList(jobResult1, jobResult2);

        PipelineExecutionResponse response = PipelineExecutionResponse.success("exec-123", results);
        response.setTotalDuration(3500);
        response.setStartedAt(null); // Avoid LocalDateTime serialization
        response.setCompletedAt(null);

        String json = objectMapper.writeValueAsString(response);
        assertNotNull(json);
        assertTrue(json.contains("executionId"));
        assertTrue(json.contains("SUCCESS") || json.contains("success")); // Case insensitive
        assertTrue(json.contains("results"));

        PipelineExecutionResponse deserialized = objectMapper.readValue(json, PipelineExecutionResponse.class);
        assertEquals(response.getExecutionId(), deserialized.getExecutionId());
        assertEquals(response.getStatus(), deserialized.getStatus());
        assertEquals(response.getResults().size(), deserialized.getResults().size());
        assertTrue(deserialized.isSuccess());
    }

    @Test
    public void testJobExecutionRequestSerialization() throws Exception {
        ExecutionJob job = new ExecutionJob("compile", "openjdk:21", Arrays.asList("mvn clean compile"),
                Arrays.asList());

        JobExecutionRequest request = new JobExecutionRequest();
        request.setJob(job);
        request.setWorkingDirectory("/path/to/repo");
        request.setExecutionId("exec-123");
        request.setJobId("job-123");
        request.setBranch("main");
        request.setCommit("abc123");
        request.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        request.setTimeout(300);
        request.setRequestedAt(null); // Avoid LocalDateTime serialization

        Map<String, String> environment = new HashMap<>();
        environment.put("JAVA_HOME", "/usr/lib/jvm/java-21");
        request.setEnvironment(environment);

        String json = objectMapper.writeValueAsString(request);
        assertNotNull(json);
        assertTrue(json.contains("job"));
        assertTrue(json.contains("workingDirectory"));
        assertTrue(json.contains("executionId"));

        JobExecutionRequest deserialized = objectMapper.readValue(json, JobExecutionRequest.class);
        assertEquals(request.getJob().getName(), deserialized.getJob().getName());
        assertEquals(request.getWorkingDirectory(), deserialized.getWorkingDirectory());
        assertEquals(request.getExecutionId(), deserialized.getExecutionId());
        assertEquals(request.getJobId(), deserialized.getJobId());
        assertEquals(request.getTimeout(), deserialized.getTimeout());
    }

    @Test
    public void testJobExecutionResponseSerialization() throws Exception {
        JobResult result = JobResult.success("compile", "Build successful", 2000);
        result.setStartedAt(null); // Avoid LocalDateTime serialization
        result.setCompletedAt(null);
        JobExecutionResponse response = JobExecutionResponse.success("job-123", "compile", result);
        response.setStartedAt(null); // Avoid LocalDateTime serialization
        response.setCompletedAt(null);

        String json = objectMapper.writeValueAsString(response);
        assertNotNull(json);
        assertTrue(json.contains("jobId"));
        assertTrue(json.contains("jobName"));
        assertTrue(json.contains("SUCCESS") || json.contains("success")); // Case insensitive

        JobExecutionResponse deserialized = objectMapper.readValue(json, JobExecutionResponse.class);
        assertEquals(response.getJobId(), deserialized.getJobId());
        assertEquals(response.getJobName(), deserialized.getJobName());
        assertEquals(response.getStatus(), deserialized.getStatus());
        assertTrue(deserialized.isSuccess());
    }

    @Test
    public void testJobStatusEnum() {
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("pending"));
        assertEquals(JobStatus.RUNNING, JobStatus.fromValue("running"));
        assertEquals(JobStatus.SUCCESS, JobStatus.fromValue("success"));
        assertEquals(JobStatus.FAILED, JobStatus.fromValue("failed"));

        assertThrows(IllegalArgumentException.class, () -> JobStatus.fromValue("invalid"));

        assertTrue(JobStatus.SUCCESS.isCompleted());
        assertTrue(JobStatus.FAILED.isCompleted());
        assertFalse(JobStatus.PENDING.isCompleted());
        assertFalse(JobStatus.RUNNING.isCompleted());

        assertTrue(JobStatus.SUCCESS.isSuccess());
        assertTrue(JobStatus.FAILED.isFailed());
        assertTrue(JobStatus.RUNNING.isActive());
    }

    @Test
    public void testExecutionStatusEnum() {
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("pending"));
        assertEquals(ExecutionStatus.RUNNING, ExecutionStatus.fromValue("running"));
        assertEquals(ExecutionStatus.SUCCESS, ExecutionStatus.fromValue("success"));
        assertEquals(ExecutionStatus.FAILED, ExecutionStatus.fromValue("failed"));

        assertThrows(IllegalArgumentException.class, () -> ExecutionStatus.fromValue("invalid"));

        assertTrue(ExecutionStatus.SUCCESS.isCompleted());
        assertTrue(ExecutionStatus.FAILED.isCompleted());
        assertFalse(ExecutionStatus.PENDING.isCompleted());
        assertFalse(ExecutionStatus.RUNNING.isCompleted());
    }

    @Test
    public void testJobResultCreation() {
        JobResult success = JobResult.success("compile", "Build successful", 2000);
        assertTrue(success.isSuccess());
        assertEquals(0, success.getExitCode());
        assertEquals("Build successful", success.getOutput());
        assertEquals(2000, success.getDuration());
        assertEquals("SUCCESS", success.getStatusString());

        JobResult failure = JobResult.failure("test", 1, "Tests failed", 1500);
        assertTrue(failure.isFailed());
        assertEquals(1, failure.getExitCode());
        assertEquals("Tests failed", failure.getErrorOutput());
        assertEquals(1500, failure.getDuration());
        assertEquals("FAILED", failure.getStatusString());

        JobResult error = JobResult.failure("deploy", "Connection timeout");
        assertTrue(error.isFailed());
        assertEquals(1, error.getExitCode());
        assertEquals("Connection timeout", error.getErrorOutput());
        assertEquals(0, error.getDuration());
    }

    @Test
    public void testDockerExecutionConfigSerialization() throws Exception {
        DockerExecutionConfig config = new DockerExecutionConfig("openjdk:21");
        config.setWorkingDirectory("/app");
        config.setTimeout(600);
        config.setMemoryLimit("512m");
        config.setCpuLimit("1.0");
        config.addEnvironmentVariable("JAVA_HOME", "/usr/lib/jvm/java-21");
        config.addEnvironmentVariable("MAVEN_OPTS", "-Xmx256m");

        DockerExecutionConfig.VolumeMount volume = new DockerExecutionConfig.VolumeMount("/host/path",
                "/container/path");
        config.addVolume(volume);

        String json = objectMapper.writeValueAsString(config);
        assertNotNull(json);
        assertTrue(json.contains("openjdk:21"));
        assertTrue(json.contains("workingDirectory"));
        assertTrue(json.contains("environment"));
        assertTrue(json.contains("volumes"));

        DockerExecutionConfig deserialized = objectMapper.readValue(json, DockerExecutionConfig.class);
        assertEquals(config.getImage(), deserialized.getImage());
        assertEquals(config.getWorkingDirectory(), deserialized.getWorkingDirectory());
        assertEquals(config.getTimeout(), deserialized.getTimeout());
        assertEquals(config.getMemoryLimit(), deserialized.getMemoryLimit());
        assertEquals(config.getCpuLimit(), deserialized.getCpuLimit());
        assertEquals(config.getEnvironment().size(), deserialized.getEnvironment().size());
        assertEquals(config.getVolumes().size(), deserialized.getVolumes().size());
    }

    @Test
    public void testJobResultCalculateDuration() {
        JobResult result = new JobResult();
        result.setJobName("test");
        result.setStartedAt(LocalDateTime.now().minusSeconds(5));
        result.setCompletedAt(LocalDateTime.now());

        result.calculateDuration();

        assertTrue(result.getDuration() >= 4000); // At least 4 seconds
        assertTrue(result.getDuration() <= 6000); // At most 6 seconds
    }

    @Test
    public void testPipelineExecutionResponseCalculateDuration() {
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setStartedAt(LocalDateTime.now().minusSeconds(10));
        response.setCompletedAt(LocalDateTime.now());

        response.calculateDuration();

        assertTrue(response.getTotalDuration() >= 9000); // At least 9 seconds
        assertTrue(response.getTotalDuration() <= 11000); // At most 11 seconds
    }

    // ========== Additional Tests for Better Branch Coverage ==========

    @Test
    public void testPipelineExecutionRequestConstructors() {
        // Test default constructor
        PipelineExecutionRequest request1 = new PipelineExecutionRequest();
        assertNull(request1.getPipelineFilePath());
        assertNull(request1.getWorkingDirectory());
        assertNotNull(request1.getRequestedAt()); // Should be set by constructor

        // Test setters
        request1.setPipelineFilePath("pipeline.yaml");
        request1.setWorkingDirectory("/repo");
        request1.setBranch("main");
        request1.setCommit("abc123");
        request1.setRepositoryType(PipelineExecutionRequest.RepositoryType.GITHUB);
        request1.setGitHubUrl("https://github.com/user/repo");

        assertEquals("pipeline.yaml", request1.getPipelineFilePath());
        assertEquals("/repo", request1.getWorkingDirectory());
        assertEquals("main", request1.getBranch());
        assertEquals("abc123", request1.getCommit());
        assertEquals(PipelineExecutionRequest.RepositoryType.GITHUB, request1.getRepositoryType());
        assertEquals("https://github.com/user/repo", request1.getGitHubUrl());
    }

    @Test
    public void testPipelineExecutionRequestRepositoryType() {
        // Test all repository types
        assertEquals(PipelineExecutionRequest.RepositoryType.LOCAL,
                PipelineExecutionRequest.RepositoryType.valueOf("LOCAL"));
        assertEquals(PipelineExecutionRequest.RepositoryType.GITHUB,
                PipelineExecutionRequest.RepositoryType.valueOf("GITHUB"));
    }

    @Test
    public void testJobExecutionRequestConstructors() {
        // Test default constructor
        JobExecutionRequest request1 = new JobExecutionRequest();
        assertNull(request1.getJob());
        assertNull(request1.getWorkingDirectory());

        // Test setters
        ExecutionJob job = new ExecutionJob("test", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());
        request1.setJob(job);
        request1.setWorkingDirectory("/repo");
        request1.setExecutionId("exec-123");
        request1.setJobId("job-123");
        request1.setBranch("main");
        request1.setCommit("abc123");
        request1.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        request1.setGitHubUrl("https://github.com/user/repo");

        assertEquals(job, request1.getJob());
        assertEquals("/repo", request1.getWorkingDirectory());
        assertEquals("exec-123", request1.getExecutionId());
        assertEquals("job-123", request1.getJobId());
        assertEquals("main", request1.getBranch());
        assertEquals("abc123", request1.getCommit());
        assertEquals(PipelineExecutionRequest.RepositoryType.LOCAL, request1.getRepositoryType());
        assertEquals("https://github.com/user/repo", request1.getGitHubUrl());
    }

    @Test
    public void testPipelineExecutionResponseConstructors() {
        // Test default constructor
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        assertNull(response1.getExecutionId());
        assertNull(response1.getStatus());

        // Test setters
        List<JobResult> results = Arrays.asList(
                JobResult.success("compile", "Build successful", 2000),
                JobResult.success("test", "Tests passed", 1500));
        response1.setExecutionId("exec-123");
        response1.setStatus(ExecutionStatus.SUCCESS);
        response1.setResults(results);
        response1.setStartedAt(LocalDateTime.now());
        response1.setCompletedAt(LocalDateTime.now());

        assertEquals("exec-123", response1.getExecutionId());
        assertEquals(ExecutionStatus.SUCCESS, response1.getStatus());
        assertEquals(2, response1.getResults().size());
    }

    @Test
    public void testPipelineExecutionResponseFactoryMethods() {
        List<JobResult> results = Arrays.asList(
                JobResult.success("compile", "Build successful", 2000));

        // Test success factory method
        PipelineExecutionResponse success = PipelineExecutionResponse.success("exec-123", results);
        assertEquals("exec-123", success.getExecutionId());
        assertEquals(ExecutionStatus.SUCCESS, success.getStatus());
        assertEquals(results, success.getResults());
        assertTrue(success.isSuccess());
        assertFalse(success.isFailed());

        // Test failure factory method
        PipelineExecutionResponse failure = PipelineExecutionResponse.failure("exec-456", "Build failed");
        assertEquals("exec-456", failure.getExecutionId());
        assertEquals(ExecutionStatus.FAILED, failure.getStatus());
        assertEquals("Build failed", failure.getError());
        assertFalse(failure.isSuccess());
        assertTrue(failure.isFailed());
    }

    @Test
    public void testJobExecutionResponseConstructors() {
        // Test default constructor
        JobExecutionResponse response1 = new JobExecutionResponse();
        assertNull(response1.getJobId());
        assertNull(response1.getStatus());

        // Test setters
        JobResult result = JobResult.success("compile", "Build successful", 2000);
        response1.setJobId("job-123");
        response1.setJobName("compile");
        response1.setStatus(JobStatus.SUCCESS);
        response1.setResult(result);
        response1.setStartedAt(LocalDateTime.now());
        response1.setCompletedAt(LocalDateTime.now());

        assertEquals("job-123", response1.getJobId());
        assertEquals("compile", response1.getJobName());
        assertEquals(JobStatus.SUCCESS, response1.getStatus());
        assertEquals(result, response1.getResult());
    }

    @Test
    public void testJobExecutionResponseFactoryMethods() {
        JobResult result = JobResult.success("compile", "Build successful", 2000);

        // Test success factory method
        JobExecutionResponse success = JobExecutionResponse.success("job-123", "compile", result);
        assertEquals("job-123", success.getJobId());
        assertEquals("compile", success.getJobName());
        assertEquals(JobStatus.SUCCESS, success.getStatus());
        assertEquals(result, success.getResult());
        assertTrue(success.isSuccess());
        assertFalse(success.isFailed());
        assertFalse(success.isRunning());

        // Test failure factory method
        JobExecutionResponse failure = JobExecutionResponse.failure("job-456", "test", "Tests failed");
        assertEquals("job-456", failure.getJobId());
        assertEquals("test", failure.getJobName());
        assertEquals(JobStatus.FAILED, failure.getStatus());
        assertEquals("Tests failed", failure.getError());
        assertFalse(failure.isSuccess());
        assertTrue(failure.isFailed());
        assertFalse(failure.isRunning());

        // Test running factory method
        JobExecutionResponse running = JobExecutionResponse.running("job-789", "deploy");
        assertEquals("job-789", running.getJobId());
        assertEquals("deploy", running.getJobName());
        assertEquals(JobStatus.RUNNING, running.getStatus());
        assertFalse(running.isSuccess());
        assertFalse(running.isFailed());
        assertTrue(running.isRunning());
    }

    @Test
    public void testJobResultEdgeCases() {
        // Test JobResult with null values
        JobResult result = new JobResult();
        result.setJobName("test");
        result.setSuccess(false);
        result.setExitCode(0);
        result.setOutput("test output");
        result.setErrorOutput(null);
        result.setDuration(1000);

        assertFalse(result.isSuccess());
        assertTrue(result.isFailed()); // When success=false, isFailed() returns true
        assertEquals("FAILED", result.getStatusString());

        // Test JobResult with error output
        JobResult errorResult = JobResult.failure("test", 1, "Error occurred", 1000);
        assertTrue(errorResult.isFailed());
        assertEquals("Error occurred", errorResult.getErrorOutput());
        assertEquals(1, errorResult.getExitCode());

        // Test JobResult with only error message (no exit code)
        JobResult simpleError = JobResult.failure("test", "Simple error");
        assertTrue(simpleError.isFailed());
        assertEquals(1, simpleError.getExitCode());
        assertEquals("Simple error", simpleError.getErrorOutput());
    }

    @Test
    public void testDockerExecutionConfigEdgeCases() {
        // Test default constructor
        DockerExecutionConfig config1 = new DockerExecutionConfig();
        assertNull(config1.getImage());
        assertEquals("latest", config1.getTag()); // Should default to "latest"

        // Test with minimal parameters
        DockerExecutionConfig config2 = new DockerExecutionConfig("openjdk:21");
        assertEquals("openjdk:21", config2.getImage());
        assertEquals("latest", config2.getTag());

        // Test setters
        config1.setImage("openjdk:21");
        config1.setTag("17");
        config1.setWorkingDirectory("/app");
        config1.setTimeout(300);

        assertEquals("openjdk:21", config1.getImage());
        assertEquals("17", config1.getTag());
        assertEquals("/app", config1.getWorkingDirectory());
        assertEquals(300, config1.getTimeout());
    }

    @Test
    public void testDockerExecutionConfigVolumeMount() {
        // Test VolumeMount constructor
        DockerExecutionConfig.VolumeMount volume1 = new DockerExecutionConfig.VolumeMount("/host", "/container");
        assertEquals("/host", volume1.getHostPath());
        assertEquals("/container", volume1.getContainerPath());
        assertEquals("rw", volume1.getMode()); // Default mode

        // Test VolumeMount setters
        DockerExecutionConfig.VolumeMount volume2 = new DockerExecutionConfig.VolumeMount();
        volume2.setHostPath("/host2");
        volume2.setContainerPath("/container2");
        volume2.setMode("ro");

        assertEquals("/host2", volume2.getHostPath());
        assertEquals("/container2", volume2.getContainerPath());
        assertEquals("ro", volume2.getMode());
    }

    @Test
    public void testDockerExecutionConfigEnvironmentAndVolumes() {
        DockerExecutionConfig config = new DockerExecutionConfig("openjdk:21");

        // Test environment variables
        config.addEnvironmentVariable("JAVA_HOME", "/usr/lib/jvm/java-21");
        config.addEnvironmentVariable("MAVEN_OPTS", "-Xmx256m");
        assertEquals(2, config.getEnvironment().size());
        assertEquals("/usr/lib/jvm/java-21", config.getEnvironment().get("JAVA_HOME"));
        assertEquals("-Xmx256m", config.getEnvironment().get("MAVEN_OPTS"));

        // Test volumes
        DockerExecutionConfig.VolumeMount volume1 = new DockerExecutionConfig.VolumeMount("/host1", "/container1");
        DockerExecutionConfig.VolumeMount volume2 = new DockerExecutionConfig.VolumeMount("/host2", "/container2");
        config.addVolume(volume1);
        config.addVolume(volume2);
        assertEquals(2, config.getVolumes().size());
        assertTrue(config.getVolumes().contains(volume1));
        assertTrue(config.getVolumes().contains(volume2));
    }

    @Test
    public void testJobResultCalculateDurationEdgeCases() {
        JobResult result = new JobResult();
        result.setJobName("test");

        // Test with null times
        result.setStartedAt(null);
        result.setCompletedAt(null);
        result.calculateDuration();
        assertEquals(0, result.getDuration());

        // Test with only start time
        result.setStartedAt(LocalDateTime.now());
        result.setCompletedAt(null);
        result.calculateDuration();
        assertEquals(0, result.getDuration());

        // Test with only completion time
        result.setStartedAt(null);
        result.setCompletedAt(LocalDateTime.now());
        result.calculateDuration();
        assertEquals(0, result.getDuration());

        // Test with valid times
        LocalDateTime start = LocalDateTime.now().minusSeconds(5);
        LocalDateTime end = LocalDateTime.now();
        result.setStartedAt(start);
        result.setCompletedAt(end);
        result.calculateDuration();
        assertTrue(result.getDuration() >= 4000);
        assertTrue(result.getDuration() <= 6000);
    }

    @Test
    public void testPipelineExecutionResponseCalculateDurationEdgeCases() {
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Test with null times
        response.setStartedAt(null);
        response.setCompletedAt(null);
        response.calculateDuration();
        assertEquals(0, response.getTotalDuration());

        // Test with only start time
        response.setStartedAt(LocalDateTime.now());
        response.setCompletedAt(null);
        response.calculateDuration();
        assertEquals(0, response.getTotalDuration());

        // Test with only completion time
        response.setStartedAt(null);
        response.setCompletedAt(LocalDateTime.now());
        response.calculateDuration();
        assertEquals(0, response.getTotalDuration());

        // Test with valid times
        LocalDateTime start = LocalDateTime.now().minusSeconds(10);
        LocalDateTime end = LocalDateTime.now();
        response.setStartedAt(start);
        response.setCompletedAt(end);
        response.calculateDuration();
        assertTrue(response.getTotalDuration() >= 9000);
        assertTrue(response.getTotalDuration() <= 11000);
    }

    @Test
    public void testJobStatusEdgeCases() {
        // Test all status values
        assertEquals(JobStatus.PENDING, JobStatus.valueOf("PENDING"));
        assertEquals(JobStatus.RUNNING, JobStatus.valueOf("RUNNING"));
        assertEquals(JobStatus.SUCCESS, JobStatus.valueOf("SUCCESS"));
        assertEquals(JobStatus.FAILED, JobStatus.valueOf("FAILED"));

        // Test case insensitive fromValue
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("PENDING"));
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("pending"));
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("Pending"));

        // Test invalid value
        assertThrows(IllegalArgumentException.class, () -> JobStatus.fromValue("INVALID"));
        assertThrows(IllegalArgumentException.class, () -> JobStatus.fromValue(""));

        // Test status checks
        assertTrue(JobStatus.SUCCESS.isCompleted());
        assertTrue(JobStatus.FAILED.isCompleted());
        assertFalse(JobStatus.PENDING.isCompleted());
        assertFalse(JobStatus.RUNNING.isCompleted());

        assertTrue(JobStatus.SUCCESS.isSuccess());
        assertFalse(JobStatus.FAILED.isSuccess());
        assertFalse(JobStatus.PENDING.isSuccess());
        assertFalse(JobStatus.RUNNING.isSuccess());

        assertTrue(JobStatus.FAILED.isFailed());
        assertFalse(JobStatus.SUCCESS.isFailed());
        assertFalse(JobStatus.PENDING.isFailed());
        assertFalse(JobStatus.RUNNING.isFailed());

        assertTrue(JobStatus.RUNNING.isActive());
        assertTrue(JobStatus.PENDING.isActive()); // PENDING is also considered active
        assertFalse(JobStatus.SUCCESS.isActive());
        assertFalse(JobStatus.FAILED.isActive());
    }

    @Test
    public void testExecutionStatusEdgeCases() {
        // Test all status values
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.valueOf("PENDING"));
        assertEquals(ExecutionStatus.RUNNING, ExecutionStatus.valueOf("RUNNING"));
        assertEquals(ExecutionStatus.SUCCESS, ExecutionStatus.valueOf("SUCCESS"));
        assertEquals(ExecutionStatus.FAILED, ExecutionStatus.valueOf("FAILED"));

        // Test case insensitive fromValue
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("PENDING"));
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("pending"));
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("Pending"));

        // Test invalid value
        assertThrows(IllegalArgumentException.class, () -> ExecutionStatus.fromValue("INVALID"));
        assertThrows(IllegalArgumentException.class, () -> ExecutionStatus.fromValue(""));

        // Test status checks
        assertTrue(ExecutionStatus.SUCCESS.isCompleted());
        assertTrue(ExecutionStatus.FAILED.isCompleted());
        assertFalse(ExecutionStatus.PENDING.isCompleted());
        assertFalse(ExecutionStatus.RUNNING.isCompleted());
    }

    @Test
    public void testEqualsAndHashCode() {
        // Test PipelineExecutionRequest equality (without timestamps)
        PipelineExecutionRequest req1 = new PipelineExecutionRequest();
        req1.setPipelineFilePath("test.yaml");
        req1.setWorkingDirectory("/test");
        req1.setRequestedAt(null);

        PipelineExecutionRequest req2 = new PipelineExecutionRequest();
        req2.setPipelineFilePath("test.yaml");
        req2.setWorkingDirectory("/test");
        req2.setRequestedAt(null);

        assertEquals(req1, req2);
        assertEquals(req1.hashCode(), req2.hashCode());

        // Test JobResult equality (without timestamps)
        JobResult result1 = JobResult.success("test", "output", 1000);
        result1.setStartedAt(null);
        result1.setCompletedAt(null);
        JobResult result2 = JobResult.success("test", "output", 1000);
        result2.setStartedAt(null);
        result2.setCompletedAt(null);

        assertEquals(result1, result2);
        assertEquals(result1.hashCode(), result2.hashCode());

        // Test DockerExecutionConfig equality
        DockerExecutionConfig config1 = new DockerExecutionConfig("openjdk:21");
        DockerExecutionConfig config2 = new DockerExecutionConfig("openjdk:21");

        assertEquals(config1, config2);
        assertEquals(config1.hashCode(), config2.hashCode());
    }

    @Test
    public void testToString() {
        // Test that toString methods don't throw exceptions
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineFilePath("test.yaml");
        assertNotNull(request.toString());

        JobResult result = JobResult.success("test", "output", 1000);
        assertNotNull(result.toString());

        DockerExecutionConfig config = new DockerExecutionConfig("openjdk:21");
        assertNotNull(config.toString());
    }

    // ========== Additional Tests for 70%+ Branch Coverage ==========

    @Test
    public void testPipelineExecutionRequestEqualsAndHashCode() {
        // Test equals with different objects
        PipelineExecutionRequest req1 = new PipelineExecutionRequest();
        req1.setPipelineFilePath("test.yaml");
        req1.setWorkingDirectory("/test");
        req1.setRequestedAt(null);

        PipelineExecutionRequest req2 = new PipelineExecutionRequest();
        req2.setPipelineFilePath("test.yaml");
        req2.setWorkingDirectory("/test");
        req2.setRequestedAt(null);

        PipelineExecutionRequest req3 = new PipelineExecutionRequest();
        req3.setPipelineFilePath("different.yaml");
        req3.setWorkingDirectory("/test");
        req3.setRequestedAt(null);

        // Test equals with same object
        assertEquals(req1, req1);

        // Test equals with different objects but same values
        assertEquals(req1, req2);
        assertEquals(req1.hashCode(), req2.hashCode());

        // Test equals with different values
        assertNotEquals(req1, req3);

        // Test equals with null
        assertNotEquals(req1, null);

        // Test equals with different class
        assertNotEquals(req1, "not a request");
    }

    @Test
    public void testJobExecutionRequestEqualsAndHashCode() {
        ExecutionJob job1 = new ExecutionJob("test1", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());
        ExecutionJob job2 = new ExecutionJob("test2", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());

        JobExecutionRequest req1 = new JobExecutionRequest();
        req1.setJob(job1);
        req1.setWorkingDirectory("/test");
        req1.setExecutionId("exec-1");
        req1.setRequestedAt(null);

        JobExecutionRequest req2 = new JobExecutionRequest();
        req2.setJob(job1);
        req2.setWorkingDirectory("/test");
        req2.setExecutionId("exec-1");
        req2.setRequestedAt(null);

        JobExecutionRequest req3 = new JobExecutionRequest();
        req3.setJob(job2);
        req3.setWorkingDirectory("/test");
        req3.setExecutionId("exec-1");
        req3.setRequestedAt(null);

        // Test equals with same object
        assertEquals(req1, req1);

        // Test equals with different objects but same values
        assertEquals(req1, req2);
        assertEquals(req1.hashCode(), req2.hashCode());

        // Test equals with different values
        assertNotEquals(req1, req3);

        // Test equals with null
        assertNotEquals(req1, null);

        // Test equals with different class
        assertNotEquals(req1, "not a request");
    }

    @Test
    public void testPipelineExecutionResponseEqualsAndHashCode() {
        List<JobResult> results1 = Arrays.asList(JobResult.success("test1", "output1", 1000));
        List<JobResult> results2 = Arrays.asList(JobResult.success("test2", "output2", 2000));

        PipelineExecutionResponse resp1 = new PipelineExecutionResponse();
        resp1.setExecutionId("exec-1");
        resp1.setStatus(ExecutionStatus.SUCCESS);
        resp1.setResults(results1);
        resp1.setStartedAt(null);
        resp1.setCompletedAt(null);

        PipelineExecutionResponse resp2 = new PipelineExecutionResponse();
        resp2.setExecutionId("exec-1");
        resp2.setStatus(ExecutionStatus.SUCCESS);
        resp2.setResults(results1);
        resp2.setStartedAt(null);
        resp2.setCompletedAt(null);

        PipelineExecutionResponse resp3 = new PipelineExecutionResponse();
        resp3.setExecutionId("exec-2");
        resp3.setStatus(ExecutionStatus.SUCCESS);
        resp3.setResults(results2);
        resp3.setStartedAt(null);
        resp3.setCompletedAt(null);

        // Test equals with same object
        assertEquals(resp1, resp1);

        // Test equals with different objects but same values
        assertEquals(resp1, resp2);
        assertEquals(resp1.hashCode(), resp2.hashCode());

        // Test equals with different values
        assertNotEquals(resp1, resp3);

        // Test equals with null
        assertNotEquals(resp1, null);

        // Test equals with different class
        assertNotEquals(resp1, "not a response");
    }

    @Test
    public void testJobExecutionResponseEqualsAndHashCode() {
        JobResult result1 = JobResult.success("test1", "output1", 1000);
        JobResult result2 = JobResult.success("test2", "output2", 2000);

        JobExecutionResponse resp1 = new JobExecutionResponse();
        resp1.setJobId("job-1");
        resp1.setJobName("test1");
        resp1.setStatus(JobStatus.SUCCESS);
        resp1.setResult(result1);
        resp1.setStartedAt(null);
        resp1.setCompletedAt(null);

        JobExecutionResponse resp2 = new JobExecutionResponse();
        resp2.setJobId("job-1");
        resp2.setJobName("test1");
        resp2.setStatus(JobStatus.SUCCESS);
        resp2.setResult(result1);
        resp2.setStartedAt(null);
        resp2.setCompletedAt(null);

        JobExecutionResponse resp3 = new JobExecutionResponse();
        resp3.setJobId("job-2");
        resp3.setJobName("test2");
        resp3.setStatus(JobStatus.SUCCESS);
        resp3.setResult(result2);
        resp3.setStartedAt(null);
        resp3.setCompletedAt(null);

        // Test equals with same object
        assertEquals(resp1, resp1);

        // Test equals with different objects but same values
        assertEquals(resp1, resp2);
        assertEquals(resp1.hashCode(), resp2.hashCode());

        // Test equals with different values
        assertNotEquals(resp1, resp3);

        // Test equals with null
        assertNotEquals(resp1, null);

        // Test equals with different class
        assertNotEquals(resp1, "not a response");
    }

    @Test
    public void testJobResultEqualsAndHashCode() {
        JobResult result1 = JobResult.success("test1", "output1", 1000);
        result1.setStartedAt(null);
        result1.setCompletedAt(null);

        JobResult result2 = JobResult.success("test1", "output1", 1000);
        result2.setStartedAt(null);
        result2.setCompletedAt(null);

        JobResult result3 = JobResult.success("test2", "output2", 2000);
        result3.setStartedAt(null);
        result3.setCompletedAt(null);

        // Test equals with same object
        assertEquals(result1, result1);

        // Test equals with different objects but same values
        assertEquals(result1, result2);
        assertEquals(result1.hashCode(), result2.hashCode());

        // Test equals with different values
        assertNotEquals(result1, result3);

        // Test equals with null
        assertNotEquals(result1, null);

        // Test equals with different class
        assertNotEquals(result1, "not a result");
    }

    @Test
    public void testDockerExecutionConfigEqualsAndHashCode() {
        DockerExecutionConfig config1 = new DockerExecutionConfig("openjdk:21");
        config1.setTag("17");
        config1.setWorkingDirectory("/app");
        config1.setTimeout(300);

        DockerExecutionConfig config2 = new DockerExecutionConfig("openjdk:21");
        config2.setTag("17");
        config2.setWorkingDirectory("/app");
        config2.setTimeout(300);

        DockerExecutionConfig config3 = new DockerExecutionConfig("openjdk:17");
        config3.setTag("17");
        config3.setWorkingDirectory("/app");
        config3.setTimeout(300);

        // Test equals with same object
        assertEquals(config1, config1);

        // Test equals with different objects but same values
        assertEquals(config1, config2);
        assertEquals(config1.hashCode(), config2.hashCode());

        // Test equals with different values
        assertNotEquals(config1, config3);

        // Test equals with null
        assertNotEquals(config1, null);

        // Test equals with different class
        assertNotEquals(config1, "not a config");
    }

    @Test
    public void testDockerExecutionConfigVolumeMountEqualsAndHashCode() {
        DockerExecutionConfig.VolumeMount volume1 = new DockerExecutionConfig.VolumeMount("/host1", "/container1");
        volume1.setMode("rw");

        DockerExecutionConfig.VolumeMount volume2 = new DockerExecutionConfig.VolumeMount("/host1", "/container1");
        volume2.setMode("rw");

        DockerExecutionConfig.VolumeMount volume3 = new DockerExecutionConfig.VolumeMount("/host2", "/container2");
        volume3.setMode("ro");

        // Test equals with same object
        assertEquals(volume1, volume1);

        // Test equals with different objects but same values
        assertEquals(volume1, volume2);
        assertEquals(volume1.hashCode(), volume2.hashCode());

        // Test equals with different values
        assertNotEquals(volume1, volume3);

        // Test equals with null
        assertNotEquals(volume1, null);

        // Test equals with different class
        assertNotEquals(volume1, "not a volume");
    }

    @Test
    public void testJobResultStatusString() {
        // Test all status string variations
        JobResult success = JobResult.success("test", "output", 1000);
        assertEquals("SUCCESS", success.getStatusString());

        JobResult failure = JobResult.failure("test", 1, "error", 1000);
        assertEquals("FAILED", failure.getStatusString());

        JobResult pending = new JobResult();
        pending.setJobName("test");
        pending.setSuccess(false);
        assertEquals("FAILED", pending.getStatusString());

        JobResult running = new JobResult();
        running.setJobName("test");
        running.setSuccess(true);
        assertEquals("SUCCESS", running.getStatusString());
    }

    @Test
    public void testJobResultIsSuccessAndIsFailed() {
        // Test success cases
        JobResult success = JobResult.success("test", "output", 1000);
        assertTrue(success.isSuccess());
        assertFalse(success.isFailed());

        // Test failure cases
        JobResult failure = JobResult.failure("test", 1, "error", 1000);
        assertFalse(failure.isSuccess());
        assertTrue(failure.isFailed());

        // Test edge cases
        JobResult edgeCase = new JobResult();
        edgeCase.setJobName("test");
        edgeCase.setSuccess(false);
        assertFalse(edgeCase.isSuccess());
        assertTrue(edgeCase.isFailed());

        edgeCase.setSuccess(true);
        assertTrue(edgeCase.isSuccess());
        assertFalse(edgeCase.isFailed());
    }

    @Test
    public void testDockerExecutionConfigEnvironmentOperations() {
        DockerExecutionConfig config = new DockerExecutionConfig("openjdk:21");

        // Test adding environment variables
        config.addEnvironmentVariable("JAVA_HOME", "/usr/lib/jvm/java-21");
        config.addEnvironmentVariable("MAVEN_OPTS", "-Xmx256m");
        assertEquals(2, config.getEnvironment().size());

        // Test adding duplicate key (should overwrite)
        config.addEnvironmentVariable("JAVA_HOME", "/usr/lib/jvm/java-17");
        assertEquals(2, config.getEnvironment().size());
        assertEquals("/usr/lib/jvm/java-17", config.getEnvironment().get("JAVA_HOME"));

        // Test adding null value
        config.addEnvironmentVariable("NULL_VAR", null);
        assertEquals(3, config.getEnvironment().size());
        assertNull(config.getEnvironment().get("NULL_VAR"));

        // Test adding empty key
        config.addEnvironmentVariable("", "empty_key");
        assertEquals(4, config.getEnvironment().size());
        assertEquals("empty_key", config.getEnvironment().get(""));
    }

    @Test
    public void testDockerExecutionConfigVolumeOperations() {
        DockerExecutionConfig config = new DockerExecutionConfig("openjdk:21");

        // Test adding volumes
        DockerExecutionConfig.VolumeMount volume1 = new DockerExecutionConfig.VolumeMount("/host1", "/container1");
        DockerExecutionConfig.VolumeMount volume2 = new DockerExecutionConfig.VolumeMount("/host2", "/container2");

        config.addVolume(volume1);
        config.addVolume(volume2);
        assertEquals(2, config.getVolumes().size());

        // Test adding duplicate volume
        config.addVolume(volume1);
        assertEquals(3, config.getVolumes().size());

        // Test adding null volume (should be ignored due to null check)
        config.addVolume(null);
        assertEquals(3, config.getVolumes().size()); // Should remain 3, not 4
        assertFalse(config.getVolumes().contains(null));
    }

    @Test
    public void testDockerExecutionConfigFullImageName() {
        // Test default tag
        DockerExecutionConfig config1 = new DockerExecutionConfig("openjdk:21");
        assertEquals("openjdk:21:latest", config1.getFullImageName());

        // Test custom tag
        DockerExecutionConfig config2 = new DockerExecutionConfig("openjdk:21");
        config2.setTag("17");
        assertEquals("openjdk:21:17", config2.getFullImageName());

        // Test null image
        DockerExecutionConfig config3 = new DockerExecutionConfig();
        config3.setImage(null);
        config3.setTag("latest");
        assertEquals("null:latest", config3.getFullImageName());

        // Test null tag
        DockerExecutionConfig config4 = new DockerExecutionConfig("openjdk:21");
        config4.setTag(null);
        assertEquals("openjdk:21:null", config4.getFullImageName());
    }

    @Test
    public void testJobResultCalculateDurationWithNullTimes() {
        JobResult result = new JobResult();
        result.setJobName("test");

        // Test with both times null
        result.setStartedAt(null);
        result.setCompletedAt(null);
        result.calculateDuration();
        assertEquals(0, result.getDuration());

        // Test with start time null
        result.setStartedAt(null);
        result.setCompletedAt(LocalDateTime.now());
        result.calculateDuration();
        assertEquals(0, result.getDuration());

        // Test with completion time null
        result.setStartedAt(LocalDateTime.now());
        result.setCompletedAt(null);
        result.calculateDuration();
        assertEquals(0, result.getDuration());
    }

    @Test
    public void testPipelineExecutionResponseCalculateDurationWithNullTimes() {
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Test with both times null
        response.setStartedAt(null);
        response.setCompletedAt(null);
        response.calculateDuration();
        assertEquals(0, response.getTotalDuration());

        // Test with start time null
        response.setStartedAt(null);
        response.setCompletedAt(LocalDateTime.now());
        response.calculateDuration();
        assertEquals(0, response.getTotalDuration());

        // Test with completion time null
        response.setStartedAt(LocalDateTime.now());
        response.setCompletedAt(null);
        response.calculateDuration();
        assertEquals(0, response.getTotalDuration());
    }

    @Test
    public void testJobStatusFromValueCaseSensitivity() {
        // Test all valid cases
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("PENDING"));
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("pending"));
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("Pending"));
        assertEquals(JobStatus.PENDING, JobStatus.fromValue("PeNdInG"));

        assertEquals(JobStatus.RUNNING, JobStatus.fromValue("RUNNING"));
        assertEquals(JobStatus.RUNNING, JobStatus.fromValue("running"));
        assertEquals(JobStatus.RUNNING, JobStatus.fromValue("Running"));

        assertEquals(JobStatus.SUCCESS, JobStatus.fromValue("SUCCESS"));
        assertEquals(JobStatus.SUCCESS, JobStatus.fromValue("success"));
        assertEquals(JobStatus.SUCCESS, JobStatus.fromValue("Success"));

        assertEquals(JobStatus.FAILED, JobStatus.fromValue("FAILED"));
        assertEquals(JobStatus.FAILED, JobStatus.fromValue("failed"));
        assertEquals(JobStatus.FAILED, JobStatus.fromValue("Failed"));
    }

    @Test
    public void testExecutionStatusFromValueCaseSensitivity() {
        // Test all valid cases
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("PENDING"));
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("pending"));
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("Pending"));
        assertEquals(ExecutionStatus.PENDING, ExecutionStatus.fromValue("PeNdInG"));

        assertEquals(ExecutionStatus.RUNNING, ExecutionStatus.fromValue("RUNNING"));
        assertEquals(ExecutionStatus.RUNNING, ExecutionStatus.fromValue("running"));
        assertEquals(ExecutionStatus.RUNNING, ExecutionStatus.fromValue("Running"));

        assertEquals(ExecutionStatus.SUCCESS, ExecutionStatus.fromValue("SUCCESS"));
        assertEquals(ExecutionStatus.SUCCESS, ExecutionStatus.fromValue("success"));
        assertEquals(ExecutionStatus.SUCCESS, ExecutionStatus.fromValue("Success"));

        assertEquals(ExecutionStatus.FAILED, ExecutionStatus.fromValue("FAILED"));
        assertEquals(ExecutionStatus.FAILED, ExecutionStatus.fromValue("failed"));
        assertEquals(ExecutionStatus.FAILED, ExecutionStatus.fromValue("Failed"));
    }

    @Test
    public void testJobResultFactoryMethodsWithDifferentParameters() {
        // Test success with different parameters
        JobResult success1 = JobResult.success("test1", "output1", 1000);
        assertTrue(success1.isSuccess());
        assertEquals("test1", success1.getJobName());
        assertEquals("output1", success1.getOutput());
        assertEquals(1000, success1.getDuration());
        assertEquals(0, success1.getExitCode());
        assertNull(success1.getErrorOutput());

        // Test failure with exit code
        JobResult failure1 = JobResult.failure("test2", 1, "error1", 2000);
        assertTrue(failure1.isFailed());
        assertEquals("test2", failure1.getJobName());
        assertEquals("error1", failure1.getErrorOutput());
        assertEquals(2000, failure1.getDuration());
        assertEquals(1, failure1.getExitCode());
        assertNull(failure1.getOutput());

        // Test failure with only error message
        JobResult failure2 = JobResult.failure("test3", "error2");
        assertTrue(failure2.isFailed());
        assertEquals("test3", failure2.getJobName());
        assertEquals("error2", failure2.getErrorOutput());
        assertEquals(0, failure2.getDuration());
        assertEquals(1, failure2.getExitCode());
        assertNull(failure2.getOutput());
    }

    @Test
    public void testJobResultGetSummary() {
        // Test success case
        JobResult success = JobResult.success("compile", "Build successful", 2000);
        String summary = success.getSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("compile"));
        assertTrue(summary.contains("succeeded"));
        assertTrue(summary.contains("0"));
        assertTrue(summary.contains("2000"));

        // Test failure case
        JobResult failure = JobResult.failure("test", 1, "Tests failed", 1500);
        summary = failure.getSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("test"));
        assertTrue(summary.contains("failed"));
        assertTrue(summary.contains("1"));
        assertTrue(summary.contains("1500"));
    }

    @Test
    public void testJobResultToString() {
        JobResult result = JobResult.success("test", "output", 1000);
        result.setStartedAt(LocalDateTime.now());
        result.setCompletedAt(LocalDateTime.now());
        
        String str = result.toString();
        assertNotNull(str);
        assertTrue(str.contains("JobResult"));
        assertTrue(str.contains("test"));
        assertTrue(str.contains("output"));
    }

    @Test
    public void testJobExecutionRequestToString() {
        ExecutionJob job = new ExecutionJob("test", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJob(job);
        request.setWorkingDirectory("/test");
        request.setExecutionId("exec-1");
        request.setJobId("job-1");
        request.setBranch("main");
        request.setCommit("abc123");
        request.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        request.setTimeout(300);
        request.setRequestedAt(LocalDateTime.now());
        
        String str = request.toString();
        assertNotNull(str);
        assertTrue(str.contains("JobExecutionRequest"));
        assertTrue(str.contains("exec-1"));
        assertTrue(str.contains("job-1"));
    }

    @Test
    public void testPipelineExecutionRequestToString() {
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineFilePath("test.yaml");
        request.setWorkingDirectory("/test");
        request.setBranch("main");
        request.setCommit("abc123");
        request.setRepositoryType(PipelineExecutionRequest.RepositoryType.GITHUB);
        request.setGitHubUrl("https://github.com/user/repo");
        request.setExecutionId("exec-1");
        request.setRequestedAt(LocalDateTime.now());
        
        String str = request.toString();
        assertNotNull(str);
        assertTrue(str.contains("PipelineExecutionRequest"));
        assertTrue(str.contains("exec-1"));
        assertTrue(str.contains("test.yaml"));
    }

    // ========== Additional Tests to Reach 70% Branch Coverage ==========

    @Test
    public void testJobExecutionRequestParameterizedConstructor() {
        // Test the parameterized constructor
        ExecutionJob job = new ExecutionJob("test", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());
        JobExecutionRequest request = new JobExecutionRequest(job, "/workspace", "exec-1", 
            PipelineExecutionRequest.RepositoryType.LOCAL);
        
        assertEquals(job, request.getJob());
        assertEquals("/workspace", request.getWorkingDirectory());
        assertEquals("exec-1", request.getExecutionId());
        assertEquals(PipelineExecutionRequest.RepositoryType.LOCAL, request.getRepositoryType());
        assertNotNull(request.getRequestedAt());
        assertEquals(300, request.getTimeout()); // default timeout
    }

    @Test
    public void testJobExecutionRequestEnvironmentWithNull() {
        JobExecutionRequest request = new JobExecutionRequest();
        
        // Test getEnvironment with null
        assertNull(request.getEnvironment());
        
        // Test setEnvironment with null
        request.setEnvironment(null);
        assertNull(request.getEnvironment());
        
        // Test setEnvironment with valid map
        Map<String, String> env = new HashMap<>();
        env.put("KEY1", "value1");
        env.put("KEY2", "value2");
        request.setEnvironment(env);
        
        Map<String, String> returnedEnv = request.getEnvironment();
        assertNotNull(returnedEnv);
        assertEquals(2, returnedEnv.size());
        // Verify it's a defensive copy
        assertNotSame(env, returnedEnv);
        
        // Modify original, verify copy is not affected
        env.put("KEY3", "value3");
        assertEquals(2, returnedEnv.size()); // still 2, not 3
    }

    @Test
    public void testJobExecutionRequestEqualsWithAllFields() {
        ExecutionJob job1 = new ExecutionJob("test1", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());
        ExecutionJob job2 = new ExecutionJob("test2", "openjdk:21", Arrays.asList("mvn test"), Arrays.asList());
        
        JobExecutionRequest req1 = new JobExecutionRequest();
        req1.setJob(job1);
        req1.setWorkingDirectory("/test");
        req1.setExecutionId("exec-1");
        req1.setJobId("job-1");
        req1.setBranch("main");
        req1.setCommit("abc123");
        req1.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        req1.setGitHubUrl("url1");
        Map<String, String> env1 = new HashMap<>();
        env1.put("KEY", "VALUE");
        req1.setEnvironment(env1);
        req1.setTimeout(300);
        req1.setRequestedAt(LocalDateTime.of(2023, 1, 1, 0, 0));
        
        JobExecutionRequest req2 = new JobExecutionRequest();
        req2.setJob(job1);
        req2.setWorkingDirectory("/test");
        req2.setExecutionId("exec-1");
        req2.setJobId("job-1");
        req2.setBranch("main");
        req2.setCommit("abc123");
        req2.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        req2.setGitHubUrl("url1");
        Map<String, String> env2 = new HashMap<>();
        env2.put("KEY", "VALUE");
        req2.setEnvironment(env2);
        req2.setTimeout(300);
        req2.setRequestedAt(LocalDateTime.of(2023, 1, 1, 0, 0));
        
        // Test equality
        assertEquals(req1, req2);
        assertEquals(req1.hashCode(), req2.hashCode());
        
        // Test inequality with different job
        req2.setJob(job2);
        assertNotEquals(req1, req2);
        
        // Test inequality with different environment
        Map<String, String> env3 = new HashMap<>();
        env3.put("KEY", "VALUE2");
        req2.setEnvironment(env3);
        req2.setJob(job1);
        assertNotEquals(req1, req2);
    }

    @Test
    public void testPipelineExecutionRequestParameterizedConstructor() {
        // Test the parameterized constructor
        PipelineExecutionRequest request = new PipelineExecutionRequest("test.yaml", "/workspace", 
            PipelineExecutionRequest.RepositoryType.GITHUB);
        
        assertEquals("test.yaml", request.getPipelineFilePath());
        assertEquals("/workspace", request.getWorkingDirectory());
        assertEquals(PipelineExecutionRequest.RepositoryType.GITHUB, request.getRepositoryType());
        assertNotNull(request.getRequestedAt());
    }

    @Test
    public void testPipelineExecutionRequestEqualsWithAllFields() {
        PipelineExecutionRequest req1 = new PipelineExecutionRequest();
        req1.setPipelineFilePath("test.yaml");
        req1.setWorkingDirectory("/test");
        req1.setBranch("main");
        req1.setCommit("abc123");
        req1.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        req1.setGitHubUrl("url1");
        req1.setExecutionId("exec-1");
        req1.setRequestedAt(LocalDateTime.of(2023, 1, 1, 0, 0));
        
        PipelineExecutionRequest req2 = new PipelineExecutionRequest();
        req2.setPipelineFilePath("test.yaml");
        req2.setWorkingDirectory("/test");
        req2.setBranch("main");
        req2.setCommit("abc123");
        req2.setRepositoryType(PipelineExecutionRequest.RepositoryType.LOCAL);
        req2.setGitHubUrl("url1");
        req2.setExecutionId("exec-1");
        req2.setRequestedAt(LocalDateTime.of(2023, 1, 1, 0, 0));
        
        // Test equality
        assertEquals(req1, req2);
        assertEquals(req1.hashCode(), req2.hashCode());
        
        // Test inequality with different field
        req2.setPipelineFilePath("other.yaml");
        assertNotEquals(req1, req2);
        
        // Test with null values
        req2.setPipelineFilePath("test.yaml");
        req2.setBranch(null);
        assertNotEquals(req1, req2);
        
        // Test with same instance
        assertEquals(req1, req1);
        
        // Test with null requestedAt
        req1.setRequestedAt(null);
        req2.setRequestedAt(null);
        req2.setBranch("main");
        assertEquals(req1, req2);
    }

}
