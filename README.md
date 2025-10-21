# CI/CD Pipeline Configuration Validator

A Java-based command-line tool for validating YAML pipeline configuration files. This tool implements comprehensive validation rules for CI/CD pipeline configurations, including stage validation, job dependency checking, and circular dependency detection.

## Features

- **YAML Parsing**: Robust YAML file parsing with detailed error reporting
- **Pipeline Validation**: 
  - Validates pipeline configuration structure
  - Ensures at least one stage is defined
  - Validates stage name uniqueness
  - Detects empty stages
- **Job Validation**:
  - Validates job name uniqueness across all stages
  - Checks job dependency references
  - Detects circular dependencies using graph algorithms
- **Execution Plan Generation**: 
  - Generates execution plans with proper job ordering
  - Resolves job dependencies using topological sorting
  - Supports complex dependency graphs
- **Dryrun Mode**: 
  - Preview pipeline execution without running jobs
  - Validate configuration and show execution plan
  - Safe testing of pipeline configurations
- **Run Command**: 
  - Execute pipelines locally with Git validation
  - Support for `--branch` and `--commit` options
  - Validates Git state before execution (no uncommitted changes)
  - Integrates with Pipeline Service for job ordering
- **Error Reporting**: Structured error messages with file, line, and column information
- **CLI Interface**: User-friendly command-line interface with colored output and verbose mode

## Requirements

- Java 21 or higher
- Maven 3.9+ (for building from source)
- Docker (for job execution)
- PostgreSQL (for database)
- RabbitMQ (for message queuing)

## Environment Configuration

The system uses environment variables for configuration. You can use a `.env` file for easy setup:

1. **Copy the environment template:**
   ```bash
   cp env.example .env
   ```

2. **Edit the `.env` file with your settings:**
   ```bash
   # Database Configuration
   DB_HOST=localhost
   DB_PORT=5433
   DB_NAME=cicd_db
   DB_USER=cicd_user
   DB_PASSWORD=cicd_password
   
   # RabbitMQ Configuration
   RABBITMQ_HOST=localhost
   RABBITMQ_PORT=5672
   RABBITMQ_USERNAME=admin
   RABBITMQ_PASSWORD=admin
   
   # Service Ports
   PIPELINE_SERVICE_PORT=8080
   JOB_EXECUTOR_SERVICE_PORT=8082
   ```

3. **Load environment variables:**
   ```bash
   # Using the provided script
   source .env
   
   # Or manually
   source .env
   ```

For detailed configuration options, see [DATABASE_SETUP.md](DATABASE_SETUP.md).

## Installation Options

The CI/CD Pipeline Validator can be used in several ways:

1. **Global Installation (Recommended)**: Install as a system command for easy access from anywhere
2. **Local Wrapper**: Use the provided wrapper scripts in the project directory
3. **Direct JAR**: Run the JAR file directly with `java -jar`

Choose the option that best fits your workflow and system setup.

## Quick Start

### Option 1: Install as Global Command (Recommended)

**For macOS/Linux:**
```bash
# Clone the repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Install globally (macOS - no sudo required)
./install-macos.sh

# Or install globally (Linux - requires sudo)
sudo ./install.sh
```

**For Windows:**
```bash
# Clone the repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Build the project
./mvnw clean package

# Add cicd.bat to your PATH or run directly
cicd.bat verify .pipelines/pipeline.yaml
```

After installation, you can use the `cicd` command from anywhere:
```bash
# Validate a pipeline configuration file
cicd verify .pipelines/pipeline.yaml

# Enable verbose output
cicd verify .pipelines/pipeline.yaml -v

# Disable colored output
cicd verify .pipelines/pipeline.yaml --no-color

# Run pipeline locally
cicd run --name "My Pipeline"

# Run with specific branch and commit
cicd run --name "My Pipeline" --branch main --commit abc123

# Show help
cicd --help
```

### Option 2: Using Local Wrapper Scripts

If you prefer not to install globally, you can use the wrapper scripts directly:

**For Unix/macOS/Linux:**
```bash
# Clone the repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Build the project
./mvnw clean package

# Use the wrapper script
./cicd verify .pipelines/pipeline.yaml
./cicd verify .pipelines/pipeline.yaml -v
./cicd run --name "My Pipeline"
./cicd --help
```

