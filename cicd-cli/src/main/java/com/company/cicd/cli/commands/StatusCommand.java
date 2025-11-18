package com.company.cicd.cli.commands;

import com.company.cicd.cli.dto.DetailedPipelineStatusResponse;
import com.company.cicd.cli.service.PipelineServiceClient;
import com.company.cicd.common.yaml.YamlParser;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.fusesource.jansi.Ansi;
import org.fusesource.jansi.AnsiConsole;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Command for querying the current execution state of pipeline runs.
 * This command allows users to check the status of pipeline executions by repository URL or specific run number.
 */
@Command(name = "status", description = "Query the current execution state of pipeline runs", mixinStandardHelpOptions = true)
public class StatusCommand implements Runnable {

    @Parameters(
            index = "0",
            description = "Pipeline configuration file path (absolute path, e.g., /path/to/project/.pipelines/ci.yaml) or pipeline name",
            arity = "0..1"
    )
    String filePathOrPipelineName;

    @Option(
            names = {"--repo"},
            description = "Repository URL to query all pipeline runs for this repository"
    )
    String repoUrl;

    @Option(
            names = {"--run"},
            description = "Specific run number to query (requires pipeline file or name)"
    )
    Integer runNumber;

    @Option(names = { "-v", "--verbose" }, description = "Enable verbose output")
    boolean verbose = false;

    @Option(names = { "--no-color" }, description = "Disable colored output")
    boolean noColor = false;

    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final PipelineServiceClient serviceClient;
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UUF_UNUSED_FIELD")
    private final YamlParser yamlParser;

    /**
     * Default constructor.
     */
    public StatusCommand() {
        this.serviceClient = null; // Will be initialized with localhost URL in execute()
        this.yamlParser = new YamlParser();
    }

    /**
     * Constructor for dependency injection (useful for testing).
     *
     * @param serviceClient the pipeline service client to use
     * @param yamlParser the YAML parser to use
     */
    public StatusCommand(PipelineServiceClient serviceClient, YamlParser yamlParser) {
        this.serviceClient = serviceClient;
        this.yamlParser = yamlParser;
    }

    @Override
    @SuppressFBWarnings("DM_EXIT")
    public void run() {
        // Execute the status query logic and get the exit code
        int exitCode = execute();

        // Check if we're running in a test environment
        if (isTestEnvironment()) {
            // In test environment, don't call System.exit() to allow coverage measurement
            return;
        }

        // System.exit() is appropriate here as this is a CLI application
        // The DM_EXIT warning is suppressed because this is the intended behavior
        System.exit(exitCode);
    }

