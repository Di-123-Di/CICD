package com.company.cicd.cli.service;

import com.company.cicd.cli.dto.JobExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionResponse;
import com.company.cicd.cli.dto.DetailedPipelineStatusResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.List;

/**
 * HTTP client for communicating with the Pipeline Service.
 * Handles all HTTP requests to the Pipeline Service API.
 */
public class PipelineServiceClient {

    private static final Logger logger = LoggerFactory.getLogger(PipelineServiceClient.class);
    private static final int CONNECT_TIMEOUT_MS = 30000;
    private static final int READ_TIMEOUT_LONG_MS = 60000;
    private static final int READ_TIMEOUT_SHORT_MS = 30000;
    private static final int READ_TIMEOUT_HEALTH_MS = 10000;
    private static final int HTTP_OK = 200;
    private static final int HTTP_SUCCESS_MIN = 200;
    private static final int HTTP_SUCCESS_MAX = 300;
    private static final int HTTP_NOT_FOUND = 404;

    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public PipelineServiceClient(String baseUrl) {
        if (baseUrl.endsWith("/")) {
            this.baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        } else {
            this.baseUrl = baseUrl;
        }
        this.objectMapper = new ObjectMapper();
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * Execute a pipeline by sending a complete request to the Pipeline Service.
     * 
     * @param request the pipeline execution request
     * @return the execution response from the service
     * @throws IOException if there's an error communicating with the service
     */
    public PipelineExecutionResponse executePipeline(PipelineExecutionRequest request) throws IOException {
        if (request == null) {
            throw new IllegalArgumentException("Pipeline execution request cannot be null");
        }
        if (request.getPipelineName() == null || request.getPipelineName().trim().isEmpty()) {
            throw new IllegalArgumentException("Pipeline name cannot be null or empty");
        }
        if (request.getPipelineDescription() == null) {
            throw new IllegalArgumentException("Pipeline description cannot be null");
        }
        if (request.getJobs() == null) {
            throw new IllegalArgumentException("Jobs list cannot be null");
        }
        if (request.getWorkingDirectory() == null || request.getWorkingDirectory().trim().isEmpty()) {
            throw new IllegalArgumentException("Working directory cannot be null or empty");
        }
        
        logger.info("Sending pipeline execution request to service: {} from directory: {}", 
                request.getPipelineName(), request.getWorkingDirectory());

        String requestBody = objectMapper.writeValueAsString(request);

        try {
            URL url = URI.create(baseUrl + "/api/pipelines/execute").toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_LONG_MS);
            connection.setDoOutput(true);

            // Send request body
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = requestBody.getBytes("utf-8");
                os.write(input, 0, input.length);
            }

            int responseCode = connection.getResponseCode();

            // Read response
            String responseBody;
            if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            } else {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            }

