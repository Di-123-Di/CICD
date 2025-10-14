package com.company.cicd.pipeline.controller;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * REST controller for pipeline execution operations.
 * Provides endpoints for executing pipelines and checking execution status.
 */
@RestController
@RequestMapping("/pipelines")
@CrossOrigin(origins = "*")
public class PipelineController {

    private static final Logger logger = LoggerFactory.getLogger(PipelineController.class);

    private final PipelineExecutionService pipelineExecutionService;

    public PipelineController(PipelineExecutionService pipelineExecutionService) {
        this.pipelineExecutionService = pipelineExecutionService;
    }

    /**
     * Order pipeline jobs for Docker execution.
     * 
     * @param request the pipeline execution request
     * @return the execution response with ordered jobs ready for Docker
     */
    @PostMapping("/execute")
    public ResponseEntity<PipelineExecutionResponse> executePipeline(
            @Valid @RequestBody PipelineExecutionRequest request) {
        
        logger.info("Received pipeline job ordering request: {}", request.getPipelineName());
        
        try {
            PipelineExecutionResponse response = pipelineExecutionService.executePipeline(request);
            logger.info("Pipeline job ordering completed with ID: {}", response.getExecutionId());
            return ResponseEntity.status(HttpStatus.OK).body(response);
            
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid pipeline job ordering request: {}", e.getMessage());
            PipelineExecutionResponse errorResponse = PipelineExecutionResponse.builder()
                    .executionId(null)
                    .status("FAILED")
                    .message("Invalid request: " + e.getMessage())
                    .build();
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
            
        } catch (Exception e) {
            logger.error("Unexpected error during pipeline job ordering", e);
            PipelineExecutionResponse errorResponse = PipelineExecutionResponse.builder()
                    .executionId(null)
                    .status("FAILED")
                    .message("Internal server error: " + e.getMessage())
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Get the status of a pipeline execution.
     * 
     * @param executionId the execution ID
     * @return the execution status
     */
    @GetMapping("/{executionId}/status")
    public ResponseEntity<PipelineExecutionResponse> getExecutionStatus(
            @PathVariable("executionId") String executionId) {
        
        logger.debug("Getting status for execution ID: {}", executionId);
        
        try {
            PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatus(executionId);
            
            if (response == null) {
                logger.warn("Execution not found: {}", executionId);
                PipelineExecutionResponse notFoundResponse = PipelineExecutionResponse.builder()
                        .executionId(executionId)
                        .status("NOT_FOUND")
                        .message("Execution not found")
                        .build();
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(notFoundResponse);
            }
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error getting execution status for ID: {}", executionId, e);
            PipelineExecutionResponse errorResponse = PipelineExecutionResponse.builder()
                    .executionId(executionId)
                    .status("ERROR")
                    .message("Error retrieving status: " + e.getMessage())
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Health check endpoint.
     * 
     * @return health status
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Pipeline Service is running");
    }
}
