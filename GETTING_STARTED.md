# Getting Started with CI/CD System

This guide helps you run your first pipeline. Choose one of two options:

## 🚀 Quick Start: Using Docker Hub Images (Recommended)

**Fastest way to get started - no build required!**

### Prerequisites
- ✅ Docker and Docker Compose installed
- ✅ PostgreSQL and RabbitMQ running locally (see [INSTALLATION.md](INSTALLATION.md))

### Steps

1. **Start services using pre-built Docker images:**
   ```bash
   # Use official images from Docker Hub
   # Default uses linmengl28's images - no need to set DOCKERHUB_USERNAME
   docker compose -f docker-compose.dockerhub.yml up -d
   ```

2. **Wait for services to be ready (about 30 seconds):**
   ```bash
   # Check service status
   docker compose -f docker-compose.dockerhub.yml ps
   
   # Check logs if needed
   docker compose -f docker-compose.dockerhub.yml logs -f
   ```

3. **Install CLI (if not already installed):**
   
   **Option A: Install from GitHub Releases (Recommended - No Build Required)**
   ```bash
   # Download and install pre-built CLI
   ./scripts/install-cli-from-release.sh
   
   # Or specify version
   ./scripts/install-cli-from-release.sh v1.0.0
   ```
   
   **Option B: Build from Source (Requires Maven)**
   ```bash
   # macOS
   ./install-macos.sh
   
   # Linux
   sudo ./install.sh
   ```

4. **Run your first pipeline:**
   ```bash
   cd /path/to/your/project
   cicd run --name "My Pipeline"
   ```

**That's it!** The services are now running using pre-built Docker images. No need to build the project or install Maven - everything uses pre-built artifacts!

**To stop services:**
```bash
docker compose -f docker-compose.dockerhub.yml down
```

---

## 🛠️ Alternative: Local Development Setup

If you want to build from source or develop the system:

### Prerequisites

Before starting, make sure you have:
- ✅ Installed all dependencies (see [INSTALLATION.md](INSTALLATION.md))
- ✅ Built all JAR packages

### Build the Project

```bash
# Build all modules
./mvnw clean install -DskipTests

# Or build specific modules
./mvnw clean package -pl cicd-pipeline-service
./mvnw clean package -pl cicd-job-executor-service
./mvnw clean package -pl cicd-cli
```

### Install CLI

**macOS**:
```bash
# Use macOS-specific installer (no sudo required)
./install-macos.sh

# If PATH not updated, reload shell
source ~/.zshrc

# Verify installation
cicd --version
```

**Linux/Ubuntu**:
```bash
# Use Linux installer (requires sudo)
sudo ./install.sh

# Verify installation
cicd --version
```

**Windows** (WSL/Git Bash):
```bash
# Run Linux installer in WSL
sudo ./install.sh

# Or use Git Bash (may require additional setup)
bash install.sh

# Verify installation
cicd --version
```

**What the scripts do**:
- Build the project with `./mvnw clean package`
- Create a global `cicd` command
- Link the project directory for JAR file access

**Note**: If installation fails, you can run the CLI directly:
```bash
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar --help
```

## Quick Start (4 Terminals)

### Terminal 1: Start PostgreSQL & RabbitMQ

If not already running:
```bash
# macOS
brew services start postgresql
brew services start rabbitmq

# Linux
sudo systemctl start postgresql
sudo systemctl start rabbitmq-server
```

### Terminal 2: Start Pipeline Service

```bash
# Set environment variables (required)
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cicd_db
export SPRING_DATASOURCE_USERNAME=cicd_user
export SPRING_DATASOURCE_PASSWORD=cicd_password
export SPRING_RABBITMQ_HOST=localhost
export SPRING_RABBITMQ_PORT=5672
export SPRING_RABBITMQ_USERNAME=admin
export SPRING_RABBITMQ_PASSWORD=admin

# Start the service
cd cicd-pipeline-service
java -jar target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```

**Wait for**: `Started PipelineServiceApplication in X.XXX seconds`

### Terminal 3: Start Job Executor Service

**Option A: Using Docker Compose (Quick Start)**
```bash
# Start services using Docker Hub images
docker compose -f docker-compose.dockerhub.yml up -d job-executor-service
```

**Option B: Using Kubernetes (Recommended)**
```bash
# Deploy to Kubernetes (includes both services)
make k8s-up-dockerhub
```

**Wait for**: Services to be ready (check with `docker compose ps` or `kubectl -n cicd get pods`)

### Terminal 4: Run Your Pipeline

```bash
# Navigate to your project directory (must be a git repository)
cd /path/to/your/project

# Run a pipeline (quotes needed for names with spaces)
cicd run --name "My Pipeline"

# Or without quotes if no spaces
# cicd run --name MyPipeline
```

