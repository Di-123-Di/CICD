package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Detailed response DTO for pipeline execution status with stages and jobs information.
 * This provides a hierarchical view of the pipeline execution status.
 */
public class DetailedPipelineStatusResponse {

    @JsonProperty("pipelineName")
    private String pipelineName;

    @JsonProperty("runNumber")
    private Integer runNumber;

    @JsonProperty("executionId")
    private String executionId;

    @JsonProperty("status")
    private String status;

    @JsonProperty("stages")
    private List<StageStatus> stages;

    /**
     * Default constructor.
     */
    public DetailedPipelineStatusResponse() {
        this.stages = new ArrayList<>();
    }

    // Getters and setters
    public String getPipelineName() {
        return pipelineName;
    }

    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }

    public Integer getRunNumber() {
        return runNumber;
    }

    public void setRunNumber(Integer runNumber) {
        this.runNumber = runNumber;
    }

    public String getExecutionId() {
        return executionId;
    }

    public void setExecutionId(String executionId) {
        this.executionId = executionId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<StageStatus> getStages() {
        if (stages == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(stages);
    }

    public void setStages(List<StageStatus> stages) {
        if (stages == null) {
            this.stages = new ArrayList<>();
        } else {
            this.stages = new ArrayList<>(stages);
        }
    }

    /**
     * Represents the status of a stage with its jobs.
     */
    public static class StageStatus {
        @JsonProperty("stageName")
        private String stageName;

        @JsonProperty("status")
        private String status;

        @JsonProperty("jobs")
        private List<JobStatus> jobs;

        /**
         * Default constructor.
         */
        public StageStatus() {
            this.jobs = new ArrayList<>();
        }

        // Getters and setters
        public String getStageName() {
            return stageName;
        }

        public void setStageName(String stageName) {
            this.stageName = stageName;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public List<JobStatus> getJobs() {
            if (jobs == null) {
                return new ArrayList<>();
            }
            return new ArrayList<>(jobs);
        }

        public void setJobs(List<JobStatus> jobs) {
            if (jobs == null) {
                this.jobs = new ArrayList<>();
            } else {
                this.jobs = new ArrayList<>(jobs);
            }
        }
    }

    /**
     * Represents the status of a job.
     */
    public static class JobStatus {
        @JsonProperty("jobName")
        private String jobName;

        @JsonProperty("status")
        private String status;

        // Getters and setters
        public String getJobName() {
            return jobName;
        }

        public void setJobName(String jobName) {
            this.jobName = jobName;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }
    }
}

