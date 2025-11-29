package com.company.cicd.jobexecutor.controller;

import com.company.cicd.jobexecutor.service.RabbitMQJobProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for JobController.
 * Tests the REST endpoints for health check and failure tracking management.
 * Note: Job execution is now handled through RabbitMQ, not direct HTTP API.
 */
@ExtendWith(MockitoExtension.class)
class JobControllerTest {

    @Mock
    private RabbitMQJobProcessor mockRabbitMQJobProcessor;

    private JobController jobController;

    @BeforeEach
    void setUp() throws Exception {
        jobController = new JobController();
        // Use reflection to inject the mock
        var field = JobController.class.getDeclaredField("rabbitMQJobProcessor");
        field.setAccessible(true);
        field.set(jobController, mockRabbitMQJobProcessor);
    }

    @Test
    void health_ReturnsHealthStatus() {
        // When
        ResponseEntity<Map<String, String>> response = jobController.health();

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsKey("status");
        assertThat(response.getBody()).containsKey("service");
        assertThat(response.getBody().get("status")).isEqualTo("UP");
        assertThat(response.getBody().get("service")).isEqualTo("Job Executor Service");
    }

    @Test
    void clearFailureTracking_WithValidPipelineName_ReturnsSuccess() {
        // Given
        String pipelineName = "test-pipeline";
        
        // When
        ResponseEntity<Map<String, String>> response = jobController.clearFailureTracking(pipelineName);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("SUCCESS");
        assertThat(response.getBody().get("message")).contains(pipelineName);
        assertThat(response.getBody().get("pipelineName")).isEqualTo(pipelineName);
        verify(mockRabbitMQJobProcessor).clearPipelineFailureTracking(pipelineName);
    }

    @Test
    void clearFailureTracking_WithException_ReturnsError() {
        // Given
        String pipelineName = "test-pipeline";
        doThrow(new RuntimeException("Processing error"))
                .when(mockRabbitMQJobProcessor).clearPipelineFailureTracking(pipelineName);
        
        // When
        ResponseEntity<Map<String, String>> response = jobController.clearFailureTracking(pipelineName);
        
        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("ERROR");
        assertThat(response.getBody().get("message")).contains("Failed to clear failure tracking");
        assertThat(response.getBody().get("pipelineName")).isEqualTo(pipelineName);
    }

    @Test
    void constructor_InitializesCorrectly() {
        // When
        JobController controller = new JobController();

        // Then - Should not throw exception
        assertThat(controller).isNotNull();
    }
}
