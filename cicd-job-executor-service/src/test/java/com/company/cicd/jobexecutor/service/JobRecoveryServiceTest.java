package com.company.cicd.jobexecutor.service;

import com.company.cicd.common.util.TimeUtil;
import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JobRecoveryService.
 */
@ExtendWith(MockitoExtension.class)
class JobRecoveryServiceTest {

    @Mock
    private ExecutionTrackingService executionTrackingService;

    @InjectMocks
    private JobRecoveryService jobRecoveryService;

    @BeforeEach
    void setUp() {
        // Setup is handled by @InjectMocks
    }

    @Test
    void testRecoverJobsOnStartup_NoPendingJobs() {
        // Arrange
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(new ArrayList<>());

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService, never()).updateJobExecution(anyLong(), any(), any());
    }

    @Test
    void testRecoverJobsOnStartup_JobsWithinTimeout_ResetToPending() {
        // Arrange
        JobExecution job1 = new JobExecution();
        job1.setId(1L);
        job1.setJobId("job-1");
        job1.setJobName("test-job-1");
        job1.setStatus(ExecutionStatus.RUNNING);
        job1.setStartTime(TimeUtil.now().minusMinutes(10)); // Within timeout

        JobExecution job2 = new JobExecution();
        job2.setId(2L);
        job2.setJobId("job-2");
        job2.setJobName("test-job-2");
        job2.setStatus(ExecutionStatus.PENDING);
        job2.setStartTime(null); // No start time yet

        List<JobExecution> pendingJobs = Arrays.asList(job1, job2);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService, times(2)).updateJobExecution(anyLong(), eq(ExecutionStatus.PENDING), isNull());
    }

    @Test
    void testRecoverJobsOnStartup_JobsExceedTimeout_MarkAsFailed() {
        // Arrange
        JobExecution job = new JobExecution();
        job.setId(1L);
        job.setJobId("job-timeout");
        job.setJobName("timeout-job");
        job.setStatus(ExecutionStatus.RUNNING);
        job.setStartTime(TimeUtil.now().minusMinutes(45)); // Exceed 30 minute timeout

        List<JobExecution> pendingJobs = Arrays.asList(job);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
    }

    @Test
    void testRecoverJobsOnStartup_MixedJobs_SomeTimedOutSomeNot() {
        // Arrange
        JobExecution timedOutJob = new JobExecution();
        timedOutJob.setId(1L);
        timedOutJob.setJobId("job-timeout");
        timedOutJob.setJobName("timeout-job");
        timedOutJob.setStatus(ExecutionStatus.RUNNING);
        timedOutJob.setStartTime(TimeUtil.now().minusMinutes(45)); // Timed out

        JobExecution normalJob = new JobExecution();
        normalJob.setId(2L);
        normalJob.setJobId("job-normal");
        normalJob.setJobName("normal-job");
        normalJob.setStatus(ExecutionStatus.RUNNING);
        normalJob.setStartTime(TimeUtil.now().minusMinutes(5)); // Within timeout

        List<JobExecution> pendingJobs = Arrays.asList(timedOutJob, normalJob);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
        verify(executionTrackingService).updateJobExecution(eq(2L), eq(ExecutionStatus.PENDING), isNull());
    }

    @Test
    void testRecoverJobsOnStartup_ExceptionInFindJobs_HandlesGracefully() {
        // Arrange
        when(executionTrackingService.findJobsByStatus(anyList())).thenThrow(new RuntimeException("Database error"));

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        // Should not throw exception
    }

    @Test
    void testRecoverJobsOnStartup_ExceptionInUpdateJob_ContinuesWithOtherJobs() {
        // Arrange
        JobExecution job1 = new JobExecution();
        job1.setId(1L);
        job1.setJobId("job-1");
        job1.setJobName("test-job-1");
        job1.setStatus(ExecutionStatus.RUNNING);
        job1.setStartTime(TimeUtil.now().minusMinutes(10));

        JobExecution job2 = new JobExecution();
        job2.setId(2L);
        job2.setJobId("job-2");
        job2.setJobName("test-job-2");
        job2.setStatus(ExecutionStatus.RUNNING);
        job2.setStartTime(TimeUtil.now().minusMinutes(10));

        List<JobExecution> pendingJobs = Arrays.asList(job1, job2);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);
        doThrow(new RuntimeException("Update error")).when(executionTrackingService).updateJobExecution(eq(1L), any(), any());

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService).updateJobExecution(eq(1L), any(), any());
        verify(executionTrackingService).updateJobExecution(eq(2L), eq(ExecutionStatus.PENDING), isNull());
    }

    @Test
    void testRecoverJobsOnStartup_JobWithNullStartTime_ResetsToPending() {
        // Arrange
        JobExecution job = new JobExecution();
        job.setId(1L);
        job.setJobId("job-no-start");
        job.setJobName("job-without-start-time");
        job.setStatus(ExecutionStatus.PENDING);
        job.setStartTime(null);

        List<JobExecution> pendingJobs = Arrays.asList(job);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.PENDING), isNull());
    }

    @Test
    void testRecoverJobsOnStartup_JobAtExactTimeoutBoundary_TreatedAsTimedOut() {
        // Arrange
        JobExecution job = new JobExecution();
        job.setId(1L);
        job.setJobId("job-boundary");
        job.setJobName("boundary-job");
        job.setStatus(ExecutionStatus.RUNNING);
        job.setStartTime(TimeUtil.now().minusMinutes(31)); // Just over 30 minute timeout

        List<JobExecution> pendingJobs = Arrays.asList(job);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
    }

    @Test
    void testRecoverJobsOnStartup_MultipleJobsAllTimedOut() {
        // Arrange
        JobExecution job1 = new JobExecution();
        job1.setId(1L);
        job1.setJobId("job-1");
        job1.setJobName("timeout-job-1");
        job1.setStatus(ExecutionStatus.RUNNING);
        job1.setStartTime(TimeUtil.now().minusMinutes(45));

        JobExecution job2 = new JobExecution();
        job2.setId(2L);
        job2.setJobId("job-2");
        job2.setJobName("timeout-job-2");
        job2.setStatus(ExecutionStatus.RUNNING);
        job2.setStartTime(TimeUtil.now().minusMinutes(60));

        List<JobExecution> pendingJobs = Arrays.asList(job1, job2);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService, times(2)).updateJobExecution(anyLong(), eq(ExecutionStatus.FAILED), any(LocalDateTime.class));
    }

    @Test
    void testRecoverJobsOnStartup_JobsWithPendingStatus_AreRecovered() {
        // Arrange
        JobExecution pendingJob = new JobExecution();
        pendingJob.setId(1L);
        pendingJob.setJobId("pending-job");
        pendingJob.setJobName("test-pending");
        pendingJob.setStatus(ExecutionStatus.PENDING);
        pendingJob.setStartTime(TimeUtil.now().minusMinutes(5));

        List<JobExecution> pendingJobs = Arrays.asList(pendingJob);
        when(executionTrackingService.findJobsByStatus(anyList())).thenReturn(pendingJobs);

        // Act
        jobRecoveryService.recoverJobsOnStartup();

        // Assert
        verify(executionTrackingService).findJobsByStatus(anyList());
        verify(executionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.PENDING), isNull());
    }
}

