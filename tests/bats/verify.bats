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
pipeline:
  name: "Test Pipeline"
  description: "Test pipeline for Bats testing"

stages:
  - build
  - test

compile:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Building..."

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

integration-test:
  - stage: test
  - image: "openjdk:21"
  - script:
    - echo "Integration testing..."
  - needs:
    - unit-test
EOF

    # Create an invalid YAML file for testing
    cat > invalid-pipeline.yaml << 'EOF'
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

    # Create a pipeline with circular dependency
    cat > circular-pipeline.yaml << 'EOF'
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
    [[ "$output" == *"Path does not exist"* ]] || [[ "$output" == *"File does not exist"* ]]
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

# Test directory verification with valid pipelines
@test "verify directory with valid pipelines should succeed" {
    mkdir -p pipelines
    cp valid-pipeline.yaml pipelines/
    
    # Create another valid pipeline with different name
    cat > pipelines/another-valid.yaml << 'EOF'
pipeline:
  name: "Another Valid Pipeline"
  description: "Another valid pipeline"

stages:
  - build

build-job:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Building..."
EOF
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify pipelines/
    [ "$status" -eq 0 ]
    [[ "$output" == *"All pipeline configurations are valid"* ]]
    [[ "$output" == *"2 file(s)"* ]]
}

# Test directory verification with invalid pipelines
@test "verify directory with invalid pipelines should fail" {
    mkdir -p pipelines
    cp invalid-pipeline.yaml pipelines/
    cp valid-pipeline.yaml pipelines/
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify pipelines/
    [ "$status" -ne 0 ]
    [[ "$output" == *"wrong type of value given for"* ]]
}

# Test directory verification with duplicate pipeline names
@test "verify directory with duplicate pipeline names should fail" {
    mkdir -p pipelines
    
    # Create two pipelines with the same name
    cat > pipelines/pipeline1.yaml << 'EOF'
pipeline:
  name: "Duplicate Name"
  description: "First pipeline"

stages:
  - build

job1:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Job 1"
EOF
    
    cat > pipelines/pipeline2.yaml << 'EOF'
pipeline:
  name: "Duplicate Name"
  description: "Second pipeline"

stages:
  - build

job2:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Job 2"
EOF
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify pipelines/
    [ "$status" -ne 0 ]
    [[ "$output" == *"duplicate pipeline name"* ]]
    [[ "$output" == *"Duplicate Name"* ]]
}

# Test directory verification with verbose output
@test "verify directory with verbose flag should show verbose output" {
    mkdir -p pipelines
    cp valid-pipeline.yaml pipelines/
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify --verbose pipelines/
    [ "$status" -eq 0 ]
    [[ "$output" == *"Verifying all YAML files in directory"* ]]
    [[ "$output" == *"Found"* ]]
    [[ "$output" == *"YAML file(s) to verify"* ]]
    [[ "$output" == *"Verifying:"* ]]
}

# Test directory verification with empty directory
@test "verify empty directory should fail" {
    mkdir -p empty-dir
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify empty-dir/
    [ "$status" -ne 0 ]
    [[ "$output" == *"No YAML files found in directory"* ]]
}

# Test directory verification with no YAML files
@test "verify directory with no YAML files should fail" {
    mkdir -p no-yaml-dir
    echo "not a yaml file" > no-yaml-dir/test.txt
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify no-yaml-dir/
    [ "$status" -ne 0 ]
    [[ "$output" == *"No YAML files found in directory"* ]]
}

# Test directory verification with nested YAML files
@test "verify directory with nested YAML files should find all files" {
    mkdir -p nested/subdir
    
    # Create two pipelines with different names to avoid duplicate name error
    cat > nested/pipeline1.yaml << 'EOF'
pipeline:
  name: "Nested Pipeline 1"
  description: "First nested pipeline"

stages:
  - build

build-job:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Building..."
EOF
    
    cat > nested/subdir/pipeline2.yaml << 'EOF'
pipeline:
  name: "Nested Pipeline 2"
  description: "Second nested pipeline"

stages:
  - build

build-job:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Building..."
EOF
    
    run "$BATS_TEST_DIRNAME/../../cicd" verify nested/
    [ "$status" -eq 0 ]
    [[ "$output" == *"All pipeline configurations are valid"* ]]
    [[ "$output" == *"2 file(s)"* ]]
}

# Test single file verification skips uniqueness check
@test "verify single file should skip uniqueness check even with duplicate name" {
    mkdir -p pipelines
    
    # Create a pipeline with a name that might be duplicated elsewhere
    cat > pipelines/test-pipeline.yaml << 'EOF'
pipeline:
  name: "Test Pipeline"
  description: "Test pipeline"

stages:
  - build

build-job:
  - stage: build
  - image: "openjdk:21"
  - script:
    - echo "Building..."
EOF
    
    # This should succeed even if there's another file with the same name
    # because we're verifying a single file
    run "$BATS_TEST_DIRNAME/../../cicd" verify pipelines/test-pipeline.yaml
    [ "$status" -eq 0 ]
    [[ "$output" == *"Pipeline configuration is valid"* ]]
}

# Test help output
@test "verify help should show usage" {
    run "$BATS_TEST_DIRNAME/../../cicd" verify --help
    [ "$status" -eq 0 ]
    [[ "$output" == *"Verify and validate a YAML pipeline configuration file"* ]]
}