    /**
     * Checks if the application is running in a test environment.
     * This method helps determine whether to call System.exit() or not.
     *
     * @return true if running in test environment, false otherwise
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UPM_UNCALLED_PRIVATE_METHOD")
    private boolean isTestEnvironment() {
        // Check for common test framework indicators
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        for (StackTraceElement element : stackTrace) {
            String className = element.getClassName();
            if (className.contains("junit") ||
                    className.contains("test") ||
                    className.contains("surefire") ||
                    className.contains("StatusCommandTest")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Executes the status query logic and returns the exit code.
     * This method can be tested without calling System.exit().
     *
     * @return the exit code (0 for success, 1 for failure)
     */
    public int execute() {
        // Initialize ANSI console for colored output
        if (!noColor) {
            AnsiConsole.systemInstall();
        }

        try {
            // Initialize service client if not already set
            PipelineServiceClient client = this.serviceClient;
            if (client == null) {
                client = new PipelineServiceClient("http://localhost:8080");
            }

            // Check if service is healthy
            if (!client.isHealthy()) {
                System.err.println(colorize("Error: Pipeline Service is not available at http://localhost:8080",
                        Ansi.Color.RED));
                System.err.println("Please ensure the Pipeline Service is running and accessible.");
                return 1;
            }

            // Handle --repo option: query all pipeline runs for the repository
            if (repoUrl != null && !repoUrl.trim().isEmpty()) {
                return handleRepositoryQuery(client, repoUrl);
            }

            // Validate run number if provided
            if (runNumber != null && runNumber <= 0) {
                System.err.println(colorize("Error: Run number must be a positive integer", Ansi.Color.RED));
                System.err.println("Usage: cicd status <pipelineFile> --run <runNumber>");
                System.err.println("   or: cicd status <pipelineName> --run <runNumber>");
                System.err.println("Example: cicd status /path/to/project/.pipelines/ci.yaml --run 5");
                return 1;
            }

            // Handle specific run number query
            if (runNumber != null && runNumber > 0) {
                return handleSpecificRunQuery(client, runNumber);
            }

            // Handle pipeline file/name without --run: query all active runs or latest completed run
            if (filePathOrPipelineName != null && !filePathOrPipelineName.trim().isEmpty()) {
                return handlePipelineQuery(client, filePathOrPipelineName);
            }

            // If no options provided, show usage
            System.err.println(colorize("Error: Either --repo, --run option, or pipeline file/name must be provided", Ansi.Color.RED));
            System.err.println("Usage: cicd status --repo <repositoryUrl>");
            System.err.println("   or: cicd status <pipelineFile> --run <runNumber>");
            System.err.println("   or: cicd status <pipelineFile>");
            System.err.println("   or: cicd status <pipelineName>");
            System.err.println("Example: cicd status --repo https://github.com/company/project");
            System.err.println("   or: cicd status .pipelines/ci.yaml --run 5");
            System.err.println("   or: cicd status .pipelines/ci.yaml");
            return 1;

        } catch (IllegalArgumentException e) {
            System.err.println(colorize("Error: " + e.getMessage(), Ansi.Color.RED));
            if (verbose) {
                e.printStackTrace();
            }
            return 1;
        } catch (IOException e) {
            System.err.println(colorize("Error communicating with Pipeline Service: " + e.getMessage(), Ansi.Color.RED));
            if (verbose) {
                e.printStackTrace();
            }
            return 1;
        } catch (Exception e) {
            System.err.println(colorize("Error: Unexpected error occurred: " + e.getMessage(), Ansi.Color.RED));
            if (verbose) {
                e.printStackTrace();
            }
            return 1;
        } finally {
            if (!noColor) {
                AnsiConsole.systemUninstall();
            }
        }
    }

    /**
     * Handles querying pipeline runs by repository URL.
     *
     * @param client the pipeline service client
     * @param repositoryUrl the repository URL
     * @return the exit code
     */
    private int handleRepositoryQuery(PipelineServiceClient client, String repositoryUrl) throws IOException {
        if (verbose) {
            printVerboseInfo("Querying pipeline runs for repository: " + repositoryUrl);
        }

        List<DetailedPipelineStatusResponse> responses = client.getPipelineRunsByRepository(repositoryUrl);

        if (responses == null || responses.isEmpty()) {
            System.out.println(colorize("No pipeline runs found for repository: " + repositoryUrl, Ansi.Color.YELLOW));
            return 0;
        }

        // Display status for each pipeline run
        for (DetailedPipelineStatusResponse response : responses) {
            // Display pipeline name and run number header
            String pipelineName = response.getPipelineName();
            Integer responseRunNumber = response.getRunNumber();
            if (pipelineName != null && responseRunNumber != null) {
                System.out.println(colorize("Pipeline: " + pipelineName + " (Run #" + responseRunNumber + ")", Ansi.Color.CYAN));
            } else if (pipelineName != null) {
                System.out.println(colorize("Pipeline: " + pipelineName, Ansi.Color.CYAN));
            }
            
            displayDetailedStatus(response);
            System.out.println(); // Add spacing between pipeline runs
        }

        return 0;
    }

