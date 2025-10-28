package com.company.cicd.database.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for PipelineExecution entity.
 */
public class PipelineExecutionTest {

    private PipelineExecution pipelineExecution;
    private LocalDateTime testTime;

    @BeforeEach
    void setUp() {
        testTime = LocalDateTime.now();
        pipelineExecution = new PipelineExecution("test-pipeline", testTime, ExecutionStatus.PENDING, 1);
    }

    @Test
    void testDefaultConstructor() {
        PipelineExecution execution = new PipelineExecution();
        assertThat(execution).isNotNull();
        assertThat(execution.getStageExecutions()).isNotNull();
        assertThat(execution.getStageExecutions()).isEmpty();
    }

    @Test
    void testConstructorWithRequiredFields() {
        assertThat(pipelineExecution.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(pipelineExecution.getStartTime()).isEqualTo(testTime);
        assertThat(pipelineExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        assertThat(pipelineExecution.getRunNo()).isEqualTo(1);
        assertThat(pipelineExecution.getStageExecutions()).isNotNull();
        assertThat(pipelineExecution.getStageExecutions()).isEmpty();
    }

    @Test
    void testGettersAndSetters() {
        // Test ID
        pipelineExecution.setId(123L);
        assertThat(pipelineExecution.getId()).isEqualTo(123L);

        // Test Pipeline Name
        pipelineExecution.setPipelineName("new-pipeline");
        assertThat(pipelineExecution.getPipelineName()).isEqualTo("new-pipeline");

        // Test Start Time
        LocalDateTime newStartTime = LocalDateTime.now().plusHours(1);
        pipelineExecution.setStartTime(newStartTime);
        assertThat(pipelineExecution.getStartTime()).isEqualTo(newStartTime);

        // Test End Time
        LocalDateTime endTime = LocalDateTime.now().plusHours(2);
        pipelineExecution.setEndTime(endTime);
        assertThat(pipelineExecution.getEndTime()).isEqualTo(endTime);

        // Test Status
        pipelineExecution.setStatus(ExecutionStatus.SUCCESS);
        assertThat(pipelineExecution.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);

        // Test Run Number
        pipelineExecution.setRunNo(5);
        assertThat(pipelineExecution.getRunNo()).isEqualTo(5);

        // Test Git Hash
        pipelineExecution.setGitHash("abc123def456");
        assertThat(pipelineExecution.getGitHash()).isEqualTo("abc123def456");

        // Test Git Branch
        pipelineExecution.setGitBranch("feature-branch");
        assertThat(pipelineExecution.getGitBranch()).isEqualTo("feature-branch");

        // Test Git Repo
        pipelineExecution.setGitRepo("https://github.com/test/repo.git");
        assertThat(pipelineExecution.getGitRepo()).isEqualTo("https://github.com/test/repo.git");

        // Test Created At
        LocalDateTime createdAt = LocalDateTime.now().minusDays(1);
        pipelineExecution.setCreatedAt(createdAt);
        assertThat(pipelineExecution.getCreatedAt()).isEqualTo(createdAt);

        // Test Updated At
        LocalDateTime updatedAt = LocalDateTime.now();
        pipelineExecution.setUpdatedAt(updatedAt);
        assertThat(pipelineExecution.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void testStageExecutionsManagement() {
        StageExecution stage1 = new StageExecution("test-pipeline", "build", testTime, ExecutionStatus.PENDING,
                pipelineExecution);
        StageExecution stage2 = new StageExecution("test-pipeline", "test", testTime, ExecutionStatus.PENDING,
                pipelineExecution);

        // Test adding stage executions
        pipelineExecution.addStageExecution(stage1);
        pipelineExecution.addStageExecution(stage2);

        assertThat(pipelineExecution.getStageExecutions()).hasSize(2);
        assertThat(pipelineExecution.getStageExecutions()).contains(stage1, stage2);
        assertThat(stage1.getPipelineExecution()).isEqualTo(pipelineExecution);
        assertThat(stage2.getPipelineExecution()).isEqualTo(pipelineExecution);

        // Test removing stage execution
        pipelineExecution.removeStageExecution(stage1);
        assertThat(pipelineExecution.getStageExecutions()).hasSize(1);
        assertThat(pipelineExecution.getStageExecutions()).containsOnly(stage2);
        assertThat(stage1.getPipelineExecution()).isNull();

        // Test setting stage executions list
        List<StageExecution> newStages = new ArrayList<>();
        newStages.add(stage1);
        pipelineExecution.setStageExecutions(newStages);
        assertThat(pipelineExecution.getStageExecutions()).hasSize(1);
        assertThat(pipelineExecution.getStageExecutions()).containsOnly(stage1);
    }

    @Test
    void testToString() {
        pipelineExecution.setId(1L);
        pipelineExecution.setGitHash("abc123");
        pipelineExecution.setGitBranch("main");
        pipelineExecution.setGitRepo("https://github.com/test/repo.git");

        String toString = pipelineExecution.toString();

        assertThat(toString).contains("PipelineExecution{");
        assertThat(toString).contains("id=1");
        assertThat(toString).contains("pipelineName='test-pipeline'");
        assertThat(toString).contains("status=PENDING");
        assertThat(toString).contains("runNo=1");
        assertThat(toString).contains("gitHash='abc123'");
        assertThat(toString).contains("gitBranch='main'");
        assertThat(toString).contains("gitRepo='https://github.com/test/repo.git'");
    }

    @Test
    void testAllExecutionStatuses() {
        for (ExecutionStatus status : ExecutionStatus.values()) {
            pipelineExecution.setStatus(status);
            assertThat(pipelineExecution.getStatus()).isEqualTo(status);
        }
    }

    @Test
    void testNullValues() {
        PipelineExecution execution = new PipelineExecution();

        // Test that null values are handled properly
        execution.setEndTime(null);
        assertThat(execution.getEndTime()).isNull();

        execution.setGitHash(null);
        assertThat(execution.getGitHash()).isNull();

        execution.setGitBranch(null);
        assertThat(execution.getGitBranch()).isNull();

        execution.setGitRepo(null);
        assertThat(execution.getGitRepo()).isNull();
    }

    @Test
    void testGetStageExecutions_ReturnsDefensiveCopy() {
        // Given
        StageExecution stage1 = new StageExecution("test-pipeline", "build", testTime, ExecutionStatus.PENDING,
                pipelineExecution);
        StageExecution stage2 = new StageExecution("test-pipeline", "test", testTime, ExecutionStatus.PENDING,
                pipelineExecution);
        
        pipelineExecution.addStageExecution(stage1);
        pipelineExecution.addStageExecution(stage2);

        // When
        List<StageExecution> retrieved = pipelineExecution.getStageExecutions();
        
        // Then
        assertThat(retrieved).hasSize(2);
        assertThat(retrieved).isNotSameAs(pipelineExecution.getStageExecutions());
        
        // Modify the returned list
        retrieved.add(new StageExecution("test-pipeline", "deploy", testTime, ExecutionStatus.PENDING,
                pipelineExecution));
        
        // Original list should not be affected
        assertThat(pipelineExecution.getStageExecutions()).hasSize(2);
    }

    @Test
    void testSetStageExecutions_WithNull_CreatesEmptyList() {
        // When
        pipelineExecution.setStageExecutions(null);
        
        // Then
        assertThat(pipelineExecution.getStageExecutions()).isNotNull();
        assertThat(pipelineExecution.getStageExecutions()).isEmpty();
    }

    @Test
    void testSetStageExecutions_CreatesDefensiveCopy() {
        // Given
        List<StageExecution> stages = new ArrayList<>();
        StageExecution stage1 = new StageExecution("test-pipeline", "build", testTime, ExecutionStatus.PENDING,
                pipelineExecution);
        stages.add(stage1);
        
        // When
        pipelineExecution.setStageExecutions(stages);
        
        // Then
        assertThat(pipelineExecution.getStageExecutions()).hasSize(1);
        
        // Modify the original list
        stages.add(new StageExecution("test-pipeline", "test", testTime, ExecutionStatus.PENDING,
                pipelineExecution));
        
        // Internal list should not be affected
        assertThat(pipelineExecution.getStageExecutions()).hasSize(1);
    }
}
