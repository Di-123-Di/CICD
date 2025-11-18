# CI/CD System Testing Guide

Guide for running tests on the CI/CD system itself (unit tests, integration tests, BATS tests).

**Related Guides**:
- [GETTING_STARTED.md](GETTING_STARTED.md) - Run your first pipeline
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Solve common issues
- [ADVANCED.md](ADVANCED.md) - VM-specific testing setup
- [deploy/minikube/Test-Guide.md](deploy/minikube/Test-Guide.md) - Minikube deployment testing guide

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

**Expected**: 70%+ line coverage, all tests pass

### Integration Tests

Requires PostgreSQL, RabbitMQ, and services running:

```bash
# Start services first (see GETTING_STARTED.md)
# Then run integration tests

# All integration tests
./mvnw verify -Pintegration-tests

# Specific service integration tests
./mvnw test -Dtest=*IntegrationTest -pl cicd-pipeline-service
./mvnw test -Dtest=*IntegrationTest -pl cicd-job-executor-service
```

### BATS Tests

Tests for the CLI tool:

```bash
# Run unit BATS tests (no services)
./run-bats-tests.sh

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
./mvnw clean verify -Pcoverage-report

# View reports
# macOS:
open */target/site/jacoco/index.html

# Linux/Ubuntu:
xdg-open cicd-cli/target/site/jacoco/index.html
# Or find and open the reports:
find . -name "index.html" -path "*/jacoco/*"

# Check coverage thresholds (runs tests and verifies coverage meets minimums)
./mvnw verify
```

**Expected Coverage**: 70% line coverage minimum

**Note**: Use `./mvnw verify` to run tests and check coverage. The `jacoco:check` goal is bound to the verify phase and doesn't work standalone.

### Coverage Reports

```bash
# Generate coverage for all modules
./mvnw clean verify -Pcoverage-report

# Generate coverage for specific modules
./mvnw clean test jacoco:report -pl cicd-common
./mvnw clean test jacoco:report -pl cicd-cli
./mvnw clean test jacoco:report -pl cicd-pipeline-service
./mvnw clean test jacoco:report -pl cicd-job-executor-service
```

### View Coverage Reports

```bash
# Find coverage reports
find . -name "jacoco" -type d
find . -name "index.html" -path "*/jacoco/*"

# Open reports (if GUI available)
# macOS:
open cicd-cli/target/site/jacoco/index.html
open cicd-common/target/site/jacoco/index.html

# Linux/Ubuntu:
xdg-open cicd-cli/target/site/jacoco/index.html
# Or use find to open them:
find . -name "index.html" -path "*/jacoco/*" -exec xdg-open {} \;

# Generate aggregated coverage report
./mvnw jacoco:report-aggregate
```

**Coverage Report Locations**:
```
cicd-common/target/site/jacoco/index.html
cicd-cli/target/site/jacoco/index.html
cicd-pipeline-service/target/site/jacoco/index.html
cicd-job-executor-service/target/site/jacoco/index.html
target/site/jacoco-aggregate/index.html
```

### Coverage Thresholds

```bash
# Check if coverage meets minimum thresholds
./mvnw verify

# Check specific module coverage
./mvnw verify -pl cicd-cli
./mvnw verify -pl cicd-common

# View coverage summary
for module in cicd-common cicd-cli cicd-pipeline-service cicd-job-executor-service; do
    if [ -f "$module/target/site/jacoco/jacoco.csv" ]; then
        echo "Module: $module"
        tail -n +2 "$module/target/site/jacoco/jacoco.csv" | awk -F',' '{sum+=$4; count++} END {print "Average Coverage: " sum/count "%"}'
    fi
done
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

## Integration Test Setup

### Prerequisites

```bash
# Ensure services are running
# Terminal 1: PostgreSQL
sudo systemctl status postgresql

# Terminal 2: RabbitMQ
sudo systemctl status rabbitmq-server

# Terminal 3: Pipeline Service
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar

# Terminal 4: Job Executor Service
docker-compose up job-executor-service
```

### Running Integration Tests

```bash
# Set environment variables
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cicd_db
export SPRING_DATASOURCE_USERNAME=cicd_user
export SPRING_DATASOURCE_PASSWORD=cicd_password
export SPRING_RABBITMQ_HOST=localhost
export SPRING_RABBITMQ_PORT=5672
export SPRING_RABBITMQ_USERNAME=admin
export SPRING_RABBITMQ_PASSWORD=admin

# Run tests
./mvnw test -Dtest=*IntegrationTest
```

## Test Organization

```
tests/
├── bats/                      # BATS integration tests
│   ├── cli.bats              # CLI unit tests
│   ├── verify.bats           # Verification unit tests
│   ├── dryrun.bats           # Dry-run unit tests
│   ├── run.bats              # Execution integration tests
│   └── report.bats           # Reporting integration tests
└── java/
    └── com/company/cicd/     # Java unit/integration tests
        ├── common/
        ├── cli/
        ├── pipeline/
        └── jobexecutor/
```

## Common Testing Issues

### Tests Fail Due to Services Not Running

**Solution**: Start required services before running integration tests

### BATS Tests Fail on "Not in a Git repository"

**Solution**: Ensure tests run in a git repository (setup() handles this)

### Integration Tests Fail with Database Errors

**Solution**: 
```bash
# Clean database
./setup-database.sh

# Or manually
psql -U cicd_user -d cicd_db -c "TRUNCATE pipeline_executions, stage_executions, job_executions CASCADE;"
```

## Continuous Integration

For CI/CD pipelines, run:

```bash
# Full test suite
./mvnw clean verify -Pcoverage-report

# With static analysis
./mvnw clean verify -Pcoverage-report checkstyle:check spotbugs:check

# BATS tests
./run-bats-tests.sh
```

## Next Steps

- [GETTING_STARTED.md](GETTING_STARTED.md) - Run your first pipeline
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Solve test failures
- [ADVANCED.md](ADVANCED.md) - Advanced testing on VMs

