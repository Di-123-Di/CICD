package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.common.dto.response.JobExecutionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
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
    private static final int DEFAULT_JOB_TIMEOUT_SECONDS = 300; // 5 minutes default timeout

    private final RestTemplate restTemplate;

    public JobExecutorServiceClient() {
        this.restTemplate = new RestTemplate();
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
     * Submit a job for execution to the Job Executor Service with a pre-generated
     * job ID.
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
                if (jobResponse != null) {
<<<<<<< HEAD
                    String statusStr = jobResponse.getStatus() != null ? jobResponse.getStatus().toString() : "UNKNOWN";
                    logger.info("Job submitted successfully. Job ID: {}, Status: {}",
                            jobResponse.getJobId(), statusStr);

                    return jobResponse.getJobId();
                } else {
                    logger.error("Job response body is null");
                    throw new IOException("Invalid response from Job Executor Service");
=======
                    logger.info("Job submitted successfully. Job ID: {}, Status: {}",
                            jobResponse.getJobId(), jobResponse.getStatus().toString());
                    return jobResponse.getJobId();
>>>>>>> rabbitmq-test
                }
            } else {
                logger.error("Failed to submit job. Status: {}", response.getStatusCode());
                throw new IOException("Failed to submit job to Job Executor Service");
            }

        } catch (Exception e) {
            logger.error("Error submitting job to Job Executor Service", e);
            throw new IOException("Error communicating with Job Executor Service: " + e.getMessage(), e);
        }
        
        return null; // This should not be reached due to the if-else structure above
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
