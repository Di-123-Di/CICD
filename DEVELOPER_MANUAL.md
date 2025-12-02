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

When services are running, set up port forwarding to access Swagger UI:

#### Local Access (Same Machine)

```bash
kubectl -n cicd port-forward svc/pipeline-service 8080:8080
kubectl -n cicd port-forward svc/job-executor 8082:8082
```

- **Pipeline Service Swagger UI**: http://localhost:8080/api/swagger-ui.html
- **Job Executor Swagger UI**: http://localhost:8082/job-executor/swagger-ui.html

#### Linux VM Access (Remote Access)

If running in a Linux VM and accessing from host machine:

```bash
# Step 1: Port forward with external access (run inside VM)
kubectl -n cicd port-forward --address 0.0.0.0 svc/pipeline-service 8080:8080
kubectl -n cicd port-forward --address 0.0.0.0 svc/job-executor 8082:8082

# Step 2: Get VM IP address (run inside VM)
hostname -I | awk '{print $1}'
# Example output: 192.168.64.5
```

Then access from host browser using VM's IP:
- **Pipeline Service Swagger UI**: `http://<VM_IP>:8080/api/swagger-ui.html`
- **Job Executor Swagger UI**: `http://<VM_IP>:8082/job-executor/swagger-ui.html`

> See [dev-docs/API.md](dev-docs/API.md) for detailed API documentation.

---

## 6. Project Structure

```
tb-cicd/
├── cicd-cli/                          # CLI Application
│   ├── src/main/java/.../cli/
│   │   ├── commands/                  # CLI commands (verify, dryrun, run, status, report)
│   │   ├── dto/                       # Data transfer objects
│   │   ├── service/                   # Service layer (API client, report service)
│   │   ├── util/                      # Utilities (Git, color output)
│   │   └── validation/                # Pipeline validation
│   └── pom.xml
│
├── cicd-common/                       # Shared Library
│   ├── src/main/java/.../common/
│   │   ├── config/                    # Common configurations
│   │   ├── execution/                 # Execution utilities
│   │   ├── message/                   # RabbitMQ message models
│   │   ├── model/                     # Domain models (Pipeline, Job, Stage, ExecutionPlan)
│   │   ├── service/                   # Shared services
│   │   ├── validation/                # Validation error classes
│   │   └── yaml/                      # YAML parsing utilities
│   └── pom.xml
│
├── cicd-database/                     # Database Module
│   ├── src/main/java/.../database/
│   │   ├── entity/                    # JPA entities (PipelineExecution, StageExecution, JobExecution)
│   │   ├── repository/                # Spring Data JPA repositories
│   │   └── service/                   # Database services
│   ├── src/main/resources/db/migration/   # Flyway migrations (V1-V8)
│   ├── setup-database.sql             # Database setup script
│   └── pom.xml
│
├── cicd-pipeline-service/             # Pipeline Orchestration Service
│   ├── src/main/java/.../pipeline/
│   │   ├── config/                    # Spring configurations
│   │   ├── controller/                # REST controllers
│   │   ├── dto/                       # Request/Response DTOs
│   │   └── service/                   # Business logic (execution, reporting, RabbitMQ)
│   ├── Dockerfile
│   └── pom.xml
│
├── cicd-job-executor-service/         # Job Execution Service
│   ├── src/main/java/.../jobexecutor/
│   │   ├── config/                    # Spring and RabbitMQ configurations
│   │   ├── controller/                # REST controllers (health, status)
│   │   ├── model/                     # Job execution models
│   │   └── service/                   # Docker execution, log upload, artifact collection
│   ├── Dockerfile
│   └── pom.xml
│
├── deploy/minikube/                   # Kubernetes Deployment
│   ├── namespace.yaml                 # cicd-system namespace
│   ├── pipeline-service.yaml          # Pipeline Service deployment (local build)
│   ├── pipeline-service.dockerhub.yaml# Pipeline Service deployment (Docker Hub)
│   ├── job-executor.yaml              # Job Executor deployment (local build)
│   ├── job-executor.dockerhub.yaml    # Job Executor deployment (Docker Hub)
│   ├── external-services.yaml         # PostgreSQL/RabbitMQ endpoints
│   ├── pipeline-service-config.yaml   # ConfigMap for Pipeline Service
│   ├── pipeline-service-secrets.yaml  # Secrets for credentials
│   ├── setup-external-services.sh     # Setup script for external services
│   ├── start_minio.sh                 # MINIO startup script
│   └── Di's Guide.md                  # Deployment guide
│
├── scripts/                           # Build and Installation Scripts
│   ├── install-macos.sh               # CLI installation for macOS
│   ├── install.sh                     # CLI installation for Linux
│   ├── install-cli-from-release.sh    # Install CLI from GitHub Releases
│   ├── build-and-push-docker-images.sh# Build and push Docker images
│   └── deploy-k8s-with-dockerhub.sh   # Deploy to Kubernetes
│
├── tests/                             # Integration Tests
│   ├── bats/                          # BATS CLI tests
│   │   ├── cli.bats                   # General CLI tests
│   │   ├── verify.bats                # Verify command tests
│   │   ├── dryrun.bats                # Dryrun command tests
│   │   ├── run.bats                   # Run command tests
│   │   └── report.bats                # Report command tests
│   ├── run-bats-tests.sh              # BATS test runner
│   ├── cleanup-test-data.sh           # Database cleanup
│   └── TESTING.md                     # Testing guide
│
├── dev-docs/                          # Developer Documentation
│   ├── design/                        # System design documents
│   │   ├── high-level-design.md
│   │   ├── pipeline-execution-sequence.md
│   │   └── alternative-designs.md
│   ├── reports/                       # Reports
│   │   ├── tech-stack.md              # Technology stack
│   │   └── weekly/                    # Weekly progress reports
│   ├── API.md                         # API documentation
│   ├── CLI.md                         # CLI documentation
│   └── DATA_STORE.md                  # Database schema
│
├── .github/workflows/                 # GitHub Actions
│   ├── pr-validation.yml              # PR validation
│   ├── main-validation.yml            # Main branch validation
│   ├── release.yml                    # Release pipeline
│   ├── docker-publish.yml             # Docker image publishing
│   └── cli-release.yml                # CLI release
│
├── .pipelines/                        # Example Pipeline Configurations
│   └── *.yaml                         # Sample YAML files
│
├── pom.xml                            # Parent POM (Maven multi-module)
├── Makefile                           # Build automation
├── README.md                          # Project overview
├── USER_MANUAL.md                     # User guide
├── DEVELOPER_MANUAL.md                # Developer guide
├── FeatureStatus.md                   # Feature status
└── LICENSE                            # MIT License
```


---

## Additional Resources

| Resource | Description | Location |
|----------|-------------|----------|
| User Manual | Installation and usage guide | [USER_MANUAL.md](USER_MANUAL.md) |
| Tech Stack | Technology choices and rationale | [dev-docs/reports/tech-stack.md](dev-docs/reports/tech-stack.md) |
| Weekly Reports | Development progress reports | [dev-docs/reports/weekly/](dev-docs/reports/weekly/) |

