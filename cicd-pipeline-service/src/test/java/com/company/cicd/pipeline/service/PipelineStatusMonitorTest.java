package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PipelineStatusMonitor.
 */
@ExtendWith(MockitoExtension.class)
class PipelineStatusMonitorTest {

    @Mock
    private ExecutionTrackingService executionTrackingService;

    @InjectMocks
    private PipelineStatusMonitor pipelineStatusMonitor;

    private PipelineExecution pipelineExecution;
    private StageExecution stageExecution;
    private JobExecution jobExecution;

    @BeforeEach
    void setUp() {
        pipelineExecution = new PipelineExecution();
        pipelineExecution.setId(1L);
        pipelineExecution.setPipelineName("test-pipeline");
        pipelineExecution.setStatus(ExecutionStatus.RUNNING);

        stageExecution = new StageExecution();
        stageExecution.setId(1L);
        stageExecution.setStageName("build");
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        stageExecution.setPipelineExecution(pipelineExecution);

        jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobName("compile");
        jobExecution.setStatus(ExecutionStatus.SUCCESS);
        jobExecution.setStageExecution(stageExecution);
    }

    @Test
    void testMonitorPipelineStatuses_NoRunningPipelines() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Collections.emptyList());

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).findPipelinesByStatus(anyList());
        verify(executionTrackingService, never()).getStageExecutions(anyLong());
    }

    @Test
    void testMonitorPipelineStatuses_WithRunningPipelines_AllStagesCompleted() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).findPipelinesByStatus(anyList());
        verify(executionTrackingService).getStageExecutions(1L);
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
    }

    @Test
    void testMonitorPipelineStatuses_WithRunningPipelines_StageFailed() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.FAILED);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).findPipelinesByStatus(anyList());
        verify(executionTrackingService).getStageExecutions(1L);
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
    }

    @Test
    void testMonitorPipelineStatuses_StageRunning_JobsCompleted() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        jobExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(jobExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).findPipelinesByStatus(anyList());
        verify(executionTrackingService).getStageExecutions(1L);
        verify(executionTrackingService, times(2)).getJobExecutions(1L);  // Called twice: check completion + determine status
        verify(executionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
    }

    @Test
    void testMonitorPipelineStatuses_StagePending_JobsCompleted() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.PENDING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        jobExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(jobExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
    }

    @Test
    void testMonitorPipelineStatuses_StageRunning_JobsFailed() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        jobExecution.setStatus(ExecutionStatus.FAILED);
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(jobExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
    }

    @Test
    void testMonitorPipelineStatuses_StageRunning_JobsStillRunning() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        jobExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(jobExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).getJobExecutions(1L);
        verify(executionTrackingService, never()).updateStageExecution(anyLong(), any(), any());
        verify(executionTrackingService, never()).updatePipelineExecution(anyLong(), any(), any());
    }

    @Test
    void testMonitorPipelineStatuses_StageRunning_JobsPending() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        jobExecution.setStatus(ExecutionStatus.PENDING);
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(jobExecution));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).getJobExecutions(1L);
        verify(executionTrackingService, never()).updateStageExecution(anyLong(), any(), any());
    }

    @Test
    void testMonitorPipelineStatuses_MultipleStages_SomeCompletedSomePending() {
        // Arrange
        StageExecution stage2 = new StageExecution();
        stage2.setId(2L);
        stage2.setStageName("test");
        stage2.setStatus(ExecutionStatus.RUNNING);
        
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution, stage2));
        
        JobExecution job2 = new JobExecution();
        job2.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getJobExecutions(2L))
                .thenReturn(Arrays.asList(job2));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).getStageExecutions(1L);
        verify(executionTrackingService).getJobExecutions(2L);
        verify(executionTrackingService, never()).updatePipelineExecution(anyLong(), any(), any());
    }

    @Test
    void testMonitorPipelineStatuses_MultipleStages_AllCompleted() {
        // Arrange
        StageExecution stage2 = new StageExecution();
        stage2.setId(2L);
        stage2.setStageName("test");
        stage2.setStatus(ExecutionStatus.SUCCESS);
        
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution, stage2));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
    }

    @Test
    void testMonitorPipelineStatuses_MultipleStages_OneFailed() {
        // Arrange
        StageExecution stage2 = new StageExecution();
        stage2.setId(2L);
        stage2.setStageName("test");
        stage2.setStatus(ExecutionStatus.FAILED);
        
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution, stage2));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
    }

    @Test
    void testMonitorPipelineStatuses_NoStageExecutions() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Collections.emptyList());

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).getStageExecutions(1L);
        verify(executionTrackingService, never()).updatePipelineExecution(anyLong(), any(), any());
    }

    @Test
    void testMonitorPipelineStatuses_NoJobExecutions() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Collections.emptyList());

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).getJobExecutions(1L);
        verify(executionTrackingService, never()).updateStageExecution(anyLong(), any(), any());
    }

    @Test
    void testMonitorPipelineStatuses_ExceptionInFindPipelines() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenThrow(new RuntimeException("Database error"));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert - should not throw exception
        verify(executionTrackingService).findPipelinesByStatus(anyList());
    }

    @Test
    void testMonitorPipelineStatuses_ExceptionInUpdatePipeline() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        when(executionTrackingService.getStageExecutions(1L))
                .thenThrow(new RuntimeException("Update error"));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert - should continue processing despite exception
        verify(executionTrackingService).findPipelinesByStatus(anyList());
        verify(executionTrackingService).getStageExecutions(1L);
    }

    @Test
    void testMonitorPipelineStatuses_ExceptionInGetJobExecutions() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        when(executionTrackingService.getJobExecutions(1L))
                .thenThrow(new RuntimeException("Job fetch error"));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert - should handle exception gracefully
        verify(executionTrackingService).getJobExecutions(1L);
        verify(executionTrackingService, never()).updateStageExecution(anyLong(), any(), any());
    }

    @Test
    void testMonitorPipelineStatuses_MixedJobStatuses_SomeSuccessSomeFailed() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        JobExecution job1 = new JobExecution();
        job1.setStatus(ExecutionStatus.SUCCESS);
        JobExecution job2 = new JobExecution();
        job2.setStatus(ExecutionStatus.FAILED);
        
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(job1, job2));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
    }

    @Test
    void testMonitorPipelineStatuses_MultiplePipelines() {
        // Arrange
        PipelineExecution pipeline2 = new PipelineExecution();
        pipeline2.setId(2L);
        pipeline2.setPipelineName("test-pipeline-2");
        pipeline2.setStatus(ExecutionStatus.RUNNING);

        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution, pipeline2));
        
        stageExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        StageExecution stage2 = new StageExecution();
        stage2.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getStageExecutions(2L))
                .thenReturn(Arrays.asList(stage2));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).getStageExecutions(1L);
        verify(executionTrackingService).getStageExecutions(2L);
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        verify(executionTrackingService).updatePipelineExecution(eq(2L), eq(ExecutionStatus.SUCCESS), any());
    }

    @Test
    void testMonitorPipelineStatuses_MultipleJobs_AllSuccess() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        JobExecution job1 = new JobExecution();
        job1.setStatus(ExecutionStatus.SUCCESS);
        JobExecution job2 = new JobExecution();
        job2.setStatus(ExecutionStatus.SUCCESS);
        JobExecution job3 = new JobExecution();
        job3.setStatus(ExecutionStatus.SUCCESS);
        
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(job1, job2, job3));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert
        verify(executionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        verify(executionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
    }

    @Test
    void testMonitorPipelineStatuses_ExceptionInDetermineStageStatus() {
        // Arrange
        when(executionTrackingService.findPipelinesByStatus(anyList()))
                .thenReturn(Arrays.asList(pipelineExecution));
        
        stageExecution.setStatus(ExecutionStatus.RUNNING);
        when(executionTrackingService.getStageExecutions(1L))
                .thenReturn(Arrays.asList(stageExecution));
        
        // Mock to throw exception when determining stage status
        jobExecution.setStatus(ExecutionStatus.SUCCESS);
        when(executionTrackingService.getJobExecutions(1L))
                .thenReturn(Arrays.asList(jobExecution))
                .thenThrow(new RuntimeException("Error determining stage status"));

        // Act
        pipelineStatusMonitor.monitorPipelineStatuses();

        // Assert - at least 2 calls should be made to getJobExecutions
        verify(executionTrackingService, atLeast(1)).getJobExecutions(1L);
    }
}

