package com.company.cicd.cli.dto;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for JobExecutionRequest DTO.
 */
class JobExecutionRequestTest {

    @Test
    void testDefaultConstructor() {
        // Test default constructor
        JobExecutionRequest request = new JobExecutionRequest();
        
        assertNull(request.getJobName());
        assertNull(request.getStage());
        assertNull(request.getImage());
        assertNull(request.getScript());
        assertNull(request.getNeeds());
    }

    @Test
    void testParameterizedConstructor() {
        // Arrange
        String jobName = "build-job";
        String stage = "build";
        String image = "maven:3.8-jdk-11";
        List<String> script = Arrays.asList("mvn clean", "mvn compile");
        List<String> needs = Arrays.asList("setup-job");

        // Act
        JobExecutionRequest request = new JobExecutionRequest(jobName, stage, image, script, needs);

        // Assert
        assertEquals(jobName, request.getJobName());
        assertEquals(stage, request.getStage());
        assertEquals(image, request.getImage());
        assertEquals(script, request.getScript());
        assertEquals(needs, request.getNeeds());
    }

    @Test
    void testConstructorWithNullLists() {
        // Act
        JobExecutionRequest request = new JobExecutionRequest("job1", "stage1", "image1", null, null);

        // Assert
        assertEquals("job1", request.getJobName());
        assertNull(request.getScript());
        assertNull(request.getNeeds());
    }

    @Test
    void testSettersAndGetters() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest();

        // Act
        request.setJobName("test-job");
        request.setStage("test");
        request.setImage("alpine:latest");
        request.setScript(Arrays.asList("echo 'test'"));
        request.setNeeds(Arrays.asList("dep-job"));

        // Assert
        assertEquals("test-job", request.getJobName());
        assertEquals("test", request.getStage());
        assertEquals("alpine:latest", request.getImage());
        assertEquals(Arrays.asList("echo 'test'"), request.getScript());
        assertEquals(Arrays.asList("dep-job"), request.getNeeds());
    }

    @Test
    void testSetScriptWithNull() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest();

        // Act
        request.setScript(null);

        // Assert
        assertNull(request.getScript());
    }

    @Test
    void testSetNeedsWithNull() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest();

        // Act
        request.setNeeds(null);

        // Assert
        assertNull(request.getNeeds());
    }

    @Test
    void testEquals_SameObject() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest("job1", "stage1", "image1", 
                Arrays.asList("script1"), Arrays.asList("dep1"));

        // Assert
        assertEquals(request, request);
    }

    @Test
    void testEquals_EqualObjects() {
        // Arrange
        List<String> script = Arrays.asList("mvn test");
        List<String> needs = Arrays.asList("build");
        
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "test", "maven:3.8", script, needs);
        JobExecutionRequest request2 = new JobExecutionRequest("job1", "test", "maven:3.8", script, needs);

        // Assert
        assertEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentJobName() {
        // Arrange
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "stage1", "image1", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("job2", "stage1", "image1", null, null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentStage() {
        // Arrange
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "stage1", "image1", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("job1", "stage2", "image1", null, null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentImage() {
        // Arrange
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "stage1", "image1", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("job1", "stage1", "image2", null, null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentScript() {
        // Arrange
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "stage1", "image1", 
                Arrays.asList("script1"), null);
        JobExecutionRequest request2 = new JobExecutionRequest("job1", "stage1", "image1", 
                Arrays.asList("script2"), null);

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_DifferentNeeds() {
        // Arrange
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "stage1", "image1", 
                null, Arrays.asList("dep1"));
        JobExecutionRequest request2 = new JobExecutionRequest("job1", "stage1", "image1", 
                null, Arrays.asList("dep2"));

        // Assert
        assertNotEquals(request1, request2);
    }

    @Test
    void testEquals_Null() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest("job1", "stage1", "image1", null, null);

        // Assert
        assertNotEquals(null, request);
    }

    @Test
    void testEquals_DifferentClass() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest("job1", "stage1", "image1", null, null);
        String differentObject = "not a job request";

        // Assert
        assertNotEquals(request, differentObject);
    }

    @Test
    void testHashCode_EqualObjects() {
        // Arrange
        List<String> script = Arrays.asList("mvn test");
        List<String> needs = Arrays.asList("build");
        
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "test", "maven:3.8", script, needs);
        JobExecutionRequest request2 = new JobExecutionRequest("job1", "test", "maven:3.8", script, needs);

        // Assert
        assertEquals(request1.hashCode(), request2.hashCode());
    }

    @Test
    void testHashCode_DifferentObjects() {
        // Arrange
        JobExecutionRequest request1 = new JobExecutionRequest("job1", "stage1", "image1", null, null);
        JobExecutionRequest request2 = new JobExecutionRequest("job2", "stage2", "image2", null, null);

        // Assert
        assertNotEquals(request1.hashCode(), request2.hashCode());
    }

    @Test
    void testToString_WithAllFields() {
        // Arrange
        List<String> script = Arrays.asList("mvn clean", "mvn test");
        List<String> needs = Arrays.asList("setup");
        JobExecutionRequest request = new JobExecutionRequest("build-job", "build", "maven:3.8", script, needs);

        // Act
        String result = request.toString();

        // Assert
        assertTrue(result.contains("jobName='build-job'"));
        assertTrue(result.contains("stage='build'"));
        assertTrue(result.contains("image='maven:3.8'"));
        assertTrue(result.contains("script="));
        assertTrue(result.contains("needs="));
    }

    @Test
    void testToString_WithNullFields() {
        // Arrange
        JobExecutionRequest request = new JobExecutionRequest();

        // Act
        String result = request.toString();

        // Assert
        assertTrue(result.contains("JobExecutionRequest{"));
        assertTrue(result.contains("jobName="));
        assertTrue(result.contains("stage="));
        assertTrue(result.contains("image="));
    }

    @Test
    void testScriptListIsDefensiveCopy() {
        // Arrange
        List<String> originalScript = Arrays.asList("cmd1", "cmd2");
        JobExecutionRequest request = new JobExecutionRequest("job1", "stage1", "image1", originalScript, null);

        // Act
        List<String> retrievedScript = request.getScript();
        retrievedScript.add("cmd3");

        // Assert - original should not be modified
        assertEquals(2, request.getScript().size());
    }

    @Test
    void testNeedsListIsDefensiveCopy() {
        // Arrange
        List<String> originalNeeds = Arrays.asList("dep1", "dep2");
        JobExecutionRequest request = new JobExecutionRequest("job1", "stage1", "image1", null, originalNeeds);

        // Act
        List<String> retrievedNeeds = request.getNeeds();
        retrievedNeeds.add("dep3");

        // Assert - original should not be modified
        assertEquals(2, request.getNeeds().size());
    }
}

