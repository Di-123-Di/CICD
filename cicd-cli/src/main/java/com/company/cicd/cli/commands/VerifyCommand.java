package com.company.cicd.cli.commands;

import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationError;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.YamlParser;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.fusesource.jansi.Ansi;
import org.fusesource.jansi.AnsiConsole;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Command for verifying YAML pipeline configuration files.
 * This command validates the structure and content of pipeline configuration
 * files.
 */
@Command(name = "verify", description = "Verify and validate a YAML pipeline configuration file", mixinStandardHelpOptions = true)
public class VerifyCommand implements Runnable {

    @Parameters(index = "0", description = "Path to the YAML configuration file or directory to verify (relative to repository root). If a directory is provided, all YAML files in that directory will be verified.", defaultValue = ".pipelines/valid-pipeline.yaml")
    String filePath;

    @Option(names = { "-v", "--verbose" }, description = "Enable verbose output")
    boolean verbose = false;

    @Option(names = { "--no-color" }, description = "Disable colored output")
    boolean noColor = false;

    private final YamlParser yamlParser;
    private final PipelineValidator validator;

    /**
     * Default constructor.
     */
    public VerifyCommand() {
        this.yamlParser = new YamlParser();
        this.validator = null; // Will be initialized with filename in execute()
    }

    /**
     * Constructor for dependency injection (useful for testing).
     *
     * @param yamlParser the YAML parser to use
     * @param validator  the pipeline validator to use
     */
    public VerifyCommand(YamlParser yamlParser, PipelineValidator validator) {
        this.yamlParser = yamlParser;
        this.validator = validator;
    }

    @Override
    @SuppressFBWarnings("DM_EXIT")
    public void run() {
        // Execute the verification logic and get the exit code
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
        StackTraceElement[] stackTrace = Thread.currentThread().getStackTrace();
        for (StackTraceElement element : stackTrace) {
            String className = element.getClassName();
            if (className.contains("junit") ||
                    className.contains("test") ||
                    className.contains("surefire") ||
                    className.contains("maven") ||
                    className.contains("VerifyCommandTest") ||
                    className.contains("TestableVerifyCommand")) {
                return true;
            }
        }

        return false;
    }

