package com.company.cicd.database.service;

import com.company.cicd.database.entity.*;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ExecutionTrackingService edge cases and error scenarios.
 */
@ExtendWith(MockitoExtension.class)
public class ExecutionTrackingServiceEdgeCaseTest {

    @Mock
    private PipelineExecutionRepository pipelineExecutionRepository;

    @Mock
    private StageExecutionRepository stageExecutionRepository;

    @Mock
    private JobExecutionRepository jobExecutionRepository;

    @InjectMocks
    private ExecutionTrackingService executionTrackingService;

    private PipelineExecution pipelineExecution;
    private StageExecution stageExecution;
    private JobExecution jobExecution;

    @BeforeEach
    void setUp() {
        pipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(), ExecutionStatus.PENDING, 1);
        pipelineExecution.setId(1L);
        pipelineExecution.setGitHash("abc123");
        pipelineExecution.setGitBranch("main");
        pipelineExecution.setGitRepo("https://github.com/test/repo.git");

        stageExecution = new StageExecution("test-pipeline", "build", LocalDateTime.now(), ExecutionStatus.PENDING,
                pipelineExecution);
        stageExecution.setId(1L);

        jobExecution = new JobExecution("job-1", "compile", "build", "test-pipeline", LocalDateTime.now(),
                ExecutionStatus.PENDING, stageExecution);
        jobExecution.setId(1L);
    }

    @Test
    void testCreatePipelineExecutionWithNullValues() {
        // Given
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName(anyString())).thenReturn(0);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        // When
        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "test-pipeline", null, null, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getGitHash()).isNull();
        assertThat(result.getGitBranch()).isNull();
        assertThat(result.getGitRepo()).isNull();
        verify(pipelineExecutionRepository).findLatestRunNoByPipelineName("test-pipeline");
        verify(pipelineExecutionRepository).save(any(PipelineExecution.class));
    }

    @Test
    void testCreatePipelineExecutionWithEmptyStrings() {
        // Given
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName(anyString())).thenReturn(0);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        // When
        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "test-pipeline", "", "", "");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getGitHash()).isEmpty();
        assertThat(result.getGitBranch()).isEmpty();
        assertThat(result.getGitRepo()).isEmpty();
    }

    @Test
    void testCreatePipelineExecutionWithFirstRun() {
        // Given
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName("new-pipeline")).thenReturn(0);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        // When
        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "new-pipeline", "abc123", "main", "https://github.com/test/repo.git");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getRunNo()).isEqualTo(1);
        verify(pipelineExecutionRepository).findLatestRunNoByPipelineName("new-pipeline");
    }

    @Test
    void testCreatePipelineExecutionWithExistingRuns() {
        // Given
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName("existing-pipeline")).thenReturn(5);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        // When
        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "existing-pipeline", "abc123", "main", "https://github.com/test/repo.git");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getRunNo()).isEqualTo(6);
        verify(pipelineExecutionRepository).findLatestRunNoByPipelineName("existing-pipeline");
    }

    @Test
    void testUpdatePipelineExecutionWithCurrentTime() {
        // Given
        when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

        // When
        PipelineExecution result = executionTrackingService.updatePipelineExecution(1L, ExecutionStatus.SUCCESS, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(result.getEndTime()).isNotNull();
        verify(pipelineExecutionRepository).findById(1L);
        verify(pipelineExecutionRepository).save(pipelineExecution);
    }

    @Test
    void testFindPipelineExecutionByIdNotFound() {
        // Given
        when(pipelineExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When
        Optional<PipelineExecution> result = executionTrackingService.findPipelineExecutionById(999L);

        // Then
        assertThat(result).isEmpty();
        verify(pipelineExecutionRepository).findById(999L);
    }

    @Test
    void testFindPipelineExecutionByPipelineNameAndRunNoNotFound() {
        // Given
        when(pipelineExecutionRepository.findByPipelineNameAndRunNo("non-existent", 1)).thenReturn(Optional.empty());

        // When
        Optional<PipelineExecution> result = executionTrackingService
                .findPipelineExecutionByPipelineNameAndRunNo("non-existent", 1);

        // Then
        assertThat(result).isEmpty();
        verify(pipelineExecutionRepository).findByPipelineNameAndRunNo("non-existent", 1);
    }

    @Test
    void testCreateStageExecutionWithNullPipelineExecution() {
        // Given
        when(pipelineExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.createStageExecution(999L, "build"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testUpdateStageExecutionWithCurrentTime() {
        // Given
        when(stageExecutionRepository.findById(1L)).thenReturn(Optional.of(stageExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenReturn(stageExecution);

        // When
        StageExecution result = executionTrackingService.updateStageExecution(1L, ExecutionStatus.SUCCESS, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(result.getEndTime()).isNotNull();
        verify(stageExecutionRepository).findById(1L);
        verify(stageExecutionRepository).save(stageExecution);
    }

    @Test
    void testFindStageExecutionByIdNotFound() {
        // Given
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When
        Optional<StageExecution> result = executionTrackingService.findStageExecutionById(999L);

        // Then
        assertThat(result).isEmpty();
        verify(stageExecutionRepository).findById(999L);
    }

    @Test
    void testFindStageExecutionByPipelineAndStageNotFound() {
        // Given
        when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "non-existent"))
                .thenReturn(Optional.empty());

        // When
        Optional<StageExecution> result = executionTrackingService.findStageExecutionByPipelineAndStage(1L,
                "non-existent");

        // Then
        assertThat(result).isEmpty();
        verify(pipelineExecutionRepository).findById(1L);
        verify(stageExecutionRepository).findByPipelineExecutionAndStageName(pipelineExecution, "non-existent");
    }

    @Test
    void testCreateJobExecutionWithNullStageExecution() {
        // Given
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.createJobExecution(999L, "job-1", "compile"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testUpdateJobExecutionWithCurrentTime() {
        // Given
        when(jobExecutionRepository.findById(1L)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // When
        JobExecution result = executionTrackingService.updateJobExecution(1L, ExecutionStatus.SUCCESS, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(result.getEndTime()).isNotNull();
        verify(jobExecutionRepository).findById(1L);
        verify(jobExecutionRepository).save(jobExecution);
    }

    @Test
    void testFindJobExecutionByIdNotFound() {
        // Given
        when(jobExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When
        Optional<JobExecution> result = executionTrackingService.findJobExecutionById(999L);

        // Then
        assertThat(result).isEmpty();
        verify(jobExecutionRepository).findById(999L);
    }

    @Test
    void testFindJobExecutionByStageAndJobNotFound() {
        // Given
        when(stageExecutionRepository.findById(1L)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "non-existent"))
                .thenReturn(Optional.empty());

        // When
        Optional<JobExecution> result = executionTrackingService.findJobExecutionByStageAndJob(1L, "non-existent");

        // Then
        assertThat(result).isEmpty();
        verify(stageExecutionRepository).findById(1L);
        verify(jobExecutionRepository).findByStageExecutionAndJobName(stageExecution, "non-existent");
    }

    @Test
    void testFindJobExecutionByJobIdNotFound() {
        // Given
        when(jobExecutionRepository.findByJobId("non-existent")).thenReturn(Optional.empty());

        // When
        Optional<JobExecution> result = executionTrackingService.findJobExecutionByJobId("non-existent");

        // Then
        assertThat(result).isEmpty();
        verify(jobExecutionRepository).findByJobId("non-existent");
    }

    @Test
    void testGetPipelineExecutionsEmpty() {
        // Given
        when(pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc("empty-pipeline"))
                .thenReturn(Collections.emptyList());

        // When
        List<PipelineExecution> result = executionTrackingService.getPipelineExecutions("empty-pipeline");

        // Then
        assertThat(result).isEmpty();
        verify(pipelineExecutionRepository).findByPipelineNameOrderByRunNoDesc("empty-pipeline");
    }

    @Test
    void testGetStageExecutionsWithNullPipelineExecution() {
        // Given
        when(pipelineExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.getStageExecutions(999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testGetStageExecutionsEmpty() {
        // Given
        when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                .thenReturn(Collections.emptyList());

        // When
        List<StageExecution> result = executionTrackingService.getStageExecutions(1L);

        // Then
        assertThat(result).isEmpty();
        verify(pipelineExecutionRepository).findById(1L);
        verify(stageExecutionRepository).findByPipelineExecutionOrderByStartTime(pipelineExecution);
    }

    @Test
    void testGetJobExecutionsWithNullStageExecution() {
        // Given
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.getJobExecutions(999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testGetJobExecutionsEmpty() {
        // Given
        when(stageExecutionRepository.findById(1L)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                .thenReturn(Collections.emptyList());

        // When
        List<JobExecution> result = executionTrackingService.getJobExecutions(1L);

        // Then
        assertThat(result).isEmpty();
        verify(stageExecutionRepository).findById(1L);
        verify(jobExecutionRepository).findByStageExecutionOrderByStartTime(stageExecution);
    }

    @Test
    void testGetRunningPipelineExecutionsEmpty() {
        // Given
        when(pipelineExecutionRepository.findRunningExecutions()).thenReturn(Collections.emptyList());

        // When
        List<PipelineExecution> result = executionTrackingService.getRunningPipelineExecutions();

        // Then
        assertThat(result).isEmpty();
        verify(pipelineExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningStageExecutionsEmpty() {
        // Given
        when(stageExecutionRepository.findRunningExecutions()).thenReturn(Collections.emptyList());

        // When
        List<StageExecution> result = executionTrackingService.getRunningStageExecutions();

        // Then
        assertThat(result).isEmpty();
        verify(stageExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningJobExecutionsEmpty() {
        // Given
        when(jobExecutionRepository.findRunningExecutions()).thenReturn(Collections.emptyList());

        // When
        List<JobExecution> result = executionTrackingService.getRunningJobExecutions();

        // Then
        assertThat(result).isEmpty();
        verify(jobExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningPipelineExecutionsMultiple() {
        // Given
        PipelineExecution running1 = new PipelineExecution("pipeline1", LocalDateTime.now(), ExecutionStatus.RUNNING,
                1);
        PipelineExecution running2 = new PipelineExecution("pipeline2", LocalDateTime.now(), ExecutionStatus.RUNNING,
                1);
        List<PipelineExecution> runningExecutions = Arrays.asList(running1, running2);

        when(pipelineExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        // When
        List<PipelineExecution> result = executionTrackingService.getRunningPipelineExecutions();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).contains(running1, running2);
        verify(pipelineExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningStageExecutionsMultiple() {
        // Given
        StageExecution running1 = new StageExecution("pipeline1", "build", LocalDateTime.now(), ExecutionStatus.RUNNING,
                pipelineExecution);
        StageExecution running2 = new StageExecution("pipeline2", "test", LocalDateTime.now(), ExecutionStatus.RUNNING,
                pipelineExecution);
        List<StageExecution> runningExecutions = Arrays.asList(running1, running2);

        when(stageExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        // When
        List<StageExecution> result = executionTrackingService.getRunningStageExecutions();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).contains(running1, running2);
        verify(stageExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningJobExecutionsMultiple() {
        // Given
        JobExecution running1 = new JobExecution("job-1", "compile", "build", "pipeline1", LocalDateTime.now(),
                ExecutionStatus.RUNNING, stageExecution);
        JobExecution running2 = new JobExecution("job-2", "test", "test", "pipeline2", LocalDateTime.now(),
                ExecutionStatus.RUNNING, stageExecution);
        List<JobExecution> runningExecutions = Arrays.asList(running1, running2);

        when(jobExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        // When
        List<JobExecution> result = executionTrackingService.getRunningJobExecutions();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).contains(running1, running2);
        verify(jobExecutionRepository).findRunningExecutions();
    }

    @Test
    void testAllExecutionStatuses() {
        // Test that all execution statuses work correctly
        for (ExecutionStatus status : ExecutionStatus.values()) {
            when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
            when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

            PipelineExecution result = executionTrackingService.updatePipelineExecution(1L, status,
                    LocalDateTime.now());

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(status);
        }
    }
}
