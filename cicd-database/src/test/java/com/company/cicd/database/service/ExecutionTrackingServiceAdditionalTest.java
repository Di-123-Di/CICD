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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Additional unit tests for ExecutionTrackingService to increase code coverage.
 * These tests focus on methods not covered by the existing integration tests.
 */
@ExtendWith(MockitoExtension.class)
public class ExecutionTrackingServiceAdditionalTest {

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

    // Pipeline Execution Tests

    @Test
    void testUpdatePipelineExecution() {
        // Given
        Long pipelineId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;
        LocalDateTime endTime = LocalDateTime.now();

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

        // When
        PipelineExecution result = executionTrackingService.updatePipelineExecution(pipelineId, newStatus, endTime);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isEqualTo(endTime);
        verify(pipelineExecutionRepository).findById(pipelineId);
        verify(pipelineExecutionRepository).save(pipelineExecution);
    }

    @Test
    void testUpdatePipelineExecutionWithNullEndTime() {
        // Given
        Long pipelineId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

        // When
        PipelineExecution result = executionTrackingService.updatePipelineExecution(pipelineId, newStatus, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isNotNull(); // Should be set to current time
        verify(pipelineExecutionRepository).findById(pipelineId);
        verify(pipelineExecutionRepository).save(pipelineExecution);
    }

    @Test
    void testUpdatePipelineExecutionNotFound() {
        // Given
        Long pipelineId = 999L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.updatePipelineExecution(pipelineId, newStatus, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testFindPipelineExecutionByPipelineNameAndRunNo() {
        // Given
        String pipelineName = "test-pipeline";
        Integer runNo = 1;

        when(pipelineExecutionRepository.findByPipelineNameAndRunNo(pipelineName, runNo))
                .thenReturn(Optional.of(pipelineExecution));

        // When
        Optional<PipelineExecution> result = executionTrackingService
                .findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNo);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(pipelineExecution);
        verify(pipelineExecutionRepository).findByPipelineNameAndRunNo(pipelineName, runNo);
    }

    // Stage Execution Tests

    @Test
    void testCreateStageExecution() {
        // Given
        Long pipelineId = 1L;
        String stageName = "test-stage";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(invocation -> {
            StageExecution stage = invocation.getArgument(0);
            stage.setId(1L);
            return stage;
        });

        // When
        StageExecution result = executionTrackingService.createStageExecution(pipelineId, stageName);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(result.getStageName()).isEqualTo(stageName);
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        verify(pipelineExecutionRepository).findById(pipelineId);
        verify(stageExecutionRepository).save(any(StageExecution.class));
    }

    @Test
    void testCreateStageExecutionPipelineNotFound() {
        // Given
        Long pipelineId = 999L;
        String stageName = "test-stage";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.createStageExecution(pipelineId, stageName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testUpdateStageExecution() {
        // Given
        Long stageId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;
        LocalDateTime endTime = LocalDateTime.now();

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenReturn(stageExecution);

        // When
        StageExecution result = executionTrackingService.updateStageExecution(stageId, newStatus, endTime);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isEqualTo(endTime);
        verify(stageExecutionRepository).findById(stageId);
        verify(stageExecutionRepository).save(stageExecution);
    }

    @Test
    void testUpdateStageExecutionWithNullEndTime() {
        // Given
        Long stageId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenReturn(stageExecution);

        // When
        StageExecution result = executionTrackingService.updateStageExecution(stageId, newStatus, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isNotNull(); // Should be set to current time
        verify(stageExecutionRepository).findById(stageId);
        verify(stageExecutionRepository).save(stageExecution);
    }

    @Test
    void testUpdateStageExecutionNotFound() {
        // Given
        Long stageId = 999L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.updateStageExecution(stageId, newStatus, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testFindStageExecutionById() {
        // Given
        Long stageId = 1L;

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));

        // When
        Optional<StageExecution> result = executionTrackingService.findStageExecutionById(stageId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(stageExecution);
        verify(stageExecutionRepository).findById(stageId);
    }

    @Test
    void testFindStageExecutionByPipelineAndStage() {
        // Given
        Long pipelineId = 1L;
        String stageName = "build";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, stageName))
                .thenReturn(Optional.of(stageExecution));

        // When
        Optional<StageExecution> result = executionTrackingService.findStageExecutionByPipelineAndStage(pipelineId,
                stageName);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(stageExecution);
        verify(pipelineExecutionRepository).findById(pipelineId);
        verify(stageExecutionRepository).findByPipelineExecutionAndStageName(pipelineExecution, stageName);
    }

    @Test
    void testFindStageExecutionByPipelineAndStagePipelineNotFound() {
        // Given
        Long pipelineId = 999L;
        String stageName = "build";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.findStageExecutionByPipelineAndStage(pipelineId, stageName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    // Job Execution Tests

    @Test
    void testCreateJobExecution() {
        // Given
        Long stageId = 1L;
        String jobId = "job-123";
        String jobName = "test-job";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenAnswer(invocation -> {
            JobExecution job = invocation.getArgument(0);
            job.setId(1L);
            return job;
        });

        // When
        JobExecution result = executionTrackingService.createJobExecution(stageId, jobId, jobName);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getJobId()).isEqualTo(jobId);
        assertThat(result.getJobName()).isEqualTo(jobName);
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.PENDING);
        verify(stageExecutionRepository).findById(stageId);
        verify(jobExecutionRepository).save(any(JobExecution.class));
    }

    @Test
    void testCreateJobExecutionStageNotFound() {
        // Given
        Long stageId = 999L;
        String jobId = "job-123";
        String jobName = "test-job";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.createJobExecution(stageId, jobId, jobName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testUpdateJobExecution() {
        // Given
        Long jobId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;
        LocalDateTime endTime = LocalDateTime.now();

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // When
        JobExecution result = executionTrackingService.updateJobExecution(jobId, newStatus, endTime);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isEqualTo(endTime);
        verify(jobExecutionRepository).findById(jobId);
        verify(jobExecutionRepository).save(jobExecution);
    }

    @Test
    void testUpdateJobExecutionWithNullEndTime() {
        // Given
        Long jobId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        // When
        JobExecution result = executionTrackingService.updateJobExecution(jobId, newStatus, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isNotNull(); // Should be set to current time
        verify(jobExecutionRepository).findById(jobId);
        verify(jobExecutionRepository).save(jobExecution);
    }

    @Test
    void testUpdateJobExecutionNotFound() {
        // Given
        Long jobId = 999L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.updateJobExecution(jobId, newStatus, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Job execution not found with ID: 999");
    }

    @Test
    void testFindJobExecutionById() {
        // Given
        Long jobId = 1L;

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.of(jobExecution));

        // When
        Optional<JobExecution> result = executionTrackingService.findJobExecutionById(jobId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(jobExecution);
        verify(jobExecutionRepository).findById(jobId);
    }

    @Test
    void testFindJobExecutionByStageAndJob() {
        // Given
        Long stageId = 1L;
        String jobName = "compile";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, jobName))
                .thenReturn(Optional.of(jobExecution));

        // When
        Optional<JobExecution> result = executionTrackingService.findJobExecutionByStageAndJob(stageId, jobName);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(jobExecution);
        verify(stageExecutionRepository).findById(stageId);
        verify(jobExecutionRepository).findByStageExecutionAndJobName(stageExecution, jobName);
    }

    @Test
    void testFindJobExecutionByStageAndJobStageNotFound() {
        // Given
        Long stageId = 999L;
        String jobName = "compile";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.findJobExecutionByStageAndJob(stageId, jobName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testFindJobExecutionByJobId() {
        // Given
        String jobId = "job-123";

        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));

        // When
        Optional<JobExecution> result = executionTrackingService.findJobExecutionByJobId(jobId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(jobExecution);
        verify(jobExecutionRepository).findByJobId(jobId);
    }

    // Query Operations Tests

    @Test
    void testGetStageExecutions() {
        // Given
        Long pipelineId = 1L;
        List<StageExecution> stageExecutions = Arrays.asList(stageExecution);

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                .thenReturn(stageExecutions);

        // When
        List<StageExecution> result = executionTrackingService.getStageExecutions(pipelineId);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(stageExecution);
        verify(pipelineExecutionRepository).findById(pipelineId);
        verify(stageExecutionRepository).findByPipelineExecutionOrderByStartTime(pipelineExecution);
    }

    @Test
    void testGetStageExecutionsPipelineNotFound() {
        // Given
        Long pipelineId = 999L;

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.getStageExecutions(pipelineId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testGetJobExecutions() {
        // Given
        Long stageId = 1L;
        List<JobExecution> jobExecutions = Arrays.asList(jobExecution);

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                .thenReturn(jobExecutions);

        // When
        List<JobExecution> result = executionTrackingService.getJobExecutions(stageId);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(jobExecution);
        verify(stageExecutionRepository).findById(stageId);
        verify(jobExecutionRepository).findByStageExecutionOrderByStartTime(stageExecution);
    }

    @Test
    void testGetJobExecutionsStageNotFound() {
        // Given
        Long stageId = 999L;

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> executionTrackingService.getJobExecutions(stageId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testGetRunningPipelineExecutions() {
        // Given
        List<PipelineExecution> runningExecutions = Arrays.asList(pipelineExecution);

        when(pipelineExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        // When
        List<PipelineExecution> result = executionTrackingService.getRunningPipelineExecutions();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(pipelineExecution);
        verify(pipelineExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningStageExecutions() {
        // Given
        List<StageExecution> runningExecutions = Arrays.asList(stageExecution);

        when(stageExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        // When
        List<StageExecution> result = executionTrackingService.getRunningStageExecutions();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(stageExecution);
        verify(stageExecutionRepository).findRunningExecutions();
    }

    @Test
    void testGetRunningJobExecutions() {
        // Given
        List<JobExecution> runningExecutions = Arrays.asList(jobExecution);

        when(jobExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        // When
        List<JobExecution> result = executionTrackingService.getRunningJobExecutions();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(jobExecution);
        verify(jobExecutionRepository).findRunningExecutions();
    }
}
