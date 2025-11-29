# Advanced Setup Guide

Advanced configuration for VMs, cloud environments, and custom deployments.

**Related Guides**:
- [INSTALLATION.md](INSTALLATION.md) - Basic installation
- [GETTING_STARTED.md](GETTING_STARTED.md) - Quick start
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Common issues

## VM-Specific Configuration

### Docker Networking Issues in VMs

VMs (UTM, VirtualBox, VMware, cloud VMs) often have networking issues with Docker.

**Problem**: `host.docker.internal` doesn't work in Linux VMs (only works in Docker Desktop on macOS/Windows)

**Solution 1: Use network_mode: host** (Recommended)

```yaml
# docker-compose.dockerhub.yml for Linux VMs (modify as needed)
services:
  job-executor-service:
    network_mode: host
    environment:
      - SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/${DB_NAME}
      - SPRING_DATASOURCE_USERNAME=${DB_USER}
      - SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD}
      - SPRING_RABBITMQ_HOST=localhost
      - SPRING_RABBITMQ_USERNAME=${RABBITMQ_USERNAME}
      - SPRING_RABBITMQ_PASSWORD=${RABBITMQ_PASSWORD}
```

This allows the container to access localhost services directly.

**Solution 2: Get Docker Bridge Gateway IP**

```bash
# Get Docker bridge gateway
DOCKER_GATEWAY=$(docker network inspect bridge | grep '"Gateway"' | head -1 | sed 's/.*"Gateway": "\([^"]*\)".*/\1/')
echo "Docker Gateway: $DOCKER_GATEWAY"

# Use in docker-compose.dockerhub.yml
# - SPRING_DATASOURCE_URL=jdbc:postgresql://${DOCKER_GATEWAY}:5432/${DB_NAME}
```

### PostgreSQL Configuration for Docker

Allow Docker containers to connect to local PostgreSQL:

```bash
# Allow connections from Docker networks
sudo -u postgres psql -c "ALTER SYSTEM SET listen_addresses = '*'"
sudo systemctl restart postgresql

# Update pg_hba.conf
echo "host    all    all    172.17.0.0/16    md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
sudo systemctl restart postgresql
```

## Build from Source

### Requirements

- Java 21+
- Maven 3.9+
- Docker
- Git

### Build Process

```bash
# Clone repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Build all modules
./mvnw clean package

# Build specific module
./mvnw clean package -pl cicd-cli

# Install to local Maven repository
./mvnw clean install
```

### Development Setup

```bash
# Install development dependencies
./mvnw clean install

# Run in development mode with hot reload
./mvnw spring-boot:run -pl cicd-pipeline-service
```

## Environment-Specific Configurations

### Local Development

```bash
# Use H2 in-memory database for testing
export SPRING_PROFILES_ACTIVE=dev,test

# Enable debug logging
export LOGGING_LEVEL_COM_COMPANY_CICD=DEBUG
```

### Production

```bash
# Use external PostgreSQL
export SPRING_DATASOURCE_URL=jdbc:postgresql://prod-db:5432/cicd_db
export SPRING_DATASOURCE_USERNAME=prod_user
export SPRING_DATASOURCE_PASSWORD=secure_password

# Use external RabbitMQ
export SPRING_RABBITMQ_HOST=prod-rabbitmq.example.com
export SPRING_RABBITMQ_USERNAME=prod_user
export SPRING_RABBITMQ_PASSWORD=secure_password
```

## Build Issues on Linux/Ubuntu

### Maven Clean Permission Issues

If you encounter "Failed to delete" errors during `mvn clean`:

```bash
# Check file ownership
ls -la */target/

# Fix ownership if files were created with sudo
sudo chown -R $USER:$USER .

# Fix permissions
chmod -R 755 .

# Remove target directories manually
rm -rf */target/

# Retry the build
./mvnw clean install -DskipTests
```

### Docker Compose Python Errors

If `docker-compose` fails with Python errors:

```bash
# Install python3-distutils for Python 3.12+ compatibility
sudo apt install -y python3-distutils

# Verify docker-compose works
docker-compose --version

# Alternative: Use modern docker compose syntax
docker compose --version
docker compose up job-executor-service
```

### Java Version Issues

```bash
# Check Java version
java -version
javac -version

# If wrong Java version, update alternatives
sudo update-alternatives --config java
sudo update-alternatives --config javac

# Check JAVA_HOME
echo $JAVA_HOME
```

## Performance Tuning

### PostgreSQL Performance

```sql
-- Increase connection pool
ALTER SYSTEM SET max_connections = 200;
ALTER SYSTEM SET shared_buffers = '256MB';
ALTER SYSTEM SET effective_cache_size = '1GB';
```

### RabbitMQ Performance

```bash
# Configure memory limits
sudo rabbitmqctl set_vm_memory_high_watermark 0.4

# Enable performance metrics
sudo rabbitmq-plugins enable rabbitmq_prometheus
```

### Application Memory

```bash
# Set JVM options
export JAVA_OPTS="-Xms512m -Xmx2g -XX:+UseG1GC"

# Start with memory limits
java $JAVA_OPTS -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```

## Security Hardening

### Change Default Passwords

```bash
# PostgreSQL
psql -U postgres
ALTER USER cicd_user WITH PASSWORD 'secure_password';

# RabbitMQ
sudo rabbitmqctl change_password admin secure_password
```

### SSL/TLS Configuration

```bash
# Generate SSL certificate
openssl req -x509 -newkey rsa:4096 -nodes \
  -keyout server.key -out server.crt \
  -days 365 -subj "/CN=localhost"

# Configure PostgreSQL SSL
# Edit postgresql.conf: ssl = on
```

## Custom Docker Images

### Build Job Executor Image

```bash
cd cicd-job-executor-service
docker build -t my-cicd-job-executor:latest .

# Run with custom image
docker run -e SPRING_DATASOURCE_URL=... my-cicd-job-executor:latest
```

### Custom Pipeline Images

Modify pipeline YAML to use your images:

```yaml
compile:
  - image: "my-company/java:21"
  - script:
    - ./mvnw compile
```

## Monitoring and Observability

### Health Checks

```bash
# Service health
curl http://localhost:8080/actuator/health
curl http://localhost:8082/actuator/health

# Database health
curl http://localhost:8082/actuator/health | jq .components.db

# RabbitMQ health
curl http://localhost:8082/actuator/health | jq .components.rabbitmq
```

### Logging

```bash
# Enable debug logging
export LOGGING_LEVEL_COM_COMPANY_CICD=DEBUG

# View application logs
docker logs cicd-job-executor-service -f

# Or for local service
tail -f logs/pipeline-service.log
```

### Metrics

```bash
# View metrics
curl http://localhost:8080/actuator/metrics
curl http://localhost:8082/actuator/metrics

# Export metrics
curl http://localhost:8080/actuator/prometheus
```

## Backup and Recovery

### Database Backup

```bash
# Backup database
pg_dump -U cicd_user -d cicd_db > backup_$(date +%Y%m%d).sql

# Restore database
psql -U cicd_user -d cicd_db < backup_20240101.sql
```

### Application Backup

```bash
# Backup configuration
tar -czf config-backup.tar.gz .env docker-compose.dockerhub.yml

# Backup logs
tar -czf logs-backup.tar.gz logs/
```

## Load Testing

### Parallel Pipeline Execution

```bash
# Run multiple pipelines
for i in {1..10}; do
  cicd run --name "Load Test Pipeline $i" &
done
wait
```

### Resource Monitoring

```bash
# Monitor Docker resources
docker stats

# Monitor system resources
htop

# Monitor PostgreSQL
sudo -u postgres psql -c "SELECT * FROM pg_stat_activity;"
```

## Next Steps

- [GETTING_STARTED.md](GETTING_STARTED.md) - Basic usage
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Debug issues
- [TESTING.md](TESTING.md) - Run system tests

