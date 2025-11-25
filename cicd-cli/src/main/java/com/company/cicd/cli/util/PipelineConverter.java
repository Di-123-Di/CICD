package com.company.cicd.cli.util;

import com.company.cicd.cli.dto.JobExecutionRequest;
import com.company.cicd.common.model.ExecutionJob;
import com.company.cicd.common.model.ExecutionPlan;
import com.company.cicd.common.model.ExecutionStage;
import com.company.cicd.common.model.PipelineConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for converting between common model objects and CLI DTOs.
 */
public class PipelineConverter {

    /**
     * Convert a PipelineConfiguration to a list of JobExecutionRequest objects.
     * This flattens the pipeline structure into a list of jobs ready for the
     * Pipeline Service.
     * 
     * @param pipelineConfig the pipeline configuration
     * @return list of job execution requests
     */
    public static List<JobExecutionRequest> convertToJobExecutionRequests(PipelineConfiguration pipelineConfig) {
        List<JobExecutionRequest> jobs = new ArrayList<>();

        if (pipelineConfig.getStages() != null) {
            for (com.company.cicd.common.model.Stage stage : pipelineConfig.getStages()) {
                if (stage.getJobs() != null) {
                    for (com.company.cicd.common.model.Job job : stage.getJobs()) {
                        JobExecutionRequest jobRequest = new JobExecutionRequest(
                                job.getName(),
                                stage.getName(),
                                job.getImage(),
                                job.getScript(),
                                job.getNeeds());
                        // Set workingDirectory, volumeMounts, and artifacts from job configuration
                        jobRequest.setWorkingDirectory(job.getWorkingDirectory());
                        jobRequest.setVolumeMounts(job.getVolumeMounts());
                        jobRequest.setArtifacts(job.getArtifacts());
                        jobs.add(jobRequest);
                    }
                }
            }
        }

        return jobs;
    }

    /**
     * Convert an ExecutionPlan to a list of JobExecutionRequest objects.
     * This uses the execution plan which already has jobs ordered by dependencies.
     * 
     * @param executionPlan the execution plan
     * @return list of job execution requests in execution order
     */
    public static List<JobExecutionRequest> convertExecutionPlanToJobRequests(ExecutionPlan executionPlan) {
        List<JobExecutionRequest> jobs = new ArrayList<>();

        if (executionPlan.getStages() != null) {
            for (ExecutionStage stage : executionPlan.getStages()) {
                if (stage.getJobs() != null) {
                    for (ExecutionJob job : stage.getJobs()) {
                        JobExecutionRequest jobRequest = new JobExecutionRequest(
                                job.getName(),
                                stage.getName(),
                                job.getImage(),
                                job.getScript(),
                                job.getNeeds());
                        jobs.add(jobRequest);
                    }
                }
            }
        }

        return jobs;
    }
}
