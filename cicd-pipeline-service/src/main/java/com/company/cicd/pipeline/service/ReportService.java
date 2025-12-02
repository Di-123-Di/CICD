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

import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
            throw new IllegalArgumentException("Pipeline doesn't exist: " + pipelineName);
        }

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  runs:\n");

        for (PipelineExecution execution : executions) {
            yaml.append("      - run-no: ").append(execution.getRunNo()).append("\n");
            yaml.append("        status: ").append(execution.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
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
            throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
        }

        PipelineExecution execution = executionOpt.get();
        List<StageExecution> stages = stageExecutionRepository
                .findByPipelineExecutionOrderByStartTime(execution);

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  run-no: ").append(runNo).append("\n");
        yaml.append("  status: ").append(execution.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
        yaml.append("  start: ").append(formatDateTime(execution.getStartTime())).append("\n");
        yaml.append("  end: ").append(formatDateTime(execution.getEndTime())).append("\n");
        yaml.append("  stages:\n");

        // Track if we've encountered a failed stage (for fail-fast logic)
        boolean foundFailedStage = false;

        for (StageExecution stage : stages) {
            yaml.append("     - name: ").append(stage.getStageName()).append("\n");
            
            // Fetch jobs first to calculate real-time stage status
            List<JobExecution> jobs = jobExecutionRepository.findByStageExecutionOrderByStartTime(stage);
            
            // Calculate stage status based on real-time job statuses
            String stageStatusStr = calculateStageStatusFromJobs(jobs, stage, execution);
            
            // Apply fail-fast logic for subsequent stages
            if (foundFailedStage) {
                // If a previous stage failed and this stage never executed, mark as skipped
                if ("pending".equals(stageStatusStr)) {
                    stageStatusStr = "skipped";
                }
            } else if ("failed".equals(stageStatusStr)) {
                foundFailedStage = true;
            }
            
            yaml.append("       status: ").append(stageStatusStr).append("\n");
            yaml.append("       start: ").append(formatDateTime(stage.getStartTime())).append("\n");
            yaml.append("       end: ").append(formatDateTime(stage.getEndTime())).append("\n");

            // Add jobs with log links for run-level report
            if (!jobs.isEmpty()) {
                yaml.append("       jobs:\n");
                for (JobExecution job : jobs) {
                    yaml.append("         - name: ").append(job.getJobName()).append("\n");
                    yaml.append("           status: ").append(job.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
                    yaml.append("           start: ").append(formatDateTime(job.getStartTime())).append("\n");
                    yaml.append("           end: ").append(formatDateTime(job.getEndTime())).append("\n");
                    // Add log link if available
                    String logLink = buildLogLink(job.getLogLocation());
                    if (logLink != null) {
                        yaml.append("           logs: ").append(logLink).append("\n");
                    }
                    // Add artifacts if available
                    appendArtifacts(yaml, job, "           ");
                }
            }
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
            throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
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

        // Calculate stage status based on real-time job statuses
        String stageStatusStr = calculateStageStatusFromJobs(jobs, stage, execution);

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  run-no: ").append(runNo).append("\n");
        yaml.append("  status: ").append(execution.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
        // Remove pipeline start/end times for stage reports
        yaml.append("  stage:\n");
        yaml.append("    - name: ").append(stageName).append("\n");
        yaml.append("      status: ").append(stageStatusStr).append("\n");
        yaml.append("      start: ").append(formatDateTime(stage.getStartTime())).append("\n");
        yaml.append("      end: ").append(formatDateTime(stage.getEndTime())).append("\n");
        yaml.append("      jobs:\n");

        for (JobExecution job : jobs) {
            yaml.append("        - name: ").append(job.getJobName()).append("\n");
            yaml.append("          status: ").append(job.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
            yaml.append("          start: ").append(formatDateTime(job.getStartTime())).append("\n");
            yaml.append("          end: ").append(formatDateTime(job.getEndTime())).append("\n");
            // Add log link if available
            String logLink = buildLogLink(job.getLogLocation());
            if (logLink != null) {
                yaml.append("          logs: ").append(logLink).append("\n");
            }
            // Add artifacts if available
            appendArtifacts(yaml, job, "          ");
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
            throw new IllegalArgumentException("Run number doesn't exist: " + runNo);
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
        
        // Fetch all jobs in the stage to calculate real-time stage status
        List<JobExecution> stageJobs = jobExecutionRepository.findByStageExecutionOrderByStartTime(stage);
        String stageStatusStr = calculateStageStatusFromJobs(stageJobs, stage, execution);

        StringBuilder yaml = new StringBuilder();
        yaml.append("pipeline:\n");
        yaml.append("  name: ").append(pipelineName).append("\n");
        yaml.append("  run-no: ").append(runNo).append("\n");
        yaml.append("  status: ").append(execution.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
        // Remove pipeline start/end times for job reports
        yaml.append("  stage:\n");
        yaml.append("    - name: ").append(stageName).append("\n");
        yaml.append("      status: ").append(stageStatusStr).append("\n");
        // Remove stage start/end times for job reports
        yaml.append("      job:\n");
        yaml.append("        - name: ").append(jobName).append("\n");
        yaml.append("          status: ").append(job.getStatus().toString().toLowerCase(java.util.Locale.ROOT)).append("\n");
        yaml.append("          start: ").append(formatDateTime(job.getStartTime())).append("\n");
        yaml.append("          end: ").append(formatDateTime(job.getEndTime())).append("\n");
        // Add log link if available
        String logLink = buildLogLink(job.getLogLocation());
        if (logLink != null) {
            yaml.append("          logs: ").append(logLink).append("\n");
        }
        // Add artifacts if available
        appendArtifacts(yaml, job, "          ");

        return ReportResponse.success(yaml.toString());
    }

    /**
     * Calculate stage status based on job statuses.
     * This ensures report shows real-time status instead of potentially stale database values.
     *
     * @param jobs the jobs in the stage
     * @param stage the stage execution (used for fallback)
     * @param pipeline the pipeline execution (used for fail-fast logic)
     * @return the calculated stage status string
     */
    private String calculateStageStatusFromJobs(List<JobExecution> jobs, StageExecution stage, PipelineExecution pipeline) {
        if (jobs == null || jobs.isEmpty()) {
            // No jobs yet, use database value
            return stage.getStatus().toString().toLowerCase(java.util.Locale.ROOT);
        }

        int totalJobs = jobs.size();
        int completedJobs = 0;
        int failedJobs = 0;
        int runningJobs = 0;
        int pendingJobs = 0;
        int skippedJobs = 0;

        for (JobExecution job : jobs) {
            ExecutionStatus status = job.getStatus();
            switch (status) {
                case SUCCESS:
                    completedJobs++;
                    break;
                case FAILED:
                    failedJobs++;
                    break;
                case RUNNING:
                    runningJobs++;
                    break;
                case PENDING:
                    pendingJobs++;
                    break;
                case SKIPPED:
                    skippedJobs++;
                    break;
                default:
                    pendingJobs++;
                    break;
            }
        }

        // Rule 1: Failed - at least one job is Failed
        if (failedJobs > 0) {
            return "failed";
        }

        // Rule 2: Success - all jobs are Success
        if (completedJobs == totalJobs) {
            return "success";
        }

        // Rule 3: All jobs skipped (pipeline failed earlier)
        if (skippedJobs == totalJobs) {
            return "skipped";
        }

        // Rule 4: Pending - all jobs are Pending
        if (pendingJobs == totalJobs) {
            return "pending";
        }

        // Rule 5: Running - at least one job is Running
        if (runningJobs > 0) {
            return "running";
        }

        // Rule 6: If pipeline failed and remaining jobs are pending/skipped, mark as skipped
        if (ExecutionStatus.FAILED.equals(pipeline.getStatus()) && pendingJobs > 0) {
            return "skipped";
        }

        // Default: if we have a mix but no running jobs, return pending
        return "pending";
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

    /**
     * Returns the log link from log location.
     * The log_location field now stores the full URL to stdout.log.
     * This method simply returns the stored URL.
     *
     * @param logLocation the full log URL stored in database
     * @return the log URL or null if logLocation is null/empty
     */
    private String buildLogLink(String logLocation) {
        if (logLocation == null || logLocation.trim().isEmpty()) {
            return null;
        }

        // logLocation now stores the full URL, so return it directly
        return logLocation;
    }

    /**
     * Appends artifact information to the YAML report for a job.
     * Only includes artifacts section if the job has artifacts.
     *
     * @param yaml the YAML string builder
     * @param job the job execution
     * @param indent the indentation prefix for YAML formatting
     */
    private void appendArtifacts(StringBuilder yaml, JobExecution job, String indent) {
        List<String> artifactUrls = job.getArtifactUrls();
        if (artifactUrls == null || artifactUrls.isEmpty()) {
            return;
        }

        yaml.append(indent).append("artifacts:\n");
        for (String artifactUrl : artifactUrls) {
            String artifactPath = extractArtifactPath(artifactUrl, job.getJobName());
            yaml.append(indent).append("  - path: ").append(artifactPath).append("\n");
            yaml.append(indent).append("    url: ").append(artifactUrl).append("\n");
        }
    }

    /**
     * Extracts the relative path from an artifact URL.
     * Artifact URL format: http://host:port/bucket/artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/{relativePath}
     * 
     * @param artifactUrl the full artifact URL
     * @param jobName the job name (used to locate the path segment)
     * @return the relative path (e.g., "build/distribution/app.jar") or the filename if extraction fails
     */
    private String extractArtifactPath(String artifactUrl, String jobName) {
        if (artifactUrl == null || artifactUrl.isEmpty()) {
            return "unknown";
        }

        try {
            URI uri = new URI(artifactUrl);
            String path = uri.getPath();
            
            // Remove leading slash
            if (path.startsWith("/")) {
                path = path.substring(1);
            }

            // Find the position after the job name in the path
            // Format: {bucket}/artifacts/{pipelineName}/{runNo}/{stageName}/{jobName}/{relativePath}
            String searchPattern = "/" + jobName + "/";
            int jobNameIndex = path.indexOf(searchPattern);
            
            if (jobNameIndex >= 0) {
                // Extract everything after jobName/
                String relativePath = path.substring(jobNameIndex + searchPattern.length());
                if (relativePath.isEmpty()) {
                    return "unknown";
                }
                return relativePath;
            }

            // Fallback: try to extract the last part of the path
            int lastSlash = path.lastIndexOf('/');
            if (lastSlash >= 0) {
                return path.substring(lastSlash + 1);
            }

            return path;
        } catch (java.net.URISyntaxException e) {
            // If URL parsing fails, try to extract filename from URL
            int lastSlash = artifactUrl.lastIndexOf('/');
            if (lastSlash >= 0 && lastSlash < artifactUrl.length() - 1) {
                return artifactUrl.substring(lastSlash + 1);
            }
            return "unknown";
        }
    }
}
