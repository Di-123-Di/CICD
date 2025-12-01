# Developer Manual

This document provides an index of technical documentation for developers working on the CI/CD Pipeline System.

---

## Documentation Index

| Document | Description | Location |
|----------|-------------|----------|
| Feature Status | Implemented and partially implemented features | [FeatureStatus.md](FeatureStatus.md) |
| System Design | Architecture, components, and communication | [dev-docs/design/](dev-docs/design/) |
| CLI Documentation | Command-line interface options and usage | [dev-docs/CLI.md](dev-docs/CLI.md) |
| Data Store | Database schema, tables, keys, and indexes | [dev-docs/DATA_STORE.md](dev-docs/DATA_STORE.md) |
| API Documentation | REST API inputs, outputs, and errors | [dev-docs/API.md](dev-docs/API.md) |

---

## 1. Feature Status

**File:** [FeatureStatus.md](FeatureStatus.md)

Lists all implemented and partially implemented features in the CI/CD system.

- Fully implemented features
- Partially implemented features with explanations

---

## 2. System Design

**Location:** [dev-docs/design/](dev-docs/design/)

### Design Documents

| Document | Description |
|----------|-------------|
| [high-level-design.md](dev-docs/design/high-level-design.md) | System architecture overview with diagrams |
| [pipeline-execution-sequence.md](dev-docs/design/pipeline-execution-sequence.md) | Pipeline execution flow and sequence diagrams |
| [alternative-designs.md](dev-docs/design/alternative-designs.md) | Alternative design considerations |

### Key Topics Covered

- **Components**: CLI, Pipeline Service, Job Executor Service, PostgreSQL, RabbitMQ, MinIO
- **Communication**: HTTP APIs, RabbitMQ message queue, database queries
- **Topology**: Local CLI → Kubernetes cluster (Pipeline Service, Job Executor with DinD sidecar) → External services

---

## 3. CLI Documentation

**File:** [dev-docs/CLI.md](dev-docs/CLI.md)

Documents all CLI commands and options.

### Features

- List of all commands (`verify`, `dryrun`, `run`, `status`, `report`)
- Options with explanations for each command
- All options available via `--help` for commands and sub-commands

### Quick Reference

```bash
cicd --help              # Show all commands
cicd verify --help       # Show verify options
cicd run --help          # Show run options
cicd status --help       # Show status options
cicd report --help       # Show report options
```

---

## 4. Data Store

**File:** [dev-docs/DATA_STORE.md](dev-docs/DATA_STORE.md)

Documents the database schema design.

### Contents

- **Tables**: `pipeline_executions`, `stage_executions`, `job_executions`
- **Keys**: Primary keys, foreign keys, unique constraints
- **Indexes**: Performance indexes for common queries

---

## 5. Control Component (API Documentation)

**File:** [dev-docs/API.md](dev-docs/API.md)

Documents the REST APIs for the main control/orchestration services.

### Services

- **Pipeline Service** (Port 8080) - Orchestration and reporting
- **Job Executor Service** (Port 8082) - Job execution and health monitoring

### API Documentation Features

- **Inputs**: Request parameters and body schemas
- **Outputs**: Response schemas with examples
- **Errors/Failures**: Error codes and messages

### Interactive Documentation (Swagger UI)

When services are running with port forwarding:

- **Pipeline Service Swagger UI**: http://localhost:8080/api/swagger-ui.html
- **Job Executor Swagger UI**: http://localhost:8082/job-executor/swagger-ui.html

---

## Additional Resources

| Resource | Description | Location |
|----------|-------------|----------|
| User Manual | Installation and usage guide | [USER_MANUAL.md](USER_MANUAL.md) |
| Troubleshooting | Common issues and solutions | [TROUBLESHOOTING.md](TROUBLESHOOTING.md) |
| Tech Stack | Technology choices and rationale | [dev-docs/reports/tech-stack.md](dev-docs/reports/tech-stack.md) |
| Weekly Reports | Development progress reports | [dev-docs/reports/weekly/](dev-docs/reports/weekly/) |