**For Windows:**
```bash
# Clone the repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Build the project
mvnw.cmd clean package

# Use the wrapper script
cicd.bat verify .pipelines/pipeline.yaml
cicd.bat verify .pipelines/pipeline.yaml -v
cicd.bat run --name "My Pipeline"
cicd.bat --help
```

### Option 3: Using the Pre-built JAR

1. Download the JAR file:
   - **Build yourself**: See "Building from Source" section below
2. Run the validator:

```bash
# Validate a pipeline configuration file
java -jar cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/pipeline.yaml

# Generate execution plan (dryrun)
java -jar cicd-cli-1.0.0-SNAPSHOT.jar dryrun .pipelines/pipeline.yaml

# Run pipeline locally
java -jar cicd-cli-1.0.0-SNAPSHOT.jar run --name "My Pipeline"

# Run with specific branch and commit
java -jar cicd-cli-1.0.0-SNAPSHOT.jar run --name "My Pipeline" --branch main --commit abc123

# Enable verbose output
java -jar cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/pipeline.yaml -v

# Disable colored output
java -jar cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/pipeline.yaml --no-color
```

### Building from Source

1. Clone the repository:
```bash
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd
```

2. Build the project:
```bash
./mvnw clean package
```

3. Run the validator:
```bash
# Validate pipeline configuration
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/pipeline.yaml

# Generate execution plan
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar dryrun .pipelines/pipeline.yaml

# Run pipeline locally
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --name "My Pipeline"
```

## Usage

### Basic Validation

**If installed globally:**
```bash
# Validate with default file (.pipelines/pipeline.yaml)
cicd verify

# Validate specific file
cicd verify .pipelines/valid-pipeline.yaml
```

**If using JAR directly:**
```bash
# Validate with default file (.pipelines/pipeline.yaml)
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify

# Validate specific file
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/valid-pipeline.yaml
```

### Dryrun Command

The `dryrun` command validates a pipeline configuration and generates an execution plan without actually running the pipeline.

```bash
# Generate execution plan for a pipeline
cicd dryrun .pipelines/pipeline.yaml

# Dryrun with verbose output
cicd dryrun .pipelines/pipeline.yaml -v

# Dryrun with no colored output
cicd dryrun .pipelines/pipeline.yaml --no-color
```

### Run Command

The `run` command executes a pipeline locally with Git validation and integration with the Pipeline Service for job ordering.

```bash
# Run pipeline by name (from .pipelines directory)
cicd run --name "My Pipeline"

# Run pipeline by file path
cicd run --file .pipelines/my-pipeline.yaml

# Run with specific Git branch
cicd run --name "My Pipeline" --branch main

# Run with specific Git branch and commit
cicd run --name "My Pipeline" --branch main --commit abc123

# Run with verbose output
cicd run --name "My Pipeline" -v

# Run with no colored output
cicd run --name "My Pipeline" --no-color
```

#### Run Command Options

- `--name <name>`: Name of the pipeline to run (looks in `.pipelines/` directory)
- `--file <path>`: Path to the pipeline YAML file
- `--branch <branch>`: Git branch to validate against (defaults to current branch)
- `--commit <commit>`: Git commit to validate against (defaults to current commit)
- `-v, --verbose`: Enable verbose output
- `--no-color`: Disable colored output

**Note**: Either `--name` or `--file` must be specified, but not both.

#### Git Validation

The `run` command includes comprehensive Git validation:

1. **Uncommitted Changes Check**: Ensures no uncommitted changes exist before execution
2. **Branch Validation**: Validates current branch matches `--branch` option (if specified)
3. **Commit Validation**: Validates current commit matches `--commit` option (if specified)

**Example Error Messages:**
```bash
# Uncommitted changes detected
Error: Uncommitted changes detected
The CI/CD system only works with committed code to ensure reproducibility.

Uncommitted changes detected:
  Modified files:
    src/main/java/MyClass.java
  Added files:
    new-file.txt

Please commit or stash your changes before running the pipeline.

# Branch mismatch
Error: Branch mismatch
  Expected: main
  Current:  feature-branch
  Please checkout the correct branch before running the pipeline

# Commit mismatch
Error: Commit mismatch
  Expected: abc123
  Current:  def456
  Please checkout the correct commit before running the pipeline
```

#### Run Command Example Output

