package com.company.cicd.pipeline.service;

import com.company.cicd.pipeline.dto.JobExecutionRequest;
import com.company.cicd.pipeline.dto.JobStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Mock client for communicating with the Job Executor Service.
 * Simulates job execution by returning mock status responses.
 */
@Service
public class JobExecutorClient {

    private static final Logger logger = LoggerFactory.getLogger(JobExecutorClient.class);
    private static final String MOCK_JOB_EXECUTOR_URL = "http://localhost:8082"; // Job Executor Service URL

    private final ObjectMapper objectMapper;
    private final Random random;

    // Mock job statuses - in real implementation, this would be a database
    private final Map<String, JobStatus> mockJobStatuses = new HashMap<>();

    public JobExecutorClient() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.random = new Random();
    }

    /**
     * Submit a job for execution to the Job Executor Service.
     * 
     * @param job the job to execute
     * @return the job ID for tracking
     * @throws IOException if there's an error communicating with the service
     */
    public String submitJob(JobExecutionRequest job) throws IOException {
        logger.info("Submitting job for execution: {}", job.getJobName());

        // Generate mock job ID
        String jobId = UUID.randomUUID().toString();

        // Create initial job status
        JobStatus initialStatus = JobStatus.builder()
                .jobId(jobId)
                .jobName(job.getJobName())
                .status("PENDING")
                .message("Job submitted for execution")
                .startedAt(LocalDateTime.now())
                .build();

        mockJobStatuses.put(jobId, initialStatus);

        // Simulate async job submission
        simulateJobExecution(jobId, job);

        logger.info("Job submitted with ID: {}", jobId);
        return jobId;
    }

    /**
     * Get the status of a job execution.
     * 
     * @param jobId the job ID
     * @return the job status
     * @throws IOException if there's an error communicating with the service
     */
    public JobStatus getJobStatus(String jobId) throws IOException {
        logger.debug("Getting job status for: {}", jobId);

        // In real implementation, this would call GET /api/jobs/{jobId}/status
        // For now, return mock status
        JobStatus status = mockJobStatuses.get(jobId);
        if (status == null) {
            logger.warn("Job not found: {}", jobId);
            return null;
        }

        return status;
    }

    /**
     * Simulate job execution with mock status updates.
     * In real implementation, this would be handled by the Job Executor Service.
     */
    private void simulateJobExecution(String jobId, JobExecutionRequest job) {
        new Thread(() -> {
            try {
                // Simulate job startup delay
                Thread.sleep(2000 + random.nextInt(3000)); // 2-5 seconds

                // Update to RUNNING
                JobStatus runningStatus = JobStatus.builder()
                        .jobId(jobId)
                        .jobName(job.getJobName())
                        .status("RUNNING")
                        .message("Job is executing")
                        .startedAt(LocalDateTime.now())
                        .build();
                mockJobStatuses.put(jobId, runningStatus);

                // Simulate job execution time
                Thread.sleep(5000 + random.nextInt(5000)); // 5-10 seconds

                // Simulate success/failure (100% success rate for testing)
                boolean success = random.nextDouble() < 1.0;
                String finalStatus = success ? "SUCCESS" : "FAILED";
                String message = success ? "Job completed successfully" : "Job failed during execution";
                int exitCode = success ? 0 : random.nextInt(10) + 1;

                JobStatus completedStatus = JobStatus.builder()
                        .jobId(jobId)
                        .jobName(job.getJobName())
                        .status(finalStatus)
                        .message(message)
                        .startedAt(mockJobStatuses.get(jobId).getStartedAt())
                        .completedAt(LocalDateTime.now())
                        .exitCode(exitCode)
                        .logs(generateMockLogs(job.getJobName(), success))
                        .build();

                mockJobStatuses.put(jobId, completedStatus);
                logger.info("Job {} completed with status: {}", jobId, finalStatus);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Job execution interrupted for: {}", jobId);
                
                JobStatus failedStatus = JobStatus.builder()
                        .jobId(jobId)
                        .jobName(job.getJobName())
                        .status("FAILED")
                        .message("Job execution interrupted")
                        .startedAt(mockJobStatuses.get(jobId).getStartedAt())
                        .completedAt(LocalDateTime.now())
                        .exitCode(-1)
                        .build();
                mockJobStatuses.put(jobId, failedStatus);
            }
        }, "mock-job-executor-" + jobId).start();
    }

    /**
     * Generate mock logs for a job.
     */
    private String generateMockLogs(String jobName, boolean success) {
        StringBuilder logs = new StringBuilder();
        logs.append("Starting job: ").append(jobName).append("\n");
        logs.append("Pulling Docker image...\n");
        logs.append("Creating container...\n");
        logs.append("Executing script...\n");
        
        if (success) {
            logs.append("Job completed successfully\n");
            logs.append("Cleaning up container...\n");
        } else {
            logs.append("Error: Job execution failed\n");
            logs.append("Container exited with non-zero code\n");
        }
        
        return logs.toString();
    }
}
