#!/usr/bin/env bats

# Test file for run command
# This file tests the run command functionality including Git validation and Pipeline Service integration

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
  description: "Test pipeline for run command testing"

stages:
  - build
  - test
  - deploy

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
    - echo "Running tests..."
  - needs:
    - package

deploy-staging:
  - stage: deploy
  - image: "python:3.11"
  - script:
    - echo "Deploying to staging..."
  - needs:
    - unit-test
EOF

    # Create a pipeline file with a different name
    cat > .pipelines/another-pipeline.yaml << 'EOF'
pipeline:
  name: "Another Pipeline"
  description: "Another test pipeline"

stages:
  - build

build-job:
  - stage: build
  - image: "python:3.11"
  - script:
    - echo "Building..."
EOF

    # Create a pipeline file outside .pipelines directory
    cat > standalone-pipeline.yaml << 'EOF'
pipeline:
  name: "Standalone Pipeline"
  description: "Pipeline outside .pipelines directory"

stages:
  - build

build-job:
  - stage: build
  - image: "python:3.11"
  - script:
    - echo "Building..."
EOF

    # Add and commit all files
    git add .
    git commit -m "Initial commit with test pipelines"
    
    # Get the current commit hash for testing
    CURRENT_COMMIT=$(git rev-parse HEAD)
    CURRENT_BRANCH=$(git branch --show-current)
}

# Teardown function - runs after each test
teardown() {
    # Clean up temporary directory
    rm -rf "$TEST_DIR"
}

# Test run command with --name option (success case)
@test "run with --name should execute pipeline successfully" {
    # Test the basic functionality with Pipeline Service integration
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline"
    
    # The command should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    # Should contain success messages about Pipeline Service
    [[ "$output" == *"Pipeline Service"* ]]
    [[ "$output" == *"Execution ID"* ]]
    [[ "$output" == *"Jobs ordered and ready"* ]]
}

# Test run command with --file option
@test "run with --file should execute pipeline successfully" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --file "standalone-pipeline.yaml"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    [[ "$output" == *"Pipeline Service"* ]]
    [[ "$output" == *"Execution ID"* ]]
}

# Test run command with --branch option (matching branch)
@test "run with --branch should validate branch correctly" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --branch "$CURRENT_BRANCH"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    [[ "$output" == *"Pipeline Service"* ]]
}

# Test run command with --commit option (matching commit)
@test "run with --commit should validate commit correctly" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --commit "$CURRENT_COMMIT"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    [[ "$output" == *"Pipeline Service"* ]]
}

# Test run command with both --branch and --commit options
@test "run with --branch and --commit should validate both correctly" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --branch "$CURRENT_BRANCH" --commit "$CURRENT_COMMIT"
    
    # Should succeed if Pipeline Service is running
    [ "$status" -eq 0 ]
    [[ "$output" == *"Pipeline Service"* ]]
}

# Test run command with wrong branch
@test "run with wrong --branch should fail with branch mismatch" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --branch "wrong-branch"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"Branch mismatch"* ]]
    [[ "$output" == *"Expected: wrong-branch"* ]]
    [[ "$output" == *"Current:"* ]]
}

# Test run command with wrong commit
@test "run with wrong --commit should fail with commit mismatch" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --commit "wrong-commit"
    
    [ "$status" -ne 0 ]
    # Either old format (Commit mismatch) or new format (Invalid commit hash)
    [[ "$output" == *"commit"* ]] || [[ "$output" == *"Commit"* ]]
}

# Test run command with uncommitted changes
@test "run with uncommitted changes should fail" {
    # Create an uncommitted file
    echo "uncommitted content" > uncommitted-file.txt
    
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"Uncommitted changes detected"* ]]
    [[ "$output" == *"uncommitted-file.txt"* ]]
    [[ "$output" == *"Please commit or stash your changes"* ]]
}

# Test run command with modified file
@test "run with modified file should fail" {
    # Modify an existing file in a way that doesn't break YAML or change pipeline name
    echo "# Modified comment" >> .pipelines/test-pipeline.yaml
    
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"Uncommitted changes detected"* ]]
    [[ "$output" == *"Modified files"* ]]
    [[ "$output" == *".pipelines/test-pipeline.yaml"* ]]
}

