package com.company.cicd.cli.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;

/**
 * Service for generating reports on pipeline executions.
 * This service makes HTTP requests to the pipeline service to fetch report
 * data.
 */
public class ReportService {

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final int HTTP_SUCCESS_MIN = 200;
    private static final int HTTP_SUCCESS_MAX = 300;

    private final ObjectMapper objectMapper;
    private final String pipelineServiceUrl;

    /**
     * Default constructor.
     */
    public ReportService() {
        this.objectMapper = new ObjectMapper();
        this.pipelineServiceUrl = "http://localhost:8080/api/pipelines";
    }

    /**
     * Constructor for dependency injection (useful for testing).
     *
     * @param objectMapper       the object mapper for JSON parsing
     * @param pipelineServiceUrl the URL of the pipeline service
     */
    public ReportService(ObjectMapper objectMapper, String pipelineServiceUrl) {
        this.objectMapper = objectMapper.copy();
        this.pipelineServiceUrl = pipelineServiceUrl;
    }

    /**
     * Gets a report for all runs of a pipeline.
     *
     * @param pipelineName the name of the pipeline
     * @return the formatted YAML report
     * @throws Exception if there's an error fetching data
     */
    public String getPipelineReport(String pipelineName) throws Exception {
        try {
            String url = pipelineServiceUrl + "/" + pipelineName + "/report";
            String response = makeHttpRequest(url);

            JsonNode jsonNode = objectMapper.readTree(response);
            if (jsonNode.has("error")) {
                throw new IllegalArgumentException(jsonNode.get("error").asText());
            }

            return jsonNode.get("yaml").asText();

        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("Not found (404)")) {
                // Prefer backend message if present; otherwise use a clear default
                if (e.getMessage().contains("Pipeline doesn't exist") || e.getMessage().contains("pipeline doesn't exist")) {
                    throw new IllegalArgumentException("Pipeline doesn't exist: " + pipelineName);
                }
                throw new IllegalArgumentException("Pipeline doesn't exist: " + pipelineName);
            }
            throw new IllegalStateException(
                    "Pipeline service is not available. Please ensure the pipeline service is running on "
                            + pipelineServiceUrl);
        }
    }

    /**
     * Gets a report for a specific run of a pipeline.
     *
     * @param pipelineName the name of the pipeline
     * @param runNo        the run number
     * @return the formatted YAML report
     * @throws Exception if there's an error fetching data
     */
    public String getRunReport(String pipelineName, Integer runNo) throws Exception {
        try {
            String url = pipelineServiceUrl + "/" + pipelineName + "/report/" + runNo;
            String response = makeHttpRequest(url);

            JsonNode jsonNode = objectMapper.readTree(response);
            if (jsonNode.has("error")) {
                throw new IllegalArgumentException(jsonNode.get("error").asText());
            }

            return jsonNode.get("yaml").asText();

        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("Not found (404)")) {
                if (e.getMessage().contains("Run number doesn't exist")) {
                    throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
                }
                // Default to run missing for this endpoint
                throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
            }
            throw new IllegalStateException(
                    "Pipeline service is not available. Please ensure the pipeline service is running on "
                            + pipelineServiceUrl);
        }
    }

    /**
     * Gets a report for a specific stage of a pipeline run.
     *
     * @param pipelineName the name of the pipeline
     * @param runNo        the run number
     * @param stageName    the stage name
     * @return the formatted YAML report
     * @throws Exception if there's an error fetching data
     */
    public String getStageReport(String pipelineName, Integer runNo, String stageName) throws Exception {
        try {
            String url = pipelineServiceUrl + "/" + pipelineName + "/report/" + runNo + "/" + stageName;
            String response = makeHttpRequest(url);

            JsonNode jsonNode = objectMapper.readTree(response);
            if (jsonNode.has("error")) {
                throw new IllegalArgumentException(jsonNode.get("error").asText());
            }

            return jsonNode.get("yaml").asText();

        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("Not found (404)")) {
                String msg = e.getMessage();
                if (msg.contains("No stage found") || msg.contains("stage")) {
                    throw new IllegalArgumentException("No stage found: " + stageName + " in pipeline: " + pipelineName + ", run: " + runNo);
                }
                if (msg.contains("Run number doesn't exist")) {
                    throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
                }
                // Fallback if backend body not informative
                throw new IllegalArgumentException("No stage found: " + stageName + " in pipeline: " + pipelineName + ", run: " + runNo);
            }
            throw new IllegalStateException(
                    "Pipeline service is not available. Please ensure the pipeline service is running on "
                            + pipelineServiceUrl);
        }
    }

    /**
     * Gets a report for a specific job of a stage in a pipeline run.
     *
     * @param pipelineName the name of the pipeline
     * @param runNo        the run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @return the formatted YAML report
     * @throws Exception if there's an error fetching data
     */
    public String getJobReport(String pipelineName, Integer runNo, String stageName, String jobName) throws Exception {
        try {
            String url = pipelineServiceUrl + "/" + pipelineName + "/report/" + runNo + "/" + stageName + "/" + jobName;
            String response = makeHttpRequest(url);

            JsonNode jsonNode = objectMapper.readTree(response);
            if (jsonNode.has("error")) {
                throw new IllegalArgumentException(jsonNode.get("error").asText());
            }

            return jsonNode.get("yaml").asText();

        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("Not found (404)")) {
                String msg = e.getMessage();
                if (msg.contains("No job found") || msg.contains("job")) {
                    throw new IllegalArgumentException("No job found: " + jobName + " in stage: " + stageName + " of pipeline: " + pipelineName + ", run: " + runNo);
                }
                if (msg.contains("No stage found")) {
                    throw new IllegalArgumentException("No stage found: " + stageName + " in pipeline: " + pipelineName + ", run: " + runNo);
                }
                if (msg.contains("Run number doesn't exist")) {
                    throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
                }
                // Fallback to job not found for this endpoint
                throw new IllegalArgumentException("No job found: " + jobName + " in stage: " + stageName + " of pipeline: " + pipelineName + ", run: " + runNo);
            }
            throw new IllegalStateException(
                    "Pipeline service is not available. Please ensure the pipeline service is running on "
                            + pipelineServiceUrl);
        }
    }

    /**
     * Makes an HTTP GET request to the specified URL.
     *
     * @param urlString the URL to request
     * @return the response body as a string
     * @throws IOException if there's an error making the request
     */
    private String makeHttpRequest(String urlString) throws IOException {
        URL url = URI.create(urlString).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/json");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);

        int responseCode = connection.getResponseCode();

        // Read response
        String responseBody;
        if (responseCode >= HTTP_SUCCESS_MIN && responseCode < HTTP_SUCCESS_MAX) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine).append("\n");
                }
                responseBody = response.toString().trim();
            }
        } else {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine).append("\n");
                }
                responseBody = response.toString().trim();
            }

            if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                // include response body so callers can map specific not-found reasons
                throw new IOException("Not found (404): " + responseBody);
            } else {
                throw new IOException("HTTP error " + responseCode + ": " + responseBody);
            }
        }

        return responseBody;
    }
}