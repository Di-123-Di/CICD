package com.company.cicd.pipeline.service;

import com.company.cicd.database.entity.ExecutionStatus;
import com.company.cicd.database.entity.JobExecution;
import com.company.cicd.database.entity.PipelineExecution;
import com.company.cicd.database.entity.StageExecution;
import com.company.cicd.database.repository.JobExecutionRepository;
import com.company.cicd.database.repository.PipelineExecutionRepository;
import com.company.cicd.database.repository.StageExecutionRepository;
import com.company.cicd.pipeline.dto.ReportResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service for generating reports on pipeline executions.
 * This service fetches data from the database and formats it for the CLI.
 */
@Service
public class ReportService {

    private final PipelineExecutionRepository pipelineExecutionRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobExecutionRepository jobExecutionRepository;

    @Autowired
    public ReportService(PipelineExecutionRepository pipelineExecutionRepository,
            StageExecutionRepository stageExecutionRepository,
            JobExecutionRepository jobExecutionRepository) {
        this.pipelineExecutionRepository = pipelineExecutionRepository;
        this.stageExecutionRepository = stageExecutionRepository;
        this.jobExecutionRepository = jobExecutionRepository;
    }

    /**
     * Gets a report for all runs of a pipeline.
     *
     * @param pipelineName the name of the pipeline
     * @return the pipeline report response
     * @throws Exception if there's an error fetching data
     */
    public ReportResponse getPipelineReport(String pipelineName) throws Exception {
        List<PipelineExecution> executions = pipelineExecutionRepository
                .findByPipelineNameOrderByRunNoDesc(pipelineName);

        if (executions.isEmpty()) {
            throw new IllegalArgumentException("No executions found for pipeline: " + pipelineName);
        }

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  runs:\n");

        for (PipelineExecution execution : executions) {
            yaml.append("      - run-no: ").append(execution.getRunNo()).append("\n");
            yaml.append("        status: ").append(execution.getStatus().toString().toLowerCase()).append("\n");
            yaml.append("        git-repo: ").append(execution.getGitRepo()).append("\n");
            yaml.append("        git-branch: ").append(execution.getGitBranch()).append("\n");
            yaml.append("        git-hash: ").append(execution.getGitHash()).append("\n");
            yaml.append("        start: ").append(formatDateTime(execution.getStartTime())).append("\n");
            yaml.append("        end: ").append(formatDateTime(execution.getEndTime())).append("\n");
        }

        return ReportResponse.success(yaml.toString());
    }

    /**
     * Gets a report for a specific run of a pipeline.
     *
     * @param pipelineName the name of the pipeline
     * @param runNo        the run number
     * @return the run report response
     * @throws Exception if there's an error fetching data
     */
    public ReportResponse getRunReport(String pipelineName, Integer runNo) throws Exception {
        Optional<PipelineExecution> executionOpt = pipelineExecutionRepository
                .findByPipelineNameAndRunNo(pipelineName, runNo);

        if (executionOpt.isEmpty()) {
            throw new IllegalArgumentException("No execution found for pipeline: " + pipelineName + ", run: " + runNo);
        }

        PipelineExecution execution = executionOpt.get();
        List<StageExecution> stages = stageExecutionRepository
                .findByPipelineExecutionOrderByStartTime(execution);

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  run-no: ").append(runNo).append("\n");
        yaml.append("  status: ").append(execution.getStatus().toString().toLowerCase()).append("\n");
        yaml.append("  start: ").append(formatDateTime(execution.getStartTime())).append("\n");
        yaml.append("  end: ").append(formatDateTime(execution.getEndTime())).append("\n");
        yaml.append("  stages:\n");

        for (StageExecution stage : stages) {
            yaml.append("     - name: ").append(stage.getStageName()).append("\n");
            yaml.append("       status: ").append(stage.getStatus().toString().toLowerCase()).append("\n");
            yaml.append("       start: ").append(formatDateTime(stage.getStartTime())).append("\n");
            yaml.append("       end: ").append(formatDateTime(stage.getEndTime())).append("\n");
        }

        return ReportResponse.success(yaml.toString());
    }

