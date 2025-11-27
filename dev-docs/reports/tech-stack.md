# CI/CD System Technology Stack

## Project Overview

This document outlines the technology stack for our custom CI/CD system designed to address specific needs discovered while using existing CI/CD platforms. The system enables local execution of CI/CD pipelines while maintaining configuration within the repository itself.

## Component Architecture

Our CI/CD system consists of three main components:
- **CLI**: Command-line interface for local and server-side pipeline execution
- **Two Services**: Pipeline Service and Job Executor Service for pipeline orchestration and execution
- **DataStore**: PostgreSQL database for execution history and configuration

---

## CLI Component

### Programming Language
- **Java 21 (LTS)**
  - Strong type system for reliable CLI parsing and validation
  - Excellent error handling with exceptions
  - Native compilation support with GraalVM for fast startup
  - Cross-platform JVM compatibility
  - Virtual threads for improved concurrency

### Build Tools
- **Maven 3.9+**: Primary build and dependency management system
  - **Plugins:**
    - `maven-compiler-plugin` (3.11.0): Java compilation
    - `maven-shade-plugin` (3.4.1): Fat JAR creation for CLI distribution
    - `maven-surefire-plugin` (3.1.2): Unit test execution
    - `maven-failsafe-plugin` (3.1.2): Integration test execution
    - `jacoco-maven-plugin` (0.8.10): Test coverage generation (minimum 80% coverage)
    - `maven-javadoc-plugin` (3.5.0): Documentation generation
    - `spotbugs-maven-plugin` (4.7.3.5): Static analysis and bug detection
    - `maven-checkstyle-plugin` (3.3.0): Code style checking

### Key Libraries
- **Picocli 4.7.5**: Modern CLI framework with annotation-based command parsing
- **Jackson 2.15.2**: JSON/YAML processing and data binding with location-aware parsing
- **JGit 6.7.0.202309050840-r**: Pure Java Git implementation for repository operations
- **SLF4J 2.0.7** + **Logback 1.4.11**: Logging framework with structured output
- **JGraphT 1.5.2**: Graph algorithms for dependency cycle detection
- **Jansi 2.4.1**: ANSI color support for enhanced terminal output
- **JUnit 5.10.0**: Testing framework with comprehensive test coverage
- **AssertJ 3.24.2**: Fluent assertions for readable test code
- **Mockito 5.18.0**: Mocking framework for unit testing

### Framework
- **Picocli Framework**: Annotation-driven CLI with subcommands and parameter validation
- **Jackson Data Binding**: For YAML parsing with location-aware error reporting
- **JGraphT Graph Framework**: For dependency cycle detection algorithms

### Error Reporting System
- **Location-Aware Parsing**: Jackson YAML parser with JsonLocation for precise error positioning
- **IDE-Friendly Format**: Error messages follow `<filename>:<line>:<column>:<message>` format
- **Comprehensive Validation**: Type mismatches, circular dependencies, missing references, duplicate names
- **Structured Error Types**: Categorized error types for programmatic handling
- **Colorized Output**: Jansi integration for enhanced terminal experience

---

## Services Component

### Service Architecture
Our system consists of two specialized services, each with specific responsibilities:

#### **Pipeline Service**
- **Purpose**: Pipeline validation, planning, and job publishing
- **Technology**: Spring Boot 3.2.5 with Java 21
- **Functions**: YAML parsing, validation, dependency resolution, job queuing, report generation
- **Connections**: PostgreSQL, RabbitMQ
- **Deployment**: 
  - **Kubernetes (Recommended)**: Docker container from Docker Hub (`linmengl28/cicd-pipeline-service:latest`)
  - **Local (Development)**: Standalone JAR
  - **Docker Compose (Alternative)**: Using Docker Hub images

#### **Job Executor Service**
- **Purpose**: Job execution and Docker container management
- **Technology**: Spring Boot 3.2.5 with Java 21
- **Functions**: Job execution from queue, Docker container orchestration, result collection, log storage
- **Connections**: RabbitMQ, PostgreSQL, Docker Engine (DinD sidecar), MINIO (log storage)
- **Deployment**: 
  - **Kubernetes (Recommended)**: Docker container from Docker Hub (`linmengl28/cicd-job-executor-service:latest`) with DinD sidecar
  - **Local (Development)**: Standalone JAR or Docker container
  - **Docker Compose (Alternative)**: Using Docker Hub images

### Programming Language
- **Java 21 (LTS)**
  - Virtual threads for high concurrency pipeline execution
  - Records for immutable data structures
  - Pattern matching for cleaner code
  - Strong type system for reliable service operations

