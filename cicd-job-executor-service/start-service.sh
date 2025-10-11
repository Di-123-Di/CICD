#!/bin/bash

# Start the Job Executor Service
echo "Starting CI/CD Job Executor Service..."

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo "Warning: Docker is not running. The service will start but job execution may fail."
    echo "Please start Docker and try again."
fi

# Start the Spring Boot application
java -jar target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar
