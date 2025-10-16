# CI/CD Pipeline Service

A Spring Boot microservice that orchestrates pipeline execution by ordering jobs based on dependencies and coordinating with external job executors.

## Overview

The Pipeline Service is a centralized component in the CI/CD system that:
- Receives pipeline execution requests from the CLI
- Orders jobs based on their dependencies using topological sorting
- Submits jobs to external job executors (Docker-based)
- Tracks job execution status and provides real-time updates
- Aggregates job results into pipeline-level status

## Architecture

### Core Components

```
┌─────────────────────┐    ┌──────────────────────┐    ┌─────────────────────┐
│   CLI Client        │    │  Pipeline Service    │    │  Job Executor       │
│                     │    │                      │    │  (Docker)           │
│  - Parse YAML       │───▶│  - Job Ordering      │───▶│  - Execute Jobs     │
│  - Validate Config  │    │  - Status Tracking   │    │  - Return Results   │
│  - Poll Status      │◀───│  - Result Aggregation│◀───│  - Status Updates   │
└─────────────────────┘    └──────────────────────┘    └─────────────────────┘
```

### Key Services

- **PipelineExecutionService**: Main orchestration logic
- **JobExecutorServiceClient**: HTTP client for real job execution with Docker integration 
- **PipelineController**: REST API endpoints

## Features

### ✅ Implemented
- **Job Dependency Resolution**: Topological sorting of jobs based on `needs` requirements
- **Non-blocking Processing**: Returns immediately while processing in background thread
- **Status Polling**: Real-time job status tracking and aggregation
- **Real Job Executor Integration**: Docker-based job execution via HTTP API
- **RESTful API**: HTTP endpoints for pipeline operations
- **Error Handling**: Comprehensive error handling and status reporting
- **Code Quality**: SpotBugs compliance with defensive copying for data exposure prevention

### 🔄 In Progress
- **Real Job Executor Integration**: Docker-based job execution
- **Database Persistence**: Replace in-memory storage with PostgreSQL
- **Authentication**: JWT-based authentication
- **Metrics**: Prometheus metrics and monitoring

## API Endpoints

### Pipeline Execution
```http
POST /api/pipelines/execute
Content-Type: application/json

{
  "pipelineName": "sample-pipeline",
  "pipelineDescription": "Sample pipeline for testing",
  "jobs": [
    {
      "jobName": "build-job",
      "stage": "build",
      "image": "alpine:latest",
      "script": ["echo 'Building...'"],
      "needs": []
    }
  ]
}
```

**Response:**
```json
{
  "executionId": "uuid-here",
  "status": "PENDING",
  "message": "Job ordering queued",
  "pipelineName": "sample-pipeline",
  "totalJobs": 3,
  "orderedJobs": [...]
}
```

### Status Polling
```http
GET /api/pipelines/{executionId}/status
```

**Response:**
```json
{
  "executionId": "uuid-here",
  "status": "SUCCESS",
  "message": "Pipeline completed successfully: 3/3 jobs completed",
  "pipelineName": "sample-pipeline",
  "totalJobs": 3,
  "completedJobs": 3,
  "failedJobs": 0,
  "orderedJobs": [...]
}
```

### Health Check
```http
GET /api/actuator/health
```

## Job Status Lifecycle

```
PENDING → RUNNING → SUCCESS
    ↓         ↓
  FAILED ← ERROR
```

### Status Descriptions
- **PENDING**: Job submitted, waiting for execution
- **RUNNING**: Job currently executing
- **SUCCESS**: Job completed successfully
- **FAILED**: Job failed with error
- **ERROR**: Unexpected error occurred

## Pipeline Status Lifecycle

```
PENDING → READY_FOR_DOCKER → EXECUTING → SUCCESS
    ↓            ↓              ↓
  FAILED ←──── ERROR ←─────── FAILED
```

### Status Descriptions
- **PENDING**: Pipeline received, job ordering queued
- **READY_FOR_DOCKER**: Jobs ordered, ready for execution
- **EXECUTING**: Jobs being executed
- **SUCCESS**: All jobs completed successfully
- **FAILED**: One or more jobs failed
- **ERROR**: Unexpected error occurred

## Configuration

### Application Properties
```yaml
# application.yml
server:
  port: 8080
  servlet:
    context-path: /api

spring:
  profiles:
    active: local

logging:
  level:
    com.company.cicd: DEBUG
```

### Environment Profiles
- **local**: Development configuration
- **dev**: Development environment
- **prod**: Production environment

## Development

### Prerequisites
- Java 21+
- Maven 3.6+
- Spring Boot 3.2+

### Building
```bash
# Build the service
mvn clean package

# Run tests
mvn test

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

### Running Locally
```bash
# Start the service
java -jar target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar

