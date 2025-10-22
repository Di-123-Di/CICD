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
│  - Parse YAML       │───▶│  - Job Ordering      │    │  - Execute Jobs     │    │                     │
│  - Validate Config  │    │  - Create Pipeline   │    │  - Update Job Status│    │  - Pipeline Execs   │
│  - Poll Status      │◀───│  - Create Stages     │    │  - Process RabbitMQ │    │  - Stage Execs      │
│                     │    │  - Create Jobs       │    │  - Docker Containers│    │  - Job Execs        │
│                     │    │  - Update Pipeline   │    │                     │    │  - Status Tracking  │
│                     │    │  - Update Stages     │    │                     │    │                     │
└─────────────────────┘    └──────────────────────┘    └─────────────────────┘    └─────────────────────┘
                                │                                                      ▲
                                │                                                      │
                                │    ┌─────────────────────┐                          │
                                │    │    RabbitMQ         │                          │
                                │    │                     │                          │
                                │    │  - Job Queue        │                          │
                                │    │  - Message Broker   │                          │
                                │    │  - Async Processing │                          │
                                │    └─────────────────────┘                          │
                                │           ▲                                         │
                                │           │                                         │
                                └───────────┼─────────────────────────────────────────┘
                                           │
                                           ▼
                                ┌─────────────────────┐
                                │   PostgreSQL        │
                                │   Database          │
                                │                     │
                                │  - Pipeline Execs   │
                                │  - Stage Execs      │
                                │  - Job Execs        │
                                │  - Status Tracking  │
                                └─────────────────────┘
```

### Key Services

- **PipelineExecutionService**: Main orchestration logic and database operations
- **RabbitMQJobPublisher**: Publishes jobs to RabbitMQ for job executor processing
- **PipelineController**: REST API endpoints
- **PipelineStatusMonitor**: Periodic status monitoring and updates

## Features

### ✅ Implemented
- **Job Dependency Resolution**: Topological sorting of jobs based on `needs` requirements
- **Non-blocking Processing**: Returns immediately while processing in background thread
- **Database-Driven Architecture**: All communication through PostgreSQL database
- **RabbitMQ Integration**: Asynchronous job processing via message queues
- **Database Persistence**: PostgreSQL storage for all execution data
- **RESTful API**: HTTP endpoints for pipeline operations
- **Error Handling**: Comprehensive error handling and status reporting
- **Code Quality**: SpotBugs compliance with defensive copying for data exposure prevention

### 🔄 In Progress
- **Authentication**: JWT-based authentication
- **Metrics**: Prometheus metrics and monitoring
- **Webhooks**: Event notifications
- **Retry Logic**: Automatic job retry on failure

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

## Database-Driven Architecture

The service uses a database-driven architecture with RabbitMQ for asynchronous job processing:

### Features
- **Database Communication Only**: No direct HTTP communication between services
- **RabbitMQ Integration**: Asynchronous job processing via message queues
- **Database Persistence**: All execution data stored in PostgreSQL database
- **Real-time Updates**: Job Executor Service updates database directly
- **Status Aggregation**: Pipeline Service reads from database to determine status
- **Error Handling**: Comprehensive error handling and retry logic

### Service Responsibilities

#### Pipeline Service
- **Creates** pipeline executions in database
- **Creates** stage executions in database  
- **Creates** job executions in database
- **Updates** pipeline status based on stage completion
- **Updates** stage status based on job completion
- **Publishes** jobs to RabbitMQ for processing

#### Job Executor Service
- **Consumes** jobs from RabbitMQ queue
- **Executes** jobs in Docker containers
- **Updates** job status in database
- **Processes** jobs sequentially (one at a time)

### Database Integration
- **Pipeline Service** creates pipeline, stage, and job records
- **Job Executor Service** updates job status directly in database
- **Pipeline Service** reads from database to determine overall status
- **No inter-service HTTP communication** - all coordination via database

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

### Step 4: Pipeline Service → Database (Create Job Executions)

**Pipeline Service creates job executions in database:**
```sql
INSERT INTO job_executions (job_id, job_name, stage_name, pipeline_name, start_time, status, stage_execution_id)
VALUES ('c31bd347-0d9d-4fa1-9300-8b4fec822c7f', 'build-and-test', 'build', 'distributed-ski-resort-pipeline-minimal', '2025-10-17 15:57:59.513252', 'PENDING', 1);

INSERT INTO job_executions (job_id, job_name, stage_name, pipeline_name, start_time, status, stage_execution_id)
VALUES ('a42ce458-1e9e-5fb2-0411-9c5fed933d8e', 'quick-check', 'test', 'distributed-ski-resort-pipeline-minimal', '2025-10-17 15:57:59.523456', 'PENDING', 2);
```

### Step 5: Pipeline Service → RabbitMQ (Publish Jobs)

**Pipeline Service publishes jobs to RabbitMQ queue:**
```json
{
  "jobId": "c31bd347-0d9d-4fa1-9300-8b4fec822c7f",
  "jobName": "build-and-test",
  "stage": "build",
  "pipelineName": "distributed-ski-resort-pipeline-minimal",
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
  "workingDirectory": "/Users/amy/7580/tb-cicd",
  "volumeMounts": {
    "/Users/amy/7580/tb-cicd": "/workspace"
  },
  "executionId": "1",
  "runNumber": 1
}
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

### Step 8: Pipeline Service → Database (Update Stage Status)

**Pipeline Service updates stage status based on job completion:**
```sql
UPDATE stage_executions 
SET status = 'SUCCESS', end_time = '2025-10-17 22:58:08.400000', updated_at = '2025-10-17 22:58:08.400000'
WHERE id = 1;
```

### Step 9: Pipeline Service → Database (Update Pipeline Status)

**Pipeline Service updates pipeline status when all stages complete:**
```sql
UPDATE pipeline_executions 
SET status = 'SUCCESS', end_time = '2025-10-17 22:58:10.500000', updated_at = '2025-10-17 22:58:10.500000'
WHERE id = 1;
```

### Step 10: CLI → Pipeline Service (Status Polling)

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

### Step 11: CLI → Pipeline Service (Final Status - SUCCESS)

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

### Key Points About the Current Workflow

1. **Database-Driven Architecture**: All communication between services happens through the database
2. **No Direct HTTP Communication**: Pipeline Service and Job Executor Service never communicate directly
3. **RabbitMQ Integration**: Jobs are published to RabbitMQ for asynchronous processing
4. **Pipeline Service Responsibilities**: Creates pipeline, stage, and job records; updates pipeline and stage status
5. **Job Executor Service Responsibilities**: Consumes jobs from RabbitMQ; executes in Docker; updates job status in database
6. **Sequential Job Processing**: Jobs execute one at a time in dependency order
7. **Real-time Status Updates**: Pipeline Service monitors database for job completion and updates stage/pipeline status
8. **CLI Polling**: CLI polls Pipeline Service every 0.5 seconds for status updates
9. **Database Persistence**: All execution data is stored in PostgreSQL database
10. **ID Management**: Pipeline Service generates executionId and jobIds; Job Executor Service uses provided jobIds

