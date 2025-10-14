package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PipelineExecutionService.
 */
@ExtendWith(MockitoExtension.class)
class PipelineExecutionServiceTest {

    private PipelineExecutionService pipelineExecutionService;

    @Mock
    private RealJobExecutorClient mockJobExecutorClient;

    @BeforeEach
    void setUp() {
        pipelineExecutionService = new PipelineExecutionService(mockJobExecutorClient);
    }

    @Test
    void testExecutePipeline_Success() throws Exception {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
                new JobExecutionRequest("build-job", "build", "alpine:latest",
                        Arrays.asList("echo 'test'"), null));

        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class), isNull()))
                .thenReturn("job-id-123");

        // Act
        PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

        // Assert
        assertNotNull(response);
        assertEquals("PENDING", response.getStatus());
        assertEquals("test-pipeline", response.getPipelineName());
        assertEquals(1, response.getTotalJobs());
        assertNotNull(response.getExecutionId());

        // Verify job executor was called
        verify(mockJobExecutorClient, timeout(5000)).submitJob(any(JobExecutionRequest.class), isNull());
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
        assertNotNull(response.getExecutionId());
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
        assertNotNull(response.getExecutionId());
    }

    @Test
    void testGetExecutionStatus_NotFound() {
        // Arrange
        String executionId = "test-execution-id";
        // No mocking needed - service uses in-memory storage

        // Act
        PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

        // Assert
        assertNull(response);
    }

    @Test
    void testGetExecutionStatus_Found() throws Exception {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
                new JobExecutionRequest("build-job", "build", "alpine:latest",
                        Arrays.asList("echo 'test'"), null));
        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class), isNull()))
                .thenReturn("job-id-123");

        // Execute pipeline to create a response
        PipelineExecutionResponse createdResponse = pipelineExecutionService.executePipeline(request);
        String executionId = createdResponse.getExecutionId();

        // Act - Check initial status
        PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

        // Assert initial status
        assertNotNull(response);
        assertEquals(executionId, response.getExecutionId());
        assertEquals("PENDING", response.getStatus()); // Initial status

        // Wait for async processing to complete
        Thread.sleep(1000);

        // Check status after async processing
        PipelineExecutionResponse updatedResponse = pipelineExecutionService.getExecutionStatus(executionId);
        assertNotNull(updatedResponse);
        assertTrue("READY_FOR_DOCKER".equals(updatedResponse.getStatus()) ||
                "EXECUTING".equals(updatedResponse.getStatus()),
                "Status should be READY_FOR_DOCKER or EXECUTING after async processing, but was: "
                        + updatedResponse.getStatus());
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

        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class), isNull()))
                .thenReturn("job-id-123");

        // Act
        PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

        // Assert initial response
        assertNotNull(response);
        assertEquals("PENDING", response.getStatus());
        assertNull(response.getOrderedJobs()); // orderedJobs not available yet

        // Wait for async processing to complete
        Thread.sleep(1000);

        // Get updated status
        PipelineExecutionResponse updatedResponse = pipelineExecutionService
                .getExecutionStatus(response.getExecutionId());
        assertNotNull(updatedResponse);
        assertTrue("READY_FOR_DOCKER".equals(updatedResponse.getStatus()) ||
                "EXECUTING".equals(updatedResponse.getStatus()),
                "Status should be READY_FOR_DOCKER or EXECUTING, but was: " + updatedResponse.getStatus());
        assertNotNull(updatedResponse.getOrderedJobs());
        assertEquals(3, updatedResponse.getOrderedJobs().size());

        // Verify job ordering: build-job should come first (no dependencies)
        assertEquals("build-job", updatedResponse.getOrderedJobs().get(0).getJobName());
        // test-job and deploy-job can be in any order after build-job
        assertTrue(updatedResponse.getOrderedJobs().get(1).getJobName().equals("test-job") ||
                updatedResponse.getOrderedJobs().get(1).getJobName().equals("deploy-job"));
        assertTrue(updatedResponse.getOrderedJobs().get(2).getJobName().equals("test-job") ||
                updatedResponse.getOrderedJobs().get(2).getJobName().equals("deploy-job"));
    }

    @Test
    void testExecutePipeline_AsyncFlow() throws Exception {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
                new JobExecutionRequest("build-job", "build", "alpine:latest",
                        Arrays.asList("echo 'test'"), null));
        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class), isNull()))
                .thenReturn("job-id-123");

        // Act - Execute pipeline
        PipelineExecutionResponse initialResponse = pipelineExecutionService.executePipeline(request);
        String executionId = initialResponse.getExecutionId();

        // Assert initial response
        assertNotNull(initialResponse);
        assertEquals("PENDING", initialResponse.getStatus());
        assertEquals("Job ordering queued", initialResponse.getMessage());
        assertNull(initialResponse.getOrderedJobs()); // orderedJobs not available initially

        // Wait for async processing to complete
        Thread.sleep(1000);

        // Check status after async processing
        PipelineExecutionResponse finalResponse = pipelineExecutionService.getExecutionStatus(executionId);
        assertNotNull(finalResponse);
        assertTrue("READY_FOR_DOCKER".equals(finalResponse.getStatus()) ||
                "EXECUTING".equals(finalResponse.getStatus()),
                "Status should be READY_FOR_DOCKER or EXECUTING after async processing, but was: "
                        + finalResponse.getStatus());

        // Verify orderedJobs are now available
        assertNotNull(finalResponse.getOrderedJobs());
        assertEquals(1, finalResponse.getOrderedJobs().size());
        assertEquals("build-job", finalResponse.getOrderedJobs().get(0).getJobName());

        // Verify job executor was called
        verify(mockJobExecutorClient, timeout(5000)).submitJob(any(JobExecutionRequest.class), isNull());
    }
}