    /**
     * Gets a report for a specific stage of a pipeline run.
     *
     * @param pipelineName the name of the pipeline
     * @param runNo        the run number
     * @param stageName    the stage name
     * @return the stage report response
     * @throws Exception if there's an error fetching data
     */
    public ReportResponse getStageReport(String pipelineName, Integer runNo, String stageName) throws Exception {
        Optional<PipelineExecution> executionOpt = pipelineExecutionRepository
                .findByPipelineNameAndRunNo(pipelineName, runNo);

        if (executionOpt.isEmpty()) {
            throw new IllegalArgumentException("No execution found for pipeline: " + pipelineName + ", run: " + runNo);
        }

        PipelineExecution execution = executionOpt.get();
        Optional<StageExecution> stageOpt = stageExecutionRepository
                .findByPipelineExecutionAndStageName(execution, stageName);

        if (stageOpt.isEmpty()) {
            throw new IllegalArgumentException(
                    "No stage found: " + stageName + " in pipeline: " + pipelineName + ", run: " + runNo);
        }

        StageExecution stage = stageOpt.get();
        List<JobExecution> jobs = jobExecutionRepository
                .findByStageExecutionOrderByStartTime(stage);

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  run-no: ").append(runNo).append("\n");
        yaml.append("  status: ").append(execution.getStatus().toString().toLowerCase()).append("\n");
        yaml.append("  start: ").append(formatDateTime(execution.getStartTime())).append("\n");
        yaml.append("  end: ").append(formatDateTime(execution.getEndTime())).append("\n");
        yaml.append("  stage:\n");
        yaml.append("    - name: ").append(stageName).append("\n");
        yaml.append("      status: ").append(stage.getStatus().toString().toLowerCase()).append("\n");
        yaml.append("      start: ").append(formatDateTime(stage.getStartTime())).append("\n");
        yaml.append("      end: ").append(formatDateTime(stage.getEndTime())).append("\n");
        yaml.append("      jobs:\n");

        for (JobExecution job : jobs) {
            yaml.append("        - name: ").append(job.getJobName()).append("\n");
            yaml.append("          status: ").append(job.getStatus().toString().toLowerCase()).append("\n");
            yaml.append("          start: ").append(formatDateTime(job.getStartTime())).append("\n");
            yaml.append("          end: ").append(formatDateTime(job.getEndTime())).append("\n");
        }

        return ReportResponse.success(yaml.toString());
    }

    /**
     * Gets a report for a specific job of a stage in a pipeline run.
     *
     * @param pipelineName the name of the pipeline
     * @param runNo        the run number
     * @param stageName    the stage name
     * @param jobName      the job name
     * @return the job report response
     * @throws Exception if there's an error fetching data
     */
    public ReportResponse getJobReport(String pipelineName, Integer runNo, String stageName, String jobName)
            throws Exception {
        Optional<PipelineExecution> executionOpt = pipelineExecutionRepository
                .findByPipelineNameAndRunNo(pipelineName, runNo);

        if (executionOpt.isEmpty()) {
            throw new IllegalArgumentException("No execution found for pipeline: " + pipelineName + ", run: " + runNo);
        }

        PipelineExecution execution = executionOpt.get();
        Optional<StageExecution> stageOpt = stageExecutionRepository
                .findByPipelineExecutionAndStageName(execution, stageName);

        if (stageOpt.isEmpty()) {
            throw new IllegalArgumentException(
                    "No stage found: " + stageName + " in pipeline: " + pipelineName + ", run: " + runNo);
        }

        StageExecution stage = stageOpt.get();
        Optional<JobExecution> jobOpt = jobExecutionRepository
                .findByStageExecutionAndJobName(stage, jobName);

        if (jobOpt.isEmpty()) {
            throw new IllegalArgumentException("No job found: " + jobName + " in stage: " + stageName + " of pipeline: "
                    + pipelineName + ", run: " + runNo);
        }

        JobExecution job = jobOpt.get();

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  run-no: ").append(runNo).append("\n");
        yaml.append("  status: ").append(execution.getStatus().toString().toLowerCase()).append("\n");
        yaml.append("  start: ").append(formatDateTime(execution.getStartTime())).append("\n");
        yaml.append("  end: ").append(formatDateTime(execution.getEndTime())).append("\n");
        yaml.append("  stage:\n");
        yaml.append("    - name: ").append(stageName).append("\n");
        yaml.append("      status: ").append(stage.getStatus().toString().toLowerCase()).append("\n");
        yaml.append("      start: ").append(formatDateTime(stage.getStartTime())).append("\n");
        yaml.append("      end: ").append(formatDateTime(stage.getEndTime())).append("\n");
        yaml.append("      job:\n");
        yaml.append("        - name: ").append(jobName).append("\n");
        yaml.append("          status: ").append(job.getStatus().toString().toLowerCase()).append("\n");
        yaml.append("          start: ").append(formatDateTime(job.getStartTime())).append("\n");
        yaml.append("          end: ").append(formatDateTime(job.getEndTime())).append("\n");

        return ReportResponse.success(yaml.toString());
    }

    /**
     * Formats a LocalDateTime to the required string format.
     *
     * @param dateTime the date time to format
     * @return the formatted string or null if dateTime is null
     */
    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        // Convert to system default timezone and format with timezone offset
        return dateTime.atZone(java.time.ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"));
    }
}
