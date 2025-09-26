package com.company.cicd.cli.commands;

import com.company.cicd.cli.validation.PipelineValidator;
import com.company.cicd.common.model.PipelineConfiguration;
import com.company.cicd.common.validation.ValidationResult;
import com.company.cicd.common.yaml.ParseResult;
import com.company.cicd.common.yaml.YamlParser;
import org.fusesource.jansi.Ansi;
import org.fusesource.jansi.AnsiConsole;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Command for verifying YAML pipeline configuration files.
 * This command validates the structure and content of pipeline configuration files.
 */
@Command(
    name = "verify",
    description = "Verify and validate a YAML pipeline configuration file",
    mixinStandardHelpOptions = true
)
public class VerifyCommand implements Runnable {
    
    @Parameters(
        index = "0",
        description = "Path to the YAML configuration file to verify (relative to repository root)",
        defaultValue = ".pipeline/pipeline.yaml"
    )
    String filePath;
    
    @Option(
        names = {"-v", "--verbose"},
        description = "Enable verbose output"
    )
    boolean verbose = false;
    
    @Option(
        names = {"--no-color"},
        description = "Disable colored output"
    )
    boolean noColor = false;
    
    private final YamlParser yamlParser;
    private final PipelineValidator validator;
    
    /**
     * Default constructor.
     */
    public VerifyCommand() {
        this.yamlParser = new YamlParser();
        this.validator = new PipelineValidator();
    }
    
    /**
     * Constructor for dependency injection (useful for testing).
     *
     * @param yamlParser the YAML parser to use
     * @param validator the pipeline validator to use
     */
    public VerifyCommand(YamlParser yamlParser, PipelineValidator validator) {
        this.yamlParser = yamlParser;
        this.validator = validator;
    }
    
    @Override
    public void run() {
        int exitCode = execute();
        System.exit(exitCode);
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
            // Resolve the file path relative to current working directory
            Path resolvedPath = resolveFilePath(filePath);
            
            if (verbose) {
                printVerboseInfo("Verifying pipeline configuration file: " + resolvedPath);
            }
            
            // Parse the YAML file
            ParseResult<PipelineConfiguration> parseResult = yamlParser.parseFile(resolvedPath.toString());
            
            if (parseResult.isFailure()) {
                printParseErrors(parseResult.getValidationResult());
                return 1;
            }
            
            // Validate the parsed configuration
            PipelineConfiguration config = parseResult.getResult();
            ValidationResult validationResult = validator.validate(config, resolvedPath.toString());
            
            // Print results
            if (validationResult.isValid()) {
                printSuccess(validationResult);
                return 0;
            } else {
                printValidationErrors(validationResult);
                return 1;
            }
            
        } catch (Exception e) {
            printError("Unexpected error occurred: " + e.getMessage());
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
     * Resolves the file path relative to the current working directory.
     *
     * @param filePath the file path to resolve
     * @return the resolved path
     */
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
     * Prints parse errors to the console.
     *
     * @param validationResult the validation result containing parse errors
     */
    protected void printParseErrors(ValidationResult validationResult) {
        System.err.println(colorize("Error: Failed to parse YAML file", Ansi.Color.RED));
        System.err.println();
        
        for (String errorMessage : validationResult.getFormattedErrors()) {
            System.err.println(colorize(errorMessage, Ansi.Color.RED));
        }
    }
    
    /**
     * Prints validation errors to the console.
     *
     * @param validationResult the validation result containing validation errors
     */
    protected void printValidationErrors(ValidationResult validationResult) {
        System.err.println(colorize("Error: Pipeline configuration validation failed", Ansi.Color.RED));
        System.err.println();
        
        for (String errorMessage : validationResult.getFormattedErrors()) {
            System.err.println(colorize(errorMessage, Ansi.Color.RED));
        }
        
        System.err.println();
        System.err.println(colorize("Validation failed with " + validationResult.getErrorCount() + " error(s)", 
                                  Ansi.Color.YELLOW));
    }
    
    /**
     * Prints success message to the console.
     *
     * @param validationResult the validation result (for summary)
     */
    protected void printSuccess(ValidationResult validationResult) {
        System.out.println(colorize("✓ Pipeline configuration is valid", Ansi.Color.GREEN));
        
        if (verbose) {
            System.out.println();
            System.out.println("Validation Summary:");
            System.out.println("  File: " + validationResult.getFilePath());
            System.out.println("  Status: Valid");
            System.out.println("  Errors: 0");
        }
    }
    
    /**
     * Prints an error message to the console.
     *
     * @param message the error message
     */
    protected void printError(String message) {
        System.err.println(colorize("Error: " + message, Ansi.Color.RED));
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
     * @param text the text to colorize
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
