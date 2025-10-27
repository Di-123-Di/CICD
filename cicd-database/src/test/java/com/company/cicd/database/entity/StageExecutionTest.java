package com.company.cicd.database.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for StageExecution entity.
 */
public class StageExecutionTest {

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
    }

    @Test
    void testDefaultConstructor() {
        StageExecution execution = new StageExecution();
        assertThat(execution).isNotNull();
        assertThat(execution.getJobExecutions()).isNotNull();
        assertThat(execution.getJobExecutions()).isEmpty();
    }

    @Test
    void testConstructorWithRequiredFields() {
        assertThat(stageExecution.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(stageExecution.getStageName()).isEqualTo("build");
        assertThat(stageExecution.getStartTime()).isEqualTo(testTime);
        assertThat(stageExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(stageExecution.getPipelineExecution()).isEqualTo(pipelineExecution);
        assertThat(stageExecution.getJobExecutions()).isNotNull();
        assertThat(stageExecution.getJobExecutions()).isEmpty();
    }

    @Test
    void testGettersAndSetters() {
        // Test ID
        stageExecution.setId(123L);
        assertThat(stageExecution.getId()).isEqualTo(123L);

        // Test Pipeline Name
        stageExecution.setPipelineName("new-pipeline");
        assertThat(stageExecution.getPipelineName()).isEqualTo("new-pipeline");

        // Test Stage Name
        stageExecution.setStageName("deploy");
        assertThat(stageExecution.getStageName()).isEqualTo("deploy");

        // Test Start Time
        LocalDateTime newStartTime = LocalDateTime.now().plusHours(1);
        stageExecution.setStartTime(newStartTime);
        assertThat(stageExecution.getStartTime()).isEqualTo(newStartTime);

        // Test End Time
        LocalDateTime endTime = LocalDateTime.now().plusHours(2);
        stageExecution.setEndTime(endTime);
        assertThat(stageExecution.getEndTime()).isEqualTo(endTime);

        // Test Status
        stageExecution.setStatus(ExecutionStatus.SUCCESS);
        assertThat(stageExecution.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        // Test Pipeline Execution
        PipelineExecution newPipeline = new PipelineExecution("new-pipeline", testTime, ExecutionStatus.RUNNING, 2);
        stageExecution.setPipelineExecution(newPipeline);
        assertThat(stageExecution.getPipelineExecution()).isEqualTo(newPipeline);

        // Test Created At
        LocalDateTime createdAt = LocalDateTime.now().minusDays(1);
        stageExecution.setCreatedAt(createdAt);
        assertThat(stageExecution.getCreatedAt()).isEqualTo(createdAt);

        // Test Updated At
        LocalDateTime updatedAt = LocalDateTime.now();
        stageExecution.setUpdatedAt(updatedAt);
        assertThat(stageExecution.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void testJobExecutionsManagement() {
        JobExecution job1 = new JobExecution("job-1", "compile", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution);
        JobExecution job2 = new JobExecution("job-2", "test", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution);

        // Test adding job executions
        stageExecution.addJobExecution(job1);
        stageExecution.addJobExecution(job2);

        assertThat(stageExecution.getJobExecutions()).hasSize(2);
        assertThat(stageExecution.getJobExecutions()).contains(job1, job2);
        assertThat(job1.getStageExecution()).isEqualTo(stageExecution);
        assertThat(job2.getStageExecution()).isEqualTo(stageExecution);

        // Test removing job execution
        stageExecution.removeJobExecution(job1);
        assertThat(stageExecution.getJobExecutions()).hasSize(1);
        assertThat(stageExecution.getJobExecutions()).containsOnly(job2);
        assertThat(job1.getStageExecution()).isNull();

        // Test setting job executions list
        List<JobExecution> newJobs = new ArrayList<>();
        newJobs.add(job1);
        stageExecution.setJobExecutions(newJobs);
        assertThat(stageExecution.getJobExecutions()).hasSize(1);
        assertThat(stageExecution.getJobExecutions()).containsOnly(job1);
    }

    @Test
    void testToString() {
        stageExecution.setId(1L);
        stageExecution.setEndTime(testTime.plusHours(1));

        String toString = stageExecution.toString();

        assertThat(toString).contains("StageExecution{");
        assertThat(toString).contains("id=1");
        assertThat(toString).contains("pipelineName='test-pipeline'");
        assertThat(toString).contains("stageName='build'");
        assertThat(toString).contains("status=PENDING");
        assertThat(toString).contains("pipelineExecutionId=1");
        assertThat(toString).contains("createdAt=");
        assertThat(toString).contains("updatedAt=");
    }

    @Test
    void testToStringWithNullPipelineExecution() {
        stageExecution.setId(1L);
        stageExecution.setPipelineExecution(null);

        String toString = stageExecution.toString();

        assertThat(toString).contains("pipelineExecutionId=null");
    }

    @Test
    void testAllExecutionStatuses() {
        for (ExecutionStatus status : ExecutionStatus.values()) {
            stageExecution.setStatus(status);
            assertThat(stageExecution.getStatus()).isEqualTo(status);
        }
    }

    @Test
    void testNullValues() {
        StageExecution execution = new StageExecution();

        // Test that null values are handled properly
        execution.setEndTime(null);
        assertThat(execution.getEndTime()).isNull();

        execution.setPipelineExecution(null);
        assertThat(execution.getPipelineExecution()).isNull();
    }

    @Test
    void testBidirectionalRelationship() {
        JobExecution job = new JobExecution("job-1", "compile", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, null);

        // Test that adding a job execution sets the bidirectional relationship
        stageExecution.addJobExecution(job);
        assertThat(job.getStageExecution()).isEqualTo(stageExecution);

        // Test that removing a job execution clears the bidirectional relationship
        stageExecution.removeJobExecution(job);
        assertThat(job.getStageExecution()).isNull();
    }

    @Test
    void testGetJobExecutions_ReturnsDefensiveCopy() {
        // Given
        JobExecution job1 = new JobExecution("job-1", "compile", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution);
        JobExecution job2 = new JobExecution("job-2", "test", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution);
        
        stageExecution.addJobExecution(job1);
        stageExecution.addJobExecution(job2);

        // When
        List<JobExecution> retrieved = stageExecution.getJobExecutions();
        
        // Then
        assertThat(retrieved).hasSize(2);
        assertThat(retrieved).isNotSameAs(stageExecution.getJobExecutions());
        
        // Modify the returned list
        retrieved.add(new JobExecution("job-3", "deploy", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution));
        
        // Original list should not be affected
        assertThat(stageExecution.getJobExecutions()).hasSize(2);
    }

    @Test
    void testSetJobExecutions_WithNull_CreatesEmptyList() {
        // When
        stageExecution.setJobExecutions(null);
        
        // Then
        assertThat(stageExecution.getJobExecutions()).isNotNull();
        assertThat(stageExecution.getJobExecutions()).isEmpty();
    }

    @Test
    void testSetJobExecutions_CreatesDefensiveCopy() {
        // Given
        List<JobExecution> jobs = new ArrayList<>();
        JobExecution job1 = new JobExecution("job-1", "compile", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution);
        jobs.add(job1);
        
        // When
        stageExecution.setJobExecutions(jobs);
        
        // Then
        assertThat(stageExecution.getJobExecutions()).hasSize(1);
        
        // Modify the original list
        jobs.add(new JobExecution("job-2", "test", "build", "test-pipeline", testTime,
                ExecutionStatus.PENDING, stageExecution));
        
        // Internal list should not be affected
        assertThat(stageExecution.getJobExecutions()).hasSize(1);
    }
}
