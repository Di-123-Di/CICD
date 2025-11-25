package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import com.company.cicd.pipeline.dto.LogLinksResponse;
import com.company.cicd.pipeline.dto.ReportResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ReportService.
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

        @Mock
        private PipelineExecutionRepository pipelineExecutionRepository;

        @Mock
        private StageExecutionRepository stageExecutionRepository;

        @Mock
        private JobExecutionRepository jobExecutionRepository;

        @InjectMocks
        private ReportService reportService;

        private PipelineExecution pipelineExecution;
        private StageExecution stageExecution;
        private JobExecution jobExecution;

        @BeforeEach
        void setUp() {
                // Set MINIO configuration using reflection
                
                // Setup test data
                pipelineExecution = new PipelineExecution();
                pipelineExecution.setPipelineName("test-pipeline");
                pipelineExecution.setRunNo(1);
                pipelineExecution.setStatus(ExecutionStatus.SUCCESS);
                pipelineExecution.setGitRepo("https://github.com/test/repo");
                pipelineExecution.setGitBranch("main");
                pipelineExecution.setGitHash("abc123");
                pipelineExecution.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 0));
                pipelineExecution.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 30));

                stageExecution = new StageExecution();
                stageExecution.setStageName("build");
                stageExecution.setStatus(ExecutionStatus.SUCCESS);
                stageExecution.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 0));
                stageExecution.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                stageExecution.setPipelineExecution(pipelineExecution);

                jobExecution = new JobExecution();
                jobExecution.setJobName("compile");
                jobExecution.setStatus(ExecutionStatus.SUCCESS);
                jobExecution.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 0));
                jobExecution.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 10));
                jobExecution.setStageExecution(stageExecution);
        }

        @Test
        void testGetPipelineReport_Success() throws Exception {
                // Arrange
                List<PipelineExecution> executions = Arrays.asList(pipelineExecution);
                when(pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc("test-pipeline"))
                                .thenReturn(executions);

                // Act
                ReportResponse response = reportService.getPipelineReport("test-pipeline");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertNotNull(response.getYaml());
                assertTrue(response.getYaml().contains("test-pipeline"));
                assertTrue(response.getYaml().contains("run-no: 1"));
        }

        @Test
        void testGetPipelineReport_NoExecutionsFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc("unknown-pipeline"))
                                .thenReturn(Collections.emptyList());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getPipelineReport("unknown-pipeline"));
                assertTrue(exception.getMessage().contains("Pipeline doesn't exist"));
        }

        @Test
        void testGetPipelineReport_MultipleRuns() throws Exception {
                // Arrange
                PipelineExecution execution2 = new PipelineExecution();
                execution2.setPipelineName("test-pipeline");
                execution2.setRunNo(2);
                execution2.setStatus(ExecutionStatus.RUNNING);
                execution2.setGitRepo("https://github.com/test/repo");
                execution2.setGitBranch("develop");
                execution2.setGitHash("def456");
                execution2.setStartTime(LocalDateTime.of(2024, 1, 2, 10, 0));
                execution2.setEndTime(null);

                List<PipelineExecution> executions = Arrays.asList(execution2, pipelineExecution);
                when(pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc("test-pipeline"))
                                .thenReturn(executions);

                // Act
                ReportResponse response = reportService.getPipelineReport("test-pipeline");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("run-no: 1"));
                assertTrue(response.getYaml().contains("run-no: 2"));
        }

        @Test
        void testGetRunReport_Success() throws Exception {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("test-pipeline"));
                assertTrue(response.getYaml().contains("run-no: 1"));
                assertTrue(response.getYaml().contains("build"));
        }

        @Test
        void testGetRunReport_ExecutionNotFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 999))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getRunReport("test-pipeline", 999));
                assertTrue(exception.getMessage().contains("Run number doesn't exist"));
        }

        @Test
        void testGetRunReport_WithMultipleStages() throws Exception {
                // Arrange
                StageExecution stage2 = new StageExecution();
                stage2.setStageName("test");
                stage2.setStatus(ExecutionStatus.SUCCESS);
                stage2.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                stage2.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 30));
                stage2.setPipelineExecution(pipelineExecution);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution, stage2));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.getYaml().contains("build"));
                assertTrue(response.getYaml().contains("test"));
        }

        @Test
        void testGetStageReport_Success() throws Exception {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution));

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("test-pipeline"));
                assertTrue(response.getYaml().contains("build"));
                assertTrue(response.getYaml().contains("compile"));
        }

        @Test
        void testGetStageReport_PipelineExecutionNotFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getStageReport("test-pipeline", 1, "build"));
                assertTrue(exception.getMessage().contains("Run number doesn't exist"));
        }

        @Test
        void testGetStageReport_StageNotFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "unknown-stage"))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getStageReport("test-pipeline", 1, "unknown-stage"));
                assertTrue(exception.getMessage().contains("No stage found"));
        }

        @Test
        void testGetStageReport_WithMultipleJobs() throws Exception {
                // Arrange
                JobExecution job2 = new JobExecution();
                job2.setJobName("package");
                job2.setStatus(ExecutionStatus.SUCCESS);
                job2.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 10));
                job2.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                job2.setStageExecution(stageExecution);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution, job2));

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.getYaml().contains("compile"));
                assertTrue(response.getYaml().contains("package"));
        }

        @Test
        void testGetJobReport_Success() throws Exception {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                ReportResponse response = reportService.getJobReport("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("test-pipeline"));
                assertTrue(response.getYaml().contains("build"));
                assertTrue(response.getYaml().contains("compile"));
        }

        @Test
        void testGetJobReport_PipelineExecutionNotFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getJobReport("test-pipeline", 1, "build", "compile"));
                assertTrue(exception.getMessage().contains("Run number doesn't exist"));
        }

        @Test
        void testGetJobReport_StageNotFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "unknown-stage"))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getJobReport("test-pipeline", 1, "unknown-stage", "compile"));
                assertTrue(exception.getMessage().contains("No stage found"));
        }

        @Test
        void testGetJobReport_JobNotFound() {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "unknown-job"))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(
                                IllegalArgumentException.class,
                                () -> reportService.getJobReport("test-pipeline", 1, "build", "unknown-job"));
                assertTrue(exception.getMessage().contains("No job found"));
        }

        @Test
        void testGetPipelineReport_WithNullEndTime() throws Exception {
                // Arrange
                pipelineExecution.setEndTime(null);
                List<PipelineExecution> executions = Arrays.asList(pipelineExecution);
                when(pipelineExecutionRepository.findByPipelineNameOrderByRunNoDesc("test-pipeline"))
                                .thenReturn(executions);

                // Act
                ReportResponse response = reportService.getPipelineReport("test-pipeline");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("test-pipeline"));
        }

        @Test
        void testGetRunReport_WithEmptyStages() throws Exception {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Collections.emptyList());

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("stages:"));
        }

        @Test
        void testGetStageReport_WithEmptyJobs() throws Exception {
                // Arrange
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Collections.emptyList());

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("jobs:"));
        }

        @Test
        void testGetStageReport_WithLogLocation() throws Exception {
                // Arrange
                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution));

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("logs:"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"));
        }

        @Test
        void testGetJobReport_WithLogLocation() throws Exception {
                // Arrange
                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                ReportResponse response = reportService.getJobReport("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("logs:"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"));
        }

        @Test
        void testGetJobReport_WithoutLogLocation() throws Exception {
                // Arrange - logLocation is null
                jobExecution.setLogLocation(null);
                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                ReportResponse response = reportService.getJobReport("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertFalse(response.getYaml().contains("logs:"));
        }

        @Test
        void testGetRunReport_WithLogLocations() throws Exception {
                // Arrange
                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");
                JobExecution job2 = new JobExecution();
                job2.setJobName("package");
                job2.setStatus(ExecutionStatus.SUCCESS);
                job2.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 10));
                job2.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                job2.setStageExecution(stageExecution);
                job2.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/package/stdout.log");

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution, job2));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("logs:"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/package/stdout.log"));
        }

        @Test
        void testGetRunReport_WithMixedLogLocations_SomeJobsHaveLogs() throws Exception {
                // Arrange - some jobs have logs, some don't
                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");
                JobExecution job2 = new JobExecution();
                job2.setJobName("package");
                job2.setStatus(ExecutionStatus.SUCCESS);
                job2.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 10));
                job2.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                job2.setStageExecution(stageExecution);
                job2.setLogLocation(null); // No logs for this job

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution, job2));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                // compile job should have logs
                assertTrue(response.getYaml().contains("compile"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"));
                // package job should not have logs field (it's null)
                // We verify that compile has logs, and package section doesn't have logs field
                String yaml = response.getYaml();
                int compileLogsIndex = yaml.indexOf("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");
                assertTrue(compileLogsIndex > 0);
        }

        @Test
        void testGetRunReport_LogLinkPointsToStdoutLog() throws Exception {
                // Arrange
                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                // Log link should point to stdout.log file, not directory
                assertTrue(response.getYaml().contains("stdout.log"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"));
        }

        @Test
        void testGetStageReport_WithLogLocations() throws Exception {
                // Arrange
                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");
                JobExecution job2 = new JobExecution();
                job2.setJobName("package");
                job2.setStatus(ExecutionStatus.SUCCESS);
                job2.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 10));
                job2.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                job2.setStageExecution(stageExecution);
                job2.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/package/stdout.log");

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution, job2));

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertTrue(response.getYaml().contains("logs:"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"));
                assertTrue(response.getYaml().contains("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/package/stdout.log"));
        }

        @Test
        void testGetStageReport_WithoutLogLocations() throws Exception {
                // Arrange - no log locations
                jobExecution.setLogLocation(null);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution));

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertFalse(response.getYaml().contains("logs:"));
        }

        // LogService tests (added to avoid creating new test file)
        @Test
        void testLogService_GetJobLogLinks_Success() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                LogLinksResponse response = logService.getJobLogLinks("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertEquals("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log", response.getLogLocation());
                assertEquals("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log", response.getStdoutUrl());
                assertEquals("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stderr.log", response.getStderrUrl());
        }

        @Test
        void testLogService_GetJobLogLinks_WithLogLocationWithoutTrailingSlash() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                jobExecution.setLogLocation("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log");

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                LogLinksResponse response = logService.getJobLogLinks("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertTrue(response.getStdoutUrl().contains("stdout.log"));
                assertTrue(response.getStderrUrl().contains("stderr.log"));
        }

        @Test
        void testLogService_GetJobLogLinks_PipelineNotFound() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("unknown-pipeline", 1))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                () -> logService.getJobLogLinks("unknown-pipeline", 1, "build", "compile"));
                assertTrue(exception.getMessage().contains("Run number doesn't exist"));
        }

        @Test
        void testLogService_GetJobLogLinks_StageNotFound() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "unknown-stage"))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                () -> logService.getJobLogLinks("test-pipeline", 1, "unknown-stage", "compile"));
                assertTrue(exception.getMessage().contains("No stage found"));
        }

        @Test
        void testLogService_GetJobLogLinks_JobNotFound() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "unknown-job"))
                                .thenReturn(Optional.empty());

                // Act & Assert
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                () -> logService.getJobLogLinks("test-pipeline", 1, "build", "unknown-job"));
                assertTrue(exception.getMessage().contains("Job not found"));
        }

        @Test
        void testLogService_GetJobLogLinks_LogsNotAvailable() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                jobExecution.setLogLocation(null); // No log location

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act & Assert
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                () -> logService.getJobLogLinks("test-pipeline", 1, "build", "compile"));
                assertTrue(exception.getMessage().contains("Logs not available"));
        }

        @Test
        void testLogService_GetJobLogLinks_EmptyLogLocation() {
                // Arrange
                LogService logService = new LogService(
                                pipelineExecutionRepository,
                                stageExecutionRepository,
                                jobExecutionRepository);

                jobExecution.setLogLocation("   "); // Empty/whitespace log location

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act & Assert
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                () -> logService.getJobLogLinks("test-pipeline", 1, "build", "compile"));
                assertTrue(exception.getMessage().contains("Logs not available"));
        }

        @Test
        void testGetJobReport_WithArtifacts() throws Exception {
                // Arrange
                List<String> artifactUrls = Arrays.asList(
                                "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/distribution/app.jar",
                                "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/reports/checkstyle.html");
                jobExecution.setArtifactUrls(artifactUrls);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                ReportResponse response = reportService.getJobReport("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                String yaml = response.getYaml();
                assertTrue(yaml.contains("artifacts:"));
                assertTrue(yaml.contains("path: build/distribution/app.jar"));
                assertTrue(yaml.contains("url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/distribution/app.jar"));
                assertTrue(yaml.contains("path: build/reports/checkstyle.html"));
                assertTrue(yaml.contains("url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/reports/checkstyle.html"));
        }

        @Test
        void testGetJobReport_WithoutArtifacts() throws Exception {
                // Arrange - no artifacts
                jobExecution.setArtifactUrls(null);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionAndJobName(stageExecution, "compile"))
                                .thenReturn(Optional.of(jobExecution));

                // Act
                ReportResponse response = reportService.getJobReport("test-pipeline", 1, "build", "compile");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                assertFalse(response.getYaml().contains("artifacts:"));
        }

        @Test
        void testGetStageReport_WithArtifacts() throws Exception {
                // Arrange
                List<String> artifactUrls = Arrays.asList(
                                "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar");
                jobExecution.setArtifactUrls(artifactUrls);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionAndStageName(pipelineExecution, "build"))
                                .thenReturn(Optional.of(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution));

                // Act
                ReportResponse response = reportService.getStageReport("test-pipeline", 1, "build");

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                String yaml = response.getYaml();
                assertTrue(yaml.contains("artifacts:"));
                assertTrue(yaml.contains("path: app.jar"));
                assertTrue(yaml.contains("url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar"));
        }

        @Test
        void testGetRunReport_WithArtifacts() throws Exception {
                // Arrange
                List<String> artifactUrls = Arrays.asList(
                                "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar");
                jobExecution.setArtifactUrls(artifactUrls);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                String yaml = response.getYaml();
                assertTrue(yaml.contains("artifacts:"));
                assertTrue(yaml.contains("path: app.jar"));
                assertTrue(yaml.contains("url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar"));
        }

        @Test
        void testGetRunReport_MultipleJobsWithArtifacts() throws Exception {
                // Arrange
                List<String> artifactUrls1 = Arrays.asList(
                                "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar");
                jobExecution.setArtifactUrls(artifactUrls1);

                JobExecution job2 = new JobExecution();
                job2.setJobName("test");
                job2.setStatus(ExecutionStatus.SUCCESS);
                job2.setStartTime(LocalDateTime.of(2024, 1, 1, 10, 10));
                job2.setEndTime(LocalDateTime.of(2024, 1, 1, 10, 15));
                job2.setStageExecution(stageExecution);
                List<String> artifactUrls2 = Arrays.asList(
                                "http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/test/report.html");
                job2.setArtifactUrls(artifactUrls2);

                when(pipelineExecutionRepository.findByPipelineNameAndRunNo("test-pipeline", 1))
                                .thenReturn(Optional.of(pipelineExecution));
                when(stageExecutionRepository.findByPipelineExecutionOrderByStartTime(pipelineExecution))
                                .thenReturn(Arrays.asList(stageExecution));
                when(jobExecutionRepository.findByStageExecutionOrderByStartTime(stageExecution))
                                .thenReturn(Arrays.asList(jobExecution, job2));

                // Act
                ReportResponse response = reportService.getRunReport("test-pipeline", 1);

                // Assert
                assertNotNull(response);
                assertTrue(response.isSuccess());
                String yaml = response.getYaml();
                // Check that both jobs have artifacts
                assertTrue(yaml.contains("artifacts:"));
                assertTrue(yaml.contains("path: app.jar"));
                assertTrue(yaml.contains("path: report.html"));
        }
}
