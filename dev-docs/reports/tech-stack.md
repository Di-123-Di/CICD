# CI/CD System Technology Stack

## Project Overview

This document outlines the technology stack for our custom CI/CD system designed to address specific needs discovered while using existing CI/CD platforms. The system enables local execution of CI/CD pipelines while maintaining configuration within the repository itself.

## Component Architecture

Our CI/CD system consists of three main components:
- **CLI**: Command-line interface for pipeline execution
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
  - **Kubernetes (Recommended)**: Docker container from Docker Hub (`linmengl28/cicd-pipeline-service:latest`) or local image

#### **Job Executor Service**
- **Purpose**: Job execution and Docker container management
- **Technology**: Spring Boot 3.2.5 with Java 21
- **Functions**: Job execution from queue, Docker container orchestration, result collection, log storage
- **Connections**: RabbitMQ, PostgreSQL, Docker Engine (DinD sidecar), MINIO (log storage)
- **Deployment**: 
  - **Kubernetes (Recommended)**: Docker container from Docker Hub (`linmengl28/cicd-job-executor-service:latest`) or local image with DinD sidecar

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
  - Minikube for testing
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
  - **Pipeline Service**: Deployed as Kubernetes Deployment using Docker Hub image or local image
  - **Job Executor Service**: Deployed as Kubernetes Deployment with DinD sidecar using Docker Hub image or local image
  - **External Services**: PostgreSQL and RabbitMQ run locally, exposed via Kubernetes Endpoints
- **Benefits**:
  - Production-like environment
  - Scalable and resource-efficient
  - Fast deployment with Docker Hub images (no build required) or use local images
  - Isolated job execution with DinD

### CLI Installation

**Option A: Build from Source (Recommended)**
- Requires Java 21 and Maven
- Scripts: 
  - `./scripts/install-macos.sh` (macOS)
  - `sudo ./scripts/install.sh` (Linux)
- Builds CLI from source code and installs to `~/.local/bin/cicd`

**Option B: Install from GitHub Releases (If Available)**
- Requires Java 21 (no Maven required)
- **Method 1: Use installation script** (Recommended)
  - Cross-platform script: `./scripts/install-cli-from-release.sh`
  - Works on both macOS and Linux
  - Automatically downloads and installs pre-built CLI from GitHub Releases
- **Method 2: Manual download**
  - Download CLI archive from GitHub Releases page
  - Extract and install manually (see USER_MANUAL.md for details)

### Service Deployment Summary

| Component | K8s Deployment |
|-----------|----------------|
| **Pipeline Service** | Docker Hub image or Local image |
| **Job Executor Service** | Docker Hub image or Local image + DinD |
| **Database** | Local (via Endpoints) |
| **RabbitMQ** | Local (via Endpoints) |
| **MINIO** | Local (optional) |
| **Build Required** | ❌ No (Docker Hub) or ✅ Yes (Local image) |