# Or with Maven
mvn spring-boot:run
```

### Testing with CLI
```bash
# Run a pipeline
java -jar ../cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file .pipelines/sample-pipeline.yaml --verbose
```

## Real Job Executor Integration

The service now integrates with the real Job Executor Service for Docker-based job execution:

### Features
- **Docker Integration**: Executes jobs in Docker containers
- **Real HTTP Communication**: Makes actual HTTP calls to Job Executor Service
- **Status Tracking**: Real-time job status monitoring
- **Error Handling**: Proper error handling and retry logic

### Configuration
```java
// JobExecutorServiceClient.java
// Job Executor Service endpoint configuration:
private static final String JOB_EXECUTOR_BASE_URL = "http://localhost:8082/job-executor";
private static final String EXECUTE_JOB_ENDPOINT = JOB_EXECUTOR_BASE_URL + "/api/jobs/execute";
```

## Job Dependency Resolution

The service uses topological sorting to resolve job dependencies:

### Example Pipeline
```yaml
pipeline:
  name: sample-pipeline
  description: Sample pipeline

stages:
  - build
  - test
  - deploy

build-job:
  - stage: build
  - image: alpine:latest
  - script: ["echo 'Building...'"]

test-job:
  - stage: test
  - image: alpine:latest
  - script: ["echo 'Testing...'"]
  - needs: ["build-job"]

deploy-job:
  - stage: deploy
  - image: alpine:latest
  - script: ["echo 'Deploying...'"]
  - needs: ["test-job"]
```

### Execution Order
1. `build-job` (no dependencies)
2. `test-job` (depends on build-job)
3. `deploy-job` (depends on test-job)

## Error Handling

### Common Error Scenarios
- **Invalid Pipeline**: Empty job lists or missing required fields 
- **Circular Dependencies**: Jobs with circular dependency chains 
- **Job Executor Unavailable**: External job executor service down 

### Error Responses
```json
{
  "executionId": "uuid-here",
  "status": "FAILED",
  "message": "Pipeline failed: 1/3 jobs failed",
  "pipelineName": "sample-pipeline",
  "totalJobs": 3,
  "completedJobs": 2,
  "failedJobs": 1
}
```

## Monitoring and Logging

### Log Levels
- **DEBUG**: Detailed execution flow
- **INFO**: Important events and status changes
- **WARN**: Non-critical issues
- **ERROR**: Failures and exceptions

### Key Metrics
- Pipeline execution count
- Job success/failure rates
- Average execution time
- Queue depth

## Complete Workflow Example

This section demonstrates the complete request/response flow between CLI, Pipeline Service, and Job Executor Service with actual examples.

### Sample Pipeline Configuration
```yaml
# .pipelines/distributed-ski-resort-pipeline-minimal.yaml
pipeline:
  name: distributed-ski-resort-pipeline-minimal
  description: Minimal demo pipeline for Distributed Ski Resort System - Ultra-fast execution for classroom demonstration

stages:
  - build
  - test

# Single build job
build-and-test:
  - stage: build
  - image: maven:3.8-eclipse-temurin-8
  - script:
    - echo "=== MINIMAL BUILD AND TEST STAGE ==="
    - echo "Checking Java version..."
    - java -version
    - echo "Current working directory:"
    - pwd
    - echo "Installing dependencies first..."
    - mvn clean install -pl swagger-client -am
    - echo "Building main modules..."
    - mvn clean compile -pl server-spring,client-part1
    - echo "Running quick tests..."
    - mvn test -pl server-spring
    - echo "Minimal pipeline completed successfully"

# Quick validation job
quick-check:
  - stage: test
  - image: maven:3.8-eclipse-temurin-8
  - script:
    - echo "=== QUICK VALIDATION CHECK ==="
    - echo "Validating project structure..."
    - mvn validate
    - echo "Checking for compilation errors..."
    - mvn compile -q
    - echo "Quick validation completed successfully"
```

### Step 1: CLI → Pipeline Service (Initial Execution)

**CLI Command:**
```bash
cicd run --file=.pipelines/distributed-ski-resort-pipeline-minimal.yaml 
```

**CLI Request to Pipeline Service:**
```http
POST /api/pipelines/execute
Content-Type: application/json

