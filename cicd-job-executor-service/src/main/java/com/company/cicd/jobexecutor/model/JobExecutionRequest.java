package com.company.cicd.jobexecutor.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Request model for job execution.
 */
@Schema(description = "Request model for executing a CI/CD job in a Docker container")
public class JobExecutionRequest {
    
    @Schema(description = "Unique identifier for the job", example = "job-123", requiredMode = REQUIRED)
    @NotBlank(message = "Job ID is required")
    @JsonProperty("jobId")
    private String jobId;
    
    @Schema(description = "Name of the job", example = "build-and-test", requiredMode = REQUIRED)
    @NotBlank(message = "Job name is required")
    @JsonProperty("jobName")
    private String jobName;
    
    @Schema(description = "List of shell commands to execute in the container", example = "[\"echo 'Hello World'\", \"mvn clean install\"]", requiredMode = REQUIRED)
    @NotNull(message = "Script commands are required")
    @JsonProperty("script")
    private List<String> script;
    
    @Schema(description = "Working directory inside the container", example = "/workspace")
    @JsonProperty("workingDirectory")
    private String workingDirectory;
    
    @Schema(description = "Environment variables for the job execution", example = "{\"NODE_ENV\": \"production\"}")
    @JsonProperty("environment")
    private Map<String, String> environment;
    
    @Schema(description = "Timeout in seconds for job execution", example = "1800")
    @JsonProperty("timeout")
    private Integer timeoutSeconds;
    
    @Schema(description = "Docker image to use for job execution", example = "eclipse-temurin:21-jdk-jammy", defaultValue = "eclipse-temurin:21-jdk-jammy")
    @JsonProperty("image")
    private String image = "eclipse-temurin:21-jdk-jammy";
    
    @Schema(description = "Volume mounts for the container (host path -> container path)", example = "{\"/host/path\": \"/container/path\"}")
    @JsonProperty("volumeMounts")
    private Map<String, String> volumeMounts;
    
    @Schema(description = "Pipeline stage this job belongs to", example = "build")
    @JsonProperty("stage")
    private String stage;
    
    @Schema(description = "Name of the pipeline this job belongs to", example = "my-pipeline")
    @JsonProperty("pipelineName")
    private String pipelineName;
    
    @Schema(description = "List of job IDs that must complete before this job runs", example = "[\"job-1\", \"job-2\"]")
    @JsonProperty("needs")
    private List<String> needs;
    
    @Schema(description = "Additional environment variables", example = "{\"API_KEY\": \"secret\"}")
    @JsonProperty("environmentVariables")
    private Map<String, String> environmentVariables;
    
    @Schema(description = "List of artifact paths to collect after job completion", example = "[\"target/*.jar\", \"dist/**\"]")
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
