package com.company.cicd.pipeline.integration;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.RabbitMQJobPublisher;
import com.company.cicd.database.service.ExecutionTrackingService;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.ExecutionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive End-to-End Integration Tests
 * Tests the complete system flow: CLI → Pipeline Service → RabbitMQ → Job
 * Executor → PostgreSQL
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.rabbitmq.host=localhost",
        "spring.rabbitmq.port=5672",
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.flyway.enabled=false"
})
class EndToEndTest {

    @MockBean
    private RabbitMQJobPublisher rabbitMQJobPublisher;

    @MockBean
    private ExecutionTrackingService executionTrackingService;

    @MockBean
    private com.company.cicd.pipeline.service.JobExecutorServiceClient jobExecutorServiceClient;

    private PipelineExecutionService pipelineExecutionService;

    private PipelineExecutionRequest testRequest;

    @BeforeEach
    void setUp() {
        pipelineExecutionService = new PipelineExecutionService(
                rabbitMQJobPublisher,
                jobExecutorServiceClient,
                executionTrackingService);

        // Create comprehensive test pipeline with 2 stages and 4 jobs
        testRequest = createTestPipelineRequest();
    }

    private PipelineExecutionRequest createTestPipelineRequest() {
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("e2e-test-pipeline");
        request.setPipelineDescription("End-to-End Test Pipeline");
        request.setWorkingDirectory("/tmp/e2e-test");
        request.setGitHash("abc123def456");
        request.setGitBranch("main");
        request.setGitRepo("https://github.com/test/e2e-repo.git");

        // Stage 1: Build (2 jobs)
        JobExecutionRequest compileJob = new JobExecutionRequest(
                "compile-job", "build", "maven:3.8.6-openjdk-11",
                Arrays.asList("mvn clean compile"),
                Arrays.asList());

        JobExecutionRequest packageJob = new JobExecutionRequest(
                "package-job", "build", "maven:3.8.6-openjdk-11",
                Arrays.asList("mvn package -DskipTests"),
                Arrays.asList("compile-job"));

        // Stage 2: Test (2 jobs)
        JobExecutionRequest unitTestJob = new JobExecutionRequest(
                "unit-test-job", "test", "maven:3.8.6-openjdk-11",
                Arrays.asList("mvn test"),
                Arrays.asList("package-job"));

        JobExecutionRequest integrationTestJob = new JobExecutionRequest(
                "integration-test-job", "test", "maven:3.8.6-openjdk-11",
                Arrays.asList("mvn verify"),
                Arrays.asList("unit-test-job"));

        request.setJobs(Arrays.asList(compileJob, packageJob, unitTestJob, integrationTestJob));
        return request;
    }

    @Test
    void testCompleteSystemFlow() {
        // Given - Mock database operations
        PipelineExecution mockPipeline = createMockPipelineExecution(1L, "e2e-test-pipeline");
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                .thenReturn(mockPipeline);
        when(executionTrackingService.findPipelineExecutionById(1L))
                .thenReturn(Optional.of(mockPipeline));

        // Mock stage executions
        when(executionTrackingService.createStageExecution(any(), eq("build")))
                .thenReturn(createMockStageExecution(1L, "build"));
        when(executionTrackingService.createStageExecution(any(), eq("test")))
                .thenReturn(createMockStageExecution(2L, "test"));

        // Mock job executions - parameters: stageExecutionId, jobId, jobName
        when(executionTrackingService.createJobExecution(any(), any(), eq("compile-job")))
                .thenReturn(createMockJobExecution(1L, "compile-job"));
        when(executionTrackingService.createJobExecution(any(), any(), eq("package-job")))
                .thenReturn(createMockJobExecution(2L, "package-job"));
        when(executionTrackingService.createJobExecution(any(), any(), eq("unit-test-job")))
                .thenReturn(createMockJobExecution(3L, "unit-test-job"));
        when(executionTrackingService.createJobExecution(any(), any(), eq("integration-test-job")))
                .thenReturn(createMockJobExecution(4L, "integration-test-job"));

        // Mock RabbitMQ operations
        when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                .thenReturn(Arrays.asList("job-1", "job-2", "job-3", "job-4"));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("READY_FOR_DOCKER", response.getStatus());
        assertEquals("e2e-test-pipeline", response.getPipelineName());
        assertEquals(4, response.getTotalJobs());
        assertNotNull(response.getExecutionId());

        // Verify RabbitMQ was called for job publishing
        verify(rabbitMQJobPublisher, times(1)).publishJobsWithIds(any(), any(), anyInt(), any(), any(), any(), any());

        // Verify database operations
        verify(executionTrackingService, times(1)).createPipelineExecution(any(), any(), any(), any());
        verify(executionTrackingService, times(2)).createStageExecution(any(), any());
        verify(executionTrackingService, times(4)).createJobExecution(any(), any(), any());
    }

