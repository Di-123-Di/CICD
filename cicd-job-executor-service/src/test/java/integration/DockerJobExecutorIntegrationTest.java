package integration;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for DockerJobExecutor using real Docker containers.
 * These tests verify that DockerJobExecutor can actually create and manage Docker containers.
 */
@SpringBootTest(classes = com.company.cicd.jobexecutor.JobExecutorServiceApplication.class)
@Testcontainers
class DockerJobExecutorIntegrationTest {

    @Container
    static GenericContainer<?> docker = new GenericContainer<>("docker:dind")
            .withPrivilegedMode(true)
            .withEnv("DOCKER_TLS_CERTDIR", "");

    private DockerJobExecutor dockerJobExecutor;

    @BeforeEach
    void setUp() {
        // Create DockerJobExecutor instance for integration testing
        dockerJobExecutor = new DockerJobExecutor();
    }

    @Test
    void executeJobSync_SimpleEchoCommand_ReturnsSuccess() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-echo");
        request.setJobName("Echo Test");
        request.setScript(List.of("echo 'Hello from Docker Integration Test!'"));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("integration-test-echo");
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).contains("Hello from Docker Integration Test!");
        assertThat(response.getError()).isEmpty();
    }

    @Test
    void executeJobSync_ComplexScript_ReturnsSuccess() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-complex");
        request.setJobName("Complex Script Test");
        request.setScript(List.of(
            "echo 'Starting complex test'",
            "mkdir -p /tmp/test-dir",
            "cd /tmp/test-dir",
            "echo 'Creating test file' > test.txt",
            "cat test.txt",
            "ls -la",
            "echo 'Complex test completed'"
        ));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).contains("Starting complex test");
        assertThat(response.getOutput()).contains("Creating test file");
        assertThat(response.getOutput()).contains("Complex test completed");
    }

    @Test
    void executeJobSync_WithEnvironmentVariables_ReturnsSuccess() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-env");
        request.setJobName("Environment Variables Test");
        request.setScript(List.of(
            "echo 'Environment variables:'",
            "echo 'TEST_VAR1='$TEST_VAR1",
            "echo 'TEST_VAR2='$TEST_VAR2",
            "echo 'PATH='$PATH"
        ));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");
        request.setEnvironment(Map.of(
            "TEST_VAR1", "Hello World",
            "TEST_VAR2", "Integration Test"
        ));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).contains("TEST_VAR1=Hello World");
        assertThat(response.getOutput()).contains("TEST_VAR2=Integration Test");
    }

    @Test
    void executeJobSync_InvalidCommand_ReturnsFailure() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-invalid");
        request.setJobName("Invalid Command Test");
        request.setScript(List.of("nonexistentcommand", "invalid-command"));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("integration-test-invalid");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getExitCode()).isNotEqualTo(0);
        assertThat(response.getError()).isNotEmpty();
    }


    @Test
    void executeJobSync_ConcurrentJobs_ExecuteSequentially() throws Exception {
        // Given - Create multiple job requests
        JobExecutionRequest request1 = new JobExecutionRequest();
        request1.setJobId("concurrent-test-1");
        request1.setScript(List.of("echo 'Job 1 - Start'", "sleep 2", "echo 'Job 1 - End'"));
        request1.setImage("ubuntu:20.04");

        JobExecutionRequest request2 = new JobExecutionRequest();
        request2.setJobId("concurrent-test-2");
        request2.setScript(List.of("echo 'Job 2 - Start'", "sleep 1", "echo 'Job 2 - End'"));
        request2.setImage("ubuntu:20.04");

        JobExecutionRequest request3 = new JobExecutionRequest();
        request3.setJobId("concurrent-test-3");
        request3.setScript(List.of("echo 'Job 3 - Start'", "sleep 1", "echo 'Job 3 - End'"));
        request3.setImage("ubuntu:20.04");

        // When - Execute jobs sequentially (as per current implementation)
        long startTime = System.currentTimeMillis();
        
        JobExecutionResponse response1 = dockerJobExecutor.executeJobSync(request1);
        JobExecutionResponse response2 = dockerJobExecutor.executeJobSync(request2);
        JobExecutionResponse response3 = dockerJobExecutor.executeJobSync(request3);
        
        long endTime = System.currentTimeMillis();
        long totalTime = endTime - startTime;

        // Then - Verify all jobs completed successfully
        assertThat(response1.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response2.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response3.getStatus()).isEqualTo(JobStatus.SUCCESS);

        // Verify sequential execution (total time should be at least 4 seconds: 2+1+1)
        assertThat(totalTime).isGreaterThanOrEqualTo(4000);

        // Verify output contains expected messages
        assertThat(response1.getOutput()).contains("Job 1 - Start");
        assertThat(response1.getOutput()).contains("Job 1 - End");
        assertThat(response2.getOutput()).contains("Job 2 - Start");
        assertThat(response2.getOutput()).contains("Job 2 - End");
        assertThat(response3.getOutput()).contains("Job 3 - Start");
        assertThat(response3.getOutput()).contains("Job 3 - End");
    }

    @Test
    void executeJobSync_LargeOutput_HandlesCorrectly() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("integration-test-large-output");
        request.setJobName("Large Output Test");
        request.setScript(List.of(
            "echo 'Generating large output...'",
            "for i in {1..100}; do echo 'Line ' $i ' - This is a test line with some content'; done",
            "echo 'Large output generation completed'"
        ));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).contains("Generating large output...");
        // Note: The shell adds a space between 'Line ' and the number
        assertThat(response.getOutput()).contains("Line  1  - This is a test line");
        assertThat(response.getOutput()).contains("Line  100  - This is a test line");
        assertThat(response.getOutput()).contains("Large output generation completed");
    }
}
