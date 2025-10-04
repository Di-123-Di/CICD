# CI/CD System Technology Stack

## Project Overview

This document outlines the technology stack for our custom CI/CD system designed to address specific needs discovered while using existing CI/CD platforms. The system enables local execution of CI/CD pipelines while maintaining configuration within the repository itself.

## Component Architecture

Our CI/CD system consists of three main components:
- **CLI**: Command-line interface for local and server-side pipeline execution
- **Kubernetes Services**: Pod-based backend services for pipeline orchestration and execution
- **DataStore**: Persistent storage for execution history and configuration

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

## Kubernetes Services Component

### Container Orchestration
- **Kubernetes 1.28+**: Container orchestration platform
  - **Ingress Controller**: Path-based routing and load balancing
  - **K8s Services**: Service discovery and load balancing
  - **Pod Management**: Automatic scaling and health management
  - **ConfigMaps & Secrets**: Configuration and credential management

### Pod Architecture
Our system consists of specialized pods, each with specific responsibilities:

#### **Pipeline Validation Pod**
- **Purpose**: Pipeline validation and planning
- **Technology**: Spring Boot 3.2+ with Java 21
- **Functions**: YAML parsing, validation, dependency resolution
- **Connections**: PostgreSQL, Redis, RabbitMQ

#### **Execution Pod**
- **Purpose**: Docker container execution and job processing
- **Technology**: Spring Boot 3.2+ with Java 21
- **Functions**: Docker container management, parallel job processing
- **Connections**: Docker Engine, PostgreSQL, RabbitMQ

#### **Report Pod**
- **Purpose**: Analytics and report generation
- **Technology**: Spring Boot 3.2+ with Java 21
- **Functions**: Generate reports, analytics, metrics
- **Connections**: PostgreSQL, Redis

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
- **Spring Boot 3.2+**: Application framework and dependency injection
- **Docker Java 3.3+**: Docker API client for container management
- **Spring Data JPA 3.2+**: Database abstraction layer
- **Testcontainers 1.19+**: Integration testing with real databases
- **Spring Data Redis**: Redis integration for caching
- **Spring AMQP**: RabbitMQ integration for job queues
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
- **Spring Data Redis**: Redis integration for caching

---

## Additional Software Dependencies

### Container Runtime
- **Docker Engine 24.0+**: Container runtime for pipeline job execution
  - Runs on host OS of Worker Node 1
  - Direct socket access from Execution Pod
  - Container creation, management, and result retrieval

### Message Queue and Caching
- **RabbitMQ 3.12+**: Message queue and job routing
  - Complex routing based on priority, type, dependencies
  - Guaranteed delivery and dead letter queues
  - Parallel job processing capabilities
  - ACK/NACK support for reliable job processing

- **Redis 7.0+**: In-memory data store for caching only
  - Caching parsed pipeline configurations
  - Session storage and temporary data
  - Report caching for quick retrieval
  - Real-time status updates and notifications

### Kubernetes Infrastructure
- **Kubernetes 1.28+**: Container orchestration platform
  - **Ingress Controller**: Path-based routing (`/pipeline/*`, `/report/*`)
  - **K8s Services**: Service discovery and load balancing
  - **Pod Management**: Automatic scaling and health management
  - **ConfigMaps & Secrets**: Configuration and credential management

### Development Tools
- **Git 2.40+**: Version control integration
- **Maven Wrapper**: Consistent build tool version across environments

### Monitoring and Logging
- **Micrometer 1.11+**: Application metrics and monitoring
- **Spring Boot Actuator**: Health checks and monitoring endpoints
- **Logback**: Structured logging with JSON output
- **Prometheus**: Metrics collection (future enhancement)

---

## Repository Configuration

