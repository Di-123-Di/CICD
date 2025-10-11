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
│                     │    │                      │    │  (Docker/Mock)      │
│  - Parse YAML       │───▶│  - Job Ordering      │───▶│  - Execute Jobs     │
│  - Validate Config  │    │  - Status Tracking   │    │  - Return Results   │
│  - Poll Status      │◀───│  - Result Aggregation│◀───│  - Status Updates   │
└─────────────────────┘    └──────────────────────┘    └─────────────────────┘
```

### Key Services

- **PipelineExecutionService**: Main orchestration logic
- **JobExecutorClient**: Mock HTTP client for job execution **Need to remove after connect to docker** 
- **PipelineController**: REST API endpoints

## Features

### ✅ Implemented
- **Job Dependency Resolution**: Topological sorting of jobs based on `needs` requirements
- **Non-blocking Processing**: Returns immediately while processing in background thread
- **Status Polling**: Real-time job status tracking and aggregation
- **Mock Job Executor**: Simulated job execution for development/testing
- **RESTful API**: HTTP endpoints for pipeline operations
- **Error Handling**: Comprehensive error handling and status reporting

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

## Mock Job Executor

For development and testing, the service includes a mock job executor that simulates job execution:

### Features
- **Random Execution Time**: 2-5 seconds per job
- **Success Rate**: 90% success, 10% failure
- **Realistic Logs**: Generates mock execution logs
- **Status Updates**: Provides status progression (PENDING → RUNNING → SUCCESS/FAILED)

### Configuration
```java
// JobExecutorClient.java
private static final String MOCK_JOB_EXECUTOR_URL = "http://localhost:8081";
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
- **Invalid Pipeline**: Malformed YAML or missing required fields
- **Circular Dependencies**: Jobs with circular dependency chains
- **Job Executor Unavailable**: External job executor service down
- **Timeout**: Job execution exceeds timeout limits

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

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Support

For questions or issues:
- Create an issue in the repository
- Contact the development team
- Check the documentation wiki
