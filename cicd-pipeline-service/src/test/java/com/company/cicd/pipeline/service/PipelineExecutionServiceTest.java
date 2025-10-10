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
    private JobExecutorClient mockJobExecutorClient;

    @BeforeEach
    void setUp() {
        pipelineExecutionService = new PipelineExecutionService(mockJobExecutorClient);
    }

    @Test
    void testExecutePipeline_Success() throws Exception {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("build-job", "build", "alpine:latest", 
                Arrays.asList("echo 'test'"), null)
        );
        
        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
        
        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class)))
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
        verify(mockJobExecutorClient, timeout(5000)).submitJob(any(JobExecutionRequest.class));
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
        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", Arrays.asList());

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
                Arrays.asList("echo 'test'"), null)
        );
        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
        
        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class)))
            .thenReturn("job-id-123");
        
        // Execute pipeline to create a response
        PipelineExecutionResponse createdResponse = pipelineExecutionService.executePipeline(request);
        String executionId = createdResponse.getExecutionId();

        // Act
        PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);

        // Assert
        assertNotNull(response);
        assertEquals(executionId, response.getExecutionId());
        assertEquals("PENDING", response.getStatus()); // Initial status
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
                Arrays.asList("test"), Arrays.asList("build-job"))
        );
        
        PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);
        
        // Mock job executor client
        when(mockJobExecutorClient.submitJob(any(JobExecutionRequest.class)))
            .thenReturn("job-id-123");

        // Act
        PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);

        // Assert
        assertNotNull(response);
        assertEquals("PENDING", response.getStatus());
        assertNotNull(response.getOrderedJobs());
        assertEquals(3, response.getOrderedJobs().size());
        
        // Verify job ordering: build-job should come first (no dependencies)
        assertEquals("build-job", response.getOrderedJobs().get(0).getJobName());
        // test-job and deploy-job can be in any order after build-job
        assertTrue(response.getOrderedJobs().get(1).getJobName().equals("test-job") || 
                  response.getOrderedJobs().get(1).getJobName().equals("deploy-job"));
        assertTrue(response.getOrderedJobs().get(2).getJobName().equals("test-job") || 
                  response.getOrderedJobs().get(2).getJobName().equals("deploy-job"));
    }
}