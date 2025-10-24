package com.company.cicd.database.repository;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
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
 * Integration tests for JobExecutionRepository.
 */
@DataJpaTest(excludeAutoConfiguration = {
    RabbitAutoConfiguration.class,
    FlywayAutoConfiguration.class,
    LiquibaseAutoConfiguration.class
})
@ContextConfiguration(classes = TestConfig.class)
@ActiveProfiles("test")
public class JobExecutionRepositoryTest {

        @Autowired
        private TestEntityManager entityManager;

        @Autowired
        private JobExecutionRepository repository;

        private PipelineExecution pipelineExecution;
        private StageExecution stageExecution;

        @BeforeEach
        void setUp() {
                LocalDateTime fixedTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);
                pipelineExecution = new PipelineExecution("test-pipeline", fixedTime, ExecutionStatus.PENDING,
                                1);
                pipelineExecution.setGitHash("test-hash");
                pipelineExecution.setGitBranch("main");
                pipelineExecution.setGitRepo("https://github.com/test/repo.git");
                entityManager.persistAndFlush(pipelineExecution);

                stageExecution = new StageExecution("test-pipeline", "build", fixedTime,
                                ExecutionStatus.PENDING,
                                pipelineExecution);
                entityManager.persistAndFlush(stageExecution);
        }

        @Test
        void testFindByStageExecutionAndJobName() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);

                // When
                Optional<JobExecution> found1 = repository.findByStageExecutionAndJobName(stageExecution, "compile");
                Optional<JobExecution> found2 = repository.findByStageExecutionAndJobName(stageExecution, "test");
                Optional<JobExecution> notFound = repository.findByStageExecutionAndJobName(stageExecution, "deploy");

                // Then
                assertThat(found1).isPresent();
                assertThat(found1.get().getJobName()).isEqualTo("compile");
                assertThat(found1.get().getStageExecution()).isEqualTo(stageExecution);

                assertThat(found2).isPresent();
                assertThat(found2.get().getJobName()).isEqualTo("test");
                assertThat(found2.get().getStageExecution()).isEqualTo(stageExecution);

                assertThat(notFound).isEmpty();
        }

        @Test
        void testFindByJobId() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);

                // When
                Optional<JobExecution> found1 = repository.findByJobId("job-1");
                Optional<JobExecution> found2 = repository.findByJobId("job-2");
                Optional<JobExecution> notFound = repository.findByJobId("job-3");

                // Then
                assertThat(found1).isPresent();
                assertThat(found1.get().getJobId()).isEqualTo("job-1");

                assertThat(found2).isPresent();
                assertThat(found2.get().getJobId()).isEqualTo("job-2");

                assertThat(notFound).isEmpty();
        }

        @Test
        void testFindByStageExecutionOrderByStartTime() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                job1.setStartTime(baseTime.minusHours(2));

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                job2.setStartTime(baseTime.minusHours(1));

                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.PENDING);
                job3.setStartTime(baseTime);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> jobs = repository.findByStageExecutionOrderByStartTime(stageExecution);

                // Then
                assertThat(jobs).hasSize(3);
                assertThat(jobs.get(0).getJobName()).isEqualTo("compile"); // Earliest first
                assertThat(jobs.get(1).getJobName()).isEqualTo("test");
                assertThat(jobs.get(2).getJobName()).isEqualTo("deploy");
        }

        @Test
        void testFindByPipelineNameOrderByStartTimeDesc() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                job1.setStartTime(baseTime.minusHours(2));

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                job2.setStartTime(baseTime.minusHours(1));

                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.PENDING);
                job3.setStartTime(baseTime);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> jobs = repository.findByPipelineNameOrderByStartTimeDesc("test-pipeline");

                // Then
                assertThat(jobs).hasSize(3);
                assertThat(jobs.get(0).getJobName()).isEqualTo("deploy"); // Latest first
                assertThat(jobs.get(1).getJobName()).isEqualTo("test");
                assertThat(jobs.get(2).getJobName()).isEqualTo("compile");
        }

        @Test
        void testFindByPipelineNameAndStageNameOrderByStartTimeDesc() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                job1.setStartTime(baseTime.minusHours(2));

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                job2.setStartTime(baseTime.minusHours(1));

                // Create another stage
                StageExecution otherStage = new StageExecution("test-pipeline", "deploy",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING, pipelineExecution);
                entityManager.persistAndFlush(otherStage);

                JobExecution job3 = new JobExecution("job-3", "deploy", "deploy", "test-pipeline", baseTime,
                                ExecutionStatus.PENDING, otherStage);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> buildJobs = repository.findByPipelineNameAndStageNameOrderByStartTimeDesc(
                                "test-pipeline",
                                "build");
                List<JobExecution> deployJobs = repository.findByPipelineNameAndStageNameOrderByStartTimeDesc(
                                "test-pipeline",
                                "deploy");
                List<JobExecution> testJobs = repository.findByPipelineNameAndStageNameOrderByStartTimeDesc(
                                "test-pipeline",
                                "test");

                // Then
                assertThat(buildJobs).hasSize(2);
                assertThat(buildJobs.get(0).getStartTime()).isEqualTo(baseTime.minusHours(1)); // Latest first
                assertThat(buildJobs.get(1).getStartTime()).isEqualTo(baseTime.minusHours(2));

                assertThat(deployJobs).hasSize(1);
                assertThat(deployJobs.get(0).getJobName()).isEqualTo("deploy");

                assertThat(testJobs).isEmpty();
        }

        @Test
        void testFindByPipelineNameAndStageNameAndJobNameOrderByStartTimeDesc() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                job1.setStartTime(baseTime.minusHours(2));

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                job2.setStartTime(baseTime.minusHours(1));

                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.PENDING);
                job3.setStartTime(baseTime);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> compileJobs = repository
                                .findByPipelineNameAndStageNameAndJobNameOrderByStartTimeDesc("test-pipeline", "build",
                                                "compile");
                List<JobExecution> testJobs = repository
                                .findByPipelineNameAndStageNameAndJobNameOrderByStartTimeDesc("test-pipeline", "build",
                                                "test");
                List<JobExecution> deployJobs = repository
                                .findByPipelineNameAndStageNameAndJobNameOrderByStartTimeDesc("test-pipeline", "build",
                                                "deploy");

                // Then
                assertThat(compileJobs).hasSize(1);
                assertThat(compileJobs.get(0).getJobName()).isEqualTo("compile");

                assertThat(testJobs).hasSize(1);
                assertThat(testJobs.get(0).getJobName()).isEqualTo("test");

                assertThat(deployJobs).hasSize(1);
                assertThat(deployJobs.get(0).getJobName()).isEqualTo("deploy");
        }

        @Test
        void testFindByStatus() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.SUCCESS);
                JobExecution job4 = createJobExecution("job-4", "build", ExecutionStatus.PENDING);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);
                entityManager.persistAndFlush(job4);

                // When
                List<JobExecution> successJobs = repository.findByStatus(ExecutionStatus.SUCCESS);
                List<JobExecution> failedJobs = repository.findByStatus(ExecutionStatus.FAILED);
                List<JobExecution> pendingJobs = repository.findByStatus(ExecutionStatus.PENDING);
                List<JobExecution> runningJobs = repository.findByStatus(ExecutionStatus.RUNNING);

                // Then
                assertThat(successJobs).hasSize(2);
                assertThat(successJobs).allMatch(j -> j.getStatus() == ExecutionStatus.SUCCESS);

                assertThat(failedJobs).hasSize(1);
                assertThat(failedJobs.get(0).getStatus()).isEqualTo(ExecutionStatus.FAILED);

                assertThat(pendingJobs).hasSize(1);
                assertThat(pendingJobs.get(0).getStatus()).isEqualTo(ExecutionStatus.PENDING);

                assertThat(runningJobs).isEmpty();
        }

        @Test
        void testFindByStartTimeBetween() {
                // Given
                LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                job1.setStartTime(baseTime.minusHours(2));

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                job2.setStartTime(baseTime.minusHours(1));

                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.PENDING);
                job3.setStartTime(baseTime.plusHours(1));

                JobExecution job4 = createJobExecution("job-4", "build", ExecutionStatus.SUCCESS);
                job4.setStartTime(baseTime.plusHours(2));

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);
                entityManager.persistAndFlush(job4);

                // When
                List<JobExecution> recentJobs = repository.findByStartTimeBetween(
                                baseTime.minusHours(1), baseTime.plusHours(1));
                List<JobExecution> oldJobs = repository.findByStartTimeBetween(
                                baseTime.minusHours(3), baseTime.minusHours(1));
                List<JobExecution> futureJobs = repository.findByStartTimeBetween(
                                baseTime.plusHours(1), baseTime.plusHours(3));

                // Then
                assertThat(recentJobs).hasSize(2);
                assertThat(recentJobs).contains(job2, job3);

                assertThat(oldJobs).hasSize(2);
                assertThat(oldJobs).contains(job1, job2);

                assertThat(futureJobs).hasSize(2);
                assertThat(futureJobs).contains(job3, job4);
        }

        @Test
        void testFindRunningExecutions() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.RUNNING);
                job1.setEndTime(null);

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.SUCCESS);
                job2.setEndTime(LocalDateTime.of(2024, 1, 1, 12, 0, 0));

                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.RUNNING);
                job3.setEndTime(null);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> runningJobs = repository.findRunningExecutions();

                // Then
                assertThat(runningJobs).hasSize(2);
                assertThat(runningJobs).allMatch(j -> j.getEndTime() == null);
                assertThat(runningJobs).contains(job1, job3);
        }

        @Test
        void testFindRunningExecutionsByPipelineName() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.RUNNING);
                job1.setEndTime(null);

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.RUNNING);
                job2.setEndTime(null);

                // Create another pipeline
                PipelineExecution otherPipeline = new PipelineExecution("other-pipeline",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING, 1);
                entityManager.persistAndFlush(otherPipeline);

                StageExecution otherStage = new StageExecution("other-pipeline", "build",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING, otherPipeline);
                entityManager.persistAndFlush(otherStage);

                JobExecution job3 = new JobExecution("job-3", "build", "build", "other-pipeline",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.RUNNING, otherStage);
                job3.setEndTime(null);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> testPipelineRunningJobs = repository
                                .findRunningExecutionsByPipelineName("test-pipeline");
                List<JobExecution> otherPipelineRunningJobs = repository
                                .findRunningExecutionsByPipelineName("other-pipeline");
                List<JobExecution> nonExistentRunningJobs = repository
                                .findRunningExecutionsByPipelineName("non-existent");

                // Then
                assertThat(testPipelineRunningJobs).hasSize(2);
                assertThat(testPipelineRunningJobs).allMatch(j -> j.getPipelineName().equals("test-pipeline"));
                assertThat(testPipelineRunningJobs).contains(job1, job2);

                assertThat(otherPipelineRunningJobs).hasSize(1);
                assertThat(otherPipelineRunningJobs.get(0).getPipelineName()).isEqualTo("other-pipeline");

                assertThat(nonExistentRunningJobs).isEmpty();
        }

        @Test
        void testFindRunningExecutionsByPipelineNameAndStageName() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.RUNNING);
                job1.setEndTime(null);

                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.RUNNING);
                job2.setEndTime(null);

                // Create another stage
                StageExecution otherStage = new StageExecution("test-pipeline", "deploy",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING, pipelineExecution);
                entityManager.persistAndFlush(otherStage);

                JobExecution job3 = new JobExecution("job-3", "deploy", "deploy", "test-pipeline",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.RUNNING, otherStage);
                job3.setEndTime(null);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                List<JobExecution> buildRunningJobs = repository
                                .findRunningExecutionsByPipelineNameAndStageName("test-pipeline", "build");
                List<JobExecution> deployRunningJobs = repository
                                .findRunningExecutionsByPipelineNameAndStageName("test-pipeline", "deploy");
                List<JobExecution> testRunningJobs = repository.findRunningExecutionsByPipelineNameAndStageName(
                                "test-pipeline",
                                "test");

                // Then
                assertThat(buildRunningJobs).hasSize(2);
                assertThat(buildRunningJobs).allMatch(j -> j.getStageName().equals("build"));
                assertThat(buildRunningJobs).contains(job1, job2);

                assertThat(deployRunningJobs).hasSize(1);
                assertThat(deployRunningJobs.get(0).getStageName()).isEqualTo("deploy");

                assertThat(testRunningJobs).isEmpty();
        }

        @Test
        void testCountByPipelineNameAndStatus() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);
                JobExecution job3 = createJobExecution("job-3", "deploy", ExecutionStatus.SUCCESS);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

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
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                JobExecution job2 = createJobExecution("job-2", "test", ExecutionStatus.FAILED);

                // Create another stage
                StageExecution otherStage = new StageExecution("test-pipeline", "deploy",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.PENDING, pipelineExecution);
                entityManager.persistAndFlush(otherStage);

                JobExecution job3 = new JobExecution("job-3", "deploy", "deploy", "test-pipeline",
                                LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                                ExecutionStatus.SUCCESS, otherStage);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                long buildSuccessCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "build",
                                ExecutionStatus.SUCCESS);
                long buildFailedCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "build",
                                ExecutionStatus.FAILED);
                long deploySuccessCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "deploy",
                                ExecutionStatus.SUCCESS);
                long nonExistentCount = repository.countByPipelineNameAndStageNameAndStatus("test-pipeline", "test",
                                ExecutionStatus.SUCCESS);

                // Then
                assertThat(buildSuccessCount).isEqualTo(1);
                assertThat(buildFailedCount).isEqualTo(1);
                assertThat(deploySuccessCount).isEqualTo(1);
                assertThat(nonExistentCount).isEqualTo(0);
        }

        @Test
        void testCountByPipelineNameAndStageNameAndJobNameAndStatus() {
                // Given
                JobExecution job1 = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                JobExecution job2 = createJobExecution("job-2", "compile", ExecutionStatus.FAILED);
                JobExecution job3 = createJobExecution("job-3", "test", ExecutionStatus.SUCCESS);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                long compileSuccessCount = repository.countByPipelineNameAndStageNameAndJobNameAndStatus(
                                "test-pipeline",
                                "build", "compile", ExecutionStatus.SUCCESS);
                long compileFailedCount = repository.countByPipelineNameAndStageNameAndJobNameAndStatus("test-pipeline",
                                "build", "compile", ExecutionStatus.FAILED);
                long testSuccessCount = repository.countByPipelineNameAndStageNameAndJobNameAndStatus("test-pipeline",
                                "build",
                                "test", ExecutionStatus.SUCCESS);
                long nonExistentCount = repository.countByPipelineNameAndStageNameAndJobNameAndStatus("test-pipeline",
                                "build",
                                "deploy", ExecutionStatus.SUCCESS);

                // Then
                assertThat(compileSuccessCount).isEqualTo(1);
                assertThat(compileFailedCount).isEqualTo(1);
                assertThat(testSuccessCount).isEqualTo(1);
                assertThat(nonExistentCount).isEqualTo(0);
        }

        @Test
        void testFindLatestByPipelineNameAndStageNameAndJobName() {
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

                StageExecution stage1 = new StageExecution("test-pipeline", "build", baseTime.minusHours(3),
                                ExecutionStatus.PENDING, pipeline1);
                entityManager.persistAndFlush(stage1);

                StageExecution stage2 = new StageExecution("test-pipeline", "build", baseTime.minusHours(2),
                                ExecutionStatus.PENDING, pipeline2);
                entityManager.persistAndFlush(stage2);

                JobExecution job1 = new JobExecution("job-1", "compile", "build", "test-pipeline",
                                baseTime.minusHours(2),
                                ExecutionStatus.SUCCESS, stage1);
                JobExecution job2 = new JobExecution("job-2", "test", "build", "test-pipeline", baseTime.minusHours(1),
                                ExecutionStatus.FAILED, stage2);
                JobExecution job3 = new JobExecution("job-3", "deploy", "build", "test-pipeline", baseTime,
                                ExecutionStatus.SUCCESS, stageExecution);

                entityManager.persistAndFlush(job1);
                entityManager.persistAndFlush(job2);
                entityManager.persistAndFlush(job3);

                // When
                Optional<JobExecution> latestCompile = repository
                                .findLatestByPipelineNameAndStageNameAndJobName("test-pipeline", "build", "compile");
                Optional<JobExecution> latestTest = repository.findLatestByPipelineNameAndStageNameAndJobName(
                                "test-pipeline",
                                "build", "test");
                Optional<JobExecution> latestDeploy = repository.findLatestByPipelineNameAndStageNameAndJobName(
                                "test-pipeline",
                                "build", "deploy");

                // Then
                assertThat(latestCompile).isPresent();
                assertThat(latestCompile.get().getStartTime()).isEqualTo(baseTime.minusHours(2)); // Latest compile job

                assertThat(latestTest).isPresent();
                assertThat(latestTest.get().getStartTime()).isEqualTo(baseTime.minusHours(1)); // Latest test job

                assertThat(latestDeploy).isPresent();
                assertThat(latestDeploy.get().getStartTime()).isEqualTo(baseTime); // Latest deploy job
        }

        @Test
        void testFindByIdWithDetails() {
                // Given
                JobExecution job = createJobExecution("job-1", "compile", ExecutionStatus.SUCCESS);
                entityManager.persistAndFlush(job);

                // When
                Optional<JobExecution> foundJob = repository.findByIdWithDetails(job.getId());

                // Then
                assertThat(foundJob).isPresent();
                assertThat(foundJob.get().getJobId()).isEqualTo("job-1");
                assertThat(foundJob.get().getStageExecution()).isNotNull();
                assertThat(foundJob.get().getStageExecution().getPipelineExecution()).isNotNull();
        }

        private JobExecution createJobExecution(String jobId, String jobName, ExecutionStatus status) {
                LocalDateTime fixedTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);
                JobExecution job = new JobExecution(jobId, jobName, "build", "test-pipeline", fixedTime,
                                status,
                                stageExecution);
                return job;
        }
}