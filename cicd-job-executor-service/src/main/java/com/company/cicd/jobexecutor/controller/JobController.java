package com.company.cicd.jobexecutor.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import com.company.cicd.jobexecutor.service.RabbitMQJobProcessor;

import java.util.Map;

/**
 * REST controller for job execution operations.
 */
@RestController
@RequestMapping("/api/jobs")
@CrossOrigin(origins = "*")
@Tag(name = "Job Execution", description = "APIs for executing and managing CI/CD jobs")
public class JobController {

    private static final Logger logger = LoggerFactory.getLogger(JobController.class);

    @Autowired
    private RabbitMQJobProcessor rabbitMQJobProcessor;

    /**
     * Health check endpoint.
     *
     * @return health status
     */
    @Operation(
            summary = "Health check",
            description = "Returns the health status of the job executor service."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Service is healthy",
                    content = @Content(schema = @Schema(implementation = Map.class))
            )
    })
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> health = Map.of(
                "status", "UP",
                "service", "Job Executor Service");
        return ResponseEntity.ok(health);
    }

    /**
     * Clear failure tracking for a pipeline.
     * This endpoint allows Pipeline Service to clear failure tracking state
     * when starting a new pipeline execution.
     *
     * @param pipelineName the pipeline name
     * @return response indicating success or failure
     */
    @Operation(
            summary = "Clear failure tracking for a pipeline",
            description = "Clears the failure tracking state for a specific pipeline. " +
                    "This is typically called by the Pipeline Service when starting a new pipeline execution."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Failure tracking cleared successfully",
                    content = @Content(schema = @Schema(implementation = Map.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(schema = @Schema(implementation = Map.class))
            )
    })
    @PostMapping("/clear-failure-tracking/{pipelineName}")
    public ResponseEntity<Map<String, String>> clearFailureTracking(
            @Parameter(description = "Name of the pipeline to clear failure tracking for", required = true, example = "my-pipeline")
            @PathVariable String pipelineName) {
        try {
            logger.info("Clearing failure tracking for pipeline: {}", pipelineName);
            rabbitMQJobProcessor.clearPipelineFailureTracking(pipelineName);
            
            Map<String, String> response = Map.of(
                    "status", "SUCCESS",
                    "message", "Failure tracking cleared for pipeline: " + pipelineName,
                    "pipelineName", pipelineName);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error clearing failure tracking for pipeline: {}", pipelineName, e);
            Map<String, String> errorResponse = Map.of(
                    "status", "ERROR",
                    "message", "Failed to clear failure tracking: " + e.getMessage(),
                    "pipelineName", pipelineName);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
}
