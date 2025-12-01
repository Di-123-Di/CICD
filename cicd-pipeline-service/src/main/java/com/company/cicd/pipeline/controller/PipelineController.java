package com.company.cicd.pipeline.controller;

import com.company.cicd.pipeline.dto.PipelineExecutionRequest;
import com.company.cicd.pipeline.dto.PipelineExecutionResponse;
import com.company.cicd.pipeline.dto.ReportResponse;
import com.company.cicd.pipeline.dto.DetailedPipelineStatusResponse;
import com.company.cicd.pipeline.dto.LogLinksResponse;
import com.company.cicd.pipeline.service.PipelineExecutionService;
import com.company.cicd.pipeline.service.ReportService;
import com.company.cicd.pipeline.service.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * REST controller for pipeline execution operations.
 * Provides endpoints for executing pipelines and checking execution status.
 */
@RestController
@RequestMapping("/pipelines")
@CrossOrigin(origins = "*")
@Tag(name = "Pipeline Execution", description = "APIs for executing and managing CI/CD pipelines")
public class PipelineController {

    private static final Logger logger = LoggerFactory.getLogger(PipelineController.class);

    private final PipelineExecutionService pipelineExecutionService;
    private final ReportService reportService;
    private final LogService logService;

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("EI_EXPOSE_REP2")
    public PipelineController(PipelineExecutionService pipelineExecutionService, ReportService reportService,
            LogService logService) {
        this.pipelineExecutionService = pipelineExecutionService;
        this.reportService = reportService;
        this.logService = logService;
    }

