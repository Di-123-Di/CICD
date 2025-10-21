package com.company.cicd.jobexecutor.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JobStatusUpdateServiceImpl.
 */
@ExtendWith(MockitoExtension.class)
class JobStatusUpdateServiceImplTest {

    @Mock
    private ExecutionTrackingService executionTrackingService;

    private JobStatusUpdateServiceImpl jobStatusUpdateService;

    @BeforeEach
    void setUp() {
        jobStatusUpdateService = new JobStatusUpdateServiceImpl(executionTrackingService);
    }

    @Test
    void testUpdateJobStatus_ValidJobIdAndStatus_ShouldUpdateSuccessfully() {
        // Given
        String jobId = "job-123";
        String status = "SUCCESS";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenReturn(jobExecution);

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService).updateJobExecution(1L, ExecutionStatus.SUCCESS, endTime);
    }

    @Test
    void testUpdateJobStatus_ValidJobIdAndStatusLowerCase_ShouldUpdateSuccessfully() {
        // Given
        String jobId = "job-123";
        String status = "success";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenReturn(jobExecution);

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService).updateJobExecution(1L, ExecutionStatus.SUCCESS, endTime);
    }

    @Test
    void testUpdateJobStatus_ValidJobIdAndFailedStatus_ShouldUpdateSuccessfully() {
        // Given
        String jobId = "job-456";
        String status = "FAILED";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(2L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenReturn(jobExecution);

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService).updateJobExecution(2L, ExecutionStatus.FAILED, endTime);
    }

    @Test
    void testUpdateJobStatus_ValidJobIdAndRunningStatus_ShouldUpdateSuccessfully() {
        // Given
        String jobId = "job-789";
        String status = "RUNNING";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(3L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenReturn(jobExecution);

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService).updateJobExecution(3L, ExecutionStatus.RUNNING, endTime);
    }

    @Test
    void testUpdateJobStatus_JobNotFound_ShouldLogWarning() {
        // Given
        String jobId = "non-existent-job";
        String status = "SUCCESS";
        LocalDateTime endTime = LocalDateTime.now();
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.empty());

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void testUpdateJobStatus_InvalidStatus_ShouldLogErrorAndReturn() {
        // Given
        String jobId = "job-123";
        String status = "INVALID_STATUS";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void testUpdateJobStatus_NullStatus_ShouldLogErrorAndReturn() {
        // Given
        String jobId = "job-123";
        String status = null;
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void testUpdateJobStatus_EmptyStatus_ShouldLogErrorAndReturn() {
        // Given
        String jobId = "job-123";
        String status = "";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void testUpdateJobStatus_ExecutionTrackingServiceThrowsException_ShouldLogError() {
        // Given
        String jobId = "job-123";
        String status = "SUCCESS";
        LocalDateTime endTime = LocalDateTime.now();
        
        when(executionTrackingService.findJobExecutionByJobId(jobId))
                .thenThrow(new RuntimeException("Database connection failed"));

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }

    @Test
    void testUpdateJobStatus_UpdateJobExecutionThrowsException_ShouldLogError() {
        // Given
        String jobId = "job-123";
        String status = "SUCCESS";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenThrow(new RuntimeException("Update failed"));

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService).updateJobExecution(1L, ExecutionStatus.SUCCESS, endTime);
    }

    @Test
    void testUpdateJobStatus_NullEndTime_ShouldUpdateSuccessfully() {
        // Given
        String jobId = "job-123";
        String status = "SUCCESS";
        LocalDateTime endTime = null;
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenReturn(jobExecution);

        // When
        jobStatusUpdateService.updateJobStatus(jobId, status, endTime);

        // Then
        verify(executionTrackingService).findJobExecutionByJobId(jobId);
        verify(executionTrackingService).updateJobExecution(1L, ExecutionStatus.SUCCESS, endTime);
    }

    @Test
    void testUpdateJobStatus_WithAllExecutionStatusValues_ShouldUpdateSuccessfully() {
        // Given
        String jobId = "job-123";
        LocalDateTime endTime = LocalDateTime.now();
        
        JobExecution jobExecution = new JobExecution();
        jobExecution.setId(1L);
        jobExecution.setJobId(jobId);
        
        when(executionTrackingService.findJobExecutionByJobId(jobId)).thenReturn(Optional.of(jobExecution));
        when(executionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                .thenReturn(jobExecution);

        // Test all valid ExecutionStatus values
        String[] statuses = {"PENDING", "RUNNING", "SUCCESS", "FAILED"};
        
        for (String status : statuses) {
            // When
            jobStatusUpdateService.updateJobStatus(jobId, status, endTime);
        }
        
        // Then - verify total calls
        verify(executionTrackingService, times(statuses.length)).findJobExecutionByJobId(jobId);
        
        verify(executionTrackingService, times(statuses.length)).updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
    }
}
