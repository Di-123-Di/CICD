# CI/CD System Testing Guide

Guide for running tests on the CI/CD system itself (unit tests, integration tests, BATS tests).

**Related Guides**:
- [USER_MANUAL.md](../USER_MANUAL.md) - Complete installation and usage guide

## Types of Tests

### 1. Unit Tests (No services required)
- CLI command validation
- Pipeline YAML parsing
- Dependency resolution

### 2. Integration Tests (Services required)
- Pipeline execution
- Service communication
- Database operations

### 3. BATS Tests (CLI testing)
- Command-line interface
- Git validation
- Pipeline verification

## Running Tests

### Unit Tests

Fast tests that don't require services:

```bash
# Run all unit tests
./mvnw test

# Run specific module
./mvnw test -pl cicd-cli
./mvnw test -pl cicd-common

# Skip integration tests
./mvnw test -DskipITs=true
```

### Integration Tests

Requires PostgreSQL, RabbitMQ, and services running:

```bash
# Start services first (see USER_MANUAL.md)
# Then run integration tests

# All integration tests
./mvnw verify

# Specific service integration tests
./mvnw test -Dtest=*IntegrationTest -pl cicd-pipeline-service
./mvnw test -Dtest=*IntegrationTest -pl cicd-job-executor-service
```

### BATS Tests

Tests for the CLI tool:

```bash
# Run unit BATS tests (no services)
tests/run-bats-tests.sh

# Run integration BATS tests (requires services)
# Start services first, then:
bats tests/bats/run.bats
bats tests/bats/report.bats

# Run all BATS tests
bats tests/bats/*.bats
```

**Test Files**:
- `tests/bats/cli.bats` - CLI commands (unit)
- `tests/bats/verify.bats` - Pipeline verification (unit)
- `tests/bats/dryrun.bats` - Execution planning (unit)
- `tests/bats/run.bats` - Pipeline execution (integration)
- `tests/bats/report.bats` - Pipeline reports (integration)

## Code Coverage

Generate coverage reports:

```bash
# Generate coverage reports
./mvnw clean verify

# View reports
# macOS:
open */target/site/jacoco/index.html

# Linux/Ubuntu:
xdg-open cicd-cli/target/site/jacoco/index.html
# Or find and open the reports:
find . -name "index.html" -path "*/jacoco/*"
```

### Coverage Thresholds

The project enforces minimum coverage thresholds:

| Module | Instruction Coverage | Branch Coverage |
|--------|---------------------|-----------------|
| cicd-cli | 70% | 60% |
| cicd-common | 70% | 70% |
| cicd-pipeline-service | 70% | 70% |
| cicd-job-executor-service | 70% | 70% |

```bash
# Check if coverage meets minimum thresholds
./mvnw verify

# Check specific module coverage
./mvnw verify -pl cicd-cli
./mvnw verify -pl cicd-common
```

### Coverage Reports

```bash
# Generate coverage for all modules
./mvnw clean verify

# Generate coverage for specific modules
./mvnw clean test jacoco:report -pl cicd-common
./mvnw clean test jacoco:report -pl cicd-cli
./mvnw clean test jacoco:report -pl cicd-pipeline-service
./mvnw clean test jacoco:report -pl cicd-job-executor-service
```

**Coverage Report Locations**:
```
cicd-common/target/site/jacoco/index.html
cicd-cli/target/site/jacoco/index.html
cicd-pipeline-service/target/site/jacoco/index.html
cicd-job-executor-service/target/site/jacoco/index.html
```

## Static Analysis

### Checkstyle (Code Style)

```bash
# Run Checkstyle
./mvnw checkstyle:check

# Generate HTML report
./mvnw checkstyle:checkstyle
```

### SpotBugs (Bug Detection)

```bash
# Run SpotBugs
./mvnw spotbugs:check

# View findings
find . -name "spotbugsXml.xml"
```

## Test Organization

```
tests/
├── bats/                      # BATS CLI tests
│   ├── cli.bats              # CLI unit tests
│   ├── verify.bats           # Verification unit tests
│   ├── dryrun.bats           # Dry-run unit tests
│   ├── run.bats              # Execution integration tests
│   ├── report.bats           # Reporting integration tests
│   └── test_helper/          # Test utilities
├── run-bats-tests.sh         # BATS test runner script
└── cleanup-test-data.sh      # Database cleanup script

cicd-*/src/test/java/         # Java unit/integration tests
├── com/company/cicd/common/
├── com/company/cicd/cli/
├── com/company/cicd/pipeline/
└── com/company/cicd/jobexecutor/
```

## Common Testing Issues

### Tests Fail Due to Services Not Running

**Solution**: Start required services before running integration tests. See [USER_MANUAL.md](../USER_MANUAL.md) for Kubernetes deployment.

### BATS Tests Fail on "Not in a Git repository"

**Solution**: Ensure tests run in a git repository (setup() handles this)

### Integration Tests Fail with Database Errors

**Solution**: 
```bash
# Clean database
psql -U cicd_user -d cicd_db -c "TRUNCATE pipeline_executions, stage_executions, job_executions CASCADE;"
```

### Testcontainers Errors

If integration tests fail with Docker/Testcontainers errors:
```bash
# Ensure Docker is running
docker ps

# Clean up Docker resources
docker system prune -f
```

## Continuous Integration

GitHub Actions workflows run tests automatically:

- **PR Validation**: Runs on pull requests - includes Checkstyle, SpotBugs, unit tests, and integration tests
- **Main Validation**: Runs on main branch pushes - quick validation with unit tests
- **Release**: Runs on version tags - full test suite with coverage verification

For local CI-like testing:

```bash
# Full test suite with coverage
./mvnw clean verify

# With static analysis
./mvnw clean verify checkstyle:check spotbugs:check

# BATS tests
tests/run-bats-tests.sh
```

## Next Steps

- [USER_MANUAL.md](../USER_MANUAL.md) - Complete installation and usage guide
- [README.md](../README.md) - Project overview