    /**
     * Order pipeline jobs for Docker execution.
     * 
     * @param request the pipeline execution request
     * @return the execution response with ordered jobs ready for Docker
     */
    @Operation(
            summary = "Execute a pipeline",
            description = "Initiates the execution of a CI/CD pipeline. The pipeline jobs will be ordered and executed sequentially based on their dependencies."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pipeline execution started successfully",
                    content = @Content(schema = @Schema(implementation = PipelineExecutionResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request (missing required fields, invalid pipeline configuration, etc.)",
                    content = @Content(schema = @Schema(implementation = PipelineExecutionResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(schema = @Schema(implementation = PipelineExecutionResponse.class))
            )
    })
    @PostMapping("/execute")
    public ResponseEntity<PipelineExecutionResponse> executePipeline(
            @Parameter(description = "Pipeline execution request containing pipeline definition, jobs, stages, and execution parameters", required = true)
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
    @Operation(
            summary = "Get pipeline execution status by execution ID",
            description = "Retrieves the current status of a pipeline execution using its unique execution ID."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Execution status retrieved successfully",
                    content = @Content(schema = @Schema(implementation = PipelineExecutionResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Execution not found",
                    content = @Content(schema = @Schema(implementation = PipelineExecutionResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(schema = @Schema(implementation = PipelineExecutionResponse.class))
            )
    })
    @GetMapping("/{executionId}/status")
    public ResponseEntity<PipelineExecutionResponse> getExecutionStatus(
            @Parameter(description = "Unique execution ID", required = true, example = "exec-123")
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
     * Get the status of a pipeline execution by pipeline name and run number.
     * 
     * @param pipelineName the pipeline name
     * @param runNumber    the run number
     * @return the execution status
     */
    @GetMapping("/{pipelineName}/status/{runNumber}")
    public ResponseEntity<PipelineExecutionResponse> getExecutionStatusByRunNumber(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName,
            @Parameter(description = "Run number of the pipeline execution", required = true, example = "1")
            @PathVariable("runNumber") Integer runNumber) {

        logger.debug("Getting status for pipeline: {}, run number: {}", pipelineName, runNumber);

        try {
            PipelineExecutionResponse response = pipelineExecutionService.getExecutionStatusByRunNumber(pipelineName,
                    runNumber);

            if (response == null) {
                logger.warn("Execution not found: {} - {}", pipelineName, runNumber);
                PipelineExecutionResponse notFoundResponse = PipelineExecutionResponse.builder()
                        .status("NOT_FOUND")
                        .message("Execution not found for pipeline: " + pipelineName + ", run number: " + runNumber)
                        .pipelineName(pipelineName)
                        .runNumber(runNumber)
                        .build();
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(notFoundResponse);
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error getting execution status for pipeline: {}, run number: {}", pipelineName, runNumber, e);
            PipelineExecutionResponse errorResponse = PipelineExecutionResponse.builder()
                    .status("ERROR")
                    .message("Error retrieving status: " + e.getMessage())
                    .pipelineName(pipelineName)
                    .runNumber(runNumber)
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Get report for all runs of a pipeline.
     * 
     * @param pipelineName the pipeline name
     * @return the pipeline report
     */
    @Operation(
            summary = "Get pipeline report",
            description = "Retrieves a comprehensive report for all runs of a specific pipeline, including execution history, statistics, and results."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Pipeline report retrieved successfully",
                    content = @Content(schema = @Schema(implementation = ReportResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Pipeline not found",
                    content = @Content(schema = @Schema(implementation = ReportResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(schema = @Schema(implementation = ReportResponse.class))
            )
    })
    @GetMapping("/{pipelineName}/report")
    public ResponseEntity<ReportResponse> getPipelineReport(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName) {

        logger.debug("Getting pipeline report for: {}", pipelineName);

        try {
            ReportResponse response = reportService.getPipelineReport(pipelineName);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.warn("Pipeline not found: {}", pipelineName);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ReportResponse.error("Pipeline not found: " + pipelineName));

        } catch (Exception e) {
            logger.error("Error getting pipeline report for: {}", pipelineName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ReportResponse.error("Error retrieving report: " + e.getMessage()));
        }
    }

    /**
     * Get report for a specific run of a pipeline.
     * 
     * @param pipelineName the pipeline name
     * @param runNo        the run number
     * @return the run report
     */
    @GetMapping("/{pipelineName}/report/{runNo}")
    public ResponseEntity<ReportResponse> getRunReport(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName,
            @Parameter(description = "Run number of the pipeline execution", required = true, example = "1")
            @PathVariable("runNo") Integer runNo) {

        logger.debug("Getting run report for pipeline: {}, run: {}", pipelineName, runNo);

        try {
            ReportResponse response = reportService.getRunReport(pipelineName, runNo);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.warn("Run not found: {} - {}", pipelineName, runNo);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ReportResponse.error("Run not found: " + pipelineName + " - " + runNo));

        } catch (Exception e) {
            logger.error("Error getting run report for: {} - {}", pipelineName, runNo, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ReportResponse.error("Error retrieving report: " + e.getMessage()));
        }
    }

    /**
     * Get report for a specific stage of a pipeline run.
     * 
     * @param pipelineName the pipeline name
     * @param runNo        the run number
     * @param stageName    the stage name
     * @return the stage report
     */
    @GetMapping("/{pipelineName}/report/{runNo}/{stageName}")
    public ResponseEntity<ReportResponse> getStageReport(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName,
            @Parameter(description = "Run number of the pipeline execution", required = true, example = "1")
            @PathVariable("runNo") Integer runNo,
            @Parameter(description = "Name of the stage", required = true, example = "build")
            @PathVariable("stageName") String stageName) {

        logger.debug("Getting stage report for pipeline: {}, run: {}, stage: {}", pipelineName, runNo, stageName);

        try {
            ReportResponse response = reportService.getStageReport(pipelineName, runNo, stageName);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.warn("Stage not found: {} - {} - {}", pipelineName, runNo, stageName);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ReportResponse.error("Stage not found: " + pipelineName + " - " + runNo + " - " + stageName));

        } catch (Exception e) {
            logger.error("Error getting stage report for: {} - {} - {}", pipelineName, runNo, stageName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ReportResponse.error("Error retrieving report: " + e.getMessage()));
        }
    }

    /**
     * Get report for a specific job of a stage in a pipeline run.
     * 
     * @param pipelineName the pipeline name
     * @param runNo        the run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @return the job report
     */
    @GetMapping("/{pipelineName}/report/{runNo}/{stageName}/{jobName}")
    public ResponseEntity<ReportResponse> getJobReport(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName,
            @Parameter(description = "Run number of the pipeline execution", required = true, example = "1")
            @PathVariable("runNo") Integer runNo,
            @Parameter(description = "Name of the stage", required = true, example = "build")
            @PathVariable("stageName") String stageName,
            @Parameter(description = "Name of the job", required = true, example = "compile")
            @PathVariable("jobName") String jobName) {

        logger.debug("Getting job report for pipeline: {}, run: {}, stage: {}, job: {}",
                pipelineName, runNo, stageName, jobName);

        try {
            ReportResponse response = reportService.getJobReport(pipelineName, runNo, stageName, jobName);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.warn("Job not found: {} - {} - {} - {}", pipelineName, runNo, stageName, jobName);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ReportResponse.error(
                            "Job not found: " + pipelineName + " - " + runNo + " - " + stageName + " - " + jobName));

        } catch (Exception e) {
            logger.error("Error getting job report for: {} - {} - {} - {}", pipelineName, runNo, stageName, jobName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ReportResponse.error("Error retrieving report: " + e.getMessage()));
        }
    }

    /**
     * Get MINIO log links for a specific job.
     * 
     * @param pipelineName the pipeline name
     * @param runNo        the run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @return the log links response with MINIO URLs
     */
    @GetMapping("/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs")
    public ResponseEntity<LogLinksResponse> getJobLogs(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName,
            @Parameter(description = "Run number of the pipeline execution", required = true, example = "1")
            @PathVariable("runNo") Integer runNo,
            @Parameter(description = "Name of the stage", required = true, example = "build")
            @PathVariable("stageName") String stageName,
            @Parameter(description = "Name of the job", required = true, example = "compile")
            @PathVariable("jobName") String jobName) {

        logger.debug("Getting log links for pipeline: {}, run: {}, stage: {}, job: {}",
                pipelineName, runNo, stageName, jobName);

        try {
            LogLinksResponse response = logService.getJobLogLinks(pipelineName, runNo, stageName, jobName);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            String errorMessage = e.getMessage();
            logger.warn("Error getting log links: {} - {} - {} - {}: {}",
                    pipelineName, runNo, stageName, jobName, errorMessage);

            // Determine appropriate status code based on error message
            HttpStatus status;
            if (errorMessage.contains("Job not found")) {
                status = HttpStatus.NOT_FOUND;
            } else if (errorMessage.contains("Logs not available")) {
                status = HttpStatus.NOT_FOUND;
            } else if (errorMessage.contains("Run number doesn't exist") ||
                    errorMessage.contains("No stage found")) {
                status = HttpStatus.NOT_FOUND;
            } else {
                status = HttpStatus.BAD_REQUEST;
            }

            return ResponseEntity.status(status)
                    .body(LogLinksResponse.error(errorMessage));

        } catch (Exception e) {
            logger.error("Error getting log links for: {} - {} - {} - {}",
                    pipelineName, runNo, stageName, jobName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(LogLinksResponse.error("Internal server error: " + e.getMessage()));
        }
    }

    /**
     * Get detailed status of a pipeline execution by pipeline name and run number.
     * Returns a hierarchical view with stages and jobs.
     * 
     * @param pipelineName the pipeline name
     * @param runNumber    the run number
     * @return the detailed execution status
     */
    @GetMapping("/{pipelineName}/status/{runNumber}/detailed")
    public ResponseEntity<DetailedPipelineStatusResponse> getDetailedStatusByRunNumber(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @PathVariable("pipelineName") String pipelineName,
            @Parameter(description = "Run number of the pipeline execution", required = true, example = "1")
            @PathVariable("runNumber") Integer runNumber) {

        logger.debug("Getting detailed status for pipeline: {}, run number: {}", pipelineName, runNumber);

        try {
            DetailedPipelineStatusResponse response = pipelineExecutionService
                    .getDetailedStatusByRunNumber(pipelineName, runNumber);

            if (response == null) {
                logger.warn("Execution not found: {} - {}", pipelineName, runNumber);
                DetailedPipelineStatusResponse notFoundResponse = new DetailedPipelineStatusResponse();
                notFoundResponse.setPipelineName(pipelineName);
                notFoundResponse.setRunNumber(runNumber);
                notFoundResponse.setStatus("NOT_FOUND");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(notFoundResponse);
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error getting detailed status for pipeline: {}, run number: {}", pipelineName, runNumber, e);
            DetailedPipelineStatusResponse errorResponse = new DetailedPipelineStatusResponse();
            errorResponse.setPipelineName(pipelineName);
            errorResponse.setRunNumber(runNumber);
            errorResponse.setStatus("ERROR");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Get pipeline runs by repository URL.
     * For each pipeline in the repository:
     * - If there are actively running runs, returns all actively running runs
     * - If there are no actively running runs, returns the latest completed run
     * 
     * @param repo the git repository URL (query parameter)
     * @return list of detailed pipeline status responses
     */
    @GetMapping("/status")
    public ResponseEntity<List<DetailedPipelineStatusResponse>> getPipelineRunsByRepository(
            @Parameter(description = "Git repository URL", required = true, example = "https://github.com/company/repo.git")
            @RequestParam("repo") String repo) {

        logger.debug("Getting pipeline runs for repository: {}", repo);

        try {
            if (repo == null || repo.trim().isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new java.util.ArrayList<>());
            }

            List<DetailedPipelineStatusResponse> responses = pipelineExecutionService.getPipelineRunsByRepository(repo);
            return ResponseEntity.ok(responses);

        } catch (Exception e) {
            logger.error("Error getting pipeline runs for repository: {}", repo, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new java.util.ArrayList<>());
        }
    }

    /**
     * Get pipeline runs by pipeline name.
     * For the specified pipeline:
     * - If there are actively running runs, returns all actively running runs
     * - If there are no actively running runs, returns the latest completed run
     * 
     * @param pipelineName the pipeline name (query parameter)
     * @return list of detailed pipeline status responses
     */
    @GetMapping("/status/pipeline")
    public ResponseEntity<List<DetailedPipelineStatusResponse>> getPipelineRunsByPipelineName(
            @Parameter(description = "Name of the pipeline", required = true, example = "my-pipeline")
            @RequestParam("name") String pipelineName) {

        logger.debug("Getting pipeline runs for pipeline: {}", pipelineName);

        try {
            if (pipelineName == null || pipelineName.trim().isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new java.util.ArrayList<>());
            }

            List<DetailedPipelineStatusResponse> responses = pipelineExecutionService
                    .getPipelineRunsByPipelineName(pipelineName);
            return ResponseEntity.ok(responses);

        } catch (Exception e) {
            logger.error("Error getting pipeline runs for pipeline: {}", pipelineName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new java.util.ArrayList<>());
        }
    }

    /**
     * Health check endpoint.
     * 
     * @return health status
     */
    @Operation(
            summary = "Health check",
            description = "Returns the health status of the pipeline service."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Service is healthy",
                    content = @Content(schema = @Schema(implementation = String.class))
            )
    })
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Pipeline Service is running");
    }
}