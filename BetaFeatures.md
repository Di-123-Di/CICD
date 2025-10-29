# Beta Features

This document provides detailed testing instructions for the 4 main CLI commands of the CI/CD Pipeline System.

## Prerequisites for Testing

Before testing any commands, ensure you have:
- Java 21+ installed
- Maven 3.9+ installed
- Docker running
- PostgreSQL 15+ running
- RabbitMQ 3.12+ running
- Services started (Pipeline Service on port 8080, Job Executor Service on port 8082)

## 1. `verify` Command - Pipeline YAML Validation

### Purpose
Validates YAML pipeline configuration files for syntax, structure, and logical errors.

### Basic Usage
```bash
# Navigate to your project directory
cd /path/to/your/project

# Validate a pipeline file
cicd verify .pipelines/pipeline.yaml
```

### Testing Scenarios

#### Valid Pipeline Testing
```bash
# Test with a valid pipeline
cicd verify .pipelines/valid-pipeline.yaml
# Expected: ✓ Pipeline configuration is valid
```

#### Invalid Pipeline Testing
```bash
# Test with invalid pipeline (duplicate stage names)
cicd verify .pipelines/invalid-pipeline.yaml
# Expected: Error messages showing specific validation failures
```

#### Verbose Output Testing
```bash
# Test with verbose output
cicd verify .pipelines/pipeline.yaml -v
# Expected: Detailed validation information
```

#### No Color Output Testing
```bash
# Test without colored output
cicd verify .pipelines/pipeline.yaml --no-color
# Expected: Plain text output without ANSI color codes
```

### Error Testing Examples
```bash
# Test circular dependency detection
cicd verify .pipelines/circular-dependency.yaml
# Expected: "cycle detected in `needs` requirements"

# Test missing job references
cicd verify .pipelines/missing-job.yaml
# Expected: "job references non-existent job"

# Test empty stage validation
cicd verify .pipelines/empty-stage.yaml
# Expected: "stage is empty"
```

## 2. `dryrun` Command - Execution Plan Generation

### Purpose
Generates execution plans showing how a pipeline would be executed without actually running it.

### Basic Usage
```bash
# Generate execution plan
cicd dryrun .pipelines/pipeline.yaml
```

### Testing Scenarios

#### Simple Pipeline Testing
```bash
# Test with simple linear pipeline
cicd dryrun .pipelines/simple-pipeline.yaml
# Expected: YAML output showing execution order
```

#### Complex Dependency Testing
```bash
# Test with complex job dependencies
cicd dryrun .pipelines/complex-dependencies.yaml
# Expected: Topological sorted execution plan
```

#### Verbose Dryrun Testing
```bash
# Test with verbose output
cicd dryrun .pipelines/pipeline.yaml -v
# Expected: Detailed execution plan with additional information
```

#### Validation Integration Testing
```bash
# Test dryrun with invalid pipeline
cicd dryrun .pipelines/invalid-pipeline.yaml
# Expected: Validation errors before execution plan generation
```

### Expected Output Format
```yaml
execution-plan:
  stages:
    - name: build
      jobs:
        - name: compile
          dependencies: []
        - name: package
          dependencies: [compile]
    - name: test
      jobs:
        - name: unit-tests
          dependencies: [compile]
```

## 3. `run` Command - Pipeline Execution

### Purpose
Executes pipelines locally with comprehensive Git validation and real-time status tracking.

### Basic Usage
```bash
# Navigate to project directory (REQUIRED)
cd /path/to/your/project

# Run pipeline by name
cicd run --name "My Pipeline"

# Run pipeline by file
cicd run --file .pipelines/pipeline.yaml
```

### Testing Scenarios

#### Git Validation Testing
```bash
# Test with uncommitted changes
git add .
cicd run --name "Test Pipeline"
# Expected: Error - "Uncommitted changes detected"

# Test with wrong branch
git checkout feature-branch
cicd run --name "Test Pipeline" --branch main
# Expected: Error - "Current branch does not match specified branch"

# Test with wrong commit
cicd run --name "Test Pipeline" --commit wrong-hash
# Expected: Error - "Current commit does not match specified commit"
```

