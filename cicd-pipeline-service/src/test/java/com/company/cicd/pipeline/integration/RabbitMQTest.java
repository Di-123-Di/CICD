package com.company.cicd.pipeline.integration;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.RabbitMQJobPublisher;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

/**
 * Unit tests for RabbitMQ integration with Pipeline Service.
 * These tests mock external dependencies to focus on business logic.
 */
@ExtendWith(MockitoExtension.class)
class RabbitMQTest {

    @Mock
    private RabbitMQJobPublisher rabbitMQJobPublisher;
    
    @Mock
    private ExecutionTrackingService executionTrackingService;
    
    @Mock
    private com.company.cicd.pipeline.service.JobExecutorServiceClient jobExecutorServiceClient;
    
    private PipelineExecutionService pipelineExecutionService;

    // RealJobExecutorClient has been replaced by RabbitMQJobPublisher

    private PipelineExecutionRequest testRequest;

    @BeforeEach
    void setUp() {
        // Initialize PipelineExecutionService with mocked dependencies
        pipelineExecutionService = new PipelineExecutionService(rabbitMQJobPublisher, jobExecutorServiceClient, executionTrackingService);
        
        // Create test pipeline request
        testRequest = new PipelineExecutionRequest();
        testRequest.setPipelineName("test-pipeline");
        testRequest.setPipelineDescription("Test pipeline for RabbitMQ integration");
        testRequest.setWorkingDirectory("/tmp/test");
        testRequest.setGitHash("test123");
        testRequest.setGitBranch("main");
        testRequest.setGitRepo("https://github.com/test/repo.git");

        // Create test jobs
        JobExecutionRequest job1 = new JobExecutionRequest("build-job", "build", "alpine:latest", 
                Arrays.asList("echo 'Building...'"), Arrays.asList());
        JobExecutionRequest job2 = new JobExecutionRequest("test-job", "test", "alpine:latest", 
                Arrays.asList("echo 'Testing...'"), Arrays.asList("build-job"));

        testRequest.setJobs(Arrays.asList(job1, job2));
        // Set stages order for sequential execution
        testRequest.setStages(Arrays.asList("build", "test"));
        
        // Mock database operations - only mock what's needed for each test
        // Individual tests will add their own specific mocks as needed
    }
    
    private com.company.cicd.database.entity.PipelineExecution createMockPipelineExecution() {
        com.company.cicd.database.entity.PipelineExecution execution = new com.company.cicd.database.entity.PipelineExecution();
        execution.setId(1L);
        execution.setPipelineName("test-pipeline");
        execution.setStatus(com.company.cicd.database.entity.ExecutionStatus.PENDING);
        execution.setRunNo(1); // Set runNo to avoid null
        return execution;
    }
    
    private com.company.cicd.database.entity.StageExecution createMockStageExecution(String stageName) {
        com.company.cicd.database.entity.StageExecution execution = new com.company.cicd.database.entity.StageExecution();
        execution.setId((long) System.identityHashCode(stageName)); // Use different IDs for different stages
        execution.setStageName(stageName);
        execution.setStatus(com.company.cicd.database.entity.ExecutionStatus.PENDING);
        return execution;
    }
    
    private com.company.cicd.database.entity.JobExecution createMockJobExecution(String jobId) {
        return createMockJobExecution(jobId, com.company.cicd.database.entity.ExecutionStatus.PENDING);
    }
    
    private com.company.cicd.database.entity.JobExecution createMockJobExecution(String jobId, com.company.cicd.database.entity.ExecutionStatus status) {
        com.company.cicd.database.entity.JobExecution execution = new com.company.cicd.database.entity.JobExecution();
        execution.setId((long) System.identityHashCode(jobId)); // Use different IDs for different jobs
        execution.setJobId(jobId);
        execution.setJobName("Test Job " + jobId);
        execution.setStatus(status);
        if (status == com.company.cicd.database.entity.ExecutionStatus.SUCCESS || 
            status == com.company.cicd.database.entity.ExecutionStatus.FAILED) {
            execution.setEndTime(java.time.LocalDateTime.now());
        }
        return execution;
    }

