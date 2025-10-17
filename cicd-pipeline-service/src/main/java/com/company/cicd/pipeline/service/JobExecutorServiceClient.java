package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.JobStatus;
import com.company.cicd.common.dto.response.JobExecutionResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * HTTP client for communicating with the Job Executor Service.
 * This replaces the mock implementation with actual HTTP calls.
 */
@Service
public class JobExecutorServiceClient {

    private static final Logger logger = LoggerFactory.getLogger(JobExecutorServiceClient.class);
    private static final String JOB_EXECUTOR_BASE_URL = "http://localhost:8082/job-executor";
    private static final String EXECUTE_JOB_ENDPOINT = JOB_EXECUTOR_BASE_URL + "/api/jobs/execute";
    private static final String JOB_STATUS_ENDPOINT = JOB_EXECUTOR_BASE_URL + "/api/jobs/{jobId}/status";
    private static final int DEFAULT_JOB_TIMEOUT_SECONDS = 300; // 5 minutes default timeout

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    // Track job statuses locally for status queries
    private final Map<String, JobStatus> jobStatuses = new HashMap<>();

    public JobExecutorServiceClient() {
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Submit a job for execution to the Job Executor Service.
     * 
     * @param job              the job to execute
     * @param workingDirectory the working directory where the pipeline is executed
     * @return the job ID for tracking
     * @throws IOException if there's an error communicating with the service
     */
    public String submitJob(JobExecutionRequest job, String workingDirectory) throws IOException {
        return submitJob(job, workingDirectory, UUID.randomUUID().toString());
    }

    /**
     * Submit a job for execution to the Job Executor Service with a pre-generated job ID.
     * 
     * @param job              the job to execute
     * @param workingDirectory the working directory where the pipeline is executed
     * @param jobId            the pre-generated job ID
     * @return the job ID for tracking
     * @throws IOException if there's an error communicating with the service
     */
    public String submitJob(JobExecutionRequest job, String workingDirectory, String jobId) throws IOException {
        logger.info("Submitting job for execution to Job Executor Service: {} from directory: {}", job.getJobName(),
                workingDirectory);

        try {

            // Create a request that matches the Job Executor Service's expected format
            // The Job Executor Service expects: jobId, jobName, script, workingDirectory,
            // environment, timeout, image, volumeMounts
            Map<String, Object> jobExecutorRequest = new HashMap<>();
            jobExecutorRequest.put("jobId", jobId);
            jobExecutorRequest.put("jobName", job.getJobName());
            jobExecutorRequest.put("script", job.getScript());
            jobExecutorRequest.put("workingDirectory", job.getWorkingDirectory());
            jobExecutorRequest.put("environment", job.getEnvironment());
            jobExecutorRequest.put("timeout", DEFAULT_JOB_TIMEOUT_SECONDS);
            jobExecutorRequest.put("image", job.getImage());

            // DEBUG: Log the script being sent
            logger.info("DEBUG: Job {} has script: {}", job.getJobName(), job.getScript());
            logger.info("DEBUG: Full job object: {}", job.toString());

            // Add volume mounts to mount the user's project directory
            Map<String, String> volumeMounts = new HashMap<>();
            // Use the working directory passed from CLI (where user executed the command)
            // This ensures we mount the user's project directory, not the CICD system
            // directory
            String mountPath;
            if (workingDirectory != null && !workingDirectory.isEmpty()) {
                mountPath = workingDirectory;
            } else {
                mountPath = System.getProperty("user.dir");
            }
            volumeMounts.put(mountPath, "/workspace");
            logger.info("Mounting volume: {} -> /workspace", mountPath);
            jobExecutorRequest.put("volumeMounts", volumeMounts);

            // Prepare HTTP request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(jobExecutorRequest, headers);

            // Call Job Executor Service
            logger.info("Calling Job Executor Service at: {}", EXECUTE_JOB_ENDPOINT);
            ResponseEntity<JobExecutionResponse> response = restTemplate.postForEntity(
                    EXECUTE_JOB_ENDPOINT,
                    request,
                    JobExecutionResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JobExecutionResponse jobResponse = response.getBody();
                logger.info("Job submitted successfully. Job ID: {}, Status: {}",
                        jobResponse.getJobId(), jobResponse.getStatus().toString());

                // Store job status locally for tracking
                JobStatus status = JobStatus.builder()
                        .jobId(jobResponse.getJobId())
                        .jobName(job.getJobName())
                        .status(JobStatus.Status.valueOf(jobResponse.getStatus().toString().toUpperCase()))
                        .message(jobResponse.getMessage())
                        .startedAt(LocalDateTime.now())
                        .build();
                jobStatuses.put(jobId, status);

                return jobResponse.getJobId();
            } else {
                logger.error("Failed to submit job. Status: {}", response.getStatusCode());
                throw new IOException("Failed to submit job to Job Executor Service");
            }

        } catch (Exception e) {
            logger.error("Error submitting job to Job Executor Service", e);
            throw new IOException("Error communicating with Job Executor Service: " + e.getMessage(), e);
        }
    }

    /**
     * Get the status of a job.
     * 
     * @param jobId the job ID
     * @return the job status
     */
    public JobStatus getJobStatus(String jobId) {
        logger.info("Getting status for job: {}", jobId);

        try {
            // Try to get status from Job Executor Service
            ResponseEntity<Map> response = restTemplate.getForEntity(
                    JOB_STATUS_ENDPOINT.replace("{jobId}", jobId),
                    Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> jobResponse = response.getBody();

                // Extract status information from the response
                String statusStr = (String) jobResponse.get("status");
                String message = (String) jobResponse.get("message");

                // Update local status
                JobStatus status = JobStatus.builder()
                        .jobId(jobId)
                        .jobName((String) jobResponse.get("jobId")) // Use jobId as jobName for now
                        .status(statusStr == null ? null : JobStatus.Status.valueOf(statusStr.toUpperCase()))
                        .message(message)
                        .startedAt(LocalDateTime.now())
                        .build();
                jobStatuses.put(jobId, status);

                return status;
            }

        } catch (Exception e) {
            logger.warn("Could not get status from Job Executor Service for job {}: {}", jobId, e.getMessage());
        }

        // Fallback to local status
        return jobStatuses.getOrDefault(jobId, JobStatus.builder()
                .jobId(jobId)
                .status(JobStatus.Status.PENDING) // Use enum instead of "UNKNOWN"
                .message("Status not available")
                .build());
    }


    /**
     * Check if the Job Executor Service is available.
     * 
     * @return true if available, false otherwise
     */
    public boolean isAvailable() {
        try {
            ResponseEntity<String> response = restTemplate.getForEntity(
                    JOB_EXECUTOR_BASE_URL + "/api/jobs/health",
                    String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            logger.warn("Job Executor Service is not available: {}", e.getMessage());
            return false;
        }
    }
}
