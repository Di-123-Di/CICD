# CI/CD Pipeline System

A comprehensive Java-based CI/CD pipeline system with CLI validation, microservice architecture, and Kubernetes-based job execution.

## 📖 Documentation

| Document | Description |
|----------|-------------|
| **[USER_MANUAL.md](USER_MANUAL.md)** | Complete installation and usage guide for end users |
| **[DEVELOPER_MANUAL.md](DEVELOPER_MANUAL.md)** | Technical documentation for developers |
| **[FeatureStatus.md](FeatureStatus.md)** | Implemented features and partially completed features |

---

## Overview

This CI/CD system enables you to define, validate, and execute pipelines using YAML configuration files. Jobs run in Docker containers orchestrated by Kubernetes.

### Key Features

- **CLI Tool** - Validate pipelines, preview execution plans, trigger runs, and generate reports
- **Microservices Architecture** - Pipeline Service for orchestration, Job Executor Service for Docker-based execution
- **Kubernetes Deployment** - Services run in Minikube with Docker-in-Docker (DinD) for job isolation
- **Comprehensive Validation** - YAML parsing with detailed error reporting (file:line:column format)
- **Dependency Resolution** - Topological sorting with circular dependency detection
- **Persistent Logging** - Job logs stored in MINIO object storage
- **Artifact Collection** - Upload and access build artifacts

---

## Quick Start

### Prerequisites

- Java 21+
- Maven 3.9+
- Docker
- Kubernetes (Minikube)
- PostgreSQL 15+
- RabbitMQ 3.12+

### Installation

```bash
# Clone the repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Install CLI
./scripts/install-macos.sh  # macOS
./scripts/install.sh        # Linux
```

For complete installation instructions, see **[USER_MANUAL.md](USER_MANUAL.md)**.

### Basic Usage

```bash
# Validate a pipeline
cicd verify .pipelines/valid-pipeline.yaml

# Preview execution plan
cicd dryrun .pipelines/valid-pipeline.yaml

# Run a pipeline
cicd run --name "My Pipeline"

# Check status
cicd status --pipeline "My Pipeline"

# Generate report
cicd report --pipeline "My Pipeline" --run 1
```

---


### Components

| Component | Port | Description |
|-----------|------|-------------|
| CLI | - | Command-line interface for users |
| Pipeline Service | 8080 | Orchestrates pipeline execution |
| Job Executor Service | 8082 | Executes jobs in Docker containers |
| PostgreSQL | 5432 | Stores execution history and status |
| RabbitMQ | 5672 | Message queue for job distribution |
| MINIO | 9000/9001 | Object storage for logs and artifacts |

---

## Pipeline Configuration

Pipelines are defined in YAML files in the `.pipelines/` directory:

```yaml
pipeline:
  name: artifacts-success-pipeline
  description: Simplified pipeline demonstrating 3 artifact pattern types with real files

stages:
  - build
  - test

compile:
  - stage: build
  - image: maven:3.8.6-openjdk-8
  - script:
    - echo "Compiling server-spring module only (fast)..."
    - mvn clean compile -DskipTests -pl server-spring -am
    - echo "Compilation completed"
  - artifacts:
    - README.md
    - pom.xml

test:
  - stage: test
  - image: maven:3.8.6-openjdk-8
  - script:
    - echo "Packaging server-spring module only..."
    - mvn package -DskipTests -pl server-spring -am
    - echo "Package completed"
  - artifacts:
    - server-spring/target/classes/
    - server-spring/target/*.jar
    - "server-spring/**/neu/**/*.java"
```

---

## Technology Stack

| Category | Technologies |
|----------|-------------|
| Language | Java 21 |
| Build | Maven 3.9+ |
| Framework | Spring Boot 3.2 |
| CLI | Picocli |
| Containers | Docker, Kubernetes (Minikube) |
| Database | PostgreSQL 15+ |
| Messaging | RabbitMQ 3.12+ |
| Storage | MINIO |
| Testing | JUnit 5, Mockito, BATS |

---

## Project Structure

```
tb-cicd/
├── cicd-cli/                 # CLI application
├── cicd-common/              # Shared utilities and models
├── cicd-database/            # Database entities and repositories
├── cicd-pipeline-service/    # Pipeline orchestration service
├── cicd-job-executor-service/# Job execution service
├── deploy/minikube/          # Kubernetes deployment manifests
├── scripts/                  # Installation and deployment scripts
├── tests/                    # BATS integration tests
├── dev-docs/                 # Developer documentation
└── .pipelines/               # Example pipeline configurations
```

---

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

---

## Support

For issues and questions:
- Check the **[USER_MANUAL.md](USER_MANUAL.md)** troubleshooting section
- Create an issue in the repository
