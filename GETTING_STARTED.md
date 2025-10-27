# Getting Started with CI/CD System

This guide helps you run your first pipeline in 4 easy steps.

## Prerequisites

Before starting, make sure you have:
- ✅ Installed all dependencies (see [INSTALLATION.md](INSTALLATION.md))
- ✅ Built the project: `./mvnw clean package`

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
# Set environment variables
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cicd_db
export SPRING_DATASOURCE_USERNAME=cicd_user
export SPRING_DATASOURCE_PASSWORD=cicd_password
export SPRING_RABBITMQ_HOST=localhost
export SPRING_RABBITMQ_PORT=5672
export SPRING_RABBITMQ_USERNAME=admin
export SPRING_RABBITMQ_PASSWORD=admin

# Start the service
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```

**Wait for**: `Started PipelineServiceApplication in X.XXX seconds`

### Terminal 3: Start Job Executor Service

```bash
# Create .env file (first time only)
cp env.example .env

# Edit .env if needed, then start
docker-compose up job-executor-service
```

**Wait for**: `Started JobExecutorServiceApplication in X.XXX seconds`

### Terminal 4: Run Your Pipeline

```bash
# Navigate to your project directory
cd /path/to/your/project

# Run a pipeline
cicd run --name "My Pipeline"
```

## Your First Pipeline Example

### 1. Create a Pipeline File

```bash
mkdir -p .pipelines
cat > .pipelines/my-pipeline.yaml << 'EOF'
pipeline:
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

test:
  - stage: test
  - image: "python:3.11"
  - script:
    - echo "Running tests..."
    - echo "All tests passed"
  - needs:
    - compile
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
# By pipeline name
cicd run --name "My Pipeline"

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

## Related Guides

- [INSTALLATION.md](INSTALLATION.md) - Install dependencies
- [CONFIGURATION.md](CONFIGURATION.md) - Configure environment variables
- [TESTING.md](TESTING.md) - Run tests on the system
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Solve common issues
