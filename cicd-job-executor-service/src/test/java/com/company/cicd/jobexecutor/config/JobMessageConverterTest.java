package com.company.cicd.jobexecutor.config;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConversionException;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for JobMessageConverter.
 */
@ExtendWith(MockitoExtension.class)
class JobMessageConverterTest {

    private JobMessageConverter jobMessageConverter;

    @BeforeEach
    void setUp() {
        jobMessageConverter = new JobMessageConverter();
    }

    @Test
    void testToMessage_ShouldThrowUnsupportedOperationException() {
        // Given
        Object object = new Object();
        MessageProperties messageProperties = new MessageProperties();

        // When & Then
        assertThrows(UnsupportedOperationException.class, () -> {
            jobMessageConverter.toMessage(object, messageProperties);
        });
    }

    @Test
    void testFromMessage_ValidJsonMessage_ShouldConvertSuccessfully() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-123");
        messageData.put("jobName", "test-job");
        messageData.put("stage", "build");
        messageData.put("pipelineName", "test-pipeline");
        messageData.put("image", "openjdk:21");
        messageData.put("workingDirectory", "/workspace");
        messageData.put("executionId", "exec-456");
        messageData.put("branch", "main");
        messageData.put("commit", "abc123");
        messageData.put("script", Arrays.asList("echo 'Hello World'", "ls -la"));
        messageData.put("needs", Arrays.asList("job-1", "job-2"));
        messageData.put("volumeMounts", Map.of("/host/path", "/container/path"));

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-123", jobRequest.getJobId());
        assertEquals("test-job", jobRequest.getJobName());
        assertEquals("build", jobRequest.getStage());
        assertEquals("test-pipeline", jobRequest.getPipelineName());
        assertEquals("openjdk:21", jobRequest.getImage());
        assertEquals("/workspace", jobRequest.getWorkingDirectory());
        assertEquals(Arrays.asList("echo 'Hello World'", "ls -la"), jobRequest.getScript());
        assertEquals(Arrays.asList("job-1", "job-2"), jobRequest.getNeeds());
        assertEquals(Map.of("/host/path", "/container/path"), jobRequest.getVolumeMounts());
        
