# Data Store Documentation

This document describes the database schema for the CI/CD Pipeline System, including tables, keys, indexes, and constraints.

**Database:** PostgreSQL  
**Schema:** public  
**Timezone:** UTC (all timestamps stored in TIMESTAMPTZ)

---

## Tables Overview

| Table | Description |
|-------|-------------|
| `pipeline_executions` | Stores pipeline run records |
| `stage_executions` | Stores stage execution records within a pipeline run |
| `job_executions` | Stores individual job execution records within a stage |

---

## Table: `pipeline_executions`

Stores information about each pipeline run.

### Columns

| Column | Type | Nullable | Description |
|--------|------|----------|-------------|
| `id` | BIGSERIAL | NOT NULL | Primary key, auto-incremented |
| `pipeline_name` | VARCHAR(255) | NOT NULL | Name of the pipeline |
| `start_time` | TIMESTAMPTZ | NOT NULL | When the pipeline started |
| `end_time` | TIMESTAMPTZ | NULL | When the pipeline completed |
| `status` | VARCHAR(20) | NOT NULL | Execution status |
| `run_no` | INTEGER | NOT NULL | Run number (increments per pipeline) |
| `git_hash` | VARCHAR(40) | NULL | Git commit hash |
| `git_branch` | VARCHAR(255) | NULL | Git branch name |
| `git_repo` | VARCHAR(500) | NULL | Git repository URL |
| `created_at` | TIMESTAMPTZ | NULL | Record creation timestamp |
| `updated_at` | TIMESTAMPTZ | NULL | Last update timestamp |

### Primary Key

- `id` (BIGSERIAL)

### Unique Constraints

| Constraint | Columns | Description |
|------------|---------|-------------|
| `idx_pipeline_executions_unique_run` | `(pipeline_name, run_no)` | Ensures unique run number per pipeline |

### Check Constraints

| Constraint | Definition |
|------------|------------|
| `pipeline_executions_status_check` | `status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED')` |

### Indexes

| Index Name | Columns | Type |
|------------|---------|------|
| `idx_pipeline_executions_pipeline_name` | `pipeline_name` | B-tree |
| `idx_pipeline_executions_run_no` | `(pipeline_name, run_no)` | B-tree |
| `idx_pipeline_executions_status` | `status` | B-tree |
| `idx_pipeline_executions_git_hash` | `git_hash` | B-tree |
| `idx_pipeline_executions_git_branch` | `git_branch` | B-tree |
| `idx_pipeline_executions_start_time` | `start_time` | B-tree |
| `idx_pipeline_executions_unique_run` | `(pipeline_name, run_no)` | Unique |

---

## Table: `stage_executions`

Stores information about each stage execution within a pipeline run.

### Columns

| Column | Type | Nullable | Description |
|--------|------|----------|-------------|
| `id` | BIGSERIAL | NOT NULL | Primary key, auto-incremented |
| `pipeline_name` | VARCHAR(255) | NOT NULL | Name of the pipeline |
| `stage_name` | VARCHAR(255) | NOT NULL | Name of the stage |
| `start_time` | TIMESTAMPTZ | NOT NULL | When the stage started |
| `end_time` | TIMESTAMPTZ | NULL | When the stage completed |
| `status` | VARCHAR(20) | NOT NULL | Execution status |
| `pipeline_execution_id` | BIGINT | NOT NULL | Foreign key to pipeline_executions |
| `created_at` | TIMESTAMPTZ | NULL | Record creation timestamp |
| `updated_at` | TIMESTAMPTZ | NULL | Last update timestamp |

### Primary Key

- `id` (BIGSERIAL)

### Foreign Keys

| Constraint | Column | References | On Delete |
|------------|--------|------------|-----------|
| (unnamed) | `pipeline_execution_id` | `pipeline_executions(id)` | CASCADE |

### Check Constraints

| Constraint | Definition |
|------------|------------|
| `stage_executions_status_check` | `status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED')` |

### Indexes

| Index Name | Columns | Type |
|------------|---------|------|
| `idx_stage_executions_pipeline_name` | `pipeline_name` | B-tree |
| `idx_stage_executions_stage_name` | `stage_name` | B-tree |
| `idx_stage_executions_pipeline_execution_id` | `pipeline_execution_id` | B-tree |
| `idx_stage_executions_status` | `status` | B-tree |
| `idx_stage_executions_start_time` | `start_time` | B-tree |
| `idx_stage_executions_pipeline_stage` | `(pipeline_name, stage_name)` | B-tree |

---

## Table: `job_executions`

Stores information about each job execution within a stage.

### Columns

