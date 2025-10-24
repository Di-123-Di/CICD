package com.company.cicd.database.repository;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.config.TestConfig;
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
 * Integration tests for PipelineExecutionRepository.
 */
@DataJpaTest(excludeAutoConfiguration = {
    RabbitAutoConfiguration.class,
    FlywayAutoConfiguration.class,
    LiquibaseAutoConfiguration.class
})
@ContextConfiguration(classes = TestConfig.class)
@ActiveProfiles("test")
public class PipelineExecutionRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private PipelineExecutionRepository repository;

    @Test
    void testFindByPipelineNameAndRunNo() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.FAILED);
        PipelineExecution execution3 = createPipelineExecution("pipeline2", 1, ExecutionStatus.PENDING);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);

        // When
        Optional<PipelineExecution> found1 = repository.findByPipelineNameAndRunNo("pipeline1", 1);
        Optional<PipelineExecution> found2 = repository.findByPipelineNameAndRunNo("pipeline1", 2);
        Optional<PipelineExecution> found3 = repository.findByPipelineNameAndRunNo("pipeline2", 1);
        Optional<PipelineExecution> notFound = repository.findByPipelineNameAndRunNo("pipeline1", 3);

        // Then
        assertThat(found1).isPresent();
        assertThat(found1.get().getPipelineName()).isEqualTo("pipeline1");
        assertThat(found1.get().getRunNo()).isEqualTo(1);

        assertThat(found2).isPresent();
        assertThat(found2.get().getPipelineName()).isEqualTo("pipeline1");
        assertThat(found2.get().getRunNo()).isEqualTo(2);

        assertThat(found3).isPresent();
        assertThat(found3.get().getPipelineName()).isEqualTo("pipeline2");
        assertThat(found3.get().getRunNo()).isEqualTo(1);

        assertThat(notFound).isEmpty();
    }

    @Test
    void testFindByPipelineNameOrderByRunNoDesc() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution2 = createPipelineExecution("pipeline1", 3, ExecutionStatus.FAILED);
        PipelineExecution execution3 = createPipelineExecution("pipeline1", 2, ExecutionStatus.PENDING);
        PipelineExecution execution4 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);
        entityManager.persistAndFlush(execution4);

        // When
        List<PipelineExecution> pipeline1Executions = repository.findByPipelineNameOrderByRunNoDesc("pipeline1");
        List<PipelineExecution> pipeline2Executions = repository.findByPipelineNameOrderByRunNoDesc("pipeline2");
        List<PipelineExecution> nonExistentExecutions = repository.findByPipelineNameOrderByRunNoDesc("non-existent");

        // Then
        assertThat(pipeline1Executions).hasSize(3);
        assertThat(pipeline1Executions.get(0).getRunNo()).isEqualTo(3); // Latest first
        assertThat(pipeline1Executions.get(1).getRunNo()).isEqualTo(2);
        assertThat(pipeline1Executions.get(2).getRunNo()).isEqualTo(1);

        assertThat(pipeline2Executions).hasSize(1);
        assertThat(pipeline2Executions.get(0).getRunNo()).isEqualTo(1);

        assertThat(nonExistentExecutions).isEmpty();
    }

    @Test
    void testFindByStatus() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.FAILED);
        PipelineExecution execution3 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution4 = createPipelineExecution("pipeline2", 2, ExecutionStatus.PENDING);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);
        entityManager.persistAndFlush(execution4);

        // When
        List<PipelineExecution> successExecutions = repository.findByStatus(ExecutionStatus.SUCCESS);
        List<PipelineExecution> failedExecutions = repository.findByStatus(ExecutionStatus.FAILED);
        List<PipelineExecution> pendingExecutions = repository.findByStatus(ExecutionStatus.PENDING);
        List<PipelineExecution> runningExecutions = repository.findByStatus(ExecutionStatus.RUNNING);

        // Then
        assertThat(successExecutions).hasSize(2);
        assertThat(successExecutions).allMatch(e -> e.getStatus() == ExecutionStatus.SUCCESS);

        assertThat(failedExecutions).hasSize(1);
        assertThat(failedExecutions.get(0).getStatus()).isEqualTo(ExecutionStatus.FAILED);

        assertThat(pendingExecutions).hasSize(1);
        assertThat(pendingExecutions.get(0).getStatus()).isEqualTo(ExecutionStatus.PENDING);

        assertThat(runningExecutions).isEmpty();
    }

    @Test
    void testFindByGitHash() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        execution1.setGitHash("abc123");

        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.FAILED);
        execution2.setGitHash("def456");

        PipelineExecution execution3 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);
        execution3.setGitHash("abc123");

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);

        // When
        List<PipelineExecution> abc123Executions = repository.findByGitHash("abc123");
        List<PipelineExecution> def456Executions = repository.findByGitHash("def456");
        List<PipelineExecution> nonExistentExecutions = repository.findByGitHash("xyz789");

        // Then
        assertThat(abc123Executions).hasSize(2);
        assertThat(abc123Executions).allMatch(e -> "abc123".equals(e.getGitHash()));

        assertThat(def456Executions).hasSize(1);
        assertThat(def456Executions.get(0).getGitHash()).isEqualTo("def456");

        assertThat(nonExistentExecutions).isEmpty();
    }

    @Test
    void testFindByGitBranch() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        execution1.setGitBranch("main");

        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.FAILED);
        execution2.setGitBranch("develop");

        PipelineExecution execution3 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);
        execution3.setGitBranch("main");

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);

        // When
        List<PipelineExecution> mainExecutions = repository.findByGitBranch("main");
        List<PipelineExecution> developExecutions = repository.findByGitBranch("develop");
        List<PipelineExecution> nonExistentExecutions = repository.findByGitBranch("feature");

        // Then
        assertThat(mainExecutions).hasSize(2);
        assertThat(mainExecutions).allMatch(e -> "main".equals(e.getGitBranch()));

        assertThat(developExecutions).hasSize(1);
        assertThat(developExecutions.get(0).getGitBranch()).isEqualTo("develop");

        assertThat(nonExistentExecutions).isEmpty();
    }

    @Test
    void testFindByStartTimeBetween() {
        // Given
        LocalDateTime baseTime = LocalDateTime.of(2024, 1, 1, 12, 0, 0);

        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        execution1.setStartTime(baseTime.minusHours(2));

        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.FAILED);
        execution2.setStartTime(baseTime.minusHours(1));

        PipelineExecution execution3 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);
        execution3.setStartTime(baseTime.plusHours(1));

        PipelineExecution execution4 = createPipelineExecution("pipeline2", 2, ExecutionStatus.PENDING);
        execution4.setStartTime(baseTime.plusHours(2));

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);
        entityManager.persistAndFlush(execution4);

        // When
        List<PipelineExecution> recentExecutions = repository.findByStartTimeBetween(
                baseTime.minusHours(1), baseTime.plusHours(1));
        List<PipelineExecution> oldExecutions = repository.findByStartTimeBetween(
                baseTime.minusHours(3), baseTime.minusHours(1));
        List<PipelineExecution> futureExecutions = repository.findByStartTimeBetween(
                baseTime.plusHours(1), baseTime.plusHours(3));

        // Then
        assertThat(recentExecutions).hasSize(2);
        assertThat(recentExecutions).contains(execution2, execution3);

        assertThat(oldExecutions).hasSize(2);
        assertThat(oldExecutions).contains(execution1, execution2);

        assertThat(futureExecutions).hasSize(2);
        assertThat(futureExecutions).contains(execution3, execution4);
    }

    @Test
    void testFindLatestRunNoByPipelineName() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution2 = createPipelineExecution("pipeline1", 3, ExecutionStatus.FAILED);
        PipelineExecution execution3 = createPipelineExecution("pipeline1", 2, ExecutionStatus.PENDING);
        PipelineExecution execution4 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);
        entityManager.persistAndFlush(execution4);

        // When
        Integer latestRunNo1 = repository.findLatestRunNoByPipelineName("pipeline1");
        Integer latestRunNo2 = repository.findLatestRunNoByPipelineName("pipeline2");
        Integer latestRunNo3 = repository.findLatestRunNoByPipelineName("non-existent");

        // Then
        assertThat(latestRunNo1).isEqualTo(3);
        assertThat(latestRunNo2).isEqualTo(1);
        assertThat(latestRunNo3).isEqualTo(0);
    }

    @Test
    void testFindRunningExecutions() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.RUNNING);
        execution1.setEndTime(null);

        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.SUCCESS);
        execution2.setEndTime(LocalDateTime.of(2024, 1, 1, 12, 0, 0));

        PipelineExecution execution3 = createPipelineExecution("pipeline2", 1, ExecutionStatus.RUNNING);
        execution3.setEndTime(null);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);

        // When
        List<PipelineExecution> runningExecutions = repository.findRunningExecutions();

        // Then
        assertThat(runningExecutions).hasSize(2);
        assertThat(runningExecutions).allMatch(e -> e.getEndTime() == null);
        assertThat(runningExecutions).contains(execution1, execution3);
    }

    @Test
    void testCountByPipelineNameAndStatus() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution2 = createPipelineExecution("pipeline1", 2, ExecutionStatus.FAILED);
        PipelineExecution execution3 = createPipelineExecution("pipeline1", 3, ExecutionStatus.SUCCESS);
        PipelineExecution execution4 = createPipelineExecution("pipeline2", 1, ExecutionStatus.SUCCESS);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);
        entityManager.persistAndFlush(execution4);

        // When
        long successCount1 = repository.countByPipelineNameAndStatus("pipeline1", ExecutionStatus.SUCCESS);
        long failedCount1 = repository.countByPipelineNameAndStatus("pipeline1", ExecutionStatus.FAILED);
        long successCount2 = repository.countByPipelineNameAndStatus("pipeline2", ExecutionStatus.SUCCESS);
        long nonExistentCount = repository.countByPipelineNameAndStatus("non-existent", ExecutionStatus.SUCCESS);

        // Then
        assertThat(successCount1).isEqualTo(2);
        assertThat(failedCount1).isEqualTo(1);
        assertThat(successCount2).isEqualTo(1);
        assertThat(nonExistentCount).isEqualTo(0);
    }

    @Test
    void testFindLatestExecutionsByPipelineName() {
        // Given
        PipelineExecution execution1 = createPipelineExecution("pipeline1", 1, ExecutionStatus.SUCCESS);
        PipelineExecution execution2 = createPipelineExecution("pipeline1", 3, ExecutionStatus.FAILED);
        PipelineExecution execution3 = createPipelineExecution("pipeline1", 2, ExecutionStatus.PENDING);

        entityManager.persistAndFlush(execution1);
        entityManager.persistAndFlush(execution2);
        entityManager.persistAndFlush(execution3);

        // When
        List<PipelineExecution> latestExecutions = repository.findLatestExecutionsByPipelineName("pipeline1");

        // Then
        assertThat(latestExecutions).hasSize(3);
        assertThat(latestExecutions.get(0).getRunNo()).isEqualTo(3); // Latest first
        assertThat(latestExecutions.get(1).getRunNo()).isEqualTo(2);
        assertThat(latestExecutions.get(2).getRunNo()).isEqualTo(1);
    }

    private PipelineExecution createPipelineExecution(String pipelineName, Integer runNo, ExecutionStatus status) {
        PipelineExecution execution = new PipelineExecution(pipelineName, LocalDateTime.of(2024, 1, 1, 12, 0, 0),
                status, runNo);
        execution.setGitHash("test-hash-" + runNo);
        execution.setGitBranch("main");
        execution.setGitRepo("https://github.com/test/repo.git");
        return execution;
    }
}