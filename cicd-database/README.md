# CI/CD Database Module

A Spring Boot module that provides database operations for CI/CD pipeline execution tracking.

## Overview

The Database Module is responsible for:
- Managing pipeline execution records
- Tracking stage execution status
- Recording job execution details
- Providing database operations for other services

## Features

- **JPA Entities**: PipelineExecution, StageExecution, JobExecution
- **Repository Layer**: Spring Data JPA repositories with custom queries
- **Service Layer**: High-level operations for execution tracking
- **Database Migrations**: Flyway-based schema management
- **PostgreSQL Support**: Production-ready PostgreSQL integration
- **H2 Testing**: In-memory database for unit tests

## Database Schema

### Pipeline Executions
- Records each pipeline execution with timing, status, and Git information
- Includes run number, Git hash, branch, and repository URL
- Tracks start and end times

### Stage Executions
- Records each stage execution within a pipeline
- Links to parent pipeline execution
- Tracks stage-specific timing and status

### Job Executions
- Records each job execution within a stage
- Links to parent stage execution
- Tracks job-specific timing and status

## Usage

### Dependencies

Add the database module to your service:

```xml
<dependency>
    <groupId>com.company.cicd</groupId>
    <artifactId>cicd-database</artifactId>
    <version>${project.version}</version>
</dependency>
```

### Configuration

Configure your service to use the database:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/cicd_pipeline
    username: cicd_user
    password: cicd_password
    driver-class-name: org.postgresql.Driver
  
  jpa:
    hibernate:
      ddl-auto: validate
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
  
  flyway:
    enabled: true
    locations: classpath:db/migration
```

### Service Usage

```java
@Autowired
private ExecutionTrackingService executionTrackingService;

// Create pipeline execution
PipelineExecution pipeline = executionTrackingService.createPipelineExecution(
    "my-pipeline", "abc123", "main", "https://github.com/user/repo.git");

// Create stage execution
StageExecution stage = executionTrackingService.createStageExecution(
    pipeline.getId(), "build");

// Create job execution
JobExecution job = executionTrackingService.createJobExecution(
    stage.getId(), "compile");

// Update job status
executionTrackingService.updateJobExecution(
    job.getId(), ExecutionStatus.SUCCESS, LocalDateTime.now());
```

## Testing

Run unit tests with H2 in-memory database:

```bash
mvn test
```

## Database Setup

### Local PostgreSQL

1. Install PostgreSQL locally
2. Create database: `cicd_pipeline`
3. Create user: `cicd_user` with password `cicd_password`
4. Grant permissions to the user

### Migration

The module uses Flyway for database migrations. Migrations are automatically applied on startup when `spring.flyway.enabled=true`.

## API Reference

### ExecutionTrackingService

- `createPipelineExecution()` - Create new pipeline execution
- `createStageExecution()` - Create new stage execution
- `createJobExecution()` - Create new job execution
- `updatePipelineExecution()` - Update pipeline status
- `updateStageExecution()` - Update stage status
- `updateJobExecution()` - Update job status
- `findPipelineExecutionById()` - Find pipeline by ID
- `getPipelineExecutions()` - Get all executions for a pipeline
- `getStageExecutions()` - Get all stages for a pipeline
- `getJobExecutions()` - Get all jobs for a stage