        Map<String, String> environment = jobRequest.getEnvironment();
        assertNotNull(environment);
        assertEquals("exec-456", environment.get("EXECUTION_ID"));
        assertEquals("main", environment.get("GIT_BRANCH"));
        assertEquals("abc123", environment.get("GIT_COMMIT"));
    }

    @Test
    void testFromMessage_MinimalJsonMessage_ShouldConvertSuccessfully() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-456");
        messageData.put("jobName", "minimal-job");
        messageData.put("script", Arrays.asList("echo 'test'"));

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-456", jobRequest.getJobId());
        assertEquals("minimal-job", jobRequest.getJobName());
        assertNull(jobRequest.getStage());
        assertNull(jobRequest.getPipelineName());
        assertNull(jobRequest.getImage());
        assertEquals("/workspace", jobRequest.getWorkingDirectory());
        assertEquals(Arrays.asList("echo 'test'"), jobRequest.getScript());
        assertNotNull(jobRequest.getNeeds());
        assertTrue(jobRequest.getNeeds().isEmpty());
        assertNotNull(jobRequest.getVolumeMounts());
        assertTrue(jobRequest.getVolumeMounts().isEmpty());
        assertNull(jobRequest.getEnvironment());
    }

    @Test
    void testFromMessage_WithNullValues_ShouldHandleGracefully() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-789");
        messageData.put("jobName", "null-job");
        messageData.put("stage", null);
        messageData.put("pipelineName", null);
        messageData.put("image", null);
        messageData.put("script", null);
        messageData.put("needs", null);
        messageData.put("volumeMounts", null);

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-789", jobRequest.getJobId());
        assertEquals("null-job", jobRequest.getJobName());
        assertNull(jobRequest.getStage());
        assertNull(jobRequest.getPipelineName());
        assertNull(jobRequest.getImage());
        assertEquals("/workspace", jobRequest.getWorkingDirectory());
        assertNotNull(jobRequest.getScript());
        assertTrue(jobRequest.getScript().isEmpty());
        assertNotNull(jobRequest.getNeeds());
        assertTrue(jobRequest.getNeeds().isEmpty());
        assertNotNull(jobRequest.getVolumeMounts());
        assertTrue(jobRequest.getVolumeMounts().isEmpty());
        assertNull(jobRequest.getEnvironment());
    }

    @Test
    void testFromMessage_WithEmptyArrays_ShouldHandleGracefully() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-empty");
        messageData.put("jobName", "empty-job");
        messageData.put("script", Arrays.asList());
        messageData.put("needs", Arrays.asList());
        messageData.put("volumeMounts", new HashMap<>());

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-empty", jobRequest.getJobId());
        assertEquals("empty-job", jobRequest.getJobName());
        assertNotNull(jobRequest.getScript());
        assertTrue(jobRequest.getScript().isEmpty());
        assertNotNull(jobRequest.getNeeds());
        assertTrue(jobRequest.getNeeds().isEmpty());
        assertNotNull(jobRequest.getVolumeMounts());
        assertTrue(jobRequest.getVolumeMounts().isEmpty());
    }

    @Test
    void testFromMessage_WithOnlyExecutionId_ShouldSetEnvironmentVariables() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-env");
        messageData.put("jobName", "env-job");
        messageData.put("executionId", "exec-789");
        messageData.put("script", Arrays.asList("echo 'test'"));

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-env", jobRequest.getJobId());
        assertEquals("env-job", jobRequest.getJobName());
        
        Map<String, String> environment = jobRequest.getEnvironment();
        assertNotNull(environment);
        assertEquals("exec-789", environment.get("EXECUTION_ID"));
        assertNull(environment.get("GIT_BRANCH"));
        assertNull(environment.get("GIT_COMMIT"));
    }

    @Test
    void testFromMessage_WithBranchAndCommit_ShouldSetEnvironmentVariables() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-git");
        messageData.put("jobName", "git-job");
        messageData.put("executionId", "exec-git");
        messageData.put("branch", "feature-branch");
        messageData.put("commit", "def456");
        messageData.put("script", Arrays.asList("echo 'test'"));

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-git", jobRequest.getJobId());
        assertEquals("git-job", jobRequest.getJobName());
        
        Map<String, String> environment = jobRequest.getEnvironment();
        assertNotNull(environment);
        assertEquals("exec-git", environment.get("EXECUTION_ID"));
        assertEquals("feature-branch", environment.get("GIT_BRANCH"));
        assertEquals("def456", environment.get("GIT_COMMIT"));
    }

    @Test
    void testFromMessage_EmptyMessageBody_ShouldThrowException() {
        // Given
        Message message = new Message(new byte[0], new MessageProperties());

        // When & Then
        assertThrows(MessageConversionException.class, () -> {
            jobMessageConverter.fromMessage(message);
        });
    }

    @Test
    void testFromMessage_NullMessageBody_ShouldThrowException() {
        // Given & When & Then
        // The Message constructor itself throws IllegalArgumentException when body is null
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            new Message(null, new MessageProperties());
        });
        
        // Verify the exception message
        assertTrue(exception.getMessage().contains("'body' cannot be null"));
    }

    @Test
    void testFromMessage_InvalidJson_ShouldThrowException() {
        // Given
        String invalidJson = "{ invalid json }";
        Message message = new Message(invalidJson.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When & Then
        assertThrows(MessageConversionException.class, () -> {
            jobMessageConverter.fromMessage(message);
        });
    }

    @Test
    void testFromMessage_NonJsonMessage_ShouldThrowException() {
        // Given
        String nonJsonMessage = "This is not JSON";
        Message message = new Message(nonJsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When & Then
        assertThrows(MessageConversionException.class, () -> {
            jobMessageConverter.fromMessage(message);
        });
    }

    @Test
    void testFromMessage_WithComplexScript_ShouldConvertSuccessfully() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-complex");
        messageData.put("jobName", "complex-job");
        messageData.put("script", Arrays.asList(
            "echo 'Starting build'",
            "mvn clean compile",
            "mvn test",
            "mvn package",
            "echo 'Build completed'"
        ));

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-complex", jobRequest.getJobId());
        assertEquals("complex-job", jobRequest.getJobName());
        
        List<String> script = jobRequest.getScript();
        assertNotNull(script);
        assertEquals(5, script.size());
        assertEquals("echo 'Starting build'", script.get(0));
        assertEquals("mvn clean compile", script.get(1));
        assertEquals("mvn test", script.get(2));
        assertEquals("mvn package", script.get(3));
        assertEquals("echo 'Build completed'", script.get(4));
    }

    @Test
    void testFromMessage_WithComplexVolumeMounts_ShouldConvertSuccessfully() throws Exception {
        // Given
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-volumes");
        messageData.put("jobName", "volume-job");
        messageData.put("script", Arrays.asList("echo 'test'"));
        
        Map<String, String> volumeMounts = new HashMap<>();
        volumeMounts.put("/host/source", "/container/source");
        volumeMounts.put("/host/config", "/container/config");
        volumeMounts.put("/host/cache", "/container/cache");
        messageData.put("volumeMounts", volumeMounts);

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-volumes", jobRequest.getJobId());
        assertEquals("volume-job", jobRequest.getJobName());
        
        Map<String, String> volumes = jobRequest.getVolumeMounts();
        assertNotNull(volumes);
        assertEquals(3, volumes.size());
        assertEquals("/container/source", volumes.get("/host/source"));
        assertEquals("/container/config", volumes.get("/host/config"));
        assertEquals("/container/cache", volumes.get("/host/cache"));
    }

    @Test
    void testFromMessage_WithNestedJobObject_ShouldConvertSuccessfully() throws Exception {
        // Given - Test nested "job" object format (backward compatibility)
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-nested");
        messageData.put("executionId", "exec-nested");
        messageData.put("pipelineName", "test-pipeline");
        messageData.put("stage", "build");
        messageData.put("branch", "main");
        messageData.put("commit", "xyz789");
        
        // Nested job object
        Map<String, Object> jobObj = new HashMap<>();
        jobObj.put("name", "nested-job-name");
        jobObj.put("image", "maven:3.9-eclipse-temurin-17");
        jobObj.put("script", Arrays.asList("mvn clean", "mvn test"));
        jobObj.put("needs", Arrays.asList("job-1", "job-2"));
        messageData.put("job", jobObj);

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-nested", jobRequest.getJobId());
        assertEquals("nested-job-name", jobRequest.getJobName());
        assertEquals("build", jobRequest.getStage());
        assertEquals("test-pipeline", jobRequest.getPipelineName());
        assertEquals("maven:3.9-eclipse-temurin-17", jobRequest.getImage());
        assertEquals(Arrays.asList("mvn clean", "mvn test"), jobRequest.getScript());
        assertEquals(Arrays.asList("job-1", "job-2"), jobRequest.getNeeds());
        
        Map<String, String> environment = jobRequest.getEnvironment();
        assertNotNull(environment);
        assertEquals("exec-nested", environment.get("EXECUTION_ID"));
        assertEquals("main", environment.get("GIT_BRANCH"));
        assertEquals("xyz789", environment.get("GIT_COMMIT"));
    }

    @Test
    void testFromMessage_WithNestedJobObject_StringScript_ShouldConvertSuccessfully() throws Exception {
        // Given - Test nested format with string script (not array)
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("jobId", "job-nested-string");
        
        Map<String, Object> jobObj = new HashMap<>();
        jobObj.put("name", "string-script-job");
        jobObj.put("image", "ubuntu:20.04");
        jobObj.put("script", "echo 'single command'"); // String, not array
        jobObj.put("needs", null); // null needs
        messageData.put("job", jobObj);

        String jsonMessage = new ObjectMapper().writeValueAsString(messageData);
        Message message = new Message(jsonMessage.getBytes(StandardCharsets.UTF_8), new MessageProperties());

        // When
        Object result = jobMessageConverter.fromMessage(message);

        // Then
        assertNotNull(result);
        assertTrue(result instanceof JobExecutionRequest);
        
        JobExecutionRequest jobRequest = (JobExecutionRequest) result;
        assertEquals("job-nested-string", jobRequest.getJobId());
        assertEquals("string-script-job", jobRequest.getJobName());
        assertEquals("ubuntu:20.04", jobRequest.getImage());
        assertEquals(Arrays.asList("echo 'single command'"), jobRequest.getScript());
        assertNotNull(jobRequest.getNeeds());
        assertTrue(jobRequest.getNeeds().isEmpty());
    }
}
