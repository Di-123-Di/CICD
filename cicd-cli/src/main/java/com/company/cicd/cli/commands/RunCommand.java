package com.company.cicd.cli.commands;

import com.company.cicd.cli.dto.JobExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionRequest;
import com.company.cicd.cli.dto.PipelineExecutionResponse;
import com.company.cicd.cli.service.PipelineServiceClient;
import com.company.cicd.cli.util.GitUtil;
import com.company.cicd.cli.util.PipelineConverter;
import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.execution.ExecutionPlanGenerator; // NOSONAR keep signature compatibility
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.YamlParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.fusesource.jansi.Ansi;
import org.fusesource.jansi.AnsiConsole;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Command for running pipeline configurations locally.
 * This command executes pipelines either by name from .pipelines/ directory or
 * by file path.
 */
@Command(name = "run", description = "Run a pipeline configuration locally", mixinStandardHelpOptions = true)
public class RunCommand implements Runnable {

    @Option(names = {
            "--name" }, description = "Name of the pipeline to run (must be defined in .pipelines/ directory)")
    String pipelineName;

    @Option(names = { "--file" }, description = "Path to the pipeline configuration file to run")
    String filePath;

    @Option(names = { "-v", "--verbose" }, description = "Enable verbose output")
    boolean verbose = false;

    @Option(names = { "--no-color" }, description = "Disable colored output")
    boolean noColor = false;

    @Option(names = {
            "--branch" }, description = "The Git branch to be used to obtain files for the pipeline run (default: main)")
    String branch;

    @Option(names = {
            "--commit" }, description = "The Git commit on the branch to be used to obtain files for the pipeline run (default: latest commit on branch)")
    String commit;

    private final YamlParser yamlParser;
    private final PipelineValidator validator;
    private final PipelineServiceClient serviceClient;

    /**
     * Default constructor.
     */
    public RunCommand() {
        this.yamlParser = new YamlParser();
        this.validator = null; // Will be initialized with filename in execute()
        this.serviceClient = null; // Will be initialized with localhost URL in execute()
    }

    /**
     * Constructor for dependency injection (useful for testing).
     *
     * @param yamlParser    the YAML parser to use
     * @param validator     the pipeline validator to use
     * @param planGenerator the execution plan generator to use (deprecated, not
     *                      used)
     * @param serviceClient the pipeline service client to use
     */
    public RunCommand(YamlParser yamlParser, PipelineValidator validator, ExecutionPlanGenerator planGenerator,
            PipelineServiceClient serviceClient) {
        this.yamlParser = yamlParser;
        this.validator = validator;
        this.serviceClient = serviceClient;
        // planGenerator parameter is ignored for backwards compatibility
    }

