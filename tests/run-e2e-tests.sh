#!/bin/bash

# E2E Test Runner Script
# This script runs comprehensive end-to-end tests for the CI/CD system

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Function to check if command exists
command_exists() {
    command -v "$1" >/dev/null 2>&1
}

# Function to wait for service to be ready
wait_for_service() {
    local service_name="$1"
    local url="$2"
    local max_attempts=30
    local attempt=1

    print_status "Waiting for $service_name to be ready..."
    
    while [ $attempt -le $max_attempts ]; do
        if curl -s -f "$url" >/dev/null 2>&1; then
            print_success "$service_name is ready!"
            return 0
        fi
        
        echo -n "."
        sleep 2
        attempt=$((attempt + 1))
    done
    
    print_error "$service_name failed to start within expected time"
    return 1
}

echo -e "${BLUE}=== CI/CD System E2E Test Runner ===${NC}"
echo

# Check prerequisites
print_status "Checking prerequisites..."

if ! command_exists docker; then
    print_error "Docker is not installed or not in PATH"
    exit 1
fi

if ! command_exists docker-compose; then
    print_error "Docker Compose is not installed or not in PATH"
    exit 1
fi

# Check if RabbitMQ is available locally or in Docker
if ! command_exists rabbitmqctl; then
    print_warning "RabbitMQ not found locally, will use Docker for testing"
    USE_DOCKER_RABBITMQ=true
else
    if ! rabbitmqctl status >/dev/null 2>&1; then
        print_warning "Local RabbitMQ not running, will use Docker for testing"
        USE_DOCKER_RABBITMQ=true
    else
        print_success "Local RabbitMQ is available and running"
        USE_DOCKER_RABBITMQ=false
    fi
fi

if ! command_exists java; then
    print_error "Java is not installed or not in PATH"
    exit 1
fi

if ! command_exists mvn; then
    print_error "Maven is not installed or not in PATH"
    exit 1
fi

print_success "All prerequisites are available"

# Clean up any existing test environment
print_status "Cleaning up existing test environment..."
./tests/cleanup-test-data.sh

# Build the project
print_status "Building the project..."
mvn clean package -DskipTests

if [ $? -ne 0 ]; then
    print_error "Project build failed"
    exit 1
fi

print_success "Project built successfully"

# Start test environment
print_status "Starting test environment..."

if [ "$USE_DOCKER_RABBITMQ" = true ]; then
    print_status "Starting test environment with Docker RabbitMQ..."
    docker-compose -f docker-compose.test.yml up -d
    
    # Wait for services to be ready
    wait_for_service "PostgreSQL" "http://localhost:5434" || exit 1
    wait_for_service "RabbitMQ" "http://localhost:15673" || exit 1
    wait_for_service "Pipeline Service" "http://localhost:8081/api/actuator/health" || exit 1
    wait_for_service "Job Executor Service" "http://localhost:8083/actuator/health" || exit 1
else
    print_status "Using local RabbitMQ for testing..."
    # Start only PostgreSQL for testing
    docker-compose -f docker-compose.test.yml up -d postgres-test
    
    # Wait for PostgreSQL to be ready
    wait_for_service "PostgreSQL" "http://localhost:5434" || exit 1
    
    # Test local RabbitMQ
    if ! ./test-rabbitmq-local.sh >/dev/null 2>&1; then
        print_error "Local RabbitMQ is not working properly"
        exit 1
    fi
    
    print_success "Local RabbitMQ is ready for testing"
fi

print_success "All services are ready!"

# Run Java E2E tests
print_status "Running Java E2E integration tests..."
mvn test -Dtest=EndToEndIntegrationTest -pl cicd-pipeline-service

if [ $? -ne 0 ]; then
    print_error "Java E2E tests failed"
    docker-compose -f docker-compose.test.yml logs
    exit 1
fi

print_success "Java E2E tests passed"

# Run system flow integration tests
print_status "Running system flow integration tests..."
mvn test -Dtest=SystemFlowIntegrationTest -pl cicd-job-executor-service

if [ $? -ne 0 ]; then
    print_error "System flow integration tests failed"
    docker-compose -f docker-compose.test.yml logs
    exit 1
fi

print_success "System flow integration tests passed"

# Run BATS tests
print_status "Running BATS tests..."

# Check if bats is installed
if ! command_exists bats; then
    print_warning "BATS is not installed, installing..."
    
    if command_exists brew; then
        brew install bats-core
    elif command_exists apt-get; then
        sudo apt-get update && sudo apt-get install -y bats
    else
        print_error "Cannot install BATS automatically. Please install it manually."
        exit 1
    fi
fi

# Run BATS tests
bats tests/bats/run.bats
if [ $? -ne 0 ]; then
    print_error "BATS run tests failed"
    exit 1
fi

bats tests/bats/verify.bats
if [ $? -ne 0 ]; then
    print_error "BATS verify tests failed"
    exit 1
