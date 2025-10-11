# Docker Integration Tests

This document describes the Docker integration testing setup for the Job Executor Service.

## Overview

The Job Executor Service includes comprehensive Docker integration tests that verify the actual execution of jobs in real Docker containers. These tests complement the unit tests by testing the complete integration between the service and Docker.

**Multi-Developer Environment**: Each developer runs these tests on their own local machine using their local Docker installation. There is no shared Docker service - each developer has their own isolated testing environment.

## Test Types

### 1. Unit Tests (Fast, No Docker Required)
- **Location**: `src/test/java/com/company/cicd/jobexecutor/`
- **Purpose**: Test individual components with mocked dependencies
- **Dependencies**: Mockito for mocking Docker operations
- **Run Time**: Fast (< 1 second)

### 2. Docker Integration Tests (Real Docker Required)
- **Location**: `src/test/java/integration/`
- **Purpose**: Test actual Docker container creation and execution
- **Dependencies**: Real Docker daemon running
- **Run Time**: Slower (2-5 seconds per test)

## Prerequisites

### Docker Setup
**Important**: Each developer needs their own local Docker installation. The integration tests use the local Docker daemon, not a shared remote Docker service.

### Dependencies
The integration tests require specific versions of dependencies to avoid conflicts:
- **Spring Boot**: 3.2.5
- **Testcontainers**: 1.19.8
- **HttpClient5**: 5.2.1

These versions have been tested and verified to work together without NoSuchMethod errors.

1. **Install Docker Desktop** (macOS/Windows) or Docker Engine (Linux)
   ```bash
   # macOS
   brew install --cask docker
   
   # Windows
   # Download Docker Desktop from https://www.docker.com/products/docker-desktop
   
   # Linux (Ubuntu/Debian)
   sudo apt-get update
   sudo apt-get install docker.io
   ```

2. **Start Docker daemon**:
   ```bash
   # macOS/Windows: Start Docker Desktop application
   # Linux: sudo systemctl start docker
   ```

3. **Verify Docker is running**:
   ```bash
   docker info
   ```

4. **Verify you can run containers**:
   ```bash
   docker run hello-world
   ```

### Required Docker Images
The integration tests use specific Docker images. Pull them before running tests:

```bash
# Pull required image
docker pull ubuntu:20.04
```

## Running Tests

### Unit Tests Only (Recommended for Development)

# Fast unit tests with mocks
mvn test
```

### Integration Tests Only
```bash
# Run Docker integration tests
mvn verify -P integration-tests

# Or use the convenience script
./run-integration-tests.sh
```

### All Tests
```bash
# Run both unit and integration tests
mvn clean verify
```

## Test Files

### Integration Test Files

1. **`DockerJobExecutorIntegrationTest.java`**
   - Uses Testcontainers framework
   - Tests with Spring Boot context
   - Requires Docker-in-Docker setup

2. **`JobControllerIntegrationTest.java`**
   - Tests complete REST API flow
   - Uses WebTestClient for HTTP calls
   - Tests end-to-end job submission and status checking

3. **`DockerJobExecutorSimpleIntegrationTest.java`**
   - Simplified integration tests
   - Direct DockerJobExecutor instantiation
   - Graceful skipping when Docker unavailable

## Test Scenarios

### Basic Functionality
- ✅ Simple echo commands
- ✅ Environment variable passing
- ✅ Docker container execution (Ubuntu 20.04)
- ✅ Complex multi-command scripts
- ✅ Error handling for invalid commands

### API Integration
- ✅ Job submission via REST API
- ✅ Job status polling
- ✅ Error responses for invalid requests
- ✅ Health check endpoints

## Troubleshooting

### Docker Not Running
**Error**: `Cannot connect to the Docker daemon`
**Solution**: Start Docker Desktop or Docker Engine

### Images Not Found
**Error**: `Status 404: No such image: ubuntu:20.04`
**Solution**: Pull required images (see Prerequisites)

### Testcontainers Issues
**Error**: `Could not find a valid Docker environment`
**Solution**: 
1. Ensure Docker is running
2. Check Docker socket permissions
3. Use `DockerJobExecutorSimpleIntegrationTest` as fallback

### Permission Issues (Linux)
**Error**: `Permission denied while trying to connect to Docker daemon`
**Solution**:
```bash
sudo usermod -aG docker $USER
# Log out and log back in
```

## Test Configuration

### Maven Profiles
- **`unit-tests`**: Run only unit tests
- **`integration-tests`**: Run only integration tests  
- **`all-tests`**: Run both unit and integration tests

### Environment Variables
- `DOCKER_HOST`: Docker daemon address (default: unix:///var/run/docker.sock)
- `TESTCONTAINERS_RYUK_DISABLED`: Disable Testcontainers cleanup (for debugging)

## Best Practices

### Development Workflow
1. **Write unit tests first** - Fast feedback during development
2. **Add integration tests** - Verify Docker functionality
3. **Run unit tests frequently** - During development
4. **Run integration tests** - Before committing changes

### CI/CD Pipeline
- **Unit tests**: Run on every commit
- **Integration tests**: Run on pull requests and main branch
- **Docker images**: Pre-pull in CI environment

### Performance Considerations
- **Unit tests**: ~1 second total
- **Integration tests**: ~30 seconds total
- **Docker overhead**: ~2-5 seconds per test

## Monitoring and Debugging

### Test Logs
Integration tests produce detailed logs:
```
INFO  - Container created and started for job test-job
INFO  - Script execution completed, exit code: 0
INFO  - Container cleaned up successfully
```

### Docker Container Inspection
```bash
# List running containers during tests
docker ps

# List all containers (including stopped ones from tests)
docker ps -a

# Find containers created by integration tests
docker ps -a --filter "ancestor=ubuntu:20.04"

# Inspect test containers (replace with actual container ID from above)
docker logs <container-id>

# Or use container name
docker logs <container-name>

# Check container resource usage
docker stats

# Get container details
docker inspect <container-id>

# Example: Get the most recent test container
docker ps -a --format "table {{.ID}}\t{{.Image}}\t{{.Status}}\t{{.Names}}" | head -2
```

## Future Enhancements

### Planned Improvements
- [ ] Parallel test execution (with resource limits)
- [ ] Test data cleanup automation
- [ ] Performance benchmarking
- [ ] Multi-architecture testing (ARM64, AMD64)
- [ ] Custom Docker image testing

### Integration with CI/CD
- [ ] GitHub Actions integration
- [ ] Docker image caching
- [ ] Test result reporting
- [ ] Coverage reporting for integration tests

## Support

For issues with Docker integration tests:
1. Check Docker daemon status
2. Verify required images are available
3. Check test logs for specific errors
4. Try running `DockerJobExecutorSimpleIntegrationTest` as fallback
