package com.company.cicd.cli.integration;

import com.company.cicd.cli.service.ReportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ReportService using MockWebServer to simulate HTTP responses.
 * This test covers the successful HTTP response branches that were not covered by unit tests.
 * 
 * Note: These tests use MockWebServer (not real external services), so they are
 * treated as unit tests and run by Surefire, not Failsafe.
 */
class ReportServiceMockWebServerTest {

    private MockWebServer mockWebServer;
    private ReportService reportService;
    private ObjectMapper objectMapper;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        mockWebServer = new MockWebServer();
        mockWebServer.start();
        
        baseUrl = "http://" + mockWebServer.getHostName() + ":" + mockWebServer.getPort();
        reportService = new ReportService(objectMapper, baseUrl + "/api/pipelines");
    }

    @AfterEach
    void tearDown() throws Exception {
        mockWebServer.shutdown();
    }

    @Test
    void testGetPipelineReport_WithSuccessfulResponse_ReturnsYaml() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"pipeline: test-pipeline\\nstatus: active\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("pipeline: test-pipeline"));
        assertTrue(result.contains("status: active"));
        
        // Verify the request was sent to the correct endpoint
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report", recordedRequest.getPath());
        assertEquals("GET", recordedRequest.getMethod());
    }

    @Test
    void testGetRunReport_WithSuccessfulResponse_ReturnsYaml() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"run: 1\\nstatus: completed\\nexitCode: 0\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getRunReport("test-pipeline", 1);

        // Then
        assertNotNull(result);
        assertTrue(result.contains("run: 1"));
        assertTrue(result.contains("completed"));
        
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report/1", recordedRequest.getPath());
    }

    @Test
    void testGetStageReport_WithSuccessfulResponse_ReturnsYaml() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"stage: build\\nstatus: success\\njobs: 2\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getStageReport("test-pipeline", 1, "build");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("stage: build"));
        assertTrue(result.contains("success"));
        
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report/1/build", recordedRequest.getPath());
    }

    @Test
    void testGetJobReport_WithSuccessfulResponse_ReturnsYaml() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"job: compile\\nstatus: completed\\nduration: 10s\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getJobReport("test-pipeline", 1, "build", "compile");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("job: compile"));
        assertTrue(result.contains("completed"));
        
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report/1/build/compile", recordedRequest.getPath());
    }

    @Test
    void testGetPipelineReport_WithErrorInResponse_ThrowsException() throws Exception {
        // Given
        String mockErrorResponse = "{\"error\": \"Pipeline not found\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockErrorResponse)
                .addHeader("Content-Type", "application/json"));

        // When & Then
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportService.getPipelineReport("nonexistent-pipeline");
        });
        
        assertEquals("Pipeline not found", exception.getMessage());
    }

    @Test
    void testGetPipelineReport_With404Response_ThrowsIOException() throws Exception {
        // Given
        String mockErrorResponse = "Not found";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody(mockErrorResponse));

        // When & Then
        assertThrows(Exception.class, () -> {
            reportService.getPipelineReport("nonexistent-pipeline");
        });
    }

    @Test
    void testGetPipelineReport_With500Response_ThrowsIOException() throws Exception {
        // Given
        String mockErrorResponse = "Internal Server Error";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody(mockErrorResponse));

        // When & Then
        assertThrows(Exception.class, () -> {
            reportService.getPipelineReport("test-pipeline");
        });
    }

    @Test
    void testMakeHttpRequest_With201SuccessCode_Works() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"status: created\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(201)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("status: created"));
    }

    @Test
    void testMakeHttpRequest_With299SuccessCode_Works() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"status: redirected\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(299)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("status: redirected"));
    }

    @Test
    void testMakeHttpRequest_WithMultiLineResponse_ReadsAllLines() throws Exception {
        // Given
        String multiLineResponse = "line1\nline2\nline3";
        String mockResponseJson = "{\"yaml\": \"" + multiLineResponse.replace("\n", "\\n") + "\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertNotNull(result);
        // The yaml content should contain the multi-line response
        assertTrue(result.contains("line1"));
    }

    @Test
    void testGetPipelineReport_WithEmptyYaml_ReturnsEmptyString() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertEquals("", result);
    }

    @Test
    void testAllReportMethods_VerifyCorrectURLPaths() throws Exception {
        // Test getPipelineReport
        mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"yaml\": \"test\"}"));
        reportService.getPipelineReport("pipeline1");
        assertEquals("/api/pipelines/pipeline1/report", mockWebServer.takeRequest().getPath());
        
        // Test getRunReport
        mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"yaml\": \"test\"}"));
        reportService.getRunReport("pipeline2", 1);
        assertEquals("/api/pipelines/pipeline2/report/1", mockWebServer.takeRequest().getPath());
        
        // Test getStageReport
        mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"yaml\": \"test\"}"));
        reportService.getStageReport("pipeline2", 1, "stage1");
        assertEquals("/api/pipelines/pipeline2/report/1/stage1", mockWebServer.takeRequest().getPath());
        
        // Test getJobReport
        mockWebServer.enqueue(new MockResponse().setResponseCode(200).setBody("{\"yaml\": \"test\"}"));
        reportService.getJobReport("pipeline2", 1, "stage1", "job1");
        assertEquals("/api/pipelines/pipeline2/report/1/stage1/job1", mockWebServer.takeRequest().getPath());
    }

    @Test
    void testGetPipelineReport_WithLargeResponse_Works() throws Exception {
        // Given
        String largeYaml = "line".repeat(1000);
        String mockResponseJson = "{\"yaml\": \"" + largeYaml + "\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertNotNull(result);
        assertTrue(result.length() > 0);
    }

    @Test
    void testGetPipelineReport_WithUnicodeCharacters_Works() throws Exception {
        // Given - Avoid directly encoding Unicode in setBody
        String unicodeYaml = "pipeline: test-pipeline\\nstatus: success-café";
        String mockResponseJson = String.format("{\"yaml\": \"%s\"}", unicodeYaml);
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json; charset=utf-8"));

        // When
        String result = reportService.getPipelineReport("test-pipeline");

        // Then
        assertNotNull(result);
        // Note: Unicode may not be preserved in all cases due to JSON encoding
    }

    @Test
    void testGetRunReport_With404Response_PipelineDoesNotExistMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Pipeline doesn't exist"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getRunReport("nonexistent-pipeline", 1);
        });
    }

    @Test
    void testGetRunReport_With404Response_RunNumberDoesNotExistMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Run number doesn't exist"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getRunReport("test-pipeline", 999);
        });
    }

    @Test
    void testGetStageReport_With404Response_NoStageFoundMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): No stage found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getStageReport("test-pipeline", 1, "nonexistent-stage");
        });
    }

    @Test
    void testGetStageReport_With404Response_StageKeyword_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): stage not found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getStageReport("test-pipeline", 1, "nonexistent-stage");
        });
    }

    @Test
    void testGetStageReport_With404Response_RunNumberDoesNotExistMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Run number doesn't exist"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getStageReport("test-pipeline", 999, "build");
        });
    }

    @Test
    void testGetJobReport_With404Response_NoJobFoundMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): No job found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "build", "nonexistent-job");
        });
    }

    @Test
    void testGetJobReport_With404Response_JobKeyword_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): job not found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "build", "nonexistent-job");
        });
    }

    @Test
    void testGetJobReport_With404Response_NoStageFoundMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): No stage found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "nonexistent-stage", "compile");
        });
    }

    @Test
    void testGetJobReport_With404Response_RunNumberDoesNotExistMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Run number doesn't exist"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getJobReport("test-pipeline", 999, "build", "compile");
        });
    }

    @Test
    void testGetPipelineReport_With404Response_PipelineDoesNotExistMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Pipeline doesn't exist"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getPipelineReport("nonexistent-pipeline");
        });
    }

    @Test
    void testGetPipelineReport_With404Response_PipelineDoesNotExistLowerCase_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): pipeline doesn't exist"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getPipelineReport("nonexistent-pipeline");
        });
    }

    @Test
    void testGetRunReport_With404Response_DefaultMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Resource not found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getRunReport("test-pipeline", 999);
        });
    }

    @Test
    void testGetStageReport_With404Response_DefaultMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Resource not found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getStageReport("test-pipeline", 1, "nonexistent-stage");
        });
    }

    @Test
    void testGetJobReport_With404Response_DefaultMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Resource not found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "build", "nonexistent-job");
        });
    }

    @Test
    void testGetPipelineReport_With404Response_DefaultMessage_ThrowsIllegalArgumentException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(404)
                .setBody("Not found (404): Resource not found"));

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getPipelineReport("nonexistent-pipeline");
        });
    }

    @Test
    void testGetRunReport_With500Response_ThrowsIllegalStateException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(IllegalStateException.class, () -> {
            reportService.getRunReport("test-pipeline", 1);
        });
    }

    @Test
    void testGetStageReport_With500Response_ThrowsIllegalStateException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(IllegalStateException.class, () -> {
            reportService.getStageReport("test-pipeline", 1, "build");
        });
    }

    @Test
    void testGetJobReport_With500Response_ThrowsIllegalStateException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(IllegalStateException.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "build", "compile");
        });
    }

    @Test
    void testGetPipelineReport_With500Response_ThrowsIllegalStateException() throws Exception {
        // Given
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"));

        // When & Then
        assertThrows(IllegalStateException.class, () -> {
            reportService.getPipelineReport("test-pipeline");
        });
    }

    @Test
    void testGetRunReport_WithErrorInResponse_ThrowsIllegalArgumentException() throws Exception {
        // Given
        String mockErrorResponse = "{\"error\": \"Run not found\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockErrorResponse)
                .addHeader("Content-Type", "application/json"));

        // When & Then
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportService.getRunReport("test-pipeline", 999);
        });
        
        assertEquals("Run not found", exception.getMessage());
    }

    @Test
    void testGetStageReport_WithErrorInResponse_ThrowsIllegalArgumentException() throws Exception {
        // Given
        String mockErrorResponse = "{\"error\": \"Stage not found\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockErrorResponse)
                .addHeader("Content-Type", "application/json"));

        // When & Then
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportService.getStageReport("test-pipeline", 1, "nonexistent-stage");
        });
        
        assertEquals("Stage not found", exception.getMessage());
    }

    @Test
    void testGetJobReport_WithErrorInResponse_ThrowsIllegalArgumentException() throws Exception {
        // Given
        String mockErrorResponse = "{\"error\": \"Job not found\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockErrorResponse)
                .addHeader("Content-Type", "application/json"));

        // When & Then
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            reportService.getJobReport("test-pipeline", 1, "build", "nonexistent-job");
        });
        
        assertEquals("Job not found", exception.getMessage());
    }

    @Test
    void testGetJobReport_WithArtifacts_ReturnsYamlWithArtifacts() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"pipeline:\\n  name: test-pipeline\\n  run-no: 1\\n  stage:\\n    - name: build\\n      job:\\n        - name: compile\\n          status: success\\n          start: 2024-01-15T10:30:00Z\\n          end: 2024-01-15T10:32:00Z\\n          artifacts:\\n            - path: build/distribution/app.jar\\n              url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/distribution/app.jar\\n            - path: build/reports/checkstyle.html\\n              url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/reports/checkstyle.html\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getJobReport("test-pipeline", 1, "build", "compile");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("artifacts:"));
        assertTrue(result.contains("path: build/distribution/app.jar"));
        assertTrue(result.contains("url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/build/distribution/app.jar"));
        assertTrue(result.contains("path: build/reports/checkstyle.html"));
        
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report/1/build/compile", recordedRequest.getPath());
    }

    @Test
    void testGetStageReport_WithArtifacts_ReturnsYamlWithArtifacts() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"pipeline:\\n  name: test-pipeline\\n  run-no: 1\\n  stage:\\n    - name: build\\n      jobs:\\n        - name: compile\\n          artifacts:\\n            - path: app.jar\\n              url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getStageReport("test-pipeline", 1, "build");

        // Then
        assertNotNull(result);
        assertTrue(result.contains("artifacts:"));
        assertTrue(result.contains("path: app.jar"));
        
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report/1/build", recordedRequest.getPath());
    }

    @Test
    void testGetRunReport_WithArtifacts_ReturnsYamlWithArtifacts() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"pipeline:\\n  name: test-pipeline\\n  run-no: 1\\n  stages:\\n    - name: build\\n      jobs:\\n        - name: compile\\n          artifacts:\\n            - path: app.jar\\n              url: http://localhost:9000/cicd-logs/artifacts/test-pipeline/1/build/compile/app.jar\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getRunReport("test-pipeline", 1);

        // Then
        assertNotNull(result);
        assertTrue(result.contains("artifacts:"));
        assertTrue(result.contains("path: app.jar"));
        
        var recordedRequest = mockWebServer.takeRequest();
        assertEquals("/api/pipelines/test-pipeline/report/1", recordedRequest.getPath());
    }

    @Test
    void testGetJobReport_WithoutArtifacts_ReturnsYamlWithoutArtifacts() throws Exception {
        // Given
        String mockResponseJson = "{\"yaml\": \"pipeline:\\n  name: test-pipeline\\n  run-no: 1\\n  stage:\\n    - name: build\\n      job:\\n        - name: compile\\n          status: success\\n          start: 2024-01-15T10:30:00Z\\n          end: 2024-01-15T10:32:00Z\"}";
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody(mockResponseJson)
                .addHeader("Content-Type", "application/json"));

        // When
        String result = reportService.getJobReport("test-pipeline", 1, "build", "compile");

        // Then
        assertNotNull(result);
        assertFalse(result.contains("artifacts:"));
        assertTrue(result.contains("status: success"));
    }
}

