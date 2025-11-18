package com.company.cicd.database.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for entity classes to increase code coverage.
 * Tests constructors, getters, setters, and other methods.
 */
public class EntityTest {

    @Test
    void testExecutionStatusEnum() {
        // Test enum values
        assertThat(ExecutionStatus.PENDING).isNotNull();
        assertThat(ExecutionStatus.RUNNING).isNotNull();
        assertThat(ExecutionStatus.SUCCESS).isNotNull();
        assertThat(ExecutionStatus.FAILED).isNotNull();
        assertThat(ExecutionStatus.SKIPPED).isNotNull();

        // Test enum valueOf
        assertThat(ExecutionStatus.valueOf("PENDING")).isEqualTo(ExecutionStatus.PENDING);
        assertThat(ExecutionStatus.valueOf("RUNNING")).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(ExecutionStatus.valueOf("SUCCESS")).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(ExecutionStatus.valueOf("FAILED")).isEqualTo(ExecutionStatus.FAILED);
        assertThat(ExecutionStatus.valueOf("SKIPPED")).isEqualTo(ExecutionStatus.SKIPPED);

        // Test enum values() method
        ExecutionStatus[] values = ExecutionStatus.values();
        assertThat(values).hasSize(5);
        assertThat(values).containsExactlyInAnyOrder(
                ExecutionStatus.PENDING,
                ExecutionStatus.RUNNING,
                ExecutionStatus.SUCCESS,
                ExecutionStatus.FAILED,
                ExecutionStatus.SKIPPED);
    }

