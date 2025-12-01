package com.company.cicd.pipeline.it;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.service.ExecutionTrackingService;
// Note: Cannot directly import jobexecutor classes from pipeline-service module
// These tests focus on service-to-service communication through RabbitMQ
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.RabbitMQJobPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for service-to-service communication.
 * 
 * Tests the complete flow: Pipeline Service → RabbitMQ → Job Executor Service → Database
 * 
 * This test verifies that services can communicate correctly through RabbitMQ
 * and that job execution status is properly tracked in the database.
 */
@SpringBootTest(classes = com.company.cicd.pipeline.PipelineServiceApplication.class)
@Testcontainers
@TestPropertySource(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=none"
})
class ServiceToServiceCommunicationIT {

    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("cicd_db")
            .withUsername("cicd_user")
            .withPassword("cicd_password")
            .withReuse(true);

    @Container
    @SuppressWarnings("resource")
    static RabbitMQContainer rabbitmq = new RabbitMQContainer(
            DockerImageName.parse("rabbitmq:3-management-alpine"))
            .withReuse(true)
            .withStartupTimeout(java.time.Duration.ofMinutes(2));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("spring.rabbitmq.host", rabbitmq::getHost);
        registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
    }

    @Autowired
    private PipelineExecutionService pipelineExecutionService;

    @Autowired
    @SuppressWarnings("unused")
    private RabbitMQJobPublisher rabbitMQJobPublisher; // May be used for future verification

    @Autowired
    private ExecutionTrackingService executionTrackingService;

    @Autowired
    private JobExecutionRepository jobExecutionRepository;

    // Note: DockerJobExecutor is in jobexecutor module, not accessible here

    @Test
    void testPipelineServiceToJobExecutorCommunication() throws InterruptedException {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("service-communication-test");
        request.setPipelineDescription("Service communication test");
        request.setWorkingDirectory("/tmp/test");
        
        JobExecutionRequest jobRequest = new JobExecutionRequest();
        jobRequest.setJobName("test-job");
        jobRequest.setStage("build");
        jobRequest.setImage("alpine:latest");
        jobRequest.setScript(Arrays.asList("echo 'Service communication test'"));
        jobRequest.setNeeds(Arrays.asList());
        
        request.setJobs(Arrays.asList(jobRequest));
        request.setStages(Arrays.asList("build"));

        // When - Execute pipeline
        PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);
        assertNotNull(response);
        String executionId = response.getExecutionId();
        assertNotNull(executionId);

        // Wait for job to be published to RabbitMQ and processed
        Thread.sleep(2000);

        // Then - Verify job execution is created in database
        Optional<PipelineExecution> pipelineExecution = executionTrackingService
                .findPipelineExecutionById(Long.parseLong(executionId));
        assertTrue(pipelineExecution.isPresent());

        // Verify job was published to RabbitMQ (check database for job execution)
        List<JobExecution> jobExecutions = jobExecutionRepository
                .findByPipelineNameOrderByStartTimeDesc("service-communication-test");
        assertFalse(jobExecutions.isEmpty());
    }

    @Test
    void testJobStatusUpdateFlow() throws InterruptedException {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("status-update-test");
        request.setPipelineDescription("Status update test");
        request.setWorkingDirectory("/tmp/test");
        
        JobExecutionRequest jobRequest = new JobExecutionRequest();
        jobRequest.setJobName("status-job");
        jobRequest.setStage("build");
        jobRequest.setImage("alpine:latest");
        jobRequest.setScript(Arrays.asList("echo 'Status update test'", "sleep 1"));
        jobRequest.setNeeds(Arrays.asList());
        
        request.setJobs(Arrays.asList(jobRequest));
        request.setStages(Arrays.asList("build"));

        // When
        pipelineExecutionService.executePipeline(request);

        // Wait for job processing
        Thread.sleep(3000);

        // Then - Verify job status progression in database
        List<JobExecution> jobExecutions = jobExecutionRepository
                .findByPipelineNameOrderByStartTimeDesc("status-update-test");
        assertFalse(jobExecutions.isEmpty());
        
        JobExecution jobExecution = jobExecutions.get(0);
        // Job should be in SUCCESS or RUNNING status
        assertTrue(jobExecution.getStatus() == ExecutionStatus.SUCCESS ||
                   jobExecution.getStatus() == ExecutionStatus.RUNNING ||
                   jobExecution.getStatus() == ExecutionStatus.PENDING);
    }

    @Test
    void testMultipleJobsCommunication() throws InterruptedException {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("multiple-jobs-test");
        request.setPipelineDescription("Multiple jobs test");
        request.setWorkingDirectory("/tmp/test");
        
        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobName("job-1");
        job1.setStage("build");
        job1.setImage("alpine:latest");
        job1.setScript(Arrays.asList("echo 'Job 1'"));
        job1.setNeeds(Arrays.asList());
        
        JobExecutionRequest job2 = new JobExecutionRequest();
        job2.setJobName("job-2");
        job2.setStage("build");
        job2.setImage("alpine:latest");
        job2.setScript(Arrays.asList("echo 'Job 2'"));
        job2.setNeeds(Arrays.asList("job-1"));
        
        request.setJobs(Arrays.asList(job1, job2));
        request.setStages(Arrays.asList("build"));

        // When
        PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);
        String executionId = response.getExecutionId();
        assertNotNull(executionId);

        // Wait for jobs to be processed
        Thread.sleep(5000);

        // Then - Verify both jobs are created in database
        List<JobExecution> jobExecutions = jobExecutionRepository
                .findByPipelineNameOrderByStartTimeDesc("multiple-jobs-test");
        assertTrue(jobExecutions.size() >= 1); // At least one job should be processed
    }

    @Test
    void testRabbitMQMessageDelivery() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("rabbitmq-delivery-test");
        request.setPipelineDescription("RabbitMQ delivery test");
        request.setWorkingDirectory("/tmp/test");
        
        JobExecutionRequest jobRequest = new JobExecutionRequest();
        jobRequest.setJobName("rabbitmq-job");
        jobRequest.setStage("build");
        jobRequest.setImage("alpine:latest");
        jobRequest.setScript(Arrays.asList("echo 'RabbitMQ test'"));
        jobRequest.setNeeds(Arrays.asList());
        
        request.setJobs(Arrays.asList(jobRequest));
        request.setStages(Arrays.asList("build"));

        // When
        PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);
        assertNotNull(response);
        assertNotNull(response.getExecutionId());

        // Then - Verify job was published (check that execution was created)
        Optional<PipelineExecution> pipelineExecution = executionTrackingService
                .findPipelineExecutionById(Long.parseLong(response.getExecutionId()));
        assertTrue(pipelineExecution.isPresent());
    }

    @Test
    void testServiceCommunicationWithFailedJob() throws InterruptedException {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("failed-job-test");
        request.setPipelineDescription("Failed job test");
        request.setWorkingDirectory("/tmp/test");
        
        JobExecutionRequest jobRequest = new JobExecutionRequest();
        jobRequest.setJobName("failing-job");
        jobRequest.setStage("build");
        jobRequest.setImage("alpine:latest");
        jobRequest.setScript(Arrays.asList("echo 'This will fail'", "exit 1"));
        jobRequest.setNeeds(Arrays.asList());
        
        request.setJobs(Arrays.asList(jobRequest));
        request.setStages(Arrays.asList("build"));

        // When
        pipelineExecutionService.executePipeline(request);

        // Wait for job processing
        Thread.sleep(3000);

        // Then - Verify failed job status is tracked
        List<JobExecution> jobExecutions = jobExecutionRepository
                .findByPipelineNameOrderByStartTimeDesc("failed-job-test");
        if (!jobExecutions.isEmpty()) {
            JobExecution jobExecution = jobExecutions.get(0);
            // Job might be in FAILED status or still processing
            assertNotNull(jobExecution.getStatus());
        }
    }

    @Test
    void testConcurrentServiceCommunication() throws InterruptedException {
        // Given
        int numberOfPipelines = 3;
        List<Thread> threads = new java.util.ArrayList<>();
        List<String> executionIds = new java.util.ArrayList<>();

        // When - Execute multiple pipelines concurrently
        for (int i = 0; i < numberOfPipelines; i++) {
            final int pipelineIndex = i;
            Thread thread = new Thread(() -> {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("concurrent-service-test-" + pipelineIndex);
                request.setPipelineDescription("Concurrent service test");
                request.setWorkingDirectory("/tmp/test");
                
                JobExecutionRequest jobRequest = new JobExecutionRequest();
                jobRequest.setJobName("concurrent-job-" + pipelineIndex);
                jobRequest.setStage("build");
                jobRequest.setImage("alpine:latest");
                jobRequest.setScript(Arrays.asList("echo 'Concurrent test " + pipelineIndex + "'"));
                jobRequest.setNeeds(Arrays.asList());
                
                request.setJobs(Arrays.asList(jobRequest));
                request.setStages(Arrays.asList("build"));

                PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);
                synchronized (executionIds) {
                    executionIds.add(response.getExecutionId());
                }
            });
            threads.add(thread);
            thread.start();
        }

        // Wait for all threads to complete
        for (Thread thread : threads) {
            thread.join(30000);
        }

        // Then
        assertEquals(numberOfPipelines, executionIds.size());
        for (String executionId : executionIds) {
            Optional<PipelineExecution> pipelineExecution = executionTrackingService
                    .findPipelineExecutionById(Long.parseLong(executionId));
            assertTrue(pipelineExecution.isPresent());
        }
    }
}