**Successful Pipeline Execution:**
```bash
$ cicd run --name "CI/CD Pipeline Example"
Starting pipeline execution via Pipeline Service...
Sending pipeline to Pipeline Service for job ordering...
Execution ID: 3d1eeebe-fa5f-449e-9573-84d4eec5e2a0
Status: READY_FOR_DOCKER
Message: Jobs ordered and ready for Docker execution
Pipeline Service returned ordered jobs:
Total Jobs: 4

=== Ordered Jobs for Docker Execution ===
1. compile (stage: build)
2. package (stage: build)
3. unit-test (stage: test)
4. deploy-staging (stage: deploy)

✓ Pipeline job ordering completed successfully
Jobs are now ready for Docker execution
(Docker execution will be implemented in a future iteration)
```

#### Dryrun Example Output

**Successful Execution Plan:**
```yaml
execution_plan:
  stages:
    - "build"
    - "deploy"
  
  compile:
    - stage: "build"
    - image: "openjdk:21"
    - script:
      - "mvn clean compile"
    - needs: []
  
  test:
    - stage: "build"
    - image: "openjdk:21"
    - script:
      - "mvn test"
    - needs: ["compile"]
  
  package:
    - stage: "deploy"
    - image: "openjdk:21"
    - script:
      - "mvn package"
    - needs: ["test"]
```

**Validation Errors:**
```bash
.pipelines/invalid-pipeline.yaml:2:1: duplicate stage name `build`
.pipelines/invalid-pipeline.yaml:3:1: stage `empty-stage` is empty
.pipelines/invalid-pipeline.yaml:1:2: duplicate job name `compile`
.pipelines/invalid-pipeline.yaml:2:1: job `test` references non-existent job `nonexistent-job`
.pipelines/invalid-pipeline.yaml:1:1: cycle detected in `needs` requirements. job2 -> job1 -> job2
```


### Example Output

**Valid Configuration:**
```
✓ Pipeline configuration is valid
```

**Invalid Configuration:**
```
.pipelines/invalid-pipeline.yaml:2:1: duplicate stage name `build`
.pipelines/invalid-pipeline.yaml:3:1: stage `empty-stage` is empty
.pipelines/invalid-pipeline.yaml:1:2: duplicate job name `compile`
.pipelines/invalid-pipeline.yaml:2:1: job `test` references non-existent job `nonexistent-job`
.pipelines/invalid-pipeline.yaml:1:1: cycle detected in `needs` requirements. job2 -> job1 -> job2
```

## Validation Rules

### Stage Validation
1. **At least one stage**: The pipeline must contain at least one stage
2. **Unique stage names**: All stage names must be unique
3. **No empty stages**: Stages must contain at least one job

### Job Validation
1. **Unique job names**: All job names must be unique across all stages
2. **Valid dependencies**: All job dependencies (needs) must reference existing jobs
3. **No circular dependencies**: Job dependencies must not form cycles

## YAML Configuration Format

The validator supports YAML configuration files with the following structure:

```yaml
pipeline:
  name: "CI/CD Pipeline"
  description: "Example pipeline for Java project"

stages:
  - build
  - test
  - deploy

compile:
  - stage: build
  - image: "openjdk:21"
  - script:
    - mvn compile

package:
  - stage: build
  - image: "openjdk:21"
  - script:
    - mvn package
  - needs:
    - compile

unit-test:
  - stage: test
  - image: "openjdk:21"
  - script:
    - mvn test
  - needs:
    - package

deploy-staging:
  - stage: deploy
  - image: "openjdk:21"
  - script:
    - mvn deploy
  - needs:
    - unit-test
```

## Project Structure

