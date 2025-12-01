package com.company.cicd.cli.integration;

import com.company.cicd.cli.dto.JobExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionResponse;
import com.company.cicd.cli.service.PipelineServiceClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PipelineServiceClient using MockWebServer to simulate HTTP responses.
 * This test covers HTTP success response branches for executePipeline, 
 * getExecutionStatus, and isHealthy methods.
 * 
 * Note: These tests use MockWebServer (not real external services), so they are
 * treated as unit tests and run by Surefire, not Failsafe.
 */
class PipelineServiceClientMockWebServerTest {

    private MockWebServer mockWebServer;
    private PipelineServiceClient pipelineServiceClient;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
        
        baseUrl = "http://" + mockWebServer.getHostName() + ":" + mockWebServer.getPort();
        pipelineServiceClient = new PipelineServiceClient(baseUrl);
    }

    @AfterEach
    void tearDown() throws Exception {
        mockWebServer.shutdown();
    }

    @Test
    void testExecutePipeline_WithSuccessfulResponse_ReturnsResponse() throws Exception {
        // Given
        String mockResponseJson = "{\"executionId\":\"exec-123\",\"status\":\"PENDING\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When
        PipelineExecutionResponse result = pipelineServiceClient.executePipeline(request);

        // Then
        assertNotNull(result);
        assertEquals("exec-123", result.getExecutionId());
        
        RecordedRequest recordedRequest = mockWebServer.takeRequest();
        assertTrue(recordedRequest.getPath().contains("/api/pipelines/execute"));
        assertEquals("POST", recordedRequest.getMethod());
        assertEquals("application/json", recordedRequest.getHeader("Content-Type"));
    }

    @Test
    void testExecutePipeline_WithNullRequest_ThrowsException() {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            pipelineServiceClient.executePipeline(null);
        });
    }

    @Test
    void testExecutePipeline_WithEmptyPipelineName_ThrowsException() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("");
        request.setPipelineDescription("Test");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_WithNullJobs_ThrowsException() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription("Test");
        request.setJobs(null);
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_WithEmptyWorkingDirectory_ThrowsException() {
        // Given
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription("Test");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_With500Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testGetExecutionStatus_WithSuccessfulResponse_ReturnsResponse() throws Exception {
        // Given
        String mockResponseJson = "{\"executionId\":\"exec-123\",\"status\":\"SUCCESS\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        PipelineExecutionResponse result = pipelineServiceClient.getExecutionStatus("exec-123");

        // Then
        assertNotNull(result);
        assertEquals("exec-123", result.getExecutionId());
        
        RecordedRequest recordedRequest = mockWebServer.takeRequest();
        assertTrue(recordedRequest.getPath().contains("/api/pipelines/exec-123/status"));
        assertEquals("GET", recordedRequest.getMethod());
    }

    @Test
    void testGetExecutionStatus_With404Response_ReturnsNull() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found"));

        // When
        PipelineExecutionResponse result = pipelineServiceClient.getExecutionStatus("nonexistent");

        // Then
        assertNull(result);
    }

    @Test
    void testGetExecutionStatus_WithNullExecutionId_ThrowsException() {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            pipelineServiceClient.getExecutionStatus(null);
        });
    }

    @Test
    void testGetExecutionStatus_WithEmptyExecutionId_ThrowsException() {
        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            pipelineServiceClient.getExecutionStatus("");
        });
    }

    @Test
    void testIsHealthy_With200Response_ReturnsTrue() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody("OK"));

        // When
        boolean result = pipelineServiceClient.isHealthy();

        // Then
        assertTrue(result);
        
        RecordedRequest recordedRequest = mockWebServer.takeRequest();
        assertTrue(recordedRequest.getPath().contains("/api/pipelines/health"));
        assertEquals("GET", recordedRequest.getMethod());
    }

    @Test
    void testIsHealthy_WithNon200Response_ReturnsFalse() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(503)
                .setBody("Service Unavailable"));

        // When
        boolean result = pipelineServiceClient.isHealthy();

        // Then
        assertFalse(result);
    }

    @Test
    void testIsHealthy_WithConnectionError_ReturnsFalse() throws Exception {
        // Given - shutdown the server before making request
        mockWebServer.shutdown();

        // When
        boolean result = pipelineServiceClient.isHealthy();

        // Then
        assertFalse(result);
    }

    @Test
    void testExecutePipeline_OverloadedMethod_Works() throws Exception {
        // Given
        String mockResponseJson = "{\"executionId\":\"exec-456\",\"status\":\"PENDING\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        List<JobExecutionRequest> jobs = Arrays.asList();
        
        // When
        PipelineExecutionResponse result = pipelineServiceClient.executePipeline(
                "test-pipeline", "Test description", jobs, "/tmp/test");

        // Then
        assertNotNull(result);
        assertEquals("exec-456", result.getExecutionId());
    }

    @Test
    void testExecutePipeline_WithSuccessButErrorStatus_ThrowsIOException() throws Exception {
        // Given - status code 201 is considered error by the code (only 200 is OK)
        String mockResponseJson = "{\"executionId\":\"exec-201\",\"status\":\"ACCEPTED\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(201)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then - 201 is not HTTP_OK so it throws error
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testGetExecutionStatus_WithMultiLineErrorResponse() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Error line 1\nError line 2\nError line 3"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatus("exec-123");
        });
    }

    @Test
    void testExecutePipeline_WithLargeResponseBody() throws Exception {
        // Given
        String largeResponse = "{\"executionId\":\"exec-large\",\"data\":\"" + 
                "x".repeat(10000) + "\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(largeResponse)
                .addHeader("Content-Type", "application/json"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When
        PipelineExecutionResponse result = pipelineServiceClient.executePipeline(request);

        // Then
        assertNotNull(result);
        assertEquals("exec-large", result.getExecutionId());
    }

    @Test
    void testExecutePipeline_With400Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(400)
                .setBody("Bad Request"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_With401Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(401)
                .setBody("Unauthorized"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_With403Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(403)
                .setBody("Forbidden"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testGetExecutionStatus_With400Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(400)
                .setBody("Bad Request"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatus("exec-123");
        });
    }

    @Test
    void testGetExecutionStatus_With500Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatus("exec-123");
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithSuccessfulResponse_ReturnsResponse() throws Exception {
        // Given
        String mockResponseJson = "{\"executionId\":\"exec-123\",\"status\":\"SUCCESS\",\"runNumber\":1}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        PipelineExecutionResponse result = pipelineServiceClient.getExecutionStatusByRunNumber("test-pipeline", 1);

        // Then
        assertNotNull(result);
        assertEquals("exec-123", result.getExecutionId());
        assertEquals(1, result.getRunNumber());
    }

    @Test
    void testGetExecutionStatusByRunNumber_With404Response_ReturnsNull() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found"));

        // When
        PipelineExecutionResponse result = pipelineServiceClient.getExecutionStatusByRunNumber("test-pipeline", 999);

        // Then
        assertNull(result);
    }

    @Test
    void testGetExecutionStatusByRunNumber_With400Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(400)
                .setBody("Bad Request"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_With500Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithSuccessfulResponse_ReturnsResponse() throws Exception {
        // Given
        String mockResponseJson = "{\"pipelineName\":\"test-pipeline\",\"runNumber\":1,\"status\":\"Running\",\"stages\":[]}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        com.company.cicd.cli.dto.DetailedPipelineStatusResponse result = 
                pipelineServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1);

        // Then
        assertNotNull(result);
        assertEquals("test-pipeline", result.getPipelineName());
        assertEquals(1, result.getRunNumber());
    }

    @Test
    void testGetDetailedStatusByRunNumber_With404Response_ReturnsNull() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found"));

        // When
        com.company.cicd.cli.dto.DetailedPipelineStatusResponse result = 
                pipelineServiceClient.getDetailedStatusByRunNumber("test-pipeline", 999);

        // Then
        assertNull(result);
    }

    @Test
    void testGetDetailedStatusByRunNumber_With400Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(400)
                .setBody("Bad Request"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_With500Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetPipelineRunsByRepository_WithSuccessfulResponse_ReturnsList() throws Exception {
        // Given
        String mockResponseJson = "[{\"pipelineName\":\"pipeline1\",\"runNumber\":1,\"status\":\"Success\"}," +
                "{\"pipelineName\":\"pipeline2\",\"runNumber\":2,\"status\":\"Running\"}]";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        java.util.List<com.company.cicd.cli.dto.DetailedPipelineStatusResponse> result = 
                pipelineServiceClient.getPipelineRunsByRepository("https://github.com/company/project");

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("pipeline1", result.get(0).getPipelineName());
        assertEquals("pipeline2", result.get(1).getPipelineName());
    }

    @Test
    void testGetPipelineRunsByRepository_With400Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(400)
                .setBody("Bad Request"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getPipelineRunsByRepository("https://github.com/company/project");
        });
    }

    @Test
    void testGetPipelineRunsByRepository_With500Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getPipelineRunsByRepository("https://github.com/company/project");
        });
    }

    @Test
    void testExecutePipeline_WithErrorStream_ReadsErrorBody() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(400)
                .setBody("Error: Invalid request"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then
        Exception exception = assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
        assertTrue(exception.getMessage().contains("400") || exception.getMessage().contains("Error"));
    }

    @Test
    void testGetExecutionStatus_WithErrorStream_ReadsErrorBody() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Error: Database connection failed"));

        // When & Then
        Exception exception = assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatus("exec-123");
        });
        assertTrue(exception.getMessage().contains("500") || exception.getMessage().contains("Error"));
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithErrorStream_ReadsErrorBody() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Error: Internal server error"));

        // When & Then
        Exception exception = assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatusByRunNumber("test-pipeline", 1);
        });
        assertTrue(exception.getMessage().contains("500") || exception.getMessage().contains("Error"));
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithErrorStream_ReadsErrorBody() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Error: Service unavailable"));

        // When & Then
        Exception exception = assertThrows(Exception.class, () -> {
            pipelineServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1);
        });
        assertTrue(exception.getMessage().contains("500") || exception.getMessage().contains("Error"));
    }

    @Test
    void testGetPipelineRunsByRepository_WithErrorStream_ReadsErrorBody() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Error: Repository not found"));

        // When & Then
        Exception exception = assertThrows(Exception.class, () -> {
            pipelineServiceClient.getPipelineRunsByRepository("https://github.com/company/project");
        });
        assertTrue(exception.getMessage().contains("500") || exception.getMessage().contains("Error"));
    }

    @Test
    void testExecutePipeline_WithNon200SuccessCode_ThrowsIOException() throws Exception {
        // Given - 201 is in success range but not HTTP_OK (200)
        String mockResponseJson = "{\"executionId\":\"exec-201\",\"status\":\"ACCEPTED\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(201)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test-pipeline");
        request.setPipelineDescription("Test pipeline");
        request.setJobs(Arrays.asList());
        request.setWorkingDirectory("/tmp/test");

        // When & Then - 201 is not HTTP_OK so it throws error
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.executePipeline(request);
        });
    }

    @Test
    void testGetExecutionStatus_WithNon200Non404Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(403)
                .setBody("Forbidden"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatus("exec-123");
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithNon200Non404Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(403)
                .setBody("Forbidden"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getExecutionStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithNon200Non404Response_ThrowsIOException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(403)
                .setBody("Forbidden"));

        // When & Then
        assertThrows(Exception.class, () -> {
            pipelineServiceClient.getDetailedStatusByRunNumber("test-pipeline", 1);
        });
    }
}