    /**
     * Handles querying pipeline runs by pipeline file or name (without --run option).
     * For the specified pipeline:
     *   - If there are actively running runs, returns all actively running runs
     *   - If there are no actively running runs, returns the latest completed run
     *
     * @param client the pipeline service client
     * @param pipelineFilePathOrName the pipeline file path or pipeline name
     * @return the exit code
     */
    private int handlePipelineQuery(PipelineServiceClient client, String pipelineFilePathOrName) throws IOException {
        String pipelineName = null;

        // Try to get pipeline name from file path if provided
        if (filePathOrPipelineName != null && !filePathOrPipelineName.trim().isEmpty()) {
            try {
                Path resolvedPath = resolveFilePath(filePathOrPipelineName);
                ValidationResult<PipelineConfiguration> parseResult = yamlParser.parseFileWithLocation(resolvedPath.toString());
                if (parseResult.isValid() && parseResult.getResult() != null) {
                    pipelineName = parseResult.getResult().getName();
                } else {
                    // If file parsing fails, treat it as a pipeline name
                    pipelineName = filePathOrPipelineName;
                }
            } catch (IllegalArgumentException e) {
                // File doesn't exist - treat it as a pipeline name
                pipelineName = filePathOrPipelineName;
            } catch (RuntimeException e) {
                // Re-throw other RuntimeException as-is
                throw e;
            } catch (Exception e) {
                // If file can't be parsed, treat it as a pipeline name
                pipelineName = filePathOrPipelineName;
            }
        }

        if (pipelineName == null || pipelineName.trim().isEmpty()) {
            System.err.println(colorize("Error: Pipeline name or file path is required", Ansi.Color.RED));
            System.err.println("Usage: cicd status <pipelineFile>");
            System.err.println("   or: cicd status <pipelineName>");
            System.err.println("Example: cicd status /path/to/project/.pipelines/ci.yaml");
            return 1;
        }

        if (verbose) {
            printVerboseInfo("Querying pipeline runs for pipeline: " + pipelineName);
        }

        List<DetailedPipelineStatusResponse> responses = client.getPipelineRunsByPipelineName(pipelineName);

        if (responses == null || responses.isEmpty()) {
            System.out.println(colorize("No pipeline runs found for pipeline: " + pipelineName, Ansi.Color.YELLOW));
            return 0;
        }

        // Display status for each pipeline run
        for (DetailedPipelineStatusResponse response : responses) {
            // Display pipeline name and run number header
            String responsePipelineName = response.getPipelineName();
            Integer responseRunNumber = response.getRunNumber();
            if (responsePipelineName != null && responseRunNumber != null) {
                System.out.println(colorize("Pipeline: " + responsePipelineName + " (Run #" + responseRunNumber + ")", Ansi.Color.CYAN));
            } else if (responsePipelineName != null) {
                System.out.println(colorize("Pipeline: " + responsePipelineName, Ansi.Color.CYAN));
            }
            
            displayDetailedStatus(response);
            System.out.println(); // Add spacing between pipeline runs
        }

        return 0;
    }