    @Test
    void testPipelineExecutionEntity() {
        // Test constructor
        LocalDateTime startTime = LocalDateTime.now();
        PipelineExecution pipeline = new PipelineExecution("test-pipeline", startTime, ExecutionStatus.PENDING, 1);

        // Test getters
        assertThat(pipeline.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(pipeline.getStartTime()).isEqualTo(startTime);
        assertThat(pipeline.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(pipeline.getRunNo()).isEqualTo(1);
        assertThat(pipeline.getId()).isNull(); // Not set yet

        // Test setters
        pipeline.setId(1L);
        pipeline.setGitHash("abc123");
        pipeline.setGitBranch("main");
        pipeline.setGitRepo("https://github.com/test/repo.git");
        pipeline.setEndTime(LocalDateTime.now().plusHours(1));
        pipeline.setStatus(ExecutionStatus.SUCCESS);

        assertThat(pipeline.getId()).isEqualTo(1L);
        assertThat(pipeline.getGitHash()).isEqualTo("abc123");
        assertThat(pipeline.getGitBranch()).isEqualTo("main");
        assertThat(pipeline.getGitRepo()).isEqualTo("https://github.com/test/repo.git");
        assertThat(pipeline.getEndTime()).isNotNull();
        assertThat(pipeline.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        // Test toString
        String toString = pipeline.toString();
        assertThat(toString).contains("test-pipeline");
        assertThat(toString).contains("abc123");
    }

    @Test
    void testStageExecutionEntity() {
        // Create pipeline execution first
        PipelineExecution pipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);
        pipeline.setId(1L);

        // Test constructor
        LocalDateTime startTime = LocalDateTime.now();
        StageExecution stage = new StageExecution("test-pipeline", "build", startTime, ExecutionStatus.PENDING,
                pipeline);

        // Test getters
        assertThat(stage.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(stage.getStageName()).isEqualTo("build");
        assertThat(stage.getStartTime()).isEqualTo(startTime);
        assertThat(stage.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(stage.getPipelineExecution()).isEqualTo(pipeline);
        assertThat(stage.getId()).isNull(); // Not set yet

        // Test setters
        stage.setId(1L);
        stage.setEndTime(LocalDateTime.now().plusHours(1));
        stage.setStatus(ExecutionStatus.SUCCESS);

        assertThat(stage.getId()).isEqualTo(1L);
        assertThat(stage.getEndTime()).isNotNull();
        assertThat(stage.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        // Test toString
        String toString = stage.toString();
        assertThat(toString).contains("test-pipeline");
        assertThat(toString).contains("build");
    }

    @Test
    void testJobExecutionEntity() {
        // Create pipeline and stage executions first
        PipelineExecution pipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);
        pipeline.setId(1L);

        StageExecution stage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                ExecutionStatus.PENDING, pipeline);
        stage.setId(1L);

        // Test constructor
        LocalDateTime startTime = LocalDateTime.now();
        JobExecution job = new JobExecution("job-1", "compile", "build", "test-pipeline", startTime,
                ExecutionStatus.PENDING, stage);

        // Test getters
        assertThat(job.getJobId()).isEqualTo("job-1");
        assertThat(job.getJobName()).isEqualTo("compile");
        assertThat(job.getStageName()).isEqualTo("build");
        assertThat(job.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(job.getStartTime()).isEqualTo(startTime);
        assertThat(job.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(job.getStageExecution()).isEqualTo(stage);
        assertThat(job.getId()).isNull(); // Not set yet

        // Test setters
        job.setId(1L);
        job.setEndTime(LocalDateTime.now().plusHours(1));
        job.setStatus(ExecutionStatus.SUCCESS);

        assertThat(job.getId()).isEqualTo(1L);
        assertThat(job.getEndTime()).isNotNull();
        assertThat(job.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        // Test toString
        String toString = job.toString();
        assertThat(toString).contains("job-1");
        assertThat(toString).contains("compile");
    }

    @Test
    void testPipelineExecutionWithNullValues() {
        // Test constructor with minimal parameters
        PipelineExecution pipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);

        // Test that optional fields are null initially
        assertThat(pipeline.getGitHash()).isNull();
        assertThat(pipeline.getGitBranch()).isNull();
        assertThat(pipeline.getGitRepo()).isNull();
        assertThat(pipeline.getEndTime()).isNull();

        // Test setting null values
        pipeline.setGitHash(null);
        pipeline.setGitBranch(null);
        pipeline.setGitRepo(null);
        pipeline.setEndTime(null);

        assertThat(pipeline.getGitHash()).isNull();
        assertThat(pipeline.getGitBranch()).isNull();
        assertThat(pipeline.getGitRepo()).isNull();
        assertThat(pipeline.getEndTime()).isNull();
    }

    @Test
    void testStageExecutionWithNullValues() {
        // Create pipeline execution
        PipelineExecution pipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);
        pipeline.setId(1L);

        // Test constructor
        StageExecution stage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                ExecutionStatus.PENDING, pipeline);

        // Test that optional fields are null initially
        assertThat(stage.getEndTime()).isNull();

        // Test setting null values
        stage.setEndTime(null);

        assertThat(stage.getEndTime()).isNull();
    }

    @Test
    void testJobExecutionWithNullValues() {
        // Create pipeline and stage executions
        PipelineExecution pipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);
        pipeline.setId(1L);

        StageExecution stage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                ExecutionStatus.PENDING, pipeline);
        stage.setId(1L);

        // Test constructor
        JobExecution job = new JobExecution("job-1", "compile", "build", "test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, stage);

        // Test that optional fields are null initially
        assertThat(job.getEndTime()).isNull();

        // Test setting null values
        job.setEndTime(null);

        assertThat(job.getEndTime()).isNull();
    }

    @Test
    void testEntityEquality() {
        // Test PipelineExecution equality
        PipelineExecution pipeline1 = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);
        PipelineExecution pipeline2 = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, 1);
        pipeline1.setId(1L);
        pipeline2.setId(1L);

        // Note: These entities don't override equals/hashCode, so they won't be equal
        // This test documents the current behavior
        assertThat(pipeline1).isNotEqualTo(pipeline2);

        // Test StageExecution equality
        StageExecution stage1 = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                ExecutionStatus.PENDING, pipeline1);
        StageExecution stage2 = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                ExecutionStatus.PENDING, pipeline1);
        stage1.setId(1L);
        stage2.setId(1L);

        assertThat(stage1).isNotEqualTo(stage2);

        // Test JobExecution equality
        JobExecution job1 = new JobExecution("job-1", "compile", "build", "test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, stage1);
        JobExecution job2 = new JobExecution("job-1", "compile", "build", "test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, stage1);
        job1.setId(1L);
        job2.setId(1L);

        assertThat(job1).isNotEqualTo(job2);
    }
}