#### Successful Execution Testing
```bash
# Ensure clean Git state
git status  # Should show clean working tree

# Run pipeline successfully
cicd run --name "Java Build Pipeline"
# Expected: Real-time status updates, successful completion
```

#### Verbose Execution Testing
```bash
# Run with verbose output
cicd run --name "Test Pipeline" -v
# Expected: Detailed execution logs and status information
```

#### Branch and Commit Testing
```bash
# Run with specific branch and commit
cicd run --name "Test Pipeline" --branch main --commit abc123def456
# Expected: Git validation against specified values
```

#### Timeout Testing
```bash
# Run long-running pipeline to test timeout
cicd run --name "Long Running Pipeline"
# Expected: Timeout after 10 minutes with appropriate error message
```

### Real-time Status Testing
During execution, you should see:
```
Pipeline: Java Build Pipeline
Status: RUNNING
Stage: build
Job: compile - RUNNING
Job: package - PENDING
```

## 4. `report` Command - Multi-level Reporting

### Purpose
Generates detailed reports on pipeline executions at various levels of granularity.

### Basic Usage
```bash
# Report on all runs of a pipeline
cicd report --pipeline "My Pipeline"

# Report on specific run
cicd report --pipeline "My Pipeline" --run 1

# Report on specific stage
cicd report --pipeline "My Pipeline" --run 1 --stage "build"

# Report on specific job
cicd report --pipeline "My Pipeline" --run 1 --stage "build" --job "compile"
```

### Testing Scenarios

#### Pipeline Level Reporting
```bash
# Test pipeline overview
cicd report --pipeline "Java Build Pipeline"
# Expected: Summary of all runs with status, timing, Git info
```

#### Run Level Reporting
```bash
# Test specific run details
cicd report --pipeline "Java Build Pipeline" --run 1
# Expected: Detailed run information including all stages and jobs
```

#### Stage Level Reporting
```bash
# Test stage-specific reporting
cicd report --pipeline "Java Build Pipeline" --run 1 --stage "build"
# Expected: Information about build stage and its jobs
```

#### Job Level Reporting
```bash
# Test job-specific reporting
cicd report --pipeline "Java Build Pipeline" --run 1 --stage "build" --job "compile"
# Expected: Detailed job execution information
```

#### Verbose Reporting Testing
```bash
# Test with verbose output
cicd report --pipeline "Java Build Pipeline" -v
# Expected: Additional detailed information in reports
```

#### No Color Reporting Testing
```bash
# Test without colored output
cicd report --pipeline "Java Build Pipeline" --no-color
# Expected: Plain text output without ANSI color codes
```

### Expected Report Format
```yaml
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
```

## Complete Testing Workflow

### End-to-End Testing Sequence
```bash
# 1. Navigate to project directory
cd /path/to/your/project

# 2. Validate pipeline configuration
cicd verify .pipelines/pipeline.yaml

# 3. Generate execution plan
cicd dryrun .pipelines/pipeline.yaml

# 4. Execute pipeline
cicd run --name "Test Pipeline"

# 5. Generate reports at different levels
cicd report --pipeline "Test Pipeline"
cicd report --pipeline "Test Pipeline" --run 1
cicd report --pipeline "Test Pipeline" --run 1 --stage "build"
cicd report --pipeline "Test Pipeline" --run 1 --stage "build" --job "compile"
```

### Error Testing Workflow
```bash
# Test validation errors
cicd verify .pipelines/invalid-pipeline.yaml

# Test Git validation errors
cicd run --name "Test Pipeline" --branch wrong-branch

# Test report errors for non-existent data
cicd report --pipeline "Non-existent Pipeline"
```

## Testing Tips

1. **Always run from project root**: The `cicd` command must be executed from the directory containing your pipeline files
2. **Check Git status**: Ensure clean working tree before running pipelines
3. **Start services**: Make sure Pipeline Service and Job Executor Service are running
4. **Use verbose mode**: Add `-v` flag for detailed output during testing
5. **Test error scenarios**: Try invalid configurations to verify error handling
6. **Check logs**: Monitor service logs for debugging execution issues