            if (responseCode == HTTP_OK) {
                return objectMapper.readValue(responseBody, PipelineExecutionResponse.class);
            } else {
                logger.error("Pipeline service returned error status: {}", responseCode);
                throw new IOException("Pipeline service returned error status: " + responseCode +
                        " - " + responseBody);
            }
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            throw new IOException("Request failed", e);
        }
    }

    /**
     * Execute a pipeline by sending job data to the Pipeline Service.
     * This is a backward-compatible overload that creates a PipelineExecutionRequest internally.
     * 
     * @param pipelineName        the name of the pipeline
     * @param pipelineDescription the description of the pipeline
     * @param jobs                the list of jobs to execute
     * @param workingDirectory    the working directory where pipeline is executed
     * @return the execution response from the service
     * @throws IOException if there's an error communicating with the service
     */
    public PipelineExecutionResponse executePipeline(String pipelineName, String pipelineDescription,
            List<JobExecutionRequest> jobs, String workingDirectory) throws IOException {
        PipelineExecutionRequest request = new PipelineExecutionRequest(
                pipelineName, pipelineDescription, jobs, workingDirectory);
        return executePipeline(request);
    }

    /**
     * Get the status of a pipeline execution.
     * 
     * @param executionId the execution ID
     * @return the execution status
     * @throws IOException if there's an error communicating with the service
     */
    public PipelineExecutionResponse getExecutionStatus(String executionId) throws IOException {
        if (executionId == null || executionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Execution ID cannot be null or empty");
        }
        
        logger.debug("Getting execution status for: {}", executionId);

        try {
            URL url = URI.create(baseUrl + "/api/pipelines/" + executionId + "/status").toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_SHORT_MS);

            int responseCode = connection.getResponseCode();

            // Read response
            String responseBody;
            if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            } else {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            }

            if (responseCode == HTTP_OK) {
                return objectMapper.readValue(responseBody, PipelineExecutionResponse.class);
            } else if (responseCode == HTTP_NOT_FOUND) {
                return null; // Execution not found
            } else {
                logger.error("Pipeline service returned error status: {}", responseCode);
                throw new IOException("Pipeline service returned error status: " + responseCode +
                        " - " + responseBody);
            }
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            throw new IOException("Request failed", e);
        }
    }

    /**
     * Get the status of a pipeline execution by pipeline name and run number.
     * 
     * @param pipelineName the pipeline name
     * @param runNumber the run number
     * @return the execution status, or null if not found
     * @throws IOException if there's an error communicating with the service
     */
    public PipelineExecutionResponse getExecutionStatusByRunNumber(String pipelineName, Integer runNumber) throws IOException {
        if (pipelineName == null || pipelineName.trim().isEmpty()) {
            throw new IllegalArgumentException("Pipeline name cannot be null or empty");
        }
        if (runNumber == null || runNumber <= 0) {
            throw new IllegalArgumentException("Run number must be positive");
        }
        
        logger.debug("Getting execution status for pipeline: {}, run number: {}", pipelineName, runNumber);

        try {
            URL url = URI.create(baseUrl + "/api/pipelines/" + pipelineName + "/status/" + runNumber).toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_SHORT_MS);

            int responseCode = connection.getResponseCode();

            // Read response
            String responseBody;
            if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            } else {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            }

            if (responseCode == HTTP_OK) {
                return objectMapper.readValue(responseBody, PipelineExecutionResponse.class);
            } else if (responseCode == HTTP_NOT_FOUND) {
                return null; // Execution not found
            } else {
                logger.error("Pipeline service returned error status: {}", responseCode);
                throw new IOException("Pipeline service returned error status: " + responseCode +
                        " - " + responseBody);
            }
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            throw new IOException("Request failed", e);
        }
    }

    /**
     * Get detailed status of a pipeline execution by pipeline name and run number.
     * Returns a hierarchical view with stages and jobs.
     * 
     * @param pipelineName the pipeline name
     * @param runNumber the run number
     * @return the detailed execution status, or null if not found
     * @throws IOException if there's an error communicating with the service
     */
    public DetailedPipelineStatusResponse getDetailedStatusByRunNumber(String pipelineName, Integer runNumber) throws IOException {
        if (pipelineName == null || pipelineName.trim().isEmpty()) {
            throw new IllegalArgumentException("Pipeline name cannot be null or empty");
        }
        if (runNumber == null || runNumber <= 0) {
            throw new IllegalArgumentException("Run number must be positive");
        }
        
        logger.debug("Getting detailed execution status for pipeline: {}, run number: {}", pipelineName, runNumber);

        try {
            URL url = URI.create(baseUrl + "/api/pipelines/" + pipelineName + "/status/" + runNumber + "/detailed").toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_SHORT_MS);

            int responseCode = connection.getResponseCode();

            // Read response
            String responseBody;
            if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            } else {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            }

            if (responseCode == HTTP_OK) {
                return objectMapper.readValue(responseBody, DetailedPipelineStatusResponse.class);
            } else if (responseCode == HTTP_NOT_FOUND) {
                return null; // Execution not found
            } else {
                logger.error("Pipeline service returned error status: {}", responseCode);
                throw new IOException("Pipeline service returned error status: " + responseCode +
                        " - " + responseBody);
            }
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            throw new IOException("Request failed", e);
        }
    }

    /**
     * Get pipeline runs by repository URL.
     * Returns the most recently completed run for each pipeline, or the currently running run if available.
     * 
     * @param repoUrl the git repository URL
     * @return list of detailed pipeline status responses
     * @throws IOException if there's an error communicating with the service
     */
    public List<DetailedPipelineStatusResponse> getPipelineRunsByRepository(String repoUrl) throws IOException {
        if (repoUrl == null || repoUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Repository URL cannot be null or empty");
        }
        
        logger.debug("Getting pipeline runs for repository: {}", repoUrl);

        try {
            // URL encode the repository URL
            String encodedRepo = java.net.URLEncoder.encode(repoUrl, "UTF-8");
            URL url = URI.create(baseUrl + "/api/pipelines/status?repo=" + encodedRepo).toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_SHORT_MS);

            int responseCode = connection.getResponseCode();

            // Read response
            String responseBody;
            if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            } else {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            }

            if (responseCode == HTTP_OK) {
                return objectMapper.readValue(responseBody, 
                        objectMapper.getTypeFactory().constructCollectionType(List.class, DetailedPipelineStatusResponse.class));
            } else {
                logger.error("Pipeline service returned error status: {}", responseCode);
                throw new IOException("Pipeline service returned error status: " + responseCode +
                        " - " + responseBody);
            }
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            throw new IOException("Request failed", e);
        }
    }

    /**
     * Get pipeline runs by pipeline name.
     * For the specified pipeline:
     *   - If there are actively running runs, returns all actively running runs
     *   - If there are no actively running runs, returns the latest completed run
     * 
     * @param pipelineName the pipeline name
     * @return list of detailed pipeline status responses
     * @throws IOException if there's an error communicating with the service
     */
    public List<DetailedPipelineStatusResponse> getPipelineRunsByPipelineName(String pipelineName) throws IOException {
        if (pipelineName == null || pipelineName.trim().isEmpty()) {
            throw new IllegalArgumentException("Pipeline name cannot be null or empty");
        }
        
        logger.debug("Getting pipeline runs for pipeline: {}", pipelineName);

        try {
            // URL encode the pipeline name
            String encodedName = java.net.URLEncoder.encode(pipelineName, "UTF-8");
            URL url = URI.create(baseUrl + "/api/pipelines/status/pipeline?name=" + encodedName).toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_SHORT_MS);

            int responseCode = connection.getResponseCode();

            // Read response
            String responseBody;
            if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            } else {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    responseBody = response.toString();
                }
            }

            if (responseCode == HTTP_OK) {
                return objectMapper.readValue(responseBody, 
                        objectMapper.getTypeFactory().constructCollectionType(List.class, DetailedPipelineStatusResponse.class));
            } else {
                logger.error("Pipeline service returned error status: {}", responseCode);
                throw new IOException("Pipeline service returned error status: " + responseCode +
                        " - " + responseBody);
            }
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            // Re-throw RuntimeException as-is
            throw e;
        } catch (Exception e) {
            throw new IOException("Request failed", e);
        }
    }

    /**
     * Check if the Pipeline Service is healthy.
     * 
     * @return true if the service is healthy, false otherwise
     */
    public boolean isHealthy() {
        // Check if baseUrl is empty or null before attempting to create URI
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            logger.warn("Health check failed: baseUrl is empty or null");
            return false;
        }

        try {
            String healthUrl = baseUrl + "/api/pipelines/health";
            URI uri = URI.create(healthUrl);
            
            // Check if URI is absolute (has scheme)
            if (!uri.isAbsolute()) {
                logger.warn("Health check failed: URI is not absolute: {}", healthUrl);
                return false;
            }
            
            URL url = uri.toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(READ_TIMEOUT_HEALTH_MS);
            connection.setReadTimeout(READ_TIMEOUT_HEALTH_MS);

            int responseCode = connection.getResponseCode();
            return responseCode == HTTP_OK;
        } catch (IllegalArgumentException e) {
            // Handle invalid URI format (e.g., empty URL, relative URI)
            logger.warn("Health check failed: Invalid URI format: {}", e.getMessage());
            return false;
        } catch (RuntimeException e) {
            // Re-throw other RuntimeException as-is
            throw e;
        } catch (Exception e) {
            logger.warn("Health check failed: {}", e.getMessage());
            return false;
        }
    }
}