# Test run command with both --name and --file (should fail)
@test "run with both --name and --file should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --file "standalone-pipeline.yaml"
    
    [ "$status" -ne 0 ]
    # Should show usage error or validation error
    [[ "$output" == *"Usage"* ]] || [[ "$output" == *"Error"* ]] || [[ "$output" == *"cannot"* ]]
}

# Test run command without --name or --file (should fail)
@test "run without --name or --file should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" run
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage"* ]] || [[ "$output" == *"Error"* ]] || [[ "$output" == *"required"* ]]
}

# Test run command with non-existent pipeline name
@test "run with non-existent pipeline name should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "non-existent-pipeline"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"Pipeline not found"* ]] || [[ "$output" == *"File does not exist"* ]] || [[ "$output" == *"Error"* ]]
}

# Test run command with non-existent file
@test "run with non-existent file should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --file "non-existent.yaml"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"File does not exist"* ]] || [[ "$output" == *"Error"* ]]
}

# Test run command with verbose flag
@test "run with verbose flag should show verbose output" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --verbose
    
    [ "$status" -eq 0 ]
    # Should contain verbose output about Git state or Pipeline Service
    [[ "$output" == *"Current Git state"* ]] || [[ "$output" == *"Pipeline Service"* ]]
}

# Test run command with no-color flag
@test "run with no-color flag should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --name "Test Pipeline" --no-color
    
    [ "$status" -eq 0 ]
    # Should not contain ANSI color codes
    [[ "$output" != *$'\033'* ]]
}

# Test run command help
@test "run help should show usage" {
    run "$BATS_TEST_DIRNAME/../../cicd" run --help
    
    [ "$status" -eq 0 ]
    [[ "$output" == *"Run a pipeline configuration locally"* ]]
    [[ "$output" == *"--name"* ]]
    [[ "$output" == *"--file"* ]]
    [[ "$output" == *"--branch"* ]]
    [[ "$output" == *"--commit"* ]]
}

# Test run command with invalid YAML file
@test "run with invalid YAML should fail" {
    cat > .pipelines/invalid-pipeline.yaml << 'EOF'
pipeline:
  name: 123  # Invalid: should be string
  description: "Invalid pipeline"

stages:
  - build

compile:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Building..."
EOF

    run "$BATS_TEST_DIRNAME/../../cicd" run --name "invalid-pipeline"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"wrong type of value given for"* ]] || [[ "$output" == *"Error"* ]]
}

# Test run command with pipeline containing circular dependencies
@test "run with circular dependencies should fail" {
    cat > .pipelines/circular-pipeline.yaml << 'EOF'
pipeline:
  name: "Circular Pipeline"
  description: "Pipeline with circular dependency"

stages:
  - build

job1:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Job 1"
  - needs:
    - job2

job2:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Job 2"
  - needs:
    - job1
EOF

    run "$BATS_TEST_DIRNAME/../../cicd" run --name "circular-pipeline"
    
    [ "$status" -ne 0 ]
    [[ "$output" == *"cycle detected"* ]] || [[ "$output" == *"Error"* ]]
}

# Test run command in non-Git directory
@test "run in non-Git directory should fail" {
    # Create a directory without Git
    NON_GIT_DIR=$(mktemp -d)
    cd "$NON_GIT_DIR"
    
    # Create a pipeline file
    cat > test.yaml << 'EOF'
pipeline:
  name: "Test"
  description: "Test pipeline"

stages:
  - build

build:
  - stage: build
  - image: "python:3.11"
  - script:
    - echo "Building..."
EOF

    run "$BATS_TEST_DIRNAME/../../cicd" run --file "test.yaml"
    
    [ "$status" -ne 0 ]
    # Error may be "Not in a Git repository" or "Uncommitted changes" (if JGit finds parent git)
    # Both start with "Error:" so check for that
    [[ "$output" == *"Error:"* ]]
    
    # Clean up
    rm -rf "$NON_GIT_DIR"
}