    /**
     * Executes the verification logic and returns the exit code.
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
            // Resolve the path relative to current working directory
            Path resolvedPath = resolvePath(filePath);
            File pathFile = resolvedPath.toFile();

            // Check if it's a directory or a file
            if (pathFile.isDirectory()) {
                return verifyDirectory(resolvedPath);
            } else {
                return verifySingleFile(resolvedPath);
            }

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
     * Verifies a single pipeline configuration file.
     *
     * @param filePathToVerify the path to the file to verify
     * @return the exit code (0 for success, 1 for failure)
     */
    private int verifySingleFile(Path filePathToVerify) {
        String filename = filePathToVerify.toString();

        if (verbose) {
            printVerboseInfo("Verifying pipeline configuration file: " + filePathToVerify);
        }

        // Parse the YAML file with location information
        ValidationResult<PipelineConfiguration> parseResult = yamlParser.parseFileWithLocation(filename);

        // Collect all errors from parsing
        List<ValidationError> allErrors = new ArrayList<>();
        if (parseResult.isInvalid()) {
            allErrors.addAll(parseResult.getErrors());
        }

        // Extract job positions for better error reporting
        String yamlContent;
        try {
            yamlContent = new String(Files.readAllBytes(filePathToVerify), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            System.err.println(colorize("Error: Failed to read file: " + e.getMessage(), Ansi.Color.RED));
            return 1;
        }
        java.util.Map<String, Integer> jobPositions = yamlParser.extractJobPositions(yamlContent);

        // Validate the parsed configuration with position information
        PipelineValidator pipelineValidator;
        if (this.validator != null) {
            pipelineValidator = this.validator;
        } else {
            pipelineValidator = new PipelineValidator(filename, jobPositions);
        }
        // Always validate if we have a configuration (even if parsing had errors)
        if (parseResult.getResult() != null) {
            ValidationResult<Void> validationResult = pipelineValidator.validate(parseResult.getResult());
            allErrors.addAll(validationResult.getErrors());
        }

        // Print results
        if (allErrors.isEmpty()) {
            printSuccess();
            return 0;
        } else {
            printValidationErrors(allErrors);
            return 1;
        }
    }

    /**
     * Verifies all YAML files in a directory and checks for duplicate pipeline
     * names.
     *
     * @param directoryPath the path to the directory to verify
     * @return the exit code (0 for success, 1 for failure)
     */
    private int verifyDirectory(Path directoryPath) {
        if (verbose) {
            printVerboseInfo("Verifying all YAML files in directory: " + directoryPath);
        }

        // Find all YAML files in the directory recursively
        List<Path> yamlFiles = findYamlFiles(directoryPath);

        if (yamlFiles.isEmpty()) {
            System.err.println(colorize("Error: No YAML files found in directory: " + directoryPath, Ansi.Color.RED));
            return 1;
        }

        if (verbose) {
            printVerboseInfo("Found " + yamlFiles.size() + " YAML file(s) to verify");
        }

        // Track pipeline names for uniqueness check
        Map<String, List<Path>> pipelineNames = new HashMap<>();
        List<ValidationError> allErrors = new ArrayList<>();
        boolean hasErrors = false;

        // Verify each file
        for (Path yamlFile : yamlFiles) {
            String filename = yamlFile.toString();

            if (verbose) {
                printVerboseInfo("Verifying: " + yamlFile);
            }

            // Parse the YAML file
            ValidationResult<PipelineConfiguration> parseResult = yamlParser.parseFileWithLocation(filename);

            // Collect errors from parsing
            List<ValidationError> fileErrors = new ArrayList<>();
            if (parseResult.isInvalid()) {
                fileErrors.addAll(parseResult.getErrors());
            }

            // Extract job positions for better error reporting
            String yamlContent;
            try {
                yamlContent = new String(Files.readAllBytes(yamlFile), java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException e) {
                ValidationError error = new ValidationError(
                        filename, 1, 1,
                        "Failed to read file: " + e.getMessage(),
                        ValidationError.ErrorType.YAML_PARSE_ERROR);
                fileErrors.add(error);
                allErrors.addAll(fileErrors);
                hasErrors = true;
                continue;
            }

            java.util.Map<String, Integer> jobPositions = yamlParser.extractJobPositions(yamlContent);

            // Validate the parsed configuration
            PipelineValidator pipelineValidator;
            if (this.validator != null) {
                pipelineValidator = this.validator;
            } else {
                pipelineValidator = new PipelineValidator(filename, jobPositions);
            }

            // Always validate if we have a configuration (even if parsing had errors)
            if (parseResult.getResult() != null) {
                ValidationResult<Void> validationResult = pipelineValidator.validate(parseResult.getResult());
                fileErrors.addAll(validationResult.getErrors());

                // Track pipeline name for uniqueness check
                String pipelineName = parseResult.getResult().getName();
                if (pipelineName != null && !pipelineName.trim().isEmpty()) {
                    pipelineNames.computeIfAbsent(pipelineName, k -> new ArrayList<>()).add(yamlFile);
                }
            }

            if (!fileErrors.isEmpty()) {
                allErrors.addAll(fileErrors);
                hasErrors = true;
            }
        }

        // Check for duplicate pipeline names across all files
        for (Map.Entry<String, List<Path>> entry : pipelineNames.entrySet()) {
            if (entry.getValue().size() > 1) {
                String pipelineName = entry.getKey();
                for (Path duplicateFilePath : entry.getValue()) {
                    ValidationError error = new ValidationError(
                            duplicateFilePath.toString(), 1, 1,
                            "duplicate pipeline name `" + pipelineName + "`",
                            ValidationError.ErrorType.DUPLICATE_NAME);
                    allErrors.add(error);
                    hasErrors = true;
                }
            }
        }

        // Print results
        if (!hasErrors) {
            printSuccess(yamlFiles.size());
            return 0;
        } else {
            printValidationErrors(allErrors);
            return 1;
        }
    }

    /**
     * Finds all YAML files in a directory recursively.
     *
     * @param directoryPath the directory to search
     * @return list of YAML file paths
     */
    private List<Path> findYamlFiles(Path directoryPath) {
        List<Path> yamlFiles = new ArrayList<>();

        try (Stream<Path> paths = Files.walk(directoryPath)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> {
                        // Use Locale.ROOT for case conversion to avoid i18n issues
                        java.nio.file.Path fileNamePath = path.getFileName();
                        String fileName;
                        if (fileNamePath != null) {
                            fileName = fileNamePath.toString().toLowerCase(java.util.Locale.ROOT);
                        } else {
                            fileName = "";
                        }
                        return fileName.endsWith(".yaml") || fileName.endsWith(".yml");
                    })
                    .forEach(yamlFiles::add);
        } catch (java.io.IOException e) {
            System.err.println(colorize("Error: Failed to read directory: " + e.getMessage(), Ansi.Color.RED));
        }

        return yamlFiles;
    }

    /**
     * Resolves the path (file or directory) relative to the current working
     * directory.
     *
     * @param path the path to resolve
     * @return the resolved path
     */
    private Path resolvePath(String path) {
        Path currentDir = Paths.get(System.getProperty("user.dir"));
        Path resolvedPath = currentDir.resolve(path).normalize();

        // Check if the path exists
        if (!resolvedPath.toFile().exists()) {
            throw new IllegalArgumentException("Path does not exist: " + resolvedPath);
        }

        return resolvedPath;
    }

    /**
     * Prints validation errors to stderr in the required format.
     *
     * @param errors the list of validation errors
     */
    protected void printValidationErrors(java.util.List<ValidationError> errors) {
        if (errors == null || errors.isEmpty()) {
            return;
        }

        for (ValidationError error : errors) {
            System.err.println(error.format());
        }
    }

    /**
     * Prints success message to the console.
     */
    protected void printSuccess() {
        System.out.println(colorize("✓ Pipeline configuration is valid", Ansi.Color.GREEN));

        if (verbose) {
            System.out.println();
            System.out.println("Validation Summary:");
            System.out.println("  Status: Valid");
        }
    }

    /**
     * Prints success message for directory verification.
     *
     * @param fileCount the number of files verified
     */
    protected void printSuccess(int fileCount) {
        System.out.println(
                colorize("✓ All pipeline configurations are valid (" + fileCount + " file(s))", Ansi.Color.GREEN));

        if (verbose) {
            System.out.println();
            System.out.println("Validation Summary:");
            System.out.println("  Files verified: " + fileCount);
            System.out.println("  Status: All valid");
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