# Troubleshooting Guide

Common issues and solutions for the CI/CD system.

## Quick Diagnostics

```bash
# Check if services are running
sudo systemctl status postgresql rabbitmq-server docker

# Check port usage
lsof -i :8080  # Pipeline Service
lsof -i :8082  # Job Executor Service
lsof -i :5432  # PostgreSQL
lsof -i :5672  # RabbitMQ
```

## Common Issues

### 1. Service Won't Start

**Symptoms**: "Connection refused" or "Port already in use"

**Solutions**:
```bash
# Kill process on port
lsof -i :8080
kill -9 <PID>

# Or restart service
sudo systemctl restart docker
```

### 2. Database Connection Issues

**Symptoms**: "Connection to localhost:5432 refused" or "UnknownHostException"

**Solutions**:
```bash
# Check PostgreSQL is running
sudo systemctl status postgresql

# Test connection
psql -U cicd_user -d cicd_db -c "SELECT 1"

# Check environment variables
env | grep SPRING_DATASOURCE
```

**For Docker (Linux VMs)**:
```bash
# Use docker-compose.dockerhub.yml which uses host.docker.internal
# Or modify docker-compose.dockerhub.yml to use localhost instead of host.docker.internal
```

### 3. RabbitMQ Connection Issues

**Symptoms**: "Connection refused" or "Timeout"

**Solutions**:
```bash
# Check RabbitMQ is running
sudo systemctl status rabbitmq-server

# Check management interface
curl -u admin:admin http://localhost:15672/api/overview

# Restart RabbitMQ
sudo systemctl restart rabbitmq-server

# View RabbitMQ logs
sudo journalctl -u rabbitmq-server -f
sudo tail -f /var/log/rabbitmq/rabbit@$(hostname).log
```

### 4. Uncommitted Changes Error

**Symptoms**: "Uncommitted changes detected"

**Solution**:
```bash
# Commit changes
git add .
git commit -m "Your changes"

# Or stash them
git stash
```

### 5. Pipeline Fails Immediately

**Symptoms**: Pipeline shows FAILED status right away

**Solutions**:
1. Check Pipeline Service logs for errors
2. Verify services are running: `curl http://localhost:8080/actuator/health`
3. Check Docker is running: `docker ps`
4. Verify YAML syntax in pipeline file

### 6. Docker Permission Issues

**Symptoms**: "Permission denied" when running Docker commands

**Solutions**:
```bash
# Add user to docker group
sudo usermod -aG docker $USER

# Apply immediately
newgrp docker

# Or logout and login again
```

### 7. Build/Compilation Issues

**Maven Clean Permission Errors** (Ubuntu VMs):

If you see "Failed to delete" errors like `Failed to delete /home/ubuntu/.../target/maven-archiver/pom.properties`:

```bash
# Check current ownership
ls -la */target/ 2>/dev/null | head -20

# Fix ownership (files may have been created with sudo)
sudo chown -R $USER:$USER .

# Fix permissions
chmod -R 755 .

# Remove target directories manually
rm -rf */target/

# Retry build
./mvnw clean install -DskipTests
```

**Common Causes:**
- Files created with `sudo` or different user
- Incomplete previous builds
- Permission changes during installation

**Wrong Java Version**:
```bash
# Check version
java -version

# Switch version (Linux)
sudo update-alternatives --config java

# Check JAVA_HOME
echo $JAVA_HOME
```

### 8. Git Validation Errors

**Symptoms**: "Not in a Git repository" or "Commit mismatch"

**Solutions**:
```bash
# Ensure you're in a git repository
git status

# Check current branch and commit
git branch
git rev-parse HEAD

# If using --commit flag, ensure it matches
git rev-parse <commit-hash>
```

## Platform-Specific Issues

### macOS

**PostgreSQL not found**:
```bash
# Install via Homebrew
brew install postgresql@15

# Add to PATH
echo 'export PATH="/opt/homebrew/opt/postgresql@15/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

**Docker Desktop not running**:
```bash
# Start Docker Desktop
open -a Docker

# Or via command line
brew services start docker
```

### Linux / Ubuntu VMs

**Docker bridge networking**:
If using Docker Compose, modify `docker-compose.dockerhub.yml` to use `network_mode: host`:
```yaml
services:
  job-executor-service:
    network_mode: host
```

**PostgreSQL connection from Docker**:
```bash
# Allow connections from Docker
sudo -u postgres psql -c "ALTER SYSTEM SET listen_addresses = '*'"
sudo systemctl restart postgresql
```

### Windows

**Bash script issues**:
- Use WSL or Git Bash
- `setup-database.sh` doesn't work on Windows - use Flyway instead

**Paths**:
- Use forward slashes in paths: `C:/Users/name/project`
- Or use Git Bash for Unix-style paths

## Debugging Commands

### Check Service Status
```bash
# All services
sudo systemctl status postgresql rabbitmq-server docker

# Check logs
sudo journalctl -u postgresql -f
sudo journalctl -u rabbitmq-server -f
```

### Test Connections
```bash
# Test PostgreSQL
psql -U cicd_user -d cicd_db -c "SELECT 1"

# Test RabbitMQ
curl -u admin:admin http://localhost:15672/api/overview

# Test HTTP endpoints
curl http://localhost:8080/actuator/health
curl http://localhost:8082/actuator/health
```

### View Application Logs
```bash
# Pipeline Service logs (if running locally)
tail -f logs/pipeline-service.log

# Job Executor Docker logs
docker logs cicd-job-executor-service

# Or in compose
docker-compose logs job-executor-service
```

## Performance Issues

### Services Taking Too Long
- Check Docker resources: `docker stats`
- Check system resources: `htop`
- Verify network connectivity
- Check logs for errors

### Pipeline Timeout
```bash
# Increase timeout in pipeline YAML
timeout: 3600  # 1 hour
```

## Getting More Help

1. Check service logs for detailed error messages
2. Verify environment variables: `env | grep SPRING`
3. Test individual services in isolation
4. Check [INSTALLATION.md](INSTALLATION.md) for setup issues
5. Review [DATABASE_QUERIES.md](DATABASE_QUERIES.md) for SQL query examples

## VM-Specific Issues

For Ubuntu VMs and advanced troubleshooting:

- Docker networking: `host.docker.internal` not working → Use `network_mode: host`
- PostgreSQL connection from Docker → See [ADVANCED.md](ADVANCED.md#vm-specific-configuration)
- Build permission issues → See [ADVANCED.md](ADVANCED.md#build-issues-on-linuxubuntu)

## Related Guides

- [GETTING_STARTED.md](GETTING_STARTED.md) - Basic usage
- [INSTALLATION.md](INSTALLATION.md) - Installation issues
- [ADVANCED.md](ADVANCED.md) - Advanced troubleshooting for VMs

