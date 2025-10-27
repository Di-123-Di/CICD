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
 * Comprehensive unit tests for ExecutionTrackingService.
 * This test class combines tests from ExecutionTrackingServiceAdditionalTest and ExecutionTrackingServiceEdgeCaseTest
 * to improve maintainability and reduce duplication.
 */
@ExtendWith(MockitoExtension.class)
public class ExecutionTrackingServiceTest {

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

    // ==================== Pipeline Execution Tests ====================

    @Test
    void testCreatePipelineExecutionWithNullValues() {
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName(anyString())).thenReturn(0);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "test-pipeline", null, null, null);

        assertThat(result).isNotNull();
        assertThat(result.getGitHash()).isNull();
        assertThat(result.getGitBranch()).isNull();
        assertThat(result.getGitRepo()).isNull();
    }

    @Test
    void testCreatePipelineExecutionWithEmptyStrings() {
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName(anyString())).thenReturn(0);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "test-pipeline", "", "", "");

        assertThat(result).isNotNull();
        assertThat(result.getGitHash()).isEmpty();
        assertThat(result.getGitBranch()).isEmpty();
        assertThat(result.getGitRepo()).isEmpty();
    }

    @Test
    void testCreatePipelineExecutionWithFirstRun() {
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName("new-pipeline")).thenReturn(0);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "new-pipeline", "abc123", "main", "https://github.com/test/repo.git");

        assertThat(result).isNotNull();
        assertThat(result.getRunNo()).isEqualTo(1);
    }

    @Test
    void testCreatePipelineExecutionWithExistingRuns() {
        when(pipelineExecutionRepository.findLatestRunNoByPipelineName("existing-pipeline")).thenReturn(5);
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenAnswer(invocation -> {
            PipelineExecution execution = invocation.getArgument(0);
            execution.setId(1L);
            return execution;
        });

        PipelineExecution result = executionTrackingService.createPipelineExecution(
                "existing-pipeline", "abc123", "main", "https://github.com/test/repo.git");

        assertThat(result).isNotNull();
        assertThat(result.getRunNo()).isEqualTo(6);
    }

    @Test
    void testUpdatePipelineExecution() {
        Long pipelineId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;
        LocalDateTime endTime = LocalDateTime.now();

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

        PipelineExecution result = executionTrackingService.updatePipelineExecution(pipelineId, newStatus, endTime);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isEqualTo(endTime);
    }

    @Test
    void testUpdatePipelineExecutionWithNullEndTime() {
        Long pipelineId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

        PipelineExecution result = executionTrackingService.updatePipelineExecution(pipelineId, newStatus, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isNotNull();
    }

    @Test
    void testUpdatePipelineExecutionNotFound() {
        Long pipelineId = 999L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.updatePipelineExecution(pipelineId, newStatus, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testFindPipelineExecutionByIdNotFound() {
        when(pipelineExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        Optional<PipelineExecution> result = executionTrackingService.findPipelineExecutionById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void testFindPipelineExecutionByPipelineNameAndRunNo() {
        String pipelineName = "test-pipeline";
        Integer runNo = 1;

        when(pipelineExecutionRepository.findByPipelineNameAndRunNo(pipelineName, runNo))
                .thenReturn(Optional.of(pipelineExecution));

        Optional<PipelineExecution> result = executionTrackingService
                .findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNo);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(pipelineExecution);
    }

    @Test
    void testFindPipelineExecutionByPipelineNameAndRunNoNotFound() {
        when(pipelineExecutionRepository.findByPipelineNameAndRunNo("non-existent", 1)).thenReturn(Optional.empty());

        Optional<PipelineExecution> result = executionTrackingService
                .findPipelineExecutionByPipelineNameAndRunNo("non-existent", 1);

        assertThat(result).isEmpty();
    }

    @Test
    void testGetPipelineExecutionsEmpty() {
        when(pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc("empty-pipeline"))
                .thenReturn(Collections.emptyList());

        List<PipelineExecution> result = executionTrackingService.getPipelineExecutions("empty-pipeline");

        assertThat(result).isEmpty();
    }

    @Test
    void testGetRunningPipelineExecutions() {
        List<PipelineExecution> runningExecutions = Arrays.asList(pipelineExecution);
        when(pipelineExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        List<PipelineExecution> result = executionTrackingService.getRunningPipelineExecutions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(pipelineExecution);
    }

    @Test
    void testGetRunningPipelineExecutionsEmpty() {
        when(pipelineExecutionRepository.findRunningExecutions()).thenReturn(Collections.emptyList());

        List<PipelineExecution> result = executionTrackingService.getRunningPipelineExecutions();

        assertThat(result).isEmpty();
    }

    @Test
    void testGetRunningPipelineExecutionsMultiple() {
        PipelineExecution running1 = new PipelineExecution("pipeline1", LocalDateTime.now(), ExecutionStatus.RUNNING, 1);
        PipelineExecution running2 = new PipelineExecution("pipeline2", LocalDateTime.now(), ExecutionStatus.RUNNING, 1);
        List<PipelineExecution> runningExecutions = Arrays.asList(running1, running2);
        when(pipelineExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        List<PipelineExecution> result = executionTrackingService.getRunningPipelineExecutions();

        assertThat(result).hasSize(2);
        assertThat(result).contains(running1, running2);
    }

    @Test
    void testAllExecutionStatuses() {
        for (ExecutionStatus status : ExecutionStatus.values()) {
            when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
            when(pipelineExecutionRepository.save(any(PipelineExecution.class))).thenReturn(pipelineExecution);

            PipelineExecution result = executionTrackingService.updatePipelineExecution(1L, status, LocalDateTime.now());

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(status);
        }
    }

    // ==================== Stage Execution Tests ====================

    @Test
    void testCreateStageExecution() {
        Long pipelineId = 1L;
        String stageName = "test-stage";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(invocation -> {
            StageExecution stage = invocation.getArgument(0);
            stage.setId(1L);
            return stage;
        });

        StageExecution result = executionTrackingService.createStageExecution(pipelineId, stageName);

        assertThat(result).isNotNull();
        assertThat(result.getPipelineName()).isEqualTo("test-pipeline");
        assertThat(result.getStageName()).isEqualTo(stageName);
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.PENDING);
    }

    @Test
    void testCreateStageExecutionPipelineNotFound() {
        Long pipelineId = 999L;
        String stageName = "test-stage";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.createStageExecution(pipelineId, stageName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testUpdateStageExecution() {
        Long stageId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;
        LocalDateTime endTime = LocalDateTime.now();

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenReturn(stageExecution);

        StageExecution result = executionTrackingService.updateStageExecution(stageId, newStatus, endTime);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isEqualTo(endTime);
    }

    @Test
    void testUpdateStageExecutionWithNullEndTime() {
        Long stageId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenReturn(stageExecution);

        StageExecution result = executionTrackingService.updateStageExecution(stageId, newStatus, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isNotNull();
    }

    @Test
    void testUpdateStageExecutionNotFound() {
        Long stageId = 999L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.updateStageExecution(stageId, newStatus, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testFindStageExecutionById() {
        Long stageId = 1L;
        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));

        Optional<StageExecution> result = executionTrackingService.findStageExecutionById(stageId);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(stageExecution);
    }

    @Test
    void testFindStageExecutionByIdNotFound() {
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        Optional<StageExecution> result = executionTrackingService.findStageExecutionById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void testFindStageExecutionByPipelineAndStage() {
        Long pipelineId = 1L;
        String stageName = "build";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, stageName))
                .thenReturn(Optional.of(stageExecution));

        Optional<StageExecution> result = executionTrackingService.findStageExecutionByPipelineAndStage(pipelineId, stageName);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(stageExecution);
    }

    @Test
    void testFindStageExecutionByPipelineAndStagePipelineNotFound() {
        Long pipelineId = 999L;
        String stageName = "build";

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.findStageExecutionByPipelineAndStage(pipelineId, stageName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testFindStageExecutionByPipelineAndStageNotFound() {
        when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "non-existent"))
                .thenReturn(Optional.empty());

        Optional<StageExecution> result = executionTrackingService.findStageExecutionByPipelineAndStage(1L, "non-existent");

        assertThat(result).isEmpty();
    }

    @Test
    void testGetStageExecutions() {
        Long pipelineId = 1L;
        List<StageExecution> stageExecutions = Arrays.asList(stageExecution);

        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                .thenReturn(stageExecutions);

        List<StageExecution> result = executionTrackingService.getStageExecutions(pipelineId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(stageExecution);
    }

    @Test
    void testGetStageExecutionsPipelineNotFound() {
        Long pipelineId = 999L;
        when(pipelineExecutionRepository.findById(pipelineId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.getStageExecutions(pipelineId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Pipeline execution not found with ID: 999");
    }

    @Test
    void testGetStageExecutionsEmpty() {
        when(pipelineExecutionRepository.findById(1L)).thenReturn(Optional.of(pipelineExecution));
        when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                .thenReturn(Collections.emptyList());

        List<StageExecution> result = executionTrackingService.getStageExecutions(1L);

        assertThat(result).isEmpty();
    }

    @Test
    void testGetRunningStageExecutions() {
        List<StageExecution> runningExecutions = Arrays.asList(stageExecution);
        when(stageExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        List<StageExecution> result = executionTrackingService.getRunningStageExecutions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(stageExecution);
    }

    @Test
    void testGetRunningStageExecutionsEmpty() {
        when(stageExecutionRepository.findRunningExecutions()).thenReturn(Collections.emptyList());

        List<StageExecution> result = executionTrackingService.getRunningStageExecutions();

        assertThat(result).isEmpty();
    }

    @Test
    void testGetRunningStageExecutionsMultiple() {
        StageExecution running1 = new StageExecution("pipeline1", "build", LocalDateTime.now(), ExecutionStatus.RUNNING, pipelineExecution);
        StageExecution running2 = new StageExecution("pipeline2", "test", LocalDateTime.now(), ExecutionStatus.RUNNING, pipelineExecution);
        List<StageExecution> runningExecutions = Arrays.asList(running1, running2);

        when(stageExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        List<StageExecution> result = executionTrackingService.getRunningStageExecutions();

        assertThat(result).hasSize(2);
        assertThat(result).contains(running1, running2);
    }

    // ==================== Job Execution Tests ====================

    @Test
    void testCreateJobExecution() {
        Long stageId = 1L;
        String jobId = "job-123";
        String jobName = "test-job";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenAnswer(invocation -> {
            JobExecution job = invocation.getArgument(0);
            job.setId(1L);
            return job;
        });

        JobExecution result = executionTrackingService.createJobExecution(stageId, jobId, jobName);

        assertThat(result).isNotNull();
        assertThat(result.getJobId()).isEqualTo(jobId);
        assertThat(result.getJobName()).isEqualTo(jobName);
        assertThat(result.getStatus()).isEqualTo(ExecutionStatus.PENDING);
    }

    @Test
    void testCreateJobExecutionStageNotFound() {
        Long stageId = 999L;
        String jobId = "job-123";
        String jobName = "test-job";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.createJobExecution(stageId, jobId, jobName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testUpdateJobExecution() {
        Long jobId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;
        LocalDateTime endTime = LocalDateTime.now();

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        JobExecution result = executionTrackingService.updateJobExecution(jobId, newStatus, endTime);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isEqualTo(endTime);
    }

    @Test
    void testUpdateJobExecutionWithNullEndTime() {
        Long jobId = 1L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.of(jobExecution));
        when(jobExecutionRepository.save(any(JobExecution.class))).thenReturn(jobExecution);

        JobExecution result = executionTrackingService.updateJobExecution(jobId, newStatus, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(newStatus);
        assertThat(result.getEndTime()).isNotNull();
    }

    @Test
    void testUpdateJobExecutionNotFound() {
        Long jobId = 999L;
        ExecutionStatus newStatus = ExecutionStatus.SUCCESS;

        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.updateJobExecution(jobId, newStatus, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Job execution not found with ID: 999");
    }

    @Test
    void testFindJobExecutionById() {
        Long jobId = 1L;
        when(jobExecutionRepository.findById(jobId)).thenReturn(Optional.of(jobExecution));

        Optional<JobExecution> result = executionTrackingService.findJobExecutionById(jobId);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(jobExecution);
    }

    @Test
    void testFindJobExecutionByIdNotFound() {
        when(jobExecutionRepository.findById(999L)).thenReturn(Optional.empty());

        Optional<JobExecution> result = executionTrackingService.findJobExecutionById(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void testFindJobExecutionByStageAndJob() {
        Long stageId = 1L;
        String jobName = "compile";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, jobName))
                .thenReturn(Optional.of(jobExecution));

        Optional<JobExecution> result = executionTrackingService.findJobExecutionByStageAndJob(stageId, jobName);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(jobExecution);
    }

    @Test
    void testFindJobExecutionByStageAndJobStageNotFound() {
        Long stageId = 999L;
        String jobName = "compile";

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.findJobExecutionByStageAndJob(stageId, jobName))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testFindJobExecutionByStageAndJobNotFound() {
        when(stageExecutionRepository.findById(1L)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "non-existent"))
                .thenReturn(Optional.empty());

        Optional<JobExecution> result = executionTrackingService.findJobExecutionByStageAndJob(1L, "non-existent");

        assertThat(result).isEmpty();
    }

    @Test
    void testFindJobExecutionByJobId() {
        String jobId = "job-123";
        when(jobExecutionRepository.findByJobId(jobId)).thenReturn(Optional.of(jobExecution));

        Optional<JobExecution> result = executionTrackingService.findJobExecutionByJobId(jobId);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(jobExecution);
    }

    @Test
    void testFindJobExecutionByJobIdNotFound() {
        when(jobExecutionRepository.findByJobId("non-existent")).thenReturn(Optional.empty());

        Optional<JobExecution> result = executionTrackingService.findJobExecutionByJobId("non-existent");

        assertThat(result).isEmpty();
    }

    @Test
    void testGetJobExecutions() {
        Long stageId = 1L;
        List<JobExecution> jobExecutions = Arrays.asList(jobExecution);

        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                .thenReturn(jobExecutions);

        List<JobExecution> result = executionTrackingService.getJobExecutions(stageId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(jobExecution);
    }

    @Test
    void testGetJobExecutionsStageNotFound() {
        Long stageId = 999L;
        when(stageExecutionRepository.findById(stageId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> executionTrackingService.getJobExecutions(stageId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stage execution not found with ID: 999");
    }

    @Test
    void testGetJobExecutionsEmpty() {
        when(stageExecutionRepository.findById(1L)).thenReturn(Optional.of(stageExecution));
        when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                .thenReturn(Collections.emptyList());

        List<JobExecution> result = executionTrackingService.getJobExecutions(1L);

        assertThat(result).isEmpty();
    }

    @Test
    void testGetRunningJobExecutions() {
        List<JobExecution> runningExecutions = Arrays.asList(jobExecution);
        when(jobExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        List<JobExecution> result = executionTrackingService.getRunningJobExecutions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(jobExecution);
    }

    @Test
    void testGetRunningJobExecutionsEmpty() {
        when(jobExecutionRepository.findRunningExecutions()).thenReturn(Collections.emptyList());

        List<JobExecution> result = executionTrackingService.getRunningJobExecutions();

        assertThat(result).isEmpty();
    }

    @Test
    void testGetRunningJobExecutionsMultiple() {
        JobExecution running1 = new JobExecution("job-1", "compile", "build", "pipeline1", LocalDateTime.now(), ExecutionStatus.RUNNING, stageExecution);
        JobExecution running2 = new JobExecution("job-2", "test", "test", "pipeline2", LocalDateTime.now(), ExecutionStatus.RUNNING, stageExecution);
        List<JobExecution> runningExecutions = Arrays.asList(running1, running2);

        when(jobExecutionRepository.findRunningExecutions()).thenReturn(runningExecutions);

        List<JobExecution> result = executionTrackingService.getRunningJobExecutions();

        assertThat(result).hasSize(2);
        assertThat(result).contains(running1, running2);
    }
}

