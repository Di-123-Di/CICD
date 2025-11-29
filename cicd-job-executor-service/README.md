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

## API Documentation

This service includes OpenAPI (Swagger) documentation that can be accessed when the service is running:

- **Swagger UI**: http://localhost:8082/job-executor/swagger-ui.html
- **OpenAPI JSON**: http://localhost:8082/job-executor/api-docs

The Swagger UI provides an interactive interface to explore and test all available API endpoints.

## API Endpoints

**Note**: Job execution is now handled through RabbitMQ message queue. The service no longer accepts direct HTTP job execution requests.

### Health Check
```
GET /api/jobs/health
```

## Quick Start

### Prerequisites
- Java 21+
- Maven 3.6+
- Docker (for integration tests)
- Docker Compose (for local development)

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

The project includes comprehensive testing with a hybrid approach:

#### Unit Tests (Hybrid Approach)
Run unit tests (mix of mocked and real Docker tests):
```bash
mvn test
```

**Note**: Unit tests use a hybrid testing strategy:
- **Mock-based tests**: Error handling and edge cases (no Docker required)
- **Real Docker tests**: Normal execution paths (requires Docker, but gracefully skipped if unavailable)
- Tests will pass even if Docker is not running, but full coverage requires Docker

#### Integration Tests (Requires Docker)
Run Docker integration tests with real containers:
```bash
# Run all integration tests
mvn verify -P integration-tests

# Or use the convenience script
./run-integration-tests.sh
```

#### Test Coverage
Generate coverage reports:
```bash
mvn clean test jacoco:report

# View the report
open target/site/jacoco/index.html
```

**Current Coverage**:
- Instructions: 74% ✅
- Branches: 66%
- All core business logic: 100% covered

#### Test Types
- **Unit Tests (Mock)**: Fast tests for error handling, no Docker required
- **Unit Tests (Real Docker)**: Tests for normal execution paths, requires Docker (auto-skipped if unavailable)
- **Integration Tests**: End-to-end tests with Testcontainers, requires Docker
- **BATS Tests**: CLI integration tests (in parent project)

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
  default-image: eclipse-temurin:21-jdk-jammy
  default-timeout: 300
  cleanup-containers: true
```

## Docker Images

The service currently supports Ubuntu-based Docker images for CI/CD pipeline execution:

- **Primary**: `ubuntu:20.04` - Used for main pipeline and PR jobs
- Future support planned for language-specific images (Java, Node.js, Python, Maven)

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
            ├── controller/     # Unit tests (mocked)
            ├── model/          # Unit tests
            └── integration/    # Docker integration tests
                ├── DockerJobExecutorIntegrationTest.java
                ├── JobControllerIntegrationTest.java
                └── DockerJobExecutorSimpleIntegrationTest.java
```

## License

This project is part of the CI/CD System and follows the same licensing terms.
