package com.company.cicd.jobexecutor.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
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
    private String image = "eclipse-temurin:21-jdk-jammy";
    
    @JsonProperty("volumeMounts")
    private Map<String, String> volumeMounts;
    
    @JsonProperty("stage")
    private String stage;
    
    @JsonProperty("pipelineName")
    private String pipelineName;
    
    @JsonProperty("needs")
    private List<String> needs;
    
    @JsonProperty("environmentVariables")
    private Map<String, String> environmentVariables;
    
    @JsonProperty("artifacts")
    private List<String> artifacts;
    
    // Constructors
    public JobExecutionRequest() {}
    
    public JobExecutionRequest(String jobId, String jobName, List<String> script) {
        this.jobId = jobId;
        this.jobName = jobName;
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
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
        if (script != null) {
            return new ArrayList<>(script);
        } else {
            return null;
        }
    }
    
    public void setScript(List<String> script) {
        if (script != null) {
            this.script = new ArrayList<>(script);
        } else {
            this.script = null;
        }
    }
    
    public String getWorkingDirectory() {
        return workingDirectory;
    }
    
    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }
    
    public Map<String, String> getEnvironment() {
        if (environment != null) {
            return new HashMap<>(environment);
        } else {
            return null;
        }
    }
    
    public void setEnvironment(Map<String, String> environment) {
        if (environment != null) {
            this.environment = new HashMap<>(environment);
        } else {
            this.environment = null;
        }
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
    
    public Map<String, String> getVolumeMounts() {
        if (volumeMounts != null) {
            return new HashMap<>(volumeMounts);
        } else {
            return null;
        }
    }
    
    public void setVolumeMounts(Map<String, String> volumeMounts) {
        if (volumeMounts != null) {
            this.volumeMounts = new HashMap<>(volumeMounts);
        } else {
            this.volumeMounts = null;
        }
    }
    
    public String getStage() {
        return stage;
    }
    
    public void setStage(String stage) {
        this.stage = stage;
    }
    
    public String getPipelineName() {
        return pipelineName;
    }
    
    public void setPipelineName(String pipelineName) {
        this.pipelineName = pipelineName;
    }
    
    public List<String> getNeeds() {
        if (needs != null) {
            return new ArrayList<>(needs);
        } else {
            return null;
        }
    }
    
    public void setNeeds(List<String> needs) {
        if (needs != null) {
            this.needs = new ArrayList<>(needs);
        } else {
            this.needs = null;
        }
    }
    
    public Map<String, String> getEnvironmentVariables() {
        if (environmentVariables != null) {
            return new HashMap<>(environmentVariables);
        } else {
            return null;
        }
    }
    
    public void setEnvironmentVariables(Map<String, String> environmentVariables) {
        if (environmentVariables != null) {
            this.environmentVariables = new HashMap<>(environmentVariables);
        } else {
            this.environmentVariables = null;
        }
    }
    
    public List<String> getArtifacts() {
        if (artifacts != null) {
            return new ArrayList<>(artifacts);
        } else {
            return null;
        }
    }
    
    public void setArtifacts(List<String> artifacts) {
        if (artifacts != null) {
            this.artifacts = new ArrayList<>(artifacts);
        } else {
            this.artifacts = null;
        }
    }
}
