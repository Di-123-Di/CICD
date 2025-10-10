package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;

import java.util.concurrent.CompletableFuture;

/**
 * Mock implementation of DockerClient for testing.
 */
public class MockDockerClient implements DockerClient {
    
    private boolean shouldFail = false;
    private String failureMessage = "Mock failure";
    private JobStatus mockStatus = JobStatus.SUCCESS;
    
    @Override
    public CompletableFuture<JobExecutionResponse> executeJob(JobExecutionRequest request) {
        return CompletableFuture.supplyAsync(() -> {
            if (shouldFail) {
                JobExecutionResponse response = new JobExecutionResponse(request.getJobId(), JobStatus.FAILED);
                response.setError(failureMessage);
                return response;
            }
            
            JobExecutionResponse response = new JobExecutionResponse(request.getJobId(), mockStatus);
            response.setExitCode(mockStatus == JobStatus.SUCCESS ? 0 : 1);
            return response;
        });
    }
    
    @Override
    public JobExecutionResponse getJobStatus(String jobId) {
        if (shouldFail) {
            return new JobExecutionResponse(jobId, JobStatus.FAILED);
        }
        return new JobExecutionResponse(jobId, mockStatus);
    }
    
    // Test configuration methods
    public void setShouldFail(boolean shouldFail) {
        this.shouldFail = shouldFail;
    }
    
    public void setFailureMessage(String failureMessage) {
        this.failureMessage = failureMessage;
    }
    
    public void setMockStatus(JobStatus mockStatus) {
        this.mockStatus = mockStatus;
    }
}
