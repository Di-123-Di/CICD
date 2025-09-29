# CI/CD System Technology Stack

## Project Overview

This document outlines the technology stack for our custom CI/CD system designed to address specific needs discovered while using existing CI/CD platforms. The system enables local execution of CI/CD pipelines while maintaining configuration within the repository itself.

## Component Architecture

Our CI/CD system consists of three main components:
- **CLI**: Command-line interface for local and server-side pipeline execution
- **Services**: Backend services for pipeline orchestration and execution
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

## Services Component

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
- **Spring WebFlux**: Reactive web framework for async pipeline operations
- **Docker Java 3.3+**: Docker API client for container management
- **Spring Data JPA 3.2+**: Database abstraction layer
- **Liquibase 4.24+**: Database migration management
- **Spring Integration**: Message routing and transformation
- **Quartz Scheduler 2.3+**: Job scheduling and pipeline orchestration
- **Testcontainers 1.19+**: Integration testing with real databases
- **Spring Data Redis**: Redis integration for caching and job queues
- **Micrometer 1.11+**: Application metrics and monitoring

### Framework
- **Spring Boot**: Full-stack framework with auto-configuration
- **Spring Security**: Authentication and authorization (future enhancement)
- **Spring WebFlux**: Reactive programming model for high-performance operations

---

## DataStore Component

### Database Systems
- **PostgreSQL 15+**: Primary database for production
  - JSONB support for flexible pipeline configuration storage
  - Strong consistency and ACID compliance
  - Excellent performance with complex queries
  - Full-text search capabilities
- **H2 Database 2.2+**: In-memory database for development and testing
  - Zero-configuration setup
  - Compatible SQL dialect with PostgreSQL
  - Fast startup for local development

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
- **Hibernate 6.3+**: JPA implementation with advanced features
- **Liquibase 4.24+**: Database version control and migrations
- **PostgreSQL Driver 42.6+**: JDBC driver for PostgreSQL
- **HikariCP 5.0+**: High-performance connection pooling
- **Spring Data Redis**: Redis integration for caching

---

## Additional Software Dependencies

### Container Runtime
- **Docker 24.0+**: Container execution environment for pipeline jobs
- **Docker Compose 2.20+**: Multi-container application orchestration

### Message Queue and Caching
- **Redis 7.0+**: In-memory data store for:
  - Job queue management (with Spring Data Redis)
  - Caching parsed pipeline configurations
  - Real-time status updates and notifications
- **RabbitMQ 3.12+**: Alternative message broker for complex routing scenarios

### Development Tools
- **Git 2.40+**: Version control integration
- **Maven Wrapper**: Consistent build tool version across environments
- **GraalVM 21+**: Native image compilation (optional for CLI performance)

### Monitoring and Logging
- **Micrometer 1.11+**: Application metrics and monitoring
- **Spring Boot Actuator**: Health checks and monitoring endpoints
- **Logback**: Structured logging with JSON output
- **Prometheus**: Metrics collection (future enhancement)

---

## Repository Configuration

### Repository Structure
```
cicd-system/                    # Maven multi-module project
├── cicd-cli/                  # CLI module with error reporting
│   ├── src/main/java/
│   │   └── com/company/cicd/cli/
│   │       ├── commands/      # CLI commands (VerifyCommand)
│   │       └── validation/    # Pipeline validation logic
│   └── src/test/java/         # Comprehensive test suite
├── cicd-common/               # Shared utilities and models
│   ├── src/main/java/
│   │   └── com/company/cicd/common/
│   │       ├── model/         # YAML data models
│   │       ├── validation/    # Validation error classes
│   │       └── yaml/          # YAML parsing utilities
│   └── src/test/java/         # Unit tests
├── dev-docs/                  # Documentation
│   └── reports/
│       └── tech-stack.md      # Technology stack documentation
├── .pipelines/               # Example pipeline configurations
│   ├── valid-pipeline.yaml    # Complete valid pipeline example
│   ├── invalid-pipeline.yaml  # Comprehensive error examples
│   ├── type-mismatch.yaml     # Type mismatch errors
│   ├── cycle-dependency.yaml  # Circular dependency detection
│   ├── missing-reference.yaml # Missing job references
│   └── duplicate-names.yaml   # Duplicate name validation
└── pom.xml                   # Parent POM configuration
```

### Repository Names
1. **`cicd-system`**: Main Maven multi-module repository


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
