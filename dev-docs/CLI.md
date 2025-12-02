# CLI Documentation

This document provides comprehensive documentation for the CI/CD CLI tool (`cicd`).

## Overview

The CI/CD CLI is a command-line interface for validating, planning, and executing pipeline configurations. It communicates with the Pipeline Service to orchestrate job execution.

**Version:** 1.0.0-SNAPSHOT

## Installation

See [USER_MANUAL.md](USER_MANUAL.md) for detailed installation instructions.

**Quick Install (after cloning the repository):**

```bash
# macOS
./scripts/install-macos.sh

# Linux
sudo ./scripts/install.sh
```

After installation, you can run commands using:

```bash
cicd <command> [options]
```

---

## Global Options

These options are available for all commands:

| Option | Description |
|--------|-------------|
| `-h`, `--help` | Show help message and exit |
| `--version` | Print version information and exit |

---

## Commands

### `verify` - Validate Pipeline Configuration

Verifies and validates a YAML pipeline configuration file or directory.

**Usage:**

```bash
cicd verify [<path>] [options]
```

**Arguments:**

| Argument | Description | Default |
|----------|-------------|---------|
| `<path>` | Path to the YAML configuration file or directory to verify. If a directory is provided, all YAML files in that directory will be verified. | `.pipelines/valid-pipeline.yaml` |

**Options:**

| Option | Description |
|--------|-------------|
| `-v`, `--verbose` | Enable verbose output |
| `--no-color` | Disable colored output |
| `-h`, `--help` | Show help message for this command |

**Examples:**

```bash
# Verify default pipeline file
cicd verify

# Verify specific file
cicd verify .pipelines/ci.yaml

# Verify all pipelines in a directory
cicd verify .pipelines/

# Verbose output
cicd verify .pipelines/ci.yaml -v
```

**Output:**

On success:
```
✓ Pipeline configuration is valid
```

On failure (validation errors in format `<filename>:<line>:<column>: <message>`):
```
.pipelines/ci.yaml:15:3: job 'test' references unknown stage 'testing'
```

**Exit Codes:**

| Code | Description |
|------|-------------|
| 0 | Validation successful |
| 1 | Validation failed (errors found) |

---

### `dryrun` - Generate Execution Plan

Generates an execution plan for a pipeline configuration file without actually executing it.

**Usage:**

```bash
cicd dryrun [<path>] [options]
```

**Arguments:**

| Argument | Description | Default |
|----------|-------------|---------|
| `<path>` | Path to the YAML configuration file to analyze | `.pipelines/valid-pipeline.yaml` |

**Options:**

| Option | Description |
|--------|-------------|
| `-v`, `--verbose` | Enable verbose output |
| `--no-color` | Disable colored output |
| `-h`, `--help` | Show help message for this command |

**Examples:**

```bash
# Generate execution plan for default pipeline
cicd dryrun

# Generate execution plan for specific file
cicd dryrun .pipelines/ci.yaml

# Verbose output
cicd dryrun .pipelines/ci.yaml -v
```

**Output:**

The execution plan is output in YAML format:

```yaml
Execution Plan:
- Stage: build
  - Job: compile (no dependencies)
  - Job: package (depends on: compile)
- Stage: test
  - Job: unit-test (depends on: package)
```

Shows:
- Pipeline name and description
- Stages in execution order
- Jobs within each stage with their images and scripts

**Exit Codes:**

| Code | Description |
|------|-------------|
| 0 | Execution plan generated successfully |
| 1 | Error (validation failed or file not found) |

---

### `run` - Execute Pipeline

Runs a pipeline configuration by submitting it to the Pipeline Service for execution.

**Usage:**

```bash
cicd run (--name <name> | --file <path>) [options]
```

**Options:**

| Option | Description |
|--------|-------------|
| `--name <string>` | Name of the pipeline to run (must be defined in `.pipelines/` directory) |
| `--file <path>` | Path to the pipeline configuration file to run |
| `--branch <string>` | Git branch to validate against (default: current branch) |
| `--commit <string>` | Git commit to validate against (supports short hash) |
| `-v`, `--verbose` | Enable verbose output |
| `--no-color` | Disable colored output |
| `-h`, `--help` | Show help message for this command |

**Note:** Exactly one of `--name` or `--file` must be specified.

**Note:** When using `--name`, the pipeline name must match the `name` field in your pipeline YAML file (e.g., `pipeline.name: my-pipeline`).

**Examples:**

