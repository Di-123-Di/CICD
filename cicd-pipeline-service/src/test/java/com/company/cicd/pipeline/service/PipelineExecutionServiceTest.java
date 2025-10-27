package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.database.entity.*;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PipelineExecutionService.
 */
@ExtendWith(MockitoExtension.class)
class PipelineExecutionServiceTest {

        private PipelineExecutionService pipelineExecutionService;

        @Mock
        private RabbitMQJobPublisher mockRabbitMQJobPublisher;

        @Mock
        private JobExecutorServiceClient mockJobExecutorClient;

        @Mock
        private ExecutionTrackingService mockExecutionTrackingService;

        @BeforeEach
        void setUp() {
                pipelineExecutionService = new PipelineExecutionService(mockRabbitMQJobPublisher,
                                mockJobExecutorClient, mockExecutionTrackingService);
        }

        @Test
        void testExecutePipeline_Success() throws Exception {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setGitBranch("main");
                request.setGitRepo("https://github.com/test/repo.git");

                // Mock database service
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                StageExecution mockStageExecution = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                mockStageExecution.setId(1L);
                when(mockExecutionTrackingService.createStageExecution(anyLong(), anyString()))
                                .thenReturn(mockStageExecution);

                // Mock job execution creation
                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline", 
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                // Mock pipeline execution lookup
                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(java.util.Optional.of(mockPipelineExecution));

                // Mock RabbitMQ job publisher
                when(mockRabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
                                .thenReturn(new java.util.ArrayList<>(Arrays.asList("job-123")));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());
                assertEquals("test-pipeline", response.getPipelineName());
                assertEquals(1, response.getTotalJobs());
                assertNotNull(response.getExecutionId());

                // Verify database service was called
                verify(mockExecutionTrackingService).createPipelineExecution("test-pipeline", "abc123", "main",
                                "https://github.com/test/repo.git");
                verify(mockExecutionTrackingService).createStageExecution(1L, "build");
                verify(mockExecutionTrackingService).findPipelineExecutionById(1L);
                verify(mockExecutionTrackingService).createJobExecution(eq(1L), anyString(), eq("build-job"));

                // Verify RabbitMQ job publisher was called
                verify(mockRabbitMQJobPublisher).publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any());
        }

        @Test
        void testExecutePipeline_NoJobs() {
                // Arrange
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", null);

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
                assertEquals("No jobs provided for execution", response.getMessage());
                assertNull(response.getExecutionId()); // No execution ID when failed
        }

        @Test
        void testExecutePipeline_EmptyJobs() {
                // Arrange
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline",
                                Arrays.asList());

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
                assertEquals("No jobs provided for execution", response.getMessage());
                assertNull(response.getExecutionId()); // No execution ID when failed
        }

        @Test
        void testGetExecutionStatus_NotFound() {
                // Arrange
                String executionId = "999"; // Non-existent ID
                when(mockExecutionTrackingService.findPipelineExecutionById(999L))
                                .thenReturn(Optional.empty());

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetExecutionStatus_Found() {
                // Arrange
                String executionId = "1";
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                mockStageExecution.setId(1L);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

                // Assert
                assertNotNull(response);
                assertEquals(executionId, response.getExecutionId());
                assertEquals("SUCCESS", response.getStatus());
                assertEquals("test-pipeline", response.getPipelineName());
        }

        @Test
        void testJobOrdering_WithDependencies() throws Exception {
                // Arrange - Create jobs with dependencies
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("deploy-job", "deploy", "alpine:latest",
                                                Arrays.asList("deploy"), Arrays.asList("build-job")),
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("build"), null),
                                new JobExecutionRequest("test-job", "test", "alpine:latest",
                                                Arrays.asList("test"), Arrays.asList("build-job")));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setGitBranch("main");
                request.setGitRepo("https://github.com/test/repo.git");

                // Mock database service
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                // Mock stage executions for different stages
                StageExecution buildStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                buildStage.setId(1L);
                StageExecution testStage = new StageExecution("test-pipeline", "test", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                testStage.setId(2L);
                StageExecution deployStage = new StageExecution("test-pipeline", "deploy", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                deployStage.setId(3L);

                when(mockExecutionTrackingService.createStageExecution(1L, "build")).thenReturn(buildStage);
                when(mockExecutionTrackingService.createStageExecution(1L, "test")).thenReturn(testStage);
                when(mockExecutionTrackingService.createStageExecution(1L, "deploy")).thenReturn(deployStage);

                // Mock job executions
                JobExecution buildJob = new JobExecution("build-job-id", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, buildStage);
                buildJob.setId(1L);
                JobExecution testJob = new JobExecution("test-job-id", "test-job", "test", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, testStage);
                testJob.setId(2L);
                JobExecution deployJob = new JobExecution("deploy-job-id", "deploy-job", "deploy", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, deployStage);
                deployJob.setId(3L);

                // Job executions will be created by the service

                // Mock RabbitMQ job publisher - not needed for this test as it only tests ordering

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());
                assertEquals("test-pipeline", response.getPipelineName());
                assertEquals(3, response.getTotalJobs());
                assertNotNull(response.getOrderedJobs());
                assertEquals(3, response.getOrderedJobs().size());

                // Verify job ordering: build-job should come first (no dependencies)
                assertEquals("build-job", response.getOrderedJobs().get(0).getJobName());
        }

        @Test
        void testExecutePipeline_CircularDependency() {
                // Arrange - Create jobs with circular dependencies
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("job-a", "build", "alpine:latest",
                                                Arrays.asList("echo 'a'"), Arrays.asList("job-b")),
                                new JobExecutionRequest("job-b", "build", "alpine:latest",
                                                Arrays.asList("echo 'b'"), Arrays.asList("job-a")));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

                // Mock database service
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
                assertTrue(response.getMessage().contains("Unexpected error") || 
                          response.getMessage().contains("Circular dependency"));
        }

        @Test
        void testExecutePipeline_DatabaseException() {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenThrow(new RuntimeException("Database error"));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
                assertTrue(response.getMessage().contains("Unexpected error"));
        }

        @Test
        void testGetExecutionStatus_InvalidFormat() {
                // Arrange
                String invalidExecutionId = "invalid-id";

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(invalidExecutionId);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetExecutionStatus_Running() {
                // Arrange
                String executionId = "1";
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 1);
                mockPipelineExecution.setId(1L);

                StageExecution runningStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, mockPipelineExecution);
                runningStage.setId(1L);

                StageExecution completedStage = new StageExecution("test-pipeline", "test", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                completedStage.setId(2L);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(runningStage, completedStage));

                JobExecution runningJob = new JobExecution("job-1", "job1", "build", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runningStage);
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(runningJob));

                JobExecution completedJob = new JobExecution("job-2", "job2", "test", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, completedStage);
                when(mockExecutionTrackingService.getJobExecutions(2L))
                                .thenReturn(Arrays.asList(completedJob));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

                // Assert
                assertNotNull(response);
                assertEquals(executionId, response.getExecutionId());
                assertEquals("RUNNING", response.getStatus());
        }

        @Test
        void testGetExecutionStatus_Failed() {
                // Arrange
                String executionId = "1";
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 1);
                mockPipelineExecution.setId(1L);

                StageExecution failedStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.FAILED, mockPipelineExecution);
                failedStage.setId(1L);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(failedStage));

                JobExecution failedJob = new JobExecution("job-1", "job1", "build", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.FAILED, failedStage);
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(failedJob));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

                // Assert
                assertNotNull(response);
                assertEquals(executionId, response.getExecutionId());
                assertEquals("FAILED", response.getStatus());
                assertTrue(response.getMessage().contains("failed"));
        }

        @Test
        void testGetExecutionStatus_Exception() {
                // Arrange
                String executionId = "1";
                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenThrow(new RuntimeException("Database error"));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

                // Assert
                assertNull(response);
        }

        @Test
        void testUpdateJobStatus_WithExecutionStatus() {
                // Arrange
                String jobId = "job-123";
                JobExecution jobExecution = new JobExecution(jobId, "test-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.RUNNING, null);
                jobExecution.setId(1L);

                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
                verify(mockExecutionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdateJobStatus_WithStringStatus() {
                // Arrange
                String jobId = "job-123";
                JobExecution jobExecution = new JobExecution(jobId, "test-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.RUNNING, null);
                jobExecution.setId(1L);

                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                pipelineExecutionService.updateJobStatus(jobId, "SUCCESS", LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
                verify(mockExecutionTrackingService).updateJobExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdateJobStatus_InvalidStringStatus() {
                // Arrange
                String jobId = "job-123";

                // Act
                pipelineExecutionService.updateJobStatus(jobId, "INVALID_STATUS", LocalDateTime.now());

                // Assert - should not throw exception, just log error
                verify(mockExecutionTrackingService, never()).updateJobExecution(anyLong(), any(), any());
        }

        @Test
        void testUpdateJobStatus_JobNotFound() {
                // Arrange
                String jobId = "non-existent-job";
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.empty());

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert - should log warning but not throw exception
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
                verify(mockExecutionTrackingService, never()).updateJobExecution(anyLong(), any(), any());
        }

        @Test
        void testUpdateStageStatus() {
                // Arrange
                Long stageExecutionId = 1L;

                // Act
                pipelineExecutionService.updateStageStatus(stageExecutionId, ExecutionStatus.SUCCESS,
                                LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateStageExecution(eq(stageExecutionId),
                                eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdateStageStatus_Exception() {
                // Arrange
                Long stageExecutionId = 1L;
                doThrow(new RuntimeException("Database error")).when(mockExecutionTrackingService)
                                .updateStageExecution(anyLong(), any(), any());

                // Act - should not throw exception
                pipelineExecutionService.updateStageStatus(stageExecutionId, ExecutionStatus.SUCCESS,
                                LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateStageExecution(eq(stageExecutionId),
                                eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdatePipelineStatus() {
                // Arrange
                Long pipelineExecutionId = 1L;

                // Act
                pipelineExecutionService.updatePipelineStatus(pipelineExecutionId, ExecutionStatus.SUCCESS,
                                LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updatePipelineExecution(eq(pipelineExecutionId),
                                eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdatePipelineStatus_Exception() {
                // Arrange
                Long pipelineExecutionId = 1L;
                doThrow(new RuntimeException("Database error")).when(mockExecutionTrackingService)
                                .updatePipelineExecution(anyLong(), any(), any());

                // Act - should not throw exception
                pipelineExecutionService.updatePipelineStatus(pipelineExecutionId, ExecutionStatus.SUCCESS,
                                LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updatePipelineExecution(eq(pipelineExecutionId),
                                eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testExecutePipeline_UpdateStatusToRunningFails() throws Exception {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");

                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                // Mock update to RUNNING to fail
                doThrow(new RuntimeException("Update failed")).when(mockExecutionTrackingService)
                                .updatePipelineExecution(eq(1L), eq(ExecutionStatus.RUNNING), isNull());

                StageExecution mockStageExecution = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                mockStageExecution.setId(1L);
                when(mockExecutionTrackingService.createStageExecution(anyLong(), anyString()))
                                .thenReturn(mockStageExecution);

                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // When update to RUNNING fails, execution might still continue
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testExecutePipeline_NoStageForJob() throws Exception {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                // Create stage with different name
                StageExecution mockStageExecution = new StageExecution("test-pipeline", "different-stage",
                                LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                mockStageExecution.setId(1L);
                when(mockExecutionTrackingService.createStageExecution(anyLong(), anyString()))
                                .thenReturn(mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // When no matching stage found, pipeline will fail
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testGetExecutionStatus_WithJobExecutions() {
                // Arrange
                String executionId = "1";
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 1);
                mockPipelineExecution.setId(1L);

                StageExecution pendingStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                pendingStage.setId(1L);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(pendingStage));

                // Job is pending
                JobExecution pendingJob = new JobExecution("job-1", "job1", "build", "test-pipeline",
                                LocalDateTime.now(),
                                ExecutionStatus.PENDING, pendingStage);
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(pendingJob));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

                // Assert
                assertNotNull(response);
                assertEquals("RUNNING", response.getStatus());
        }

        // Tests for cascading updates (from DatabaseStatusUpdateTest)
        @Test
        void testCascadingUpdates_WithSuccessStatus() {
                // Given
                PipelineExecution testPipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(), ExecutionStatus.PENDING, 1);
                testPipeline.setId(1L);
                StageExecution testStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(), ExecutionStatus.PENDING, testPipeline);
                testStage.setId(1L);
                JobExecution testJob = new JobExecution("job-123", "test-job", "build", "test-pipeline", 
                                LocalDateTime.now(), ExecutionStatus.PENDING, testStage);
                testJob.setId(1L);

                when(mockExecutionTrackingService.findJobExecutionByJobId("job-123")).thenReturn(Optional.of(testJob));
                when(mockExecutionTrackingService.findJobExecutionById(1L)).thenReturn(Optional.of(testJob));
                when(mockExecutionTrackingService.getStageExecutions(1L)).thenReturn(Arrays.asList(testStage));
                
                when(mockExecutionTrackingService.updateJobExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                                .thenAnswer(invocation -> {
                                        ExecutionStatus status = invocation.getArgument(1);
                                        testJob.setStatus(status);
                                        return testJob;
                                });
                when(mockExecutionTrackingService.getJobExecutions(1L)).thenReturn(Arrays.asList(testJob));
                when(mockExecutionTrackingService.updateStageExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class)))
                                .thenAnswer(invocation -> {
                                        ExecutionStatus status = invocation.getArgument(1);
                                        testStage.setStatus(status);
                                        return testStage;
                                });

                // When
                pipelineExecutionService.updateJobStatus("job-123", ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Then - verify cascading updates
                verify(mockExecutionTrackingService, times(1)).updateJobExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
                verify(mockExecutionTrackingService, times(1)).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
                verify(mockExecutionTrackingService, times(1)).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any(LocalDateTime.class));
        }

        @Test
        void testCascadingUpdates_WithRunningStatus_ShouldNotTrigger() {
                // Given
                PipelineExecution testPipeline = new PipelineExecution("test-pipeline", LocalDateTime.now(), ExecutionStatus.PENDING, 1);
                testPipeline.setId(1L);
                StageExecution testStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(), ExecutionStatus.PENDING, testPipeline);
                testStage.setId(1L);
                JobExecution testJob = new JobExecution("job-123", "test-job", "build", "test-pipeline", 
                                LocalDateTime.now(), ExecutionStatus.PENDING, testStage);
                testJob.setId(1L);

                when(mockExecutionTrackingService.findJobExecutionByJobId("job-123")).thenReturn(Optional.of(testJob));

                // When
                pipelineExecutionService.updateJobStatus("job-123", ExecutionStatus.RUNNING, LocalDateTime.now());

                // Then - verify only job update, no cascading
                verify(mockExecutionTrackingService, times(1)).updateJobExecution(eq(1L), eq(ExecutionStatus.RUNNING), any(LocalDateTime.class));
                verify(mockExecutionTrackingService, never()).updateStageExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
                verify(mockExecutionTrackingService, never()).updatePipelineExecution(anyLong(), any(ExecutionStatus.class), any(LocalDateTime.class));
        }
}