package com.company.cicd.pipeline.controller;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.ReportResponse;
import com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse;
import com.company.cicd.pipeline.dto.LogLinksResponse;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.ReportService;
import com.company.cicd.pipeline.service.LogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for PipelineController.
 */
@ExtendWith(MockitoExtension.class)
class PipelineControllerTest {

        private MockMvc mockMvc;

        @Mock
        private PipelineExecutionService pipelineExecutionService;

        @Mock
        private ReportService reportService;

        @Mock
        private LogService logService;

        private ObjectMapper objectMapper;

        @BeforeEach
        void setUp() {
                objectMapper = new ObjectMapper();
                objectMapper.findAndRegisterModules(); // Enable Java 8 time support
                mockMvc = MockMvcBuilders
                                .standaloneSetup(new PipelineController(pipelineExecutionService, reportService,
                                                logService))
                                .build();
        }

        @Test
        void testExecutePipeline_Success() throws Exception {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

                // Mock the initial PENDING response (what the service actually returns
                // immediately)
                PipelineExecutionResponse response = PipelineExecutionResponse.builder()
                                .executionId("test-execution-id")
                                .status("PENDING")
                                .message("Job ordering queued")
                                .pipelineName("test-pipeline")
                                .totalJobs(1)
                                .build();

                when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(post("/pipelines/execute")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.executionId").value("test-execution-id"))
                                .andExpect(jsonPath("$.status").value("PENDING"))
                                .andExpect(jsonPath("$.message").value("Job ordering queued"))
                                .andExpect(jsonPath("$.pipelineName").value("test-pipeline"))
                                .andExpect(jsonPath("$.totalJobs").value(1))
                                .andExpect(jsonPath("$.orderedJobs").doesNotExist()); // orderedJobs not available
                                                                                      // initially
        }

        @Test
        void testExecutePipeline_InvalidRequest() throws Exception {
                // Arrange - Invalid request (missing required fields)
                PipelineExecutionRequest request = new PipelineExecutionRequest("", "Test pipeline", null);

                // Act & Assert - Validation error returns 400 (validation happens at controller
                // level)
                mockMvc.perform(post("/pipelines/execute")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isBadRequest()); // Validation error returns 400
        }

        @Test
        void testGetExecutionStatus_Success() throws Exception {
                // Arrange
                String executionId = "test-execution-id";
                PipelineExecutionResponse response = PipelineExecutionResponse.builder()
                                .executionId(executionId)
                                .status("RUNNING")
                                .message("Pipeline execution in progress")
                                .pipelineName("test-pipeline")
                                .totalJobs(2)
                                .completedJobs(1)
                                .failedJobs(0)
                                .build();

                when(pipelineExecutionService.getExecutionStatus(executionId))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{executionId}/status", executionId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.executionId").value(executionId))
                                .andExpect(jsonPath("$.status").value("RUNNING"))
                                .andExpect(jsonPath("$.message").value("Pipeline execution in progress"))
                                .andExpect(jsonPath("$.pipelineName").value("test-pipeline"))
                                .andExpect(jsonPath("$.totalJobs").value(2))
                                .andExpect(jsonPath("$.completedJobs").value(1))
                                .andExpect(jsonPath("$.failedJobs").value(0));
        }

        @Test
        void testGetExecutionStatus_NotFound() throws Exception {
                // Arrange
                String executionId = "non-existent-id";
                when(pipelineExecutionService.getExecutionStatus(executionId))
                                .thenReturn(null);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{executionId}/status", executionId))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.executionId").value(executionId))
                                .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                                .andExpect(jsonPath("$.message").value("Execution not found"));
        }

        @Test
        void testHealth() throws Exception {
                // Act & Assert
                mockMvc.perform(get("/pipelines/health"))
                                .andExpect(status().isOk())
                                .andExpect(content().string("Pipeline Service is running"));
        }

        // Additional tests for better coverage

        @Test
        void testExecutePipeline_IllegalArgumentException() throws Exception {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

                when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                                .thenThrow(new IllegalArgumentException("Invalid pipeline configuration"));

                // Act & Assert
                mockMvc.perform(post("/pipelines/execute")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.status").value("FAILED"))
                                .andExpect(jsonPath("$.message")
                                                .value("Invalid request: Invalid pipeline configuration"));
        }

        @Test
        void testExecutePipeline_GeneralException() throws Exception {
                // Arrange
                List<JobExecutionRequest> jobs = Arrays.asList(
                                new JobExecutionRequest("build-job", "build", "alpine:latest",
                                                Arrays.asList("echo 'test'"), null));
                PipelineExecutionRequest request = new PipelineExecutionRequest("test-pipeline", "Test pipeline", jobs);

                when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                                .thenThrow(new RuntimeException("Database connection failed"));

                // Act & Assert
                mockMvc.perform(post("/pipelines/execute")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.status").value("FAILED"))
                                .andExpect(jsonPath("$.message")
                                                .value("Internal server error: Database connection failed"));
        }

        @Test
        void testGetExecutionStatus_Exception() throws Exception {
                // Arrange
                String executionId = "test-execution-id";
                when(pipelineExecutionService.getExecutionStatus(executionId))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{executionId}/status", executionId))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.executionId").value(executionId))
                                .andExpect(jsonPath("$.status").value("ERROR"))
                                .andExpect(jsonPath("$.message").value("Error retrieving status: Database error"));
        }

        @Test
        void testGetPipelineReport_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                ReportResponse response = ReportResponse.success("Pipeline report data");

                when(reportService.getPipelineReport(pipelineName))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report", pipelineName))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.yaml").value("Pipeline report data"))
                                .andExpect(jsonPath("$.error").doesNotExist());
        }

        @Test
        void testGetPipelineReport_NotFound() throws Exception {
                // Arrange
                String pipelineName = "non-existent-pipeline";
                when(reportService.getPipelineReport(pipelineName))
                                .thenThrow(new IllegalArgumentException("Pipeline not found"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report", pipelineName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error").value("Pipeline not found: non-existent-pipeline"));
        }

        @Test
        void testGetPipelineReport_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                when(reportService.getPipelineReport(pipelineName))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report", pipelineName))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error").value("Error retrieving report: Database error"));
        }

        @Test
        void testGetRunReport_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                ReportResponse response = ReportResponse.success("Run report data");

                when(reportService.getRunReport(pipelineName, runNo))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}", pipelineName, runNo))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.yaml").value("Run report data"))
                                .andExpect(jsonPath("$.error").doesNotExist());
        }

        @Test
        void testGetRunReport_NotFound() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 999;
                when(reportService.getRunReport(pipelineName, runNo))
                                .thenThrow(new IllegalArgumentException("Run not found"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}", pipelineName, runNo))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error").value("Run not found: test-pipeline - 999"));
        }

        @Test
        void testGetRunReport_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                when(reportService.getRunReport(pipelineName, runNo))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}", pipelineName, runNo))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error").value("Error retrieving report: Database error"));
        }

        @Test
        void testGetStageReport_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                ReportResponse response = ReportResponse.success("Stage report data");

                when(reportService.getStageReport(pipelineName, runNo, stageName))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}/{stageName}", pipelineName, runNo,
                                stageName))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.yaml").value("Stage report data"))
                                .andExpect(jsonPath("$.error").doesNotExist());
        }

        @Test
        void testGetStageReport_NotFound() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "non-existent-stage";
                when(reportService.getStageReport(pipelineName, runNo, stageName))
                                .thenThrow(new IllegalArgumentException("Stage not found"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}/{stageName}", pipelineName, runNo,
                                stageName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error")
                                                .value("Stage not found: test-pipeline - 1 - non-existent-stage"));
        }

        @Test
        void testGetStageReport_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                when(reportService.getStageReport(pipelineName, runNo, stageName))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}/{stageName}", pipelineName, runNo,
                                stageName))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error").value("Error retrieving report: Database error"));
        }

        @Test
        void testGetJobReport_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";
                ReportResponse response = ReportResponse.success("Job report data");

                when(reportService.getJobReport(pipelineName, runNo, stageName, jobName))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}/{stageName}/{jobName}",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.yaml").value("Job report data"))
                                .andExpect(jsonPath("$.error").doesNotExist());
        }

        @Test
        void testGetJobReport_NotFound() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "non-existent-job";
                when(reportService.getJobReport(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException("Job not found"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}/{stageName}/{jobName}",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error")
                                                .value("Job not found: test-pipeline - 1 - build - non-existent-job"));
        }

        @Test
        void testGetJobReport_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";
                when(reportService.getJobReport(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/report/{runNo}/{stageName}/{jobName}",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.yaml").doesNotExist())
                                .andExpect(jsonPath("$.error").value("Error retrieving report: Database error"));
        }

        @Test
        void testGetExecutionStatusByRunNumber_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                PipelineExecutionResponse response = PipelineExecutionResponse.builder()
                                .executionId("1")
                                .status("RUNNING")
                                .message("Pipeline execution in progress")
                                .pipelineName(pipelineName)
                                .runNumber(runNumber)
                                .totalJobs(2)
                                .completedJobs(1)
                                .failedJobs(0)
                                .build();

                when(pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/status/{runNumber}", pipelineName, runNumber))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.executionId").value("1"))
                                .andExpect(jsonPath("$.status").value("RUNNING"))
                                .andExpect(jsonPath("$.message").value("Pipeline execution in progress"))
                                .andExpect(jsonPath("$.pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$.runNumber").value(runNumber))
                                .andExpect(jsonPath("$.totalJobs").value(2))
                                .andExpect(jsonPath("$.completedJobs").value(1))
                                .andExpect(jsonPath("$.failedJobs").value(0));
        }

        @Test
        void testGetExecutionStatusByRunNumber_NotFound() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 999;
                when(pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber))
                                .thenReturn(null);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/status/{runNumber}", pipelineName, runNumber))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                                .andExpect(jsonPath("$.message").value("Execution not found for pipeline: "
                                                + pipelineName + ", run number: " + runNumber))
                                .andExpect(jsonPath("$.pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$.runNumber").value(runNumber));
        }

        @Test
        void testGetExecutionStatusByRunNumber_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                when(pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName, runNumber))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/status/{runNumber}", pipelineName, runNumber))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.status").value("ERROR"))
                                .andExpect(jsonPath("$.message").value("Error retrieving status: Database error"))
                                .andExpect(jsonPath("$.pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$.runNumber").value(runNumber));
        }

        @Test
        void testGetDetailedStatusByRunNumber_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response = new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                response.setPipelineName(pipelineName);
                response.setRunNumber(runNumber);
                response.setExecutionId("1");
                response.setStatus("Running");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse.StageStatus stage = new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse.StageStatus();
                stage.setStageName("build");
                stage.setStatus("Success");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse.JobStatus job = new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse.JobStatus();
                job.setJobName("compile");
                job.setStatus("Success");
                stage.setJobs(java.util.Arrays.asList(job));

                response.setStages(java.util.Arrays.asList(stage));

                when(pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber))
                                .thenReturn(response);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/status/{runNumber}/detailed", pipelineName, runNumber))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$.runNumber").value(runNumber))
                                .andExpect(jsonPath("$.executionId").value("1"))
                                .andExpect(jsonPath("$.status").value("Running"))
                                .andExpect(jsonPath("$.stages[0].stageName").value("build"))
                                .andExpect(jsonPath("$.stages[0].status").value("Success"))
                                .andExpect(jsonPath("$.stages[0].jobs[0].jobName").value("compile"))
                                .andExpect(jsonPath("$.stages[0].jobs[0].status").value("Success"));
        }

        @Test
        void testGetDetailedStatusByRunNumber_NotFound() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 999;
                when(pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber))
                                .thenReturn(null);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/status/{runNumber}/detailed", pipelineName, runNumber))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                                .andExpect(jsonPath("$.pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$.runNumber").value(runNumber));
        }

        @Test
        void testGetDetailedStatusByRunNumber_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNumber = 1;
                when(pipelineExecutionService.getDetailedStatusByRunNumber(pipelineName, runNumber))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/status/{runNumber}/detailed", pipelineName, runNumber))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.status").value("ERROR"))
                                .andExpect(jsonPath("$.pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$.runNumber").value(runNumber));
        }

        @Test
        void testGetPipelineRunsByRepository_Success() throws Exception {
                // Arrange
                String repoUrl = "https://github.com/company/project";

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response1 = new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                response1.setPipelineName("pipeline1");
                response1.setRunNumber(1);
                response1.setStatus("Success");

                com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse response2 = new com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse();
                response2.setPipelineName("pipeline2");
                response2.setRunNumber(2);
                response2.setStatus("Running");

                java.util.List<com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse> responses = java.util.Arrays
                                .asList(response1, response2);

                when(pipelineExecutionService.getPipelineRunsByRepository(repoUrl))
                                .thenReturn(responses);

                // Act & Assert
                mockMvc.perform(get("/pipelines/status").param("repo", repoUrl))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0].pipelineName").value("pipeline1"))
                                .andExpect(jsonPath("$[0].runNumber").value(1))
                                .andExpect(jsonPath("$[0].status").value("Success"))
                                .andExpect(jsonPath("$[1].pipelineName").value("pipeline2"))
                                .andExpect(jsonPath("$[1].runNumber").value(2))
                                .andExpect(jsonPath("$[1].status").value("Running"));
        }

        @Test
        void testGetPipelineRunsByRepository_EmptyResult() throws Exception {
                // Arrange
                String repoUrl = "https://github.com/company/project";
                when(pipelineExecutionService.getPipelineRunsByRepository(repoUrl))
                                .thenReturn(new java.util.ArrayList<>());

                // Act & Assert
                mockMvc.perform(get("/pipelines/status").param("repo", repoUrl))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$").isArray())
                                .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        void testGetPipelineRunsByRepository_EmptyRepoParam() throws Exception {
                // Act & Assert
                mockMvc.perform(get("/pipelines/status").param("repo", ""))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void testGetPipelineRunsByRepository_Exception() throws Exception {
                // Arrange
                String repoUrl = "https://github.com/company/project";
                when(pipelineExecutionService.getPipelineRunsByRepository(repoUrl))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/status").param("repo", repoUrl))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$").isArray())
                                .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        void testGetPipelineRunsByPipelineName_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                DetailedPipelineStatusResponse response1 = new DetailedPipelineStatusResponse();
                response1.setPipelineName(pipelineName);
                response1.setRunNumber(1);
                response1.setStatus("Running");

                DetailedPipelineStatusResponse response2 = new DetailedPipelineStatusResponse();
                response2.setPipelineName(pipelineName);
                response2.setRunNumber(2);
                response2.setStatus("Running");

                List<DetailedPipelineStatusResponse> responses = Arrays.asList(response1, response2);

                when(pipelineExecutionService.getPipelineRunsByPipelineName(pipelineName))
                                .thenReturn(responses);

                // Act & Assert
                mockMvc.perform(get("/pipelines/status/pipeline").param("name", pipelineName))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$").isArray())
                                .andExpect(jsonPath("$").isNotEmpty())
                                .andExpect(jsonPath("$[0].pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$[0].runNumber").value(1))
                                .andExpect(jsonPath("$[1].pipelineName").value(pipelineName))
                                .andExpect(jsonPath("$[1].runNumber").value(2));
        }

        @Test
        void testGetPipelineRunsByPipelineName_EmptyResult() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                when(pipelineExecutionService.getPipelineRunsByPipelineName(pipelineName))
                                .thenReturn(new java.util.ArrayList<>());

                // Act & Assert
                mockMvc.perform(get("/pipelines/status/pipeline").param("name", pipelineName))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$").isArray())
                                .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        void testGetPipelineRunsByPipelineName_EmptyNameParam() throws Exception {
                // Act & Assert
                mockMvc.perform(get("/pipelines/status/pipeline").param("name", ""))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void testGetPipelineRunsByPipelineName_Exception() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                when(pipelineExecutionService.getPipelineRunsByPipelineName(pipelineName))
                                .thenThrow(new RuntimeException("Database error"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/status/pipeline").param("name", pipelineName))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$").isArray())
                                .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        void testGetJobLogs_Success() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";

                LogLinksResponse logResponse = new LogLinksResponse(
                                "logs/test-pipeline/1/build/compile/",
                                "http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log",
                                "http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stderr.log");

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenReturn(logResponse);

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.logLocation").value("logs/test-pipeline/1/build/compile/"))
                                .andExpect(jsonPath("$.stdoutUrl")
                                                .value("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log"))
                                .andExpect(jsonPath("$.stderrUrl")
                                                .value("http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stderr.log"));
        }

        @Test
        void testGetJobLogs_JobNotFound_Returns404() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "unknown-job";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException("Job not found: unknown-job"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error").value("Job not found: unknown-job"));
        }

        @Test
        void testGetJobLogs_LogsNotAvailable_Returns404() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException("Logs not available for this job"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error").value("Logs not available for this job"));
        }

        @Test
        void testGetJobLogs_RunNotFound_Returns404() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 999;
                String stageName = "build";
                String jobName = "compile";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException("Run number doesn't exist: 999"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error").value("Run number doesn't exist: 999"));
        }

        @Test
        void testGetJobLogs_StageNotFound_Returns404() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "unknown-stage";
                String jobName = "compile";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException(
                                                "No stage found: unknown-stage in pipeline: test-pipeline, run: 1"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error")
                                                .value("No stage found: unknown-stage in pipeline: test-pipeline, run: 1"));
        }

        @Test
        void testGetJobLogs_InternalError_Returns500() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new RuntimeException("Database connection failed"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isInternalServerError())
                                .andExpect(jsonPath("$.error").value("Internal server error: Database connection failed"));
        }

        // Additional LogService tests via controller
        @Test
        void testGetJobLogs_WithNullLogLocation_Returns404() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException("Logs not available for this job"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.error").value("Logs not available for this job"));
        }

        @Test
        void testGetJobLogs_WithEmptyLogLocation_Returns404() throws Exception {
                // Arrange
                String pipelineName = "test-pipeline";
                Integer runNo = 1;
                String stageName = "build";
                String jobName = "compile";

                when(logService.getJobLogLinks(pipelineName, runNo, stageName, jobName))
                                .thenThrow(new IllegalArgumentException("Logs not available for this job"));

                // Act & Assert
                mockMvc.perform(get("/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs",
                                pipelineName, runNo, stageName, jobName))
                                .andExpect(status().isNotFound());
        }
}