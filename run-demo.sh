#!/bin/bash

# Demo script for CI/CD Pipeline Management System
# This script demonstrates the complete end-to-end pipeline execution flow

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored messages
print_step() {
    echo -e "${BLUE}==>${NC} ${1}"
}

print_success() {
    echo -e "${GREEN}✓${NC} ${1}"
}

print_error() {
    echo -e "${RED}✗${NC} ${1}"
}

print_warning() {
    echo -e "${YELLOW}⚠${NC} ${1}"
}

# Banner
echo "╔════════════════════════════════════════════════════════╗"
echo "║     CI/CD Pipeline Management System - Demo           ║"
echo "║     End-to-End Pipeline Execution                     ║"
echo "╚════════════════════════════════════════════════════════╝"
echo ""

# Check prerequisites
print_step "Checking prerequisites..."

# Check if cicd command exists
if [ ! -f "./cicd" ]; then
    print_error "cicd command not found. Please run: mvn clean install"
    exit 1
fi
print_success "cicd command found"

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    print_error "Docker is not running. Please start Docker Desktop."
    exit 1
fi
print_success "Docker is running"

# Check if in a Git repository
if ! git rev-parse --git-dir > /dev/null 2>&1; then
    print_error "Not in a Git repository"
    exit 1
fi
print_success "Git repository detected"

echo ""

# Demo 1: Validate a pipeline configuration
print_step "Demo 1: Validating pipeline configuration (dryrun)"
echo "Command: ./cicd dryrun --file .pipelines/sample-pipeline.yaml"
echo ""

if ./cicd dryrun --file .pipelines/sample-pipeline.yaml; then
    print_success "Pipeline validation successful"
else
    print_error "Pipeline validation failed"
    exit 1
fi

echo ""
echo "Press Enter to continue to next demo..."
read -r

# Demo 2: Verify pipeline configuration
print_step "Demo 2: Verifying pipeline configuration (detailed)"
echo "Command: ./cicd verify --file .pipelines/sample-pipeline.yaml"
echo ""

if ./cicd verify --file .pipelines/sample-pipeline.yaml; then
    print_success "Pipeline verification successful"
else
    print_error "Pipeline verification failed"
    exit 1
fi

echo ""
echo "Press Enter to continue to next demo..."
read -r

# Demo 3: Run pipeline (if services are available)
print_step "Demo 3: Running pipeline end-to-end"
echo ""

print_warning "This demo requires Pipeline Service and Job Executor Service to be running."
echo ""
echo "Setup Instructions:"
echo "  1. Terminal 1: cd cicd-pipeline-service && mvn spring-boot:run (Pipeline Service - port 8081)"
echo "  2. Terminal 2: docker-compose up job-executor-service (Job Executor Service - port 8082)"
echo ""
echo "Would you like to:"
echo "  1) Start Job Executor Service with Docker Compose (requires Pipeline Service running separately)"
echo "  2) Skip this demo (if services are not needed)"
echo "  3) Exit"
echo ""
read -p "Choose option [1-3]: " choice

case $choice in
    1)
        print_step "Starting Job Executor Service with Docker Compose..."
        
        # Check if docker-compose.yml exists
        if [ ! -f "docker-compose.yml" ]; then
            print_error "docker-compose.yml not found in project root"
            exit 1
        fi
        
        print_warning "Note: Please ensure Pipeline Service is running in another terminal"
        echo "  Run: cd cicd-pipeline-service && mvn spring-boot:run"
        echo ""
        read -p "Press Enter when Pipeline Service is ready..."
        
        # Start Job Executor Service only
        docker-compose up -d job-executor-service
        
        print_success "Job Executor Service started"
        print_step "Waiting for service to be ready (15 seconds)..."
        sleep 15
        
        # Run the pipeline
        print_step "Executing pipeline..."
        echo "Command: ./cicd run --name sample-pipeline --branch main"
        echo ""
        
        if ./cicd run --name sample-pipeline --branch main; then
            print_success "Pipeline execution completed"
        else
            print_warning "Pipeline execution failed or services not ready"
        fi
        
        echo ""
        read -p "Press Enter to stop services and continue..."
        
        print_step "Stopping Job Executor Service..."
        docker-compose down
        print_success "Job Executor Service stopped"
        print_warning "Remember to stop Pipeline Service manually (Ctrl+C in its terminal)"
        ;;
    2)
        print_warning "Skipping pipeline execution demo"
        ;;
    3)
        echo "Exiting demo"
        exit 0
        ;;
    *)
        print_error "Invalid option"
        exit 1
        ;;
esac

echo ""

# Demo 4: Run BATS tests
print_step "Demo 4: Running BATS integration tests"
echo ""

print_warning "This will run the complete BATS test suite."
read -p "Would you like to run BATS tests? [y/N]: " run_bats

if [ "$run_bats" = "y" ] || [ "$run_bats" = "Y" ]; then
    print_step "Running BATS tests..."
    
    if ./run-bats-tests.sh; then
        print_success "BATS tests passed"
    else
        print_warning "Some BATS tests may have failed"
    fi
else
    print_warning "Skipping BATS tests"
fi

echo ""

# Demo 5: Docker Integration Tests
print_step "Demo 5: Docker Integration Tests (Job Executor Service)"
echo ""

print_warning "This requires Docker to be running and ubuntu:20.04 image."
read -p "Would you like to run Docker integration tests? [y/N]: " run_docker_tests

if [ "$run_docker_tests" = "y" ] || [ "$run_docker_tests" = "Y" ]; then
    print_step "Checking Docker image..."
    
    if ! docker images | grep -q "ubuntu.*20.04"; then
        print_step "Pulling ubuntu:20.04 image..."
        docker pull ubuntu:20.04
    fi
    print_success "Docker image ready"
    
    print_step "Running Docker integration tests..."
    cd cicd-job-executor-service
    
    if mvn test -Dtest="DockerJobExecutorSimpleIntegrationTest"; then
        print_success "Docker integration tests passed"
    else
        print_warning "Some Docker integration tests may have failed"
    fi
    
    cd ..
else
    print_warning "Skipping Docker integration tests"
fi

echo ""
echo "╔════════════════════════════════════════════════════════╗"
echo "║                    Demo Complete!                      ║"
echo "╚════════════════════════════════════════════════════════╝"
echo ""

print_success "All demos completed successfully!"
echo ""
echo "Next steps:"
echo "  • Review the code in cicd-cli/, cicd-pipeline-service/, cicd-job-executor-service/"
echo "  • Explore pipeline configurations in .pipelines/"
echo "  • Read documentation in dev-docs/"
echo "  • Check test coverage reports in */target/site/jacoco/"
echo ""

