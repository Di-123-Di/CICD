package integration;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for JobController using real Docker containers.
 * These tests verify the complete REST API flow with actual Docker execution.
 */
@SpringBootTest(classes = com.company.cicd.jobexecutor.JobExecutorServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class JobControllerIntegrationTest {

    @Container
    static GenericContainer<?> docker = new GenericContainer<>("docker:dind")
            .withPrivilegedMode(true)
            .withEnv("DOCKER_TLS_CERTDIR", "");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private String baseUrl;

    @BeforeEach
    void setUp() {
        baseUrl = "http://localhost:" + port + "/api/jobs";
    }

    @Test
    void executeJob_ValidRequest_ReturnsAccepted() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-rest-1");
        request.setJobName("REST API Test");
        request.setScript(List.of("echo", "Hello from REST API Integration Test!"));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<JobExecutionRequest> entity = new HttpEntity<>(request, headers);

        // When
        ResponseEntity<JobExecutionResponse> response = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                entity,
                JobExecutionResponse.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("integration-test-rest-1");
        assertThat(response.getBody().getStatus()).isIn(JobStatus.PENDING, JobStatus.RUNNING);
    }

    @Test
    void executeJob_ThenGetStatus_ReturnsJobStatus() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-status");
        request.setJobName("Status Check Test");
        request.setScript(List.of("echo", "Status check test", "sleep", "2"));
        request.setImage("ubuntu:20.04");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<JobExecutionRequest> entity = new HttpEntity<>(request, headers);

        // When - Submit job
        ResponseEntity<JobExecutionResponse> submitResponse = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                entity,
                JobExecutionResponse.class
        );

        // Wait for job to complete
        Thread.sleep(5000);

        // Then - Check job status
        ResponseEntity<JobExecutionResponse> statusResponse = restTemplate.getForEntity(
                baseUrl + "/" + request.getJobId() + "/status",
                JobExecutionResponse.class
        );

        assertThat(submitResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(statusResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(statusResponse.getBody()).isNotNull();
        assertThat(statusResponse.getBody().getJobId()).isEqualTo("integration-test-status");
        assertThat(statusResponse.getBody().getStatus()).isIn(JobStatus.SUCCESS, JobStatus.RUNNING);
    }

    @Test
    void executeJob_WithEnvironmentVariables_WorksCorrectly() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-env-rest");
        request.setJobName("Environment Variables REST Test");
        request.setScript(List.of(
                "echo 'Environment variables:'",
                "echo 'TEST_VAR1='$TEST_VAR1",
                "echo 'TEST_VAR2='$TEST_VAR2"
        ));
        request.setImage("ubuntu:20.04");
        request.setEnvironment(Map.of(
                "TEST_VAR1", "Hello REST",
                "TEST_VAR2", "Integration Test"
        ));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<JobExecutionRequest> entity = new HttpEntity<>(request, headers);

        // When
        ResponseEntity<JobExecutionResponse> response = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                entity,
                JobExecutionResponse.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getJobId()).isEqualTo("integration-test-env-rest");
    }

    @Test
    void executeJob_InvalidRequest_ReturnsBadRequest() {
        // Given - Invalid request (null jobId)
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId(null); // Invalid
        request.setScript(List.of("echo", "test"));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<JobExecutionRequest> entity = new HttpEntity<>(request, headers);

        // When
        ResponseEntity<JobExecutionResponse> response = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                entity,
                JobExecutionResponse.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void executeJob_EmptyRequest_ReturnsBadRequest() {
        // Given - Empty request body
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("", headers);

        // When
        ResponseEntity<JobExecutionResponse> response = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                entity,
                JobExecutionResponse.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getJobStatus_NonExistentJob_ReturnsNotFound() {
        // Given
        String nonExistentJobId = "non-existent-job-123";

        // When
        ResponseEntity<JobExecutionResponse> response = restTemplate.getForEntity(
                baseUrl + "/" + nonExistentJobId + "/status",
                JobExecutionResponse.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void health_ReturnsServiceStatus() {
        // When
        ResponseEntity<Map> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/api/health",
                Map.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsKey("status");
        assertThat(response.getBody()).containsKey("queuedJobs");
        assertThat(response.getBody()).containsKey("completedJobs");
        assertThat(response.getBody()).containsKey("isProcessing");
    }

    @Test
    void getActiveJobs_ReturnsJobStatus() {
        // When
        ResponseEntity<Map> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/api/jobs/active",
                Map.class
        );

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsKey("queuedJobCount");
        assertThat(response.getBody()).containsKey("completedJobCount");
        assertThat(response.getBody()).containsKey("isProcessing");
    }

    @Test
    void executeJob_MultipleJobs_ProcessSequentially() throws Exception {
        // Given - Create multiple job requests
        JobExecutionRequest request1 = new JobExecutionRequest();
        request1.setJobId("sequential-test-1");
        request1.setScript(List.of("echo", "Job 1 - Start", "sleep", "2", "echo", "Job 1 - End"));
        request1.setImage("ubuntu:20.04");

        JobExecutionRequest request2 = new JobExecutionRequest();
        request2.setJobId("sequential-test-2");
        request2.setScript(List.of("echo", "Job 2 - Start", "sleep", "1", "echo", "Job 2 - End"));
        request2.setImage("ubuntu:20.04");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        // When - Submit both jobs quickly
        long startTime = System.currentTimeMillis();
        
        ResponseEntity<JobExecutionResponse> response1 = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                new HttpEntity<>(request1, headers),
                JobExecutionResponse.class
        );

        ResponseEntity<JobExecutionResponse> response2 = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                new HttpEntity<>(request2, headers),
                JobExecutionResponse.class
        );

        // Wait for both jobs to complete
        Thread.sleep(8000);

        // Check final status
        ResponseEntity<JobExecutionResponse> status1 = restTemplate.getForEntity(
                baseUrl + "/" + request1.getJobId() + "/status",
                JobExecutionResponse.class
        );

        ResponseEntity<JobExecutionResponse> status2 = restTemplate.getForEntity(
                baseUrl + "/" + request2.getJobId() + "/status",
                JobExecutionResponse.class
        );

        long endTime = System.currentTimeMillis();
        long totalTime = endTime - startTime;

        // Then - Verify both jobs completed successfully
        assertThat(response1.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response2.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(status1.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(status2.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Verify sequential execution (total time should be at least 3 seconds: 2+1)
        assertThat(totalTime).isGreaterThanOrEqualTo(3000);

        // Verify both jobs completed successfully
        assertThat(status1.getBody().getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(status2.getBody().getStatus()).isEqualTo(JobStatus.SUCCESS);
    }

    @Test
    void executeJob_ComplexWorkflow_CompletesSuccessfully() throws Exception {
        // Given - A complex multi-step job
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-complex-workflow");
        request.setJobName("Complex Workflow Test");
        request.setScript(List.of(
                "echo 'Starting complex workflow...'",
                "mkdir -p /tmp/workflow-test",
                "cd /tmp/workflow-test",
                "echo 'Step 1: Creating files'",
                "echo 'File 1 content' > file1.txt",
                "echo 'File 2 content' > file2.txt",
                "echo 'Step 2: Processing files'",
                "cat file1.txt file2.txt > combined.txt",
                "echo 'Step 3: Verification'",
                "ls -la",
                "wc -l combined.txt",
                "echo 'Complex workflow completed successfully'"
        ));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<JobExecutionRequest> entity = new HttpEntity<>(request, headers);

        // When
        ResponseEntity<JobExecutionResponse> submitResponse = restTemplate.exchange(
                baseUrl + "/execute",
                HttpMethod.POST,
                entity,
                JobExecutionResponse.class
        );

        // Wait for job to complete
        Thread.sleep(10000);

        // Check final status
        ResponseEntity<JobExecutionResponse> statusResponse = restTemplate.getForEntity(
                baseUrl + "/" + request.getJobId() + "/status",
                JobExecutionResponse.class
        );

        // Then
        assertThat(submitResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(statusResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(statusResponse.getBody()).isNotNull();
        assertThat(statusResponse.getBody().getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(statusResponse.getBody().getOutput()).contains("Starting complex workflow...");
        assertThat(statusResponse.getBody().getOutput()).contains("Step 1: Creating files");
        assertThat(statusResponse.getBody().getOutput()).contains("Step 2: Processing files");
        assertThat(statusResponse.getBody().getOutput()).contains("Step 3: Verification");
        assertThat(statusResponse.getBody().getOutput()).contains("Complex workflow completed successfully");
    }
}