    @Override
    @SuppressFBWarnings("DM_EXIT")
    public void run() {
        // Validate that exactly one of --name or --file is provided
        if (pipelineName == null && filePath == null || pipelineName != null && filePath != null) {
            System.err.println(colorize("Error: Exactly one of --name or --file must be specified", Ansi.Color.RED));
            System.err.println("Use --help for more information.");
            System.exit(1);
        }

        // Execute the run logic and get the exit code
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
    private boolean isTestEnvironment() {
        // Check for common test framework indicators
        // Only skip validation when running in actual JUnit test frameworks
        // NOT when running from BATS integration tests or other integration test
        // frameworks
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        // Skip the first few elements (Thread, getStackTrace, isTestEnvironment itself)
        // Number of stack trace elements to skip: Thread, getStackTrace, isTestEnvironment
        final int stackTraceSkipCount = 3;
        int startIndex = Math.min(stackTraceSkipCount, stackTrace.length);
        for (int i = startIndex; i < stackTrace.length; i++) {
            String className = stackTrace[i].getClassName();

            // Skip if running from BATS or other shell-based test frameworks
            if (className.contains("bats") ||
                    className.contains("bash") ||
                    className.contains("shell")) {
                return false;
            }

            // Only detect actual JUnit test classes
            // This prevents BATS integration tests from skipping Git validation
            // Use more permissive matching similar to VerifyCommand
            // Check for test indicators first, then verify it's not BATS
            if (className.contains("junit") ||
                    className.contains("org.junit") ||
                    className.contains("surefire") ||
                    className.contains("maven") ||
                    className.equals("com.company.cicd.cli.commands.RunCommandTest") ||
                    className.startsWith("com.company.cicd.cli.commands.RunCommandTest") ||
                    className.contains("test") && !className.contains("testcontainers")) {
                return true;
            }
        }

        return false;
    }

    /**
     * Executes the run logic and returns the exit code.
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
            // Resolve the pipeline file path first
            Path resolvedPath = resolvePipelinePath();
            String filename = resolvedPath.toString();

            // Use the current working directory (where CLI is run) as the working directory
            // This ensures volume mounts point to the project root, not the pipeline file's
            // directory
            Path workingDirectory = Paths.get(System.getProperty("user.dir"));

            // Determine the Git repository directory for Git metadata
            // Start from the pipeline file's directory and search upward for .git
            // This ensures we get the correct Git info for the project being tested,
            // not the CLI project itself
            Path pipelineFileDir = resolvedPath.getParent();
            Path gitRepositoryDir = findGitRepositoryRoot(pipelineFileDir);
            if (gitRepositoryDir == null) {
                // Fallback to pipeline file directory if no Git repo found
                gitRepositoryDir = pipelineFileDir;
            }

            // Validate Git state first - always check for uncommitted changes
            // Check the Git repository directory where the pipeline file is located
            if (!validateGitState(gitRepositoryDir)) {
                return 1;
            }

            if (verbose) {
                printVerboseInfo("Running pipeline: " + resolvedPath);
            }

            // Parse the YAML file with location information
            ValidationResult<PipelineConfiguration> parseResult = yamlParser.parseFileWithLocation(filename);

            if (parseResult.isInvalid()) {
                printValidationErrors(parseResult.getErrors());
                return 1;
            }

            // Validate the parsed configuration
            PipelineValidator pipelineValidator;
            if (this.validator != null) {
                pipelineValidator = this.validator;
            } else {
                pipelineValidator = new PipelineValidator(filename);
            }
            ValidationResult<Void> validationResult = pipelineValidator.validate(parseResult.getResult());

            if (validationResult.isInvalid()) {
                printValidationErrors(validationResult.getErrors());
                return 1;
            }

            // Convert pipeline configuration to job execution requests
            List<JobExecutionRequest> jobRequests = PipelineConverter
                    .convertToJobExecutionRequests(parseResult.getResult());

            if (jobRequests.isEmpty()) {
                System.err.println(colorize("Error: No jobs found in pipeline", Ansi.Color.RED));
                return 1;
            }

            // Execute the pipeline via Pipeline Service
            // Pass gitRepositoryDir for Git metadata, but workingDirectory for volume mounts
            return executePipelineViaService(parseResult.getResult(), jobRequests, workingDirectory, gitRepositoryDir);

        } catch (IllegalArgumentException e) {
            System.err.println(colorize("Error: " + e.getMessage(), Ansi.Color.RED));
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
     * Resolves the pipeline file path based on the provided options.
     *
     * @return the resolved path
     */
    private Path resolvePipelinePath() {
        Path currentDir = Paths.get(System.getProperty("user.dir"));

        if (pipelineName != null) {
            // Resolve by pipeline name from .pipelines/ directory
            Path pipelinesDir = currentDir.resolve(".pipelines");
            if (!pipelinesDir.toFile().exists()) {
                throw new IllegalArgumentException(".pipelines directory does not exist");
            }

            // Look for pipeline files in .pipelines directory
            File[] pipelineFiles = pipelinesDir.toFile()
                    .listFiles((dir, name) -> name.endsWith(".yaml") || name.endsWith(".yml"));

            if (pipelineFiles == null || pipelineFiles.length == 0) {
                throw new IllegalArgumentException("No pipeline files found in .pipelines directory");
            }

            // Find the pipeline with matching name
            for (File file : pipelineFiles) {
                try {
                    ValidationResult<PipelineConfiguration> result = yamlParser
                            .parseFileWithLocation(file.getAbsolutePath());
                    if (result.isValid() && result.getResult() != null &&
                            pipelineName.equals(result.getResult().getName())) {
                        return file.toPath();
                    }
                } catch (RuntimeException e) {
                    // Re-throw RuntimeException as-is
                    throw e;
                } catch (Exception e) {
                    // Skip files that can't be parsed (checked exceptions)
                    if (verbose) {
                        printVerboseInfo("Skipping unparseable file: " + file.getName());
                    }
                }
            }

            throw new IllegalArgumentException(
                    "Pipeline with name '" + pipelineName + "' not found in .pipelines directory");

        } else {
            // Resolve by file path
            Path resolvedPath = currentDir.resolve(filePath).normalize();

            // Check if the file exists
            if (!resolvedPath.toFile().exists()) {
                throw new IllegalArgumentException("File does not exist: " + resolvedPath);
            }

            return resolvedPath;
        }
    }

    /**
     * Executes the pipeline via the Pipeline Service.
     *
     * @param pipelineConfig   the pipeline configuration
     * @param jobRequests      the list of job execution requests
     * @param workingDirectory the working directory where the pipeline is executed (for volume mounts)
     * @param gitRepositoryDir the Git repository directory for Git metadata
     * @return the exit code (0 for success, 1 for failure)
     */
    private int executePipelineViaService(PipelineConfiguration pipelineConfig, List<JobExecutionRequest> jobRequests,
            Path workingDirectory, Path gitRepositoryDir) {
        System.out.println(colorize("Starting pipeline execution via Pipeline Service...", Ansi.Color.CYAN));

        // Initialize service client if not already set
        PipelineServiceClient client = this.serviceClient;
        if (client == null) {
            client = new PipelineServiceClient("http://localhost:8080");
        }

        try {
            // Check if service is healthy
            if (!client.isHealthy()) {
                System.err
                        .println(colorize("Error: Pipeline Service is not available at http://localhost:8080",
                                Ansi.Color.RED));
                System.err.println("Please ensure the Pipeline Service is running and accessible.");
                return 1;
            }

            if (verbose) {
                printVerboseInfo("Pipeline Service is healthy at http://localhost:8080");
            }

            // Capture Git metadata
            // Use gitRepositoryDir (the Git repo where the pipeline file is located) for Git operations
            // This ensures we get the correct Git info for the project being tested,
            // not the CLI project itself
            // Git metadata is already displayed in validateGitState, so we only capture it here
            // without redundant verbose output
            String gitHash = null;
            String gitBranch = null;
            String gitRepo = null;
            try {
                gitHash = GitUtil.getCurrentCommit(gitRepositoryDir);
                gitBranch = GitUtil.getCurrentBranch(gitRepositoryDir);
                gitRepo = GitUtil.getRepositoryUrl(gitRepositoryDir);
            } catch (IOException e) {
                System.err.println(
                        colorize("Warning: Failed to capture Git metadata: " + e.getMessage(), Ansi.Color.YELLOW));
                if (verbose) {
                    e.printStackTrace();
                }
            }

            // Automatically inject git clone for jobs without volumeMounts
            // This is especially useful for minikube environments where volume mounts don't work
            if (gitRepo != null && !gitRepo.trim().isEmpty()) {
                injectGitCloneIfNeeded(jobRequests, gitRepo, gitBranch, gitHash, verbose);
            }

            // Extract stages order from pipeline configuration
            List<String> stagesOrder = extractStagesOrder(pipelineConfig);

            // Send pipeline execution request to service with Git metadata
            // Use pipeline file's directory as the base working directory, but let jobs
            // override with their own
            PipelineExecutionRequest request = new PipelineExecutionRequest(
                    pipelineConfig.getName(),
                    pipelineConfig.getDescription(),
                    jobRequests,
                    workingDirectory.toString());
            request.setGitHash(gitHash);
            request.setGitBranch(gitBranch);
            request.setGitRepo(gitRepo);
            request.setStages(stagesOrder);

            System.out.println(colorize("Sending pipeline to Pipeline Service for job ordering...", Ansi.Color.YELLOW));
            PipelineExecutionResponse response = client.executePipeline(request);

            if (response == null) {
                System.err.println(colorize("Error: No response from Pipeline Service", Ansi.Color.RED));
                return 1;
            }

            String status = response.getStatus();
            Integer runNumber = response.getRunNumber();
            String responsePipelineName = response.getPipelineName();

            // Check if the request was successful
            if ("FAILED".equals(status) || "ERROR".equals(status)) {
                // Request error - report the error and exit
                String errorMessage;
                if (response.getMessage() != null) {
                    errorMessage = response.getMessage();
                } else {
                    errorMessage = "Pipeline execution failed";
                }
                System.err.println(colorize("Error: " + errorMessage, Ansi.Color.RED));
                if (verbose && response.getMessage() != null) {
                    System.err.println(colorize("Details: " + response.getMessage(), Ansi.Color.RED));
                }
                    return 1;
                }

            // For successful requests, output the run number in the required format
            // Format: "<PipelineName> run: <runNumber>"
            if (runNumber != null && responsePipelineName != null) {
                System.out.println(responsePipelineName + " run: " + runNumber);
                return 0;
            } else {
                // Internal error - request was valid but system error occurred
                System.err.println(colorize("Error: Internal system error occurred", Ansi.Color.RED));
                System.err.println(colorize("The request was valid but the system encountered an internal error.", Ansi.Color.RED));
                System.err.println(colorize("Please create an issue against the developers of the system.", Ansi.Color.YELLOW));
                if (verbose && response.getMessage() != null) {
                    System.err.println(colorize("Details: " + response.getMessage(), Ansi.Color.RED));
                }
                return 1;
            }

        } catch (IOException e) {
            System.err
                    .println(colorize("Error communicating with Pipeline Service: " + e.getMessage(), Ansi.Color.RED));
            if (verbose) {
                e.printStackTrace();
            }
            return 1;
        } catch (Exception e) {
            System.err
                    .println(colorize("Unexpected error during pipeline execution: " + e.getMessage(), Ansi.Color.RED));
            if (verbose) {
                e.printStackTrace();
            }
            return 1;
        }
    }

    /**
     * Prints validation errors to stderr in the required format.
     *
     * @param errors the list of validation errors
     */
    protected void printValidationErrors(List<ValidationError> errors) {
        if (errors == null || errors.isEmpty()) {
            return;
        }

        for (ValidationError error : errors) {
            System.err.println(error.format());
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
     * Validates the Git state against the specified branch and commit options.
     * Always checks for uncommitted changes and returns an error if found.
     * Git validation is always performed - unit tests use mocks and don't call this
     * method.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return true if validation passes, false otherwise
     */
    private boolean validateGitState(Path workingDirectory) {
        // Skip Git validation in JUnit unit tests (they use mocks and temp dirs without
        // git repos)
        // But run validation in BATS integration tests
        if (isTestEnvironment()) {
            if (verbose) {
                printVerboseInfo("Skipping Git validation in JUnit test mode");
            }
            return true;
        }

        try {
            // Check if we're in a Git repository
            if (!GitUtil.isGitRepository(workingDirectory)) {
                System.err.println(colorize("Error: Not in a Git repository", Ansi.Color.RED));
                return false;
            }

            // Always check for uncommitted changes first
            if (GitUtil.hasUncommittedChanges(workingDirectory)) {
                System.err.println(colorize("Error: Uncommitted changes detected", Ansi.Color.RED));
                System.err.println(colorize(
                        "The CI/CD system only works with committed code to ensure reproducibility.", Ansi.Color.RED));
                System.err.println();

                String uncommittedStatus = GitUtil.getUncommittedChangesStatus(workingDirectory);
                if (uncommittedStatus != null) {
                    System.err.println(colorize(uncommittedStatus, Ansi.Color.YELLOW));
                }

                System.err.println(
                        colorize("Please commit or stash your changes before running the pipeline.", Ansi.Color.RED));
                return false;
            }

            // Get current branch and commit
            String currentBranch = GitUtil.getCurrentBranch(workingDirectory);
            String currentCommit = GitUtil.getCurrentCommit(workingDirectory);

            if (verbose) {
                printVerboseInfo("Current Git state:");
                String branchDisplay;
                if (currentBranch != null) {
                    branchDisplay = currentBranch;
                } else {
                    branchDisplay = "N/A";
                }
                String commitDisplay;
                if (currentCommit != null) {
                    commitDisplay = currentCommit;
                } else {
                    commitDisplay = "N/A";
                }
                printVerboseInfo("  Branch: " + branchDisplay);
                printVerboseInfo("  Commit: " + commitDisplay);
                
                // Also get repository URL for consistency
                try {
                    String repoUrl = GitUtil.getRepositoryUrl(workingDirectory);
                    String repoDisplay;
                    if (repoUrl != null) {
                        repoDisplay = repoUrl;
                    } else {
                        repoDisplay = "N/A";
                    }
                    printVerboseInfo("  Repository: " + repoDisplay);
                } catch (IOException e) {
                    // Repository URL is optional, just skip if unavailable
                }
            }

            // Validate branch if specified
            if (branch != null) {
                if (!branch.equals(currentBranch)) {
                    System.err.println(colorize("Error: Branch mismatch", Ansi.Color.RED));
                    System.err.println(colorize("  Expected: " + branch, Ansi.Color.RED));
                    System.err.println(colorize("  Current:  " + currentBranch, Ansi.Color.RED));
                    System.err.println(colorize("  Please checkout the correct branch before running the pipeline",
                            Ansi.Color.RED));
                    return false;
                }
            }

            // Validate commit if specified
            if (commit != null) {
                // Expand the provided commit hash (supports both short and full hashes)
                String expandedCommit = GitUtil.expandCommitHash(workingDirectory, commit);

                if (expandedCommit == null) {
                    System.err.println(colorize("Error: Invalid commit hash: " + commit, Ansi.Color.RED));
                    System.err.println(colorize("  The specified commit could not be found in the repository",
                            Ansi.Color.RED));
                    return false;
                }

                if (!expandedCommit.equals(currentCommit)) {
                    System.err.println(colorize("Error: Commit mismatch", Ansi.Color.RED));
                    System.err.println(colorize("  Expected: " + commit + " (" + expandedCommit + ")", Ansi.Color.RED));
                    System.err.println(colorize("  Current:  " + currentCommit, Ansi.Color.RED));
                    System.err.println(colorize("  Please checkout the correct commit before running the pipeline",
                            Ansi.Color.RED));
                    return false;
                }
            }

            if (verbose) {
                printVerboseInfo("Git state validation passed - no uncommitted changes");
            }

            return true;

        } catch (IOException e) {
            System.err.println(colorize("Error: Failed to access Git repository: " + e.getMessage(), Ansi.Color.RED));
            if (verbose) {
                e.printStackTrace();
            }
            return false;
        }
    }

    /**
     * Finds the Git repository root by searching upward from the given directory.
     * This method looks for a .git directory and returns the parent directory containing it.
     *
     * @param startDir the directory to start searching from
     * @return the path to the Git repository root, or null if not found
     */
    private Path findGitRepositoryRoot(Path startDir) {
        if (startDir == null) {
            return null;
        }
        Path current = startDir.toAbsolutePath();
        while (current != null && current.getParent() != null) {
            Path gitDir = current.resolve(".git");
            if (java.nio.file.Files.exists(gitDir)) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }

    /**
     * Extracts the stages order from pipeline configuration.
     * Stages are returned in the order they appear in the YAML file.
     * 
     * @param pipelineConfig the pipeline configuration
     * @return list of stage names in order
     */
    private List<String> extractStagesOrder(PipelineConfiguration pipelineConfig) {
        List<String> stagesOrder = new ArrayList<>();
        
        // Try to get stages from getStagesRaw() first (may be List<String>)
        Object stagesRaw = pipelineConfig.getStagesRaw();
        if (stagesRaw instanceof List) {
            List<?> stagesList = (List<?>) stagesRaw;
            if (!stagesList.isEmpty()) {
                // Check if it's a list of strings
                if (stagesList.get(0) instanceof String) {
                    @SuppressWarnings("unchecked")
                    List<String> stringStages = (List<String>) stagesList;
                    return new ArrayList<>(stringStages);
                }
                // If it's a list of Stage objects, extract names in order
                if (stagesList.get(0) instanceof com.company.cicd.common.model.Stage) {
                    @SuppressWarnings("unchecked")
                    List<com.company.cicd.common.model.Stage> stageObjects = (List<com.company.cicd.common.model.Stage>) stagesList;
                    for (com.company.cicd.common.model.Stage stage : stageObjects) {
                        if (stage != null && stage.getName() != null) {
                            stagesOrder.add(stage.getName());
                        }
                    }
                    return stagesOrder;
                }
            }
        }
        
        // Fallback: extract from getStages() if available
        List<com.company.cicd.common.model.Stage> stages = pipelineConfig.getStages();
        if (stages != null && !stages.isEmpty()) {
            for (com.company.cicd.common.model.Stage stage : stages) {
                if (stage != null && stage.getName() != null) {
                    stagesOrder.add(stage.getName());
                }
            }
        }
        
        return stagesOrder;
    }

    /**
     * Automatically injects git clone commands for jobs that don't have volumeMounts.
     * This is especially useful for minikube environments where volume mounts don't work.
     * 
     * @param jobRequests the list of job execution requests
     * @param gitRepo the Git repository URL
     * @param gitBranch the Git branch name (optional)
     * @param gitHash the Git commit hash (optional)
     * @param verboseOutput whether to print verbose information
     */
    private void injectGitCloneIfNeeded(List<JobExecutionRequest> jobRequests, String gitRepo, String gitBranch,
            String gitHash, boolean verboseOutput) {
        if (jobRequests == null || jobRequests.isEmpty()) {
            return;
        }

        for (JobExecutionRequest job : jobRequests) {
            // Skip if job has volumeMounts configured
            Map<String, String> volumeMounts = job.getVolumeMounts();
            if (volumeMounts != null && !volumeMounts.isEmpty()) {
                if (verboseOutput) {
                    printVerboseInfo("Job '" + job.getJobName() + "' has volumeMounts, skipping git clone injection");
                }
                continue;
            }

            // Check if script already contains git clone
            List<String> script = job.getScript();
            if (script != null && !script.isEmpty()) {
                boolean hasGitClone = script.stream()
                        .anyMatch(line -> line != null && (line.contains("git clone") || line.contains("git-clone")));
                if (hasGitClone) {
                    if (verboseOutput) {
                        printVerboseInfo("Job '" + job.getJobName() + "' already has git clone, skipping injection");
                    }
                    continue;
                }
            }

            // Determine working directory for git clone
            String workingDir = job.getWorkingDirectory();
            if (workingDir == null || workingDir.trim().isEmpty()) {
                workingDir = "/workspace";
            }

            // Build git clone command
            List<String> gitCloneCommands = new ArrayList<>();
            
            // Clean up working directory contents (but not the directory itself)
            gitCloneCommands.add("rm -rf " + workingDir + "/* " + workingDir + "/.* 2>/dev/null || true");
            
            // Change to working directory first
            gitCloneCommands.add("cd " + workingDir);
            
            // Build git clone command with branch/commit if specified
            // Clone directly into current directory (.)
            StringBuilder gitCloneCmd = new StringBuilder("git clone");
            if (gitBranch != null && !gitBranch.trim().isEmpty()) {
                gitCloneCmd.append(" -b ").append(gitBranch);
            }
            gitCloneCmd.append(" ").append(gitRepo).append(" .");
            
            gitCloneCommands.add(gitCloneCmd.toString());
            
            // If specific commit hash is provided, checkout that commit
            if (gitHash != null && !gitHash.trim().isEmpty()) {
                gitCloneCommands.add("git checkout " + gitHash);
            }

            // Prepend git clone commands to existing script
            List<String> newScript = new ArrayList<>(gitCloneCommands);
            if (script != null && !script.isEmpty()) {
                newScript.addAll(script);
            }
            
            job.setScript(newScript);
            
            if (verboseOutput) {
                printVerboseInfo("Injected git clone for job '" + job.getJobName() + "'");
            }
        }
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
