package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import com.company.cicd.pipeline.dto.LogLinksResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Service for retrieving job log MINIO links.
 */
@Service
public class LogService {

    private final PipelineExecutionRepository pipelineExecutionRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobExecutionRepository jobExecutionRepository;

    @Value("${minio.endpoint:http://minio:9000}")
    private String minioEndpoint;

    @Value("${minio.bucket:cicd-logs}")
    private String minioBucket;

    @Autowired
    public LogService(PipelineExecutionRepository pipelineExecutionRepository,
            StageExecutionRepository stageExecutionRepository,
            JobExecutionRepository jobExecutionRepository) {
        this.pipelineExecutionRepository = pipelineExecutionRepository;
        this.stageExecutionRepository = stageExecutionRepository;
        this.jobExecutionRepository = jobExecutionRepository;
    }

    /**
     * Gets MINIO log links for a specific job.
     *
     * @param pipelineName the pipeline name
     * @param runNo        the run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @return LogLinksResponse with MINIO URLs
     * @throws IllegalArgumentException if job doesn't exist or logs not available
     */
    public LogLinksResponse getJobLogLinks(String pipelineName, Integer runNo, String stageName, String jobName)
            throws IllegalArgumentException {
        // Find pipeline execution
        Optional<PipelineExecution> executionOpt = pipelineExecutionRepository
                .findByPipelineNameAndRunNo(pipelineName, runNo);

        if (executionOpt.isEmpty()) {
            throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
        }

        PipelineExecution execution = executionOpt.get();

        // Find stage execution
        Optional<StageExecution> stageOpt = stageExecutionRepository
                .findByPipelineExecutionAndStageName(execution, stageName);

        if (stageOpt.isEmpty()) {
            throw new IllegalArgumentException(
                    "No stage found: " + stageName + " in pipeline: " + pipelineName + ", run: " + runNo);
        }

        StageExecution stage = stageOpt.get();

        // Find job execution
        Optional<JobExecution> jobOpt = jobExecutionRepository
                .findByStageExecutionAndJobName(stage, jobName);

        if (jobOpt.isEmpty()) {
            throw new IllegalArgumentException("Job not found: " + jobName + " in stage: " + stageName
                    + " of pipeline: " + pipelineName + ", run: " + runNo);
        }

        JobExecution job = jobOpt.get();

        // Check if log_location exists
        String logLocation = job.getLogLocation();
        if (logLocation == null || logLocation.trim().isEmpty()) {
            throw new IllegalArgumentException("Logs not available for this job");
        }

        // Generate MINIO URLs
        // logLocation format: logs/{pipelineName}/{runNo}/{stageName}/{jobName}/
        String stdoutUrl = buildMinioUrl(logLocation, "stdout.log");
        String stderrUrl = buildMinioUrl(logLocation, "stderr.log");

        return new LogLinksResponse(logLocation, stdoutUrl, stderrUrl);
    }

    /**
     * Builds a MINIO URL from log location and filename.
     *
     * @param logLocation the log location path (e.g.,
     *                    "logs/pipelineName/runNo/stageName/jobName/")
     * @param filename    the filename (e.g., "stdout.log" or "stderr.log")
     * @return the complete MINIO URL
     */
    private String buildMinioUrl(String logLocation, String filename) {
        // Remove trailing slash if present
        String cleanLocation = logLocation.endsWith("/") ? logLocation.substring(0, logLocation.length() - 1)
                : logLocation;

        // Build URL: {MINIO_ENDPOINT}/{BUCKET}/{logLocation}/{filename}
        return String.format("%s/%s/%s/%s", minioEndpoint, minioBucket, cleanLocation, filename);
    }
}
