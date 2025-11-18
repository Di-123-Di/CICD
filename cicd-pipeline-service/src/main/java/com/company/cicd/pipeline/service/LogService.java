package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import com.company.cicd.pipeline.dto.LogLinksResponse;
import org.springframework.beans.factory.annotation.Autowired;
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

        // logLocation now stores the full URL to stdout.log
        // Extract the path prefix to build stderr URL
        String stdoutUrl = logLocation;
        String stderrUrl = buildStderrUrl(logLocation);

        return new LogLinksResponse(logLocation, stdoutUrl, stderrUrl);
    }

    /**
     * Builds the stderr URL from the stdout URL.
     * The log_location in database stores the full URL to stdout.log.
     * This method replaces "stdout.log" with "stderr.log" to get the stderr URL.
     *
     * @param stdoutUrl the full URL to stdout.log
     * @return the full URL to stderr.log
     */
    private String buildStderrUrl(String stdoutUrl) {
        if (stdoutUrl == null || stdoutUrl.trim().isEmpty()) {
            return null;
        }
        
        // Replace "stdout.log" with "stderr.log" in the URL
        if (stdoutUrl.endsWith("stdout.log")) {
            return stdoutUrl.substring(0, stdoutUrl.length() - "stdout.log".length()) + "stderr.log";
        }
        
        // Fallback: if URL format is unexpected, try to build from path
        // This handles edge cases where URL might be in different format
        return stdoutUrl.replace("stdout.log", "stderr.log");
    }
}
