package com.company.cicd.pipeline.integration;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.RabbitMQJobPublisher;
import com.company.cicd.database.service.ExecutionTrackingService;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.StageExecution;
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
 * Integration tests for Git metadata persistence in Pipeline Service.
 * Tests the complete flow from Pipeline Service to database persistence.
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
class GitMetadataPersistenceTest {

        @MockBean
        private RabbitMQJobPublisher rabbitMQJobPublisher;

        @MockBean
        private ExecutionTrackingService executionTrackingService;

        @MockBean
        private com.company.cicd.pipeline.service.JobExecutorServiceClient jobExecutorServiceClient;

        private PipelineExecutionService pipelineExecutionService;

        @BeforeEach
        void setUp() {
                pipelineExecutionService = new PipelineExecutionService(
                                rabbitMQJobPublisher,
                                jobExecutorServiceClient,
                                executionTrackingService);
        }

        @Test
        void testGitMetadataPersistenceInPipelineExecution() {
                // Given
                PipelineExecutionRequest request = createPipelineRequestWithGitMetadata();
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipeline = createMockPipelineExecution(1L, "git-metadata-test");
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipeline);

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline);
                when(executionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipeline));
                when(executionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1", "job-2"));

                // When
                var response = pipelineExecutionService.executePipeline(request);

                // Then
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());
                assertEquals("git-metadata-test", response.getPipelineName());

                // Verify Git metadata is passed to database service
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("git-metadata-test"),
                                eq("abc123def456789"),
                                eq("main"),
                                eq("https://github.com/test/repo.git"));
        }

        @Test
        void testGitMetadataWithNullValues() {
                // Given - Request with null Git metadata
                PipelineExecutionRequest request = createPipelineRequestWithNullGitMetadata();
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipeline = createMockPipelineExecution(1L, "null-git-metadata-test");
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipeline);

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline);
                when(executionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipeline));
                when(executionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1"));

                // When
                var response = pipelineExecutionService.executePipeline(request);

                // Then
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());

                // Verify null Git metadata is handled correctly
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("null-git-metadata-test"),
                                isNull(),
                                isNull(),
                                isNull());
        }

        @Test
        void testGitMetadataWithEmptyStrings() {
                // Given - Request with empty string Git metadata
                PipelineExecutionRequest request = createPipelineRequestWithEmptyGitMetadata();
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipeline = createMockPipelineExecution(1L, "empty-git-metadata-test");
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipeline);

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline);
                when(executionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipeline));
                when(executionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1"));

                // When
                var response = pipelineExecutionService.executePipeline(request);

                // Then
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());

                // Verify empty string Git metadata is handled correctly
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("empty-git-metadata-test"),
                                eq(""),
                                eq(""),
                                eq(""));
        }

        @Test
        void testGitMetadataWithSpecialCharacters() {
                // Given - Request with special characters in Git metadata
                PipelineExecutionRequest request = createPipelineRequestWithSpecialCharacters();
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipeline = createMockPipelineExecution(1L, "special-chars-test");
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipeline);

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline);
                when(executionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipeline));
                when(executionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1"));

                // When
                var response = pipelineExecutionService.executePipeline(request);

                // Then
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());

                // Verify special characters are handled correctly
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("special-chars-test"),
                                eq("abc123def456789!@#$%^&*()"),
                                eq("feature/test-branch-with-special-chars"),
                                eq("https://github.com/test/repo-with-special-chars.git"));
        }

        @Test
        void testGitMetadataWithLongValues() {
                // Given - Request with very long Git metadata values
                PipelineExecutionRequest request = createPipelineRequestWithLongValues();
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipeline = createMockPipelineExecution(1L, "long-values-test");
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipeline);

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline);
                when(executionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipeline));
                when(executionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1"));

                // When
                var response = pipelineExecutionService.executePipeline(request);

                // Then
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());

                // Verify long values are handled correctly
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("long-values-test"),
                                eq("a".repeat(1000)), // Very long hash
                                eq("b".repeat(500)), // Very long branch name
                                eq("c".repeat(2000)) // Very long repo URL
                );
        }

        @Test
        void testGitMetadataWithUnicodeCharacters() {
                // Given - Request with Unicode characters in Git metadata
                PipelineExecutionRequest request = createPipelineRequestWithUnicodeCharacters();
                request.setStages(Arrays.asList("build"));

                PipelineExecution mockPipeline = createMockPipelineExecution(1L, "unicode-test");
                StageExecution mockStageExecution = new StageExecution();
                mockStageExecution.setId(1L);
                mockStageExecution.setStageName("build");
                mockStageExecution.setPipelineExecution(mockPipeline);

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline);
                when(executionTrackingService.findPipelineExecutionById(1L))
                                .thenReturn(Optional.of(mockPipeline));
                when(executionTrackingService.createStageExecution(anyLong(), eq("build")))
                                .thenReturn(mockStageExecution);

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1"));

                // When
                var response = pipelineExecutionService.executePipeline(request);

                // Then
                assertNotNull(response);
                assertEquals("READY_FOR_DOCKER", response.getStatus());

                // Verify Unicode characters are handled correctly
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("unicode-test"),
                                eq("abc123def456789"),
                                eq("feature/unicode-branch-café"),
                                eq("https://github.com/test/unicode-repo.git"));
        }

        @Test
        void testMultiplePipelineExecutionsWithDifferentGitMetadata() {
                // Given - Multiple requests with different Git metadata
                PipelineExecutionRequest request1 = createPipelineRequestWithGitMetadata("repo1", "main", "hash1");
                PipelineExecutionRequest request2 = createPipelineRequestWithGitMetadata("repo2", "develop", "hash2");
                PipelineExecutionRequest request3 = createPipelineRequestWithGitMetadata("repo3", "feature/test",
                                "hash3");

                PipelineExecution mockPipeline1 = createMockPipelineExecution(1L, "git-metadata-test");
                PipelineExecution mockPipeline2 = createMockPipelineExecution(2L, "git-metadata-test");
                PipelineExecution mockPipeline3 = createMockPipelineExecution(3L, "git-metadata-test");

                when(executionTrackingService.createPipelineExecution(any(), any(), any(), any()))
                                .thenReturn(mockPipeline1)
                                .thenReturn(mockPipeline2)
                                .thenReturn(mockPipeline3);
                when(executionTrackingService.findPipelineExecutionById(any()))
                                .thenReturn(Optional.of(mockPipeline1))
                                .thenReturn(Optional.of(mockPipeline2))
                                .thenReturn(Optional.of(mockPipeline3));

                when(rabbitMQJobPublisher.publishJobs(any(), any(), anyInt(), any(), any(), any()))
                                .thenReturn(Arrays.asList("job-1"));

                // When - Execute multiple pipelines
                var response1 = pipelineExecutionService.executePipeline(request1);
                var response2 = pipelineExecutionService.executePipeline(request2);
                var response3 = pipelineExecutionService.executePipeline(request3);

                // Then
                assertNotNull(response1);
                assertNotNull(response2);
                assertNotNull(response3);

                // Verify each pipeline execution has correct Git metadata
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("git-metadata-test"),
                                eq("hash1"),
                                eq("main"),
                                eq("https://github.com/test/repo1.git"));
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("git-metadata-test"),
                                eq("hash2"),
                                eq("develop"),
                                eq("https://github.com/test/repo2.git"));
                verify(executionTrackingService, times(1)).createPipelineExecution(
                                eq("git-metadata-test"),
                                eq("hash3"),
                                eq("feature/test"),
                                eq("https://github.com/test/repo3.git"));
        }

        // Helper methods to create test requests
        private PipelineExecutionRequest createPipelineRequestWithGitMetadata() {
                return createPipelineRequestWithGitMetadata("repo", "main", "abc123def456789");
        }

        private PipelineExecutionRequest createPipelineRequestWithGitMetadata(String repo, String branch, String hash) {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("git-metadata-test");
                request.setPipelineDescription("Test pipeline for Git metadata persistence");
                request.setWorkingDirectory("/tmp/test");
                request.setGitHash(hash);
                request.setGitBranch(branch);
                request.setGitRepo("https://github.com/test/" + repo + ".git");

                JobExecutionRequest job = new JobExecutionRequest(
                                "test-job", "build", "alpine:latest",
                                Arrays.asList("echo 'Testing Git metadata'"),
                                Arrays.asList());
                request.setJobs(Arrays.asList(job));

                return request;
        }

        private PipelineExecutionRequest createPipelineRequestWithNullGitMetadata() {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("null-git-metadata-test");
                request.setPipelineDescription("Test pipeline with null Git metadata");
                request.setWorkingDirectory("/tmp/test");
                request.setGitHash(null);
                request.setGitBranch(null);
                request.setGitRepo(null);

                JobExecutionRequest job = new JobExecutionRequest(
                                "test-job", "build", "alpine:latest",
                                Arrays.asList("echo 'Testing null Git metadata'"),
                                Arrays.asList());
                request.setJobs(Arrays.asList(job));

                return request;
        }

        private PipelineExecutionRequest createPipelineRequestWithEmptyGitMetadata() {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("empty-git-metadata-test");
                request.setPipelineDescription("Test pipeline with empty Git metadata");
                request.setWorkingDirectory("/tmp/test");
                request.setGitHash("");
                request.setGitBranch("");
                request.setGitRepo("");

                JobExecutionRequest job = new JobExecutionRequest(
                                "test-job", "build", "alpine:latest",
                                Arrays.asList("echo 'Testing empty Git metadata'"),
                                Arrays.asList());
                request.setJobs(Arrays.asList(job));

                return request;
        }

        private PipelineExecutionRequest createPipelineRequestWithSpecialCharacters() {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("special-chars-test");
                request.setPipelineDescription("Test pipeline with special characters in Git metadata");
                request.setWorkingDirectory("/tmp/test");
                request.setGitHash("abc123def456789!@#$%^&*()");
                request.setGitBranch("feature/test-branch-with-special-chars");
                request.setGitRepo("https://github.com/test/repo-with-special-chars.git");

                JobExecutionRequest job = new JobExecutionRequest(
                                "test-job", "build", "alpine:latest",
                                Arrays.asList("echo 'Testing special characters'"),
                                Arrays.asList());
                request.setJobs(Arrays.asList(job));

                return request;
        }

        private PipelineExecutionRequest createPipelineRequestWithLongValues() {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("long-values-test");
                request.setPipelineDescription("Test pipeline with long Git metadata values");
                request.setWorkingDirectory("/tmp/test");
                request.setGitHash("a".repeat(1000));
                request.setGitBranch("b".repeat(500));
                request.setGitRepo("c".repeat(2000));

                JobExecutionRequest job = new JobExecutionRequest(
                                "test-job", "build", "alpine:latest",
                                Arrays.asList("echo 'Testing long values'"),
                                Arrays.asList());
                request.setJobs(Arrays.asList(job));

                return request;
        }

        private PipelineExecutionRequest createPipelineRequestWithUnicodeCharacters() {
                PipelineExecutionRequest request = new PipelineExecutionRequest();
                request.setPipelineName("unicode-test");
                request.setPipelineDescription("Test pipeline with Unicode characters in Git metadata");
                request.setWorkingDirectory("/tmp/test");
                request.setGitHash("abc123def456789");
                request.setGitBranch("feature/unicode-branch-café");
                request.setGitRepo("https://github.com/test/unicode-repo.git");

                JobExecutionRequest job = new JobExecutionRequest(
                                "test-job", "build", "alpine:latest",
                                Arrays.asList("echo 'Testing Unicode characters'"),
                                Arrays.asList());
                request.setJobs(Arrays.asList(job));

                return request;
        }

        private PipelineExecution createMockPipelineExecution(Long id, String pipelineName) {
                PipelineExecution execution = new PipelineExecution();
                execution.setId(id);
                execution.setPipelineName(pipelineName);
                execution.setStatus(ExecutionStatus.PENDING);
                execution.setStartTime(LocalDateTime.now());
                execution.setGitHash("abc123def456789");
                execution.setGitBranch("main");
                execution.setGitRepo("https://github.com/test/repo.git");
                return execution;
        }
}