{
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "pipelineDescription": "Minimal demo pipeline for Distributed Ski Resort System - Ultra-fast execution for classroom demonstration",
  "jobs": [
    {
      "jobName": "build-and-test",
      "stageName": "build",
      "image": "maven:3.8-eclipse-temurin-8",
      "script": [
        "echo \"=== MINIMAL BUILD AND TEST STAGE ===\"",
        "echo \"Checking Java version...\"",
        "java -version",
        "echo \"Current working directory:\"",
        "pwd",
        "echo \"Installing dependencies first...\"",
        "mvn clean install -pl swagger-client -am",
        "echo \"Building main modules...\"",
        "mvn clean compile -pl server-spring,client-part1",
        "echo \"Running quick tests...\"",
        "mvn test -pl server-spring",
        "echo \"Minimal pipeline completed successfully\""
      ],
      "needs": []
    },
    {
      "jobName": "quick-check",
      "stageName": "test", 
      "image": "maven:3.8-eclipse-temurin-8",
      "script": [
        "echo \"=== QUICK VALIDATION CHECK ===\"",
        "echo \"Validating project structure...\"",
        "mvn validate",
        "echo \"Checking for compilation errors...\"",
        "mvn compile -q",
        "echo \"Quick validation completed successfully\""
      ],
      "needs": ["build-and-test"]
    }
  ],
  "workingDirectory": "/Users/amy/7580/tb-cicd"
}
```

**Pipeline Service Response (Immediate):**
```json
{
  "executionId": "45569446-8c09-4fad-befc-863ebdf3b222",
  "status": "PENDING",
  "message": "Job ordering queued",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "totalJobs": 2
}
```

### Step 2: Pipeline Service → Job Executor Service (Job Submission)

**Pipeline Service Request for build-and-test:**
```http
POST /job-executor/api/jobs/execute
Content-Type: application/json

{
  "jobId": "job-uuid-build-test-123",
  "jobName": "build-and-test",
  "script": [
    "echo \"=== MINIMAL BUILD AND TEST STAGE ===\"",
    "echo \"Checking Java version...\"",
    "java -version",
    "echo \"Current working directory:\"",
    "pwd",
    "echo \"Installing dependencies first...\"",
    "mvn clean install -pl swagger-client -am",
    "echo \"Building main modules...\"",
    "mvn clean compile -pl server-spring,client-part1",
    "echo \"Running quick tests...\"",
    "mvn test -pl server-spring",
    "echo \"Minimal pipeline completed successfully\""
  ],
  "workingDirectory": "/Users/amy/7580/tb-cicd",
  "environment": {},
  "timeout": 300,
  "image": "maven:3.8-eclipse-temurin-8",
  "volumeMounts": {
    "/Users/amy/7580/tb-cicd": "/workspace"
  }
}
```

**Job Executor Service Response:**
```json
{
  "jobId": "job-uuid-build-test-123",
  "status": "PENDING",
  "message": "Job queued for sequential execution"
}
```

### Step 3: Pipeline Service → Job Executor Service (quick-check Submission)

**Pipeline Service Request for quick-check:**
```http
POST /job-executor/api/jobs/execute
Content-Type: application/json

