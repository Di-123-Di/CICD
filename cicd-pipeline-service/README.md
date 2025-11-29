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
┌─────────────────────┐    ┌──────────────────────┐    ┌─────────────────────┐    ┌─────────────────────┐
│   CLI Client        │    │  Pipeline Service    │    │  Job Executor       │    │   PostgreSQL        │
│                     │    │                      │    │  (Docker)           │    │   Database          │
│  - Parse YAML       │───▶│  - Job Ordering      │───▶│  - Execute Jobs     │    │                     │
│  - Validate Config  │    │  - Database Queries  │    │  - Update Database  │◀───│  - Pipeline Execs   │
│  - Poll Status      │◀───│  - Status Aggregation│    │  - Track Job Status │───▶│  - Stage Execs      │
└─────────────────────┘    └──────────────────────┘    └─────────────────────┘    │  - Job Execs        │
                                │                                                      │  - Status Tracking  │
                                └──────────────────────────────────────────────────────▶└─────────────────────┘
```

### Key Services

- **PipelineExecutionService**: Main orchestration logic
- **RabbitMQJobPublisher**: Publishes jobs to RabbitMQ for asynchronous execution 
- **PipelineController**: REST API endpoints

## Features

### ✅ Implemented
- **Job Dependency Resolution**: Topological sorting of jobs based on `needs` requirements
- **Non-blocking Processing**: Returns immediately while processing in background thread
- **Database-Driven Status Tracking**: Real-time status tracking via PostgreSQL database queries
- **Real Job Executor Integration**: Docker-based job execution via HTTP API
- **Database Persistence**: PostgreSQL storage for all execution data
- **RESTful API**: HTTP endpoints for pipeline operations
- **Error Handling**: Comprehensive error handling and status reporting
- **Code Quality**: SpotBugs compliance with defensive copying for data exposure prevention

### 🔄 In Progress
- **Authentication**: JWT-based authentication
- **Metrics**: Prometheus metrics and monitoring
- **Webhooks**: Event notifications
- **Retry Logic**: Automatic job retry on failure

## API Documentation

This service includes OpenAPI (Swagger) documentation that can be accessed when the service is running:

- **Swagger UI**: http://localhost:8080/api/swagger-ui.html
- **OpenAPI JSON**: http://localhost:8080/api/api-docs

The Swagger UI provides an interactive interface to explore and test all available API endpoints.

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
  FAILED ←────┘
```

### Status Descriptions
- **PENDING**: Job submitted, waiting for execution
- **RUNNING**: Job currently executing
- **SUCCESS**: Job completed successfully
- **FAILED**: Job failed with error


## Pipeline Status Lifecycle

```
PENDING → READY_FOR_DOCKER → RUNNING → SUCCESS
    ↓            ↓              ↓
  FAILED ←─────────────────────┘
```

### Status Descriptions
- **PENDING**: Pipeline received, job ordering queued
- **READY_FOR_DOCKER**: Jobs ordered, ready for execution (API-only status)
- **RUNNING**: Jobs being executed (matches database status)
- **SUCCESS**: All jobs completed successfully
- **FAILED**: One or more jobs failed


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

The service integrates with the real Job Executor Service for Docker-based job execution with database persistence:

### Features
- **Docker Integration**: Executes jobs in Docker containers
- **Real HTTP Communication**: Makes actual HTTP calls to Job Executor Service
- **Database Persistence**: All job status updates are stored in PostgreSQL database
- **No Service Polling**: Pipeline Service does NOT poll Job Executor Service for status updates
- **Database-Driven Status**: Status is determined by querying the database, not by polling services
- **Error Handling**: Proper error handling and retry logic

### Configuration
```java
// RabbitMQJobPublisher.java
// Job execution is handled through RabbitMQ message queue
// Jobs are published to RabbitMQ and consumed by Job Executor Service
```

### Database Integration
- **Job Executor Service** creates and updates job executions directly in the database
- **Pipeline Service** queries the database to determine pipeline status
- **No inter-service polling** - all communication is database-driven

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

This section demonstrates the actual request/response flow between CLI, Pipeline Service, Job Executor Service, and Database with real implementation details.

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
  "executionId": "1",
  "status": "PENDING",
  "message": "Job ordering queued",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "totalJobs": 2
}
```

### Step 2: Pipeline Service → Database (Create Pipeline Execution)

**Pipeline Service creates pipeline execution in database:**
```sql
INSERT INTO pipeline_executions (pipeline_name, start_time, status, run_no, git_hash, git_branch, git_repo)
VALUES ('distributed-ski-resort-pipeline-minimal', '2025-10-17 15:57:59.412899', 'PENDING', 1, NULL, NULL, NULL);
```

### Step 3: Pipeline Service → Database (Create Stage Executions)

**Pipeline Service creates stage executions:**
```sql
INSERT INTO stage_executions (pipeline_name, stage_name, start_time, status, pipeline_execution_id)
VALUES ('distributed-ski-resort-pipeline-minimal', 'build', '2025-10-17 15:57:59.47739', 'PENDING', 1);