```
cicd-system/
├── cicd-common/          # Shared utilities and data models
│   ├── src/main/java/
│   │   └── com/company/cicd/common/
│   │       ├── model/           # YAML data models
│   │       ├── validation/      # Validation error classes
│   │       └── yaml/           # YAML parsing utilities
│   └── pom.xml
├── cicd-cli/             # Command-line interface
│   ├── src/main/java/
│   │   └── com/company/cicd/cli/
│   │       ├── commands/        # CLI commands (verify, dryrun, run)
│   │       ├── validation/      # Pipeline validation logic
│   │       └── util/           # Utility classes (GitUtil, etc.)
│   └── pom.xml
├── cicd-job-executor-service/  # Job execution microservice
│   ├── src/main/java/
│   │   └── com/company/cicd/jobexecutor/
│   │       ├── controller/      # REST API controllers
│   │       ├── model/           # Data transfer objects
│   │       ├── service/         # Docker job execution logic
│   │       └── JobExecutorServiceApplication.java
│   ├── src/test/java/
│   │   └── com/company/cicd/jobexecutor/
│   │       ├── controller/      # Unit tests (mocked)
│   │       ├── model/           # Unit tests
│   │       └── integration/     # Docker integration tests
│   ├── docker-compose.yml       # Local development setup
│   ├── Dockerfile              # Container image
│   └── pom.xml
├── tests/                # Test files
│   ├── bats/             # Bats integration tests
│   │   ├── cli.bats      # CLI functionality tests
│   │   ├── verify.bats   # Verify command tests
│   │   ├── dryrun.bats   # Dryrun command tests
│   │   ├── run.bats      # Run command tests
│   │   ├── report.bats   # Report command tests
│   │   └── test_helper/  # Bats test helpers
│   ├── run-e2e-tests.sh  # E2E test runner
│   └── cleanup-test-data.sh # Test cleanup script
├── .pipelines/           # Example pipeline configurations
│   ├── valid-pipeline.yaml      # Complete valid pipeline example
│   ├── invalid-pipeline.yaml    # Comprehensive error examples
│   ├── type-mismatch.yaml       # Type mismatch errors
│   ├── cycle-dependency.yaml    # Circular dependency detection
│   ├── missing-reference.yaml   # Missing job references
│   └── duplicate-names.yaml     # Duplicate name validation
└── pom.xml              # Parent POM
```

## Example Files

The `.pipelines/` directory contains example YAML files that demonstrate different validation scenarios:

- `valid-pipeline.yaml` - Complete valid pipeline configuration showing proper structure
- `invalid-pipeline.yaml` - Comprehensive example with multiple types of validation errors
- `type-mismatch.yaml` - Demonstrates type mismatch errors (e.g., numeric job names)
- `cycle-dependency.yaml` - Shows circular dependency detection
- `missing-reference.yaml` - Examples of missing job references
- `duplicate-names.yaml` - Demonstrates duplicate name validation

You can test the validator with these examples:

**If installed globally:**
```bash
# Test with a valid pipeline (should pass)
cicd verify .pipelines/valid-pipeline.yaml

# Test with comprehensive error examples
cicd verify .pipelines/invalid-pipeline.yaml

# Test specific error types
cicd verify .pipelines/type-mismatch.yaml
cicd verify .pipelines/cycle-dependency.yaml
cicd verify .pipelines/missing-reference.yaml
cicd verify .pipelines/duplicate-names.yaml
```

**If using JAR directly:**
```bash
# Test with a valid pipeline (should pass)
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/valid-pipeline.yaml

# Test with comprehensive error examples
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/invalid-pipeline.yaml

# Test specific error types
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/type-mismatch.yaml
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/cycle-dependency.yaml
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/missing-reference.yaml
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar verify .pipelines/duplicate-names.yaml
```

## Running Services

### Architecture Overview

The CI/CD system consists of the following components:

```
Local Environment:
├── CLI Tool (local execution)
├── Pipeline Service (Spring Boot - port 8080)
├── Job Executor Service (Spring Boot - port 8082)
├── PostgreSQL Database (Docker - port 5433)
└── RabbitMQ Message Broker (Local installation - port 5672, 15672)
```

### Prerequisites Setup

**1. Check Environment**
```bash
# Check if all requirements are met
./check-environment.sh

# Quick check (skip build and port checks)
./check-environment.sh -q

# Check and try to fix common issues
./check-environment.sh -f
```

**2. Install RabbitMQ Locally**
```bash
# Quick setup using the provided script
./setup-rabbitmq-local.sh

# Or follow the detailed guide
# See RABBITMQ_SETUP.md for manual installation
```

**3. Start PostgreSQL Database**
```bash
# Start PostgreSQL using Docker
docker-compose up -d postgres
```

### Starting Services

**Option 1: Quick Start (Recommended)**
```bash
# Start all services with one command
./start-services-local.sh

# Check service status
./start-services-local.sh -c

# Stop all services
./start-services-local.sh -k
```

**Option 2: Manual Start**
```bash
# Terminal 1: Pipeline Service
cd cicd-pipeline-service
mvn spring-boot:run
# Runs on http://localhost:8080

# Terminal 2: Job Executor Service
cd cicd-job-executor-service
mvn spring-boot:run
# Runs on http://localhost:8082

# Terminal 3: Use CLI
./cicd run --name sample-pipeline --branch main
```

### Stopping Services

