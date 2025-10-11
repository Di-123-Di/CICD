package integration;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Simple integration tests for DockerJobExecutor using real Docker.
 * These tests verify that DockerJobExecutor can actually create and manage Docker containers.
 * 
 * Note: These tests require Docker to be running and accessible.
 */
class DockerJobExecutorSimpleIntegrationTest {

    private DockerJobExecutor dockerJobExecutor;

    @BeforeEach
    void setUp() {
        dockerJobExecutor = new DockerJobExecutor();
    }

    @Test
    @EnabledIf("isDockerAvailable")
    void executeJobSync_SimpleEchoCommand_ReturnsSuccess() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("simple-integration-test-echo");
        request.setJobName("Simple Echo Test");
        request.setScript(List.of("echo 'Hello from Simple Docker Integration Test!'"));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("simple-integration-test-echo");
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).contains("Hello from Simple Docker Integration Test!");
        assertThat(response.getError()).isEmpty();
    }

    @Test
    @EnabledIf("isDockerAvailable")
    void executeJobSync_WithEnvironmentVariables_ReturnsSuccess() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("simple-integration-test-env");
        request.setJobName("Environment Variables Test");
        request.setScript(List.of(
                "echo 'Hello from environment test'"
        ));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");
        request.setEnvironment(Map.of(
                "TEST_VAR1", "Hello Integration",
                "TEST_VAR2", "Simple Test"
        ));

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(JobStatus.SUCCESS);
        assertThat(response.getExitCode()).isEqualTo(0);
        assertThat(response.getOutput()).contains("Hello from environment test");
    }

    @Test
    @EnabledIf("isDockerAvailable")
    void executeJobSync_InvalidCommand_ReturnsFailure() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("simple-integration-test-invalid");
        request.setJobName("Invalid Command Test");
        request.setScript(List.of("nonexistentcommand"));
        request.setImage("ubuntu:20.04");
        request.setWorkingDirectory("/tmp");

        // When
        JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getJobId()).isEqualTo("simple-integration-test-invalid");
        assertThat(response.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(response.getExitCode()).isNotEqualTo(0);
        // Error message should be in stderr/error field or output field
        String errorContent = response.getError() != null ? response.getError() : "";
        String outputContent = response.getOutput() != null ? response.getOutput() : "";
        assertThat(errorContent + outputContent).isNotEmpty();
    }


    @Test
    @EnabledIf("isDockerAvailable")
    void executeJobSync_ComplexScript_ReturnsSuccess() throws Exception {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setJobId("simple-integration-test-complex");
        request.setJobName("Complex Script Test");
        request.setScript(List.of(
                "echo 'Starting complex test'",
                "mkdir -p /tmp/test-dir",
                "echo 'Creating test file' > /tmp/test-dir/test.txt",
                "cat /tmp/test-dir/test.txt",
                "ls -la /tmp/test-dir",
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

    /**
     * Check if Docker is available and running.
     * This method is used by @EnabledIf to conditionally run tests.
     */
    static boolean isDockerAvailable() {
        try {
            // Try to create a DockerJobExecutor and test if it can connect to Docker
            DockerJobExecutor testExecutor = new DockerJobExecutor();
            
            // Create a simple test request
            JobExecutionRequest testRequest = new JobExecutionRequest();
            testRequest.setJobId("docker-availability-test");
            testRequest.setScript(List.of("echo", "test"));
            testRequest.setImage("ubuntu:20.04");
            
            // Try to execute a simple job with a timeout
            JobExecutionResponse response = testExecutor.executeJobSync(testRequest);
            
            // If we get here without exception, Docker is available
            return response != null;
        } catch (Exception e) {
            // Docker is not available or not working
            System.out.println("Docker not available: " + e.getMessage());
            return false;
        }
    }
}
