package com.company.cicd.cli;

import com.company.cicd.cli.commands.VerifyCommand;
import picocli.CommandLine;
import picocli.CommandLine.Command;

/**
 * Main CLI application for the CI/CD pipeline validation system.
 * This is the entry point for the command-line interface.
 */
@Command(
    name = "cicd",
    mixinStandardHelpOptions = true,
    version = "1.0.0-SNAPSHOT",
    description = "CI/CD Pipeline Configuration Validation Tool",
    subcommands = {VerifyCommand.class}
)
public class CicdCliApplication {
    
    /**
     * Main entry point for the CLI application.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        int exitCode = new CommandLine(new CicdCliApplication())
                .setCaseInsensitiveEnumValuesAllowed(true)
                .execute(args);
        System.exit(exitCode);
    }
}
