#!/bin/bash

# Integration Tests Runner for TB-CICD
# This script runs Docker integration tests for the job-executor-service

set -e

echo "🐳 Starting Docker Integration Tests..."

# Check if Docker is running
if ! docker info >/dev/null 2>&1; then
    echo "❌ Error: Docker is not running or not accessible"
    echo "Please start Docker Desktop or Docker Engine and try again"
    exit 1
fi

echo "✅ Docker is running"

# Check if Java is available
if ! command -v java &> /dev/null; then
    echo "❌ Error: Java is not installed or not in PATH"
    echo "Please install Java 21 or higher"
    exit 1
fi

# Set JAVA_HOME to Java 21
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home

echo "✅ Java environment set up"

# Build the project first
echo "🔨 Building project..."
./mvnw clean package -pl cicd-job-executor-service -DskipTests

if [ $? -ne 0 ]; then
    echo "❌ Build failed"
    exit 1
fi

echo "✅ Project built successfully"

# Run integration tests
echo "🧪 Running Docker integration tests..."
./mvnw verify -pl cicd-job-executor-service -P integration-tests

if [ $? -eq 0 ]; then
    echo "✅ All Docker integration tests passed!"
    echo ""
    echo "📊 Test Summary:"
    echo "  - DockerJobExecutorIntegrationTest: Tests real Docker container execution"
    echo "  - JobControllerIntegrationTest: Tests complete REST API flow with Docker"
    echo "  - All tests use Testcontainers for isolated Docker environments"
else
    echo "❌ Some integration tests failed"
    exit 1
fi

echo ""
echo "🎉 Docker integration tests completed successfully!"
