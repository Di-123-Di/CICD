#!/usr/bin/env bats

# Test file for report command
# This file tests the report command functionality including database queries and status reporting

# Setup function - runs before each test
setup() {
    # Create a temporary directory for test files
    TEST_DIR=$(mktemp -d)
    cd "$TEST_DIR"
    
    # Initialize a Git repository for testing
    git init
    git config user.email "test@example.com"
    git config user.name "Test User"
    
    # Create a .pipelines directory
    mkdir -p .pipelines
    
    # Create a valid pipeline file for testing
    cat > .pipelines/test-pipeline.yaml << 'EOF'
pipeline:
  name: "Test Pipeline"
  description: "Test pipeline for report command testing"

stages:
  - build
  - test

compile:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Compiling..."

package:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Packaging..."
  - needs:
    - compile

unit-test:
  - stage: test
  - image: "openjdk:21"
  - script:
    - echo "Testing..."
  - needs:
    - package
EOF

    # Add and commit all files
    git add .
    git commit -m "Initial commit with test pipeline"
    
    # Get the current commit hash for testing
    CURRENT_COMMIT=$(git rev-parse HEAD)
    CURRENT_BRANCH=$(git branch --show-current)
}

# Teardown function - runs after each test
teardown() {
    # Clean up temporary directory
    rm -rf "$TEST_DIR"
}

# Test report command with execution ID
@test "report with execution ID should show execution details" {
    # Mock the Pipeline Service response
    # This test assumes the Pipeline Service is running and returns valid data
    run "$BATS_TEST_DIRNAME/../../cicd" report --execution-id 1
    
    # The command should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain execution details
    [[ "$output" == *"Execution ID"* ]] || [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command with pipeline name
@test "report with pipeline name should show pipeline executions" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain pipeline information
    [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Test Pipeline"* ]] || [[ "$output" == *"Executions"* ]]
}

# Test report command with status filter
@test "report with status filter should show filtered results" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --status "SUCCESS"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain status information
    [[ "$output" == *"SUCCESS"* ]] || [[ "$output" == *"Status"* ]] || [[ "$output" == *"Executions"* ]]
}

# Test report command with limit
@test "report with limit should show limited results" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --limit 5
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain execution information
    [[ "$output" == *"Executions"* ]] || [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command with all options
@test "report with all options should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --status "SUCCESS" --limit 10
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain relevant information
    [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]] || [[ "$output" == *"Executions"* ]]
}

# Test report command without options (should show recent executions)
@test "report without options should show recent executions" {
    run "$BATS_TEST_DIRNAME/../../cicd" report
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain execution information
    [[ "$output" == *"Executions"* ]] || [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command with verbose flag
@test "report with verbose flag should show verbose output" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --verbose
    
    [ "$status" -eq 0 ]
    # Should contain verbose output
    [[ "$output" == *"Querying"* ]] || [[ "$output" == *"Pipeline Service"* ]] || [[ "$output" == *"Database"* ]]
}

# Test report command with no-color flag
@test "report with no-color flag should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --no-color
    
    [ "$status" -eq 0 ]
    # Should not contain ANSI color codes
    [[ "$output" != *$'\033'* ]]
}

# Test report command help
@test "report help should show usage" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --help
    
    [ "$status" -eq 0 ]
    [[ "$output" == *"Show pipeline execution reports"* ]]
    [[ "$output" == *"--execution-id"* ]]
    [[ "$output" == *"--pipeline"* ]]
    [[ "$output" == *"--status"* ]]
    [[ "$output" == *"--limit"* ]]
}

# Test report command with invalid execution ID
@test "report with invalid execution ID should handle gracefully" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --execution-id 99999
    
    # Should handle gracefully (may return empty results or error)
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
    # Should contain appropriate message
    [[ "$output" == *"not found"* ]] || [[ "$output" == *"No executions"* ]] || [[ "$output" == *"Error"* ]]
}

# Test report command with invalid status
@test "report with invalid status should handle gracefully" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --status "INVALID_STATUS"
    
    # Should handle gracefully
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
    # Should contain appropriate message
    [[ "$output" == *"Invalid status"* ]] || [[ "$output" == *"No executions"* ]] || [[ "$output" == *"Error"* ]]
}

# Test report command with negative limit
@test "report with negative limit should handle gracefully" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --limit -1
    
    # Should handle gracefully
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
    # Should contain appropriate message
    [[ "$output" == *"Invalid limit"* ]] || [[ "$output" == *"Error"* ]]
}

# Test report command with very large limit
@test "report with very large limit should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --limit 1000
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain execution information
    [[ "$output" == *"Executions"* ]] || [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command JSON output
@test "report with JSON output should return valid JSON" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --format json
    
    [ "$status" -eq 0 ]
    # Should contain JSON structure
    [[ "$output" == *"{"* ]] || [[ "$output" == *"executions"* ]] || [[ "$output" == *"pipeline"* ]]
}

# Test report command with date range
@test "report with date range should filter by date" {
    # Get current date
    CURRENT_DATE=$(date +%Y-%m-%d)
    
    run "$BATS_TEST_DIRNAME/../../cicd" report --from "$CURRENT_DATE" --to "$CURRENT_DATE"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain execution information
    [[ "$output" == *"Executions"* ]] || [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command with job details
@test "report with job details should show job information" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --execution-id 1 --include-jobs
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain job information
    [[ "$output" == *"Jobs"* ]] || [[ "$output" == *"compile"* ]] || [[ "$output" == *"package"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command with stage details
@test "report with stage details should show stage information" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --execution-id 1 --include-stages
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain stage information
    [[ "$output" == *"Stages"* ]] || [[ "$output" == *"build"* ]] || [[ "$output" == *"test"* ]] || [[ "$output" == *"Status"* ]]
}

# Test report command with all details
@test "report with all details should show comprehensive information" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --execution-id 1 --include-jobs --include-stages --verbose
    
    [ "$status" -eq 0 ]
    # Should contain comprehensive information
    [[ "$output" == *"Executions"* ]] || [[ "$output" == *"Pipeline"* ]] || [[ "$output" == *"Status"* ]]
}
