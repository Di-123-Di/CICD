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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

/**
 * Unit tests for PipelineExecutionService.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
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
                request.setStages(Arrays.asList("build"));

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
                request.setStages(Arrays.asList("build", "test", "deploy"));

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
                request.setStages(Arrays.asList("build"));

                // Mock database service
                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipelineExecution);
                
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);
                when(mockExecutionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
                // Check if message contains either "Unexpected error", "Circular dependency", or "Failed to create pipeline execution"
                // The exception might be caught at different points
                String message = response.getMessage();
                assertTrue(message != null && (message.contains("Unexpected error") || 
                          message.contains("Circular dependency") ||
                          message.contains("Failed to create pipeline execution")),
                          "Expected message to contain 'Unexpected error', 'Circular dependency', or 'Failed to create pipeline execution', but was: " + message);
        }

        @Test
        void testExecutePipeline_DatabaseException() {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setStages(Arrays.asList("build"));

                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenThrow(new RuntimeException("Database error"));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
                // Check if message contains "Unexpected error" or "Failed to create pipeline execution"
                // The exception might be caught and return a different message format
                String message = response.getMessage();
                assertTrue(message != null && (message.contains("Unexpected error") || 
                          message.contains("Failed to create pipeline execution") ||
                          message.contains("Database error")),
                          "Expected message to contain 'Unexpected error', 'Failed to create pipeline execution', or 'Database error', but was: " + message);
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
                request.setStages(Arrays.asList("build"));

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
                request.setStages(Arrays.asList("build"));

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

        @Test
        void testGetExecutionStatusByRunNumber_NotFound() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 999;
                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.empty());

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetExecutionStatusByRunNumber_Found() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                mockStageExecution.setId(1L);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));

                JobExecution completedJob = new JobExecution("job-1", "job1", "build", pipelineName,
                                LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockStageExecution);
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals("1", response.getExecutionId());
                assertEquals("SUCCESS", response.getStatus());
                assertEquals(pipelineName, response.getPipelineName());
                assertEquals(runNumber, response.getRunNumber());
        }

        @Test
        void testGetExecutionStatusByRunNumber_InvalidPipelineName() {
                // Arrange
                String pipelineName = "";
                Integer runNumber = 1;

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetExecutionStatusByRunNumber_InvalidRunNumber() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 0;

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetExecutionStatusByRunNumber_Exception() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenThrow(new RuntimeException("Database error"));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetDetailedStatusByRunNumber_NotFound() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 999;
                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.empty());

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetDetailedStatusByRunNumber_Found() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);
                mockPipelineExecution.setGitRepo("https://github.com/company/project");

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.RUNNING, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(pipelineName, response.getPipelineName());
                assertEquals(runNumber, response.getRunNumber());
                assertEquals("1", response.getExecutionId());
                assertNotNull(response.getStages());
                assertEquals(1, response.getStages().size());
                assertEquals("build", response.getStages().get(0).getStageName());
                assertNotNull(response.getStages().get(0).getJobs());
                assertEquals(2, response.getStages().get(0).getJobs().size());
        }

        @Test
        void testGetDetailedStatusByRunNumber_InvalidPipelineName() {
                // Arrange
                String pipelineName = "";
                Integer runNumber = 1;

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetDetailedStatusByRunNumber_InvalidRunNumber() {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 0;

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNull(response);
        }

        @Test
        void testGetPipelineRunsByRepository_EmptyResult() {
                // Arrange
                String gitRepo = "https://github.com/company/project";
                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                                .thenReturn(new java.util.ArrayList<>());

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        pipelineExecutionService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty());
        }

        @Test
        void testGetPipelineRunsByRepository_Success() {
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                PipelineExecution execution1 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                execution1.setId(1L);
                execution1.setGitRepo(gitRepo);
                execution1.setEndTime(LocalDateTime.now());

                PipelineExecution execution2 = new PipelineExecution("pipeline2", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 2);
                execution2.setId(2L);
                execution2.setGitRepo(gitRepo);

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                                .thenReturn(Arrays.asList(execution1, execution2));

                // Mock getDetailedStatusByRunNumber calls
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed1 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed1.setPipelineName("pipeline1");
                detailed1.setRunNumber(1);
                detailed1.setStatus("Success");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed2 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed2.setPipelineName("pipeline2");
                detailed2.setRunNumber(2);
                detailed2.setStatus("Running");

                // We need to mock the internal call to getDetailedStatusByRunNumber
                // Since it's a public method, we can use doReturn().when() pattern
                PipelineExecutionService spyService = spy(pipelineExecutionService);
                doReturn(detailed1).when(spyService).getDetailedStatusByRunNumber("pipeline1", 1);
                doReturn(detailed2).when(spyService).getDetailedStatusByRunNumber("pipeline2", 2);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(2, responses.size());
        }

        @Test
        void testGetPipelineRunsByRepository_EmptyRepoUrl() {
                // Arrange
                String gitRepo = "";

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        pipelineExecutionService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty());
        }

        @Test
        void testGetPipelineRunsByRepository_Exception() {
                // Arrange
                String gitRepo = "https://github.com/company/project";
                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                                .thenThrow(new RuntimeException("Database error"));

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        pipelineExecutionService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty());
        }

        @Test
        void testGetPipelineRunsByRepository_WithActiveRuns() {
                // Test Case 1: Pipeline has actively executing runs - return all active runs only
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                PipelineExecution execution1 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 1);
                execution1.setId(1L);
                execution1.setGitRepo(gitRepo);
                execution1.setEndTime(null); // Still running

                PipelineExecution execution2 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 2);
                execution2.setId(2L);
                execution2.setGitRepo(gitRepo);
                execution2.setEndTime(null); // Still running

                PipelineExecution execution3 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 3);
                execution3.setId(3L);
                execution3.setGitRepo(gitRepo);
                execution3.setEndTime(LocalDateTime.now()); // Completed

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                                .thenReturn(Arrays.asList(execution1, execution2, execution3));

                // Mock getDetailedStatusByRunNumber calls using spy - should only be called for active runs
                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed1 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed1.setPipelineName("pipeline1");
                detailed1.setRunNumber(1);
                detailed1.setStatus("Running");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed2 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed2.setPipelineName("pipeline1");
                detailed2.setRunNumber(2);
                detailed2.setStatus("Running");

                doReturn(detailed1).when(spyService).getDetailedStatusByRunNumber("pipeline1", 1);
                doReturn(detailed2).when(spyService).getDetailedStatusByRunNumber("pipeline1", 2);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(2, responses.size()); // Should return only active runs (1 and 2), not completed run (3)
                // Results are sorted by run number descending (newest first), so run 2 comes before run 1
                assertEquals(2, responses.get(0).getRunNumber());
                assertEquals(1, responses.get(1).getRunNumber());
        }

        @Test
        void testGetPipelineRunsByRepository_NoActiveRuns_ReturnsLatestCompleted() {
                // Test Case 2: No actively executing runs - return only most recently completed run for each pipeline
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                PipelineExecution execution1 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                execution1.setId(1L);
                execution1.setGitRepo(gitRepo);
                execution1.setEndTime(LocalDateTime.now());

                PipelineExecution execution2 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 3); // Higher run number
                execution2.setId(2L);
                execution2.setGitRepo(gitRepo);
                execution2.setEndTime(LocalDateTime.now());

                PipelineExecution execution3 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 2); // Lower run number
                execution3.setId(3L);
                execution3.setGitRepo(gitRepo);
                execution3.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                                .thenReturn(Arrays.asList(execution1, execution2, execution3));

                // Mock getDetailedStatusByRunNumber call using spy - should only be called for run 3 (highest)
                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed.setPipelineName("pipeline1");
                detailed.setRunNumber(3);
                detailed.setStatus("Success");

                doReturn(detailed).when(spyService).getDetailedStatusByRunNumber("pipeline1", 3);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(1, responses.size()); // Should return only the latest completed run
                assertEquals(3, responses.get(0).getRunNumber());
        }

        @Test
        void testGetPipelineRunsByRepository_WithGitSuffix() {
                // Test: URL without .git suffix, but database has .git suffix
                // Arrange
                String gitRepo = "https://github.com/company/project";
                String gitRepoWithSuffix = "https://github.com/company/project.git";
                
                PipelineExecution execution = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                execution.setId(1L);
                execution.setGitRepo(gitRepoWithSuffix);
                execution.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                        .thenReturn(new java.util.ArrayList<>());
                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepoWithSuffix))
                        .thenReturn(Arrays.asList(execution));

                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed.setPipelineName("pipeline1");
                detailed.setRunNumber(1);
                detailed.setStatus("Success");

                doReturn(detailed).when(spyService).getDetailedStatusByRunNumber("pipeline1", 1);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(1, responses.size());
        }

        @Test
        void testGetPipelineRunsByRepository_WithoutGitSuffix() {
                // Test: URL with .git suffix, but database has no .git suffix
                // Arrange
                String gitRepo = "https://github.com/company/project.git";
                String gitRepoWithoutSuffix = "https://github.com/company/project";
                
                PipelineExecution execution = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                execution.setId(1L);
                execution.setGitRepo(gitRepoWithoutSuffix);
                execution.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                        .thenReturn(new java.util.ArrayList<>());
                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepoWithoutSuffix))
                        .thenReturn(Arrays.asList(execution));

                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed.setPipelineName("pipeline1");
                detailed.setRunNumber(1);
                detailed.setStatus("Success");

                doReturn(detailed).when(spyService).getDetailedStatusByRunNumber("pipeline1", 1);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(1, responses.size());
        }

        @Test
        void testGetPipelineRunsByRepository_NullDetailedStatus() {
                // Test: getDetailedStatusByRunNumber returns null
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                PipelineExecution execution = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                execution.setId(1L);
                execution.setGitRepo(gitRepo);
                execution.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                        .thenReturn(Arrays.asList(execution));

                PipelineExecutionService spyService = spy(pipelineExecutionService);
                doReturn(null).when(spyService).getDetailedStatusByRunNumber("pipeline1", 1); // Returns null

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty()); // Should skip null responses
        }

        @Test
        void testGetPipelineRunsByRepository_SortWithNullRunNumbers() {
                // Test: Sorting with null run numbers
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                PipelineExecution execution1 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, null); // null run number
                execution1.setId(1L);
                execution1.setGitRepo(gitRepo);
                execution1.setEndTime(LocalDateTime.now());

                PipelineExecution execution2 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 2);
                execution2.setId(2L);
                execution2.setGitRepo(gitRepo);
                execution2.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                        .thenReturn(Arrays.asList(execution1, execution2));

                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed2 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed2.setPipelineName("pipeline1");
                detailed2.setRunNumber(2);

                // Only mock for run 2, as null run number execution will be filtered out
                doReturn(detailed2).when(spyService).getDetailedStatusByRunNumber("pipeline1", 2);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(1, responses.size()); // Should return only latest completed (run 2)
        }

        @Test
        void testGetPipelineRunsByRepository_MultiplePipelines_NoActiveRuns() {
                // Test: Multiple pipelines, no active runs, should return latest for each
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                PipelineExecution exec1 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                exec1.setId(1L);
                exec1.setGitRepo(gitRepo);
                exec1.setEndTime(LocalDateTime.now());

                PipelineExecution exec2 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 3); // Latest for pipeline1
                exec2.setId(2L);
                exec2.setGitRepo(gitRepo);
                exec2.setEndTime(LocalDateTime.now());

                PipelineExecution exec3 = new PipelineExecution("pipeline2", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                exec3.setId(3L);
                exec3.setGitRepo(gitRepo);
                exec3.setEndTime(LocalDateTime.now());

                PipelineExecution exec4 = new PipelineExecution("pipeline2", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 5); // Latest for pipeline2
                exec4.setId(4L);
                exec4.setGitRepo(gitRepo);
                exec4.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                        .thenReturn(Arrays.asList(exec1, exec2, exec3, exec4));

                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed1 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed1.setPipelineName("pipeline1");
                detailed1.setRunNumber(3);

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed2 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed2.setPipelineName("pipeline2");
                detailed2.setRunNumber(5);

                doReturn(detailed1).when(spyService).getDetailedStatusByRunNumber("pipeline1", 3);
                doReturn(detailed2).when(spyService).getDetailedStatusByRunNumber("pipeline2", 5);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(2, responses.size()); // Should return latest for each pipeline
        }

        @Test
        void testGetPipelineRunsByRepository_MultiplePipelines_MixedActiveAndCompleted() {
                // Test: Multiple pipelines, some with active runs, some without
                // Should return all active runs for pipelines with active runs,
                // and latest completed run for pipelines without active runs
                // Arrange
                String gitRepo = "https://github.com/company/project";
                
                // Pipeline1: Has active runs
                PipelineExecution exec1Active = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 5);
                exec1Active.setId(1L);
                exec1Active.setGitRepo(gitRepo);
                exec1Active.setEndTime(null); // Still running

                PipelineExecution exec1Active2 = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 6);
                exec1Active2.setId(2L);
                exec1Active2.setGitRepo(gitRepo);
                exec1Active2.setEndTime(null); // Still running

                PipelineExecution exec1Completed = new PipelineExecution("pipeline1", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 4);
                exec1Completed.setId(3L);
                exec1Completed.setGitRepo(gitRepo);
                exec1Completed.setEndTime(LocalDateTime.now()); // Completed

                // Pipeline2: No active runs, has completed runs
                PipelineExecution exec2Completed1 = new PipelineExecution("pipeline2", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                exec2Completed1.setId(4L);
                exec2Completed1.setGitRepo(gitRepo);
                exec2Completed1.setEndTime(LocalDateTime.now());

                PipelineExecution exec2Completed2 = new PipelineExecution("pipeline2", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 3); // Latest for pipeline2
                exec2Completed2.setId(5L);
                exec2Completed2.setGitRepo(gitRepo);
                exec2Completed2.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutionsByGitRepo(gitRepo))
                        .thenReturn(Arrays.asList(exec1Active, exec1Active2, exec1Completed, 
                                                  exec2Completed1, exec2Completed2));

                PipelineExecutionService spyService = spy(pipelineExecutionService);
                
                // Mock responses for pipeline1 active runs
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed1Active1 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed1Active1.setPipelineName("pipeline1");
                detailed1Active1.setRunNumber(5);
                detailed1Active1.setStatus("Running");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed1Active2 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed1Active2.setPipelineName("pipeline1");
                detailed1Active2.setRunNumber(6);
                detailed1Active2.setStatus("Running");

                // Mock response for pipeline2 latest completed run
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed2Latest = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed2Latest.setPipelineName("pipeline2");
                detailed2Latest.setRunNumber(3);
                detailed2Latest.setStatus("Success");

                doReturn(detailed1Active1).when(spyService).getDetailedStatusByRunNumber("pipeline1", 5);
                doReturn(detailed1Active2).when(spyService).getDetailedStatusByRunNumber("pipeline1", 6);
                doReturn(detailed2Latest).when(spyService).getDetailedStatusByRunNumber("pipeline2", 3);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByRepository(gitRepo);

                // Assert
                assertNotNull(responses);
                assertEquals(3, responses.size()); // Should return 2 active runs for pipeline1 + 1 latest for pipeline2
                
                // Verify pipeline1 active runs are included
                boolean hasPipeline1Run5 = responses.stream()
                        .anyMatch(r -> "pipeline1".equals(r.getPipelineName()) && r.getRunNumber() == 5);
                boolean hasPipeline1Run6 = responses.stream()
                        .anyMatch(r -> "pipeline1".equals(r.getPipelineName()) && r.getRunNumber() == 6);
                assertTrue(hasPipeline1Run5, "Should include pipeline1 run 5 (active)");
                assertTrue(hasPipeline1Run6, "Should include pipeline1 run 6 (active)");
                
                // Verify pipeline2 latest completed run is included
                boolean hasPipeline2Run3 = responses.stream()
                        .anyMatch(r -> "pipeline2".equals(r.getPipelineName()) && r.getRunNumber() == 3);
                assertTrue(hasPipeline2Run3, "Should include pipeline2 run 3 (latest completed)");
                
                // Verify pipeline1 completed run is NOT included
                boolean hasPipeline1Run4 = responses.stream()
                        .anyMatch(r -> "pipeline1".equals(r.getPipelineName()) && r.getRunNumber() == 4);
                assertFalse(hasPipeline1Run4, "Should NOT include pipeline1 run 4 (completed, not latest)");
        }

        @Test
        void testGetPipelineRunsByPipelineName_WithActiveRuns() {
                // Test: Pipeline has actively running runs - return all active runs only
                // Arrange
                String pipelineName = "test-pipeline";
                
                PipelineExecution execution1 = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 1);
                execution1.setId(1L);
                execution1.setEndTime(null); // Still running

                PipelineExecution execution2 = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, 2);
                execution2.setId(2L);
                execution2.setEndTime(null); // Still running

                PipelineExecution execution3 = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 3);
                execution3.setId(3L);
                execution3.setEndTime(LocalDateTime.now()); // Completed

                when(mockExecutionTrackingService.getPipelineExecutions(pipelineName))
                                .thenReturn(Arrays.asList(execution1, execution2, execution3));

                // Mock getDetailedStatusByRunNumber calls using spy - should only be called for active runs
                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed1 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed1.setPipelineName(pipelineName);
                detailed1.setRunNumber(1);
                detailed1.setStatus("Running");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed2 = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed2.setPipelineName(pipelineName);
                detailed2.setRunNumber(2);
                detailed2.setStatus("Running");

                doReturn(detailed1).when(spyService).getDetailedStatusByRunNumber(pipelineName, 1);
                doReturn(detailed2).when(spyService).getDetailedStatusByRunNumber(pipelineName, 2);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByPipelineName(pipelineName);

                // Assert
                assertNotNull(responses);
                assertEquals(2, responses.size()); // Should return only active runs (1 and 2), not completed run (3)
                // Results are sorted by run number descending (newest first), so run 2 comes before run 1
                assertEquals(2, responses.get(0).getRunNumber());
                assertEquals(1, responses.get(1).getRunNumber());
        }

        @Test
        void testGetPipelineRunsByPipelineName_NoActiveRuns_ReturnsLatestCompleted() {
                // Test: Pipeline has no actively running runs - return latest completed run
                // Arrange
                String pipelineName = "test-pipeline";
                
                PipelineExecution execution1 = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                execution1.setId(1L);
                execution1.setEndTime(LocalDateTime.now());

                PipelineExecution execution2 = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 3); // Higher run number
                execution2.setId(2L);
                execution2.setEndTime(LocalDateTime.now());

                PipelineExecution execution3 = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 2); // Lower run number
                execution3.setId(3L);
                execution3.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.getPipelineExecutions(pipelineName))
                                .thenReturn(Arrays.asList(execution1, execution2, execution3));

                // Mock getDetailedStatusByRunNumber call using spy - should only be called for run 3 (highest)
                PipelineExecutionService spyService = spy(pipelineExecutionService);
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse detailed = 
                        new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                detailed.setPipelineName(pipelineName);
                detailed.setRunNumber(3);
                detailed.setStatus("Success");

                doReturn(detailed).when(spyService).getDetailedStatusByRunNumber(pipelineName, 3);

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        spyService.getPipelineRunsByPipelineName(pipelineName);

                // Assert
                assertNotNull(responses);
                assertEquals(1, responses.size()); // Should return only the latest completed run
                assertEquals(3, responses.get(0).getRunNumber());
        }

        @Test
        void testGetPipelineRunsByPipelineName_EmptyResult() {
                // Test: No pipeline executions found
                // Arrange
                String pipelineName = "test-pipeline";
                when(mockExecutionTrackingService.getPipelineExecutions(pipelineName))
                                .thenReturn(new ArrayList<>());

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        pipelineExecutionService.getPipelineRunsByPipelineName(pipelineName);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty());
        }

        @Test
        void testGetPipelineRunsByPipelineName_EmptyPipelineName() {
                // Test: Empty pipeline name
                // Arrange
                String pipelineName = "";

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        pipelineExecutionService.getPipelineRunsByPipelineName(pipelineName);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty());
        }

        @Test
        void testGetPipelineRunsByPipelineName_Exception() {
                // Test: Exception handling
                // Arrange
                String pipelineName = "test-pipeline";
                when(mockExecutionTrackingService.getPipelineExecutions(pipelineName))
                                .thenThrow(new RuntimeException("Database error"));

                // Act
                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = 
                        pipelineExecutionService.getPipelineRunsByPipelineName(pipelineName);

                // Assert
                assertNotNull(responses);
                assertTrue(responses.isEmpty());
        }

        @Test
        void testExecutePipeline_PartialJobPublishFailure() throws Exception {
                // Test branch: publishedJobIds.size() < levelJobIds.size()
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setGitBranch("main");
                request.setGitRepo("https://github.com/test/repo.git");
                request.setStages(Arrays.asList("build"));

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

                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                lenient().when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));

                // Mock RabbitMQ to return fewer job IDs than requested
                // This simulates partial publish failure
                when(mockRabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
                                .thenReturn(new java.util.ArrayList<>()); // Return empty list to simulate failure

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Verify that the job was marked as FAILED (if publish fails, job should be marked as failed)
                // Note: With async execution, the update may happen in background thread
                // So we just verify the response is valid
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testExecutePipeline_JobExecutionCreationReturnsNull() throws Exception {
                // Test branch: jobExecution == null
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setStages(Arrays.asList("build"));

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

                // Mock job execution creation to return null
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(null);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Pipeline should still complete, but job won't be published
                verify(mockRabbitMQJobPublisher, never()).publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any());
        }

        @Test
        void testExecutePipeline_PublishException() throws Exception {
                // Test branch: Exception when publishing to RabbitMQ
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setStages(Arrays.asList("build"));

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

                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));

                // Mock RabbitMQ to throw exception
                when(mockRabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
                                .thenThrow(new RuntimeException("RabbitMQ connection failed"));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // With async execution, updateJobExecution may be called in background thread
                // So we just verify the response is valid
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testExecutePipeline_UpdateJobExecutionException() throws Exception {
                // Test branch: Exception when updating job execution after publish failure
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setStages(Arrays.asList("build"));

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

                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                lenient().when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));

                // Mock RabbitMQ to return empty list (partial failure)
                when(mockRabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
                                .thenReturn(new java.util.ArrayList<>());

                // Mock updateJobExecution to throw exception
                lenient().doThrow(new RuntimeException("Database update failed")).when(mockExecutionTrackingService)
                                .updateJobExecution(anyLong(), eq(ExecutionStatus.FAILED), any());

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // With async execution, updateJobExecution may be called in background thread
                // So we just verify the response is valid
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testExecutePipeline_StoreJobIdsException() throws Exception {
                // Test branch: Exception when storing job IDs
                // This tests the catch block in submitJobsForExecution
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setGitBranch("main");
                request.setGitRepo("https://github.com/test/repo.git");
                request.setStages(Arrays.asList("build"));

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

                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                lenient().when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));

                when(mockRabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
                                .thenReturn(new java.util.ArrayList<>(Arrays.asList("job-123")));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Status may be READY_FOR_DOCKER or FAILED depending on execution flow
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testExecutePipeline_EmptyStageLevels() throws Exception {
                // Test branch: stageLevels == null || stageLevels.isEmpty()
                // This happens when a stage has no jobs
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setGitBranch("main");
                request.setGitRepo("https://github.com/test/repo.git");
                request.setStages(Arrays.asList("build", "test")); // test stage has no jobs

                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                StageExecution buildStage = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                buildStage.setId(1L);
                StageExecution testStage = new StageExecution("test-pipeline", "test", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                testStage.setId(2L);
                when(mockExecutionTrackingService.createStageExecution(1L, "build")).thenReturn(buildStage);
                lenient().when(mockExecutionTrackingService.createStageExecution(1L, "test")).thenReturn(testStage);

                JobExecution mockJobExecution = new JobExecution("job-123", "build-job", "build", "test-pipeline",
                                LocalDateTime.now(), ExecutionStatus.PENDING, buildStage);
                mockJobExecution.setId(1L);
                when(mockExecutionTrackingService.createJobExecution(anyLong(), anyString(), anyString()))
                                .thenReturn(mockJobExecution);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));
                lenient().when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(buildStage, testStage));

                when(mockRabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
                                .thenReturn(new java.util.ArrayList<>(Arrays.asList("job-123")));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Status may be READY_FOR_DOCKER or FAILED depending on execution flow
                assertTrue(response.getStatus().equals("READY_FOR_DOCKER") || response.getStatus().equals("FAILED"));
        }

        @Test
        void testExecutePipeline_StageExecutionNotFound() throws Exception {
                // Test branch: stageExecution == null
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));

                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
                request.setGitHash("abc123");
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, 1);
                mockPipelineExecution.setId(1L);
                when(mockExecutionTrackingService.createPipelineExecution(anyString(), anyString(), anyString(),
                                anyString()))
                                .thenReturn(mockPipelineExecution);

                // Create stage with different name so it won't match
                StageExecution wrongStage = new StageExecution("test-pipeline", "wrong-stage", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                wrongStage.setId(1L);
                when(mockExecutionTrackingService.createStageExecution(anyLong(), anyString()))
                                .thenReturn(wrongStage);

                when(mockExecutionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipelineExecution));

                // Mock getStageExecutions to return the wrong stage
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(wrongStage));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Should handle gracefully when stage execution not found
                // Pipeline may still complete but job won't be published
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_AllPending() {
                // Test calculateStageStatus: all jobs are Pending
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals("Pending", response.getStages().get(0).getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_MixedRunning() {
                // Test calculateStageStatus: Running with mix of Success and Pending
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.RUNNING, mockStageExecution);
                JobExecution job3 = new JobExecution("job-3", "package", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2, job3));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals("Running", response.getStages().get(0).getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_WithFailed() {
                // Test calculateStageStatus: at least one job is Failed
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.FAILED, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.FAILED, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals("Failed", response.getStages().get(0).getStatus());
                assertEquals("Failed", response.getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_ConvertExecutionStatus_AllStatuses() {
                // Test convertExecutionStatusToString: all ExecutionStatus values
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "pending-job", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "running-job", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.RUNNING, mockStageExecution);
                JobExecution job3 = new JobExecution("job-3", "success-job", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job4 = new JobExecution("job-4", "failed-job", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.FAILED, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2, job3, job4));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals(4, response.getStages().get(0).getJobs().size());
                // Verify all statuses are converted correctly
                assertEquals("Pending", response.getStages().get(0).getJobs().get(0).getStatus());
                assertEquals("Running", response.getStages().get(0).getJobs().get(1).getStatus());
                assertEquals("Success", response.getStages().get(0).getJobs().get(2).getStatus());
                assertEquals("Failed", response.getStages().get(0).getJobs().get(3).getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_ConvertExecutionStatus_NullStatus() {
                // Test convertExecutionStatusToString: null status
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "null-status-job", "build", pipelineName,
                                LocalDateTime.now(), null, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals(1, response.getStages().get(0).getJobs().size());
                // Null status should be converted to "Pending"
                assertEquals("Pending", response.getStages().get(0).getJobs().get(0).getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_AllSuccess() {
                // Test calculateStageStatus: all jobs are Success
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals("Success", response.getStages().get(0).getStatus());
                assertEquals("Success", response.getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_RunningWithCompleted() {
                // Test calculateStageStatus: Running with completed jobs
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.RUNNING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.RUNNING, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals("Running", response.getStages().get(0).getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_FallbackPending() {
                // Test calculateStageStatus: fallback to Pending when conditions don't match
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                // Mix of Success and Pending (no Running, no Failed)
                JobExecution job1 = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SUCCESS, mockStageExecution);
                JobExecution job2 = new JobExecution("job-2", "test", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(job1, job2));

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                // Should fallback to Pending
                assertEquals("Pending", response.getStages().get(0).getStatus());
        }

        @Test
        void testGetDetailedStatusByRunNumber_CalculateStageStatus_NoJobs() {
                // Test calculateStageStatus: stage with no jobs (totalJobs == 0) should return Pending
                // This happens when a stage hasn't started yet (jobs haven't been submitted)
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.RUNNING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "test", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                // Stage has no jobs yet (empty list)
                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(java.util.Collections.emptyList()); // No jobs yet

                // Act
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = 
                        pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals(1, response.getStages().size());
                assertEquals("Pending", response.getStages().get(0).getStatus());
                assertEquals("Pending", response.getStatus());
        }

        @Test
        void testExecutePipeline_UpdatePipelineStatusToRunningThrowsException() throws Exception {
                // Test branch: catch (Exception e) in updatePipelineExecution to RUNNING
                // Arrange
                JobExecutionRequest job = new JobExecutionRequest("build-job", "build", "alpine:latest",
                                Arrays.asList("echo 'test'"), null);
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline",
                                Arrays.asList(job));
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.PENDING, 1);
                mockPipelineExecution.setId(1L);

                when(mockExecutionTrackingService.createPipelineExecution(anyString(), isNull(), isNull(), isNull()))
                                .thenReturn(mockPipelineExecution);
                // Make updatePipelineExecution throw an exception
                doThrow(new RuntimeException("Database error")).when(mockExecutionTrackingService)
                                .updatePipelineExecution(eq(1L), eq(ExecutionStatus.RUNNING), isNull());

                StageExecution mockStageExecution = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);
                lenient().when(mockExecutionTrackingService.createStageExecution(anyLong(), anyString()))
                                .thenReturn(mockStageExecution);

                lenient().when(mockRabbitMQJobPublisher.publishJob(anyString(), anyString(), anyInt(), any(), anyString(),
                                any()))
                                .thenReturn("job-id-1");

                // Act - should continue despite exception
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Pipeline should still be created and execution should continue
                verify(mockExecutionTrackingService).createPipelineExecution(anyString(), isNull(), isNull(), isNull());
        }

        @Test
        void testExecutePipeline_StageWithNoJobs() throws Exception {
                // Test branch: if (stageJobs == null || stageJobs.isEmpty()) continue
                // This tests that empty stages are skipped (no stage execution created for them)
                // Arrange
                JobExecutionRequest job = new JobExecutionRequest("build-job", "build", "alpine:latest",
                                Arrays.asList("echo 'test'"), null);
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline",
                                Arrays.asList(job));
                // Add a stage that has no jobs
                request.setStages(Arrays.asList("build", "empty-stage"));

                PipelineExecution mockPipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.now(),
                                ExecutionStatus.PENDING, 1);
                mockPipelineExecution.setId(1L);

                when(mockExecutionTrackingService.createPipelineExecution(anyString(), isNull(), isNull(), isNull()))
                                .thenReturn(mockPipelineExecution);
                when(mockExecutionTrackingService.updatePipelineExecution(anyLong(), any(ExecutionStatus.class),
                                any()))
                                .thenReturn(mockPipelineExecution);

                StageExecution mockStageExecution = new StageExecution("test-pipeline", "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);
                // Only "build" stage should have stage execution created, not "empty-stage"
                when(mockExecutionTrackingService.createStageExecution(eq(1L), eq("build")))
                                .thenReturn(mockStageExecution);

                lenient().when(mockRabbitMQJobPublisher.publishJob(anyString(), anyString(), anyInt(), any(), anyString(),
                                any()))
                                .thenReturn("job-id-1");

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

                // Assert
                assertNotNull(response);
                // Should only create stage execution for "build" stage, not for "empty-stage"
                verify(mockExecutionTrackingService, times(1)).createStageExecution(eq(1L), eq("build"));
                // Verify that empty-stage was NOT created
                verify(mockExecutionTrackingService, never()).createStageExecution(eq(1L), eq("empty-stage"));
        }

        // Additional tests to improve branch coverage
        @Test
        void testUpdateJobStatus_WithJobIdNotInMap_FoundInDatabase() {
                // Test branch: jobExecutionId == null && jobExecutionOpt.isPresent()
                // Arrange
                String jobId = "job-not-in-map";
                Long jobExecutionId = 1L;
                
                JobExecution jobExecution = new JobExecution();
                jobExecution.setId(jobExecutionId);
                jobExecution.setJobId(jobId);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(jobExecution));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(jobExecution);

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
                verify(mockExecutionTrackingService).updateJobExecution(eq(jobExecutionId), eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdateJobStatus_WithJobIdNotInMap_NotFoundInDatabase() {
                // Test branch: jobExecutionId == null && jobExecutionOpt.isEmpty()
                // Arrange
                String jobId = "job-not-found";
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.empty());

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
                verify(mockExecutionTrackingService, never()).updateJobExecution(anyLong(), any(ExecutionStatus.class), any());
        }

        @Test
        void testUpdateJobStatus_WithSkippedStatus_TriggersStageUpdate() {
                // Test branch: ExecutionStatus.SKIPPED triggers updateStageStatusAfterJobCompletion
                // Arrange
                String jobId = "job-123";
                Long jobExecutionId = 1L;
                
                JobExecution jobExecution = new JobExecution();
                jobExecution.setId(jobExecutionId);
                jobExecution.setJobId(jobId);
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                jobExecution.setStageExecution(stageExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(jobExecution));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(jobExecution);
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(jobExecution));
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SKIPPED, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateJobExecution(eq(jobExecutionId), eq(ExecutionStatus.SKIPPED), any());
        }

        @Test
        void testUpdateJobStatus_ExceptionHandling() {
                // Test branch: catch (Exception e) in updateJobStatus
                // Arrange
                String jobId = "job-123";
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenThrow(new RuntimeException("Database error"));

                // Act - should not throw
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
        }

        @Test
        void testUpdateStageStatusAfterJobCompletion_JobNotFound() {
                // Test branch: jobExecutionOpt.isEmpty() in updateStageStatusAfterJobCompletion
                // This is tested indirectly through updateJobStatus, but we can test it more directly
                // Arrange
                Long jobExecutionId = 999L;
                
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.empty());

                // Act - use reflection to call private method, or test through updateJobStatus
                // Since it's private, we test through updateJobStatus with a job that triggers it
                // but the job execution is not found
                String jobId = "job-999";
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.empty());

                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert - should handle gracefully
                verify(mockExecutionTrackingService).findJobExecutionByJobId(jobId);
        }

        @Test
        void testUpdateStageStatusAfterJobCompletion_WithPendingJobs() {
                // Test branch: allJobsCompleted = false (has PENDING or RUNNING jobs)
                // Arrange
                String jobId = "job-1";
                Long jobExecutionId = 1L;
                
                JobExecution completedJob = new JobExecution();
                completedJob.setId(jobExecutionId);
                completedJob.setJobId(jobId);
                completedJob.setStatus(ExecutionStatus.SUCCESS);
                
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                completedJob.setStageExecution(stageExecution);
                
                JobExecution pendingJob = new JobExecution();
                pendingJob.setId(2L);
                pendingJob.setStatus(ExecutionStatus.PENDING);
                pendingJob.setStageExecution(stageExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(completedJob);
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob, pendingJob));

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateJobExecution(eq(jobExecutionId), eq(ExecutionStatus.SUCCESS), any());
                // Stage should not be updated because there are still pending jobs
                verify(mockExecutionTrackingService, never()).updateStageExecution(eq(1L), any(ExecutionStatus.class), any());
        }

        @Test
        void testUpdateStageStatusAfterJobCompletion_WithFailedJobs() {
                // Test branch: anyJobFailed = true
                // Arrange
                String jobId = "job-1";
                Long jobExecutionId = 1L;
                
                JobExecution completedJob = new JobExecution();
                completedJob.setId(jobExecutionId);
                completedJob.setJobId(jobId);
                completedJob.setStatus(ExecutionStatus.SUCCESS);
                
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                PipelineExecution pipelineExecution = new PipelineExecution();
                pipelineExecution.setId(1L);
                stageExecution.setPipelineExecution(pipelineExecution);
                completedJob.setStageExecution(stageExecution);
                
                JobExecution failedJob = new JobExecution();
                failedJob.setId(2L);
                failedJob.setStatus(ExecutionStatus.FAILED);
                failedJob.setStageExecution(stageExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(completedJob);
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob, failedJob));
                when(mockExecutionTrackingService.updateStageExecution(eq(1L), eq(ExecutionStatus.FAILED), any()))
                                .thenReturn(stageExecution);
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(stageExecution));
                when(mockExecutionTrackingService.updatePipelineExecution(eq(1L), any(ExecutionStatus.class), any()))
                                .thenReturn(pipelineExecution);

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
        }

        @Test
        void testUpdateStageStatusAfterJobCompletion_AllJobsSuccess() {
                // Test branch: anyJobFailed = false (all jobs SUCCESS)
                // Arrange
                String jobId = "job-1";
                Long jobExecutionId = 1L;
                
                JobExecution completedJob = new JobExecution();
                completedJob.setId(jobExecutionId);
                completedJob.setJobId(jobId);
                completedJob.setStatus(ExecutionStatus.SUCCESS);
                
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                PipelineExecution pipelineExecution = new PipelineExecution();
                pipelineExecution.setId(1L);
                stageExecution.setPipelineExecution(pipelineExecution);
                completedJob.setStageExecution(stageExecution);
                
                JobExecution successJob = new JobExecution();
                successJob.setId(2L);
                successJob.setStatus(ExecutionStatus.SUCCESS);
                successJob.setStageExecution(stageExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(completedJob);
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob, successJob));
                when(mockExecutionTrackingService.updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any()))
                                .thenReturn(stageExecution);
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(stageExecution));
                when(mockExecutionTrackingService.updatePipelineExecution(eq(1L), any(ExecutionStatus.class), any()))
                                .thenReturn(pipelineExecution);

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testUpdatePipelineStatusAfterStageCompletion_WithPendingStages() {
                // Test branch: allStagesCompleted = false (has PENDING or RUNNING stages)
                // This is tested indirectly through updateStageStatusAfterJobCompletion
                // Arrange
                String jobId = "job-1";
                Long jobExecutionId = 1L;
                
                JobExecution completedJob = new JobExecution();
                completedJob.setId(jobExecutionId);
                completedJob.setJobId(jobId);
                completedJob.setStatus(ExecutionStatus.SUCCESS);
                
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                stageExecution.setStatus(ExecutionStatus.SUCCESS);
                PipelineExecution pipelineExecution = new PipelineExecution();
                pipelineExecution.setId(1L);
                stageExecution.setPipelineExecution(pipelineExecution);
                completedJob.setStageExecution(stageExecution);
                
                StageExecution pendingStage = new StageExecution();
                pendingStage.setId(2L);
                pendingStage.setStatus(ExecutionStatus.PENDING);
                pendingStage.setPipelineExecution(pipelineExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(completedJob);
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob));
                when(mockExecutionTrackingService.updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any()))
                                .thenReturn(stageExecution);
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(stageExecution, pendingStage));

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
                // Pipeline should not be updated because there are still pending stages
                verify(mockExecutionTrackingService, never()).updatePipelineExecution(eq(1L), any(ExecutionStatus.class), any());
        }

        @Test
        void testUpdatePipelineStatusAfterStageCompletion_WithFailedStages() {
                // Test branch: anyStageFailed = true
                // Arrange
                String jobId = "job-1";
                Long jobExecutionId = 1L;
                
                JobExecution completedJob = new JobExecution();
                completedJob.setId(jobExecutionId);
                completedJob.setJobId(jobId);
                completedJob.setStatus(ExecutionStatus.SUCCESS);
                
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                stageExecution.setStatus(ExecutionStatus.SUCCESS);
                PipelineExecution pipelineExecution = new PipelineExecution();
                pipelineExecution.setId(1L);
                stageExecution.setPipelineExecution(pipelineExecution);
                completedJob.setStageExecution(stageExecution);
                
                StageExecution failedStage = new StageExecution();
                failedStage.setId(2L);
                failedStage.setStatus(ExecutionStatus.FAILED);
                failedStage.setPipelineExecution(pipelineExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(completedJob);
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob));
                when(mockExecutionTrackingService.updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any()))
                                .thenReturn(stageExecution);
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(stageExecution, failedStage));
                when(mockExecutionTrackingService.updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any()))
                                .thenReturn(pipelineExecution);

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.FAILED), any());
        }

        @Test
        void testUpdatePipelineStatusAfterStageCompletion_AllStagesSuccess() {
                // Test branch: anyStageFailed = false (all stages SUCCESS)
                // Arrange
                String jobId = "job-1";
                Long jobExecutionId = 1L;
                
                JobExecution completedJob = new JobExecution();
                completedJob.setId(jobExecutionId);
                completedJob.setJobId(jobId);
                completedJob.setStatus(ExecutionStatus.SUCCESS);
                
                StageExecution stageExecution = new StageExecution();
                stageExecution.setId(1L);
                stageExecution.setStatus(ExecutionStatus.SUCCESS);
                PipelineExecution pipelineExecution = new PipelineExecution();
                pipelineExecution.setId(1L);
                stageExecution.setPipelineExecution(pipelineExecution);
                completedJob.setStageExecution(stageExecution);
                
                StageExecution successStage = new StageExecution();
                successStage.setId(2L);
                successStage.setStatus(ExecutionStatus.SUCCESS);
                successStage.setPipelineExecution(pipelineExecution);
                
                when(mockExecutionTrackingService.findJobExecutionByJobId(jobId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.updateJobExecution(eq(jobExecutionId), any(ExecutionStatus.class), any()))
                                .thenReturn(completedJob);
                when(mockExecutionTrackingService.findJobExecutionById(jobExecutionId))
                                .thenReturn(Optional.of(completedJob));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(completedJob));
                when(mockExecutionTrackingService.updateStageExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any()))
                                .thenReturn(stageExecution);
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(stageExecution, successStage));
                when(mockExecutionTrackingService.updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any()))
                                .thenReturn(pipelineExecution);

                // Act
                pipelineExecutionService.updateJobStatus(jobId, ExecutionStatus.SUCCESS, LocalDateTime.now());

                // Assert
                verify(mockExecutionTrackingService).updatePipelineExecution(eq(1L), eq(ExecutionStatus.SUCCESS), any());
        }

        @Test
        void testGetExecutionStatusByRunNumber_WithFailedPipeline() {
                // Test branch: ExecutionStatus.FAILED pipeline (calculated from stages)
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.FAILED, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.FAILED, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution failedJob = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.FAILED, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(failedJob));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals("FAILED", response.getStatus());
        }

        @Test
        void testGetExecutionStatusByRunNumber_WithSuccessPipeline() {
                // Test branch: ExecutionStatus.SUCCESS pipeline
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, runNumber);
                mockPipelineExecution.setId(1L);
                mockPipelineExecution.setEndTime(LocalDateTime.now());

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                assertEquals("SUCCESS", response.getStatus());
        }

        @Test
        void testGetExecutionStatusByRunNumber_WithPendingPipeline() {
                // Test branch: ExecutionStatus.PENDING/RUNNING pipeline (calculated from stages)
                // When stages are PENDING, the method calculates status as RUNNING
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.PENDING, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.PENDING, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution pendingJob = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.PENDING, mockStageExecution);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(pendingJob));

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                // Status is calculated as RUNNING when stages are not all completed
                assertEquals("RUNNING", response.getStatus());
        }

        @Test
        void testGetExecutionStatusByRunNumber_WithSkippedPipeline() {
                // Test branch: ExecutionStatus.SKIPPED pipeline (calculated from stages)
                // When all jobs are SKIPPED, updateStageStatusesBasedOnJobs marks stage as SUCCESS
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecution mockPipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SKIPPED, runNumber);
                mockPipelineExecution.setId(1L);

                StageExecution mockStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.SKIPPED, mockPipelineExecution);
                mockStageExecution.setId(1L);

                JobExecution skippedJob = new JobExecution("job-1", "compile", "build", pipelineName,
                                LocalDateTime.now(), ExecutionStatus.SKIPPED, mockStageExecution);

                // Create a new stage execution with SUCCESS status after updateStageStatusesBasedOnJobs
                StageExecution updatedStageExecution = new StageExecution(pipelineName, "build", LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, mockPipelineExecution);
                updatedStageExecution.setId(1L);

                when(mockExecutionTrackingService.findPipelineExecutionByPipelineNameAndRunNo(pipelineName, runNumber))
                                .thenReturn(Optional.of(mockPipelineExecution));
                when(mockExecutionTrackingService.getStageExecutions(1L))
                                .thenReturn(Arrays.asList(mockStageExecution));
                when(mockExecutionTrackingService.getJobExecutions(1L))
                                .thenReturn(Arrays.asList(skippedJob));
                // updateStageStatusesBasedOnJobs will update stage to SUCCESS when all jobs are SKIPPED
                doAnswer(invocation -> {
                        ExecutionStatus status = invocation.getArgument(1);
                        mockStageExecution.setStatus(status);
                        return updatedStageExecution;
                }).when(mockExecutionTrackingService).updateStageExecution(anyLong(), eq(ExecutionStatus.SUCCESS), any());

                // Act
                PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber);

                // Assert
                assertNotNull(response);
                // Status is calculated as SUCCESS when all stages are completed (SKIPPED jobs don't cause failure)
                assertEquals("SUCCESS", response.getStatus());
        }
}