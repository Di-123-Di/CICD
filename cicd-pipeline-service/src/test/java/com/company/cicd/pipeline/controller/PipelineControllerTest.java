package com.company.cicd.pipeline.controller;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.ReportService;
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

        private ObjectMapper objectMapper;

        @BeforeEach
        void setUp() {
                objectMapper = new ObjectMapper();
                objectMapper.findAndRegisterModules(); // Enable Java 8 time support
                mockMvc = MockMvcBuilders
                                .standaloneSetup(new PipelineController(pipelineExecutionService, reportService))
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
}