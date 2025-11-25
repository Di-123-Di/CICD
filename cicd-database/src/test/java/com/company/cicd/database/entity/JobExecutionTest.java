package com.company.cicd.database.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for JobExecution entity.
 */
public class JobExecutionTest {

    private JobExecution jobExecution;
    private StageExecution stageExecution;
    private PipelineExecution pipelineExecution;
    private LocalDateTime testTime;

    @BeforeEach
    void setUp() {
        testTime = LocalDateTime.now();
        pipelineExecution = new PipelineExecution("test-pipeline", testTime, ExecutionStatus.PENDING, 1);
        pipelineExecution.setId(1L);

        stageExecution = new StageExecution("test-pipeline", "build", testTime, ExecutionStatus.PENDING,
                pipelineExecution);
        stageExecution.setId(1L);

        jobExecution = new JobExecution("job-1", "compile", "build", "test-pipeline", testTime, ExecutionStatus.PENDING,
                stageExecution);
    }

    @Test
    void testDefaultConstructor() {
        JobExecution execution = new JobExecution();
        assertThat(execution).isNotNull();
    }

    @Test
    void testConstructorWithRequiredFields() {
        assertThat(jobExecution.getJobId()).isEqualTo("job-1");
        assertThat(jobExecution.getJobName()).isEqualTo("compile");
        assertThat(jobExecution.getStageName()).isEqualTo("build");
        assertThat(jobExecution.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(jobExecution.getStartTime()).isEqualTo(testTime);
        assertThat(jobExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(jobExecution.getStageExecution()).isEqualTo(stageExecution);
    }

    @Test
    void testGettersAndSetters() {
        // Test ID
        jobExecution.setId(123L);
        assertThat(jobExecution.getId()).isEqualTo(123L);

        // Test Job ID
        jobExecution.setJobId("new-job-id");
        assertThat(jobExecution.getJobId()).isEqualTo("new-job-id");

        // Test Job Name
        jobExecution.setJobName("deploy");
        assertThat(jobExecution.getJobName()).isEqualTo("deploy");

        // Test Stage Name
        jobExecution.setStageName("deploy");
        assertThat(jobExecution.getStageName()).isEqualTo("deploy");

        // Test Pipeline Name
        jobExecution.setPipelineName("new-pipeline");
        assertThat(jobExecution.getPipelineName()).isEqualTo("new-pipeline");

        // Test Start Time
        LocalDateTime newStartTime = LocalDateTime.now().plusHours(1);
        jobExecution.setStartTime(newStartTime);
        assertThat(jobExecution.getStartTime()).isEqualTo(newStartTime);

        // Test End Time
        LocalDateTime endTime = LocalDateTime.now().plusHours(2);
        jobExecution.setEndTime(endTime);
        assertThat(jobExecution.getEndTime()).isEqualTo(endTime);

        // Test Status
        jobExecution.setStatus(ExecutionStatus.SUCCESS);
        assertThat(jobExecution.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        // Test Stage Execution
        StageExecution newStage = new StageExecution("new-pipeline", "deploy", testTime, ExecutionStatus.RUNNING,
                pipelineExecution);
        jobExecution.setStageExecution(newStage);
        assertThat(jobExecution.getStageExecution()).isEqualTo(newStage);

        // Test Created At
        LocalDateTime createdAt = LocalDateTime.now().minusDays(1);
        jobExecution.setCreatedAt(createdAt);
        assertThat(jobExecution.getCreatedAt()).isEqualTo(createdAt);

        // Test Updated At
        LocalDateTime updatedAt = LocalDateTime.now();
        jobExecution.setUpdatedAt(updatedAt);
        assertThat(jobExecution.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void testToString() {
        jobExecution.setId(1L);
        jobExecution.setEndTime(testTime.plusHours(1));

        String toString = jobExecution.toString();

        assertThat(toString).contains("JobExecution{");
        assertThat(toString).contains("id=1");
        assertThat(toString).contains("jobId='job-1'");
        assertThat(toString).contains("jobName='compile'");
        assertThat(toString).contains("stageName='build'");
        assertThat(toString).contains("pipelineName='test-pipeline'");
        assertThat(toString).contains("status=PENDING");
        assertThat(toString).contains("stageExecutionId=1");
        assertThat(toString).contains("createdAt=");
        assertThat(toString).contains("updatedAt=");
    }

    @Test
    void testToStringWithNullStageExecution() {
        jobExecution.setId(1L);
        jobExecution.setStageExecution(null);

        String toString = jobExecution.toString();

        assertThat(toString).contains("stageExecutionId=null");
    }

    @Test
    void testAllExecutionStatuses() {
        for (ExecutionStatus status : ExecutionStatus.values()) {
            jobExecution.setStatus(status);
            assertThat(jobExecution.getStatus()).isEqualTo(status);
        }
    }

    @Test
    void testNullValues() {
        JobExecution execution = new JobExecution();

        // Test that null values are handled properly
        execution.setEndTime(null);
        assertThat(execution.getEndTime()).isNull();

        execution.setStageExecution(null);
        assertThat(execution.getStageExecution()).isNull();
    }

    @Test
    void testJobIdUniqueness() {
        // Test that job ID can be set to different values
        jobExecution.setJobId("unique-job-123");
        assertThat(jobExecution.getJobId()).isEqualTo("unique-job-123");

        jobExecution.setJobId("another-unique-job-456");
        assertThat(jobExecution.getJobId()).isEqualTo("another-unique-job-456");
    }

    @Test
    void testEmptyStringValues() {
        jobExecution.setJobId("");
        assertThat(jobExecution.getJobId()).isEmpty();

        jobExecution.setJobName("");
        assertThat(jobExecution.getJobName()).isEmpty();

        jobExecution.setStageName("");
        assertThat(jobExecution.getStageName()).isEmpty();

        jobExecution.setPipelineName("");
        assertThat(jobExecution.getPipelineName()).isEmpty();
    }

    @Test
    void testLongStringValues() {
        String longJobId = "a".repeat(100);
        String longJobName = "b".repeat(100);
        String longStageName = "c".repeat(100);
        String longPipelineName = "d".repeat(100);

        jobExecution.setJobId(longJobId);
        jobExecution.setJobName(longJobName);
        jobExecution.setStageName(longStageName);
        jobExecution.setPipelineName(longPipelineName);

        assertThat(jobExecution.getJobId()).isEqualTo(longJobId);
        assertThat(jobExecution.getJobName()).isEqualTo(longJobName);
        assertThat(jobExecution.getStageName()).isEqualTo(longStageName);
        assertThat(jobExecution.getPipelineName()).isEqualTo(longPipelineName);
    }

    @Test
    void testArtifactUrlsWithValidList() {
        List<String> artifactUrls = Arrays.asList(
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file.jar",
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/report.html"
        );

        jobExecution.setArtifactUrls(artifactUrls);
        List<String> retrieved = jobExecution.getArtifactUrls();

        assertThat(retrieved).isNotNull();
        assertThat(retrieved).hasSize(2);
        assertThat(retrieved).containsExactlyElementsOf(artifactUrls);
    }

    @Test
    void testArtifactUrlsWithNull() {
        jobExecution.setArtifactUrls(null);
        List<String> retrieved = jobExecution.getArtifactUrls();

        assertThat(retrieved).isNotNull();
        assertThat(retrieved).isEmpty();
    }

    @Test
    void testArtifactUrlsWithEmptyList() {
        jobExecution.setArtifactUrls(new ArrayList<>());
        List<String> retrieved = jobExecution.getArtifactUrls();

        assertThat(retrieved).isNotNull();
        assertThat(retrieved).isEmpty();
    }

    @Test
    void testArtifactUrlsWithSingleUrl() {
        List<String> artifactUrls = Arrays.asList("http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file.jar");

        jobExecution.setArtifactUrls(artifactUrls);
        List<String> retrieved = jobExecution.getArtifactUrls();

        assertThat(retrieved).hasSize(1);
        assertThat(retrieved).containsExactly("http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file.jar");
    }

    @Test
    void testArtifactUrlsJsonWithValidJson() {
        String json = "[\"http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file.jar\"]";
        jobExecution.setArtifactUrlsJson(json);

        assertThat(jobExecution.getArtifactUrlsJson()).isEqualTo(json);
        List<String> retrieved = jobExecution.getArtifactUrls();
        assertThat(retrieved).hasSize(1);
    }

    @Test
    void testArtifactUrlsJsonWithNull() {
        jobExecution.setArtifactUrlsJson(null);
        assertThat(jobExecution.getArtifactUrlsJson()).isNull();
        assertThat(jobExecution.getArtifactUrls()).isEmpty();
    }

    @Test
    void testArtifactUrlsJsonWithEmptyString() {
        jobExecution.setArtifactUrlsJson("");
        List<String> retrieved = jobExecution.getArtifactUrls();
        assertThat(retrieved).isEmpty();
    }

    @Test
    void testArtifactUrlsJsonWithEmptyArray() {
        jobExecution.setArtifactUrlsJson("[]");
        List<String> retrieved = jobExecution.getArtifactUrls();
        assertThat(retrieved).isEmpty();
    }

    @Test
    void testArtifactUrlsJsonWithMultipleUrls() {
        String json = "[\"http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file1.jar\",\"http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file2.html\"]";
        jobExecution.setArtifactUrlsJson(json);
        List<String> retrieved = jobExecution.getArtifactUrls();
        assertThat(retrieved).hasSize(2);
    }

    @Test
    void testArtifactUrlsWithSpecialCharacters() {
        List<String> artifactUrls = Arrays.asList(
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file with spaces.jar",
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file\"quoted\".jar"
        );

        jobExecution.setArtifactUrls(artifactUrls);
        List<String> retrieved = jobExecution.getArtifactUrls();

        assertThat(retrieved).hasSize(2);
        // URLs with special characters should be properly escaped in JSON
        String json = jobExecution.getArtifactUrlsJson();
        assertThat(json).contains("file with spaces.jar");
    }

    @Test
    void testArtifactUrlsRoundTrip() {
        List<String> originalUrls = Arrays.asList(
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file1.jar",
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file2.html",
            "http://minio:9000/bucket/artifacts/pipeline/1/stage/job/file3.xml"
        );

        jobExecution.setArtifactUrls(originalUrls);
        String json = jobExecution.getArtifactUrlsJson();
        
        // Create new instance and set from JSON
        JobExecution newExecution = new JobExecution();
        newExecution.setArtifactUrlsJson(json);
        List<String> retrieved = newExecution.getArtifactUrls();

        assertThat(retrieved).containsExactlyElementsOf(originalUrls);
    }

    @Test
    void testArtifactUrlsWithMalformedJson() {
        // Test that malformed JSON is handled gracefully
        jobExecution.setArtifactUrlsJson("not a json array");
        List<String> retrieved = jobExecution.getArtifactUrls();
        // Should return empty list or handle gracefully
        assertThat(retrieved).isNotNull();
    }
}
