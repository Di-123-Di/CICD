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

/**
 * Integration tests for ExecutionTrackingService.
 */
@SpringBootTest(classes = TestConfig.class)
@ActiveProfiles("test")
@TestPropertySource(properties = {
                "spring.datasource.url=jdbc:h2:mem:testdb",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.datasource.driver-class-name=org.h2.Driver"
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
                executionTrackingService.createPipelineExecution("pipeline1", "abc123", "main",
                                "https://github.com/test/repo1.git");
                executionTrackingService.createPipelineExecution("pipeline2", "def456", "develop",
                                "https://github.com/test/repo2.git");
                executionTrackingService.createPipelineExecution("pipeline1", "ghi789", "main",
                                "https://github.com/test/repo1.git");

                // When
                List<PipelineExecution> executions = executionTrackingService.getPipelineExecutions("pipeline1");

                // Then
                assertThat(executions).hasSize(2);
                assertThat(executions.get(0).getRunNo()).isEqualTo(2); // Latest run first
                assertThat(executions.get(1).getRunNo()).isEqualTo(1);
        }
}
