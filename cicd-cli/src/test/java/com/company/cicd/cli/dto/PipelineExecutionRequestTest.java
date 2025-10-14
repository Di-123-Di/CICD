package com.company.cicd.cli.dto;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PipelineExecutionRequest DTO.
 */
class PipelineExecutionRequestTest {

    @Test
    void testDefaultConstructor() {
        // Test default constructor
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        
        assertNull(request.getPipelineName());
        assertNull(request.getPipelineDescription());
        assertNull(request.getJobs());
        assertNull(request.getWorkingDirectory());
    }

    @Test
    void testThreeParameterConstructor() {
        // Arrange
        String name = "test-pipeline";
        String description = "Test pipeline description";
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven:3.8", Arrays.asList("mvn test"), null)
        );

        // Act
        PipelineExecutionRequest request = new PipelineExecutionRequest(name, description, jobs);

        // Assert
        assertEquals(name, request.getPipelineName());
        assertEquals(description, request.getPipelineDescription());
        assertEquals(jobs, request.getJobs());
        assertNull(request.getWorkingDirectory());
    }

    @Test
    void testFourParameterConstructor() {
        // Arrange
        String name = "test-pipeline";
        String description = "Test pipeline description";
        String workingDir = "/home/user/project";
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven:3.8", Arrays.asList("mvn test"), null)
        );

        // Act
        PipelineExecutionRequest request = new PipelineExecutionRequest(name, description, jobs, workingDir);

        // Assert
        assertEquals(name, request.getPipelineName());
        assertEquals(description, request.getPipelineDescription());
        assertEquals(jobs, request.getJobs());
        assertEquals(workingDir, request.getWorkingDirectory());
    }

    @Test
    void testConstructorWithNullJobs() {
        // Act
        PipelineExecutionRequest request = new PipelineExecutionRequest("pipeline1", "desc1", null);

        // Assert
        assertEquals("pipeline1", request.getPipelineName());
        assertEquals("desc1", request.getPipelineDescription());
        assertNull(request.getJobs());
    }

    @Test
    void testSettersAndGetters() {
        // Arrange
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("build", "build", "alpine", Arrays.asList("echo test"), null)
        );

        // Act
        request.setPipelineName("my-pipeline");
        request.setPipelineDescription("My description");
        request.setJobs(jobs);
        request.setWorkingDirectory("/workspace");

        // Assert
        assertEquals("my-pipeline", request.getPipelineName());
        assertEquals("My description", request.getPipelineDescription());
        assertEquals(jobs, request.getJobs());
        assertEquals("/workspace", request.getWorkingDirectory());
    }

    @Test
    void testSetJobsWithNull() {
        // Arrange
        PipelineExecutionRequest request = new PipelineExecutionRequest();

        // Act
        request.setJobs(null);

        // Assert
        assertNull(request.getJobs());
    }

    @Test
    void testEquals_SameObject() {
        // Arrange
        PipelineExecutionRequest request = new PipelineExecutionRequest("p1", "desc", null, "/dir");

        // Assert
        assertEquals(request, request);
    }

    @Test
    void testEquals_EqualObjects() {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven", Arrays.asList("test"), null)
        );
        
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline", "desc", jobs, "/dir");
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline", "desc", jobs, "/dir");

        // Assert
        assertEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentName() {
        // Arrange
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline1", "desc", null, null);
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline2", "desc", null, null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentDescription() {
        // Arrange
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline", "desc1", null, null);
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline", "desc2", null, null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentJobs() {
        // Arrange
        List<JobExecutionRequest> jobs1 = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven", null, null)
        );
        List<JobExecutionRequest> jobs2 = Arrays.asList(
            new JobExecutionRequest("job2", "test", "alpine", null, null)
        );
        
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline", "desc", jobs1, null);
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline", "desc", jobs2, null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentWorkingDirectory() {
        // Arrange
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline", "desc", null, "/dir1");
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline", "desc", null, "/dir2");

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_Null() {
        // Arrange
        PipelineExecutionRequest request = new PipelineExecutionRequest("pipeline", "desc", null, null);

        // Assert
        assertNotEquals(null, request);
    }

    @Test
    void testEquals_DifferentClass() {
        // Arrange
        PipelineExecutionRequest request = new PipelineExecutionRequest("pipeline", "desc", null, null);
        String differentObject = "not a pipeline request";

        // Assert
        assertNotEquals(request, differentObject);
    }

    @Test
    void testHashCode_EqualObjects() {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("job1", "build", "maven", null, null)
        );
        
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline", "desc", jobs, "/dir");
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline", "desc", jobs, "/dir");

        // Assert
        assertEquals(request1.hashCode(), request2.hashCode());
    }

    @Test
    void testHashCode_DifferentObjects() {
        // Arrange
        PipelineExecutionRequest request1 = new PipelineExecutionRequest("pipeline1", "desc1", null, "/dir1");
        PipelineExecutionRequest request2 = new PipelineExecutionRequest("pipeline2", "desc2", null, "/dir2");

        // Assert
        assertNotEquals(request1.hashCode(), request2.hashCode());
    }

    @Test
    void testToString_WithAllFields() {
        // Arrange
        List<JobExecutionRequest> jobs = Arrays.asList(
            new JobExecutionRequest("build-job", "build", "maven:3.8", Arrays.asList("mvn test"), null)
        );
        PipelineExecutionRequest request = new PipelineExecutionRequest("my-pipeline", "Test pipeline", jobs, "/workspace");

        // Act
        String result = request.toString();

        // Assert
        assertTrue(result.contains("pipelineName='my-pipeline'"));
        assertTrue(result.contains("pipelineDescription='Test pipeline'"));
        assertTrue(result.contains("jobs="));
        assertTrue(result.contains("workingDirectory='/workspace'"));
    }

    @Test
    void testToString_WithNullFields() {
        // Arrange
        PipelineExecutionRequest request = new PipelineExecutionRequest();

        // Act
        String result = request.toString();

        // Assert
        assertTrue(result.contains("PipelineExecutionRequest{"));
        assertTrue(result.contains("pipelineName="));
        assertTrue(result.contains("pipelineDescription="));
    }

    @Test
    void testJobsListIsDefensiveCopy() {
        // Arrange
        JobExecutionRequest job1 = new JobExecutionRequest("job1", "build", "maven", null, null);
        JobExecutionRequest job2 = new JobExecutionRequest("job2", "test", "alpine", null, null);
        List<JobExecutionRequest> originalJobs = Arrays.asList(job1, job2);
        
        PipelineExecutionRequest request = new PipelineExecutionRequest("pipeline", "desc", originalJobs, null);

        // Act
        List<JobExecutionRequest> retrievedJobs = request.getJobs();
        JobExecutionRequest job3 = new JobExecutionRequest("job3", "deploy", "ubuntu", null, null);
        retrievedJobs.add(job3);

        // Assert - original should not be modified
        assertEquals(2, request.getJobs().size());
    }
}

