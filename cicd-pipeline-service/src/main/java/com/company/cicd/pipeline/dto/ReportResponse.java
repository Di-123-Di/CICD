package com.company.cicd.pipeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Response DTO for report endpoints.
 * Contains the formatted YAML report data.
 */
@Schema(description = "Response model containing pipeline execution report in YAML format")
public class ReportResponse {

    @Schema(description = "Formatted YAML report containing pipeline execution details", example = "pipeline:\n  name: my-pipeline\n  status: SUCCESS")
    @JsonProperty("yaml")
    private String yaml;

    @Schema(description = "Error message if report generation failed", example = "Pipeline not found")
    @JsonProperty("error")
    private String error;

    private ReportResponse(String yaml, String error) {
        this.yaml = yaml;
        this.error = error;
    }

    /**
     * Creates a successful report response.
     * 
     * @param yaml the formatted YAML report
     * @return the report response
     */
    public static ReportResponse success(String yaml) {
        return new ReportResponse(yaml, null);
    }

    /**
     * Creates an error report response.
     * 
     * @param error the error message
     * @return the report response
     */
    public static ReportResponse error(String error) {
        return new ReportResponse(null, error);
    }

    public String getYaml() {
        return yaml;
    }

    public void setYaml(String yaml) {
        this.yaml = yaml;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public boolean isSuccess() {
        return error == null;
    }
}
