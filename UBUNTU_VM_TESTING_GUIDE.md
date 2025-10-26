# Ubuntu VM Testing Guide for CI/CD System

This comprehensive guide provides step-by-step instructions for testing the CI/CD system on the latest Ubuntu VM. This document covers software installation, building, testing, code coverage, and static analysis for all project components.

**⚠️ Important for VM Users**: This guide includes specific solutions for common VM issues including Docker networking problems (`host.docker.internal` not working) and PostgreSQL connection issues that affect UTM, VirtualBox, VMware, and cloud VMs.

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Required Software Installation](#required-software-installation)
3. [Project Setup](#project-setup)
4. [Building All Components](#building-all-components)
5. [Starting CI/CD Services](#starting-cicd-services)
6. [Running Tests](#running-tests)
7. [Code Coverage Analysis](#code-coverage-analysis)
8. [Static Analysis and Style Checks](#static-analysis-and-style-checks)
9. [Issue Reporting](#issue-reporting)
10. [Troubleshooting](#troubleshooting)

## Prerequisites

- **Operating System**: Ubuntu 22.04 LTS or later
- **Memory**: Minimum 4GB RAM (8GB recommended)
- **Storage**: Minimum 10GB free disk space
- **Network**: Internet connection for downloading dependencies
- **User**: Non-root user with sudo privileges

## Required Software Installation

### 1. Update System Packages

```bash
# Update package list and upgrade existing packages
sudo apt update && sudo apt upgrade -y

# Install essential build tools
sudo apt install -y build-essential curl wget git unzip software-properties-common
```

### 2. Install Java 21

```bash
# Add OpenJDK repository
sudo apt install -y openjdk-21-jdk

# Verify Java installation
java -version
javac -version

# Auto-detect and set JAVA_HOME environment variable
JAVA_PATH=$(update-alternatives --list java | head -n 1 | sed 's|/bin/java||')
echo "Detected Java path: $JAVA_PATH"
echo "export JAVA_HOME=$JAVA_PATH" >> ~/.bashrc
echo 'export PATH=$JAVA_HOME/bin:$PATH' >> ~/.bashrc
source ~/.bashrc

# Verify JAVA_HOME is set correctly
echo "JAVA_HOME is set to: $JAVA_HOME"
```

**Expected Output:**
```
openjdk version "21.0.x" 2024-xx-xx
OpenJDK Runtime Environment (build 21.0.x+x-Ubuntu-x)
OpenJDK 64-Bit Server VM (build 21.0.x+x-Ubuntu-x, mixed mode, sharing)
```

### 3. Install Maven 3.9+

```bash
# Install Maven
sudo apt install -y maven

# Verify Maven installation
mvn -version

# Set Maven environment variables
echo 'export MAVEN_HOME=/usr/share/maven' >> ~/.bashrc
echo 'export PATH=$MAVEN_HOME/bin:$PATH' >> ~/.bashrc
source ~/.bashrc
```

**Expected Output:**
```
Apache Maven 3.9.x (xxxxx)
Maven home: /usr/share/maven
Java version: 21.0.x, vendor: Eclipse Adoptium
```

### 4. Install Docker

```bash
# Remove old Docker versions
sudo apt remove -y docker docker-engine docker.io containerd runc

# Install prerequisites
sudo apt install -y ca-certificates curl gnupg lsb-release

# Add Docker's official GPG key
sudo mkdir -p /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg

# Add Docker repository
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(lsb_release -cs) stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

# Install Docker Engine
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# Add user to docker group
sudo usermod -aG docker $USER

# Start and enable Docker service
sudo systemctl start docker
sudo systemctl enable docker

# Verify Docker installation
docker --version
docker compose version

# Apply group changes immediately (alternative to logging out)
newgrp docker

# Or log out and back in for group changes to take effect
# logout
```

**Expected Output:**
```
Docker version 24.x.x, build xxxxx
Docker Compose version v2.x.x
```

### 5. Install PostgreSQL

```bash
# Install PostgreSQL
sudo apt install -y postgresql postgresql-contrib

# Start and enable PostgreSQL service
sudo systemctl start postgresql
sudo systemctl enable postgresql

# Verify PostgreSQL installation
sudo -u postgres psql -c "SELECT version();"

# Create database and user for CI/CD system with proper permissions
sudo -u postgres psql << EOF
CREATE DATABASE cicd_db;
CREATE USER cicd_user WITH PASSWORD 'cicd_password' CREATEDB CREATEROLE;
GRANT ALL PRIVILEGES ON DATABASE cicd_db TO cicd_user;

-- Connect to the cicd_db database
\c cicd_db

-- Grant all privileges on the public schema
GRANT ALL PRIVILEGES ON SCHEMA public TO cicd_user;

-- Grant all privileges on all existing tables
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO cicd_user;

-- Grant all privileges on all existing sequences
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO cicd_user;

-- Set default privileges for future objects
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO cicd_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO cicd_user;

-- Show user permissions
\du cicd_user

\q
EOF

# Test database connection
psql -U cicd_user -d cicd_db -c "SELECT 'Database connection successful' as status;"
```

**Expected Output:**
```
PostgreSQL 14.x on x86_64-pc-linux-gnu, compiled by gcc (Ubuntu x.x.x-x) x.x.x, 64-bit
```

### 6. Install RabbitMQ

```bash
# Install Erlang (required for RabbitMQ)
sudo apt install -y erlang

# Add RabbitMQ repository
curl -1sLf "https://keys.openpgp.org/vks/v1/by-fingerprint/0A9AF2115F4687BD29803A206B73A36E6026DFCA" | sudo gpg --dearmor | sudo tee /usr/share/keyrings/com.rabbitmq.team.gpg > /dev/null

echo "deb [signed-by=/usr/share/keyrings/com.rabbitmq.team.gpg] https://ppa1.novemberain.com/rabbitmq/rabbitmq-server/deb/ubuntu $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/rabbitmq.list

# Install RabbitMQ
sudo apt update
sudo apt install -y rabbitmq-server

# Start and enable RabbitMQ service
sudo systemctl start rabbitmq-server
sudo systemctl enable rabbitmq-server

# Enable management plugin
sudo rabbitmq-plugins enable rabbitmq_management

# Create admin user
sudo rabbitmqctl add_user admin admin
sudo rabbitmqctl set_user_tags admin administrator
sudo rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"

# Verify RabbitMQ installation
sudo rabbitmqctl status
```

**Expected Output:**
```
Status of node rabbit@hostname ...
[{pid,xxxxx},
 {running_applications,[{rabbit,"RabbitMQ","3.x.x"}]},
 ...]
```

### 7. Install BATS (Bash Automated Testing System)

```bash
# Install BATS for running integration tests
sudo apt install -y bats

# Verify BATS installation
bats --version
```

**Expected Output:**
```
Bats x.x.x
```

### 8. Install Additional Tools

```bash
# Install additional useful tools
sudo apt install -y jq tree htop net-tools

# Install development tools
sudo apt install -y vim nano

# Install Git (if not already installed)
sudo apt install -y git
```

## Project Setup

### 1. Clone the Repository

```bash
# Clone the project repository
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Verify repository structure
ls -la
```

**Expected Structure:**
```
tb-cicd/
├── cicd-cli/
├── cicd-common/
├── cicd-database/
├── cicd-job-executor-service/
├── cicd-pipeline-service/
├── pom.xml
├── README.md
├── TESTING_GUIDE.md
└── ...
```

### 2. Set Environment Variables

```bash
# Create environment file
cat > .env << 'EOF'
# Database Configuration
DB_HOST=localhost
DB_PORT=5432
DB_NAME=cicd_db
DB_USER=cicd_user
DB_PASSWORD=cicd_password
DB_URL=jdbc:postgresql://localhost:5432/cicd_db
DB_USERNAME=cicd_user

# RabbitMQ Configuration
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=admin
RABBITMQ_PASSWORD=admin
RABBITMQ_VIRTUAL_HOST=/

# Application Configuration
SPRING_PROFILES_ACTIVE=local
EOF

# Load environment variables
source .env
```

### 3. Verify Prerequisites

```bash
# Create verification script
cat > verify-prerequisites.sh << 'EOF'
#!/bin/bash

echo "=== Prerequisites Verification ==="
echo

# Check Java
echo "Java Version:"
java -version
echo

# Check Maven
echo "Maven Version:"
mvn -version
echo

# Check Docker
echo "Docker Version:"
docker --version
echo

# Check PostgreSQL
echo "PostgreSQL Status:"
sudo systemctl status postgresql --no-pager
echo

# Check RabbitMQ
echo "RabbitMQ Status:"
sudo systemctl status rabbitmq-server --no-pager
echo

# Check BATS
echo "BATS Version:"
bats --version
echo

# Check Git
echo "Git Version:"
git --version
echo

echo "=== Prerequisites Check Complete ==="
EOF

chmod +x verify-prerequisites.sh
./verify-prerequisites.sh
```

## Building All Components

### 1. Clean Build Process

```bash
# Navigate to project root
cd tb-cicd

# Clean previous builds
./mvnw clean

# Build all components with tests
./mvnw clean compile

# Install all components to local Maven repository (required for dependencies)
./mvnw clean install -DskipTests

# Package all components (alternative to install)
./mvnw clean package -DskipTests

# Verify build artifacts
find . -name "*.jar" -type f | grep -E "(cicd-cli|cicd-common|cicd-database|cicd-pipeline-service|cicd-job-executor-service)"
```

**Expected Output:**
```
[INFO] Scanning for projects...
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Build Order:
[INFO] 
[INFO] CI/CD System                                                     [pom]
[INFO] cicd-common                                                      [jar]
[INFO] cicd-database                                                    [jar]
[INFO] cicd-cli                                                         [jar]
[INFO] cicd-pipeline-service                                            [jar]
[INFO] cicd-job-executor-service                                        [jar]
[INFO] ------------------------------------------------------------------------
[INFO] Building CI/CD System 1.0.0-SNAPSHOT                            [1/6]
[INFO] ------------------------------------------------------------------------
...
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Summary for CI/CD System 1.0.0-SNAPSHOT:
[INFO] ------------------------------------------------------------------------
[INFO] cicd-common ................................... SUCCESS [  X.XXX s]
[INFO] cicd-database ................................. SUCCESS [  X.XXX s]
[INFO] cicd-cli ...................................... SUCCESS [  X.XXX s]
[INFO] cicd-pipeline-service ......................... SUCCESS [  X.XXX s]
[INFO] cicd-job-executor-service ..................... SUCCESS [  X.XXX s]
[INFO] CI/CD System .................................. SUCCESS [  X.XXX s]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### 2. Build Individual Components

```bash
# Build common module
./mvnw clean install -pl cicd-common -DskipTests

# Build database module
./mvnw clean install -pl cicd-database -DskipTests

# Build CLI module
./mvnw clean install -pl cicd-cli -DskipTests

# Build pipeline service
./mvnw clean install -pl cicd-pipeline-service -DskipTests

# Build job executor service
./mvnw clean install -pl cicd-job-executor-service -DskipTests
```

### 3. Build with Dependencies

```bash
# Build with dependency resolution
./mvnw clean install -DskipTests -Dmaven.test.skip=true

# Verify all JAR files are created
ls -la */target/*.jar
```

## Starting CI/CD Services

Before running integration tests, you need to start the CI/CD services. The integration tests require the Pipeline Service and Job Executor Service to be running.

### 1. Start Required Services

#### Start PostgreSQL and RabbitMQ (if not already running)
```bash
# Start PostgreSQL
sudo systemctl start postgresql
sudo systemctl status postgresql

# Start RabbitMQ
sudo systemctl start rabbitmq-server
sudo systemctl status rabbitmq-server

# Start Docker (if not already running)
sudo systemctl start docker
sudo systemctl status docker
```

#### Start Pipeline Service
```bash
# Navigate to pipeline service directory
cd cicd-pipeline-service

# Start the Pipeline Service
java -jar target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar

# Or run with Maven (for development)
mvn spring-boot:run
```

**Expected Output:**
```
Started PipelineServiceApplication in X.XXX seconds (JVM running for X.XXX)
```

#### Start Job Executor Service
```bash
# Run with Docker Compose (recommended)
docker compose up job-executor-service
```

**Expected Output:**
```
Started JobExecutorServiceApplication in X.XXX seconds (JVM running for X.XXX)
```

### 2. Verify Services are Running

```bash
# Check Pipeline Service (should be running on port 8080)
curl -s http://localhost:8080/actuator/health || echo "Pipeline Service not responding"

# Check Job Executor Service (should be running on port 8082)
curl -s http://localhost:8082/actuator/health || echo "Job Executor Service not responding"

# Check PostgreSQL
psql -U cicd_user -d cicd_db -c "SELECT 'PostgreSQL is running' as status;"

# Check RabbitMQ
sudo rabbitmqctl status
```

### 3. Service Architecture

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│ Pipeline Service│    │ Job Executor    │    │ PostgreSQL      │
│ Port: 8080      │◄──►│ Service         │◄──►│ Port: 5432      │
│                 │    │ Port: 8082      │    │                 │
└─────────────────┘    └─────────────────┘    └─────────────────┘
         │                       │
         │                       │
         ▼                       ▼
┌─────────────────┐    ┌─────────────────┐
│ RabbitMQ        │    │ Docker          │
│ Port: 5672      │    │ (for containers)│
│ Management: 15672│    │                 │
└─────────────────┘    └─────────────────┘
```

### 4. Running Services in Background

If you want to run services in the background:

```bash
# Start Pipeline Service in background
cd cicd-pipeline-service
nohup java -jar target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar > pipeline-service.log 2>&1 &

# Start Job Executor Service in background
cd ../cicd-job-executor-service
nohup java -jar target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar > job-executor-service.log 2>&1 &

# Check if services are running
ps aux | grep java
```

### 5. Stop Services

```bash
# Stop Pipeline Service
pkill -f "cicd-pipeline-service"

# Stop Job Executor Service
pkill -f "cicd-job-executor-service"

# Or stop Docker Compose services
docker compose down
```

## Running Tests

### 1. Unit Tests

```bash
# Run all unit tests
./mvnw test

# Run tests for specific modules
./mvnw test -pl cicd-common
./mvnw test -pl cicd-database
./mvnw test -pl cicd-cli
./mvnw test -pl cicd-pipeline-service
./mvnw test -pl cicd-job-executor-service
```

**Expected Output:**
```
[INFO] Scanning for projects...
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Build Order:
[INFO] 
[INFO] CI/CD System                                                     [pom]
[INFO] cicd-common                                                      [jar]
[INFO] cicd-database                                                    [jar]
[INFO] cicd-cli                                                         [jar]
[INFO] cicd-pipeline-service                                            [jar]
[INFO] cicd-job-executor-service                                        [jar]
[INFO] ------------------------------------------------------------------------
...
[INFO] Tests run: XX, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### 2. Integration Tests

**⚠️ Important**: Integration tests require the CI/CD services to be running. Make sure you have started the Pipeline Service and Job Executor Service before running integration tests.

```bash
# First, start the required services (see "Starting CI/CD Services" section above)
# Then run integration tests
./mvnw verify -Pintegration-tests

# If integration tests fail due to service issues, try running them individually
./mvnw test -Dtest=*IntegrationTest -pl cicd-pipeline-service
./mvnw test -Dtest=*IntegrationTest -pl cicd-job-executor-service

# Alternative: Skip problematic integration tests
./mvnw verify -Pintegration-tests -DskipITs=true
```

### 3. BATS Integration Tests

```bash
# Run BATS tests
./run-bats-tests.sh

# Run individual BATS test files
bats tests/bats/cli.bats
bats tests/bats/verify.bats
bats tests/bats/dryrun.bats
bats tests/bats/report.bats
```

**Expected Output:**
```
========================================
BATS Unit Tests Runner
========================================

Setting up Bats test environment...
Environment setup complete

Running BATS unit tests (cli, verify, dryrun)...
Note: Skipping 'run' command integration tests (require services)

 ✓ CLI help command works
 ✓ CLI version command works
 ✓ CLI verify command validates pipeline
 ✓ CLI dryrun command shows execution plan
 ...

========================================
All unit tests passed! ✓
========================================
```

### 4. End-to-End Tests

```bash
# Run comprehensive E2E tests
./tests/run-e2e-tests.sh

# Run specific E2E test components
mvn test -Dtest=EndToEndIntegrationTest -pl cicd-pipeline-service
mvn test -Dtest=SystemFlowIntegrationTest -pl cicd-job-executor-service
```

## Code Coverage Analysis

### 1. Generate Coverage Reports

```bash
# Generate coverage reports for all modules
./mvnw clean verify -Pcoverage-report

# Generate coverage for specific modules
./mvnw clean test jacoco:report -pl cicd-common
./mvnw clean test jacoco:report -pl cicd-database
./mvnw clean test jacoco:report -pl cicd-cli
./mvnw clean test jacoco:report -pl cicd-pipeline-service
./mvnw clean test jacoco:report -pl cicd-job-executor-service
```

### 2. View Coverage Reports

```bash
# Find coverage report locations
find . -name "jacoco" -type d
find . -name "index.html" -path "*/jacoco/*"

# Open coverage reports in browser (if GUI available)
# Or view coverage summary
find . -name "jacoco.csv" -exec cat {} \;

# Generate aggregated coverage report
./mvnw jacoco:report-aggregate
```

**Expected Coverage Report Locations:**
```
cicd-common/target/site/jacoco/index.html
cicd-database/target/site/jacoco/index.html
cicd-cli/target/site/jacoco/index.html
cicd-pipeline-service/target/site/jacoco/index.html
cicd-job-executor-service/target/site/jacoco/index.html
target/site/jacoco-aggregate/index.html
```

### 3. Coverage Threshold Verification

```bash
# Check if coverage meets minimum thresholds
./mvnw jacoco:check

# View coverage summary
echo "=== Coverage Summary ==="
for module in cicd-common cicd-database cicd-cli cicd-pipeline-service cicd-job-executor-service; do
    if [ -f "$module/target/site/jacoco/jacoco.csv" ]; then
        echo "Module: $module"
        tail -n +2 "$module/target/site/jacoco/jacoco.csv" | awk -F',' '{sum+=$4; count++} END {print "Average Coverage: " sum/count "%"}'
    fi
done
```

**Expected Output:**
```
[INFO] --- jacoco-maven-plugin:0.8.10:check (default) @ cicd-system ---
[INFO] All coverage checks have passed.
```

## Static Analysis and Style Checks

### 1. Checkstyle Analysis

```bash
# Run Checkstyle on all modules
./mvnw checkstyle:check

# Run Checkstyle on specific modules
./mvnw checkstyle:check -pl cicd-common
./mvnw checkstyle:check -pl cicd-database
./mvnw checkstyle:check -pl cicd-cli
./mvnw checkstyle:check -pl cicd-pipeline-service
./mvnw checkstyle:check -pl cicd-job-executor-service
```

**Expected Output:**
```
[INFO] --- maven-checkstyle-plugin:3.3.0:check (checkstyle) @ cicd-common ---
[INFO] Starting audit...
Audit done.
[INFO] You have 0 Checkstyle violations.
```

### 2. SpotBugs Static Analysis

```bash
# Run SpotBugs analysis on all modules
./mvnw spotbugs:check

# Run SpotBugs on specific modules
./mvnw spotbugs:check -pl cicd-common
./mvnw spotbugs:check -pl cicd-database
./mvnw spotbugs:check -pl cicd-cli
./mvnw spotbugs:check -pl cicd-pipeline-service
./mvnw spotbugs:check -pl cicd-job-executor-service
```

**Expected Output:**
```
[INFO] --- spotbugs-maven-plugin:4.7.3.5:check (default) @ cicd-common ---
[INFO] BugInstance size is 0
[INFO] Error size is 0
[INFO] No errors/warnings found
```

### 3. View Static Analysis Reports

```bash
# Find Checkstyle reports
find . -name "checkstyle-result.xml" -exec ls -la {} \;

# Find SpotBugs reports
find . -name "spotbugsXml.xml" -exec ls -la {} \;

# View Checkstyle violations (if any)
find . -name "checkstyle-result.xml" -exec grep -l "error" {} \;

# View SpotBugs findings (if any)
find . -name "spotbugsXml.xml" -exec grep -l "BugInstance" {} \;
```

### 4. Generate HTML Reports

```bash
# Generate Checkstyle HTML reports
./mvnw checkstyle:checkstyle

# Generate SpotBugs HTML reports
./mvnw spotbugs:gui

# Find generated HTML reports
find . -name "checkstyle.html" -o -name "spotbugs.html"
```

## Issue Reporting

### 1. Build Issues

If any build fails, report the following information:

```bash
# Capture build failure details
echo "=== Build Failure Report ===" > build-failure-report.txt
echo "Date: $(date)" >> build-failure-report.txt
echo "OS: $(lsb_release -a)" >> build-failure-report.txt
echo "Java Version: $(java -version 2>&1)" >> build-failure-report.txt
echo "Maven Version: $(mvn -version)" >> build-failure-report.txt
echo "Docker Version: $(docker --version)" >> build-failure-report.txt
echo "" >> build-failure-report.txt
echo "Build Command: ./mvnw clean package" >> build-failure-report.txt
echo "Error Output:" >> build-failure-report.txt
./mvnw clean package 2>&1 | tee -a build-failure-report.txt
```

### 2. Test Failure Issues

If any tests fail, report the following information:

```bash
# Capture test failure details
echo "=== Test Failure Report ===" > test-failure-report.txt
echo "Date: $(date)" >> test-failure-report.txt
echo "Failed Test Command: ./mvnw test" >> test-failure-report.txt
echo "Error Output:" >> test-failure-report.txt
./mvnw test 2>&1 | tee -a test-failure-report.txt
```

### 3. Coverage Issues

If coverage reports cannot be generated:

```bash
# Capture coverage failure details
echo "=== Coverage Failure Report ===" > coverage-failure-report.txt
echo "Date: $(date)" >> coverage-failure-report.txt
echo "Coverage Command: ./mvnw clean verify -Pcoverage-report" >> coverage-failure-report.txt
echo "Error Output:" >> coverage-failure-report.txt
./mvnw clean verify -Pcoverage-report 2>&1 | tee -a coverage-failure-report.txt
```

### 4. Static Analysis Issues

If static analysis reports cannot be generated:

```bash
# Capture static analysis failure details
echo "=== Static Analysis Failure Report ===" > static-analysis-failure-report.txt
echo "Date: $(date)" >> static-analysis-failure-report.txt
echo "Checkstyle Command: ./mvnw checkstyle:check" >> static-analysis-failure-report.txt
echo "SpotBugs Command: ./mvnw spotbugs:check" >> static-analysis-failure-report.txt
echo "Error Output:" >> static-analysis-failure-report.txt
./mvnw checkstyle:check 2>&1 | tee -a static-analysis-failure-report.txt
./mvnw spotbugs:check 2>&1 | tee -a static-analysis-failure-report.txt
```

## Troubleshooting

### 1. Common Build Issues

#### Java Version Issues
```bash
# Check Java version
java -version
javac -version

# If wrong Java version, update alternatives
sudo update-alternatives --config java
sudo update-alternatives --config javac
```

#### Maven Issues
```bash
# Clear Maven cache
rm -rf ~/.m2/repository

# Rebuild with clean cache
./mvnw clean package -U
```

#### Maven Clean Permission Issues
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

**Alternative solutions:**
```bash
# Skip clean phase if permission issues persist
./mvnw install -DskipTests

# Or clean with elevated permissions
sudo ./mvnw clean
./mvnw install -DskipTests
```

#### Docker Issues
```bash
# Check Docker status
sudo systemctl status docker

# Restart Docker if needed
sudo systemctl restart docker

# Check Docker group membership
groups $USER

# If not in docker group, add user and apply changes
sudo usermod -aG docker $USER
newgrp docker
```

#### Docker Compose Issues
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

#### Docker Database Connection Issues
If services fail to connect to PostgreSQL with "UnknownHostException: host.docker.internal":

**Root Cause:** The `docker-compose.yml` uses `host.docker.internal` which doesn't work in Ubuntu VMs (only works in Docker Desktop on macOS/Windows).

**Solutions:**

```bash
# Method 1: Create Linux-compatible docker-compose.yml (recommended)
# Backup original compose file
cp docker-compose.yml docker-compose.yml.backup

# Create Linux-compatible version
cat > docker-compose.yml << 'EOF'
# Docker Compose configuration for CI/CD Pipeline Management System
# Linux VM compatible version (replaces host.docker.internal with localhost)

services:
  job-executor-service:
    build:
      context: ./cicd-job-executor-service
      dockerfile: Dockerfile
    container_name: cicd-job-executor-service
    ports:
      - "${JOB_EXECUTOR_SERVICE_PORT:-8082}:8082"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DOCKER_HOST=unix:///var/run/docker.sock
      - LOGGING_LEVEL_COM_COMPANY_CICD=${LOG_LEVEL_CICD:-DEBUG}
      - TZ=${TZ:-UTC}
      # Database connection (Local PostgreSQL) - Linux compatible
      - SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/${DB_NAME:-cicd_db}
      - SPRING_DATASOURCE_USERNAME=${DB_USER:-cicd_user}
      - SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD:-cicd_password}
      # RabbitMQ connection (local installation) - Linux compatible
      - SPRING_RABBITMQ_HOST=localhost
      - SPRING_RABBITMQ_PORT=${RABBITMQ_PORT:-5672}
      - SPRING_RABBITMQ_USERNAME=${RABBITMQ_USERNAME:-admin}
      - SPRING_RABBITMQ_PASSWORD=${RABBITMQ_PASSWORD:-admin}
    volumes:
      # Mount Docker socket for container management
      - /var/run/docker.sock:/var/run/docker.sock
    network_mode: host
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8082/job-executor/api/jobs/health"]
      interval: 30s
      timeout: 10s
      retries: 3
      start_period: 40s
EOF

# Run with Linux-compatible configuration
docker compose up job-executor-service

# Method 2: Override environment variables
docker compose up job-executor-service -e SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cicd_db -e SPRING_RABBITMQ_HOST=localhost

# Method 3: Configure PostgreSQL to accept Docker connections
# First, ensure Docker permissions are set up
sudo usermod -aG docker $USER
newgrp docker

# Configure PostgreSQL to accept connections from Docker networks
sudo -u postgres psql -c "ALTER SYSTEM SET listen_addresses = '*'"
sudo -u postgres psql -c "ALTER SYSTEM SET port = 5432"

# Find the actual Docker bridge gateway IP dynamically
DOCKER_GATEWAY=$(docker network inspect bridge | grep '"Gateway"' | head -1 | sed 's/.*"Gateway": "\([^"]*\)".*/\1/')
echo "Detected Docker gateway: $DOCKER_GATEWAY"

# Fallback if Docker command fails
if [ -z "$DOCKER_GATEWAY" ]; then
    echo "Docker gateway detection failed, using common defaults"
    DOCKER_GATEWAY="172.17.0.1"
fi

# Configure pg_hba.conf to allow connections from VM IP and Docker networks
# Get VM's IP address
VM_IP=$(hostname -I | awk '{print $1}')
echo "VM IP address: $VM_IP"

# Allow VM IP and common Docker network ranges
echo "host    all             all             $VM_IP/32             md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
echo "host    all             all             172.16.0.0/12         md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
echo "host    all             all             172.17.0.0/16         md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
echo "host    all             all             172.18.0.0/16         md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
echo "host    all             all             172.19.0.0/16         md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
echo "host    all             all             172.20.0.0/16         md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
echo "host    all             all             192.168.0.0/16       md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf

# Restart PostgreSQL to apply changes
sudo systemctl restart postgresql

# Create a Linux-compatible docker-compose override with detected gateway
cat > docker-compose.override.yml << EOF
services:
  job-executor-service:
    environment:
      - SPRING_DATASOURCE_URL=jdbc:postgresql://$DOCKER_GATEWAY:5432/cicd_db
      - SPRING_RABBITMQ_HOST=$DOCKER_GATEWAY
EOF

# Method 4: Run service directly without Docker
cd cicd-job-executor-service
java -jar target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar
```

**Verification:**
```bash
# Check if PostgreSQL is running
sudo systemctl status postgresql

# Test PostgreSQL connection from host
psql -U cicd_user -d cicd_db -c "SELECT 'PostgreSQL is accessible' as status;"

# Check PostgreSQL configuration
sudo -u postgres psql -c "SHOW listen_addresses;"

# Check Docker network configuration
docker network ls
docker network inspect bridge | grep Gateway

# Check pg_hba.conf entries
sudo cat /etc/postgresql/*/main/pg_hba.conf | grep "172."

# Test connection from Docker container (if possible)
docker run --rm postgres:15 psql -h host.docker.internal -U cicd_user -d cicd_db -c "SELECT 'Docker connection works' as status;" || echo "Docker connection test failed (expected on Linux)"
```

### 2. Database Connection Issues

```bash
# Check PostgreSQL status
sudo systemctl status postgresql

# Test database connection
sudo -u postgres psql -c "SELECT version();"

# Check database exists
sudo -u postgres psql -c "\l" | grep cicd_db
```

### 3. RabbitMQ Issues

```bash
# Check RabbitMQ status
sudo systemctl status rabbitmq-server

# Check RabbitMQ logs
sudo journalctl -u rabbitmq-server -f

# Reset RabbitMQ if needed
sudo rabbitmqctl stop_app
sudo rabbitmqctl reset
sudo rabbitmqctl start_app
```

### 4. Memory Issues

```bash
# Check available memory
free -h

# Check swap usage
swapon -s

# If low memory, create swap file
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
```

### 5. Port Conflicts

```bash
# Check port usage
sudo netstat -tlnp | grep -E ":(5432|5672|8080|8082|15672)"

# Kill processes using ports if needed
sudo fuser -k 5432/tcp
sudo fuser -k 5672/tcp
sudo fuser -k 8080/tcp
sudo fuser -k 8082/tcp
sudo fuser -k 15672/tcp
```

## Success Criteria

### ✅ Software Installation
- [ ] Java 21 installed and configured
- [ ] Maven 3.9+ installed and configured
- [ ] Docker installed and user added to docker group
- [ ] PostgreSQL installed and database created
- [ ] RabbitMQ installed and configured
- [ ] BATS installed for integration testing

### ✅ Build Success
- [ ] All modules compile without errors
- [ ] All JAR files generated successfully
- [ ] No compilation warnings (or documented acceptable warnings)
- [ ] Build completes in reasonable time (< 10 minutes)

### ✅ Test Success
- [ ] All unit tests pass
- [ ] All integration tests pass
- [ ] BATS tests pass
- [ ] No flaky tests identified
- [ ] Test execution completes successfully

### ✅ Coverage Success
- [ ] Coverage reports generated for all modules
- [ ] Coverage reports accessible and readable
- [ ] Coverage meets minimum thresholds (35% line coverage)
- [ ] Coverage aggregation report generated

### ✅ Static Analysis Success
- [ ] Checkstyle analysis completes without errors
- [ ] SpotBugs analysis completes without errors
- [ ] Static analysis reports generated and accessible
- [ ] No critical violations found (or documented acceptable violations)

## Quick Reference Commands

```bash
# Complete testing workflow
cd tb-cicd
./mvnw clean verify -Pcoverage-report
./mvnw checkstyle:check
./mvnw spotbugs:check
./run-bats-tests.sh

# Individual component testing
./mvnw clean test -pl cicd-common
./mvnw clean test -pl cicd-database
./mvnw clean test -pl cicd-cli
./mvnw clean test -pl cicd-pipeline-service
./mvnw clean test -pl cicd-job-executor-service

# Coverage analysis
./mvnw jacoco:report-aggregate
find . -name "jacoco" -type d

# Static analysis
./mvnw checkstyle:checkstyle
./mvnw spotbugs:gui
```

## Support

If you encounter issues not covered in this guide:

1. Check the troubleshooting section above
2. Review the generated failure reports
3. Check system logs: `sudo journalctl -f`
4. Verify all services are running: `sudo systemctl status <service>`
5. Create an issue with the failure report details

For additional help, refer to:
- [Project README](README.md)
- [Testing Guide](TESTING_GUIDE.md)
- [Database Setup Guide](DATABASE_SETUP.md)
- [RabbitMQ Setup Guide](RABBITMQ_SETUP.md)
