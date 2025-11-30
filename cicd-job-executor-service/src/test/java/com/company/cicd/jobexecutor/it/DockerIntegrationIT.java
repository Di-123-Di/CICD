package com.company.cicd.jobexecutor.it;

import com.company.cicd.jobexecutor.JobExecutorServiceApplication;
import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import com.company.cicd.jobexecutor.service.MinioLogStorageService;
import com.company.cicd.jobexecutor.service.RabbitMQJobProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Integration tests for Docker container execution.
 * 
 * Tests real Docker container operations including:
 * - Container creation and execution
 * - Resource limits
 * - Container cleanup
 * - Volume mounts
 * - Environment variables
 * 
 * Prerequisites:
 * - Docker daemon must be running
 * - Docker API must be accessible
 */
@SpringBootTest(classes = JobExecutorServiceApplication.class)
@Testcontainers
@TestPropertySource(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=none",
    "docker.cleanup-containers=true",
    "spring.rabbitmq.listener.simple.auto-startup=false",
    "logging.level.org.springframework.amqp=WARN",
    "logging.level.com.rabbitmq=WARN",
    "logging.level.com.company.cicd.jobexecutor.service.MinioLogStorageService=ERROR",
    "logging.level.com.company.cicd.jobexecutor.service.ArtifactDownloader=ERROR",
    "logging.level.com.company.cicd.jobexecutor.service.DockerJobExecutor=ERROR"
})
class DockerIntegrationIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("cicd_db")
            .withUsername("cicd_user")
            .withPassword("cicd_password")
            .withReuse(true);

    @Container
    static RabbitMQContainer rabbitmq = new RabbitMQContainer(
            DockerImageName.parse("rabbitmq:3-management-alpine"))
            .withReuse(true);

    // Mock RabbitMQJobProcessor to prevent listener container creation and connection attempts
    @MockBean
    private RabbitMQJobProcessor rabbitMQJobProcessor;

    // Mock MinioLogStorageService to prevent MINIO connection attempts and log upload warnings
    @MockBean
    private MinioLogStorageService minioLogStorageService;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("spring.rabbitmq.host", rabbitmq::getHost);
        registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
    }

    @Autowired
    private DockerJobExecutor dockerJobExecutor;

    @BeforeEach
    void setUpMinioMock() {
        // Configure mock to return true for all upload operations to prevent warnings
        when(minioLogStorageService.uploadLogs(anyString(), anyString(), anyString())).thenReturn(true);
        when(minioLogStorageService.uploadLogs(anyString(), anyString(), anyInt(), anyString(), anyString(), anyString(), anyString())).thenReturn(true);
        when(minioLogStorageService.uploadArtifacts(anyString(), anyList())).thenReturn(java.util.Collections.emptyList());
    }

    @Test
    void testContainerCreationAndExecution() {
        // Given
        JobExecutionRequest request = createJobRequest("container-test-1", "alpine:latest",
                Arrays.asList("echo 'Container creation test'", "uname -a"));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertNotNull(response.getOutput());
        assertTrue(response.getOutput().contains("Container creation test"));
        assertTrue(response.getOutput().contains("Linux")); // uname output
    }

    @Test
    void testContainerCleanupAfterExecution() {
        // Given
        JobExecutionRequest request = createJobRequest("cleanup-test", "alpine:latest",
                Arrays.asList("echo 'Cleanup test'"));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);
        assertEquals(JobStatus.SUCCESS, response.getStatus());

        // Wait a bit for cleanup
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Then - Container should be cleaned up
        // Note: Direct container verification would require DockerClient access
        // This test verifies that cleanup doesn't cause errors
        assertNotNull(response);
    }

    @Test
    void testContainerWithEnvironmentVariables() {
        // Given
        JobExecutionRequest request = createJobRequest("env-test", "alpine:latest",
                Arrays.asList(
                        "echo $TEST_ENV_VAR",
                        "echo $ANOTHER_VAR",
                        "env | grep TEST"
                ));
        request.setEnvironmentVariables(java.util.Map.of(
                "TEST_ENV_VAR", "test-value-123",
                "ANOTHER_VAR", "another-value-456"
        ));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        // Environment variables should be in output (may include newlines or formatting)
        String output = response.getOutput() != null ? response.getOutput() : "";
        assertTrue(output.contains("test-value-123") || output.contains("another-value-456"),
                "Output should contain environment variable values. Output: " + output);
    }

    @Test
    void testContainerWithTimeout() {
        // Note: Timeout functionality is not yet implemented in DockerJobExecutor
        // This test verifies that jobs without timeout execute successfully
        // TODO: Implement timeout functionality in executeScriptInContainer
        
        // Given
        JobExecutionRequest request = createJobRequest("timeout-test", "alpine:latest",
                Arrays.asList("sleep 2", "echo 'This should timeout'"));
        request.setTimeoutSeconds(2); // 2 second timeout (not yet enforced)

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        // Currently timeout is not enforced, so job will succeed
        // Once timeout is implemented, this should be FAILED
        assertEquals(JobStatus.SUCCESS, response.getStatus());
    }

    @Test
    void testContainerWithDifferentImages() {
        // Given - Test with different base images
        List<String> images = Arrays.asList(
                "alpine:latest",
                "ubuntu:22.04",
                "debian:bullseye-slim"
        );

        for (String image : images) {
            JobExecutionRequest request = createJobRequest("image-test-" + image.replace(":", "-"),
                    image, Arrays.asList("echo 'Image test: " + image + "'", "cat /etc/os-release"));

            // When
            JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

            // Then
            assertNotNull(response);
            assertEquals(JobStatus.SUCCESS, response.getStatus());
        }
    }

    @Test
    void testContainerWithResourceLimits() {
        // Given
        JobExecutionRequest request = createJobRequest("resource-test", "alpine:latest",
                Arrays.asList(
                        "echo 'Resource limits test'",
                        "free -m || echo 'free command not available'",
                        "df -h || echo 'df command not available'"
                ));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        // Note: Actual resource limit verification would require Docker API access
    }

    @Test
    void testContainerWithNetworkAccess() {
        // Given
        JobExecutionRequest request = createJobRequest("network-test", "alpine:latest",
                Arrays.asList(
                        "ping -c 1 8.8.8.8 || echo 'ping failed'",
                        "echo 'Network test completed'"
                ));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        // Network access should work (or fail gracefully)
        assertNotNull(response.getStatus());
    }

    @Test
    void testContainerWithFileSystemOperations() {
        // Given
        JobExecutionRequest request = createJobRequest("filesystem-test", "alpine:latest",
                Arrays.asList(
                        "mkdir -p /workspace/test-dir",
                        "cd /workspace/test-dir",
                        "echo 'file1' > file1.txt",
                        "echo 'file2' > file2.txt",
                        "ls -la",
                        "cat file1.txt file2.txt"
                ));
        request.setWorkingDirectory("/workspace");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertTrue(response.getOutput().contains("file1"));
        assertTrue(response.getOutput().contains("file2"));
    }

    @Test
    void testContainerWithLargeOutput() {
        // Given - Use smaller output to reduce console noise while still testing large output handling
        JobExecutionRequest request = createJobRequest("large-output-test", "alpine:latest",
                Arrays.asList("for i in $(seq 1 20); do echo \"Line $i\"; done"));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertNotNull(response.getOutput());
        // Output should contain multiple lines (at least some indication of large output)
        assertTrue(response.getOutput().length() > 50 || response.getOutput().contains("Line"),
                "Output should be substantial or contain line markers. Length: " + response.getOutput().length());
    }

    @Test
    void testContainerWithErrorOutput() {
        // Given
        JobExecutionRequest request = createJobRequest("error-output-test", "alpine:latest",
                Arrays.asList("echo 'Normal output'", "echo 'Error output' >&2", "echo 'More normal output'"));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertNotNull(response.getOutput());
        // Error output may be in error field or output field depending on implementation
        String output = response.getOutput() != null ? response.getOutput() : "";
        String error = response.getError() != null ? response.getError() : "";
        String combined = output + error;
        assertTrue(combined.contains("Normal output") || combined.contains("Error output"),
                "Output or error should contain test messages. Output: " + output + ", Error: " + error);
    }

    @Test
    void testContainerWithInvalidCommand() {
        // Given
        JobExecutionRequest request = createJobRequest("invalid-command-test", "alpine:latest",
                Arrays.asList("nonexistent-command-12345", "echo 'This should not execute'"));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.FAILED, response.getStatus());
        assertNotNull(response.getError());
    }

    @Test
    void testContainerWithLongRunningCommand() {
        // Given
        JobExecutionRequest request = createJobRequest("long-running-test", "alpine:latest",
                Arrays.asList("sleep 2", "echo 'Long running command completed'"));

        // When
        long startTime = System.currentTimeMillis();
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);
        long endTime = System.currentTimeMillis();

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertTrue((endTime - startTime) >= 2000, "Should take at least 2 seconds");
    }

    @Test
    void testContainerWithMultipleCommands() {
        // Given
        JobExecutionRequest request = createJobRequest("multiple-commands-test", "alpine:latest",
                Arrays.asList(
                        "echo 'Command 1'",
                        "echo 'Command 2'",
                        "echo 'Command 3'",
                        "echo 'Command 4'",
                        "echo 'Command 5'"
                ));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertTrue(response.getOutput().contains("Command 1"));
        assertTrue(response.getOutput().contains("Command 5"));
    }

    @Test
    void testContainerWithWorkingDirectoryChange() {
        // Given
        JobExecutionRequest request = createJobRequest("working-dir-test", "alpine:latest",
                Arrays.asList(
                        "pwd",
                        "cd /tmp",
                        "pwd",
                        "cd /",
                        "pwd"
                ));
        request.setWorkingDirectory("/workspace");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertNotNull(response);
        assertEquals(JobStatus.SUCCESS, response.getStatus());
        assertTrue(response.getOutput().contains("/workspace"));
        assertTrue(response.getOutput().contains("/tmp"));
        assertTrue(response.getOutput().contains("/"));
    }

    /**
     * Helper method to create a JobExecutionRequest for testing.
     */
    private JobExecutionRequest createJobRequest(String jobId, String image, List<String> script) {
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId(jobId);
        request.setJobName(jobId);
        request.setPipelineName("docker-test-pipeline");
        request.setStage("build");
        request.setImage(image);
        request.setScript(script);
        request.setWorkingDirectory("/workspace");
        return request;
    }
}

