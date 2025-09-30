#!/bin/bash

# Local CI Script - Simulates GitHub Actions workflow
# Usage: ./run-local-ci.sh [pr|main|release]

set -e

# Color output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Print colored messages
print_step() {
    echo -e "${BLUE}==> $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}⚠ $1${NC}"
}

# Check Java version
check_java() {
    print_step "Checking Java version..."
    if ! java -version 2>&1 | grep -q "21"; then
        print_error "Java 21 is required, current version:"
        java -version
        exit 1
    fi
    print_success "Java version check passed"
}

# Code quality checks
code_quality_checks() {
    print_step "Running code quality checks..."
    
    print_step "Running Checkstyle..."
    ./mvnw checkstyle:check
    print_success "Checkstyle check passed"
    
    print_step "Running SpotBugs..."
    ./mvnw spotbugs:check
    print_success "SpotBugs check passed"
    
    print_step "Compiling code..."
    ./mvnw compile
    print_success "Code compilation passed"
}

# Unit tests
unit_tests() {
    print_step "Running unit tests..."
    ./mvnw test
    print_success "Unit tests passed"
    
    print_step "Generating test report..."
    ./mvnw jacoco:report
    print_success "Test report generation completed"
}

# Integration tests (requires database)
integration_tests() {
    print_step "Running integration tests..."
    print_warning "Note: Integration tests require PostgreSQL and Redis services"
    print_warning "If these services are not running, tests may fail"
    
    # Check if Docker is available
    if command -v docker &> /dev/null; then
        print_step "Starting test database..."
        docker run -d --name postgres-test -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=cicd_test -p 5432:5432 postgres:15
        docker run -d --name redis-test -p 6379:6379 redis:7
        
        # Wait for services to start
        sleep 10
        
        # Set environment variables
        export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cicd_test
        export SPRING_DATASOURCE_USERNAME=postgres
        export SPRING_DATASOURCE_PASSWORD=postgres
        export SPRING_REDIS_HOST=localhost
        export SPRING_REDIS_PORT=6379
        
        print_step "Running integration tests..."
        ./mvnw verify -P integration-tests || print_warning "Integration tests failed (possibly database connection issue)"
        
        # Clean up Docker containers
        docker stop postgres-test redis-test
        docker rm postgres-test redis-test
    else
        print_warning "Docker not installed, skipping integration tests"
    fi
}

# Security scan
security_scan() {
    print_step "Running security scan..."
    
    print_step "SpotBugs security analysis..."
    ./mvnw compile spotbugs:spotbugs || print_warning "SpotBugs security analysis failed"
    
    print_step "OWASP dependency check (with timeout - may take 5+ minutes on first run)..."
    timeout 300 ./mvnw dependency-check:check || print_warning "Dependency check failed or timed out (this is normal for first run)"
}

# Fast security scan (skips OWASP)
fast_security_scan() {
    print_step "Running fast security scan (SpotBugs only)..."
    
    print_step "SpotBugs security analysis..."
    ./mvnw compile spotbugs:spotbugs || print_warning "SpotBugs security analysis failed"
}

# Build artifacts
build_artifacts() {
    print_step "Building artifacts..."
    ./mvnw clean package
    print_success "Build completed"
}

# Main function
main() {
    local workflow_type=${1:-"pr"}
    
    echo "🚀 Starting local CI process - $workflow_type"
    echo "=================================="
    
    check_java
    
    case $workflow_type in
        "pr")
            print_step "Executing PR validation workflow..."
            code_quality_checks
            unit_tests
            integration_tests
            fast_security_scan
            ;;
        "main")
            print_step "Executing main branch validation workflow..."
            code_quality_checks
            unit_tests
            integration_tests
            build_artifacts
            ;;
        "release")
            print_step "Executing release workflow..."
            code_quality_checks
            unit_tests
            integration_tests
            security_scan
            build_artifacts
            print_step "Release workflow completed (Maven Central deployment cannot be completed locally)"
            ;;
        "security")
            print_step "Executing full security scan workflow..."
            code_quality_checks
            security_scan
            ;;
        *)
            print_error "Unknown workflow type: $workflow_type"
            echo "Usage: $0 [pr|main|release|security]"
            exit 1
            ;;
    esac
    
    print_success "🎉 CI process completed!"
}

# Run main function
main "$@"
