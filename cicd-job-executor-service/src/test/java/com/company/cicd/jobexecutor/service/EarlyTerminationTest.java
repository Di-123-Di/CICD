package com.company.cicd.jobexecutor.service;

import com.company.cicd.jobexecutor.model.JobExecutionRequest;
import com.company.cicd.jobexecutor.model.JobExecutionResponse;
import com.company.cicd.jobexecutor.model.JobStatus;
import com.company.cicd.common.service.JobStatusUpdateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Test class for early termination logic in RabbitMQJobProcessor.
 */
@ExtendWith(MockitoExtension.class)
class EarlyTerminationTest {

    @Mock
    private DockerJobExecutor dockerJobExecutor;
    
    @Mock
    private JobStatusUpdateService jobStatusUpdateService;

    private RabbitMQJobProcessor rabbitMQJobProcessor;

    @BeforeEach
    void setUp() {
        rabbitMQJobProcessor = new RabbitMQJobProcessor(dockerJobExecutor, jobStatusUpdateService);
    }

    @Test
    void processJobRequest_WhenPipelineFailed_ShouldSkipJob() {
        // Given
        String pipelineName = "test-pipeline";
        String stage = "build";
        
        JobExecutionRequest jobRequest = createJobRequest("job-1", "Test Job", stage, pipelineName);
        
        // Mark pipeline as failed
        rabbitMQJobProcessor.markPipelineAsFailed(pipelineName);
        
        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(jobRequest);
        
        // Then
        assertThat(result).isFalse();
        verify(dockerJobExecutor, never()).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobRequest_WhenStageFailed_ShouldSkipJob() {
        // Given
        String pipelineName = "test-pipeline";
        String stage = "build";
        
        JobExecutionRequest jobRequest = createJobRequest("job-1", "Test Job", stage, pipelineName);
        
        // Mark stage as failed
        rabbitMQJobProcessor.markStageAsFailed(pipelineName, stage);
        
        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(jobRequest);
        
        // Then
        assertThat(result).isFalse();
        verify(dockerJobExecutor, never()).executeJobSync(any(JobExecutionRequest.class));
    }

    @Test
    void processJobRequest_WhenNoFailures_ShouldExecuteJob() {
        // Given
        String pipelineName = "test-pipeline";
        String stage = "build";
        
        JobExecutionRequest jobRequest = createJobRequest("job-1", "Test Job", stage, pipelineName);
        
        JobExecutionResponse successResponse = new JobExecutionResponse();
        successResponse.setJobId("job-1");
        successResponse.setStatus(JobStatus.SUCCESS);
        
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(successResponse);
        
        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(jobRequest);
        
        // Then
        assertThat(result).isTrue();
        verify(dockerJobExecutor, times(1)).executeJobSync(jobRequest);
    }

    @Test
    void processJobRequest_WhenJobFails_ShouldMarkStageAndPipelineAsFailed() {
        // Given
        String pipelineName = "test-pipeline";
        String stage = "build";
        
        JobExecutionRequest jobRequest = createJobRequest("job-1", "Test Job", stage, pipelineName);
        
        JobExecutionResponse failedResponse = new JobExecutionResponse();
        failedResponse.setJobId("job-1");
        failedResponse.setStatus(JobStatus.FAILED);
        
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class))).thenReturn(failedResponse);
        
        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(jobRequest);
        
        // Then
        assertThat(result).isFalse();
        assertThat(rabbitMQJobProcessor.isStageFailed(pipelineName, stage)).isTrue();
        assertThat(rabbitMQJobProcessor.isPipelineFailed(pipelineName)).isTrue();
    }

    @Test
    void clearPipelineFailureTracking_ShouldClearAllFailures() {
        // Given
        String pipelineName = "test-pipeline";
        String stage = "build";
        
        rabbitMQJobProcessor.markPipelineAsFailed(pipelineName);
        rabbitMQJobProcessor.markStageAsFailed(pipelineName, stage);
        
        // When
        rabbitMQJobProcessor.clearPipelineFailureTracking(pipelineName);
        
        // Then
        assertThat(rabbitMQJobProcessor.isPipelineFailed(pipelineName)).isFalse();
        assertThat(rabbitMQJobProcessor.isStageFailed(pipelineName, stage)).isFalse();
    }

    @Test
    void processJobRequest_WhenExceptionThrown_ShouldMarkStageAndPipelineAsFailed() {
        // Given
        String pipelineName = "test-pipeline";
        String stage = "build";
        
        JobExecutionRequest jobRequest = createJobRequest("job-1", "Test Job", stage, pipelineName);
        
        when(dockerJobExecutor.executeJobSync(any(JobExecutionRequest.class)))
                .thenThrow(new RuntimeException("Docker execution failed"));
        
        // When
        boolean result = rabbitMQJobProcessor.processJobRequest(jobRequest);
        
        // Then
        assertThat(result).isFalse();
        assertThat(rabbitMQJobProcessor.isStageFailed(pipelineName, stage)).isTrue();
        assertThat(rabbitMQJobProcessor.isPipelineFailed(pipelineName)).isTrue();
    }

    private JobExecutionRequest createJobRequest(String jobId, String jobName, String stage, String pipelineName) {
        JobExecutionRequest jobRequest = new JobExecutionRequest();
        jobRequest.setJobId(jobId);
        jobRequest.setJobName(jobName);
        jobRequest.setStage(stage);
        jobRequest.setPipelineName(pipelineName);
        jobRequest.setImage("ubuntu:latest");
        jobRequest.setScript(java.util.Arrays.asList("echo 'test'"));
        return jobRequest;
    }
}