## Your First Pipeline Example

### 1. Create a Pipeline File

**Note**: This example creates a Python-based pipeline. Make sure you have a Git repository first.

```bash
# Navigate to your git repository (or create one)
cd ~/my-project
git init

# Create pipeline file using Python
mkdir -p .pipelines
python3 << 'EOF'
pipeline_content = """pipeline:
  name: "My First Pipeline"
  description: "A simple test pipeline"

stages:
  - build
  - test

compile:
  - stage: build
  - image: "python:3.11"
  - script:
    - echo "Compiling..."
    - echo "Build complete"
    - python --version

test:
  - stage: test
  - image: "python:3.11"
  - script:
    - echo "Running tests..."
    - echo "All tests passed"
    - python -c "print('Tests OK')"
  - needs:
    - compile
"""

with open('.pipelines/my-pipeline.yaml', 'w') as f:
    f.write(pipeline_content)

print("✓ Created .pipelines/my-pipeline.yaml")
EOF
```

### 2. Commit and Run

```bash
# Commit the pipeline
git add .pipelines/my-pipeline.yaml
git commit -m "Add pipeline"

# Run it
cicd run --name "My First Pipeline"
```

## Basic Commands

### Validate a Pipeline
```bash
cicd verify .pipelines/my-pipeline.yaml
```

### Preview Execution Plan
```bash
cicd dryrun .pipelines/my-pipeline.yaml
```

### Run a Pipeline
```bash
# By pipeline name (quotes needed if name has spaces)
cicd run --name "My Pipeline"
# Or without quotes: cicd run --name MyPipeline

# By file path
cicd run --file .pipelines/my-pipeline.yaml

# With specific branch/commit
cicd run --name "My Pipeline" --branch main --commit abc123
```

### Generate Reports
```bash
# All runs for a pipeline
cicd report --pipeline "My Pipeline"

# Specific run
cicd report --pipeline "My Pipeline" --run 1

# Specific stage
cicd report --pipeline "My Pipeline" --run 1 --stage "build"
```

**Note**: Quotes around pipeline names are required when the name contains spaces. For single-word names, quotes are optional.

## Common Tasks

### Run Tests After Code Changes
```bash
git add .
git commit -m "Update tests"
cicd run --name "Test Pipeline"
```

### Deploy After Tests Pass
```bash
cicd run --name "Deploy Pipeline" --branch main
```

### Check Pipeline Status
```bash
cicd report --pipeline "My Pipeline" --run 1
```

## Expected Output

When running a pipeline successfully:
```
✓ Git state validation passed
✓ Pipeline Service is healthy
✓ Jobs ordered and ready for execution

Execution ID: abc123...
Status: EXECUTING
Progress: 1/2 jobs completed, 0 failed
Progress: 2/2 jobs completed, 0 failed

Status: SUCCESS
Pipeline execution completed successfully
Completed 2/2 jobs
```

## Troubleshooting

### Service Won't Start
```bash
# Check if PostgreSQL is running
sudo systemctl status postgresql  # Linux
brew services list | grep postgresql  # macOS

# Check if RabbitMQ is running
sudo systemctl status rabbitmq-server  # Linux
brew services list | grep rabbitmq  # macOS
```

### Port Already in Use
```bash
# Find process using port 8080
lsof -i :8080
kill -9 <PID>

# Find process using port 8082
lsof -i :8082
kill -9 <PID>
```

### Uncommitted Changes Error
```bash
# Commit your changes
git add .
git commit -m "Your commit message"

# Or stash them
git stash
```

## Next Steps

1. **Explore More Commands**: See [README.md](README.md) for complete CLI reference
2. **Run Tests**: See [TESTING.md](TESTING.md) for testing workflows
3. **Troubleshoot Issues**: See [TROUBLESHOOTING.md](TROUBLESHOOTING.md) for common problems
4. **Advanced Usage**: See [ADVANCED.md](ADVANCED.md) for VM-specific setup

## Deployment Options

This guide covers local development with Docker Compose. For Kubernetes (Minikube) deployment, see:
- **[deploy/minikube/README.md](deploy/minikube/README.md)** - Complete Minikube deployment guide with DinD sidecar, local PostgreSQL/RabbitMQ configuration, and verification steps
- **[deploy/minikube/Test-Guide.md](deploy/minikube/Test-Guide.md)** - Step-by-step testing guide for Minikube deployment with MINIO log storage

## Related Guides

- [INSTALLATION.md](INSTALLATION.md) - Install dependencies
- [TESTING.md](TESTING.md) - Run tests on the system
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Solve common issues
- [DATABASE_QUERIES.md](DATABASE_QUERIES.md) - SQL queries for analyzing pipeline data
