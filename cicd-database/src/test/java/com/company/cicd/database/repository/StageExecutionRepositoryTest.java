package com.company.cicd.database.repository;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.config.TestConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

/**
 * Integration tests for StageExecutionRepository.
 */
@DataJpaTest(excludeAutoConfiguration = {
    RabbitAutoConfiguration.class,
    FlywayAutoConfiguration.class,
    LiquibaseAutoConfiguration.class
})
@ContextConfiguration(classes = TestConfig.class)
@ActiveProfiles("test")
public class StageExecutionRepositoryTest {

        @Autowired
        private TestEntityManager entityManager;

        @Autowired
        private StageExecutionRepository repository;

        private PipelineExecution pipelineExecution;

        @BeforeEach
        void setUp() {
                pipelineExecution = new PipelineExecution("test-pipeline", LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING,
                                1);
                pipelineExecution.setGitHash("test-hash");
                pipelineExecution.setGitBranch("main");
                pipelineExecution.setGitRepo("https://github.com/test/repo.git");
                entityManager.persistAndFlush(pipelineExecution);
        }

        @Test
        void testFindByPipelineExecutionAndStageName() {
                // Given
                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                StageExecution stage2 = createStageExecution("test", ExecutionStatus.FAILED);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);

                // When
                Optional<StageExecution> found1 = repository.findByPipelineExecutionAndStageName(pipelineExecution,
                                "build");
                Optional<StageExecution> found2 = repository.findByPipelineExecutionAndStageName(pipelineExecution,
                                "test");
                Optional<StageExecution> notFound = repository.findByPipelineExecutionAndStageName(pipelineExecution,
                                "deploy");

                // Then
                assertThat(found1).isPresent();
                assertThat(found1.get().getStageName()).isEqualTo("build");
                assertThat(found1.get().getPipelineExecution()).isEqualTo(pipelineExecution);

                assertThat(found2).isPresent();
                assertThat(found2.get().getStageName()).isEqualTo("test");
                assertThat(found2.get().getPipelineExecution()).isEqualTo(pipelineExecution);

