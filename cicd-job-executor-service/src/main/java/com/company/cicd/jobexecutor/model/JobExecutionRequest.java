package com.company.cicd.jobexecutor.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Request model for job execution.
 */
public class JobExecutionRequest {
    
    @NotBlank(message = "Job ID is required")
    @JsonProperty("jobId")
    private String jobId;
    
    @NotBlank(message = "Job name is required")
    @JsonProperty("jobName")
    private String jobName;
    
    @NotNull(message = "Script commands are required")
    @JsonProperty("script")
    private List<String> script;
    
    @JsonProperty("workingDirectory")
    private String workingDirectory;
    
    @JsonProperty("environment")
    private Map<String, String> environment;
    
    @JsonProperty("timeout")
    private Integer timeoutSeconds;
    
    @JsonProperty("image")
    private String image = "openjdk:21-jdk-slim";
    
    // Constructors
    public JobExecutionRequest() {}
    
    public JobExecutionRequest(String jobId, String jobName, List<String> script) {
        this.jobId = jobId;
        this.jobName = jobName;
        this.script = script;
    }
    
    // Getters and Setters
    public String getJobId() {
        return jobId;
    }
    
    public void setJobId(String jobId) {
        this.jobId = jobId;
    }
    
    public String getJobName() {
        return jobName;
    }
    
    public void setJobName(String jobName) {
        this.jobName = jobName;
    }
    
    public List<String> getScript() {
        return script;
    }
    
    public void setScript(List<String> script) {
        this.script = script;
    }
    
    public String getWorkingDirectory() {
        return workingDirectory;
    }
    
    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }
    
    public Map<String, String> getEnvironment() {
        return environment;
    }
    
    public void setEnvironment(Map<String, String> environment) {
        this.environment = environment;
    }
    
    public Integer getTimeoutSeconds() {
        return timeoutSeconds;
    }
    
    public void setTimeoutSeconds(Integer timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
    
    public String getImage() {
        return image;
    }
    
    public void setImage(String image) {
        this.image = image;
    }
}
