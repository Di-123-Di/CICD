package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.common.dto.response.JobExecutionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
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
    private static final int DEFAULT_JOB_TIMEOUT_SECONDS = 300; // 5 minutes default timeout

    private final RestTemplate restTemplate;
    private final String jobExecutorBaseUrl;

    public JobExecutorServiceClient(
            @Value("${JOB_EXECUTOR_BASE_URL:http://localhost:8082/job-executor}") String jobExecutorBaseUrl) {
        this.restTemplate = new RestTemplate();
        this.jobExecutorBaseUrl = jobExecutorBaseUrl;
        logger.info("Job Executor Service URL configured as: {}", this.jobExecutorBaseUrl);
    }

    private String getExecuteJobEndpoint() {
        return jobExecutorBaseUrl + "/api/jobs/execute";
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

            // Use volume mounts from job if explicitly specified in YAML
            // Note: In minikube/DinD environments, volume mounts don't work, so we rely on
            // git clone instead
            // Removed automatic volume mount - not compatible with minikube/DinD
            Map<String, String> volumeMounts = new HashMap<>();
            if (job.getVolumeMounts() != null && !job.getVolumeMounts().isEmpty()) {
                volumeMounts.putAll(job.getVolumeMounts());
                logger.info("Using volume mounts from job configuration: {}", volumeMounts);
            }
            // Jobs should use git clone instead (automatically injected by CLI if no
            // volumeMounts)
            jobExecutorRequest.put("volumeMounts", volumeMounts);

            // Prepare HTTP request
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(jobExecutorRequest, headers);

            // Call Job Executor Service
            String executeEndpoint = getExecuteJobEndpoint();
            logger.info("Calling Job Executor Service at: {}", executeEndpoint);
            ResponseEntity<JobExecutionResponse> response = restTemplate.postForEntity(
                    executeEndpoint,
                    request,
                    JobExecutionResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JobExecutionResponse jobResponse = response.getBody();
                if (jobResponse != null) {
                    String statusStr;
                    if (jobResponse.getStatus() != null) {
                        statusStr = jobResponse.getStatus().toString();
                    } else {
                        statusStr = "UNKNOWN";
                    }
                    logger.info("Job submitted successfully. Job ID: {}, Status: {}",
                            jobResponse.getJobId(), statusStr);

                    return jobResponse.getJobId();
                } else {
                    logger.error("Job response body is null");
                    throw new IOException("Invalid response from Job Executor Service");
                }
            } else {
                logger.error("Failed to submit job. Status: {}", response.getStatusCode());
                throw new IOException("Failed to submit job to Job Executor Service");
            }

        } catch (RuntimeException e) {
            // Wrap RuntimeException from RestTemplate as IOException
            // This is expected when RestTemplate fails (e.g., connection refused)
            logger.error("Error submitting job to Job Executor Service", e);
            throw new IOException("Error communicating with Job Executor Service: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Error submitting job to Job Executor Service", e);
            throw new IOException("Error communicating with Job Executor Service: " + e.getMessage(), e);
        }
    }

    /**
     * Check if the Job Executor Service is available.
     * 
     * @return true if available, false otherwise
     */
    public boolean isAvailable() {
        try {
            String healthEndpoint = jobExecutorBaseUrl + "/api/jobs/health";
            ResponseEntity<String> response = restTemplate.getForEntity(
                    healthEndpoint,
                    String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (RuntimeException e) {
            // For health check, catch RuntimeException and return false
            // This is expected when the service is not available (e.g., connection refused)
            logger.warn("Job Executor Service is not available: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            logger.warn("Job Executor Service is not available: {}", e.getMessage());
            return false;
        }
    }
}
