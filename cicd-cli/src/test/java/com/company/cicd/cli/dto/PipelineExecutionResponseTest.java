package com.company.cicd.cli.dto;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PipelineExecutionResponse DTO.
 */
class PipelineExecutionResponseTest {

    @Test
    void testDefaultConstructor() {
        // Act
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Assert
        assertNull(response.getExecutionId());
        assertNull(response.getStatus());
        assertNull(response.getMessage());
        assertNull(response.getPipelineName());
        assertNull(response.getTotalJobs());
        assertEquals(0, response.getCompletedJobs());
        assertEquals(0, response.getFailedJobs());
        assertNull(response.getOrderedJobs());
        assertNull(response.getRunNumber());
    }

    @Test
    void testSettersAndGetters() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven", Arrays.asList("test"), null)
        );

        // Act
        response.setExecutionId("exec-123");
        response.setStatus("SUCCESS");
        response.setMessage("Pipeline completed");
        response.setPipelineName("test-pipeline");
        response.setTotalJobs(5);
        response.setCompletedJobs(5);
        response.setFailedJobs(0);
        response.setOrderedJobs(jobs);
        response.setRunNumber(1);

        // Assert
        assertEquals("exec-123", response.getExecutionId());
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("Pipeline completed", response.getMessage());
        assertEquals("test-pipeline", response.getPipelineName());
        assertEquals(5, response.getTotalJobs());
        assertEquals(5, response.getCompletedJobs());
        assertEquals(0, response.getFailedJobs());
        assertEquals(1, response.getRunNumber());
        assertEquals(jobs, response.getOrderedJobs());
    }

    @Test
    void testSetOrderedJobsWithNull() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Act
        response.setOrderedJobs(null);

        // Assert
        assertNull(response.getOrderedJobs());
    }

    @Test
    void testEquals_SameObject() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setExecutionId("exec-1");

        // Assert
        assertEquals(response, response);
    }

    @Test
    void testEquals_EqualObjects() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setExecutionId("exec-123");
        response1.setStatus("SUCCESS");
        response1.setPipelineName("pipeline");
        response1.setTotalJobs(3);
        response1.setCompletedJobs(3);
        response1.setFailedJobs(0);
        response1.setRunNumber(1);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setExecutionId("exec-123");
        response2.setStatus("SUCCESS");
        response2.setPipelineName("pipeline");
        response2.setTotalJobs(3);
        response2.setCompletedJobs(3);
        response2.setFailedJobs(0);
        response2.setRunNumber(1);

        // Assert
        assertEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentExecutionId() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setExecutionId("exec-1");

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setExecutionId("exec-2");

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentStatus() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setStatus("SUCCESS");

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setStatus("FAILED");

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentMessage() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setMessage("msg1");

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setMessage("msg2");

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentPipelineName() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setPipelineName("pipeline1");

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setPipelineName("pipeline2");

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentTotalJobs() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setTotalJobs(5);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setTotalJobs(3);

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentCompletedJobs() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setCompletedJobs(5);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setCompletedJobs(3);

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentFailedJobs() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setFailedJobs(0);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setFailedJobs(1);

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_DifferentOrderedJobs() {
        // Arrange
        List<JobExecutionRequest> jobs1 = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven", null, null)
        );
        List<JobExecutionRequest> jobs2 = Arrays.asList(
            new JobExecutionRequest("job2", "test", "alpine", null, null)
        );

        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setOrderedJobs(jobs1);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setOrderedJobs(jobs2);

        // Assert
        assertNotEquals(response1, response2);
    }

    @Test
    void testEquals_Null() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Assert
        assertNotEquals(null, response);
    }

    @Test
    void testEquals_DifferentClass() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        String differentObject = "not a response";

        // Assert
        assertNotEquals(response, differentObject);
    }

    @Test
    void testHashCode_EqualObjects() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setExecutionId("exec-123");
        response1.setStatus("SUCCESS");
        response1.setPipelineName("pipeline");

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setExecutionId("exec-123");
        response2.setStatus("SUCCESS");
        response2.setPipelineName("pipeline");

        // Assert
        assertEquals(response1.hashCode(), response2.hashCode());
    }

    @Test
    void testHashCode_DifferentObjects() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setExecutionId("exec-1");

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setExecutionId("exec-2");

        // Assert
        assertNotEquals(response1.hashCode(), response2.hashCode());
    }

    @Test
    void testToString_WithAllFields() {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven", null, null)
        );
        
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setExecutionId("exec-123");
        response.setStatus("SUCCESS");
        response.setMessage("Completed successfully");
        response.setPipelineName("test-pipeline");
        response.setTotalJobs(5);
        response.setCompletedJobs(5);
        response.setFailedJobs(0);
        response.setOrderedJobs(jobs);
        response.setRunNumber(1);

        // Act
        String result = response.toString();

        // Assert
        assertTrue(result.contains("executionId='exec-123'"));
        assertTrue(result.contains("status='SUCCESS'"));
        assertTrue(result.contains("message='Completed successfully'"));
        assertTrue(result.contains("pipelineName='test-pipeline'"));
        assertTrue(result.contains("totalJobs=5"));
        assertTrue(result.contains("completedJobs=5"));
        assertTrue(result.contains("failedJobs=0"));
        assertTrue(result.contains("runNumber=1"));
        assertTrue(result.contains("orderedJobs="));
    }

    @Test
    void testToString_WithNullFields() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Act
        String result = response.toString();

        // Assert
        assertTrue(result.contains("PipelineExecutionResponse{"));
        assertTrue(result.contains("executionId="));
        assertTrue(result.contains("status="));
    }

    @Test
    void testOrderedJobsListIsDefensiveCopy() {
        // Arrange
        JobExecutionRequest job1 = new JobExecutionRequest("job1", "build", "maven", null, null);
        JobExecutionRequest job2 = new JobExecutionRequest("job2", "test", "alpine", null, null);
        List<JobExecutionRequest> originalJobs = Arrays.asList(job1, job2);
        
        PipelineExecutionResponse response = new PipelineExecutionResponse();
        response.setOrderedJobs(originalJobs);

        // Act
        List<JobExecutionRequest> retrievedJobs = response.getOrderedJobs();
        JobExecutionRequest job3 = new JobExecutionRequest("job3", "deploy", "ubuntu", null, null);
        retrievedJobs.add(job3);

        // Assert - original should not be modified
        assertEquals(2, response.getOrderedJobs().size());
    }

    @Test
    void testDefaultJobCounters() {
        // Act
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Assert - verify default values for counters
        assertEquals(0, response.getCompletedJobs());
        assertEquals(0, response.getFailedJobs());
    }

    @Test
    void testGetOrderedJobs_ReturnsNull_WhenNotSet() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Assert
        assertNull(response.getOrderedJobs());
    }

    @Test
    void testRunNumber_GetterAndSetter() {
        // Arrange
        PipelineExecutionResponse response = new PipelineExecutionResponse();

        // Act
        response.setRunNumber(5);

        // Assert
        assertEquals(5, response.getRunNumber());
    }

    @Test
    void testEquals_WithDifferentRunNumber() {
        // Arrange
        PipelineExecutionResponse response1 = new PipelineExecutionResponse();
        response1.setExecutionId("exec-1");
        response1.setRunNumber(1);

        PipelineExecutionResponse response2 = new PipelineExecutionResponse();
        response2.setExecutionId("exec-1");
        response2.setRunNumber(2);

        // Assert
        assertNotEquals(response1, response2);
    }
}

