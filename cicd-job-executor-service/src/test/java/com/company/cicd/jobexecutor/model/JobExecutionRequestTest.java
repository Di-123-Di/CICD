package com.company.cicd.jobexecutor.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for JobExecutionRequest model.
 * Focuses on defensive copying and null handling in getters/setters.
 */
class JobExecutionRequestTest {

    @Test
    void constructor_WithNullScript_HandlesGracefully() {
        // When
        JobExecutionRequest request = new JobExecutionRequest("id", "name", null);
        
        // Then
        assertThat(request.getJobId()).isEqualTo("id");
        assertThat(request.getJobName()).isEqualTo("name");
        assertThat(request.getScript()).isNull();
    }

    @Test
    void constructor_WithScript_CreatesDefensiveCopy() {
        // Given
        List<String> originalScript = new ArrayList<>(List.of("echo", "test"));
        
        // When
        JobExecutionRequest request = new JobExecutionRequest("id", "name", originalScript);
        originalScript.add("modified"); // Modify original list
        
        // Then - Request's script should not be affected
        assertThat(request.getScript()).hasSize(2);
        assertThat(request.getScript()).doesNotContain("modified");
    }

    @Test
    void getScript_WithNullScript_ReturnsNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setScript(null);
        
        // When
        List<String> result = request.getScript();
        
        // Then
        assertThat(result).isNull();
    }

    @Test
    void getScript_WithNonNullScript_ReturnsDefensiveCopy() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        List<String> originalScript = new ArrayList<>(List.of("echo", "hello"));
        request.setScript(originalScript);
        
        // When
        List<String> result = request.getScript();
        result.add("new"); // Modify the returned list
        
        // Then - Internal state should not be affected
        assertThat(request.getScript()).hasSize(2);
        assertThat(request.getScript()).doesNotContain("new");
    }

    @Test
    void setScript_WithNullScript_AcceptsNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        
        // When
        request.setScript(null);
        
        // Then
        assertThat(request.getScript()).isNull();
    }

    @Test
    void setScript_WithNonNullScript_CreatesDefensiveCopy() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        List<String> originalScript = new ArrayList<>(List.of("echo", "test"));
        
        // When
        request.setScript(originalScript);
        originalScript.add("modified"); // Modify original list
        
        // Then - Request's script should not be affected
        assertThat(request.getScript()).hasSize(2);
        assertThat(request.getScript()).doesNotContain("modified");
    }

    @Test
    void getEnvironment_WithNullEnvironment_ReturnsNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        request.setEnvironment(null);
        
        // When
        Map<String, String> result = request.getEnvironment();
        
        // Then
        assertThat(result).isNull();
    }

    @Test
    void getEnvironment_WithNonNullEnvironment_ReturnsDefensiveCopy() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        Map<String, String> env = new HashMap<>();
        env.put("KEY1", "value1");
        request.setEnvironment(env);
        
        // When
        Map<String, String> result = request.getEnvironment();
        
        // Then
        assertThat(result).isNotNull();
        assertThat(result).hasSize(1);
        
        // Verify it's a defensive copy - modifying result shouldn't affect internal state
        result.put("KEY2", "value2");
        assertThat(request.getEnvironment()).hasSize(1); // Original size unchanged
    }

    @Test
    void setEnvironment_WithNullEnvironment_AcceptsNull() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        
        // When
        request.setEnvironment(null);
        
        // Then
        assertThat(request.getEnvironment()).isNull();
    }

    @Test
    void setEnvironment_WithNonNullEnvironment_CreatesDefensiveCopy() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        Map<String, String> originalEnv = new HashMap<>();
        originalEnv.put("KEY1", "value1");
        
        // When
        request.setEnvironment(originalEnv);
        originalEnv.put("KEY2", "value2"); // Modify original map
        
        // Then - Request's environment should not be affected
        assertThat(request.getEnvironment()).hasSize(1);
        assertThat(request.getEnvironment()).doesNotContainKey("KEY2");
    }

    @Test
    void allGettersAndSetters_WorkCorrectly() {
        // Given
        JobExecutionRequest request = new JobExecutionRequest();
        
        // When
        request.setJobId("job-123");
        request.setJobName("Test Job");
        request.setWorkingDirectory("/tmp");
        request.setTimeoutSeconds(300);
        request.setImage("ubuntu:20.04");
        
        // Then
        assertThat(request.getJobId()).isEqualTo("job-123");
        assertThat(request.getJobName()).isEqualTo("Test Job");
        assertThat(request.getWorkingDirectory()).isEqualTo("/tmp");
        assertThat(request.getTimeoutSeconds()).isEqualTo(300);
        assertThat(request.getImage()).isEqualTo("ubuntu:20.04");
    }

    @Test
    void defaultConstructor_InitializesWithDefaultImage() {
        // When
        JobExecutionRequest request = new JobExecutionRequest();
        
        // Then
        assertThat(request.getImage()).isEqualTo("openjdk:21-jdk-slim");
    }

    @Test
    void parameterizedConstructor_SetsFieldsCorrectly() {
        // Given
        List<String> script = List.of("echo", "test");
        
        // When
        JobExecutionRequest request = new JobExecutionRequest("job-123", "Test Job", script);
        
        // Then
        assertThat(request.getJobId()).isEqualTo("job-123");
        assertThat(request.getJobName()).isEqualTo("Test Job");
        assertThat(request.getScript()).hasSize(2);
        assertThat(request.getImage()).isEqualTo("openjdk:21-jdk-slim"); // Default value
    }
}