```bash
# Run pipeline by file path
cicd run --file .pipelines/ci.yaml

# Run pipeline by name (must match pipeline.name in YAML)
cicd run --name my-pipeline

# Run with branch validation
cicd run --file .pipelines/ci.yaml --branch main

# Run with commit validation
cicd run --file .pipelines/ci.yaml --commit abc1234

# Run with both branch and commit validation
cicd run --file .pipelines/ci.yaml --branch main --commit abc1234

# Verbose output
cicd run --file .pipelines/ci.yaml -v
```

**Behavior:**

- **Asynchronous execution:** Returns immediately after submitting the pipeline
- **Git validation:** Checks for uncommitted changes and validates branch/commit if specified
- **Automatic Git detection:** Detects Git repository from pipeline file's location
- **Automatic Git clone injection:** For jobs without volumeMounts, automatically injects git clone commands

**Output:**

On success:
```
<PipelineName> run: <runNumber>
```

On validation error:
```
Error: <error message>
```

**Exit Codes:**

| Code | Description |
|------|-------------|
| 0 | Pipeline submitted successfully |
| 1 | Error (validation failed, uncommitted changes, service unavailable) |

---

### `status` - Query Execution Status

Queries the current execution state of pipeline runs.

**Usage:**

```bash
cicd status [<pipeline>] [options]
cicd status --repo <url>
cicd status <pipeline> --run <n>
```

**Arguments:**

| Argument | Description |
|----------|-------------|
| `<pipeline>` | Pipeline configuration file path or pipeline name |

**Options:**

| Option | Description |
|--------|-------------|
| `--repo <url>` | Query all pipeline runs for a repository URL |
| `--run <n>` | Query a specific run number (requires pipeline file or name) |
| `-v`, `--verbose` | Enable verbose output |
| `--no-color` | Disable colored output |
| `-h`, `--help` | Show help message for this command |

**Examples:**

```bash
# Query by repository URL
cicd status --repo https://github.com/company/project

# Query all runs for a pipeline by file path
cicd status .pipelines/ci.yaml

# Query all runs for a pipeline by name
cicd status my-pipeline

# Query specific run by file path
cicd status .pipelines/ci.yaml --run 5

# Query specific run by pipeline name
cicd status my-pipeline --run 5

# Verbose output
cicd status my-pipeline --run 5 -v
```

**Output:**

Displays pipeline status with stages and jobs:

```
Pipeline: my-pipeline (Run #5)
build:
    status: Success
    compile:
        status: Success
    package:
        status: Success
test:
    status: Running
    unit-test:
        status: Running
```

For repository query (multiple pipelines):
```
Pipeline: success-pipeline (Run #1)
build:
    status: Success
...

Pipeline: failure-pipeline (Run #1)
build:
    status: Failed
...
```

**Status Values:**

| Status | Description | Color |
|--------|-------------|-------|
| Pending | Waiting for execution | Blue |
| Running | Currently executing | Yellow |
| Success | Completed successfully | Green |
| Failed | Completed with failure | Red |
| Skipped | Not executed (previous failure) | White |

**Exit Codes:**

| Code | Description |
|------|-------------|
| 0 | Query successful (or pipeline in progress) |
| 1 | Error (service unavailable, pipeline not found) |

---

### `report` - Generate Execution Reports

Generates detailed reports on pipeline executions at various levels of detail.

**Usage:**

```bash
cicd report --pipeline <name> [options]
```

**Options:**

| Option | Description |
|--------|-------------|
| `--pipeline <name>` | Name of the pipeline to report on (required) |
| `--run <n>` | Specific run number to report on |
| `--stage <name>` | Specific stage name to report on (requires `--run`) |
| `--job <name>` | Specific job name to report on (requires `--run` and `--stage`) |
| `-v`, `--verbose` | Enable verbose output |
| `--no-color` | Disable colored output |
| `-h`, `--help` | Show help message for this command |

**Hierarchy:**

Reports can be generated at different levels:
1. **Pipeline level:** `--pipeline <name>` - All runs for a pipeline
2. **Run level:** `--pipeline <name> --run <n>` - Specific run details
3. **Stage level:** `--pipeline <name> --run <n> --stage <s>` - Specific stage details
4. **Job level:** `--pipeline <name> --run <n> --stage <s> --job <j>` - Specific job details with logs and artifacts

**Examples:**

```bash
# Report for all runs of a pipeline
cicd report --pipeline my-pipeline

# Report for a specific run
cicd report --pipeline my-pipeline --run 5

# Report for a specific stage
cicd report --pipeline my-pipeline --run 5 --stage build

# Report for a specific job (includes logs and artifacts)
cicd report --pipeline my-pipeline --run 5 --stage build --job compile
```

**Output:**

Reports are output in YAML format with colorized keys and status values.

**Example Output:**

