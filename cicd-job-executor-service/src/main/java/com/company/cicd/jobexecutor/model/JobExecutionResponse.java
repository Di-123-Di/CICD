package com.company.cicd.jobexecutor.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * Response model for job execution.
 */
@Schema(description = "Response model containing job execution results and status")
public class JobExecutionResponse {
    
    @Schema(description = "Unique identifier for the job", example = "job-123")
    @JsonProperty("jobId")
    private String jobId;
    
    @Schema(description = "Current status of the job execution", example = "PENDING")
    @JsonProperty("status")
    private JobStatus status;
    
    @Schema(description = "Human-readable message about the job status", example = "Job queued for sequential execution")
    @JsonProperty("message")
    private String message;
    
    @Schema(description = "Timestamp when the job started execution", example = "2024-01-15T10:30:00")
    @JsonProperty("startTime")
    private LocalDateTime startTime;
    
    @Schema(description = "Timestamp when the job completed execution", example = "2024-01-15T10:35:00")
    @JsonProperty("endTime")
    private LocalDateTime endTime;
    
    @Schema(description = "Exit code from the job execution (0 for success, non-zero for failure)", example = "0")
    @JsonProperty("exitCode")
    private Integer exitCode;
    
    @Schema(description = "Standard output from the job execution", example = "Build successful!")
    @JsonProperty("output")
    private String output;
    
    @Schema(description = "Error output from the job execution", example = "Error: compilation failed")
    @JsonProperty("error")
    private String error;
    
    // Constructors
    public JobExecutionResponse() {}
    
    public JobExecutionResponse(String jobId, JobStatus status) {
        this.jobId = jobId;
        this.status = status;
        this.startTime = LocalDateTime.now();
    }
    
    // Getters and Setters
    public String getJobId() {
        return jobId;
    }
    
    public void setJobId(String jobId) {
        this.jobId = jobId;
    }
    
    public JobStatus getStatus() {
        return status;
    }
    
    public void setStatus(JobStatus status) {
        this.status = status;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public LocalDateTime getStartTime() {
        return startTime;
    }
    
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }
    
    public LocalDateTime getEndTime() {
        return endTime;
    }
    
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }
    
    public Integer getExitCode() {
        return exitCode;
    }
    
    public void setExitCode(Integer exitCode) {
        this.exitCode = exitCode;
    }
    
    public String getOutput() {
        return output;
    }
    
    public void setOutput(String output) {
        this.output = output;
    }
    
    public String getError() {
        return error;
    }
    
    public void setError(String error) {
        this.error = error;
    }
}
