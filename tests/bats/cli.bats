#!/usr/bin/env bats

# Test file for CLI application
# This file tests the main CLI functionality and help commands

# Test main help command
@test "main help should show available commands" {
    run ./cicd --help
    [ "$status" -eq 0 ]
    [[ "$output" == *"CI/CD Pipeline Configuration Validation Tool"* ]]
    [[ "$output" == *"Commands:"* ]]
    [[ "$output" == *"verify"* ]]
    [[ "$output" == *"dryrun"* ]]
}

# Test version command
@test "version command should show version" {
    run ./cicd --version
    [ "$status" -eq 0 ]
    [[ "$output" == *"1.0.0-SNAPSHOT"* ]]
}

# Test invalid command
@test "invalid command should show error" {
    run ./cicd invalid-command
    [ "$status" -ne 0 ]
    [[ "$output" == *"Unmatched argument"* ]]
}

# Test no arguments
@test "no arguments should show help" {
    run ./cicd
    [ "$status" -ne 0 ]
    [[ "$output" == *"Missing required subcommand"* ]]
}

# Test verify command help
@test "verify help should show verify usage" {
    run ./cicd verify --help
    [ "$status" -eq 0 ]
    [[ "$output" == *"Verify and validate a YAML pipeline configuration file"* ]]
    [[ "$output" == *"filePath"* ]]
    [[ "$output" == *"--verbose"* ]]
    [[ "$output" == *"--no-color"* ]]
}

# Test dryrun command help
@test "dryrun help should show dryrun usage" {
    run ./cicd dryrun --help
    [ "$status" -eq 0 ]
    [[ "$output" == *"Generate execution plan for a YAML pipeline configuration file"* ]]
    [[ "$output" == *"filePath"* ]]
    [[ "$output" == *"--verbose"* ]]
    [[ "$output" == *"--no-color"* ]]
}
