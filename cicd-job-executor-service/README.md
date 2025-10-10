# CI/CD Job Executor Service

A Spring Boot microservice that executes individual jobs using Docker containers in a CI/CD pipeline system.

## Overview

The Job Executor Service is responsible for:
- Receiving job execution requests
- Queuing jobs for sequential execution
- Creating and managing Docker containers (one at a time)
- Executing scripts within isolated containers
- Tracking job status and collecting results
- Cleaning up resources after execution

## Features

- **Docker-based Execution**: Runs jobs in isolated Docker containers
- **RESTful API**: HTTP endpoints for job management
- **Sequential Processing**: Jobs executed one after another in order
- **Status Tracking**: Real-time job status monitoring
- **Resource Management**: Automatic container cleanup
- **Health Monitoring**: Built-in health checks

## API Endpoints

### Execute Job
```
POST /api/jobs/execute
Content-Type: application/json

{
  "jobId": "job-123",
  "jobName": "Compile Project",
  "script": ["mvn", "compile"],
  "workingDirectory": "/workspace",
  "environment": {
    "JAVA_HOME": "/usr/lib/jvm/java-21-openjdk"
  },
  "timeout": 300,
  "image": "openjdk:21-jdk-slim"
}
```

### Get Job Status
```
GET /api/jobs/{jobId}/status
```

### Health Check
```
GET /api/jobs/health
```

### Get Active Jobs
```
GET /api/jobs/active
```

## Quick Start

### Prerequisites
- Java 21+
- Maven 3.6+
- Docker
- Docker Compose

### Local Development

1. **Build the project**:
   ```bash
   mvn clean package
   ```

2. **Run with Docker Compose**:
   ```bash
   docker-compose up --build
   ```

3. **Or run directly**:
   ```bash
   mvn spring-boot:run
   ```

### Testing

Run the test suite:
```bash
mvn test
```

Run with coverage:
```bash
mvn clean test jacoco:report
```

## Sequential Execution

This service implements **sequential job execution** as required for this week:

- **No Parallel Execution**: Jobs are executed one after another, not simultaneously
- **Queue Management**: Jobs are queued and processed in order
- **Single Container**: Only one Docker container runs at a time
- **Non-blocking API**: HTTP requests return immediately, but jobs execute sequentially in background

### Execution Flow:
1. Job request received → Added to queue
2. If no job is processing → Start sequential processing
3. Process jobs one by one from queue
4. Each job runs in its own Docker container
5. Results stored when job completes

## Configuration

The service can be configured via `application.yml`:

```yaml
server:
  port: 8082

docker:
  default-image: openjdk:21-jdk-slim
  default-timeout: 300
  cleanup-containers: true
```

## Docker Images

The service supports various Docker images for different job types:

- **Java**: `openjdk:21-jdk-slim`
- **Node.js**: `node:18-alpine`
- **Python**: `python:3.11-slim`
- **Maven**: `maven:3.9-openjdk-21`

## Architecture

```
┌─────────────────┐    HTTP     ┌──────────────────┐
│   CLI/Client    │ ──────────► │  Job Controller  │
└─────────────────┘             └──────────────────┘
                                         │
                                         ▼
                                ┌──────────────────┐
                                │ DockerJobExecutor│
                                └──────────────────┘
                                         │
                                         ▼
                                ┌──────────────────┐
                                │  Docker Engine   │
                                └──────────────────┘
```

## Error Handling

The service provides comprehensive error handling:
- **Validation Errors**: Invalid request parameters
- **Docker Errors**: Container creation/execution failures
- **Timeout Errors**: Job execution timeouts
- **Resource Errors**: Insufficient system resources

## Monitoring

The service exposes metrics via Spring Boot Actuator:
- Health status
- Active job count
- Execution metrics
- Error rates

## Development

### Project Structure
```
src/
├── main/
│   ├── java/
│   │   └── com/company/cicd/jobexecutor/
│   │       ├── controller/     # REST controllers
│   │       ├── model/          # Data models
│   │       ├── service/        # Business logic
│   │       └── JobExecutorServiceApplication.java
│   └── resources/
│       └── application.yml     # Configuration
└── test/
    └── java/
        └── com/company/cicd/jobexecutor/
            ├── controller/     # Controller tests
            └── model/          # Model tests
```

## License

This project is part of the CI/CD System and follows the same licensing terms.