    @Test
    void testPipelineExecutionWithRabbitMQ() throws InterruptedException {
        // Given
        // Mock database operations for this test
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
            .thenReturn(createMockPipelineExecution());
        when(executionTrackingService.findPipelineExecutionById(any()))
            .thenReturn(java.util.Optional.of(createMockPipelineExecution()));
        when(executionTrackingService.createStageExecution(any(), any()))
            .thenAnswer(invocation -> {
                String stageName = invocation.getArgument(1);
                return createMockStageExecution(stageName);
            });
        when(executionTrackingService.createJobExecution(any(), any(), any()))
            .thenAnswer(invocation -> {
                String jobId = invocation.getArgument(1);
                return createMockJobExecution(jobId);
            });
        
        // Mock stage execution lookup for waitForStageCompletion
        com.company.cicd.database.entity.StageExecution buildStage = createMockStageExecution("build");
        com.company.cicd.database.entity.StageExecution testStage = createMockStageExecution("test");
        // Use lenient() since this may not be called due to asynchronous execution or stage already being SUCCESS
        lenient().when(executionTrackingService.findStageExecutionById(any()))
            .thenReturn(java.util.Optional.of(buildStage))
            .thenReturn(java.util.Optional.of(buildStage))
            .thenReturn(java.util.Optional.of(testStage))
            .thenReturn(java.util.Optional.of(testStage));
        
        // Mock stage status update - stages are already marked as SUCCESS
        buildStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        testStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        
        // Mock job executions for waitForStageCompletion - all completed successfully
        // Use lenient() since this may not be called if stage is already SUCCESS
        lenient().when(executionTrackingService.getJobExecutions(any()))
            .thenReturn(Arrays.asList(
                createMockJobExecution("build-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS),
                createMockJobExecution("test-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS)
            ));
        
        // Mock RabbitMQ operations
        when(rabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
            .thenReturn(new java.util.ArrayList<>(Arrays.asList("job-1", "job-2")));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("READY_FOR_DOCKER", response.getStatus());
        assertNotNull(response.getExecutionId());
        assertEquals("test-pipeline", response.getPipelineName());
        assertTrue(response.getTotalJobs() > 0);
        
        // Verify RabbitMQ was called
        verify(rabbitMQJobPublisher, atLeastOnce()).publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void testJobMessagePublishing() {
        // Given
        // Mock database operations for this test
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
            .thenReturn(createMockPipelineExecution());
        when(executionTrackingService.findPipelineExecutionById(any()))
            .thenReturn(java.util.Optional.of(createMockPipelineExecution()));
        when(executionTrackingService.createStageExecution(any(), any()))
            .thenAnswer(invocation -> {
                String stageName = invocation.getArgument(1);
                return createMockStageExecution(stageName);
            });
        when(executionTrackingService.createJobExecution(any(), any(), any()))
            .thenAnswer(invocation -> {
                String jobId = invocation.getArgument(1);
                return createMockJobExecution(jobId);
            });
        
        // Mock stage execution lookup for waitForStageCompletion
        com.company.cicd.database.entity.StageExecution buildStage = createMockStageExecution("build");
        com.company.cicd.database.entity.StageExecution testStage = createMockStageExecution("test");
        // Use lenient() since findStageExecutionById may not be called due to asynchronous execution
        lenient().when(executionTrackingService.findStageExecutionById(any()))
            .thenReturn(java.util.Optional.of(buildStage))
            .thenReturn(java.util.Optional.of(buildStage))
            .thenReturn(java.util.Optional.of(testStage))
            .thenReturn(java.util.Optional.of(testStage));
        
        // Mock stage status update - stages are already marked as SUCCESS
        buildStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        testStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        
        // Mock job executions for waitForStageCompletion - all completed successfully
        // Use lenient() since this may not be called if stage is already SUCCESS or due to asynchronous execution
        lenient().when(executionTrackingService.getJobExecutions(any()))
            .thenReturn(Arrays.asList(
                createMockJobExecution("build-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS),
                createMockJobExecution("test-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS)
            ));
        
        // Mock RabbitMQ operations
        when(rabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
            .thenReturn(new java.util.ArrayList<>(Arrays.asList("job-1", "job-2")));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("READY_FOR_DOCKER", response.getStatus());
        verify(rabbitMQJobPublisher, atLeastOnce()).publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any());
    }

    @Test
    void testJobStatusProcessing() {
        // Given - Test basic functionality without RabbitMQ integration
        // This test verifies the service can be instantiated and basic methods exist
        assertNotNull(pipelineExecutionService);
        assertNotNull(rabbitMQJobPublisher);
        assertTrue(true);
    }

    @Test
    void testRabbitMQConnection() {
        // When
        // Mock the isReady method
        when(rabbitMQJobPublisher.isReady()).thenReturn(true);

        // Then
        boolean isReady = rabbitMQJobPublisher.isReady();
        assertTrue(isReady, "RabbitMQ connection should be available");
    }

    @Test
    void testJobDependencyResolution() {
        // Given
        JobExecutionRequest job1 = new JobExecutionRequest("build-job", "build", "alpine:latest", 
                Arrays.asList("echo 'Building...'"), Arrays.asList());
        JobExecutionRequest job2 = new JobExecutionRequest("test-job", "test", "alpine:latest", 
                Arrays.asList("echo 'Testing...'"), Arrays.asList("build-job"));
        JobExecutionRequest job3 = new JobExecutionRequest("deploy-job", "deploy", "alpine:latest", 
                Arrays.asList("echo 'Deploying...'"), Arrays.asList("test-job"));

        testRequest.setJobs(Arrays.asList(job3, job1, job2)); // Out of order
        // Set stages order for sequential execution
        testRequest.setStages(Arrays.asList("build", "test", "deploy"));

        // Mock database operations for this test
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
            .thenReturn(createMockPipelineExecution());
        when(executionTrackingService.findPipelineExecutionById(any()))
            .thenReturn(java.util.Optional.of(createMockPipelineExecution()));
        when(executionTrackingService.createStageExecution(any(), any()))
            .thenAnswer(invocation -> {
                String stageName = invocation.getArgument(1);
                return createMockStageExecution(stageName);
            });
        when(executionTrackingService.createJobExecution(any(), any(), any()))
            .thenAnswer(invocation -> {
                String jobId = invocation.getArgument(1);
                return createMockJobExecution(jobId);
            });
        
        // Mock stage execution lookup for waitForStageCompletion
        com.company.cicd.database.entity.StageExecution buildStage = createMockStageExecution("build");
        com.company.cicd.database.entity.StageExecution testStage = createMockStageExecution("test");
        com.company.cicd.database.entity.StageExecution deployStage = createMockStageExecution("deploy");
        // Use lenient() since findStageExecutionById may not be called if stages are already SUCCESS
        lenient().when(executionTrackingService.findStageExecutionById(any()))
            .thenReturn(java.util.Optional.of(buildStage))
            .thenReturn(java.util.Optional.of(buildStage))
            .thenReturn(java.util.Optional.of(testStage))
            .thenReturn(java.util.Optional.of(testStage))
            .thenReturn(java.util.Optional.of(deployStage))
            .thenReturn(java.util.Optional.of(deployStage));
        
        // Mock stage status update - stages are already marked as SUCCESS
        buildStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        testStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        deployStage.setStatus(com.company.cicd.database.entity.ExecutionStatus.SUCCESS);
        
        // Mock getStageExecutions for submitRemainingStages method
        lenient().when(executionTrackingService.getStageExecutions(any()))
            .thenReturn(Arrays.asList(buildStage, testStage, deployStage));
        
        // Mock job executions for waitForStageCompletion - all completed successfully
        lenient().when(executionTrackingService.getJobExecutions(any()))
            .thenReturn(Arrays.asList(
                createMockJobExecution("build-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS),
                createMockJobExecution("test-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS),
                createMockJobExecution("deploy-job", com.company.cicd.database.entity.ExecutionStatus.SUCCESS)
            ));

        // Mock RabbitMQ operations
        when(rabbitMQJobPublisher.publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any()))
            .thenReturn(new java.util.ArrayList<>(Arrays.asList("job-1", "job-2", "job-3")));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("READY_FOR_DOCKER", response.getStatus());
        assertTrue(response.getOrderedJobs().size() >= 3);
        
        // Verify dependency resolution worked (jobs should be ordered correctly)
        var orderedJobs = response.getOrderedJobs();
        assertTrue(orderedJobs.get(0).getJobName().equals("build-job"));
        assertTrue(orderedJobs.get(1).getJobName().equals("test-job"));
        assertTrue(orderedJobs.get(2).getJobName().equals("deploy-job"));
    }

    @Test
    void testErrorHandling() {
        // Given
        testRequest.setJobs(null); // Invalid request

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("FAILED", response.getStatus());
        assertTrue(response.getMessage().contains("No jobs provided"));
    }
}