| Column | Type | Nullable | Description |
|--------|------|----------|-------------|
| `id` | BIGSERIAL | NOT NULL | Primary key, auto-incremented |
| `job_id` | VARCHAR(255) | NOT NULL | Unique job identifier (UUID) |
| `job_name` | VARCHAR(255) | NOT NULL | Name of the job |
| `stage_name` | VARCHAR(255) | NOT NULL | Name of the stage |
| `pipeline_name` | VARCHAR(255) | NOT NULL | Name of the pipeline |
| `start_time` | TIMESTAMPTZ | NOT NULL | When the job started |
| `end_time` | TIMESTAMPTZ | NULL | When the job completed |
| `status` | VARCHAR(20) | NOT NULL | Execution status |
| `stage_execution_id` | BIGINT | NOT NULL | Foreign key to stage_executions |
| `log_location` | VARCHAR(500) | NULL | MINIO path for logs |
| `artifact_urls` | TEXT | NULL | JSON array of artifact URLs |
| `created_at` | TIMESTAMPTZ | NULL | Record creation timestamp |
| `updated_at` | TIMESTAMPTZ | NULL | Last update timestamp |

### Primary Key

- `id` (BIGSERIAL)

### Unique Constraints

| Constraint | Columns | Description |
|------------|---------|-------------|
| (inline) | `job_id` | Each job has a unique identifier |

### Foreign Keys

| Constraint | Column | References | On Delete |
|------------|--------|------------|-----------|
| (unnamed) | `stage_execution_id` | `stage_executions(id)` | CASCADE |

### Check Constraints

| Constraint | Definition |
|------------|------------|
| `job_executions_status_check` | `status IN ('PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'SKIPPED')` |

### Indexes

| Index Name | Columns | Type |
|------------|---------|------|
| `idx_job_executions_job_id` | `job_id` | B-tree |
| `idx_job_executions_job_name` | `job_name` | B-tree |
| `idx_job_executions_stage_name` | `stage_name` | B-tree |
| `idx_job_executions_pipeline_name` | `pipeline_name` | B-tree |
| `idx_job_executions_stage_execution_id` | `stage_execution_id` | B-tree |
| `idx_job_executions_status` | `status` | B-tree |
| `idx_job_executions_start_time` | `start_time` | B-tree |
| `idx_job_executions_pipeline_stage_job` | `(pipeline_name, stage_name, job_name)` | B-tree |

---

## Entity Relationships

```
pipeline_executions (1) ──────< (N) stage_executions (1) ──────< (N) job_executions
        │                               │                               │
        └── id (PK)                     ├── id (PK)                     ├── id (PK)
                                        └── pipeline_execution_id (FK)  └── stage_execution_id (FK)
```

- One pipeline execution has many stage executions
- One stage execution has many job executions
- Deleting a pipeline execution cascades to delete all related stages and jobs

---

## Status Values

All three tables use the same status values:

| Status | Description |
|--------|-------------|
| `PENDING` | Waiting for execution |
| `RUNNING` | Currently executing |
| `SUCCESS` | Completed successfully |
| `FAILED` | Completed with failure |
| `SKIPPED` | Not executed (due to previous failure) |

---

## Special Columns

### `log_location` (job_executions)

Stores the MINIO object path prefix where job logs are stored.

**Format:** `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`

**Example:** `logs/my-pipeline/1/build/compile/`

Files stored:
- `stdout.log` - Standard output
- `stderr.log` - Standard error

### `artifact_urls` (job_executions)

Stores artifact URLs as a JSON array string.

**Format:** JSON array of URLs

**Example:**
```json
["http://localhost:9000/cicd-logs/artifacts/my-pipeline/1/build/compile/target/app.jar"]
```

---

## Database Functions

### `update_updated_at_column()`

Trigger function that automatically updates the `updated_at` column to current UTC timestamp on row updates.

### `ensure_utc_timestamp(TIMESTAMPTZ)`

Utility function to ensure timestamps are in UTC timezone.

---

## Triggers

| Trigger | Table | Event | Function |
|---------|-------|-------|----------|
| `update_pipeline_executions_updated_at` | `pipeline_executions` | BEFORE UPDATE | `update_updated_at_column()` |
| `update_stage_executions_updated_at` | `stage_executions` | BEFORE UPDATE | `update_updated_at_column()` |
| `update_job_executions_updated_at` | `job_executions` | BEFORE UPDATE | `update_updated_at_column()` |

---

## Migration History

| Version | Description |
|---------|-------------|
| V1 | Create pipeline_executions table |
| V2 | Create stage_executions table |
| V3 | Create job_executions table |
| V4 | Setup UTC timezone (convert TIMESTAMP to TIMESTAMPTZ) |
| V5 | Add log_location to job_executions |
| V6 | Remove timestamp defaults (managed by JPA) |
| V7 | Add SKIPPED status to all tables |
| V8 | Add artifact_urls to job_executions |

---

## Related Files

- `cicd-database/setup-database.sql` - Complete schema setup script
- `cicd-database/src/main/resources/db/migration/` - Flyway migration files

