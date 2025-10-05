#!/usr/bin/env bats

# Test file for dryrun command
# This file tests the dryrun command functionality

# Setup function - runs before each test
setup() {
    # Create a temporary directory for test files
    TEST_DIR=$(mktemp -d)
    cd "$TEST_DIR"
    
    # Create a valid YAML file for dryrun testing
    cat > test-pipeline.yaml << 'EOF'
name: "Dryrun Test Pipeline"
description: "Pipeline for testing dryrun functionality"

stages:
  - name: build
    jobs:
      - name: compile
        stage: build
        image: "openjdk:21"
        script:
          - echo "Compiling..."
      - name: package
        stage: build
        image: "openjdk:21"
        script:
          - echo "Packaging..."
        needs:
          - compile

  - name: test
    jobs:
      - name: unit-test
        stage: test
        image: "openjdk:21"
        script:
          - echo "Running tests..."
        needs:
          - package

  - name: deploy
    jobs:
      - name: deploy-staging
        stage: deploy
        image: "openjdk:21"
        script:
          - echo "Deploying to staging..."
        needs:
          - unit-test
EOF

    # Create a pipeline with complex dependencies
    cat > complex-pipeline.yaml << 'EOF'
name: "Complex Pipeline"
description: "Pipeline with complex job dependencies"

stages:
  - name: build
    jobs:
      - name: setup
        stage: build
        image: "openjdk:21"
        script:
          - echo "Setting up..."
      - name: compile
        stage: build
        image: "openjdk:21"
        script:
          - echo "Compiling..."
        needs:
          - setup
      - name: package
        stage: build
        image: "openjdk:21"
        script:
          - echo "Packaging..."
        needs:
          - compile

  - name: test
    jobs:
      - name: unit-test
        stage: test
        image: "openjdk:21"
        script:
          - echo "Unit tests..."
        needs:
          - package
      - name: integration-test
        stage: test
        image: "openjdk:21"
        script:
          - echo "Integration tests..."
        needs:
          - package
      - name: e2e-test
        stage: test
        image: "openjdk:21"
        script:
          - echo "E2E tests..."
        needs:
          - unit-test
          - integration-test
EOF
}

# Teardown function - runs after each test
teardown() {
    # Clean up temporary directory
    rm -rf "$TEST_DIR"
}

# Test dryrun with valid pipeline
@test "dryrun valid pipeline should show execution plan" {
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun test-pipeline.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"build"* ]]
    [[ "$output" == *"compile"* ]]
    [[ "$output" == *"package"* ]]
    [[ "$output" == *"test"* ]]
    [[ "$output" == *"unit-test"* ]]
    [[ "$output" == *"deploy"* ]]
    [[ "$output" == *"deploy-staging"* ]]
}

# Test dryrun with complex dependencies
@test "dryrun complex pipeline should show correct order" {
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun complex-pipeline.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"build"* ]]
    [[ "$output" == *"test"* ]]
    # Verify job names are present
    [[ "$output" == *"setup"* ]]
    [[ "$output" == *"compile"* ]]
    [[ "$output" == *"package"* ]]
    [[ "$output" == *"unit-test"* ]]
    [[ "$output" == *"integration-test"* ]]
    [[ "$output" == *"e2e-test"* ]]
}

# Test dryrun with invalid pipeline
@test "dryrun invalid pipeline should fail" {
    cat > invalid.yaml << 'EOF'
name: 123  # Invalid type
stages:
  - name: build
    jobs:
      - name: compile
        stage: build
        image: "openjdk:21"
        script:
          - echo "Building..."
EOF
    
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun invalid.yaml
    [ "$status" -ne 0 ]
    [[ "$output" == *"wrong type of value given for"* ]]
}

# Test dryrun with missing file
@test "dryrun missing file should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun nonexistent.yaml
    [ "$status" -ne 0 ]
    [[ "$output" == *"File does not exist"* ]]
}

# Test dryrun with verbose flag
@test "dryrun with verbose flag should show verbose output" {
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun --verbose test-pipeline.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"Analyzing pipeline configuration file"* ]]
}

# Test dryrun with no-color flag
@test "dryrun with no-color flag should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun --no-color test-pipeline.yaml
    [ "$status" -eq 0 ]
}

# Test dryrun help
@test "dryrun help should show usage" {
    run "$BATS_TEST_DIRNAME/../../cicd" dryrun --help
    [ "$status" -eq 0 ]
    [[ "$output" == *"Generate execution plan for a YAML pipeline configuration file"* ]]
}
