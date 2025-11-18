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

The CI/CD system uses a three-tier execution tracking model:

### Pipeline Executions (`pipeline_executions`)
Tracks high-level pipeline execution information:

| Column | Type | Description |
|--------|------|-------------|
| `id` | BIGSERIAL | Primary key |
| `pipeline_name` | VARCHAR(255) | Name of the pipeline |
| `run_no` | INTEGER | Run number (auto-incremented per pipeline) |
| `git_hash` | VARCHAR(40) | Git commit hash |
| `git_branch` | VARCHAR(255) | Git branch name |
| `git_repo` | VARCHAR(500) | Git repository URL |
| `start_time` | TIMESTAMP | Pipeline start time |
| `end_time` | TIMESTAMP | Pipeline end time (null if running) |
| `status` | VARCHAR(20) | PENDING, RUNNING, SUCCESS, FAILED, SKIPPED |
| `created_at` | TIMESTAMP | Record creation time |
| `updated_at` | TIMESTAMP | Record last update time |

### Stage Executions (`stage_executions`)
Tracks stage-level execution within pipelines:

| Column | Type | Description |
|--------|------|-------------|
| `id` | BIGSERIAL | Primary key |
| `pipeline_name` | VARCHAR(255) | Name of the pipeline |
| `stage_name` | VARCHAR(255) | Name of the stage |
| `start_time` | TIMESTAMP | Stage start time |
| `end_time` | TIMESTAMP | Stage end time (null if running) |
| `status` | VARCHAR(20) | PENDING, RUNNING, SUCCESS, FAILED, SKIPPED |
| `pipeline_execution_id` | BIGINT | Foreign key to pipeline_executions.id |
| `created_at` | TIMESTAMP | Record creation time |
| `updated_at` | TIMESTAMP | Record last update time |

### Job Executions (`job_executions`)
Tracks individual job execution within stages:

| Column | Type | Description |
|--------|------|-------------|
| `id` | BIGSERIAL | Primary key |
| `job_id` | VARCHAR(255) | Unique job identifier (UUID) |
| `job_name` | VARCHAR(255) | Name of the job |
| `stage_name` | VARCHAR(255) | Name of the stage |
| `pipeline_name` | VARCHAR(255) | Name of the pipeline |
| `start_time` | TIMESTAMP | Job start time |
| `end_time` | TIMESTAMP | Job end time (null if running) |
| `status` | VARCHAR(20) | PENDING, RUNNING, SUCCESS, FAILED, SKIPPED |
| `stage_execution_id` | BIGINT | Foreign key to stage_executions.id |
| `created_at` | TIMESTAMP | Record creation time |
| `updated_at` | TIMESTAMP | Record last update time |

### Table Relationships
- **Pipeline → Stages**: One pipeline execution has many stage executions
- **Stage → Jobs**: One stage execution has many job executions
- **Cascade Delete**: Deleting a pipeline also deletes all its stages and jobs

### Status Values
All execution entities use consistent status values:
- **`PENDING`**: Initial state when created
- **`RUNNING`**: Currently executing
- **`SUCCESS`**: Completed successfully
- **`FAILED`**: Failed with error
- **`SKIPPED`**: Skipped due to early termination (e.g., previous job failure)

**Note**: Pipeline API also uses `READY_FOR_DOCKER` as an API-only status (not stored in database).

## Database Setup

For complete installation instructions, see: **[INSTALLATION.md](../../INSTALLATION.md)**

For SQL queries and database reference, see: **[DATABASE_QUERIES.md](../../DATABASE_QUERIES.md)**

This includes:
- PostgreSQL installation
- Database and user creation
- Table creation and migrations
- Environment configuration
- SQL query examples
- Troubleshooting guide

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

For configuration instructions, see: **[GETTING_STARTED.md](../../GETTING_STARTED.md)**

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