```
Pipeline: My Pipeline
Run: 1
Status: SUCCESS
Duration: 2m 30s

Stages:
- build: SUCCESS (1m 15s)
  - compile: SUCCESS (45s)
  - package: SUCCESS (30s)
- test: SUCCESS (1m 15s)
  - unit-test: SUCCESS (1m 15s)
```

**Report Contents:**

Per Pipeline:
- `name` - Pipeline name
- `run-no` - Run number
- `status` - Execution status
- `git-repo` - Repository URL
- `git-branch` - Branch name
- `git-hash` - Commit hash
- `start` / `end` - Timestamps

Per Stage:
- `name` - Stage name
- `status` - Execution status
- `start` / `end` - Timestamps
- `jobs` - List of jobs in the stage

Per Job:
- `name` - Job name
- `status` - Execution status
- `start` / `end` - Timestamps
- `logs` - URL to download execution logs
- `artifacts` - List of artifact URLs

**Exit Codes:**

| Code | Description |
|------|-------------|
| 0 | Report generated successfully |
| 1 | Error (invalid arguments, service unavailable) |

---

## Common Behaviors

### Colored Output

By default, the CLI uses colored output for better readability:
- **Green:** Success status, timestamps
- **Red:** Failed status, errors
- **Yellow:** Running status, warnings
- **Blue:** Pending status, structure elements
- **Cyan:** Pipeline/stage/job names
- **Magenta:** Git information

Use `--no-color` to disable colored output (useful for piping to files or other tools).

### Verbose Mode

Use `-v` or `--verbose` to enable verbose output, which includes:
- Detailed progress information
- Git repository state
- Stack traces for errors

### Pipeline Service Requirement

The `run`, `status`, and `report` commands require the Pipeline Service to be running and accessible at `http://localhost:8080`. Use port forwarding if running in Kubernetes:

```bash
kubectl -n cicd port-forward svc/pipeline-service 8080:8080
```

### Git Integration

The `run` command includes Git validation:
- Blocks execution if uncommitted changes are detected
- Validates branch if `--branch` is specified
- Validates commit if `--commit` is specified (supports short hashes)
- Automatically detects Git repository from pipeline file's location

---

## Exit Codes Summary

| Code | Description |
|------|-------------|
| 0 | Success |
| 1 | Error (validation failed, service unavailable, etc.) |

---

## Error Messages

### Common Errors

| Error | Cause | Solution |
|-------|-------|----------|
| `Pipeline Service is not available` | Service not running or not accessible | Start the service or set up port forwarding |
| `Uncommitted changes detected` | Git working directory has uncommitted changes | Commit or stash changes |
| `Branch mismatch` | Current branch doesn't match `--branch` option | Checkout the correct branch |
| `File does not exist` | Specified pipeline file not found | Check the file path |
| `No pipeline files found` | `.pipelines/` directory is empty | Add pipeline YAML files |

---

## Quick Reference

### Common Workflow

1. **Verify pipeline**: `cicd verify .pipelines/valid-pipeline.yaml`
2. **Preview plan**: `cicd dryrun .pipelines/valid-pipeline.yaml`
3. **Run pipeline**: `cicd run --name "Pipeline Name"`
4. **Check status**: `cicd status --repo <repo-url>`
5. **View report**: `cicd report --pipeline "Pipeline Name" --run 1`

### Command Summary

| Command | Description |
|---------|-------------|
| `cicd verify <path>` | Validate pipeline configuration |
| `cicd dryrun <path>` | Preview execution plan |
| `cicd run --name <name>` | Run pipeline by name |
| `cicd run --file <path>` | Run pipeline by file path |
| `cicd status --repo <url>` | Check status by repository |
| `cicd status <pipeline> --run <n>` | Check specific run status |
| `cicd report --pipeline <name>` | Report for all runs |
| `cicd report --pipeline <name> --run <n>` | Report for specific run |

---

## Configuration File Format

Pipeline configuration files use YAML format. See [USER_MANUAL.md](USER_MANUAL.md) for detailed configuration documentation.

**Basic Structure:**

```yaml
pipeline:
  name: my-pipeline
  description: Optional description

stages:
  - build
  - test
  - deploy

compile:
  stage: build
  image: maven:3.8-openjdk-17
  script:
    - mvn compile

unit-test:
  stage: test
  needs:
    - compile
  image: maven:3.8-openjdk-17
  script:
    - mvn test
  artifacts:
    - target/surefire-reports/
```

---

## Related Documentation

- [USER_MANUAL.md](USER_MANUAL.md) - Complete installation and usage guide
- [API_DOCUMENTATION.md](API_DOCUMENTATION.md) - REST API reference
- [FeatureStatus.md](FeatureStatus.md) - Implemented features overview
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Common issues and solutions