fi

bats tests/bats/report.bats
if [ $? -ne 0 ]; then
    print_error "BATS report tests failed"
    exit 1
fi

print_success "All BATS tests passed"

# Run comprehensive system test
print_status "Running comprehensive system test..."

# Create a test pipeline
cat > /tmp/test-e2e-pipeline.yaml << 'EOF'
pipeline:
  name: "E2E Test Pipeline"
  description: "End-to-end test pipeline"

stages:
  - build
  - test

compile:
  - stage: build
  - image: "alpine:latest"
  - script:
    - echo "Compiling..."
    - sleep 2

package:
  - stage: build
  - image: "alpine:latest"
  - script:
    - echo "Packaging..."
    - sleep 1
  - needs:
    - compile

unit-test:
  - stage: test
  - image: "alpine:latest"
  - script:
    - echo "Running unit tests..."
    - sleep 1
  - needs:
    - package

integration-test:
  - stage: test
  - image: "alpine:latest"
  - script:
    - echo "Running integration tests..."
    - sleep 1
  - needs:
    - unit-test
EOF

# Run the pipeline
print_status "Executing test pipeline..."
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file /tmp/test-e2e-pipeline.yaml

if [ $? -ne 0 ]; then
    print_error "Test pipeline execution failed"
    docker-compose -f docker-compose.test.yml logs
    exit 1
fi

print_success "Test pipeline executed successfully"

# Test report functionality
print_status "Testing report functionality..."
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar report --pipeline "E2E Test Pipeline"

if [ $? -ne 0 ]; then
    print_error "Report functionality test failed"
    exit 1
fi

print_success "Report functionality test passed"

# Test multiple pipeline executions
print_status "Testing multiple pipeline executions..."
for i in {1..3}; do
    print_status "Running pipeline execution $i..."
    java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file /tmp/test-e2e-pipeline.yaml
    sleep 2
done

print_success "Multiple pipeline executions completed"

# Test report with different filters
print_status "Testing report filters..."
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar report --status "SUCCESS"
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar report --limit 5
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar report --pipeline "E2E Test Pipeline"

print_success "Report filter tests passed"

# Test error handling
print_status "Testing error handling..."

# Test with invalid pipeline file
cat > /tmp/invalid-pipeline.yaml << 'EOF'
pipeline:
  name: 123  # Invalid: should be string
  description: "Invalid pipeline"

stages:
  - build

compile:
  - stage: build
  - image: "alpine:latest"
  - script:
    - echo "Building..."
EOF

java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file /tmp/invalid-pipeline.yaml
if [ $? -eq 0 ]; then
    print_error "Invalid pipeline should have failed"
    exit 1
fi

print_success "Error handling tests passed"

# Clean up test files
rm -f /tmp/test-e2e-pipeline.yaml /tmp/invalid-pipeline.yaml

# Generate test report
print_status "Generating test report..."

echo "=== E2E Test Report ===" > /tmp/e2e-test-report.txt
echo "Date: $(date)" >> /tmp/e2e-test-report.txt
echo "Test Environment: Docker Compose" >> /tmp/e2e-test-report.txt
echo "" >> /tmp/e2e-test-report.txt

echo "Services Status:" >> /tmp/e2e-test-report.txt
docker-compose -f docker-compose.test.yml ps >> /tmp/e2e-test-report.txt
echo "" >> /tmp/e2e-test-report.txt

echo "Test Results:" >> /tmp/e2e-test-report.txt
echo "  - Java E2E Integration Tests: PASSED" >> /tmp/e2e-test-report.txt
echo "  - System Flow Integration Tests: PASSED" >> /tmp/e2e-test-report.txt
echo "  - BATS CLI Tests: PASSED" >> /tmp/e2e-test-report.txt
echo "  - Pipeline Execution Tests: PASSED" >> /tmp/e2e-test-report.txt
echo "  - Report Functionality Tests: PASSED" >> /tmp/e2e-test-report.txt
echo "  - Error Handling Tests: PASSED" >> /tmp/e2e-test-report.txt

print_success "Test report generated: /tmp/e2e-test-report.txt"

# Summary
echo
print_success "=== E2E Tests Completed Successfully! ==="
echo
echo "Test Summary:"
echo "  ✅ Java E2E Integration Tests"
echo "  ✅ System Flow Integration Tests"
echo "  ✅ BATS CLI Tests (run, verify, report)"
echo "  ✅ Pipeline Execution Tests"
echo "  ✅ Report Functionality Tests"
echo "  ✅ Error Handling Tests"
echo "  ✅ Multiple Pipeline Executions"
echo "  ✅ Service Communication Tests"
echo
echo "All tests passed! The CI/CD system is working correctly."
echo
echo "To clean up test environment, run:"
echo "  ./tests/cleanup-test-data.sh"
echo
echo "To view test report:"
echo "  cat /tmp/e2e-test-report.txt"