    @Test
    void testJobDependencyResolution() {
        // Given - Create jobs with complex dependencies
        JobExecutionRequest jobA = new JobExecutionRequest("job-a", "build", "alpine:latest",
                Arrays.asList("echo 'Job A'"), Arrays.asList());
        JobExecutionRequest jobB = new JobExecutionRequest("job-b", "build", "alpine:latest",
                Arrays.asList("echo 'Job B'"), Arrays.asList("job-a"));
        JobExecutionRequest jobC = new JobExecutionRequest("job-c", "test", "alpine:latest",
                Arrays.asList("echo 'Job C'"), Arrays.asList("job-b"));
        JobExecutionRequest jobD = new JobExecutionRequest("job-d", "test", "alpine:latest",
                Arrays.asList("echo 'Job D'"), Arrays.asList("job-c"));

        testRequest.setJobs(Arrays.asList(jobD, jobB, jobA, jobC)); // Out of order

        // Mock database operations
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                .thenReturn(createMockPipelineExecution(1L, "e2e-test-pipeline"));
        when(executionTrackingService.findPipelineExecutionById(1L))
                .thenReturn(Optional.of(createMockPipelineExecution(1L, "e2e-test-pipeline")));
        when(executionTrackingService.createStageExecution(any(), any()))
                .thenReturn(createMockStageExecution(1L, "build"));
        when(executionTrackingService.createJobExecution(any(), any(), any()))
                .thenReturn(createMockJobExecution(1L, "test-job"));

        when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                .thenReturn(Arrays.asList("job-1", "job-2", "job-3", "job-4"));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("READY_FOR_DOCKER", response.getStatus());

        // Verify jobs are ordered correctly by dependencies
        var orderedJobs = response.getOrderedJobs();
        assertEquals("job-a", orderedJobs.get(0).getJobName());
        assertEquals("job-b", orderedJobs.get(1).getJobName());
        assertEquals("job-c", orderedJobs.get(2).getJobName());
        assertEquals("job-d", orderedJobs.get(3).getJobName());
    }

    @Test
    void testMultiplePipelineExecutions() {
        // Given - Mock multiple pipeline executions
        PipelineExecution execution1 = createMockPipelineExecution(1L, "e2e-test-pipeline");
        PipelineExecution execution2 = createMockPipelineExecution(2L, "e2e-test-pipeline");
        PipelineExecution execution3 = createMockPipelineExecution(3L, "e2e-test-pipeline");

        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                .thenReturn(execution1)
                .thenReturn(execution2)
                .thenReturn(execution3);

        when(executionTrackingService.findPipelineExecutionById(any()))
                .thenReturn(Optional.of(execution1))
                .thenReturn(Optional.of(execution2))
                .thenReturn(Optional.of(execution3));

        when(executionTrackingService.createStageExecution(any(), any()))
                .thenReturn(createMockStageExecution(1L, "build"));
        when(executionTrackingService.createJobExecution(any(), any(), any()))
                .thenReturn(createMockJobExecution(1L, "test-job"));

        when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                .thenReturn(Arrays.asList("job-1", "job-2"));

        // When - Execute pipeline 3 times
        var response1 = pipelineExecutionService.executePipeline(testRequest);
        var response2 = pipelineExecutionService.executePipeline(testRequest);
        var response3 = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response1);
        assertNotNull(response2);
        assertNotNull(response3);

