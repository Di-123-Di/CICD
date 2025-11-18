package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Response DTO for job log MINIO links.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LogLinksResponse {

    private String logLocation;
    private String stdoutUrl;
    private String stderrUrl;
    private String error;

    public LogLinksResponse() {
    }

    public LogLinksResponse(String logLocation, String stdoutUrl, String stderrUrl) {
        this.logLocation = logLocation;
        this.stdoutUrl = stdoutUrl;
        this.stderrUrl = stderrUrl;
    }

    public static LogLinksResponse error(String errorMessage) {
        LogLinksResponse response = new LogLinksResponse();
        response.error = errorMessage;
        return response;
    }

    public String getLogLocation() {
        return logLocation;
    }

    public void setLogLocation(String logLocation) {
        this.logLocation = logLocation;
    }

    public String getStdoutUrl() {
        return stdoutUrl;
    }

    public void setStdoutUrl(String stdoutUrl) {
        this.stdoutUrl = stdoutUrl;
    }

    public String getStderrUrl() {
        return stderrUrl;
    }

    public void setStderrUrl(String stderrUrl) {
        this.stderrUrl = stderrUrl;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }
}
