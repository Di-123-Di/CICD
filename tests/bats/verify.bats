#!/usr/bin/env bats

# Test file for verify command
# This file tests the verify command functionality

# Setup function - runs before each test
setup() {
    # Create a temporary directory for test files
    TEST_DIR=$(mktemp -d)
    cd "$TEST_DIR"
    
    # Create a valid YAML file for testing
    cat > valid-pipeline.yaml << 'EOF'
name: "Test Pipeline"
description: "Test pipeline for Bats testing"

stages:
  - name: build
    jobs:
      - name: compile
        stage: build
        image: "openjdk:21"
        script:
          - echo "Building..."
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
          - echo "Testing..."
        needs:
          - package
EOF

    # Create an invalid YAML file for testing
    cat > invalid-pipeline.yaml << 'EOF'
name: 123  # Invalid: should be string
description: "Invalid pipeline"

stages:
  - name: build
    jobs:
      - name: compile
        stage: build
        image: "openjdk:21"
        script:
          - echo "Building..."
EOF

    # Create a pipeline with circular dependency
    cat > circular-pipeline.yaml << 'EOF'
name: "Circular Pipeline"
description: "Pipeline with circular dependency"

stages:
  - name: build
    jobs:
      - name: job1
        stage: build
        image: "openjdk:21"
        script:
          - echo "Job 1"
        needs:
          - job2
      - name: job2
        stage: build
        image: "openjdk:21"
        script:
          - echo "Job 2"
        needs:
          - job1
EOF
}

# Teardown function - runs after each test
teardown() {
    # Clean up temporary directory
    rm -rf "$TEST_DIR"
}

# Test valid pipeline verification
@test "verify valid pipeline should succeed" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify valid-pipeline.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"Pipeline configuration is valid"* ]]
}

# Test invalid pipeline verification
@test "verify invalid pipeline should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify invalid-pipeline.yaml
    [ "$status" -ne 0 ]
    [[ "$output" == *"wrong type of value given for"* ]]
}

# Test circular dependency detection
@test "verify circular dependency should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify circular-pipeline.yaml
    [ "$status" -ne 0 ]
    [[ "$output" == *"cycle detected"* ]]
}

# Test missing file
@test "verify missing file should fail" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify nonexistent.yaml
    [ "$status" -ne 0 ]
    [[ "$output" == *"File does not exist"* ]]
}

# Test verbose output
@test "verify with verbose flag should show verbose output" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify --verbose valid-pipeline.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"Verifying pipeline configuration file"* ]]
}

# Test no-color flag
@test "verify with no-color flag should work" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify --no-color valid-pipeline.yaml
    [ "$status" -eq 0 ]
}

# Test help output
@test "verify help should show usage" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify --help
    [ "$status" -eq 0 ]
    [[ "$output" == *"Verify and validate a YAML pipeline configuration file"* ]]
}
