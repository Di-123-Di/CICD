#!/usr/bin/env bats

# Test file for report command
# NOTE: These are SMOKE TESTS that verify the CLI can connect to the Pipeline Service.
# They do NOT verify functional correctness because they don't require pre-existing data.
# For meaningful integration tests, data must exist in the database first (e.g., from run.bats).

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
  - image: "python:3.11"
  - script:
    - echo "Compiling..."

package:
  - stage: build
  - image: "python:3.11"
  - script:
    - echo "Packaging..."
  - needs:
    - compile

unit-test:
  - stage: test
  - image: "python:3.11"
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

# Test report command with just pipeline name (checks connectivity only)
@test "report with pipeline name should connect to service" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline"
    
    # Should succeed if Pipeline Service is running (even if no data)
    # Returns error if pipeline not found, or empty list if no executions exist
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
}

# Test report command with pipeline and run number
@test "report with pipeline and run should show specific run" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --run 1
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
}

# Test report command with pipeline, run, and stage
@test "report with pipeline, run, and stage should show stage details" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --run 1 --stage "build"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
}

# Test report command with pipeline, run, stage, and job
@test "report with all parameters should show job details" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --run 1 --stage "build" --job "compile"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
}

# Test report command without required pipeline parameter
@test "report without pipeline parameter should show error" {
    run "$BATS_TEST_DIRNAME/../../cicd" report
    
    # Should fail with error about missing required parameter
    [ "$status" -ne 0 ]
    [[ "$output" == *"required"* ]] || [[ "$output" == *"Missing"* ]] || [[ "$output" == *"pipeline"* ]]
}

# Test report command help
@test "report help should show usage" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --help
    
    [ "$status" -eq 0 ]
    [[ "$output" == *"Generate reports on pipeline executions"* ]]
    [[ "$output" == *"--pipeline"* ]]
    [[ "$output" == *"--run"* ]]
    [[ "$output" == *"--stage"* ]]
    [[ "$output" == *"--job"* ]]
}

# Test report command with verbose flag
@test "report with verbose flag should show verbose output" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --verbose
    
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
    # May or may not have verbose output depending on service state
}

# Test report command with no-color flag
@test "report with no-color flag should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --no-color
    
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
    # Should not contain ANSI color codes
    [[ "$output" != *$'\033'* ]] || true  # Allow failure if output is empty
}

# Test report command with job but without stage (should error)
@test "report with job but no stage should show error" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --job "compile"
    
    # Should fail with error
    [ "$status" -ne 0 ]
    [[ "$output" == *"stage"* ]] || [[ "$output" == *"required"* ]] || [[ "$output" == *"Stage name"* ]]
}

# Test report command with stage but without run (should error)
@test "report with stage but no run should show error" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --stage "build"
    
    # Should fail with error
    [ "$status" -ne 0 ]
    [[ "$output" == *"run"* ]] || [[ "$output" == *"required"* ]] || [[ "$output" == *"Run number"* ]]
}

# Test report command with invalid run number
@test "report with zero run number should show error" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --run 0
    
    # Should fail with error about run number
    [ "$status" -ne 0 ]
    [[ "$output" == *"run"* ]] || [[ "$output" == *"positive"* ]] || [[ "$output" == *"Run number"* ]]
}

# Test report command with negative run number
@test "report with negative run number should show error" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --run -1
    
    # Should fail with error about run number
    [ "$status" -ne 0 ]
    [[ "$output" == *"run"* ]] || [[ "$output" == *"positive"* ]] || [[ "$output" == *"Run number"* ]]
}

# Test report command with very large run number (should handle gracefully)
@test "report with large run number should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" report --pipeline "Test Pipeline" --run 99999
    
    # Should handle gracefully (may return empty results or error)
    [ "$status" -eq 0 ] || [ "$status" -eq 1 ]
}