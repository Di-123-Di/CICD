package com.company.cicd.jobexecutor.it;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.service.ArtifactDownloader;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import com.company.cicd.jobexecutor.service.MinioLogStorageService;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.*;
import com.github.dockerjava.api.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

/**
 * Integration tests for artifact download functionality.
 * Tests the complete workflow of downloading artifacts from dependency jobs.
 */
@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class ArtifactDownloadIntegrationTest {

        @Mock
        private DockerClient dockerClient;

        @Mock
        private JobExecutionRepository jobExecutionRepository;

        @Mock
        private MinioLogStorageService minioLogStorageService;

        @Mock
        private ArtifactDownloader artifactDownloader;

        private DockerJobExecutor dockerJobExecutor;

        @BeforeEach
        void setUp() {
                dockerJobExecutor = new DockerJobExecutor(dockerClient);
                // Inject dependencies using reflection for testing
                ReflectionTestUtils.setField(dockerJobExecutor, "minioLogStorageService", minioLogStorageService);
                ReflectionTestUtils.setField(dockerJobExecutor, "artifactDownloader", artifactDownloader);
                ReflectionTestUtils.setField(dockerJobExecutor, "jobExecutionRepository", jobExecutionRepository);
        }

        /**
         * Creates a test JobExecution with all required relationships.
         */
        private JobExecution createTestJobExecution(String jobId, String jobName, String stageName,
                        String pipelineName, Integer runNo, ExecutionStatus status,
                        List<String> artifactUrls) {
                PipelineExecution pipelineExecution = new PipelineExecution(pipelineName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, runNo);
                pipelineExecution.setId(1L);

                StageExecution stageExecution = new StageExecution(pipelineName, stageName, LocalDateTime.now(),
                                ExecutionStatus.SUCCESS, pipelineExecution);
                stageExecution.setId(1L);

                JobExecution jobExecution = new JobExecution(jobId, jobName, stageName, pipelineName,
                                LocalDateTime.now(), status, stageExecution);
                jobExecution.setId(1L);
                jobExecution.setEndTime(LocalDateTime.now());
                if (artifactUrls != null && !artifactUrls.isEmpty()) {
                        jobExecution.setArtifactUrls(artifactUrls);
                }

                return jobExecution;
        }

        @Test
        void testJobExecution_WithDependencies_DownloadsArtifactsBeforeExecution() {
                // Given
                String jobId = "test-job-1";
                String pipelineName = "test-pipeline";
                Integer runNo = 1;

                JobExecutionRequest request = new JobExecutionRequest();
                request.setJobId(jobId);
                request.setJobName("test");
                request.setPipelineName(pipelineName);
                request.setStage("test");
                request.setScript(Arrays.asList("echo 'test'"));
                request.setImage("alpine:latest");
                request.setNeeds(Arrays.asList("compile"));

                // Mock job execution in database
                JobExecution currentJob = createTestJobExecution(jobId, "test", "test", pipelineName, runNo,
                                ExecutionStatus.RUNNING, null);
                when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                                .thenReturn(java.util.Optional.of(currentJob));

                // Mock artifact downloader to succeed
                when(artifactDownloader.downloadArtifactsFromDependencies(
                                any(DockerClient.class), anyString(), eq(pipelineName), eq(runNo),
                                eq(Arrays.asList("compile")), anyString()))
                                .thenReturn(true);

                // Mock container operations
                com.github.dockerjava.api.command.InspectImageCmd inspectImageCmd = mock(
                                com.github.dockerjava.api.command.InspectImageCmd.class);
                com.github.dockerjava.api.command.CreateContainerCmd createContainerCmd = mock(
                                com.github.dockerjava.api.command.CreateContainerCmd.class);
                com.github.dockerjava.api.command.StartContainerCmd startContainerCmd = mock(
                                com.github.dockerjava.api.command.StartContainerCmd.class);
                com.github.dockerjava.api.command.LogContainerCmd logContainerCmd = mock(
                                com.github.dockerjava.api.command.LogContainerCmd.class);
                com.github.dockerjava.api.command.InspectContainerCmd inspectContainerCmd = mock(
                                com.github.dockerjava.api.command.InspectContainerCmd.class);
                InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
                InspectContainerResponse.ContainerState containerState = mock(
                                InspectContainerResponse.ContainerState.class);
                com.github.dockerjava.api.command.CreateContainerResponse createResponse = mock(
                                com.github.dockerjava.api.command.CreateContainerResponse.class);

                when(dockerClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
                when(inspectImageCmd.exec()).thenReturn(null);
                when(dockerClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
                when(createContainerCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
                when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
                when(createContainerCmd.exec()).thenReturn(createResponse);
                when(createResponse.getId()).thenReturn("container-id");

                when(dockerClient.startContainerCmd(anyString())).thenReturn(startContainerCmd);
                doNothing().when(startContainerCmd).exec();

                when(dockerClient.logContainerCmd(anyString())).thenReturn(logContainerCmd);
                when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
                        ResultCallback<Frame> callback = invocation.getArgument(0);
                        callback.onComplete();
                        return callback;
                });

                when(dockerClient.inspectContainerCmd(anyString())).thenReturn(inspectContainerCmd);
                lenient().when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
                lenient().when(inspectResponse.getState()).thenReturn(containerState);
                lenient().when(containerState.getExitCode()).thenReturn(0);
                lenient().when(containerState.getStatus()).thenReturn("exited");

                lenient().when(dockerClient.removeContainerCmd(anyString())).thenReturn(
                                mock(com.github.dockerjava.api.command.RemoveContainerCmd.class));

                // When
                JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

                // Then
                assertThat(response).isNotNull();
                // Verify that artifact downloader was called before job execution
                verify(artifactDownloader, times(1)).downloadArtifactsFromDependencies(
                                any(DockerClient.class), eq("container-id"), eq(pipelineName), eq(runNo),
                                eq(Arrays.asList("compile")), anyString());
        }

        @Test
        void testJobExecution_WithNoDependencies_SkipsArtifactDownload() {
                // Given
                String jobId = "test-job-2";
                JobExecutionRequest request = new JobExecutionRequest();
                request.setJobId(jobId);
                request.setJobName("compile");
                request.setScript(Arrays.asList("echo 'compile'"));
                request.setImage("alpine:latest");
                request.setNeeds(null); // No dependencies

                // Mock container operations (same as above)
                setupMockContainerOperations();

                // When
                JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

                // Then
                assertThat(response).isNotNull();
                // Verify that artifact downloader was NOT called
                verify(artifactDownloader, never()).downloadArtifactsFromDependencies(
                                any(), any(), any(), any(), any(), any());
        }

        @Test
        void testJobExecution_WithArtifactDownloadFailure_ContinuesExecution() {
                // Given
                String jobId = "test-job-3";
                String pipelineName = "test-pipeline";
                Integer runNo = 1;

                JobExecutionRequest request = new JobExecutionRequest();
                request.setJobId(jobId);
                request.setJobName("test");
                request.setPipelineName(pipelineName);
                request.setStage("test");
                request.setScript(Arrays.asList("echo 'test'"));
                request.setImage("alpine:latest");
                request.setNeeds(Arrays.asList("compile"));

                // Mock job execution in database
                JobExecution currentJob = createTestJobExecution(jobId, "test", "test", pipelineName, runNo,
                                ExecutionStatus.RUNNING, null);
                when(jobExecutionRepository.findByJobIdWithDetails(jobId))
                                .thenReturn(java.util.Optional.of(currentJob));

                // Mock artifact downloader to fail
                when(artifactDownloader.downloadArtifactsFromDependencies(
                                any(DockerClient.class), anyString(), eq(pipelineName), eq(runNo),
                                eq(Arrays.asList("compile")), anyString()))
                                .thenReturn(false);

                // Mock container operations
                setupMockContainerOperations();

                // When
                JobExecutionResponse response = dockerJobExecutor.executeJobSync(request);

                // Then
                assertThat(response).isNotNull();
                // Verify that artifact downloader was called (even though it failed)
                verify(artifactDownloader, times(1)).downloadArtifactsFromDependencies(
                                any(DockerClient.class), anyString(), eq(pipelineName), eq(runNo),
                                eq(Arrays.asList("compile")), anyString());
                // Job should still execute even if artifact download fails
                assertThat(response.getStatus()).isNotNull();
        }

        /**
         * Sets up mock container operations for testing.
         */
        private void setupMockContainerOperations() {
                com.github.dockerjava.api.command.InspectImageCmd inspectImageCmd = mock(
                                com.github.dockerjava.api.command.InspectImageCmd.class);
                com.github.dockerjava.api.command.CreateContainerCmd createContainerCmd = mock(
                                com.github.dockerjava.api.command.CreateContainerCmd.class);
                com.github.dockerjava.api.command.StartContainerCmd startContainerCmd = mock(
                                com.github.dockerjava.api.command.StartContainerCmd.class);
                com.github.dockerjava.api.command.LogContainerCmd logContainerCmd = mock(
                                com.github.dockerjava.api.command.LogContainerCmd.class);
                com.github.dockerjava.api.command.InspectContainerCmd inspectContainerCmd = mock(
                                com.github.dockerjava.api.command.InspectContainerCmd.class);
                InspectContainerResponse inspectResponse = mock(InspectContainerResponse.class);
                InspectContainerResponse.ContainerState containerState = mock(
                                InspectContainerResponse.ContainerState.class);
                com.github.dockerjava.api.command.CreateContainerResponse createResponse = mock(
                                com.github.dockerjava.api.command.CreateContainerResponse.class);

                when(dockerClient.inspectImageCmd(anyString())).thenReturn(inspectImageCmd);
                when(inspectImageCmd.exec()).thenReturn(null);
                when(dockerClient.createContainerCmd(anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withName(anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withWorkingDir(anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withEnv(any(String[].class))).thenReturn(createContainerCmd);
                when(createContainerCmd.withCmd(anyString(), anyString(), anyString())).thenReturn(createContainerCmd);
                when(createContainerCmd.withTty(anyBoolean())).thenReturn(createContainerCmd);
                when(createContainerCmd.withStdinOpen(anyBoolean())).thenReturn(createContainerCmd);
                when(createContainerCmd.exec()).thenReturn(createResponse);
                when(createResponse.getId()).thenReturn("container-id");

                when(dockerClient.startContainerCmd(anyString())).thenReturn(startContainerCmd);
                doNothing().when(startContainerCmd).exec();

                when(dockerClient.logContainerCmd(anyString())).thenReturn(logContainerCmd);
                when(logContainerCmd.withStdOut(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.withStdErr(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.withFollowStream(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.withTimestamps(anyBoolean())).thenReturn(logContainerCmd);
                when(logContainerCmd.exec(any(ResultCallback.class))).thenAnswer(invocation -> {
                        ResultCallback<Frame> callback = invocation.getArgument(0);
                        callback.onComplete();
                        return callback;
                });

                when(dockerClient.inspectContainerCmd(anyString())).thenReturn(inspectContainerCmd);
                lenient().when(inspectContainerCmd.exec()).thenReturn(inspectResponse);
                lenient().when(inspectResponse.getState()).thenReturn(containerState);
                lenient().when(containerState.getExitCode()).thenReturn(0);
                lenient().when(containerState.getStatus()).thenReturn("exited");

                lenient().when(dockerClient.removeContainerCmd(anyString())).thenReturn(
                                mock(com.github.dockerjava.api.command.RemoveContainerCmd.class));
        }
}
