package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RabbitMQJobPublisherInnerClassesTest {

    @Test
    void testJobMessage_Constructor() {
        // Given
        String jobId = "job-123";
        String jobName = "test-job";
        String stage = "build";
        String pipelineName = "test-pipeline";
        String image = "openjdk:21";
        List<String> script = List.of("echo 'Hello'");
        List<String> needs = List.of("compile");
        String workingDirectory = "/workspace";
        Map<String, String> volumeMounts = new HashMap<>();
        volumeMounts.put("/host", "/container");
        String executionId = "exec-123";
        Integer runNumber = 1;
        String branch = "main";
        String commit = "abc123";

        // When
        RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
            jobId, jobName, stage, pipelineName, image, script, needs,
            workingDirectory, volumeMounts, executionId, runNumber, branch, commit
        );

        // Then
        assertEquals(jobId, jobMessage.getJobId());
        assertEquals(jobName, jobMessage.getJobName());
        assertEquals(stage, jobMessage.getStage());
        assertEquals(pipelineName, jobMessage.getPipelineName());
        assertEquals(image, jobMessage.getImage());
        assertEquals(script, jobMessage.getScript());
        assertEquals(needs, jobMessage.getNeeds());
        assertEquals(workingDirectory, jobMessage.getWorkingDirectory());
        assertEquals(volumeMounts, jobMessage.getVolumeMounts());
        assertEquals(executionId, jobMessage.getExecutionId());
        assertEquals(runNumber, jobMessage.getRunNumber());
        assertEquals(branch, jobMessage.getBranch());
        assertEquals(commit, jobMessage.getCommit());
    }

    @Test
    void testJobMessage_WithNullValues() {
        // Given
        String jobId = "job-123";
        String jobName = "test-job";
        String stage = "build";
        String pipelineName = "test-pipeline";
        String image = "openjdk:21";
        List<String> script = List.of("echo 'Hello'");
        List<String> needs = null;
        String workingDirectory = null;
        Map<String, String> volumeMounts = null;
        String executionId = "exec-123";
        Integer runNumber = 1;
        String branch = null;
        String commit = null;

        // When
        RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
            jobId, jobName, stage, pipelineName, image, script, needs,
            workingDirectory, volumeMounts, executionId, runNumber, branch, commit
        );

        // Then
        assertEquals(jobId, jobMessage.getJobId());
        assertEquals(jobName, jobMessage.getJobName());
        assertEquals(stage, jobMessage.getStage());
        assertEquals(pipelineName, jobMessage.getPipelineName());
        assertEquals(image, jobMessage.getImage());
        assertEquals(script, jobMessage.getScript());
        assertNull(jobMessage.getNeeds());
        assertNull(jobMessage.getWorkingDirectory());
        assertNull(jobMessage.getVolumeMounts());
        assertEquals(executionId, jobMessage.getExecutionId());
        assertEquals(runNumber, jobMessage.getRunNumber());
        assertNull(jobMessage.getBranch());
        assertNull(jobMessage.getCommit());
    }

    @Test
    void testJobMessage_WithEmptyValues() {
        // Given
        String jobId = "job-123";
        String jobName = "test-job";
        String stage = "build";
        String pipelineName = "test-pipeline";
        String image = "openjdk:21";
        List<String> script = List.of();
        List<String> needs = List.of();
        String workingDirectory = "";
        Map<String, String> volumeMounts = new HashMap<>();
        String executionId = "exec-123";
        Integer runNumber = 1;
        String branch = "";
        String commit = "";

        // When
        RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
            jobId, jobName, stage, pipelineName, image, script, needs,
            workingDirectory, volumeMounts, executionId, runNumber, branch, commit
        );

        // Then
        assertEquals(jobId, jobMessage.getJobId());
        assertEquals(jobName, jobMessage.getJobName());
        assertEquals(stage, jobMessage.getStage());
        assertEquals(pipelineName, jobMessage.getPipelineName());
        assertEquals(image, jobMessage.getImage());
        assertEquals(script, jobMessage.getScript());
        assertEquals(needs, jobMessage.getNeeds());
        assertEquals(workingDirectory, jobMessage.getWorkingDirectory());
        assertEquals(volumeMounts, jobMessage.getVolumeMounts());
        assertEquals(executionId, jobMessage.getExecutionId());
        assertEquals(runNumber, jobMessage.getRunNumber());
        assertEquals(branch, jobMessage.getBranch());
        assertEquals(commit, jobMessage.getCommit());
    }

    @Test
    void testJobMessage_WithComplexValues() {
        // Given
        String jobId = "job-123";
        String jobName = "test-job";
        String stage = "build";
        String pipelineName = "test-pipeline";
        String image = "openjdk:21";
        List<String> script = List.of("echo 'Hello'", "echo 'World'", "echo 'Test'");
        List<String> needs = List.of("compile", "package");
        String workingDirectory = "/workspace/project";
        Map<String, String> volumeMounts = new HashMap<>();
        volumeMounts.put("/host/path", "/container/path");
        volumeMounts.put("/another/host", "/another/container");
        String executionId = "exec-123";
        Integer runNumber = 42;
        String branch = "feature/new-feature";
        String commit = "abcdef1234567890";

        // When
        RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
            jobId, jobName, stage, pipelineName, image, script, needs,
            workingDirectory, volumeMounts, executionId, runNumber, branch, commit
        );

        // Then
        assertEquals(jobId, jobMessage.getJobId());
        assertEquals(jobName, jobMessage.getJobName());
        assertEquals(stage, jobMessage.getStage());
        assertEquals(pipelineName, jobMessage.getPipelineName());
        assertEquals(image, jobMessage.getImage());
        assertEquals(script, jobMessage.getScript());
        assertEquals(needs, jobMessage.getNeeds());
        assertEquals(workingDirectory, jobMessage.getWorkingDirectory());
        assertEquals(volumeMounts, jobMessage.getVolumeMounts());
        assertEquals(executionId, jobMessage.getExecutionId());
        assertEquals(runNumber, jobMessage.getRunNumber());
        assertEquals(branch, jobMessage.getBranch());
        assertEquals(commit, jobMessage.getCommit());
    }

    @Test
    void testGitMetadata_Constructor() {
        // Given
        String branch = "main";
        String commit = "abc123";
        PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.GITHUB;
        String gitHubUrl = "https://github.com/user/repo";

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, repositoryType, gitHubUrl);

        // Then
        assertEquals(branch, gitMetadata.getBranch());
        assertEquals(commit, gitMetadata.getCommit());
        assertEquals(repositoryType, gitMetadata.getRepositoryType());
        assertEquals(gitHubUrl, gitMetadata.getGitHubUrl());
    }

    @Test
    void testGitMetadata_WithNullValues() {
        // Given
        String branch = null;
        String commit = null;
        PipelineExecutionRequest.RepositoryType repositoryType = null;
        String gitHubUrl = null;

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, repositoryType, gitHubUrl);

        // Then
        assertNull(gitMetadata.getBranch());
        assertNull(gitMetadata.getCommit());
        assertNull(gitMetadata.getRepositoryType());
        assertNull(gitMetadata.getGitHubUrl());
    }

    @Test
    void testGitMetadata_WithEmptyValues() {
        // Given
        String branch = "";
        String commit = "";
        PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.LOCAL;
        String gitHubUrl = "";

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, repositoryType, gitHubUrl);

        // Then
        assertEquals(branch, gitMetadata.getBranch());
        assertEquals(commit, gitMetadata.getCommit());
        assertEquals(repositoryType, gitMetadata.getRepositoryType());
        assertEquals(gitHubUrl, gitMetadata.getGitHubUrl());
    }

    @Test
    void testGitMetadata_WithComplexValues() {
        // Given
        String branch = "feature/very-long-branch-name-with-special-chars-123";
        String commit = "abcdef1234567890abcdef1234567890abcdef12";
        PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.GITHUB;
        String gitHubUrl = "https://bitbucket.org/user/repo.git";

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, repositoryType, gitHubUrl);

        // Then
        assertEquals(branch, gitMetadata.getBranch());
        assertEquals(commit, gitMetadata.getCommit());
        assertEquals(repositoryType, gitMetadata.getRepositoryType());
        assertEquals(gitHubUrl, gitMetadata.getGitHubUrl());
    }

    @Test
    void testGitMetadata_WithSpecialCharacters() {
        // Given
        String branch = "feature/branch-with-dashes_and_underscores.and.dots";
        String commit = "1234567890abcdef!@#$%^&*()";
        PipelineExecutionRequest.RepositoryType repositoryType = PipelineExecutionRequest.RepositoryType.GITHUB;
        String gitHubUrl = "https://github.com/user/repo-with-special-chars.git";

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, repositoryType, gitHubUrl);

        // Then
        assertEquals(branch, gitMetadata.getBranch());
        assertEquals(commit, gitMetadata.getCommit());
        assertEquals(repositoryType, gitMetadata.getRepositoryType());
        assertEquals(gitHubUrl, gitMetadata.getGitHubUrl());
    }

    @Test
    void testGitMetadata_WithUnicodeCharacters() {
        // Given
        String branch = "feature/unicode-branch-name";
        String commit = "abc123unicode456def";

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, null, null);

        // Then
        assertEquals(branch, gitMetadata.getBranch());
        assertEquals(commit, gitMetadata.getCommit());
        assertNull(gitMetadata.getRepositoryType());
        assertNull(gitMetadata.getGitHubUrl());
    }

    @Test
    void testGitMetadata_WithVeryLongValues() {
        // Given
        String branch = "a".repeat(1000);
        String commit = "b".repeat(1000);

        // When
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            branch, commit, null, null);

        // Then
        assertEquals(branch, gitMetadata.getBranch());
        assertEquals(commit, gitMetadata.getCommit());
        assertNull(gitMetadata.getRepositoryType());
        assertNull(gitMetadata.getGitHubUrl());
    }

    @Test
    void testJobMessage_AllGetters() {
        // Given
        RabbitMQJobPublisher.JobMessage jobMessage = new RabbitMQJobPublisher.JobMessage(
            "job-123", "test-job", "build", "test-pipeline", "openjdk:21",
            List.of("echo 'Hello'"), List.of("compile"), "/workspace",
            new HashMap<>(), "exec-123", 1, "main", "abc123"
        );

        // When & Then
        assertDoesNotThrow(() -> {
            jobMessage.getJobId();
            jobMessage.getJobName();
            jobMessage.getStage();
            jobMessage.getPipelineName();
            jobMessage.getImage();
            jobMessage.getScript();
            jobMessage.getNeeds();
            jobMessage.getWorkingDirectory();
            jobMessage.getVolumeMounts();
            jobMessage.getExecutionId();
            jobMessage.getRunNumber();
            jobMessage.getBranch();
            jobMessage.getCommit();
        });
    }

    @Test
    void testGitMetadata_AllGetters() {
        // Given
        RabbitMQJobPublisher.GitMetadata gitMetadata = new RabbitMQJobPublisher.GitMetadata(
            "main", "abc123", PipelineExecutionRequest.RepositoryType.GITHUB, "https://github.com/user/repo");

        // When & Then
        assertDoesNotThrow(() -> {
            gitMetadata.getBranch();
            gitMetadata.getCommit();
            gitMetadata.getRepositoryType();
            gitMetadata.getGitHubUrl();
        });
    }
}
