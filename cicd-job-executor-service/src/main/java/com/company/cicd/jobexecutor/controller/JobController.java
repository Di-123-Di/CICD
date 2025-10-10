package com.company.cicd.jobexecutor.controller;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.jobexecutor.service.DockerJobExecutor;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * REST controller for job execution operations.
 */
@RestController
@RequestMapping("/api/jobs")
@CrossOrigin(origins = "*")
public class JobController {
    
    private static final Logger logger = LoggerFactory.getLogger(JobController.class);
    
    @Autowired
    private DockerJobExecutor dockerJobExecutor;
    
    // Store job execution futures for status tracking
    private final Map<String, CompletableFuture<JobExecutionResponse>> jobExecutions = new ConcurrentHashMap<>();
    
    /**
     * Execute a job.
     *
     * @param request the job execution request
     * @return response containing job execution details
     */
    @PostMapping("/execute")
    public ResponseEntity<JobExecutionResponse> executeJob(@Valid @RequestBody JobExecutionRequest request) {
        try {
            // Validate request is not null
            if (request == null) {
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId("unknown");
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Request body is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }
            
            logger.info("Received job execution request for jobId: {}", request.getJobId());
            
            // Validate request
            if (request.getJobId() == null || request.getJobId().trim().isEmpty()) {
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId("unknown");
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Job ID is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }
            
            // Start job execution asynchronously
            CompletableFuture<JobExecutionResponse> future = dockerJobExecutor.executeJob(request);
            jobExecutions.put(request.getJobId(), future);
            
            // Return immediate response
            JobExecutionResponse response = new JobExecutionResponse(request.getJobId(), JobStatus.PENDING);
            response.setMessage("Job execution started");
            
            logger.info("Job execution started for jobId: {}", request.getJobId());
            return ResponseEntity.accepted().body(response);
            
        } catch (Exception e) {
            logger.error("Error processing job execution request: {}", e.getMessage(), e);
            
            JobExecutionResponse errorResponse = new JobExecutionResponse();
            errorResponse.setJobId(request.getJobId());
            errorResponse.setStatus(JobStatus.FAILED);
            errorResponse.setMessage("Failed to start job execution: " + e.getMessage());
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * Get the status of a job.
     *
     * @param jobId the job ID
     * @return response containing job status
     */
    @GetMapping("/{jobId}/status")
    public ResponseEntity<JobExecutionResponse> getJobStatus(@PathVariable String jobId) {
        try {
            // Validate jobId is not null
            if (jobId == null) {
                JobExecutionResponse errorResponse = new JobExecutionResponse();
                errorResponse.setJobId(null);
                errorResponse.setStatus(JobStatus.FAILED);
                errorResponse.setMessage("Job ID is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }
            
            logger.info("Getting status for jobId: {}", jobId);
            
            // Check if job is still running
            CompletableFuture<JobExecutionResponse> future = jobExecutions.get(jobId);
            
            if (future != null) {
                if (future.isDone()) {
                    // Job completed, get result and remove from map
                    JobExecutionResponse response = future.get();
                    jobExecutions.remove(jobId);
                    return ResponseEntity.ok(response);
                } else {
                    // Job still running
                    JobExecutionResponse response = new JobExecutionResponse(jobId, JobStatus.RUNNING);
                    response.setMessage("Job is currently running");
                    return ResponseEntity.ok(response);
                }
            } else {
                // Job not found or already completed
                JobExecutionResponse response = dockerJobExecutor.getJobStatus(jobId);
                return ResponseEntity.ok(response);
            }
            
        } catch (Exception e) {
            logger.error("Error getting status for job {}: {}", jobId, e.getMessage(), e);
            
            JobExecutionResponse errorResponse = new JobExecutionResponse(jobId, JobStatus.FAILED);
            errorResponse.setMessage("Failed to get job status: " + e.getMessage());
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * Health check endpoint.
     *
     * @return health status
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> health = Map.of(
            "status", "UP",
            "service", "Job Executor Service",
            "activeJobs", String.valueOf(jobExecutions.size())
        );
        return ResponseEntity.ok(health);
    }
    
    /**
     * Get all active jobs.
     *
     * @return list of active job IDs
     */
    @GetMapping("/active")
    public ResponseEntity<Map<String, Object>> getActiveJobs() {
        Map<String, Object> response = Map.of(
            "activeJobCount", jobExecutions.size(),
            "activeJobIds", jobExecutions.keySet()
        );
        return ResponseEntity.ok(response);
    }
}
