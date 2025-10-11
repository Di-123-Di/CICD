# CI/CD System Technology Stack

## Project Overview

This document outlines the technology stack for our custom CI/CD system designed to address specific needs discovered while using existing CI/CD platforms. The system enables local execution of CI/CD pipelines while maintaining configuration within the repository itself.

## Component Architecture

Our CI/CD system consists of three main components:
- **CLI**: Command-line interface for local and server-side pipeline execution
- **Two Services**: Pipeline Service and Job Consumer Service for pipeline orchestration and execution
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
- **JGit 6.7.0**: Pure Java Git implementation for repository operations
- **SLF4J 2.0.7** + **Logback 1.4.11**: Logging framework with structured output
- **JGraphT 1.5.2**: Graph algorithms for dependency cycle detection
- **Jansi 2.4.1**: ANSI color support for enhanced terminal output
- **JUnit 5.10+**: Testing framework with comprehensive test coverage
- **AssertJ 3.24+**: Fluent assertions for readable test code
- **Mockito 5.5+**: Mocking framework for unit testing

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
- **Deployment**: Standalone JAR

#### **Job Consumer Service**
- **Purpose**: Job consumption and internal execution
- **Technology**: Spring Boot 3.2.5 with Java 21
- **Functions**: Job consumption from queue, internal job execution, result collection
- **Connections**: RabbitMQ, PostgreSQL
- **Deployment**: Standalone JAR or Docker container for better isolation and portability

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
    - `docker-maven-plugin` (0.40.0): Docker image building
    - `maven-surefire-plugin` (3.1.2): Unit test execution
    - `maven-failsafe-plugin` (3.1.2): Integration test execution

### Key Libraries
- **Spring Boot 3.2.5**: Application framework and dependency injection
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
    - `liquibase-maven-plugin` (4.24.0): Database migration management
    - `maven-sql-plugin` (1.5): SQL script execution

### Key Libraries
- **Spring Data JPA 3.2+**: Object-relational mapping
- **PostgreSQL Driver 42.6+**: JDBC driver for PostgreSQL

---

## Additional Software Dependencies

### Message Queue
- **RabbitMQ 3.12+**: Message queue and job routing
  - Job queuing and processing
  - Guaranteed delivery and dead letter queues
  - Asynchronous job processing capabilities
  - ACK/NACK support for reliable job processing

### Development Tools
- **Git 2.40+**: Version control integration
- **Maven Wrapper**: Consistent build tool version across environments
- **Docker Engine 24.0+**: Container runtime for Job Executor Service
  - Used for job execution isolation and portability
  - Required for integration testing
  - Supports multiple base images (Ubuntu, Alpine, CentOS)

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
│   ├── docker-compose.yml     # Local development setup
│   ├── Dockerfile             # Service container image
│   └── pom.xml                # Job Executor POM
├── cicd-job-consumer/         # Job Consumer Service (Spring Boot)
│   ├── src/main/java/
│   │   └── com/company/cicd/jobconsumer/
│   │       ├── queue/         # RabbitMQ job consumption
│   │       ├── execution/     # Internal job execution
│   │       ├── database/      # PostgreSQL integration
│   │       └── config/        # Configuration classes
│   ├── src/main/resources/
│   │   ├── application.yml    # Spring Boot configuration
│   │   └── logback-spring.xml # Logging configuration
│   ├── src/test/java/         # Unit and integration tests
│   ├── pom.xml                # Job Consumer POM
│   └── Dockerfile             # Optional Docker container
├── docker-compose/           # Local development environment
│   ├── docker-compose.yml    # Local services (PostgreSQL, RabbitMQ)
│   ├── docker-compose.dev.yml # Development overrides
│   └── .env.example          # Environment variables template
├── scripts/                  # Build and deployment scripts
│   ├── build.sh              # Build all modules
│   ├── test.sh               # Run all tests
│   ├── install-macos.sh      # macOS installation script
│   └── install.sh            # Linux installation script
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
│       └── release.yml        # Release pipeline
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
- **Triggers**: Pull requests to main/develop branches
- **Jobs**:
  - **Code Quality**: Checkstyle, SpotBugs, compilation checks
  - **Unit Tests**: JUnit tests with 70% coverage requirement
  - **Integration Tests**: Full test suite with PostgreSQL and Redis services
  - **Security Scan**: OWASP dependency check and SpotBugs security analysis

#### 2. Main Branch Pipeline (`.github/workflows/main-validation.yml`)
- **Triggers**: Pushes to main branch + manual dispatch
- **Jobs**:
  - **Code Quality**: Same as PR pipeline
  - **Comprehensive Tests**: All tests with 70% coverage requirement
  - **Build Artifacts**: Production builds and Docker images
  - **Performance Tests**: Load testing with built artifacts

#### 3. Release Pipeline (`.github/workflows/release.yml`)
- **Triggers**: Version tags (v*) + manual dispatch
- **Jobs**:
  - **Release Validation**: 70% coverage requirement
  - **Multi-Platform Build**: Native images with GraalVM + multi-arch Docker
  - **Load Tests**: Performance validation
  - **Maven Central Deploy**: Automated publishing to Maven Central
  - **Documentation Site**: Javadoc and site generation with GitHub Pages

---

## Local Execution Requirements

### Local Development Environment
- All components (CLI, Pipeline Service, Job Consumer Service, DataStore) must run locally
- No changes to repository CI/CD configuration required
- Configuration files must be committed to the repository
- Only committed changes are considered by the CI/CD system
- Minimal dependencies: Java 21, PostgreSQL, RabbitMQ

### CLI Capabilities
- Command-line interface for local pipeline execution
- Direct method calls to Pipeline Service
- Script integration support
- Local service orchestration

### Service Deployment
- **Pipeline Service**: Standalone JAR deployment
- **Job Consumer Service**: Standalone JAR or Docker container
- **Database**: PostgreSQL (external managed service)
- **Message Queue**: RabbitMQ for job processing
