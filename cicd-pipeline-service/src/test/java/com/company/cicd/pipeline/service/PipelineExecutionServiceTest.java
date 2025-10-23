package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.service.RabbitMQJobPublisher;
import com.company.cicd.pipeline.service.JobExecutorServiceClient;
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
}