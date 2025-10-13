# Manual Testing Guide: Auro Social App Pipeline

## Overview

This guide provides step-by-step instructions for manually testing the complete CI/CD pipeline using the `auro-social-app-pipeline.yaml` configuration file.

**Pipeline File:** `.pipelines/auro-social-app-pipeline.yaml`  
**Pipeline Name:** `auro-social-app-pipeline`  
**Total Jobs:** 12 jobs across 5 stages  
**Estimated Time:** 5-10 minutes

---

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Environment Setup](#environment-setup)
3. [Testing Phases](#testing-phases)
4. [Verification Steps](#verification-steps)
5. [Troubleshooting](#troubleshooting)
6. [Expected Results](#expected-results)

---

## Prerequisites

Before starting the manual test, ensure you have:

### Required Software

- ✅ **Java 21** or higher
- ✅ **Maven 3.8+** 
- ✅ **Docker Desktop** (running)
- ✅ **Git** (configured)
- ✅ **Terminal/Command Line** access

### System Requirements

- **Available Ports:** 8080 (Pipeline Service), 8082 (Job Executor Service)
- **Disk Space:** At least 2GB free (for Docker images)
- **Network:** Internet connection (for pulling Docker images)

---

## Environment Setup

### Step 1: Check Current Branch and Status

```bash
# Navigate to project root
cd /Users/di/tb-cicd

# Check current branch
git branch --show-current
# Expected: dimu-sprint3 (or your working branch)

# Check Git status (must be clean)
git status
# Expected: "nothing to commit, working tree clean"
```

**⚠️ Important:** The CI/CD system requires all changes to be committed before running.

---

### Step 2: Verify Docker is Running

```bash
# Check Docker status
docker info

# Expected output: Docker version information and server status
```

If Docker is not running:
- **macOS:** Open Docker Desktop application
- **Linux:** `sudo systemctl start docker`

---

### Step 3: Check Port Availability

```bash
# Check if ports 8080 and 8082 are free
lsof -i :8080
lsof -i :8082

# If any port is occupied, stop the process:
kill $(lsof -ti :8080)
kill $(lsof -ti :8082)
```

---

### Step 4: Build the Project

```bash
# Build all modules
mvn clean package -DskipTests

# Verify the CLI is built
ls -lh cicd

# Expected: Executable script with appropriate permissions
```

---

### Step 5: Start Required Services

#### Start Pipeline Service (Terminal 1)

```bash
cd cicd-pipeline-service
mvn spring-boot:run

# Wait for the message:
# "Started PipelineServiceApplication in X seconds"
```

#### Start Job Executor Service (Terminal 2)

```bash
cd cicd-job-executor-service
mvn spring-boot:run

# Wait for the message:
# "Started JobExecutorServiceApplication in X seconds"
```

#### Verify Services are Running (Terminal 3)

```bash
# Check Pipeline Service
curl -s http://localhost:8080/api/pipelines/health
# Expected: "Pipeline Service is running"

# Check Job Executor Service
curl -s http://localhost:8082/job-executor/api/jobs/health
# Expected: {"service":"Job Executor Service","status":"UP",...}
```

---

## Testing Phases

### Phase 1: Configuration Validation

#### Test 1.1: Verify Pipeline Configuration

```bash
./cicd verify .pipelines/auro-social-app-pipeline.yaml
```

**Expected Output:**
```
✓ Pipeline configuration is valid
```

**What this tests:**
- ✅ YAML syntax correctness
- ✅ Pipeline structure validation
- ✅ Stage and job definitions
- ✅ Dependency relationships

---

#### Test 1.2: View Execution Plan (Dryrun)

```bash
./cicd dryrun .pipelines/auro-social-app-pipeline.yaml
```

**Expected Output:**
```yaml
---
stages:
- name: "install"
  jobs:
  - name: "install-backend-deps"
    ...
- name: "build"
  ...
- name: "quality"
  ...
- name: "test"
  ...
- name: "deploy"
  ...
```

**What this tests:**
- ✅ Job ordering and dependencies
- ✅ Stage execution sequence
- ✅ Pipeline structure visualization
- ✅ No syntax errors

**Verify:**
- 5 stages are present: install, build, quality, test, deploy
- 12 jobs are defined
- Job dependencies (`needs`) are correct

---

### Phase 2: Basic Execution Tests

#### Test 2.1: Run Pipeline Using File Path

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml
```

**Expected Output:**
```
Starting pipeline execution via Pipeline Service...
Sending pipeline to Pipeline Service for job ordering...
✓ Jobs ordered and ready for execution
Execution ID: [UUID]
Status: PENDING
Message: Job ordering queued
Progress: 0/12 jobs completed, 0 failed
Status: EXECUTING
Progress: 3/12 jobs completed, 0 failed
Progress: 6/12 jobs completed, 0 failed
Progress: 10/12 jobs completed, 0 failed
Status: SUCCESS

✓ Pipeline execution completed successfully
Completed 12/12 jobs
```

**What this tests:**
- ✅ Full pipeline execution
- ✅ All 12 jobs complete successfully
- ✅ Docker container creation and execution
- ✅ Job dependencies are respected
- ✅ Pipeline Service integration
- ✅ Job Executor Service integration

**Record:**
- Execution ID: _________________
- Total execution time: _________
- All jobs succeeded: ✅ / ❌

---

#### Test 2.2: Run Pipeline Using Pipeline Name

```bash
./cicd run --name auro-social-app-pipeline
```

**Expected Output:**
```
Starting pipeline execution via Pipeline Service...
...
✓ Pipeline execution completed successfully
Completed 12/12 jobs
```

**What this tests:**
- ✅ Pipeline name resolution
- ✅ System can find pipeline by internal name
- ✅ Same functionality as --file parameter

---

### Phase 3: Parameter Testing

#### Test 3.1: Verbose Output Mode

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --verbose
```

**Expected Output:**
```
[Detailed output including:]
- Git state information
- Docker operations
- Detailed job execution logs
- API communication details
...
✓ Pipeline execution completed successfully
```

**What this tests:**
- ✅ Verbose logging functionality
- ✅ Additional debug information display
- ✅ Detailed execution tracking

**Verify:**
- More detailed output than normal mode
- Contains Git state validation messages
- Shows job execution details

---

#### Test 3.2: No-Color Output Mode

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --no-color
```

**Expected Output:**
```
[Plain text output without ANSI color codes]
Starting pipeline execution via Pipeline Service...
...
✓ Pipeline execution completed successfully
```

**What this tests:**
- ✅ Color-free output for logging
- ✅ No ANSI escape sequences in output
- ✅ Clean text suitable for log files

**Verify:**
- No colored text in output
- Suitable for redirection to file

---

#### Test 3.3: Combined Parameters

```bash
./cicd run --name auro-social-app-pipeline --verbose --no-color
```

**What this tests:**
- ✅ Parameter compatibility
- ✅ Multiple flags work together
- ✅ Verbose + no-color combination

---

### Phase 4: Git Integration Tests

#### Test 4.1: Current Branch Validation

```bash
# Get current branch
CURRENT_BRANCH=$(git branch --show-current)

# Run with explicit branch
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --branch $CURRENT_BRANCH
```

**Expected Output:**
```
✓ Pipeline execution completed successfully
```

**What this tests:**
- ✅ Branch parameter validation
- ✅ Branch matching logic
- ✅ Git integration

---

#### Test 4.2: Current Commit Validation (Short Hash)

```bash
# Get current commit (short hash)
CURRENT_COMMIT=$(git log --oneline -1 | awk '{print $1}')

# Run with short commit hash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --commit $CURRENT_COMMIT
```

**Expected Output:**
```
✓ Pipeline execution completed successfully
```

**What this tests:**
- ✅ Short commit hash support
- ✅ Commit validation logic
- ✅ Hash expansion functionality

---

#### Test 4.3: Current Commit Validation (Full Hash)

```bash
# Get full commit hash
FULL_COMMIT=$(git rev-parse HEAD)

# Run with full commit hash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --commit $FULL_COMMIT
```

**What this tests:**
- ✅ Full commit hash support
- ✅ Compatibility with both hash formats

---

#### Test 4.4: Combined Branch and Commit

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml \
  --branch $CURRENT_BRANCH \
  --commit $CURRENT_COMMIT
```

**What this tests:**
- ✅ Multiple Git parameters
- ✅ Both validations work together

---

### Phase 5: Error Handling Tests

#### Test 5.1: Invalid Branch Name

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --branch nonexistent-branch
```

**Expected Output:**
```
Error: Branch mismatch
  Expected: nonexistent-branch
  Current:  [your-current-branch]
  Please checkout the correct branch before running the pipeline
```

**What this tests:**
- ✅ Branch mismatch detection
- ✅ Clear error messaging
- ✅ System prevents execution with wrong branch

---

#### Test 5.2: Invalid Commit Hash

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --commit invalid123
```

**Expected Output:**
```
Error: Invalid commit hash: invalid123
  The specified commit could not be found in the repository
```

**What this tests:**
- ✅ Invalid commit detection
- ✅ Helpful error messages
- ✅ Git validation

---

#### Test 5.3: Non-existent Pipeline Name

```bash
./cicd run --name nonexistent-pipeline
```

**Expected Output:**
```
Error: Pipeline with name 'nonexistent-pipeline' not found in .pipelines directory
```

**What this tests:**
- ✅ Pipeline name validation
- ✅ File existence checking
- ✅ Clear error reporting

---

#### Test 5.4: Non-existent File Path

```bash
./cicd run --file .pipelines/nonexistent.yaml
```

**Expected Output:**
```
Error: File does not exist: .pipelines/nonexistent.yaml
```

**What this tests:**
- ✅ File path validation
- ✅ Error handling for missing files

---

### Phase 6: Output and Logging Tests

#### Test 6.1: Redirect Output to File

```bash
./cicd run --file .pipelines/auro-social-app-pipeline.yaml --no-color > pipeline-test.log 2>&1

# View the log
cat pipeline-test.log

# Verify success
grep "Pipeline execution completed successfully" pipeline-test.log
```

**What this tests:**
- ✅ Output redirection
- ✅ Log file compatibility
- ✅ Complete execution capture

---

#### Test 6.2: Monitor Docker Containers During Execution

```bash
# In a separate terminal, monitor Docker activity
watch -n 1 'docker ps -a | head -20'

# Then run the pipeline in the main terminal
./cicd run --name auro-social-app-pipeline
```

**What to observe:**
- ✅ Containers are created dynamically
- ✅ Container names match pipeline jobs
- ✅ Containers are cleaned up after completion
- ✅ Docker images are pulled (first time)

---

### Phase 7: Performance and Reliability Tests

#### Test 7.1: Consecutive Runs

```bash
# Run 1
./cicd run --name auro-social-app-pipeline
# Record time: _________

# Run 2 (should be faster due to Docker cache)
./cicd run --name auro-social-app-pipeline
# Record time: _________

# Run 3
./cicd run --name auro-social-app-pipeline
# Record time: _________
```

**What this tests:**
- ✅ System stability
- ✅ Docker image caching
- ✅ Consistent results
- ✅ No resource leaks

**Expected:**
- First run: 5-10 minutes (pulls images)
- Subsequent runs: 2-5 minutes (cached images)
- All runs succeed with same results

---

## Verification Steps

### Verify Pipeline Structure

```bash
# Count stages
./cicd dryrun .pipelines/auro-social-app-pipeline.yaml | grep -c "^- name:"
# Expected: 5 stages

# Count jobs
./cicd dryrun .pipelines/auro-social-app-pipeline.yaml | grep "  - name:" | wc -l
# Expected: 12 jobs
```

---

### Verify Job Execution Order

Review the execution output to confirm stages execute in order:

1. **Install Stage** (parallel)
   - install-backend-deps
   - install-frontend-deps

2. **Build Stage** (after install)
   - build-backend
   - build-frontend

3. **Quality Stage** (parallel checks)
   - lint-backend
   - lint-frontend
   - security-audit

4. **Test Stage** (after quality)
   - test-backend
   - test-frontend
   - integration-test

5. **Deploy Stage** (sequential)
   - deploy-staging (after all tests)
   - deploy-production (after staging)

---

### Verify Docker Integration

```bash
# Check Docker images used
docker images | grep -E "node|ubuntu"

# Expected images:
# - node:18-alpine
```

---

### Verify Service Logs

```bash
# Check Pipeline Service logs
curl -s http://localhost:8080/actuator/health

# Check Job Executor Service logs
curl -s http://localhost:8082/job-executor/api/jobs/active
```

---

## Troubleshooting

### Issue: "Port already in use"

**Error:**
```
Web server failed to start. Port 8080 was already in use.
```

**Solution:**
```bash
# Find and kill the process
lsof -ti :8080 | xargs kill -9
lsof -ti :8082 | xargs kill -9

# Restart services
```

---

### Issue: "Docker not running"

**Error:**
```
Cannot connect to the Docker daemon
```

**Solution:**
- Start Docker Desktop application
- Wait for Docker to fully start
- Verify with: `docker info`

---

### Issue: "Uncommitted changes detected"

**Error:**
```
Error: Uncommitted changes detected
Please commit or stash your changes before running the pipeline.
```

**Solution:**
```bash
# Option 1: Commit changes
git add .
git commit -m "Your commit message"

# Option 2: Stash changes
git stash

# Option 3: Discard changes (careful!)
git checkout -- .
```

---

### Issue: "Pipeline Service not responding"

**Error:**
```
Failed to connect to Pipeline Service
```

**Solution:**
```bash
# Check if service is running
curl -s http://localhost:8080/api/pipelines/health

# If not running, start it:
cd cicd-pipeline-service
mvn spring-boot:run
```

---

### Issue: "Job Executor Service not responding"

**Solution:**
```bash
# Check service status
curl -s http://localhost:8082/job-executor/api/jobs/health

# If not running, start it:
cd cicd-job-executor-service
mvn spring-boot:run
```

---

## Expected Results

### Complete Test Summary

After completing all tests, you should have:

✅ **Configuration Validation**
- Pipeline configuration is valid
- Execution plan displays correctly

✅ **Basic Execution**
- Pipeline runs successfully with --file
- Pipeline runs successfully with --name
- All 12 jobs complete successfully

✅ **Parameter Testing**
- --verbose shows detailed output
- --no-color produces clean text
- Multiple parameters work together

✅ **Git Integration**
- --branch validates correctly
- --commit works with short hash
- --commit works with full hash
- Combined --branch and --commit work

✅ **Error Handling**
- Invalid branch rejected with clear error
- Invalid commit rejected with clear error
- Non-existent pipeline rejected
- Non-existent file rejected

✅ **Performance**
- Multiple consecutive runs succeed
- Execution time improves with Docker cache
- No resource leaks

---

## Test Results Template

```
Date: _________________
Tester: _______________
Branch: _______________
Commit: _______________

Phase 1: Configuration Validation
  ✅ / ❌  Test 1.1: Verify configuration
  ✅ / ❌  Test 1.2: View execution plan

Phase 2: Basic Execution
  ✅ / ❌  Test 2.1: Run with --file
  ✅ / ❌  Test 2.2: Run with --name

Phase 3: Parameter Testing
  ✅ / ❌  Test 3.1: --verbose
  ✅ / ❌  Test 3.2: --no-color
  ✅ / ❌  Test 3.3: Combined parameters

Phase 4: Git Integration
  ✅ / ❌  Test 4.1: Branch validation
  ✅ / ❌  Test 4.2: Short commit hash
  ✅ / ❌  Test 4.3: Full commit hash
  ✅ / ❌  Test 4.4: Combined branch + commit

Phase 5: Error Handling
  ✅ / ❌  Test 5.1: Invalid branch
  ✅ / ❌  Test 5.2: Invalid commit
  ✅ / ❌  Test 5.3: Non-existent pipeline
  ✅ / ❌  Test 5.4: Non-existent file

Phase 6: Output and Logging
  ✅ / ❌  Test 6.1: Output redirection
  ✅ / ❌  Test 6.2: Docker monitoring

Phase 7: Performance
  ✅ / ❌  Test 7.1: Consecutive runs

Overall Result: PASS / FAIL
Notes: _________________________________
_______________________________________
```

---

## Cleanup

After testing, clean up resources:

```bash
# Stop services (Ctrl+C in their terminals)

# Remove test log files
rm -f pipeline-test.log test-output.log

# Clean Docker containers (optional)
docker container prune -f

# Remove unused Docker images (optional)
docker image prune -f
```

---

## Additional Resources

- **Pipeline Configuration:** `.pipelines/auro-social-app-pipeline.yaml`
- **Automated Test Suite:** Run `./test-all.sh` for comprehensive testing
- **BATS Tests:** See `tests/bats/run.bats` for CLI integration tests
- **Project README:** See `README.md` for more information

---

## Notes

- All tests should be run from the project root directory: `/Users/di/tb-cicd`
- Ensure services are running before executing pipeline tests
- Git repository must be in a clean state (all changes committed)
- Docker must be running for job execution
- Test execution time varies based on system performance and Docker cache

---

**Happy Testing! 🎉**

