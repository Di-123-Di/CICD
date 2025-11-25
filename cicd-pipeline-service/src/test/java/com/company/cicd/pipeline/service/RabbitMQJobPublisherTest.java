package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.config.PipelineRabbitMQConfig;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.JobStatus;
import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RabbitMQJobPublisherTest {

        @Mock
        private RabbitTemplate rabbitTemplate;

        private RabbitMQJobPublisher rabbitMQJobPublisher;

        @BeforeEach
        void setUp() {
                rabbitMQJobPublisher = new RabbitMQJobPublisher(rabbitTemplate, "http://localhost:8082/job-executor");
        }

        @Test
        void testPublishJobs_Success() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                List<JobExecutionRequest> jobs = createTestJobs();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When
                List<String> result = rabbitMQJobPublisher.publishJobs(executionId, pipelineName, runNumber,
                                jobs, workingDirectory, gitMetadata);

                // Then
                assertNotNull(result);
                assertEquals(2, result.size());
                verify(rabbitTemplate, times(2)).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJobs_WithNullGitMetadata() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                List<JobExecutionRequest> jobs = createTestJobs();
                String workingDirectory = "/workspace";

                // When
                List<String> result = rabbitMQJobPublisher.publishJobs(executionId, pipelineName, runNumber,
                                jobs, workingDirectory, null);

                // Then
                assertNotNull(result);
                assertEquals(2, result.size());
                verify(rabbitTemplate, times(2)).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJob_Success() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then
                assertNotNull(result);
                verify(rabbitTemplate).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJob_WithNullWorkingDirectory() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, null, gitMetadata);

                // Then
                assertNotNull(result);
                verify(rabbitTemplate).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJob_WithEmptyWorkingDirectory() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, "", gitMetadata);

                // Then
                assertNotNull(result);
                verify(rabbitTemplate).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJob_WithNullGitMetadata() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, null);

                // Then
                assertNotNull(result);
                verify(rabbitTemplate).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJob_WithNullNeeds() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                jobRequest.setNeeds(null);
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then
                assertNotNull(result);
                verify(rabbitTemplate).convertAndSend(
                                eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                any(RabbitMQJobPublisher.JobMessage.class));
        }

        @Test
        void testPublishJob_ExceptionHandling() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                                .convertAndSend(eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                                any(RabbitMQJobPublisher.JobMessage.class));

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then
                assertNull(result);
        }

        @Test
        void testGetJobStatus() {
                // Given
                String jobId = "job-123";

                // When
                JobStatus.Status result = rabbitMQJobPublisher.getJobStatus(jobId);

                // Then
                assertNull(result); // No job status set yet
        }

        @Test
        void testGetJobStatuses() {
                // Given
                String executionId = "exec-123";

                // When
                Map<String, JobStatus.Status> result = rabbitMQJobPublisher.getJobStatuses(executionId);

                // Then
                assertNotNull(result);
                assertTrue(result.isEmpty());
        }

        @Test
        void testIsReady() {
                // When
                boolean result = rabbitMQJobPublisher.isReady();

                // Then
                assertTrue(result);
        }

        @Test
        void testProcessJobStatusMessage_Success() {
                // Given
                Map<String, Object> statusMessage = new HashMap<>();
                statusMessage.put("jobId", "job-123");
                statusMessage.put("status", "SUCCESS");

                // When
                boolean result = rabbitMQJobPublisher.processJobStatusMessage(statusMessage);

                // Then
                assertTrue(result);
        }

        @Test
        void testProcessJobStatusMessage_WithNullStatus() {
                // Given
                Map<String, Object> statusMessage = new HashMap<>();
                statusMessage.put("jobId", "job-123");
                statusMessage.put("status", null);

                // When
                boolean result = rabbitMQJobPublisher.processJobStatusMessage(statusMessage);

                // Then
                assertFalse(result);
        }

        @Test
        void testProcessJobStatusMessage_WithInvalidStatus() {
                // Given
                Map<String, Object> statusMessage = new HashMap<>();
                statusMessage.put("jobId", "job-123");
                statusMessage.put("status", "INVALID_STATUS");

                // When
                boolean result = rabbitMQJobPublisher.processJobStatusMessage(statusMessage);

                // Then
                assertFalse(result);
        }

        @Test
        void testProcessJobStatusMessage_WithNullJobId() {
                // Given
                Map<String, Object> statusMessage = new HashMap<>();
                statusMessage.put("jobId", null);
                statusMessage.put("status", "SUCCESS");

                // When
                boolean result = rabbitMQJobPublisher.processJobStatusMessage(statusMessage);

                // Then
                assertFalse(result);
        }

        @Test
        void testProcessJobStatusMessage_WithNonMapMessage() {
                // Given
                String statusMessage = "invalid message";

                // When
                boolean result = rabbitMQJobPublisher.processJobStatusMessage(statusMessage);

                // Then
                assertFalse(result);
        }

        @Test
        void testProcessJobStatusMessage_WithNullMessage() {
                // When
                boolean result = rabbitMQJobPublisher.processJobStatusMessage(null);

                // Then
                assertFalse(result);
        }

        @Test
        void testMarkStageAsFailed() {
                // Given
                String pipelineName = "test-pipeline";
                String stage = "build";

                // When
                rabbitMQJobPublisher.markStageAsFailed(pipelineName, stage);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.markStageAsFailed(pipelineName, stage));
        }

        @Test
        void testMarkPipelineAsFailed() {
                // Given
                String pipelineName = "test-pipeline";

                // When
                rabbitMQJobPublisher.markPipelineAsFailed(pipelineName);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.markPipelineAsFailed(pipelineName));
        }

        @Test
        void testClearPipelineFailureTracking() {
                // Given
                String pipelineName = "test-pipeline";

                // When
                rabbitMQJobPublisher.clearPipelineFailureTracking(pipelineName);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.clearPipelineFailureTracking(pipelineName));
        }

        @Test
        void testUpdateJobStatus() {
                // Given
                String jobId = "job-123";
                JobStatus.Status status = JobStatus.Status.SUCCESS;
                String stage = "build";
                String pipelineName = "test-pipeline";

                // When
                rabbitMQJobPublisher.updateJobStatus(jobId, status, stage, pipelineName);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.updateJobStatus(jobId, status, stage, pipelineName));
        }

        @Test
        void testUpdateJobStatus_WithFailedStatus() {
                // Given
                String jobId = "job-123";
                JobStatus.Status status = JobStatus.Status.FAILED;
                String stage = "build";
                String pipelineName = "test-pipeline";

                // When
                rabbitMQJobPublisher.updateJobStatus(jobId, status, stage, pipelineName);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.updateJobStatus(jobId, status, stage, pipelineName));
        }

        @Test
        void testUpdateJobStatus_WithNullStage() {
                // Given
                String jobId = "job-123";
                JobStatus.Status status = JobStatus.Status.SUCCESS;
                String pipelineName = "test-pipeline";

                // When
                rabbitMQJobPublisher.updateJobStatus(jobId, status, null, pipelineName);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.updateJobStatus(jobId, status, null, pipelineName));
        }

        @Test
        void testUpdateJobStatus_WithNullPipelineName() {
                // Given
                String jobId = "job-123";
                JobStatus.Status status = JobStatus.Status.SUCCESS;
                String stage = "build";

                // When
                rabbitMQJobPublisher.updateJobStatus(jobId, status, stage, null);

                // Then
                // The method should not throw exceptions
                assertDoesNotThrow(() -> rabbitMQJobPublisher.updateJobStatus(jobId, status, stage, null));
        }

        @Test
        void testPublishJobsWithIds_MismatchedCounts() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                List<JobExecutionRequest> jobs = createTestJobs(); // 2 jobs
                List<String> jobIds = List.of("job-1"); // Only 1 ID
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When
                List<String> result = rabbitMQJobPublisher.publishJobsWithIds(executionId, pipelineName, runNumber,
                                jobs, jobIds, workingDirectory, gitMetadata);

                // Then
                assertTrue(result.isEmpty());
                // When jobs/IDs mismatch, nothing is published
        }

        @Test
        void testPublishJob_WithEarlyTermination_FailedPipeline() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mark pipeline as failed
                rabbitMQJobPublisher.markPipelineAsFailed(pipelineName);

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then
                assertNotNull(result);
                // Job should be marked as skipped (due to early termination), not published to
                // RabbitMQ
                assertEquals(JobStatus.Status.SKIPPED, rabbitMQJobPublisher.getJobStatus(result));
        }

        @Test
        void testPublishJob_WithEarlyTermination_FailedStage() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mark stage as failed
                rabbitMQJobPublisher.markStageAsFailed(pipelineName, jobRequest.getStage());

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then
                assertNotNull(result);
                // Job should be marked as skipped (due to early termination), not published to
                // RabbitMQ
                assertEquals(JobStatus.Status.SKIPPED, rabbitMQJobPublisher.getJobStatus(result));
        }

        @Test
        void testPublishJobWithId_WithEarlyTermination() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String jobId = "job-123";
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mark pipeline as failed
                rabbitMQJobPublisher.markPipelineAsFailed(pipelineName);

                // When
                String result = rabbitMQJobPublisher.publishJobWithId(executionId, pipelineName, runNumber,
                                jobRequest, jobId, workingDirectory, gitMetadata);

                // Then
                // publishJobWithId returns null for early termination so
                // PipelineExecutionService can detect
                // and update database status accordingly
                assertNull(result);
                // Job should be marked as skipped (due to early termination), not published to
                // RabbitMQ
                assertEquals(JobStatus.Status.SKIPPED, rabbitMQJobPublisher.getJobStatus(jobId));
        }

        @Test
        void testPublishJob_WithException() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mock RabbitTemplate to throw exception
                doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                                .convertAndSend(eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                                any(RabbitMQJobPublisher.JobMessage.class));

                // When
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then
                assertNull(result);
        }

        @Test
        void testPublishJobWithId_WithException() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String jobId = "job-123";
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mock RabbitTemplate to throw exception
                doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                                .convertAndSend(eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                                any(RabbitMQJobPublisher.JobMessage.class));

                // When
                String result = rabbitMQJobPublisher.publishJobWithId(executionId, pipelineName, runNumber,
                                jobRequest, jobId, workingDirectory, gitMetadata);

                // Then
                assertNull(result);
        }

        @Test
        void testGetJobStatuses_WithValidExecutionId() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                List<JobExecutionRequest> jobs = createTestJobs();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // When - publish jobs first
                List<String> jobIds = rabbitMQJobPublisher.publishJobs(executionId, pipelineName, runNumber,
                                jobs, workingDirectory, gitMetadata);

                // Then - get statuses
                Map<String, JobStatus.Status> statuses = rabbitMQJobPublisher.getJobStatuses(executionId);

                assertNotNull(statuses);
                assertEquals(jobIds.size(), statuses.size());
                // All jobs should have PENDING status
                for (JobStatus.Status status : statuses.values()) {
                        assertEquals(JobStatus.Status.PENDING, status);
                }
        }

        @Test
        void testGetJobStatuses_WithInvalidExecutionId() {
                // When
                Map<String, JobStatus.Status> statuses = rabbitMQJobPublisher.getJobStatuses("non-existent-id");

                // Then
                assertNotNull(statuses);
                assertTrue(statuses.isEmpty());
        }

        @Test
        void testClearPipelineFailureTracking_RemovesFailureFlags() {
                // Given
                String pipelineName = "test-pipeline";

                // Mark pipeline as failed (but not stage)
                rabbitMQJobPublisher.markPipelineAsFailed(pipelineName);

                // Verify publishing is blocked due to pipeline failure
                String executionId = "exec-123";
                Integer runNumber = 1;
                JobExecutionRequest jobRequest = createTestJobRequest();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                String blockedResult = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);
                // Job should be marked as skipped (due to early termination), not published to
                // RabbitMQ
                assertEquals(JobStatus.Status.SKIPPED, rabbitMQJobPublisher.getJobStatus(blockedResult));

                // When - clear tracking
                rabbitMQJobPublisher.clearPipelineFailureTracking(pipelineName);

                // Then - should be able to publish jobs now
                String result = rabbitMQJobPublisher.publishJob(executionId, pipelineName, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                assertNotNull(result);
                // Job should be published (PENDING status) after clearing failure tracking
                assertEquals(JobStatus.Status.PENDING, rabbitMQJobPublisher.getJobStatus(result));
        }

        @Test
        void testClearPipelineFailureTracking_WithNullPipelineName() {
                // When/Then - should not throw exception
                assertDoesNotThrow(() -> rabbitMQJobPublisher.clearPipelineFailureTracking(null));
        }

        @Test
        void testMarkStageAsFailed_WithNullStage() {
                // When/Then - should not throw exception
                assertDoesNotThrow(() -> rabbitMQJobPublisher.markStageAsFailed("test-pipeline", null));
        }

        @Test
        void testMarkPipelineAsFailed_WithNullPipelineName() {
                // When/Then - should not throw exception
                assertDoesNotThrow(() -> rabbitMQJobPublisher.markPipelineAsFailed(null));
        }

        @Test
        void testPublishJobs_WithException() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                List<JobExecutionRequest> jobs = createTestJobs();
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mock RabbitTemplate to throw exception
                doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                                .convertAndSend(eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                                any(RabbitMQJobPublisher.JobMessage.class));

                // When
                List<String> result = rabbitMQJobPublisher.publishJobs(executionId, pipelineName, runNumber,
                                jobs, workingDirectory, gitMetadata);

                // Then - should return empty list but not throw exception
                assertNotNull(result);
                assertTrue(result.isEmpty());
        }

        @Test
        void testPublishJobsWithIds_WithException() {
                // Given
                String executionId = "exec-123";
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                List<JobExecutionRequest> jobs = createTestJobs();
                List<String> jobIds = List.of("job-1", "job-2");
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mock RabbitTemplate to throw exception
                doThrow(new RuntimeException("RabbitMQ error")).when(rabbitTemplate)
                                .convertAndSend(eq(PipelineRabbitMQConfig.JOB_EXCHANGE_NAME),
                                                eq(PipelineRabbitMQConfig.JOB_ROUTING_KEY),
                                                any(RabbitMQJobPublisher.JobMessage.class));

                // When
                List<String> result = rabbitMQJobPublisher.publishJobsWithIds(executionId, pipelineName, runNumber,
                                jobs, jobIds, workingDirectory, gitMetadata);

                // Then - should return empty list but not throw exception
                assertNotNull(result);
                assertTrue(result.isEmpty());
        }

        // Helper methods
        private List<JobExecutionRequest> createTestJobs() {
                List<JobExecutionRequest> jobs = new ArrayList<>();

                JobExecutionRequest job1 = new JobExecutionRequest();
                job1.setJobName("compile");
                job1.setStage("build");
                job1.setImage("openjdk:21");
                job1.setScript(List.of("echo 'Compiling...'"));
                job1.setNeeds(new ArrayList<>());
                jobs.add(job1);

                JobExecutionRequest job2 = new JobExecutionRequest();
                job2.setJobName("test");
                job2.setStage("test");
                job2.setImage("openjdk:21");
                job2.setScript(List.of("echo 'Testing...'"));
                job2.setNeeds(new ArrayList<>());
                jobs.add(job2);

                return jobs;
        }

        private JobExecutionRequest createTestJobRequest() {
                JobExecutionRequest jobRequest = new JobExecutionRequest();
                jobRequest.setJobName("test-job");
                jobRequest.setStage("build");
                jobRequest.setImage("openjdk:21");
                jobRequest.setScript(List.of("echo 'Test script'"));
                jobRequest.setNeeds(new ArrayList<>());
                return jobRequest;
        }

        // Tests for RabbitMQJobPublisher inner classes (from
        // RabbitMQJobPublisherInnerClassesTest)

        @Test
        void testJobMessage_Constructor() {
                String jobId = "job-123";
                String jobName = "test-job";
                String stage = "build";
                String pipelineName = "test-pipeline";
                String image = "openjdk:21";
                List<String> script = List.of("echo 'Hello'");
                List<String> needs = List.of("compile");
                String workingDirectory = "/workspace";
                Map<String, String> volumeMounts = new HashMap<>();
                volumeMounts.put("/host", "/container");
                String executionId = "exec-123";
                Integer runNumber = 1;
                String branch = "main";
                String commit = "abc123";

                RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
                                jobId, jobName, stage, pipelineName, image, script, needs,
                                workingDirectory, volumeMounts, executionId, runNumber, branch, commit, null);

                assertEquals(jobId, jobMessage.getJobId());
                assertEquals(jobName, jobMessage.getJobName());
                assertEquals(stage, jobMessage.getStage());
                assertEquals(pipelineName, jobMessage.getPipelineName());
                assertEquals(image, jobMessage.getImage());
                assertEquals(script, jobMessage.getScript());
                assertEquals(needs, jobMessage.getNeeds());
                assertEquals(workingDirectory, jobMessage.getWorkingDirectory());
                assertEquals(volumeMounts, jobMessage.getVolumeMounts());
                assertEquals(executionId, jobMessage.getExecutionId());
                assertEquals(runNumber, jobMessage.getRunNumber());
                assertEquals(branch, jobMessage.getBranch());
                assertEquals(commit, jobMessage.getCommit());
                assertNull(jobMessage.getArtifacts());
        }

        @Test
        void testJobMessage_WithNullValues() {
                String jobId = "job-123";
                String image = "openjdk:21";
                List<String> script = List.of("echo 'Hello'");

                RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
                                jobId, "test-job", "build", "test-pipeline", image, script, null,
                                null, null, "exec-123", 1, null, null, null);

                assertEquals(jobId, jobMessage.getJobId());
                assertNull(jobMessage.getNeeds());
                assertNull(jobMessage.getWorkingDirectory());
                assertNull(jobMessage.getVolumeMounts());
                assertNull(jobMessage.getBranch());
                assertNull(jobMessage.getCommit());
                assertNull(jobMessage.getArtifacts());
        }

        @Test
        void testGitMetadata_Constructor() {
                String branch = "main";
                String commit = "abc123";
                PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.GITHUB;
                String gitHubUrl = "https://github.com/user/repo";

                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
                                branch, commit, repositoryType, gitHubUrl);

                assertEquals(branch, gitMetadata.getBranch());
                assertEquals(commit, gitMetadata.getCommit());
                assertEquals(repositoryType, gitMetadata.getRepositoryType());
                assertEquals(gitHubUrl, gitMetadata.getGitHubUrl());
        }

        @Test
        void testGitMetadata_WithNullValues() {
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
                                null, null, null, null);

                assertNull(gitMetadata.getBranch());
                assertNull(gitMetadata.getCommit());
                assertNull(gitMetadata.getRepositoryType());
                assertNull(gitMetadata.getGitHubUrl());
        }

        @Test
        void testPipelineSpecificStageFailure_DoesNotAffectOtherPipelines() {
                // Given - two different pipelines with the same stage name
                String pipeline1 = "pipeline-1";
                String pipeline2 = "pipeline-2";
                String stageName = "build"; // Same stage name for both pipelines

                String executionId = "exec-123";
                Integer runNumber = 1;
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                // Mark stage as failed for pipeline1
                rabbitMQJobPublisher.markStageAsFailed(pipeline1, stageName);

                // When - try to publish a job for pipeline2 with the same stage name
                JobExecutionRequest jobRequest = createTestJobRequest();
                jobRequest.setStage(stageName);

                String result = rabbitMQJobPublisher.publishJob(executionId, pipeline2, runNumber,
                                jobRequest, workingDirectory, gitMetadata);

                // Then - pipeline2's job should NOT be blocked (should be PENDING, not FAILED)
                // because the stage failure is pipeline-specific
                assertNotNull(result);
                assertEquals(JobStatus.Status.PENDING, rabbitMQJobPublisher.getJobStatus(result));
        }

        @Test
        void testMarkStageAsFailed_WithNullPipelineName() {
                // When/Then - should not throw exception, but may affect other pipelines
                assertDoesNotThrow(() -> rabbitMQJobPublisher.markStageAsFailed(null, "build"));
        }

        @Test
        void testClearPipelineFailureTracking_RemovesOnlySpecificPipelineStages() {
                // Given - two pipelines with stages
                String pipeline1 = "pipeline-1";
                String pipeline2 = "pipeline-2";
                String stageName = "build";

                // Mark stages as failed for both pipelines
                rabbitMQJobPublisher.markStageAsFailed(pipeline1, stageName);
                rabbitMQJobPublisher.markStageAsFailed(pipeline2, stageName);

                // Clear failure tracking for pipeline1 only
                rabbitMQJobPublisher.clearPipelineFailureTracking(pipeline1);

                // When - try to publish jobs for both pipelines
                String executionId = "exec-123";
                Integer runNumber = 1;
                String workingDirectory = "/workspace";
                RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata("main", "abc123",
                                null,
                                null);

                JobExecutionRequest jobRequest1 = createTestJobRequest();
                jobRequest1.setStage(stageName);
                JobExecutionRequest jobRequest2 = createTestJobRequest();
                jobRequest2.setStage(stageName);

                String result1 = rabbitMQJobPublisher.publishJob(executionId, pipeline1, runNumber,
                                jobRequest1, workingDirectory, gitMetadata);
                String result2 = rabbitMQJobPublisher.publishJob(executionId, pipeline2, runNumber,
                                jobRequest2, workingDirectory, gitMetadata);

                // Then - pipeline1 should be able to publish (PENDING), pipeline2 should still
                // be blocked (SKIPPED)
                assertNotNull(result1);
                assertEquals(JobStatus.Status.PENDING, rabbitMQJobPublisher.getJobStatus(result1));

                assertNotNull(result2);
                // Job should be marked as skipped (due to early termination), not published to
                // RabbitMQ
                assertEquals(JobStatus.Status.SKIPPED, rabbitMQJobPublisher.getJobStatus(result2));
        }

        @Test
        void testJobMessage_WithArtifacts() {
                // Given
                String jobId = "job-123";
                String jobName = "test-job";
                String stage = "build";
                String pipelineName = "test-pipeline";
                String image = "openjdk:21";
                List<String> script = List.of("echo 'Hello'");
                List<String> needs = null;
                String workingDirectory = "/workspace";
                Map<String, String> volumeMounts = null;
                String executionId = "exec-123";
                Integer runNumber = 1;
                String branch = "main";
                String commit = "abc123";

                // When
                RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
                                jobId, jobName, stage, pipelineName, image, script, needs,
                                workingDirectory, volumeMounts, executionId, runNumber, branch, commit, null);

                // Then
                assertEquals(jobId, jobMessage.getJobId());
                assertEquals(jobName, jobMessage.getJobName());
                assertEquals(stage, jobMessage.getStage());
                assertEquals(pipelineName, jobMessage.getPipelineName());
                assertEquals(image, jobMessage.getImage());
                assertEquals(script, jobMessage.getScript());
                assertEquals(needs, jobMessage.getNeeds());
                assertEquals(workingDirectory, jobMessage.getWorkingDirectory());
                assertEquals(volumeMounts, jobMessage.getVolumeMounts());
                assertEquals(executionId, jobMessage.getExecutionId());
                assertEquals(runNumber, jobMessage.getRunNumber());
                assertEquals(branch, jobMessage.getBranch());
                assertEquals(commit, jobMessage.getCommit());
                assertNull(jobMessage.getArtifacts());
        }
}