{
  "jobId": "job-uuid-quick-check-456",
  "jobName": "quick-check",
  "script": [
    "echo \"=== QUICK VALIDATION CHECK ===\"",
    "echo \"Validating project structure...\"",
    "mvn validate",
    "echo \"Checking for compilation errors...\"",
    "mvn compile -q",
    "echo \"Quick validation completed successfully\""
  ],
  "workingDirectory": "/Users/amy/7580/tb-cicd",
  "environment": {},
  "timeout": 300,
  "image": "maven:3.8-eclipse-temurin-8",
  "volumeMounts": {
    "/Users/amy/7580/tb-cicd": "/workspace"
  }
}
```

**Job Executor Service Response:**
```json
{
  "jobId": "job-uuid-quick-check-456",
  "status": "PENDING",
  "message": "Job queued for sequential execution"
}
```

### Step 4: CLI → Pipeline Service (Status Polling - 2 seconds later)

**CLI Request:**
```http
GET /api/pipelines/45569446-8c09-4fad-befc-863ebdf3b222/status
```

**Pipeline Service Response (After Job Ordering):**
```json
{
  "executionId": "45569446-8c09-4fad-befc-863ebdf3b222",
  "status": "EXECUTING",
  "message": "Jobs are being executed",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "totalJobs": 2,
  "completedJobs": 0,
  "failedJobs": 0,
  "orderedJobs": [
    {
      "jobName": "build-and-test",
      "stageName": "build",
      "image": "maven:3.8-eclipse-temurin-8",
      "script": ["echo \"=== MINIMAL BUILD AND TEST STAGE ===\"", "echo \"Checking Java version...\"", "java -version", "echo \"Current working directory:\"", "pwd", "echo \"Installing dependencies first...\"", "mvn clean install -pl swagger-client -am", "echo \"Building main modules...\"", "mvn clean compile -pl server-spring,client-part1", "echo \"Running quick tests...\"", "mvn test -pl server-spring", "echo \"Minimal pipeline completed successfully\""],
      "needs": []
    },
    {
      "jobName": "quick-check", 
      "stageName": "test",
      "image": "maven:3.8-eclipse-temurin-8",
      "script": ["echo \"=== QUICK VALIDATION CHECK ===\"", "echo \"Validating project structure...\"", "mvn validate", "echo \"Checking for compilation errors...\"", "mvn compile -q", "echo \"Quick validation completed successfully\""],
      "needs": ["build-and-test"]
    }
  ]
}
```

### Step 5: Pipeline Service → Job Executor Service (Status Check - build-and-test RUNNING)

**Pipeline Service Request:**
```http
GET /job-executor/api/jobs/job-uuid-build-test-123/status
```

**Job Executor Service Response (During Execution):**
```json
{
  "jobId": "job-uuid-build-test-123",
  "status": "RUNNING",
  "message": "Job is currently executing",
  "startTime": "2024-01-15T10:30:15",
  "output": "=== MINIMAL BUILD AND TEST STAGE ===\nChecking Java version...\n"
}
```

### Step 6: Pipeline Service → Job Executor Service (Status Check - build-and-test SUCCESS)

**Pipeline Service Request:**
```http
GET /job-executor/api/jobs/job-uuid-build-test-123/status
```

**Job Executor Service Response (After Completion):**
```json
{
  "jobId": "job-uuid-build-test-123",
  "status": "SUCCESS",
  "message": "Job completed successfully",
  "startTime": "2024-01-15T10:30:15",
  "endTime": "2024-01-15T10:30:45",
  "exitCode": 0,
  "output": "=== MINIMAL BUILD AND TEST STAGE ===\nChecking Java version...\nopenjdk version \"1.8.0_392\"\nCurrent working directory:\n/workspace\nInstalling dependencies first...\n[INFO] BUILD SUCCESS\nBuilding main modules...\n[INFO] BUILD SUCCESS\nRunning quick tests...\n[INFO] BUILD SUCCESS\nMinimal pipeline completed successfully\n"
}
```


### Step 7: CLI → Pipeline Service (Status Polling - quick-check RUNNING)

**CLI Request:**
```http
GET /api/pipelines/45569446-8c09-4fad-befc-863ebdf3b222/status
```

**Pipeline Service Response (quick-check RUNNING):**
```json
{
  "executionId": "45569446-8c09-4fad-befc-863ebdf3b222",
  "status": "EXECUTING",
  "message": "Pipeline executing: 1/2 jobs completed, 1 running",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "totalJobs": 2,
  "completedJobs": 1,
  "failedJobs": 0
}
```

### Step 8: CLI → Pipeline Service (Final Status - SUCCESS)

**CLI Request:**
```http
GET /api/pipelines/45569446-8c09-4fad-befc-863ebdf3b222/status
```

**Pipeline Service Response (All Jobs Complete):**
```json
{
  "executionId": "45569446-8c09-4fad-befc-863ebdf3b222",
  "status": "SUCCESS",
  "message": "Pipeline completed successfully: 2/2 jobs completed",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "totalJobs": 2,
  "completedJobs": 2,
  "failedJobs": 0
}
```

### CLI Output Example
```
Starting pipeline execution via Pipeline Service...
Sending pipeline to Pipeline Service for job ordering...
✓ Jobs ordered and ready for execution
Execution ID: 45569446-8c09-4fad-befc-863ebdf3b222
Status: PENDING
Message: Job ordering queued
Progress: 0/2 jobs completed, 0 failed
Status: EXECUTING
Progress: 1/2 jobs completed, 0 failed
Status: SUCCESS

✓ Pipeline execution completed successfully
Completed 2/2 jobs
```

### Key Points About the Workflow

1. **Immediate Response**: Pipeline Service returns "PENDING" immediately while processing in background
2. **Status Transitions**: PENDING → EXECUTING → SUCCESS (RUNNING/READY_FOR_DOCKER happen too quickly to be seen)
3. **Sequential Execution**: Jobs execute one at a time in dependency order
4. **Real-time Polling**: CLI polls every 2 seconds for status updates
5. **Docker Cleanup**: Each container is cleaned up immediately after job completion
6. **ID Management**: Pipeline Service generates both executionId and jobIds

## Future Enhancements

### Planned Features
- **Real Docker Integration**: Execute jobs in Docker containers
- **Database Persistence**: PostgreSQL for data storage
- **Authentication**: JWT-based security
- **Metrics**: Prometheus integration
- **Webhooks**: Event notifications
- **Retry Logic**: Automatic job retry on failure
- **Parallel Execution**: Run independent jobs in parallel

### Integration Points
- **Job Executor Service**: Docker-based job execution
- **Notification Service**: Email/Slack notifications
- **Artifact Storage**: S3/MinIO for build artifacts
- **Secret Management**: Vault integration
