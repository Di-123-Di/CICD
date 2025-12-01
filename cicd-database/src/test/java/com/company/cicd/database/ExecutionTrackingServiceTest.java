package com.company.cicd.database;

import com.company.cicd.database.entity.*;
import com.company.cicd.database.service.ExecutionTrackingService;
import com.company.cicd.database.config.TestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for ExecutionTrackingService.
 */
@SpringBootTest(classes = TestConfig.class)
@ActiveProfiles("test")
@TestPropertySource(properties = {
                "spring.datasource.url=jdbc:h2:mem:testdb",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.flyway.enabled=false",
                "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
public class ExecutionTrackingServiceTest {

        @Autowired
        private ExecutionTrackingService executionTrackingService;

        @Test
        public void testCreatePipelineExecution() {
                // Given
                String pipelineName = "test-pipeline";
                String gitHash = "abc123";
                String gitBranch = "main";
                String gitRepo = "https://github.com/test/repo.git";

                // When
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                pipelineName, gitHash, gitBranch, gitRepo);

                // Then
                assertThat(pipelineExecution).isNotNull();
                assertThat(pipelineExecution.getId()).isNotNull();
                assertThat(pipelineExecution.getPipelineName()).isEqualTo(pipelineName);
                assertThat(pipelineExecution.getGitHash()).isEqualTo(gitHash);
                assertThat(pipelineExecution.getGitBranch()).isEqualTo(gitBranch);
                assertThat(pipelineExecution.getGitRepo()).isEqualTo(gitRepo);
                assertThat(pipelineExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
                assertThat(pipelineExecution.getRunNo()).isEqualTo(1);
                assertThat(pipelineExecution.getStartTime()).isNotNull();
        }

        @Test
        public void testCreateStageExecution() {
                // Given
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                "test-pipeline", "abc123", "main", "https://github.com/test/repo.git");
                String stageName = "build";

                // When
                StageExecution stageExecution = executionTrackingService.createStageExecution(
                                pipelineExecution.getId(), stageName);

                // Then
                assertThat(stageExecution).isNotNull();
                assertThat(stageExecution.getId()).isNotNull();
                assertThat(stageExecution.getPipelineName()).isEqualTo("test-pipeline");
                assertThat(stageExecution.getStageName()).isEqualTo(stageName);
                assertThat(stageExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
                assertThat(stageExecution.getPipelineExecution()).isEqualTo(pipelineExecution);
        }

        @Test
        public void testCreateJobExecution() {
                // Given
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                "test-pipeline", "abc123", "main", "https://github.com/test/repo.git");
                StageExecution stageExecution = executionTrackingService.createStageExecution(
                                pipelineExecution.getId(), "build");
                String jobName = "compile";

                // When
                String jobId = "test-job-id-1";
                JobExecution jobExecution = executionTrackingService.createJobExecution(
                                stageExecution.getId(), jobId, jobName);

                // Then
                assertThat(jobExecution).isNotNull();
                assertThat(jobExecution.getId()).isNotNull();
                assertThat(jobExecution.getJobName()).isEqualTo(jobName);
                assertThat(jobExecution.getStageName()).isEqualTo("build");
                assertThat(jobExecution.getPipelineName()).isEqualTo("test-pipeline");
                assertThat(jobExecution.getStatus()).isEqualTo(ExecutionStatus.PENDING);
                assertThat(jobExecution.getStageExecution()).isEqualTo(stageExecution);
        }

        @Test
        public void testUpdateJobExecution() {
                // Given
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                "test-pipeline", "abc123", "main", "https://github.com/test/repo.git");
                StageExecution stageExecution = executionTrackingService.createStageExecution(
                                pipelineExecution.getId(), "build");
                String jobId = "test-job-id-2";
                JobExecution jobExecution = executionTrackingService.createJobExecution(
                                stageExecution.getId(), jobId, "compile");

                // When
                LocalDateTime endTime = LocalDateTime.now();
                JobExecution updatedJob = executionTrackingService.updateJobExecution(
                                jobExecution.getId(), ExecutionStatus.FAILED, endTime);

                // Then
                assertThat(updatedJob.getStatus()).isEqualTo(ExecutionStatus.FAILED);
                assertThat(updatedJob.getEndTime()).isEqualTo(endTime);
        }

        @Test
        public void testFindPipelineExecutionById() {
                // Given
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                "test-pipeline", "abc123", "main", "https://github.com/test/repo.git");

                // When
                Optional<PipelineExecution> found = executionTrackingService.findPipelineExecutionById(
                                pipelineExecution.getId());

                // Then
                assertThat(found).isPresent();
                assertThat(found.get().getId()).isEqualTo(pipelineExecution.getId());
                assertThat(found.get().getPipelineName()).isEqualTo("test-pipeline");
        }

        @Test
        public void testGetPipelineExecutions() {
                // Given
                executionTrackingService.createPipelineExecution("pipeline1", "abc1230", "main",
                                "https://github.com/test/repo1.git");
                executionTrackingService.createPipelineExecution("pipeline2", "def4560", "develop",
                                "https://github.com/test/repo2.git");
                executionTrackingService.createPipelineExecution("pipeline1", "fed7890", "main",
                                "https://github.com/test/repo1.git");

                // When
                List<PipelineExecution> executions = executionTrackingService.getPipelineExecutions("pipeline1");

                // Then
                assertThat(executions).hasSize(2);
                assertThat(executions.get(0).getRunNo()).isEqualTo(2); // Latest run first
                assertThat(executions.get(1).getRunNo()).isEqualTo(1);
        }

        @Test
        public void testCreatePipelineExecutionWithNullGitMetadata() {
                // Given
                String pipelineName = "test-pipeline-null-git";

                // When
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                pipelineName, null, null, null);

                // Then
                assertThat(pipelineExecution).isNotNull();
                assertThat(pipelineExecution.getGitHash()).isNull();
                assertThat(pipelineExecution.getGitBranch()).isNull();
                assertThat(pipelineExecution.getGitRepo()).isNull();
        }

        @Test
        public void testCreatePipelineExecutionWithShortGitHash() {
                // Given
                String pipelineName = "test-pipeline-short-hash";
                String shortHash = "a1b2"; // 4 characters minimum

                // When
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                pipelineName, shortHash, "main", "https://github.com/test/repo.git");

                // Then
                assertThat(pipelineExecution).isNotNull();
                assertThat(pipelineExecution.getGitHash()).isEqualTo(shortHash);
        }

        @Test
        public void testCreatePipelineExecutionWithFullGitHash() {
                // Given
                String pipelineName = "test-pipeline-full-hash";
                String fullHash = "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2"; // 40 characters

                // When
                PipelineExecution pipelineExecution = executionTrackingService.createPipelineExecution(
                                pipelineName, fullHash, "feature/test", "git@github.com:test/repo.git");

                // Then
                assertThat(pipelineExecution).isNotNull();
                assertThat(pipelineExecution.getGitHash()).isEqualTo(fullHash);
                assertThat(pipelineExecution.getGitRepo()).isEqualTo("git@github.com:test/repo.git");
        }

        @Test
        public void testCreatePipelineExecutionWithInvalidGitHash() {
                // Given
                String pipelineName = "test-pipeline-invalid-hash";
                String invalidHash = "xyz123"; // Contains non-hex characters

                // When & Then
                assertThatThrownBy(() -> executionTrackingService.createPipelineExecution(
                                pipelineName, invalidHash, "main", "https://github.com/test/repo.git"))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("Invalid Git hash format");
        }

        @Test
        public void testCreatePipelineExecutionWithInvalidGitRepo() {
                // Given
                String pipelineName = "test-pipeline-invalid-repo";
                String invalidRepo = "not a valid url";

                // When & Then
                assertThatThrownBy(() -> executionTrackingService.createPipelineExecution(
                                pipelineName, "abc123", "main", invalidRepo))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("Invalid Git repository URL format");
        }

        @Test
        public void testCreatePipelineExecutionWithDifferentRepoFormats() {
                // Test HTTPS URL
                PipelineExecution exec1 = executionTrackingService.createPipelineExecution(
                                "pipeline-https", "aaa111", "main", "https://github.com/test/repo.git");
                assertThat(exec1.getGitRepo()).isEqualTo("https://github.com/test/repo.git");

                // Test SSH URL
                PipelineExecution exec2 = executionTrackingService.createPipelineExecution(
                                "pipeline-ssh", "bbb222", "main", "git@github.com:test/repo.git");
                assertThat(exec2.getGitRepo()).isEqualTo("git@github.com:test/repo.git");

                // Test file URL
                PipelineExecution exec3 = executionTrackingService.createPipelineExecution(
                                "pipeline-file", "ccc333", "main", "file:///local/repo");
                assertThat(exec3.getGitRepo()).isEqualTo("file:///local/repo");

                // Test local path
                PipelineExecution exec4 = executionTrackingService.createPipelineExecution(
                                "pipeline-local", "ddd444", "main", "/absolute/path/to/repo");
                assertThat(exec4.getGitRepo()).isEqualTo("/absolute/path/to/repo");
        }

        @Test
        public void testRunNumberAutoIncrement() {
                // Given
                String pipelineName = "test-pipeline-auto-increment";

                // When
                PipelineExecution exec1 = executionTrackingService.createPipelineExecution(
                                pipelineName, "eee555", "main", "https://github.com/test/repo.git");
                PipelineExecution exec2 = executionTrackingService.createPipelineExecution(
                                pipelineName, "fff666", "main", "https://github.com/test/repo.git");
                PipelineExecution exec3 = executionTrackingService.createPipelineExecution(
                                pipelineName, "aaa777", "develop", "https://github.com/test/repo.git");

                // Then
                assertThat(exec1.getRunNo()).isEqualTo(1);
                assertThat(exec2.getRunNo()).isEqualTo(2);
                assertThat(exec3.getRunNo()).isEqualTo(3);
        }

        @Test
        public void testGitMetadataPersistence() {
                // Given
                String pipelineName = "test-git-persistence";
                String gitHash = "abc1234";
                String gitBranch = "feature/git-metadata";
                String gitRepo = "https://github.com/company/cicd.git";

                // When
                PipelineExecution created = executionTrackingService.createPipelineExecution(
                                pipelineName, gitHash, gitBranch, gitRepo);
                Optional<PipelineExecution> retrieved = executionTrackingService.findPipelineExecutionById(
                                created.getId());

                // Then
                assertThat(retrieved).isPresent();
                PipelineExecution execution = retrieved.get();
                assertThat(execution.getGitHash()).isEqualTo(gitHash);
                assertThat(execution.getGitBranch()).isEqualTo(gitBranch);
                assertThat(execution.getGitRepo()).isEqualTo(gitRepo);
        }

        @Test
        public void testCreatePipelineExecutionWithEmptyPipelineName() {
                // When & Then
                assertThatThrownBy(() -> executionTrackingService.createPipelineExecution(
                                "", "abc123", "main", "https://github.com/test/repo.git"))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("Pipeline name cannot be null or empty");
        }
}
