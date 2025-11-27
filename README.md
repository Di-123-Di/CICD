# CI/CD Pipeline System

A comprehensive Java-based CI/CD pipeline system with CLI validation, microservice architecture, and Docker-based job execution.

## 📖 Getting Started

**New to this project?** Start here:

- **Installation**: See [INSTALLATION.md](INSTALLATION.md) for step-by-step setup instructions (PostgreSQL, RabbitMQ, Docker)
- **Quick Start**: See [GETTING_STARTED.md](GETTING_STARTED.md) to run your first pipeline
- **Troubleshooting**: See [TROUBLESHOOTING.md](TROUBLESHOOTING.md) if you encounter issues

## 🚀 Quick Start

### Prerequisites
- Java 21+
- Maven 3.9+
- Docker (for job execution)
- PostgreSQL 15+
- RabbitMQ 3.12+
- MINIO (for log storage, optional - defaults to localhost:9000)

### Installation
```bash
# Install dependencies and CLI
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Install all dependencies (see INSTALLATION.md for details)
./install-macos.sh  # macOS
# or follow INSTALLATION.md for your OS
```

### Basic Usage

**Important**: Always run the `cicd` command from the project root directory where your pipeline files are located.

```bash
# Navigate to your project directory first
cd /path/to/your/project

# Validate a pipeline
cicd verify .pipelines/pipeline.yaml

# Preview execution plan
cicd dryrun .pipelines/pipeline.yaml

# Run a pipeline
cicd run --name "My Pipeline"

# Generate reports
cicd report --pipeline "My Pipeline"
```

## 📋 Features

### CLI Tool
- **Pipeline Validation**: Comprehensive YAML validation with detailed error reporting
- **Execution Planning**: Generate execution plans with dependency resolution
- **Git Integration**: Validate Git state before execution
- **Dryrun Mode**: Preview pipeline execution without running jobs
- **Report Generation**: Generate detailed reports on pipeline executions at various levels

### Microservices
- **Pipeline Service**: Job ordering and orchestration
- **Job Executor Service**: Docker-based job execution
- **REST APIs**: HTTP-based communication between services

### Advanced Features
- **Dependency Resolution**: Topological sorting of job dependencies
- **Circular Dependency Detection**: Prevents infinite loops
- **Real-time Status Tracking**: Live updates during execution
- **Error Handling**: Comprehensive error reporting and recovery
- **Log Storage**: Persistent log storage in MINIO object storage for both successful and failed jobs
- **Log Access**: Multiple ways to access logs - via CLI reports, REST API, or MINIO console

## 🏗️ Architecture

**Components**:
- **CLI**: Command-line interface for validation, execution, and reporting
- **Pipeline Service**: Orchestrates job execution and manages workflow state (port 8080)
- **Job Executor Service**: Executes individual jobs in Docker containers (port 8082)
- **RabbitMQ**: Message broker for asynchronous communication between services (port 5672)
- **PostgreSQL**: Database for persisting pipeline executions, job status, and reports (port 5432)
- **MINIO**: Object storage for persistent job execution logs (ports 9000, 9001)

## 📖 Usage Guide

**⚠️ Working Directory Requirement**: The `cicd` command must be run from the project root directory where your pipeline files and source code are located. This is required for:
- Git validation (checking uncommitted changes, branch, commit)
- Pipeline file resolution (`.pipelines/` directory)
- Working directory context for job execution

### 1. Pipeline Validation

```bash
# Validate pipeline configuration
cicd verify .pipelines/pipeline.yaml

# Verbose output with detailed errors
cicd verify .pipelines/pipeline.yaml -v

# Disable colored output
cicd verify .pipelines/pipeline.yaml --no-color
```

### 2. Execution Planning (Dryrun)

```bash
# Generate execution plan
cicd dryrun .pipelines/pipeline.yaml

# Preview with verbose output
cicd dryrun .pipelines/pipeline.yaml -v
```

### 3. Pipeline Execution

```bash
# Make sure you're in the project root directory
cd /path/to/your/project

# Run by pipeline name
cicd run --name "My Pipeline"

# Run by file path
cicd run --file .pipelines/my-pipeline.yaml

# Run with specific Git branch/commit
cicd run --name "My Pipeline" --branch main --commit abc123

```