### Build Tools
- **Maven 3.9+**: Build and dependency management
  - **Plugins:**
    - `maven-compiler-plugin` (3.11.0): Java compilation
    - `jacoco-maven-plugin` (0.8.10): Test coverage (minimum 75% coverage)
    - `maven-javadoc-plugin` (3.5.0): API documentation generation
    - `spotbugs-maven-plugin` (4.7.3.5): Static analysis
    - `maven-checkstyle-plugin` (3.3.0): Code style enforcement
    - `maven-surefire-plugin` (3.1.2): Unit test execution
    - `maven-failsafe-plugin` (3.1.2): Integration test execution

### Key Libraries
- **Spring Boot 3.2.0**: Application framework and dependency injection
- **Spring Data JPA 3.2+**: Database abstraction layer
- **Testcontainers 1.19.8**: Integration testing with real databases and Docker containers
- **Spring AMQP**: RabbitMQ integration for job queues
- **Docker Java API**: Direct Docker container management for job execution
- **Micrometer 1.11+**: Application metrics and monitoring

### Framework
- **Spring Boot**: Full-stack framework with auto-configuration

---

## DataStore Component

### Database Systems
- **PostgreSQL 15+**: Primary database for production (External managed service)
  - JSONB support for flexible pipeline configuration storage
  - Strong consistency and ACID compliance
  - Excellent performance with complex queries
  - Full-text search capabilities
  - High availability with managed service
  - Stores execution data and job results

### Programming Language
- **Java 21**: Database interaction and ORM mapping
- **SQL**: Database schema design and query optimization

### Build Tools
- **Maven**: For database utility scripts and schema management
  - **Plugins:**
    - `flyway-maven-plugin` (9.22.3): Database migration management
    - `maven-sql-plugin` (1.5): SQL script execution

### Key Libraries
- **Spring Data JPA 3.2+**: Object-relational mapping
- **Flyway 9.22.3**: Database migration and version control
- **PostgreSQL Driver 42.6+**: JDBC driver for PostgreSQL

---

## Additional Software Dependencies

### Message Queue
- **RabbitMQ 3.12+**: Message queue and job routing
  - Job queuing and processing
  - Guaranteed delivery with single queue architecture
  - Asynchronous job processing capabilities
  - ACK/NACK support for reliable job processing
  - Automatic pipeline job removal on failure

### Development Tools
- **Git 2.40+**: Version control integration
- **Maven Wrapper**: Consistent build tool version across environments
- **Docker Engine 24.0+**: Container runtime for Job Executor Service
  - Used for job execution isolation and portability
  - Required for integration testing
  - Supports multiple base images (Ubuntu, Alpine, CentOS)
- **Kubernetes/Minikube**: Local K8s cluster for deployment
  - Minikube for local development and testing
  - Kubernetes manifests for production-like deployment
  - DinD (Docker-in-Docker) for job container execution

### Object Storage
- **MINIO**: Object storage for persistent log storage
  - Stores job execution logs (stdout/stderr)
  - Accessible via web console and direct URLs
  - Persistent storage even after job containers terminate

### Monitoring and Logging
- **Micrometer 1.11+**: Application metrics and monitoring
- **Spring Boot Actuator**: Health checks and monitoring endpoints
- **Logback**: Structured logging with JSON output

---

## Repository Configuration