INSERT INTO stage_executions (pipeline_name, stage_name, start_time, status, pipeline_execution_id)
VALUES ('distributed-ski-resort-pipeline-minimal', 'test', '2025-10-17 15:57:59.504185', 'PENDING', 1);
```

### Step 4: Pipeline Service → RabbitMQ (Job Submission)

**Pipeline Service publishes jobs to RabbitMQ message queue:**
```java
// Jobs are published to RabbitMQ for asynchronous processing
rabbitMQJobPublisher.publishJobsWithIds(executionId, pipelineName, runNumber, jobs, jobIds, workingDirectory, gitMetadata);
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
  "jobId": "c31bd347-0d9d-4fa1-9300-8b4fec822c7f",
  "status": "PENDING",
  "message": "Job queued for sequential execution"
}
```

### Step 5: Job Executor Service → Database (Create Job Execution)

**Job Executor Service creates job execution in database:**
```sql
INSERT INTO job_executions (job_id, job_name, stage_name, pipeline_name, start_time, status, stage_execution_id)
VALUES ('c31bd347-0d9d-4fa1-9300-8b4fec822c7f', 'build-and-test', 'build', 'distributed-ski-resort-pipeline-minimal', '2025-10-17 15:57:59.513252', 'PENDING', 1);
```

### Step 6: Job Executor Service → Database (Update Job Status - RUNNING)

**Job Executor Service updates job status when execution starts:**
```sql
UPDATE job_executions 
SET status = 'RUNNING', updated_at = '2025-10-17 15:57:59.515407'
WHERE job_id = 'c31bd347-0d9d-4fa1-9300-8b4fec822c7f';
```

### Step 7: Job Executor Service → Database (Update Job Status - SUCCESS)

**Job Executor Service updates job status when execution completes:**
```sql
UPDATE job_executions 
SET status = 'SUCCESS', end_time = '2025-10-17 22:58:08.359159', updated_at = '2025-10-17 22:58:08.381613'
WHERE job_id = 'c31bd347-0d9d-4fa1-9300-8b4fec822c7f';
```

### Step 8: CLI → Pipeline Service (Status Polling)

**CLI Request:**
```http
GET /api/pipelines/1/status
```

**Pipeline Service queries database and responds:**
```sql
-- Pipeline Service queries database for status
SELECT pe.status, pe.pipeline_name, 
       COUNT(se.id) as total_stages,
       COUNT(CASE WHEN se.status = 'SUCCESS' THEN 1 END) as completed_stages,
       COUNT(CASE WHEN se.status = 'FAILED' THEN 1 END) as failed_stages
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
WHERE pe.id = 1
GROUP BY pe.id, pe.status, pe.pipeline_name;
```

**Pipeline Service Response (During Execution):**
```json
{
  "executionId": "1",
  "status": "EXECUTING",
  "message": "Pipeline executing: 1/2 stages completed, 1 running",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
  "totalJobs": 2,
  "completedJobs": 1,
  "failedJobs": 0
}
```

### Step 9: CLI → Pipeline Service (Final Status - SUCCESS)

**CLI Request:**
```http
GET /api/pipelines/1/status
```

**Pipeline Service Response (All Jobs Complete):**
```json
{
  "executionId": "1",
  "status": "SUCCESS",
  "message": "Pipeline completed successfully: 2/2 stages completed",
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
Execution ID: 1
Status: PENDING
Message: Job ordering queued
Progress: 0/2 jobs completed, 0 failed
Status: EXECUTING
Progress: 1/2 jobs completed, 0 failed
Status: SUCCESS

✓ Pipeline execution completed successfully
Completed 2/2 jobs
```

### Key Points About the Real Workflow

1. **Database-Driven Architecture**: All status tracking is done through database queries, not polling
2. **No Service-to-Service Polling**: Pipeline Service does NOT poll Job Executor Service for status updates
3. **Job Executor Service Updates Database**: Job Executor Service directly updates job status in the database
4. **Pipeline Service Reads from Database**: Pipeline Service queries the database to determine pipeline status
5. **Immediate Response**: Pipeline Service returns "PENDING" immediately while processing in background
6. **Status Transitions**: PENDING → EXECUTING → SUCCESS based on database state
7. **Sequential Execution**: Jobs execute one at a time in dependency order via Job Executor Service
8. **Real-time Polling**: CLI polls every 2 seconds for status updates from Pipeline Service
9. **Database Persistence**: All execution data is stored in PostgreSQL database
10. **ID Management**: Pipeline Service generates executionId, Job Executor Service generates jobIds

