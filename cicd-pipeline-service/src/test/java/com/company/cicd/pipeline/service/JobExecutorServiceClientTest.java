package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.common.dto.response.JobExecutionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobExecutorServiceClientTest {

    @Mock
    private RestTemplate restTemplate;

    private JobExecutorServiceClient jobExecutorServiceClient;

    @BeforeEach
    void setUp() {
        jobExecutorServiceClient = new JobExecutorServiceClient("http://localhost:8082/job-executor");
        // Use reflection to inject the mocked RestTemplate
        try {
            java.lang.reflect.Field field = JobExecutorServiceClient.class.getDeclaredField("restTemplate");
            field.setAccessible(true);
            field.set(jobExecutorServiceClient, restTemplate);
        } catch (Exception e) {
            throw new RuntimeException("Failed to inject mock RestTemplate", e);
        }
    }

    @Test
    void testSubmitJob_Success() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithGeneratedJobId() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId("generated-job-123");
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory);

        // Then
        assertNotNull(result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullWorkingDirectory() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, null, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithEmptyWorkingDirectory() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, "", jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullJobEnvironment() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        job.setEnvironment(null);
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullJobWorkingDirectory() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        job.setWorkingDirectory(null);
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullJobImage() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        job.setImage(null);
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullJobScript() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        job.setScript(null);
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullJobName() throws IOException {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        job.setJobName(null);
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_UnsuccessfulResponse() {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(HttpStatus.BAD_REQUEST);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When & Then
        assertThrows(IOException.class, () -> {
            jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);
        });
    }

    @Test
    void testSubmitJob_NullResponseBody() {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(null, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When & Then
        assertThrows(IOException.class, () -> {
            jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);
        });
    }

    @Test
    void testSubmitJob_RestTemplateException() {
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenThrow(new RuntimeException("Connection failed"));

        // When & Then
        assertThrows(IOException.class, () -> {
            jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);
        });
    }

    @Test
    void testIsAvailable_Success() {
        // Given
        ResponseEntity<String> responseEntity = new ResponseEntity<>("OK", HttpStatus.OK);

        when(restTemplate.getForEntity(anyString(), eq(String.class)))
                .thenReturn(responseEntity);

        // When
        boolean result = jobExecutorServiceClient.isAvailable();

        // Then
        assertTrue(result);
        verify(restTemplate).getForEntity(anyString(), eq(String.class));
    }

    @Test
    void testIsAvailable_UnsuccessfulResponse() {
        // Given
        ResponseEntity<String> responseEntity = new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);

        when(restTemplate.getForEntity(anyString(), eq(String.class)))
                .thenReturn(responseEntity);

        // When
        boolean result = jobExecutorServiceClient.isAvailable();

        // Then
        assertFalse(result);
        verify(restTemplate).getForEntity(anyString(), eq(String.class));
    }

    @Test
    void testIsAvailable_Exception() {
        // Given
        when(restTemplate.getForEntity(anyString(), eq(String.class)))
                .thenThrow(new RuntimeException("Connection failed"));

        // When
        boolean result = jobExecutorServiceClient.isAvailable();

        // Then
        assertFalse(result);
        verify(restTemplate).getForEntity(anyString(), eq(String.class));
    }

    @Test
    void testSubmitJob_WithNullResponseStatus() throws IOException {
        // Test branch: jobResponse.getStatus() == null
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(null); // Null status

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithNullResponseBodyAfterCheck() {
        // Test branch: response.getBody() == null after is2xxSuccessful check
        // This is a bit tricky to test, but we can test the case where body is null
        // Given
        JobExecutionRequest job = createTestJobRequest();
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(null, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When & Then
        assertThrows(IOException.class, () -> {
            jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);
        });
    }

    @Test
    void testSubmitJob_WithVolumeMounts() throws IOException {
        // Test branch: job.getVolumeMounts() != null &&
        // !job.getVolumeMounts().isEmpty()
        // Given
        JobExecutionRequest job = createTestJobRequest();
        Map<String, String> volumeMounts = new HashMap<>();
        volumeMounts.put("/host/path", "/container/path");
        job.setVolumeMounts(volumeMounts);
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    @Test
    void testSubmitJob_WithEmptyVolumeMounts() throws IOException {
        // Test branch: job.getVolumeMounts() != null && isEmpty()
        // Given
        JobExecutionRequest job = createTestJobRequest();
        job.setVolumeMounts(new HashMap<>()); // Empty map
        String workingDirectory = "/workspace";
        String jobId = "test-job-123";

        JobExecutionResponse mockResponse = new JobExecutionResponse();
        mockResponse.setJobId(jobId);
        mockResponse.setStatus(com.company.cicd.common.dto.common.JobStatus.SUCCESS);

        ResponseEntity<JobExecutionResponse> responseEntity = new ResponseEntity<>(mockResponse, HttpStatus.OK);

        when(restTemplate.postForEntity(anyString(), any(), eq(JobExecutionResponse.class)))
                .thenReturn(responseEntity);

        // When
        String result = jobExecutorServiceClient.submitJob(job, workingDirectory, jobId);

        // Then
        assertEquals(jobId, result);
        verify(restTemplate).postForEntity(anyString(), any(), eq(JobExecutionResponse.class));
    }

    // Helper method
    private JobExecutionRequest createTestJobRequest() {
        JobExecutionRequest job = new JobExecutionRequest();
        job.setJobName("test-job");
        job.setImage("openjdk:21");
        job.setScript(java.util.List.of("echo 'Hello World'"));
        job.setWorkingDirectory("/workspace");
        job.setEnvironment(new HashMap<>());
        return job;
    }
}