### Proposed Repository Structure
```
tb-cicd/                       # Maven multi-module project
├── cicd-validation/           # Centralized Validation Service (Spring Boot)
│   ├── src/main/java/
│   │   └── com/company/cicd/validation/
│   │       ├── cli/           # CLI module with commands
│   │       │   ├── commands/  # CLI commands (VerifyCommand, RunCommand, ReportCommand)
│   │       │   ├── client/    # HTTP client for K8s services
│   │       │   └── config/    # CLI configuration
│   │       ├── common/        # Shared utilities and models
│   │       │   ├── model/     # YAML data models (Pipeline, Job, Stage)
│   │       │   ├── validation/# Validation error classes
│   │       │   ├── yaml/      # YAML parsing utilities
│   │       │   ├── dto/       # Data transfer objects
│   │       │   └── exception/ # Common exceptions
│   │       ├── pipeline/      # Pipeline validation logic
│   │       │   ├── validation/# Complex validation (dependencies, cycles)
│   │       │   ├── cache/     # Redis caching service
│   │       │   ├── queue/     # RabbitMQ job publishing
│   │       │   └── database/  # PostgreSQL integration
│   │       ├── api/           # Validation API endpoints
│   │       │   ├── controller/# REST API endpoints
│   │       │   └── service/   # Business logic
│   │       └── config/        # Configuration classes
│   ├── src/main/resources/
│   │   ├── application.yml    # Spring Boot configuration
│   │   ├── logback-spring.xml # Logging configuration
│   │   └── cli-application.yml # CLI-specific configuration
│   ├── src/test/java/         # Comprehensive test suite
│   │   ├── cli/               # CLI tests
│   │   ├── common/            # Common utility tests
│   │   ├── pipeline/          # Pipeline validation tests
│   │   └── integration/       # Integration tests
│   └── Dockerfile             # Container image definition
├── cicd-execution/            # Execution Pod (Spring Boot)
│   ├── src/main/java/
│   │   └── com/company/cicd/execution/
│   │       ├── docker/        # Docker container management
│   │       ├── queue/         # RabbitMQ job consumption
│   │       ├── database/      # PostgreSQL integration
│   │       ├── service/       # Business logic
│   │       └── config/        # Configuration classes
│   ├── src/main/resources/
│   │   ├── application.yml    # Spring Boot configuration
│   │   └── logback-spring.xml # Logging configuration
│   ├── src/test/java/         # Unit and integration tests
│   └── Dockerfile             # Container image definition
├── cicd-report/               # Report Pod (Spring Boot)
│   ├── src/main/java/
│   │   └── com/company/cicd/report/
│   │       ├── analytics/     # Report generation
│   │       ├── cache/         # Redis caching
│   │       ├── database/      # PostgreSQL queries
│   │       ├── controller/    # REST API endpoints
│   │       └── service/       # Business logic
│   ├── src/main/resources/
│   │   ├── application.yml    # Spring Boot configuration
│   │   └── logback-spring.xml # Logging configuration
│   ├── src/test/java/         # Unit and integration tests
│   └── Dockerfile             # Container image definition
├── k8s/                      # Kubernetes manifests
│   ├── namespace.yaml         # Namespace definition
│   ├── ingress.yaml          # Ingress Controller configuration
│   ├── services.yaml         # K8s Services definitions
│   ├── deployments.yaml      # Pod deployments
│   ├── configmaps.yaml       # Configuration management
│   ├── secrets.yaml          # Secret management
│   ├── rabbitmq/             # RabbitMQ deployment
│   │   ├── deployment.yaml
│   │   ├── service.yaml
│   │   └── configmap.yaml
│   └── redis/                # Redis deployment
│       ├── deployment.yaml
│       ├── service.yaml
│       └── configmap.yaml
├── docker-compose/           # Local development environment
│   ├── docker-compose.yml    # Local services (PostgreSQL, Redis, RabbitMQ)
│   ├── docker-compose.dev.yml # Development overrides
│   └── .env.example          # Environment variables template
├── scripts/                  # Build and deployment scripts
│   ├── build.sh              # Build all modules
│   ├── test.sh               # Run all tests
│   ├── deploy-k8s.sh         # Deploy to Kubernetes
│   ├── install-macos.sh      # macOS installation script
│   └── install.sh            # Linux installation script
├── dev-docs/                 # Documentation
│   ├── design/               # System design documents
│   │   ├── high-level-design.md
│   │   ├── alternative-designs.md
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
├── cicd                      # CLI executable (generated from cicd-validation)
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

### Workflow Features
- **Service Containers**: PostgreSQL and Redis for integration testing
- **Maven Dependency Caching**: Faster builds with cached dependencies
- **Coverage Thresholds**: 70% for all pipelines (PR, main, release)
- **Artifact Management**: Test results and build outputs
- **Multi-platform Support**: Docker Buildx for multiple architectures
- **Security Scanning**: OWASP and SpotBugs analysis
- **Native Image Compilation**: GraalVM for fast startup times
- **Automated Deployment**: Maven Central and GitHub Pages publishing

---

## Quality Gates and Requirements

### Code Coverage Requirements
- **All Pipelines**: Minimum 70% line coverage

### Static Analysis Requirements
- **Checkstyle**: Zero violations with custom ruleset
- **SpotBugs**: Zero high-priority bugs
- **Dependency Check**: No vulnerabilities above medium severity
- **Javadoc Coverage**: 100% for public APIs

### Performance Requirements
- **CLI Startup Time**: < 2 seconds (with JVM warmup)
- **Native Image**: < 100ms startup time (with GraalVM)
- **Memory Usage**: < 512MB heap for typical operations
- **YAML Parsing**: Handle files up to 50MB


---

## Development Workflow

### Local Development Setup
```bash
# Build all modules
./mvnw clean compile

# Run tests with coverage
./mvnw clean verify

# Run CLI locally
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/valid-pipeline.yaml

# Test error reporting
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/invalid-pipeline.yaml

# Build native image (optional)
./mvnw clean package -P native-image
```

### Testing Strategy
- **Unit Tests**: JUnit 5 with Mockito for mocking
- **Integration Tests**: Testcontainers for database and Redis testing
- **End-to-End Tests**: Full CLI workflow testing with temporary Git repos
- **Performance Tests**: JMH (Java Microbenchmark Harness) for critical paths

### IDE Integration
- **IntelliJ IDEA**: Native Maven support with code coverage integration
- **Eclipse**: M2Eclipse plugin with Checkstyle/SpotBugs integration
- **VS Code**: Java Extension Pack with Maven support

---

## Local Execution Requirements

### Local Development Environment
- All components (CLI, Services, DataStore) must run locally
- No changes to repository CI/CD configuration required
- Configuration files must be committed to the repository
- Only committed changes are considered by the CI/CD system

### CLI Capabilities
- Command-line interface for local pipeline execution
- Server-side execution capability
- Script integration support
- Local service orchestration