    /**
     * Handles querying a specific pipeline run.
     *
     * @param client the pipeline service client
     * @param specificRunNumber the run number
     * @return the exit code
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UPM_UNCALLED_PRIVATE_METHOD")
    private int handleSpecificRunQuery(PipelineServiceClient client, Integer specificRunNumber) throws IOException {
        String pipelineName = null;

        // Try to get pipeline name from file path if provided
        if (filePathOrPipelineName != null && !filePathOrPipelineName.trim().isEmpty()) {
            try {
                Path resolvedPath = resolveFilePath(filePathOrPipelineName);
                ValidationResult<PipelineConfiguration> parseResult = yamlParser.parseFileWithLocation(resolvedPath.toString());
                if (parseResult.isValid() && parseResult.getResult() != null) {
                    pipelineName = parseResult.getResult().getName();
                } else {
                    // If file parsing fails, treat it as a pipeline name
                    pipelineName = filePathOrPipelineName;
                }
            } catch (IllegalArgumentException e) {
                // File doesn't exist - treat it as a pipeline name
                pipelineName = filePathOrPipelineName;
            } catch (RuntimeException e) {
                // Re-throw other RuntimeException as-is
                throw e;
            } catch (Exception e) {
                // If file can't be parsed, treat it as a pipeline name
                pipelineName = filePathOrPipelineName;
            }
        }

        if (pipelineName == null || pipelineName.trim().isEmpty()) {
            System.err.println(colorize("Error: Pipeline name or file path is required when using --run option", Ansi.Color.RED));
            System.err.println("Usage: cicd status <pipelineFile> --run <runNumber>");
            System.err.println("   or: cicd status <pipelineName> --run <runNumber>");
            System.err.println("Example: cicd status /path/to/project/.pipelines/ci.yaml --run 5");
            return 1;
        }

        if (verbose) {
            printVerboseInfo("Querying status for pipeline: " + pipelineName + ", run number: " + specificRunNumber);
        }

        DetailedPipelineStatusResponse response = client.getDetailedStatusByRunNumber(pipelineName, specificRunNumber);

        if (response == null) {
            System.err.println(colorize("Pipeline execution not found", Ansi.Color.RED));
            System.err.println(colorize("Pipeline: " + pipelineName + ", Run Number: " + specificRunNumber, Ansi.Color.YELLOW));
            return 1;
        }

        displayDetailedStatus(response);

        // Return exit code based on status
        String status = response.getStatus();
        if ("Success".equals(status)) {
            return 0;
        } else if ("Failed".equals(status) || "ERROR".equals(status)) {
            return 1;
        } else {
            // Running, Pending, etc. - return 0 (not an error, just in progress)
            return 0;
        }
    }

    /**
     * Resolves the file path to an absolute path.
     * If a relative path is provided, it is resolved relative to the current working directory.
     * Absolute paths are used as-is.
     *
     * @param path the file path to resolve (absolute or relative)
     * @return the resolved absolute path
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings("UPM_UNCALLED_PRIVATE_METHOD")
    private Path resolveFilePath(String path) {
        Path currentDir = Paths.get(System.getProperty("user.dir"));
        Path resolvedPath = currentDir.resolve(path).normalize();

        // Check if the file exists
        if (!resolvedPath.toFile().exists()) {
            throw new IllegalArgumentException("File does not exist: " + resolvedPath);
        }

        return resolvedPath;
    }

    /**
     * Displays the detailed pipeline execution status in a format similar to dry-run.
     * Shows stages and jobs with their statuses.
     *
     * @param response the detailed pipeline status response
     */
    private void displayDetailedStatus(DetailedPipelineStatusResponse response) {
        // Display stages and jobs
        // getStages() always returns a non-null list (defensive copy)
        for (DetailedPipelineStatusResponse.StageStatus stage : response.getStages()) {
            // Display stage name
            System.out.println(stage.getStageName() + ":");

            // Display stage status
            String stageStatus = formatStatus(stage.getStatus());
            System.out.println("    " + colorize("status: " + stageStatus, getStatusColor(stage.getStatus())));

            // Display jobs in this stage
            // getJobs() always returns a non-null list (defensive copy)
            for (DetailedPipelineStatusResponse.JobStatus job : stage.getJobs()) {
                String jobStatus = formatStatus(job.getStatus());
                System.out.println("    " + job.getJobName() + ":");
                System.out.println("        " + colorize("status: " + jobStatus, getStatusColor(job.getStatus())));
            }
        }
    }

    /**
     * Formats status string for display (capitalizes first letter).
     *
     * @param status the status string
     * @return the formatted status
     */
    private String formatStatus(String status) {
        if (status == null || status.isEmpty()) {
            return "Pending";
        }
        // Capitalize first letter
        return status.substring(0, 1).toUpperCase(java.util.Locale.ROOT) 
                + status.substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Gets the appropriate color for a status value.
     *
     * @param status the status value
     * @return the color for the status
     */
    private Ansi.Color getStatusColor(String status) {
        if (status == null) {
            return Ansi.Color.WHITE;
        }
        switch (status.toLowerCase(java.util.Locale.ROOT)) {
            case "success":
            case "completed":
                return Ansi.Color.GREEN;
            case "failed":
                return Ansi.Color.RED;
            case "running":
                return Ansi.Color.YELLOW;
            case "pending":
                return Ansi.Color.BLUE;
            default:
                return Ansi.Color.WHITE;
        }
    }

    /**
     * Prints verbose information to stdout.
     *
     * @param message the message to print
     */
    protected void printVerboseInfo(String message) {
        System.out.println(message);
    }

    /**
     * Colorizes text if color output is enabled.
     *
     * @param text  the text to colorize
     * @param color the color to use
     * @return the colorized text
     */
    public String colorize(String text, Ansi.Color color) {
        if (noColor) {
            return text;
        }
        return Ansi.ansi().fg(color).a(text).reset().toString();
    }
}