### Proposed Repository Structure
```
tb-cicd/                       # Maven multi-module project
├── cicd-cli/                  # CLI Tool (Java 21 + Picocli)
│   ├── src/main/java/
│   │   └── com/company/cicd/cli/
│   │       ├── commands/      # CLI commands (DryrunCommand, RunCommand, ReportCommand)
│   │       ├── validation/    # Pipeline validation logic
│   │       └── config/        # CLI configuration
│   ├── src/main/resources/
│   │   └── application.yml    # CLI configuration
│   ├── src/test/java/         # CLI tests
│   └── pom.xml                # CLI module POM
├── cicd-common/               # Shared utilities and models
│   ├── src/main/java/
│   │   └── com/company/cicd/common/
│   │       ├── model/         # YAML data models (Pipeline, Job, Stage)
│   │       ├── validation/    # Validation error classes
│   │       ├── yaml/          # YAML parsing utilities
│   │       ├── dto/           # Data transfer objects
│   │       └── exception/     # Common exceptions
│   ├── src/test/java/         # Common utility tests
│   └── pom.xml                # Common module POM
├── cicd-pipeline-service/     # Pipeline Service (Spring Boot)
│   ├── src/main/java/
│   │   └── com/company/cicd/pipeline/
│   │       ├── validation/    # Pipeline validation logic
│   │       ├── planning/      # Execution planning
│   │       ├── queue/         # RabbitMQ job publishing
│   │       ├── database/      # PostgreSQL integration
│   │       ├── report/        # Report generation
│   │       └── config/        # Configuration classes
│   ├── src/main/resources/
│   │   ├── application.yml    # Spring Boot configuration
│   │   └── logback-spring.xml # Logging configuration
│   ├── src/test/java/         # Unit and integration tests
│   └── pom.xml                # Pipeline Service POM
├── cicd-job-executor-service/ # Job Executor Service (Spring Boot)
│   ├── src/main/java/
│   │   └── com/company/cicd/jobexecutor/
│   │       ├── controller/    # REST API endpoints
│   │       ├── model/         # Data transfer objects
│   │       ├── service/       # Docker job execution logic
│   │       └── JobExecutorServiceApplication.java
│   ├── src/test/java/
│   │   └── com/company/cicd/jobexecutor/
│   │       ├── controller/    # Unit tests (mocked)
│   │       ├── model/         # Unit tests
│   │       └── integration/   # Docker integration tests
│   ├── src/main/resources/
│   │   └── application.yml    # Spring Boot configuration
│   ├── docker-compose.yml     # Local development setup (in job-executor-service)
│   ├── Dockerfile             # Service container image
│   └── pom.xml                # Job Executor POM
├── docker-compose.dockerhub.yml  # Docker Compose configuration using Docker Hub images
├── env.example               # Environment variables template
├── scripts/                  # Build and deployment scripts
│   ├── build-and-push-docker-images.sh  # Build and push Docker images to Docker Hub
│   ├── deploy-k8s-with-dockerhub.sh      # Deploy to Kubernetes using Docker Hub images
│   └── install-cli-from-release.sh      # Install CLI from GitHub Releases
├── deploy/                   # Deployment configurations
│   └── minikube/            # Kubernetes (Minikube) deployment
│       ├── pipeline-service.yaml         # Pipeline Service K8s manifest (local build)
│       ├── pipeline-service.dockerhub.yaml # Pipeline Service K8s manifest (Docker Hub)
│       ├── job-executor.yaml              # Job Executor K8s manifest (local build)
│       ├── job-executor.dockerhub.yaml    # Job Executor K8s manifest (Docker Hub)
│       ├── setup-external-services.sh     # Setup PostgreSQL/RabbitMQ endpoints
│       └── start_minio.sh                 # Start MINIO for log storage
├── setup-database.sh         # Database setup script
├── install-macos.sh          # CLI installation (macOS, requires Maven)
├── install.sh                # CLI installation (Linux, requires Maven)
├── dev-docs/                 # Documentation
│   ├── design/               # System design documents
│   │   ├── high-level-design.md
│   │   ├── alternative-designs.md
│   │   ├── pipeline-execution-sequence.md
│   │   ├── report-request-sequence.md
│   │   └── sequence-diagrams.md
│   └── reports/
│       └── tech-stack.md     # Technology stack documentation
├── .pipelines/               # Example pipeline configurations
│   ├── valid-pipeline.yaml    # Complete valid pipeline example
│   ├── invalid-pipeline.yaml  # Comprehensive error examples
│   ├── type-mismatch.yaml     # Type mismatch errors
│   ├── cycle-dependency.yaml  # Circular dependency detection
│   ├── missing-reference.yaml # Missing job references
│   └── duplicate-names.yaml   # Duplicate name validation
├── .github/                  # GitHub Actions workflows
│   └── workflows/
│       ├── pr-validation.yml  # Pull request validation
│       ├── main-validation.yml # Main branch validation
│       ├── release.yml        # Release pipeline
│       ├── docker-publish.yml # Build and publish Docker images to Docker Hub (on release)
│       └── cli-release.yml    # Build and publish CLI to GitHub Releases (on release)
├── cicd                      # CLI executable (generated from cicd-cli)
├── cicd.bat                  # Windows CLI executable
├── mvnw                      # Maven wrapper
├── mvnw.cmd                  # Windows Maven wrapper
├── pom.xml                   # Parent POM configuration
├── README.md                 # Project documentation
└── LICENSE                   # License file
```

### Repository Names
1. **`tb-cicd`**: Main Maven multi-module repository


---

## CI/CD Pipeline Configuration

### GitHub Actions Workflows

The CI/CD system uses GitHub Actions for automated testing, building, and deployment. Three main workflows are configured:

#### 1. Pull Request Pipeline (`.github/workflows/pr-validation.yml`)
- **Triggers**: Pull requests to any branch
- **Jobs**:
  - **Code Quality**: Checkstyle, SpotBugs, compilation checks
  - **Integration Tests**: Full test suite with PostgreSQL and RabbitMQ services
  - **BATS Tests**: Shell script testing for CLI functionality
  - **Security Scan**: SpotBugs static analysis for security vulnerabilities

#### 2. Main Branch Pipeline (`.github/workflows/main-validation.yml`)
- **Triggers**: Pushes to main branch + manual dispatch
- **Jobs**:
  - **Quick Validation**: Fast compilation and unit tests (skips integration tests)
  - **Build Artifacts**: Production JAR builds
  - **Artifact Upload**: Uploads build artifacts for distribution

#### 3. Release Pipeline (`.github/workflows/release.yml`)
- **Triggers**: Version tags (v*) + manual dispatch
- **Jobs**:
  - **Release Validation**: Complete test suite with coverage verification
  - **Build Artifacts**: Production JAR builds for distribution
  - **Artifact Upload**: Uploads release artifacts to GitHub Actions

#### 4. Docker Image Publishing (`.github/workflows/docker-publish.yml`)
- **Triggers**: GitHub Release published, version tags (v*), manual dispatch
- **Jobs**:
  - **Build and Push**: Builds Docker images and pushes to Docker Hub
  - **Images**: `linmengl28/cicd-pipeline-service:latest` and `linmengl28/cicd-job-executor-service:latest`
  - **Note**: Replaces `latest` tag on each release (no version tags)

#### 5. CLI Release (`.github/workflows/cli-release.yml`)
- **Triggers**: GitHub Release published, version tags (v*), manual dispatch
- **Jobs**:
  - **Build CLI**: Builds CLI JAR and creates release archives
  - **GitHub Release**: Creates GitHub Release with CLI downloads (tar.gz, zip)
  - **Distribution**: Enables users to download pre-built CLI without Maven

---

## Deployment Options

### Option 1: Kubernetes Deployment (Recommended)

**Primary deployment method using Minikube:**

- **Prerequisites**: Minikube, kubectl, Docker, PostgreSQL (local), RabbitMQ (local)
- **Deployment**: `make k8s-up-dockerhub`
- **Services**:
  - **Pipeline Service**: Deployed as Kubernetes Deployment using Docker Hub image
  - **Job Executor Service**: Deployed as Kubernetes Deployment with DinD sidecar
  - **External Services**: PostgreSQL and RabbitMQ run locally, exposed via Kubernetes Endpoints
- **Benefits**:
  - Production-like environment
  - Scalable and resource-efficient
  - Fast deployment (no image build required, uses Docker Hub)
  - Isolated job execution with DinD

### Option 2: Docker Compose Deployment (Alternative)

**Simpler deployment for quick testing:**

- **Prerequisites**: Docker, Docker Compose, PostgreSQL (local), RabbitMQ (local)
- **Deployment**: `docker compose -f docker-compose.dockerhub.yml up -d`
- **Services**: Both services run as Docker containers using Docker Hub images
- **Benefits**:
  - No Kubernetes required
  - Quick setup for testing
  - Same Docker Hub images as K8s deployment

### Option 3: Local Development (Build from Source)

**For development and debugging:**

- **Prerequisites**: Java 21, Maven, Docker, PostgreSQL, RabbitMQ
- **Deployment**: 
  - Pipeline Service: `java -jar target/cicd-pipeline-service-*.jar`
  - Job Executor Service: `docker compose up job-executor-service`
- **Benefits**:
  - Full control over code changes
  - Easy debugging
  - No external dependencies

### CLI Installation

**Option A: From GitHub Releases (Recommended - No Build Required)**
- Download pre-built CLI from GitHub Releases
- No Maven or Java build tools required
- Script: `./scripts/install-cli-from-release.sh`

**Option B: Build from Source**
- Requires Java 21 and Maven
- Scripts: `./install-macos.sh` (macOS) or `sudo ./install.sh` (Linux)

### Service Deployment Summary

| Component | K8s Deployment | Docker Compose | Local Development |
|-----------|---------------|---------------|-------------------|
| **Pipeline Service** | Docker Hub image | Docker Hub image | Standalone JAR |
| **Job Executor Service** | Docker Hub image + DinD | Docker Hub image | Standalone JAR or Docker |
| **Database** | Local (via Endpoints) | Local (host.docker.internal) | Local |
| **RabbitMQ** | Local (via Endpoints) | Local (host.docker.internal) | Local |
| **MINIO** | Local (optional) | Local (optional) | Local (optional) |
| **Build Required** | ❌ No | ❌ No | ✅ Yes |
