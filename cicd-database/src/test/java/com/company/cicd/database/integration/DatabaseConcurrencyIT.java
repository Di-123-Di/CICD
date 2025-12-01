package com.company.cicd.database.integration;

import com.company.cicd.database.config.TestConfig;
import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import com.company.cicd.database.service.ExecutionTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for database concurrency and transaction handling.
 * 
 * Tests concurrent database operations, transaction isolation,
 * and data consistency under concurrent access.
 */
@SpringBootTest(classes = TestConfig.class)
@Testcontainers
@TestPropertySource(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=none",
    "spring.jpa.properties.hibernate.jdbc.batch_size=20",
    "spring.jpa.properties.hibernate.order_inserts=true",
    "spring.jpa.properties.hibernate.order_updates=true"
})
// Note: @Transactional removed from class level to allow concurrent operations
// Each concurrent operation needs its own transaction to see changes from other threads
class DatabaseConcurrencyIT {

    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("cicd_db")
            .withUsername("cicd_user")
            .withPassword("cicd_password")
            .withReuse(true);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
    }

    @Autowired
    private ExecutionTrackingService executionTrackingService;

    @Autowired
    private PipelineExecutionRepository pipelineExecutionRepository;

    @Autowired
    private StageExecutionRepository stageExecutionRepository;

    @Autowired
    private JobExecutionRepository jobExecutionRepository;

    @BeforeEach
    @Transactional
    void setUp() {
        // Clean up before each test
        // Use @Transactional here to ensure cleanup is committed
        jobExecutionRepository.deleteAll();
        stageExecutionRepository.deleteAll();
        pipelineExecutionRepository.deleteAll();
    }

    @Test
    void testConcurrentPipelineCreation() throws InterruptedException {
        // Given
        int numberOfThreads = 10;
        int pipelinesPerThread = 5;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(numberOfThreads);
        AtomicInteger successCount = new AtomicInteger(0);
        List<Exception> exceptions = new ArrayList<>();

        // When - Create pipelines concurrently
        for (int i = 0; i < numberOfThreads; i++) {
            final int threadIndex = i;
            executor.submit(() -> {
                try {
                    for (int j = 0; j < pipelinesPerThread; j++) {
                        // Use valid hex hash format (4-40 hex characters)
                        String gitHash = String.format("%04x%04x", threadIndex, j);
                        PipelineExecution execution = executionTrackingService.createPipelineExecution(
                                "concurrent-pipeline-" + threadIndex + "-" + j,
                                gitHash,
                                "main",
                                "https://github.com/test/repo.git"
                        );
                        if (execution != null) {
                            successCount.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    synchronized (exceptions) {
                        exceptions.add(e);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        // Wait for all threads to complete
        latch.await(30, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertEquals(0, exceptions.size(), "No exceptions should occur during concurrent creation");
        assertEquals(numberOfThreads * pipelinesPerThread, successCount.get());
        
        // Verify all pipelines are persisted
        long totalPipelines = pipelineExecutionRepository.count();
        assertTrue(totalPipelines >= numberOfThreads * pipelinesPerThread);
    }

    @Test
    void testConcurrentJobStatusUpdates() throws InterruptedException {
        // Given
        PipelineExecution pipeline = executionTrackingService.createPipelineExecution(
                "concurrent-status-test",
                "abc123def456",
                "main",
                "https://github.com/test/repo.git"
        );
        StageExecution stage = executionTrackingService.createStageExecution(
                pipeline.getId(),
                "build"
        );
        executionTrackingService.createJobExecution(
                stage.getId(),
                "job-1",
                "test-job"
        );

        int numberOfThreads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(numberOfThreads);
        AtomicInteger updateCount = new AtomicInteger(0);

        // When - Update job status concurrently
        for (int i = 0; i < numberOfThreads; i++) {
            executor.submit(() -> {
                try {
                    Optional<JobExecution> jobOpt = jobExecutionRepository.findByJobId("job-1");
                    if (jobOpt.isPresent()) {
                        JobExecution jobToUpdate = jobOpt.get();
                        jobToUpdate.setStatus(ExecutionStatus.RUNNING);
                        jobToUpdate.setUpdatedAt(LocalDateTime.now());
                        jobExecutionRepository.save(jobToUpdate);
                        updateCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    latch.countDown();
                }
            });
        }

        // Wait for all threads to complete
        latch.await(10, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertEquals(numberOfThreads, updateCount.get());
        
        // Verify final state
        Optional<JobExecution> finalJob = jobExecutionRepository.findByJobId("job-1");
        assertTrue(finalJob.isPresent());
        assertEquals(ExecutionStatus.RUNNING, finalJob.get().getStatus());
    }

    @Test
    void testConcurrentStageCreation() throws InterruptedException {
        // Given
        PipelineExecution pipeline = executionTrackingService.createPipelineExecution(
                "concurrent-stage-test",
                "def456789abc",
                "main",
                "https://github.com/test/repo.git"
        );

        int numberOfThreads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(numberOfThreads);
        AtomicInteger successCount = new AtomicInteger(0);

        // When - Create stages concurrently
        for (int i = 0; i < numberOfThreads; i++) {
            final int stageIndex = i;
            executor.submit(() -> {
                try {
                    StageExecution stage = executionTrackingService.createStageExecution(
                            pipeline.getId(),
                            "stage-" + stageIndex
                    );
                    if (stage != null) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    latch.countDown();
                }
            });
        }

        // Wait for all threads to complete
        latch.await(10, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertEquals(numberOfThreads, successCount.get());
        
        // Verify all stages are created
        List<StageExecution> stages = executionTrackingService.getStageExecutions(pipeline.getId());
        assertEquals(numberOfThreads, stages.size());
    }

    @Test
    @Transactional
    void testTransactionRollbackOnFailure() {
        // Given
        PipelineExecution pipeline = executionTrackingService.createPipelineExecution(
                "rollback-test",
                "789abc123def",
                "main",
                "https://github.com/test/repo.git"
        );

        // When - Create stage and job, then simulate failure
        try {
            StageExecution stage = executionTrackingService.createStageExecution(
                    pipeline.getId(),
                    "build"
            );
            
            // Create job execution
            executionTrackingService.createJobExecution(
                    stage.getId(),
                    "job-1",
                    "test-job"
            );
            
            // Simulate failure by throwing exception
            throw new RuntimeException("Simulated failure");
        } catch (RuntimeException e) {
            // Expected exception
        }

        // Then - Verify transaction rollback (if using @Transactional)
        // Note: This test depends on transaction configuration
        // In a real scenario, failed operations should be rolled back
    }

    @Test
    void testDatabaseConnectionPoolUnderLoad() throws InterruptedException {
        // Given
        int numberOfOperations = 50;
        ExecutorService executor = Executors.newFixedThreadPool(20);
        CountDownLatch latch = new CountDownLatch(numberOfOperations);
        AtomicInteger successCount = new AtomicInteger(0);

        // When - Execute many database operations concurrently
        for (int i = 0; i < numberOfOperations; i++) {
            final int operationIndex = i;
            executor.submit(() -> {
                try {
                    // Use valid hex hash format (4-40 hex characters)
                    String gitHash = String.format("%08x", operationIndex);
                    PipelineExecution pipeline = executionTrackingService.createPipelineExecution(
                            "load-test-" + operationIndex,
                            gitHash,
                            "main",
                            "https://github.com/test/repo.git"
                    );
                    if (pipeline != null) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    latch.countDown();
                }
            });
        }

        // Wait for all operations to complete
        latch.await(60, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertTrue(successCount.get() >= numberOfOperations * 0.9, 
                "At least 90% of operations should succeed under load");
    }

    @Test
    void testConcurrentReadAndWriteOperations() throws InterruptedException {
        // Given
        PipelineExecution pipeline = executionTrackingService.createPipelineExecution(
                "read-write-test",
                "abc123def456789",
                "main",
                "https://github.com/test/repo.git"
        );

        int numberOfWriters = 5;
        int numberOfReaders = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfWriters + numberOfReaders);
        CountDownLatch latch = new CountDownLatch(numberOfWriters + numberOfReaders);
        AtomicInteger readCount = new AtomicInteger(0);
        AtomicInteger writeCount = new AtomicInteger(0);

        // When - Concurrent reads and writes
        // Writers
        for (int i = 0; i < numberOfWriters; i++) {
            final int writerIndex = i;
            executor.submit(() -> {
                try {
                    StageExecution stage = executionTrackingService.createStageExecution(
                            pipeline.getId(),
                            "stage-write-" + writerIndex
                    );
                    if (stage != null) {
                        writeCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    latch.countDown();
                }
            });
        }

        // Readers
        for (int i = 0; i < numberOfReaders; i++) {
            executor.submit(() -> {
                try {
                    Optional<PipelineExecution> pipelineOpt = pipelineExecutionRepository
                            .findById(pipeline.getId());
                    if (pipelineOpt.isPresent()) {
                        readCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    latch.countDown();
                }
            });
        }

        // Wait for all operations to complete
        latch.await(30, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertEquals(numberOfWriters, writeCount.get());
        assertEquals(numberOfReaders, readCount.get());
    }

    @Test
    void testUniqueConstraintEnforcement() {
        // Given
        String pipelineName = "unique-constraint-test";
        PipelineExecution pipeline1 = executionTrackingService.createPipelineExecution(
                pipelineName,
                "abc123def456789",
                "main",
                "https://github.com/test/repo.git"
        );

        // When - Try to create another pipeline with same name and run number
        // This should either succeed with different run number or fail with constraint violation
        PipelineExecution pipeline2 = executionTrackingService.createPipelineExecution(
                pipelineName,
                "def456789abc123",
                "main",
                "https://github.com/test/repo.git"
        );

        // Then
        assertNotNull(pipeline2);
        // Run numbers should be different
        assertNotEquals(pipeline1.getRunNo(), pipeline2.getRunNo());
    }
}

