package com.company.cicd.pipeline.controller;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PipelineControllerTest {

    @Mock
    private PipelineExecutionService pipelineExecutionService;

    @InjectMocks
    private PipelineController pipelineController;

    private PipelineExecutionRequest validRequest;
    private PipelineExecutionResponse successResponse;

    @BeforeEach
    void setUp() {
        // Setup valid request
        validRequest = new PipelineExecutionRequest();
        validRequest.setPipelineName("Test Pipeline");
        validRequest.setPipelineDescription("A test pipeline");

        JobExecutionRequest job1 = new JobExecutionRequest();
        job1.setJobId("job-1");
        job1.setJobName("Build Job");
        job1.setStage("build");
        job1.setImage("maven:3.8.5-openjdk-17");
        job1.setScript(Arrays.asList("mvn clean", "mvn compile"));

        JobExecutionRequest job2 = new JobExecutionRequest();
        job2.setJobId("job-2");
        job2.setJobName("Test Job");
        job2.setStage("test");
        job2.setImage("maven:3.8.5-openjdk-17");
        job2.setScript(Arrays.asList("mvn test"));

        validRequest.setJobs(Arrays.asList(job1, job2));

        // Setup success response
        successResponse = PipelineExecutionResponse.builder()
                .executionId("exec-123")
                .status("RUNNING")
                .message("Pipeline execution started")
                .pipelineName("Test Pipeline")
                .totalJobs(2)
                .completedJobs(0)
                .failedJobs(0)
                .build();
    }

    @Test
    void executePipeline_WithValidRequest_ShouldReturnOk() {
        // Given
        when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                .thenReturn(successResponse);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.executePipeline(validRequest);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo("exec-123");
        assertThat(response.getBody().getStatus()).isEqualTo("RUNNING");
        assertThat(response.getBody().getMessage()).isEqualTo("Pipeline execution started");
    }

    @Test
    void executePipeline_WithIllegalArgumentException_ShouldReturnBadRequest() {
        // Given
        String errorMessage = "Invalid pipeline configuration";
        when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new IllegalArgumentException(errorMessage));

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.executePipeline(validRequest);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Invalid request: " + errorMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void executePipeline_WithRuntimeException_ShouldReturnInternalServerError() {
        // Given
        String errorMessage = "Database connection failed";
        when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new RuntimeException(errorMessage));

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.executePipeline(validRequest);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error: " + errorMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void executePipeline_WithCheckedException_ShouldReturnInternalServerError() {
        // Given
        String errorMessage = "File not found";
        when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                .thenThrow(new RuntimeException(errorMessage));

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.executePipeline(validRequest);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("FAILED");
        assertThat(response.getBody().getMessage()).isEqualTo("Internal server error: " + errorMessage);
        assertThat(response.getBody().getExecutionId()).isNull();
    }

    @Test
    void getExecutionStatus_WithValidExecutionId_ShouldReturnOk() {
        // Given
        String executionId = "exec-123";
        when(pipelineExecutionService.getExecutionStatus(executionId)).thenReturn(successResponse);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.getExecutionStatus(executionId);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo("exec-123");
        assertThat(response.getBody().getStatus()).isEqualTo("RUNNING");
    }

    @Test
    void getExecutionStatus_WithNullResponse_ShouldReturnNotFound() {
        // Given
        String executionId = "non-existent-exec";
        when(pipelineExecutionService.getExecutionStatus(executionId)).thenReturn(null);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.getExecutionStatus(executionId);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo(executionId);
        assertThat(response.getBody().getStatus()).isEqualTo("NOT_FOUND");
        assertThat(response.getBody().getMessage()).isEqualTo("Execution not found");
    }

    @Test
    void getExecutionStatus_WithException_ShouldReturnInternalServerError() {
        // Given
        String executionId = "exec-123";
        String errorMessage = "Database error";
        when(pipelineExecutionService.getExecutionStatus(executionId))
                .thenThrow(new RuntimeException(errorMessage));

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.getExecutionStatus(executionId);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo(executionId);
        assertThat(response.getBody().getStatus()).isEqualTo("ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("Error retrieving status: " + errorMessage);
    }

    @Test
    void getExecutionStatus_WithCheckedException_ShouldReturnInternalServerError() {
        // Given
        String executionId = "exec-123";
        String errorMessage = "File system error";
        when(pipelineExecutionService.getExecutionStatus(executionId))
                .thenThrow(new RuntimeException(errorMessage));

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.getExecutionStatus(executionId);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo(executionId);
        assertThat(response.getBody().getStatus()).isEqualTo("ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("Error retrieving status: " + errorMessage);
    }

    @Test
    void health_ShouldReturnOk() {
        // When
        ResponseEntity<String> response = pipelineController.health();

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("Pipeline Service is running");
    }

    @Test
    void executePipeline_WithEmptyJobs_ShouldCallService() {
        // Given
        PipelineExecutionRequest requestWithEmptyJobs = new PipelineExecutionRequest();
        requestWithEmptyJobs.setPipelineName("Empty Pipeline");
        requestWithEmptyJobs.setJobs(Arrays.asList());

        when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                .thenReturn(successResponse);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.executePipeline(requestWithEmptyJobs);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    void executePipeline_WithNullJobs_ShouldCallService() {
        // Given
        PipelineExecutionRequest requestWithNullJobs = new PipelineExecutionRequest();
        requestWithNullJobs.setPipelineName("Null Jobs Pipeline");
        requestWithNullJobs.setJobs(null);

        when(pipelineExecutionService.executePipeline(any(PipelineExecutionRequest.class)))
                .thenReturn(successResponse);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.executePipeline(requestWithNullJobs);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    void getExecutionStatus_WithEmptyExecutionId_ShouldCallService() {
        // Given
        String emptyExecutionId = "";
        when(pipelineExecutionService.getExecutionStatus(emptyExecutionId)).thenReturn(null);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.getExecutionStatus(emptyExecutionId);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo(emptyExecutionId);
    }

    @Test
    void getExecutionStatus_WithNullExecutionId_ShouldCallService() {
        // Given
        String nullExecutionId = null;
        when(pipelineExecutionService.getExecutionStatus(nullExecutionId)).thenReturn(null);

        // When
        ResponseEntity<PipelineExecutionResponse> response = pipelineController.getExecutionStatus(nullExecutionId);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getExecutionId()).isEqualTo(nullExecutionId);
    }
}