                assertThat(notFound).isEmpty();
        }

        @Test
        void testFindByPipelineExecutionOrderByStartTime() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                stage1.setStartTime(baseTime.minusHours(2));

                StageExecution stage2 = createStageExecution("test", ExecutionStatus.FAILED);
                stage2.setStartTime(baseTime.minusHours(1));

                StageExecution stage3 = createStageExecution("deploy", ExecutionStatus.PENDING);
                stage3.setStartTime(baseTime);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                List<StageExecution> stages = repository.findByPipelineExecutionOrderByStartTime(pipelineExecution);

                // Then
                assertThat(stages).hasSize(3);
                assertThat(stages.get(0).getStageName()).isEqualTo("build"); // Earliest first
                assertThat(stages.get(1).getStageName()).isEqualTo("test");
                assertThat(stages.get(2).getStageName()).isEqualTo("deploy");
        }

        @Test
        void testFindByPipelineNameOrderByStartTimeDesc() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                stage1.setStartTime(baseTime.minusHours(2));

                StageExecution stage2 = createStageExecution("test", ExecutionStatus.FAILED);
                stage2.setStartTime(baseTime.minusHours(1));

                StageExecution stage3 = createStageExecution("deploy", ExecutionStatus.PENDING);
                stage3.setStartTime(baseTime);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                List<StageExecution> stages = repository.findByPipelineNameOrderByStartTimeDesc("test-pipeline");

                // Then
                assertThat(stages).hasSize(3);
                assertThat(stages.get(0).getStageName()).isEqualTo("deploy"); // Latest first
                assertThat(stages.get(1).getStageName()).isEqualTo("test");
                assertThat(stages.get(2).getStageName()).isEqualTo("build");
        }

        @Test
        void testFindByPipelineNameAndStageNameOrderByStartTimeDesc() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                stage1.setStartTime(baseTime.minusHours(2));

                StageExecution stage2 = createStageExecution("build", ExecutionStatus.FAILED);
                stage2.setStartTime(baseTime.minusHours(1));

                StageExecution stage3 = createStageExecution("test", ExecutionStatus.PENDING);
                stage3.setStartTime(baseTime);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                List<StageExecution> buildStages = repository
                                .findByPipelineNameAndStageNameOrderByStartTimeDesc("test-pipeline", "build");
                List<StageExecution> testStages = repository.findByPipelineNameAndStageNameOrderByStartTimeDesc(
                                "test-pipeline",
                                "test");
                List<StageExecution> deployStages = repository
                                .findByPipelineNameAndStageNameOrderByStartTimeDesc("test-pipeline", "deploy");

                // Then
                assertThat(buildStages).hasSize(2);
                assertThat(buildStages.get(0).getStartTime()).isEqualTo(baseTime.minusHours(1)); // Latest first
                assertThat(buildStages.get(1).getStartTime()).isEqualTo(baseTime.minusHours(2));

                assertThat(testStages).hasSize(1);
                assertThat(testStages.get(0).getStageName()).isEqualTo("test");

                assertThat(deployStages).isEmpty();
        }

        @Test
        void testFindByStatus() {
                // Given
                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                StageExecution stage2 = createStageExecution("test", ExecutionStatus.FAILED);
                StageExecution stage3 = createStageExecution("deploy", ExecutionStatus.SUCCESS);
                StageExecution stage4 = createStageExecution("build", ExecutionStatus.PENDING);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);
                entityManager.persistAndFlush(stage4);

                // When
                List<StageExecution> successStages = repository.findByStatus(ExecutionStatus.SUCCESS);
                List<StageExecution> failedStages = repository.findByStatus(ExecutionStatus.FAILED);
                List<StageExecution> pendingStages = repository.findByStatus(ExecutionStatus.PENDING);
                List<StageExecution> runningStages = repository.findByStatus(ExecutionStatus.RUNNING);

                // Then
                assertThat(successStages).hasSize(2);
                assertThat(successStages).allMatch(s -> s.getStatus() == ExecutionStatus.SUCCESS);

                assertThat(failedStages).hasSize(1);
                assertThat(failedStages.get(0).getStatus()).isEqualTo(ExecutionStatus.FAILED);

                assertThat(pendingStages).hasSize(1);
                assertThat(pendingStages.get(0).getStatus()).isEqualTo(ExecutionStatus.PENDING);

                assertThat(runningStages).isEmpty();
        }

        @Test
        void testFindByStartTimeBetween() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                stage1.setStartTime(baseTime.minusHours(2));

                StageExecution stage2 = createStageExecution("test", ExecutionStatus.FAILED);
                stage2.setStartTime(baseTime.minusHours(1));

                StageExecution stage3 = createStageExecution("deploy", ExecutionStatus.PENDING);
                stage3.setStartTime(baseTime.plusHours(1));

                StageExecution stage4 = createStageExecution("build", ExecutionStatus.SUCCESS);
                stage4.setStartTime(baseTime.plusHours(2));

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);
                entityManager.persistAndFlush(stage4);

                // When
                List<StageExecution> recentStages = repository.findByStartTimeBetween(
                                baseTime.minusHours(1), baseTime.plusHours(1));
                List<StageExecution> oldStages = repository.findByStartTimeBetween(
                                baseTime.minusHours(3), baseTime.minusHours(1));
                List<StageExecution> futureStages = repository.findByStartTimeBetween(
                                baseTime.plusHours(1), baseTime.plusHours(3));

                // Then
                assertThat(recentStages).hasSize(2);
                assertThat(recentStages).contains(stage2, stage3);

                assertThat(oldStages).hasSize(2);
                assertThat(oldStages).contains(stage1, stage2);

                assertThat(futureStages).hasSize(2);
                assertThat(futureStages).contains(stage3, stage4);
        }

        @Test
        void testFindRunningExecutions() {
                // Given
                StageExecution stage1 = createStageExecution("build", ExecutionStatus.RUNNING);
                stage1.setEndTime(null);

                StageExecution stage2 = createStageExecution("test", ExecutionStatus.SUCCESS);
                stage2.setEndTime(LocalDateTime.of(2024, 1, 1, 12, 0, 0));

                StageExecution stage3 = createStageExecution("deploy", ExecutionStatus.RUNNING);
                stage3.setEndTime(null);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                List<StageExecution> runningStages = repository.findRunningExecutions();

                // Then
                assertThat(runningStages).hasSize(2);
                assertThat(runningStages).allMatch(s -> s.getEndTime() == null);
                assertThat(runningStages).contains(stage1, stage3);
        }

        @Test
        void testFindRunningExecutionsByPipelineName() {
                // Given
                StageExecution stage1 = createStageExecution("build", ExecutionStatus.RUNNING);
                stage1.setEndTime(null);

                StageExecution stage2 = createStageExecution("test", ExecutionStatus.RUNNING);
                stage2.setEndTime(null);

                // Create another pipeline
                PipelineExecution otherPipeline = new PipelineExecution("other-pipeline",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING, 1);
                entityManager.persistAndFlush(otherPipeline);

                StageExecution stage3 = new StageExecution("other-pipeline", "build",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.RUNNING, otherPipeline);
                stage3.setEndTime(null);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                List<StageExecution> testPipelineRunningStages = repository
                                .findRunningExecutionsByPipelineName("test-pipeline");
                List<StageExecution> otherPipelineRunningStages = repository
                                .findRunningExecutionsByPipelineName("other-pipeline");
                List<StageExecution> nonExistentRunningStages = repository
                                .findRunningExecutionsByPipelineName("non-existent");

                // Then
                assertThat(testPipelineRunningStages).hasSize(2);
                assertThat(testPipelineRunningStages).allMatch(s -> s.getPipelineName().equals("test-pipeline"));
                assertThat(testPipelineRunningStages).contains(stage1, stage2);

                assertThat(otherPipelineRunningStages).hasSize(1);
                assertThat(otherPipelineRunningStages.get(0).getPipelineName()).isEqualTo("other-pipeline");

                assertThat(nonExistentRunningStages).isEmpty();
        }

        @Test
        void testCountByPipelineNameAndStatus() {
                // Given
                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                StageExecution stage2 = createStageExecution("test", ExecutionStatus.FAILED);
                StageExecution stage3 = createStageExecution("deploy", ExecutionStatus.SUCCESS);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                long successCount = repository.countByPipelineNameAndStatus("test-pipeline", ExecutionStatus.SUCCESS);
                long failedCount = repository.countByPipelineNameAndStatus("test-pipeline", ExecutionStatus.FAILED);
                long pendingCount = repository.countByPipelineNameAndStatus("test-pipeline", ExecutionStatus.PENDING);
                long nonExistentCount = repository.countByPipelineNameAndStatus("non-existent",
                                ExecutionStatus.SUCCESS);

                // Then
                assertThat(successCount).isEqualTo(2);
                assertThat(failedCount).isEqualTo(1);
                assertThat(pendingCount).isEqualTo(0);
                assertThat(nonExistentCount).isEqualTo(0);
        }

        @Test
        void testCountByPipelineNameAndStageNameAndStatus() {
                // Given
                StageExecution stage1 = createStageExecution("build", ExecutionStatus.SUCCESS);
                StageExecution stage2 = createStageExecution("build", ExecutionStatus.FAILED);
                StageExecution stage3 = createStageExecution("test", ExecutionStatus.SUCCESS);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                long buildSuccessCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "build",
                                ExecutionStatus.SUCCESS);
                long buildFailedCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "build",
                                ExecutionStatus.FAILED);
                long testSuccessCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "test",
                                ExecutionStatus.SUCCESS);
                long nonExistentCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "deploy",
                                ExecutionStatus.SUCCESS);

                // Then
                assertThat(buildSuccessCount).isEqualTo(1);
                assertThat(buildFailedCount).isEqualTo(1);
                assertThat(testSuccessCount).isEqualTo(1);
                assertThat(nonExistentCount).isEqualTo(0);
        }

        @Test
        void testFindLatestByPipelineNameAndStageName() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                // Create different pipeline executions to avoid unique constraint violations
                PipelineExecution pipeline1 = new PipelineExecution("test-pipeline", baseTime.minusHours(3),
                                ExecutionStatus.PENDING, 2);
                pipeline1.setGitHash("hash1");
                pipeline1.setGitBranch("main");
                pipeline1.setGitRepo("https://github.com/test/repo.git");
                entityManager.persistAndFlush(pipeline1);

                PipelineExecution pipeline2 = new PipelineExecution("test-pipeline", baseTime.minusHours(2),
                                ExecutionStatus.PENDING, 3);
                pipeline2.setGitHash("hash2");
                pipeline2.setGitBranch("main");
                pipeline2.setGitRepo("https://github.com/test/repo.git");
                entityManager.persistAndFlush(pipeline2);

                StageExecution stage1 = new StageExecution("test-pipeline", "build", baseTime.minusHours(2),
                                ExecutionStatus.SUCCESS, pipeline1);
                StageExecution stage2 = new StageExecution("test-pipeline", "deploy", baseTime.minusHours(1),
                                ExecutionStatus.FAILED, pipeline2);
                StageExecution stage3 = new StageExecution("test-pipeline", "test", baseTime, ExecutionStatus.SUCCESS,
                                pipelineExecution);

                entityManager.persistAndFlush(stage1);
                entityManager.persistAndFlush(stage2);
                entityManager.persistAndFlush(stage3);

                // When
                Optional<StageExecution> latestBuild = repository.findLatestByPipelineNameAndStageName("test-pipeline",
                                "build");
                Optional<StageExecution> latestTest = repository.findLatestByPipelineNameAndStageName("test-pipeline",
                                "test");
                Optional<StageExecution> latestDeploy = repository.findLatestByPipelineNameAndStageName("test-pipeline",
                                "deploy");

                // Then
                assertThat(latestBuild).isPresent();
                assertThat(latestBuild.get().getStartTime()).isEqualTo(baseTime.minusHours(2)); // Latest build stage

                assertThat(latestTest).isPresent();
                assertThat(latestTest.get().getStageName()).isEqualTo("test");

                assertThat(latestDeploy).isPresent();
                assertThat(latestDeploy.get().getStageName()).isEqualTo("deploy");
        }

        private StageExecution createStageExecution(String stageName, ExecutionStatus status) {
                StageExecution stage = new StageExecution("test-pipeline", stageName,
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0), status,
                                pipelineExecution);
                return stage;
        }
}