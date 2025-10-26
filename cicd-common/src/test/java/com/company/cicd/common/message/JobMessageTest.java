package com.company.cicd.common.message;

import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.dto.request.PipelineExecutionRequest;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JobMessageTest {

    @Test
    void defaultConstructor_ShouldInitializeWithDefaults() {
        // When
        JobMessage jobMessage = new JobMessage();

        // Then
        assertThat(jobMessage.getJobId()).isNull();
        assertThat(jobMessage.getExecutionId()).isNull();
        assertThat(jobMessage.getPipelineName()).isNull();
        assertThat(jobMessage.getStage()).isNull();
        assertThat(jobMessage.getRunNumber()).isNull();
        assertThat(jobMessage.getJob()).isNull();
        assertThat(jobMessage.getWorkingDirectory()).isNull();
        assertThat(jobMessage.getEnvironment()).isNotNull();
        assertThat(jobMessage.getEnvironment()).isEmpty();
        assertThat(jobMessage.getVolumeMounts()).isNotNull();
        assertThat(jobMessage.getVolumeMounts()).isEmpty();
        assertThat(jobMessage.getTimeout()).isEqualTo(300L);
        assertThat(jobMessage.getBranch()).isNull();
        assertThat(jobMessage.getCommit()).isNull();
        assertThat(jobMessage.getRepositoryType()).isNull();
        assertThat(jobMessage.getGitHubUrl()).isNull();
        assertThat(jobMessage.getDependencies()).isNull();
        assertThat(jobMessage.getMessageId()).isNull();
        assertThat(jobMessage.getCorrelationId()).isNull();
        assertThat(jobMessage.getTimestamp()).isNotNull();
        assertThat(jobMessage.getRetryCount()).isEqualTo(0);
        assertThat(jobMessage.getMaxRetries()).isEqualTo(3);
        assertThat(jobMessage.getPriority()).isEqualTo(0);
    }

    @Test
    void parameterizedConstructor_WithValidData_ShouldSetFields() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "Test Pipeline";
        String stage = "build";
        ExecutionJob job = new ExecutionJob();
        job.setName("Test Job");
        job.setNeeds(Arrays.asList("job-0"));

        // When
        JobMessage jobMessage = new JobMessage(jobId, executionId, pipelineName, stage, job);

        // Then
        assertThat(jobMessage.getJobId()).isEqualTo(jobId);
        assertThat(jobMessage.getExecutionId()).isEqualTo(executionId);
        assertThat(jobMessage.getPipelineName()).isEqualTo(pipelineName);
        assertThat(jobMessage.getStage()).isEqualTo(stage);
        assertThat(jobMessage.getJob()).isEqualTo(job);
        assertThat(jobMessage.getDependencies()).isEqualTo(Arrays.asList("job-0"));
        assertThat(jobMessage.getRetryCount()).isEqualTo(0);
        assertThat(jobMessage.getMaxRetries()).isEqualTo(3);
        assertThat(jobMessage.getPriority()).isEqualTo(0);
    }

    @Test
    void parameterizedConstructor_WithNullJob_ShouldSetDependenciesToNull() {
        // Given
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "Test Pipeline";
        String stage = "build";

        // When
        JobMessage jobMessage = new JobMessage(jobId, executionId, pipelineName, stage, null);

        // Then
        assertThat(jobMessage.getJobId()).isEqualTo(jobId);
        assertThat(jobMessage.getExecutionId()).isEqualTo(executionId);
        assertThat(jobMessage.getPipelineName()).isEqualTo(pipelineName);
        assertThat(jobMessage.getStage()).isEqualTo(stage);
        assertThat(jobMessage.getJob()).isNull();
        assertThat(jobMessage.getDependencies()).isNull();
    }

    @Test
    void settersAndGetters_ShouldWorkCorrectly() {
        // Given
        JobMessage jobMessage = new JobMessage();
        LocalDateTime now = LocalDateTime.now();
        String jobId = "job-1";
        String executionId = "exec-1";
        String pipelineName = "Test Pipeline";
        String stage = "build";
        Integer runNumber = 1;
        String workingDirectory = "/tmp/build";
        Long timeout = 600L;
        String branch = "main";
        String commit = "abc123";
        PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.GITHUB;
        String gitHubUrl = "https://github.com/test/repo";
        List<String> dependencies = Arrays.asList("job-0");
        String messageId = "msg-1";
        String correlationId = "corr-1";
        Integer retryCount = 1;
        Integer maxRetries = 5;
        Integer priority = 10;

        Map<String, String> environment = new HashMap<>();
        environment.put("JAVA_HOME", "/usr/lib/jvm/java-17");
        environment.put("MAVEN_OPTS", "-Xmx1024m");

        Map<String, String> volumeMounts = new HashMap<>();
        volumeMounts.put("/host/path", "/container/path");

        ExecutionJob job = new ExecutionJob();
        job.setName("Test Job");

        // When
        jobMessage.setJobId(jobId);
        jobMessage.setExecutionId(executionId);
        jobMessage.setPipelineName(pipelineName);
        jobMessage.setStage(stage);
        jobMessage.setRunNumber(runNumber);
        jobMessage.setJob(job);
        jobMessage.setWorkingDirectory(workingDirectory);
        jobMessage.setEnvironment(environment);
        jobMessage.setVolumeMounts(volumeMounts);
        jobMessage.setTimeout(timeout);
        jobMessage.setBranch(branch);
        jobMessage.setCommit(commit);
        jobMessage.setRepositoryType(repositoryType);
        jobMessage.setGitHubUrl(gitHubUrl);
        jobMessage.setDependencies(dependencies);
        jobMessage.setMessageId(messageId);
        jobMessage.setCorrelationId(correlationId);
        jobMessage.setTimestamp(now);
        jobMessage.setRetryCount(retryCount);
        jobMessage.setMaxRetries(maxRetries);
        jobMessage.setPriority(priority);

        // Then
        assertThat(jobMessage.getJobId()).isEqualTo(jobId);
        assertThat(jobMessage.getExecutionId()).isEqualTo(executionId);
        assertThat(jobMessage.getPipelineName()).isEqualTo(pipelineName);
        assertThat(jobMessage.getStage()).isEqualTo(stage);
        assertThat(jobMessage.getRunNumber()).isEqualTo(runNumber);
        assertThat(jobMessage.getJob()).isEqualTo(job);
        assertThat(jobMessage.getWorkingDirectory()).isEqualTo(workingDirectory);
        assertThat(jobMessage.getEnvironment()).isNotSameAs(environment);
        assertThat(jobMessage.getEnvironment()).containsAllEntriesOf(environment);
        assertThat(jobMessage.getVolumeMounts()).isNotSameAs(volumeMounts);
        assertThat(jobMessage.getVolumeMounts()).containsAllEntriesOf(volumeMounts);
        assertThat(jobMessage.getTimeout()).isEqualTo(timeout);
        assertThat(jobMessage.getBranch()).isEqualTo(branch);
        assertThat(jobMessage.getCommit()).isEqualTo(commit);
        assertThat(jobMessage.getRepositoryType()).isEqualTo(repositoryType);
        assertThat(jobMessage.getGitHubUrl()).isEqualTo(gitHubUrl);
        assertThat(jobMessage.getDependencies()).isEqualTo(dependencies);
        assertThat(jobMessage.getMessageId()).isEqualTo(messageId);
        assertThat(jobMessage.getCorrelationId()).isEqualTo(correlationId);
        assertThat(jobMessage.getTimestamp()).isEqualTo(now);
        assertThat(jobMessage.getRetryCount()).isEqualTo(retryCount);
        assertThat(jobMessage.getMaxRetries()).isEqualTo(maxRetries);
        assertThat(jobMessage.getPriority()).isEqualTo(priority);
    }

    @Test
    void setEnvironment_WithNull_ShouldCreateEmptyMap() {
        // Given
        JobMessage jobMessage = new JobMessage();
        jobMessage.setEnvironment(new HashMap<>());
        jobMessage.getEnvironment().put("KEY", "VALUE");

        // When
        jobMessage.setEnvironment(null);

        // Then
        assertThat(jobMessage.getEnvironment()).isNotNull();
        assertThat(jobMessage.getEnvironment()).isEmpty();
    }

    @Test
    void setVolumeMounts_WithNull_ShouldCreateEmptyMap() {
        // Given
        JobMessage jobMessage = new JobMessage();
        jobMessage.setVolumeMounts(new HashMap<>());
        jobMessage.getVolumeMounts().put("KEY", "VALUE");

        // When
        jobMessage.setVolumeMounts(null);

        // Then
        assertThat(jobMessage.getVolumeMounts()).isNotNull();
        assertThat(jobMessage.getVolumeMounts()).isEmpty();
    }

    @Test
    void incrementRetryCount_ShouldIncrementByOne() {
        // Given
        JobMessage jobMessage = new JobMessage();
        assertThat(jobMessage.getRetryCount()).isEqualTo(0);

        // When
        jobMessage.incrementRetryCount();

        // Then
        assertThat(jobMessage.getRetryCount()).isEqualTo(1);

        // When
        jobMessage.incrementRetryCount();

        // Then
        assertThat(jobMessage.getRetryCount()).isEqualTo(2);
    }

    @Test
    void canRetry_WithRetryCountLessThanMaxRetries_ShouldReturnTrue() {
        // Given
        JobMessage jobMessage = new JobMessage();
        jobMessage.setRetryCount(1);
        jobMessage.setMaxRetries(3);

        // When & Then
        assertThat(jobMessage.canRetry()).isTrue();
    }

    @Test
    void canRetry_WithRetryCountEqualToMaxRetries_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage = new JobMessage();
        jobMessage.setRetryCount(3);
        jobMessage.setMaxRetries(3);

        // When & Then
        assertThat(jobMessage.canRetry()).isFalse();
    }

    @Test
    void canRetry_WithRetryCountGreaterThanMaxRetries_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage = new JobMessage();
        jobMessage.setRetryCount(4);
        jobMessage.setMaxRetries(3);

        // When & Then
        assertThat(jobMessage.canRetry()).isFalse();
    }

    @Test
    void canRetry_WithDefaultValues_ShouldReturnTrue() {
        // Given
        JobMessage jobMessage = new JobMessage();

        // When & Then
        assertThat(jobMessage.canRetry()).isTrue();
    }

    @Test
    void equals_WithSameObject_ShouldReturnTrue() {
        // Given
        JobMessage jobMessage = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);

        // When & Then
        assertThat(jobMessage.equals(jobMessage)).isTrue();
    }

    @Test
    void equals_WithNull_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);

        // When & Then
        assertThat(jobMessage.equals(null)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    void equals_WithDifferentClass_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        String other = "not a JobMessage";

        // When & Then
        assertThat(jobMessage.equals(other)).isFalse();
    }

    @Test
    void equals_WithEqualObjects_ShouldReturnTrue() {
        // Given
        JobMessage jobMessage1 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage1.setMessageId("msg-1");

        JobMessage jobMessage2 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobMessage1.equals(jobMessage2)).isTrue();
    }

    @Test
    void equals_WithDifferentJobId_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage1 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage1.setMessageId("msg-1");

        JobMessage jobMessage2 = new JobMessage("job-2", "exec-1", "Pipeline", "build", null);
        jobMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobMessage1.equals(jobMessage2)).isFalse();
    }

    @Test
    void equals_WithDifferentExecutionId_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage1 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage1.setMessageId("msg-1");

        JobMessage jobMessage2 = new JobMessage("job-1", "exec-2", "Pipeline", "build", null);
        jobMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobMessage1.equals(jobMessage2)).isFalse();
    }

    @Test
    void equals_WithDifferentMessageId_ShouldReturnFalse() {
        // Given
        JobMessage jobMessage1 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage1.setMessageId("msg-1");

        JobMessage jobMessage2 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage2.setMessageId("msg-2");

        // When & Then
        assertThat(jobMessage1.equals(jobMessage2)).isFalse();
    }

    @Test
    void hashCode_WithEqualObjects_ShouldReturnSameHashCode() {
        // Given
        JobMessage jobMessage1 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage1.setMessageId("msg-1");

        JobMessage jobMessage2 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobMessage1.hashCode()).isEqualTo(jobMessage2.hashCode());
    }

    @Test
    void hashCode_WithDifferentObjects_ShouldReturnDifferentHashCodes() {
        // Given
        JobMessage jobMessage1 = new JobMessage("job-1", "exec-1", "Pipeline", "build", null);
        jobMessage1.setMessageId("msg-1");

        JobMessage jobMessage2 = new JobMessage("job-2", "exec-1", "Pipeline", "build", null);
        jobMessage2.setMessageId("msg-1");

        // When & Then
        assertThat(jobMessage1.hashCode()).isNotEqualTo(jobMessage2.hashCode());
    }

    @Test
    void toString_ShouldContainAllFields() {
        // Given
        JobMessage jobMessage = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);
        jobMessage.setRetryCount(2);

        // When
        String result = jobMessage.toString();

        // Then
        assertThat(result).contains("job-1");
        assertThat(result).contains("exec-1");
        assertThat(result).contains("Test Pipeline");
        assertThat(result).contains("build");
        assertThat(result).contains("2");
    }

    @Test
    void toString_WithNullJob_ShouldHandleGracefully() {
        // Given
        JobMessage jobMessage = new JobMessage("job-1", "exec-1", "Test Pipeline", "build", null);

        // When
        String result = jobMessage.toString();

        // Then
        assertThat(result).contains("job-1");
        assertThat(result).contains("exec-1");
        assertThat(result).contains("Test Pipeline");
        assertThat(result).contains("build");
        assertThat(result).contains("null");
    }
}