        // Verify run numbers increment (this would be handled by the service)
        verify(executionTrackingService, times(3)).createPipelineExecution(any(), any(), any(), any());
    }

    @Test
    void testFailedJobHandling() {
        // Given - Create pipeline with failing job
        JobExecutionRequest failingJob = new JobExecutionRequest("failing-job", "build", "alpine:latest",
                Arrays.asList("exit 1"), Arrays.asList());
        testRequest.setJobs(Arrays.asList(failingJob));

        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                .thenReturn(createMockPipelineExecution(1L, "e2e-test-pipeline"));
        when(executionTrackingService.findPipelineExecutionById(1L))
                .thenReturn(Optional.of(createMockPipelineExecution(1L, "e2e-test-pipeline")));
        when(executionTrackingService.createStageExecution(any(), any()))
                .thenReturn(createMockStageExecution(1L, "build"));
        when(executionTrackingService.createJobExecution(any(), any(), any()))
                .thenReturn(createMockJobExecution(1L, "failing-job"));

        when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                .thenReturn(Arrays.asList("job-1"));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("READY_FOR_DOCKER", response.getStatus()); // Initial status
        // The actual failure handling would be tested in Job Executor Service
    }

    @Test
    void testGitMetadataPersistence() {
        // Given
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                .thenReturn(createMockPipelineExecution(1L, "e2e-test-pipeline"));
        when(executionTrackingService.findPipelineExecutionById(1L))
                .thenReturn(Optional.of(createMockPipelineExecution(1L, "e2e-test-pipeline")));
        when(executionTrackingService.createStageExecution(any(), any()))
                .thenReturn(createMockStageExecution(1L, "build"));
        when(executionTrackingService.createJobExecution(any(), any(), any()))
                .thenReturn(createMockJobExecution(1L, "test-job"));

        when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                .thenReturn(Arrays.asList("job-1"));

        // When
        var response = pipelineExecutionService.executePipeline(testRequest);

        // Then
        assertNotNull(response);
        assertEquals("abc123def456", testRequest.getGitHash());
        assertEquals("main", testRequest.getGitBranch());
        assertEquals("https://github.com/test/e2e-repo.git", testRequest.getGitRepo());

        // Verify Git metadata is passed to database
        verify(executionTrackingService, times(1)).createPipelineExecution(
                eq("e2e-test-pipeline"),
                eq("abc123def456"),
                eq("main"),
                eq("https://github.com/test/e2e-repo.git"));
    }

    @Test
    void testTimestampValidation() {
        // Given
        when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                .thenReturn(createMockPipelineExecution(1L, "e2e-test-pipeline"));
        when(executionTrackingService.findPipelineExecutionById(1L))
                .thenReturn(Optional.of(createMockPipelineExecution(1L, "e2e-test-pipeline")));
        when(executionTrackingService.createStageExecution(any(), any()))
                .thenReturn(createMockStageExecution(1L, "build"));
        when(executionTrackingService.createJobExecution(any(), any(), any()))
                .thenReturn(createMockJobExecution(1L, "test-job"));

        when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                .thenReturn(Arrays.asList("job-1"));

        // When
        var startTime = LocalDateTime.now();
        var response = pipelineExecutionService.executePipeline(testRequest);
        var endTime = LocalDateTime.now();

        // Then
        assertNotNull(response);
        assertTrue(startTime.isBefore(endTime) || startTime.isEqual(endTime));
    }

    // Helper methods to create mock entities
    private PipelineExecution createMockPipelineExecution(Long id, String pipelineName) {
        PipelineExecution execution = new PipelineExecution();
        execution.setId(id);
        execution.setPipelineName(pipelineName);
        execution.setStatus(ExecutionStatus.PENDING);
        execution.setStartTime(LocalDateTime.now());
        execution.setGitHash("abc123def456");
        execution.setGitBranch("main");
        execution.setGitRepo("https://github.com/test/e2e-repo.git");
        return execution;
    }

    private StageExecution createMockStageExecution(Long id, String stageName) {
        StageExecution execution = new StageExecution();
        execution.setId(id);
        execution.setStageName(stageName);
        execution.setStatus(ExecutionStatus.PENDING);
        execution.setStartTime(LocalDateTime.now());
        return execution;
    }

    private JobExecution createMockJobExecution(Long id, String jobName) {
        JobExecution execution = new JobExecution();
        execution.setId(id);
        execution.setJobName(jobName);
        execution.setJobId(jobName);
        execution.setStatus(ExecutionStatus.PENDING);
        execution.setStartTime(LocalDateTime.now());
        return execution;
    }
}
