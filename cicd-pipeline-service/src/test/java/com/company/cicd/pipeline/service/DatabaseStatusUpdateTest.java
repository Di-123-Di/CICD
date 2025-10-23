package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.*;
import com.company.cicd.database.service.ExecutionTrackingService;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.service.RabbitMQJobPublisher;
import com.company.cicd.pipeline.service.JobExecutorServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Test class for database status update flow.
 */
@ExtendWith(MockitoExtension.class)
class DatabaseStatusUpdateTest {

    @Mock
    private RabbitMQJobPublisher rabbitMQJobPublisher;

    @Mock
    private JobExecutorServiceClient jobExecutorServiceClient;

    @Mock
    private ExecutionTrackingService executionTrackingService;

    @InjectMocks
    private PipelineExecutionService pipelineExecutionService;

    private PipelineExecution testPipeline;
    private StageExecution testStage;
    private JobExecution testJob;

    @BeforeEach
    void setUp() {
        // Create test pipeline execution
        testPipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(), ExecutionStatus.PENDING, 1);
        testPipeline.setId(1L);
        testPipeline.setGitHash("abc123");
        testPipeline.setGitBranch("main");
        testPipeline.setGitRepo("https://github.com/test/repo");

        // Create test stage execution
        testStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(), ExecutionStatus.PENDING, testPipeline);
        testStage.setId(1L);

        // Create test job execution
        testJob = new JobExecution("job-123", "test-job", "build", "test-pipeline", 
                                 LocalDateTime.now(), ExecutionStatus.PENDING, testStage);
        testJob.setId(1L);

        // Individual tests will configure their own specific mocks as needed
    }

    @Test
    void updateJobStatus_WithSuccess_ShouldUpdateDatabaseAndTriggerCascadingUpdates() {
        // Given
        when(executionTrackingService.findJobExecutionByJobId("job-123")).thenReturn(java.util.Optional.of(testJob));
        when(executionTrackingService.findJobExecutionById(1L)).thenReturn(java.util.Optional.of(testJob));
        when(executionTrackingService.getStageExecutions(1L)).thenReturn(Arrays.asList(testStage));
        
        // Mock the job execution to have the updated status after updateJobExecution is called
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    ExecutionStatus status = invocation.getArgument(1);
                    testJob.setStatus(status);
                    return testJob;
                });
        
        // Mock getJobExecutions to return the job with updated status
        when(executionTrackingService.getJobExecutions(1L)).thenAnswer(invocation -> {
            return Arrays.asList(testJob);
        });
        
        // Mock stage status update to update the stage status
        when(executionTrackingService.updateStageExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    ExecutionStatus status = invocation.getArgument(1);
                    testStage.setStatus(status);
                    return testStage;
                });

        // When
        pipelineExecutionService.updateJobStatus("job-123", ExecutionStatus.SUCCESS, LocalDateTime.now());

        // Then
        verify(executionTrackingService, times(1)).updateJobExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
        verify(executionTrackingService, times(1)).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
        verify(executionTrackingService, times(1)).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
    }

    @Test
    void updateJobStatus_WithFailure_ShouldUpdateDatabaseAndTriggerCascadingUpdates() {
        // Given
        when(executionTrackingService.findJobExecutionByJobId("job-123")).thenReturn(java.util.Optional.of(testJob));
        when(executionTrackingService.findJobExecutionById(1L)).thenReturn(java.util.Optional.of(testJob));
        when(executionTrackingService.getStageExecutions(1L)).thenReturn(Arrays.asList(testStage));
        
        // Mock the job execution to have the updated status after updateJobExecution is called
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    ExecutionStatus status = invocation.getArgument(1);
                    testJob.setStatus(status);
                    return testJob;
                });
        
        // Mock getJobExecutions to return the job with updated status
        when(executionTrackingService.getJobExecutions(1L)).thenAnswer(invocation -> {
            return Arrays.asList(testJob);
        });
        
        // Mock stage status update to update the stage status
        when(executionTrackingService.updateStageExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    ExecutionStatus status = invocation.getArgument(1);
                    testStage.setStatus(status);
                    return testStage;
                });

        // When
        pipelineExecutionService.updateJobStatus("job-123", ExecutionStatus.FAILED, LocalDateTime.now());

        // Then
        verify(executionTrackingService, times(1)).updateJobExecution(eq(1L), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
        verify(executionTrackingService, times(1)).updateStageExecution(eq(1L), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
        verify(executionTrackingService, times(1)).updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
    }

    @Test
    void updateJobStatus_WithStringStatus_ShouldConvertAndUpdate() {
        // Given
        when(executionTrackingService.findJobExecutionByJobId("job-123")).thenReturn(java.util.Optional.of(testJob));

        // When
        pipelineExecutionService.updateJobStatus("job-123", "SUCCESS", LocalDateTime.now());

        // Then
        verify(executionTrackingService, times(1)).updateJobExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
    }

    @Test
    void updateJobStatus_WithInvalidStringStatus_ShouldLogError() {
        // Given - no mocks needed as this test expects no interactions

        // When
        pipelineExecutionService.updateJobStatus("job-123", "INVALID_STATUS", LocalDateTime.now());

        // Then
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void updateJobStatus_WithNonExistentJobId_ShouldLogWarning() {
        // Given
        when(executionTrackingService.findJobExecutionByJobId("non-existent")).thenReturn(java.util.Optional.empty());

        // When
        pipelineExecutionService.updateJobStatus("non-existent", ExecutionStatus.SUCCESS, LocalDateTime.now());

        // Then
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void updateJobStatus_WithRunningStatus_ShouldNotTriggerCascadingUpdates() {
        // Given
        when(executionTrackingService.findJobExecutionByJobId("job-123")).thenReturn(java.util.Optional.of(testJob));

        // When
        pipelineExecutionService.updateJobStatus("job-123", ExecutionStatus.RUNNING, LocalDateTime.now());

        // Then
        verify(executionTrackingService, times(1)).updateJobExecution(eq(1L), eq(ExecutionStatus.RUNNING), any(LocalDateTime.class));
        verify(executionTrackingService, never()).updateStageExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
        verify(executionTrackingService, never()).updatePipelineExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }
}