**Example workflow:**
```bash
# 1. Navigate to your project
cd /Users/john/my-java-project

# 2. Check Git status (optional)
git status

# 3. Run the pipeline
cicd run --name "Java Build Pipeline"

```

### 4. Report Generation

The `report` command generates detailed reports on pipeline executions at various levels of granularity:

```bash
# Report on all runs of a pipeline
cicd report --pipeline "My Pipeline"

# Report on a specific run
cicd report --pipeline "My Pipeline" --run 1

# Report on a specific stage of a run
cicd report --pipeline "My Pipeline" --run 1 --stage "build"

# Report on a specific job of a stage
cicd report --pipeline "My Pipeline" --run 1 --stage "build" --job "compile"

# Disable colored output
cicd report --pipeline "My Pipeline" --no-color

# Enable verbose output
cicd report --pipeline "My Pipeline" -v
```

**Report Levels:**
- **Pipeline Level**: Overview of all runs for a pipeline
- **Run Level**: Details of a specific pipeline execution
- **Stage Level**: Information about a specific stage within a run
- **Job Level**: Detailed information about a specific job execution

**Report Features:**
- **Colorized Output**: Syntax-highlighted YAML reports with status colors
- **Status Indicators**: Visual status indicators (SUCCESS, FAILED, RUNNING, PENDING, SKIPPED)
- **Git Information**: Branch, commit hash, and repository details
- **Timing Information**: Start and end times for executions
- **Dependency Tracking**: Job dependency relationships and execution order
- **Log Links**: Direct access to job execution logs via MINIO URLs

### 5. Accessing Job Logs

The system provides multiple ways to access job execution logs:

**Via CLI Report:**
```bash
# Reports automatically include log links for each job
cicd report --pipeline "My Pipeline" --run 1
# Output includes: logs: http://localhost:9000/cicd-logs/logs/...
```

**Via REST API:**
```bash
# Get log links for a specific job
curl http://localhost:8080/api/pipelines/My-Pipeline/runs/1/stages/build/jobs/compile/logs
# Returns: {"stdout_url": "...", "stderr_url": "..."}
```

**Via MINIO Console:**
- Open http://localhost:9001 in your browser
- Navigate to the `cicd-logs` bucket
- Browse to `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`

**Log Storage:**
- Logs are stored in MINIO object storage, persisting even after job containers are terminated
- Both stdout and stderr are captured for all jobs (successful and failed)
- Logs are accessible via direct URLs for easy debugging

### 6. Git Validation

The `run` command includes comprehensive Git validation:

- **Uncommitted Changes**: Ensures no uncommitted changes exist
- **Branch Validation**: Validates current branch matches `--branch` option
- **Commit Validation**: Validates current commit matches `--commit` option

## 🔧 Configuration

### Pipeline YAML Format

```yaml
pipeline:
  name: "My Pipeline"
  description: "Example pipeline"

stages:
  - build
  - test
  - deploy

# Job definitions
compile:
  - stage: build
  - image: "openjdk:21"
  - script:
    - mvn compile

test:
  - stage: test
  - image: "openjdk:21"
  - script:
    - mvn test
  - needs:
    - compile

deploy:
  - stage: deploy
  - image: "openjdk:21"
  - script:
    - mvn deploy
  - needs:
    - test
```

### Validation Rules

**Stages:**
- At least one stage required
- Unique stage names
- No empty stages

**Jobs:**
- Unique job names across all stages
- Valid dependency references
- No circular dependencies

## 🐳 Running Services

### Option 1: Using Docker Hub Images (Recommended - No Build Required)

The easiest way to get started is using pre-built Docker images from Docker Hub:

```bash
# 1. Ensure PostgreSQL and RabbitMQ are running locally (see INSTALLATION.md)

# 2. Start services using Docker Hub images
# Default uses linmengl28's images. No need to set DOCKERHUB_USERNAME unless using different images.
# export DOCKERHUB_USERNAME=your-username  # Only if using different images
docker compose -f docker-compose.dockerhub.yml up -d

# 3. Wait for services to be ready (about 30 seconds)
docker compose -f docker-compose.dockerhub.yml ps

# 4. Run your pipeline
cicd run --name "My Pipeline"
```