```bash
# Quick stop all services
./start-services-local.sh -k

# Or stop manually:
# Stop Spring Boot services (Ctrl+C in respective terminals)
# Or use pkill to stop by process name
pkill -f "cicd-pipeline-service"
pkill -f "cicd-job-executor-service"

# Stop RabbitMQ (if needed)
# On macOS:
brew services stop rabbitmq

# On Linux:
sudo systemctl stop rabbitmq-server

# Stop PostgreSQL
docker-compose down
```

### Why This Setup?

- **Pipeline Service**: Orchestrates pipeline execution and job ordering
- **Job Executor Service**: Executes individual jobs in Docker containers
- **Database**: Stores pipeline and job execution history
- **RabbitMQ**: Handles asynchronous message passing between services

## Development

### Code Quality

The project includes several code quality tools:

- **Checkstyle**: Code style enforcement
- **SpotBugs**: Static analysis for bug detection
- **JaCoCo**: Code coverage reporting
- **JUnit 5**: Unit testing framework

### Building

```bash
# Clean and compile
./mvnw clean compile

# Package (skip tests)
./mvnw package -DskipTests

# Full build with tests
./mvnw clean package
```

## Testing

The project includes comprehensive testing at multiple levels:

### Unit Tests (JUnit 5)
```bash
# Run all unit tests
./mvnw test

# Run tests for specific module
./mvnw test -pl cicd-cli -am
./mvnw test -pl cicd-common -am

# Run tests with coverage
./mvnw clean verify
```

### Integration Tests

#### BATS Tests (CLI Integration)
```bash
# Install Bats (if not already installed)
# macOS: brew install bats-core
# Ubuntu: apt-get install bats

# Run all Bats tests
./run-bats-tests.sh

# Run specific Bats test files
bats tests/bats/cli.bats
bats tests/bats/verify.bats
bats tests/bats/dryrun.bats
bats tests/bats/run.bats
bats tests/bats/report.bats
```

#### End-to-End (E2E) Tests
```bash
# Run comprehensive E2E tests
./tests/run-e2e-tests.sh

# Clean up test environment
./tests/cleanup-test-data.sh
```

The E2E tests include:
- Complete system flow testing (CLI → Pipeline Service → RabbitMQ → Job Executor → PostgreSQL)
- Service integration tests
- Database persistence verification
- RabbitMQ message flow testing
- Error handling and recovery testing
- Multiple pipeline execution testing

#### Docker Integration Tests (Job Executor Service)

For detailed Docker integration testing instructions, see:
- [Job Executor Service Docker Integration Tests](cicd-job-executor-service/DOCKER_INTEGRATION_TESTS.md)

Quick start:
```bash
# Prerequisites: Docker must be running
# Pull required image first
docker pull ubuntu:20.04

# Run Docker integration tests
cd cicd-job-executor-service
./run-integration-tests.sh

# Or run with Maven
mvn verify -P integration-tests
```

### Port Management

#### Release All Ports
To release all CI/CD system ports and stop all services:

```bash
# Quick port release
./release-ports.sh

# Manual port release
docker stop $(docker ps -q) 2>/dev/null
brew services stop rabbitmq
pkill -f "PipelineServiceApplication"
pkill -f "JobExecutorServiceApplication"
```

#### Check Port Status
```bash
# Check if CI/CD ports are free
lsof -i :8080  # Pipeline Service
lsof -i :8082  # Job Executor Service
lsof -i :5433  # PostgreSQL
lsof -i :5672  # RabbitMQ

# Check all listening ports
lsof -i -P -n | grep LISTEN
```

### Test Coverage
- **Target**: 70% line coverage
- **Tools**: JaCoCo Maven plugin
- **Reports**: Generated in `target/site/jacoco/`
- **Note**: `com.company.cicd.cli` branch coverage is below 70% due to production-only code paths (e.g., `System.exit()` in `main()` method and unreachable `return false` branch in `isTestEnvironment()` method). This is acceptable per testing best practices.

## Technology Stack

- **Java 21**: Programming language
- **Maven**: Build tool and dependency management
- **Picocli**: CLI framework
- **Jackson**: YAML/JSON processing
- **JGraphT**: Graph algorithms for cycle detection
- **JUnit 5**: Testing framework
- **AssertJ**: Fluent assertions
- **Mockito**: Mocking framework

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests for new functionality
5. Ensure all tests pass
6. Submit a pull request

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Support

For issues and questions, please create an issue in the repository or contact the development team.
