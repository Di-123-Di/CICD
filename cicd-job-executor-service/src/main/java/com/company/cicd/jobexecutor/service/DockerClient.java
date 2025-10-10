package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;

import java.util.concurrent.CompletableFuture;

/**
 * Interface for Docker operations to enable testing without Docker dependencies.
 */
public interface DockerClient {
    
    /**
     * Execute a job in a Docker container.
     * 
     * @param request the job execution request
     * @return future containing the job execution response
     */
    CompletableFuture<JobExecutionResponse> executeJob(JobExecutionRequest request);
    
    /**
     * Get the status of a running job.
     * 
     * @param jobId the job ID
     * @return the job execution response with current status
     */
    JobExecutionResponse getJobStatus(String jobId);
}
