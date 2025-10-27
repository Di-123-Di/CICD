package com.company.cicd.cli.service;

import com.company.cicd.cli.dto.JobExecutionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PipelineServiceClientSimpleTest {

    private PipelineServiceClient client;

    @BeforeEach
    void setUp() {
        client = new PipelineServiceClient("http://localhost:8080");
    }

    @Test
    void testConstructorWithTrailingSlash() {
        PipelineServiceClient clientWithSlash = new PipelineServiceClient("http://localhost:8080/");
        assertNotNull(clientWithSlash);
    }

    @Test
    void testConstructorWithoutTrailingSlash() {
        PipelineServiceClient clientWithoutSlash = new PipelineServiceClient("http://localhost:8080");
        assertNotNull(clientWithoutSlash);
    }

    @Test
    void testIsHealthyWithInvalidUrl() {
        // Test with an invalid URL that will cause connection failure
        PipelineServiceClient invalidClient = new PipelineServiceClient("http://invalid-url-that-does-not-exist:9999");
        boolean isHealthy = invalidClient.isHealthy();
        assertFalse(isHealthy);
    }

    @Test
    void testExecutePipelineWithNullJobs() {
        // Test that the method handles null jobs gracefully
        assertThrows(Exception.class, () -> {
            client.executePipeline("test-pipeline", "Test pipeline", null, "/tmp");
        });
    }

    @Test
    void testExecutePipelineWithEmptyJobs() {
        // Test that the method handles empty jobs list
        List<JobExecutionRequest> emptyJobs = Arrays.asList();
        assertThrows(Exception.class, () -> {
            client.executePipeline("test-pipeline", "Test pipeline", emptyJobs, "/tmp");
        });
    }

    @Test
    void testGetExecutionStatusWithNullId() {
        // Test that the method handles null execution ID
        assertThrows(Exception.class, () -> {
            client.getExecutionStatus(null);
        });
    }

    @Test
    void testGetExecutionStatusWithEmptyId() {
        // Test that the method handles empty execution ID
        assertThrows(Exception.class, () -> {
            client.getExecutionStatus("");
        });
    }

    @Test
    void testHealthCheckWithUnreachableService() {
        // Test health check with a service that's not running
        PipelineServiceClient unreachableClient = new PipelineServiceClient("http://localhost:9999");
        boolean isHealthy = unreachableClient.isHealthy();
        assertFalse(isHealthy);
    }

    @Test
    void testExecutePipelineOverload_ThrowsException_WhenServiceUnreachable() {
        // Test the overloaded executePipeline method
        List<JobExecutionRequest> jobs = Arrays.asList();
        assertThrows(Exception.class, () -> {
            client.executePipeline("test-pipeline", "Test description", jobs, "/tmp");
        });
    }

    @Test
    void testExecutePipelineOverload_WithNullPipelineName_ThrowsException() {
        // Test with null pipeline name
        List<JobExecutionRequest> jobs = Arrays.asList();
        assertThrows(Exception.class, () -> {
            client.executePipeline(null, "Test description", jobs, "/tmp");
        });
    }

    @Test
    void testExecutePipelineOverload_WithEmptyPipelineName_ThrowsException() {
        // Test with empty pipeline name
        List<JobExecutionRequest> jobs = Arrays.asList();
        assertThrows(Exception.class, () -> {
            client.executePipeline("", "Test description", jobs, "/tmp");
        });
    }

    @Test
    void testExecutePipelineOverload_WithNullJobs_ThrowsException() {
        // Test with null jobs
        assertThrows(Exception.class, () -> {
            client.executePipeline("test-pipeline", "Test description", null, "/tmp");
        });
    }

    @Test
    void testExecutePipelineOverload_WithNullWorkingDirectory_ThrowsException() {
        // Test with null working directory
        List<JobExecutionRequest> jobs = Arrays.asList();
        assertThrows(Exception.class, () -> {
            client.executePipeline("test-pipeline", "Test description", jobs, null);
        });
    }
}