**Benefits:**
- ✅ No need to build the project
- ✅ No need to install Java/Maven
- ✅ Fastest way to get started
- ✅ Always uses the latest stable images

### Option 2: Local Development (Build from Source)

For detailed service startup instructions, see [GETTING_STARTED.md](GETTING_STARTED.md#quick-start-4-terminals).

Quick Start:
```bash
# Terminal 1: Start Pipeline Service
cd cicd-pipeline-service && java -jar target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar

# Terminal 2: Start Job Executor Service  
cd .. && docker compose -f docker-compose.dockerhub.yml up job-executor-service

# Terminal 3: Run your pipeline
cicd run --name "My Pipeline"
```

### Service Architecture

- **Pipeline Service**: Orchestrates job execution (port 8080)
- **Job Executor Service**: Executes jobs in Docker containers (port 8082)
- **CLI**: Validates, triggers pipeline execution, and generates reports

## 🧪 Testing

For detailed testing instructions:
- **Quick Start**: See [GETTING_STARTED.md](GETTING_STARTED.md) for running your first pipeline
- **Ubuntu/Linux Setup**: See [INSTALLATION.md](INSTALLATION.md#ubuntu-debian-vm-or-native) for detailed installation steps
- **VM Troubleshooting**: See [ADVANCED.md](ADVANCED.md) for VM-specific issues

Quick Commands:
```bash
# Unit tests
./mvnw test

# Integration tests (requires services running)
./run-bats-tests.sh
```

## 🛠️ Development

### Building
```bash
# Clean and compile
./mvnw clean compile

# Package (skip tests)
./mvnw package -DskipTests

# Full build with tests
./mvnw clean package
```

### Code Quality
- **Checkstyle**: Code style enforcement
- **SpotBugs**: Static analysis for bug detection
- **JaCoCo**: Code coverage reporting
- **JUnit 5**: Unit testing framework

## 📁 Project Structure

```
tb-cicd/
├── cicd-cli/                    # CLI tool
│   ├── src/main/java/
│   │   └── com/company/cicd/cli/
│   │       ├── commands/        # CLI commands (verify, dryrun, run, report)
│   │       ├── service/         # Service layer (ReportService, PipelineServiceClient)
│   │       ├── validation/      # Pipeline validation
│   │       └── util/           # Utilities (Git, etc.)
│   └── pom.xml
├── cicd-common/                 # Shared utilities
│   ├── src/main/java/
│   │   └── com/company/cicd/common/
│   │       ├── model/           # Data models
│   │       ├── validation/      # Validation errors
│   │       └── yaml/           # YAML parsing
│   └── pom.xml
├── cicd-pipeline-service/       # Pipeline orchestration
│   ├── src/main/java/
│   │   └── com/company/cicd/pipeline/
│   │       ├── controller/      # REST controllers
│   │       ├── service/         # Business logic
│   │       └── client/          # HTTP clients
│   └── pom.xml
├── cicd-job-executor-service/   # Job execution
│   ├── src/main/java/
│   │   └── com/company/cicd/jobexecutor/
│   │       ├── controller/      # REST controllers
│   │       ├── service/         # Docker execution
│   │       └── model/           # DTOs
│   ├── docker-compose.dockerhub.yml  # Docker Compose setup (optional)
│   ├── Dockerfile              # Container image
│   └── pom.xml
├── .pipelines/                 # Example configurations
│   ├── pipeline.yaml           # Main example
│   ├── valid-pipeline.yaml     # Valid examples
│   └── invalid-pipeline.yaml   # Error examples
├── tests/                      # Test files
│   └── bats/                   # BATS integration tests
└── pom.xml                     # Parent POM
```

## 📚 Examples

### Valid Pipeline
```yaml
pipeline:
  name: "Java Build Pipeline"
  description: "Build, test, and deploy Java application"

stages:
  - build
  - test
  - deploy

compile:
  - stage: build
  - image: "openjdk:21"
  - script:
    - mvn clean compile

test:
  - stage: test
  - image: "openjdk:21"
  - script:
    - mvn test
  - needs:
    - compile

package:
  - stage: build
  - image: "openjdk:21"
  - script:
    - mvn package
  - needs:
    - compile

deploy:
  - stage: deploy
  - image: "openjdk:21"
  - script:
    - mvn deploy
  - needs:
    - test
    - package
```

### Example Output

**Successful Validation:**
```bash
$ cicd verify .pipelines/pipeline.yaml
✓ Pipeline configuration is valid
```

**Validation Errors:**
```bash
$ cicd verify .pipelines/invalid-pipeline.yaml
.pipelines/invalid-pipeline.yaml:2:1: duplicate stage name `build`
.pipelines/invalid-pipeline.yaml:3:1: stage `empty-stage` is empty
.pipelines/invalid-pipeline.yaml:1:2: duplicate job name `compile`
.pipelines/invalid-pipeline.yaml:2:1: job `test` references non-existent job `nonexistent-job`
.pipelines/invalid-pipeline.yaml:1:1: cycle detected in `needs` requirements. job2 -> job1 -> job2
```

**Report Output:**
```bash
$ cicd report --pipeline "Java Build Pipeline" --run 1
pipeline:
  name: Java Build Pipeline
  run-no: 1
  status: SUCCESS
  git-repo: https://github.com/example/my-project
  git-branch: main
  git-hash: abc123def456
  start: 2024-01-15T10:30:00Z
  end: 2024-01-15T10:35:00Z

stages:
  - name: build
    status: SUCCESS
    jobs:
      - name: compile
        status: SUCCESS
        start: 2024-01-15T10:30:00Z
        end: 2024-01-15T10:32:00Z
      - name: package
        status: SUCCESS
        start: 2024-01-15T10:32:00Z
        end: 2024-01-15T10:33:00Z
  - name: test
    status: SUCCESS
    jobs:
      - name: unit-tests
        status: SUCCESS
        start: 2024-01-15T10:33:00Z
        end: 2024-01-15T10:34:00Z
```

## 🔧 Technology Stack

- **Java 21**: Programming language
- **Maven**: Build tool and dependency management
- **Spring Boot**: Microservice framework
- **Docker**: Containerization
- **Picocli**: CLI framework
- **Jackson**: YAML/JSON processing
- **JGraphT**: Graph algorithms for cycle detection
- **JUnit 5**: Testing framework
- **AssertJ**: Fluent assertions
- **Mockito**: Mocking framework

## 📚 Documentation

**Quick Start**:
- **[GETTING_STARTED.md](GETTING_STARTED.md)** - Run your first pipeline
- **[DOCKERHUB.md](DOCKERHUB.md)** - Use pre-built Docker images (fastest setup)

**Setup**:
- **[INSTALLATION.md](INSTALLATION.md)** - Install dependencies (PostgreSQL, RabbitMQ, Docker)
- **[GETTING_STARTED.md](GETTING_STARTED.md)** - Configure and run your first pipeline

**For Developers**:
- **[DOCKERHUB_DEVELOPER_GUIDE.md](DOCKERHUB_DEVELOPER_GUIDE.md)** - Build and push images to your own Docker Hub

**Development**:
- **[TESTING.md](TESTING.md)** - Run tests on the system
- **[TROUBLESHOOTING.md](TROUBLESHOOTING.md)** - Solve common issues  
- **[ADVANCED.md](ADVANCED.md)** - VM-specific troubleshooting and advanced setup

**Minikube Deployment**:
- **[deploy/minikube/README.md](deploy/minikube/README.md)** - Complete Minikube deployment guide
- **[deploy/minikube/Test-Guide.md](deploy/minikube/Test-Guide.md)** - Step-by-step testing guide for Minikube deployment

**Note for Ubuntu VMs**: See [INSTALLATION.md](INSTALLATION.md#ubuntu-debian-vm-or-native) for detailed Ubuntu installation steps.

**Reference**:
- **[DATABASE_QUERIES.md](DATABASE_QUERIES.md)** - SQL queries and database details
- **[TROUBLESHOOTING.md](TROUBLESHOOTING.md)** - Database and RabbitMQ issues

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 🆘 Support

For issues and questions, please create an issue in the repository or contact the development team.