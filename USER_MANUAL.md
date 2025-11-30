# User Manual - CI/CD Pipeline System

Complete guide to install and use the CI/CD Pipeline System from scratch.

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Installation - macOS](#installation---macos)
3. [Installation - Linux VM](#installation---linux-vm)
4. [Download and Install CLI](#download-and-install-cli)
5. [Deploy Services](#deploy-services)
6. [Set Up Port Forwarding (REQUIRED)](#set-up-port-forwarding-required)
7. [Test with Example Pipelines](#test-with-example-pipelines)
8. [Common Commands](#common-commands)
9. [Troubleshooting](#troubleshooting)

---

## Prerequisites

Before starting, ensure you have:
- **Internet connection**
- **Administrator/sudo access**
- **Git** (usually pre-installed)

---

## Installation - macOS

### Step 1: Install Homebrew (if not installed)

```bash
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"
```

### Step 2: Install Required Software

```bash
# Install Java 21, Docker, PostgreSQL, RabbitMQ, Minikube, kubectl, Maven
brew install openjdk@21 docker docker-compose postgresql@15 rabbitmq minikube kubectl maven

# Start PostgreSQL
brew services start postgresql@15

# Start RabbitMQ
brew services start rabbitmq

# Wait for services to start
sleep 5
```

**Note**: This project includes Maven Wrapper (`mvnw`), so Maven installation is optional. You can use `./mvnw` instead of `mvn`.

### Step 3: Configure PostgreSQL

```bash
# Create database and user
createdb cicd_db
psql -d cicd_db << EOF
CREATE USER cicd_user WITH PASSWORD 'cicd_password' CREATEDB CREATEROLE;
GRANT ALL PRIVILEGES ON DATABASE cicd_db TO cicd_user;
\c cicd_db
GRANT ALL PRIVILEGES ON SCHEMA public TO cicd_user;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO cicd_user;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO cicd_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO cicd_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO cicd_user;
EOF
```

### Step 4: Configure RabbitMQ

```bash
# Enable management plugin
rabbitmq-plugins enable rabbitmq_management

# Create admin user
rabbitmqctl add_user admin admin
rabbitmqctl set_user_tags admin administrator
rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
```

### Step 5: Verify Installation

```bash
java -version    # Should show Java 21
mvn --version    # Verify Maven (or use ./mvnw -version if using Maven Wrapper)
docker --version
psql --version
rabbitmqctl status
minikube version
kubectl version --client
```

✅ **macOS installation complete!**

---

## Installation - Linux VM

### Step 1: Update System

```bash
# Update package list
sudo apt update && sudo apt upgrade -y

# Install essential build tools
sudo apt install -y build-essential curl wget git unzip
```

### Step 2: Install Java 21 and Maven

```bash
# Install Java 21
sudo apt install -y openjdk-21-jdk

# Install Maven
sudo apt install -y maven

# Set JAVA_HOME
JAVA_PATH=$(update-alternatives --list java | head -n 1 | sed 's|/bin/java||')
echo "export JAVA_HOME=$JAVA_PATH" >> ~/.bashrc
echo 'export PATH=$JAVA_HOME/bin:$PATH' >> ~/.bashrc
source ~/.bashrc

# Verify
java -version
```

### Step 3: Install Docker

```bash
# Remove old versions
sudo apt remove -y docker docker-engine docker.io containerd runc

# Install prerequisites
sudo apt install -y ca-certificates curl gnupg lsb-release

# Add Docker's GPG key
sudo mkdir -p /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg

# Add Docker repository
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(lsb_release -cs) stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

# Install Docker
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# Add user to docker group
sudo usermod -aG docker $USER
newgrp docker

# Start Docker
sudo systemctl start docker
sudo systemctl enable docker

# Verify
docker --version
```

### Step 4: Install PostgreSQL

```bash
sudo apt install -y postgresql postgresql-contrib

# Start PostgreSQL
sudo systemctl start postgresql
sudo systemctl enable postgresql

# Create database and user
sudo -u postgres psql << EOF
CREATE DATABASE cicd_db;
CREATE USER cicd_user WITH PASSWORD 'cicd_password' CREATEDB CREATEROLE;
GRANT ALL PRIVILEGES ON DATABASE cicd_db TO cicd_user;
\c cicd_db
GRANT ALL PRIVILEGES ON SCHEMA public TO cicd_user;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO cicd_user;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO cicd_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO cicd_user;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO cicd_user;
EOF
```

### Step 5: Install RabbitMQ

```bash
# Add RabbitMQ repository
curl -1sLf "https://keys.openpgp.org/vks/v1/by-fingerprint/0A9AF2115F4687BD29803A206B73A36E6026DFCA" | sudo gpg --dearmor | sudo tee /usr/share/keyrings/com.rabbitmq.team.gpg > /dev/null
echo "deb [signed-by=/usr/share/keyrings/com.rabbitmq.team.gpg] https://ppa1.novemberain.com/rabbitmq/rabbitmq-erlang/ubuntu $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/rabbitmq.list
echo "deb [signed-by=/usr/share/keyrings/com.rabbitmq.team.gpg] https://ppa1.novemberain.com/rabbitmq/rabbitmq/ubuntu $(lsb_release -cs) main" | sudo tee -a /etc/apt/sources.list.d/rabbitmq.list

# Install RabbitMQ
sudo apt update
sudo apt install -y rabbitmq-server

# Start RabbitMQ
sudo systemctl start rabbitmq-server
sudo systemctl enable rabbitmq-server

# Configure
sudo rabbitmq-plugins enable rabbitmq_management
sudo rabbitmqctl add_user admin admin
sudo rabbitmqctl set_user_tags admin administrator
sudo rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
```

### Step 6: Install Minikube and kubectl

```bash
# Detect system architecture
ARCH=$(uname -m)
case $ARCH in
  x86_64) KUBECTL_ARCH="amd64"; MINIKUBE_ARCH="amd64" ;;
  aarch64|arm64) KUBECTL_ARCH="arm64"; MINIKUBE_ARCH="arm64" ;;
  *) echo "Unsupported architecture: $ARCH"; exit 1 ;;
esac

echo "Detected architecture: $ARCH, using $KUBECTL_ARCH binaries"

# Install kubectl
curl -LO "https://dl.k8s.io/release/$(curl -L -s https://dl.k8s.io/release/stable.txt)/bin/linux/${KUBECTL_ARCH}/kubectl"
sudo install -o root -g root -m 0755 kubectl /usr/local/bin/kubectl
rm kubectl

# Install Minikube
curl -LO "https://storage.googleapis.com/minikube/releases/latest/minikube-linux-${MINIKUBE_ARCH}"
sudo install "minikube-linux-${MINIKUBE_ARCH}" /usr/local/bin/minikube
rm "minikube-linux-${MINIKUBE_ARCH}"

# Verify
kubectl version --client
minikube version
```

### Step 7: Verify Installation

```bash
java -version
mvn --version    # Verify Maven (or use ./mvnw -version if using Maven Wrapper)
docker --version
psql --version
sudo rabbitmqctl status
kubectl version --client
minikube version
```

✅ **Linux VM installation complete!**

---

## Download and Install CLI

**Important**: This repository is **private**, so you need access to clone it.

We provide **two installation methods**:

- **Option A: Clone repo + Maven build** (Recommended - simpler for private repos)
- **Option B: Download from GitHub Releases** (Alternative - no build required)

---

## Option A: Clone Repo + Maven Build (Recommended)

This is the **easiest method** for private repositories. You just need to clone the repo and run the install script.

### Step 1: Clone the Repository

**Important**: This is a **private repository**, so you need authentication. Choose one method:

#### HTTPS with Personal Access Token (Recommended - Easier)

1. **Create a GitHub Personal Access Token:**
   - Go to GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)
   - Click "Generate new token (classic)"
   - Give it a name (e.g., "CI/CD Clone Access")
   - Select scope: **`repo`** (Full control of private repositories)
   - Click "Generate token"
   - **Copy the token** (you won't see it again!)

2. **Clone using HTTPS with token:**
   ```bash
   # Replace YOUR_TOKEN with your actual token
   git clone https://YOUR_TOKEN@github.com/CS7580-SEA-2025/tb-cicd.git
   cd tb-cicd
   ```

   **Or use username + token:**
   ```bash
   # Replace YOUR_USERNAME and YOUR_TOKEN with your actual values
   git clone https://YOUR_USERNAME:YOUR_TOKEN@github.com/CS7580-SEA-2025/tb-cicd.git
   cd tb-cicd
   ```


### Step 2: Install CLI

#### macOS Installation

```bash
# Run the install script (it will build and install automatically)
./install-macos.sh
```

The install script will:
1. ✅ Check Java installation
2. ✅ Build the project using Maven (`./mvnw clean package`)
3. ✅ Install the CLI to `~/.local/bin/cicd`
4. ✅ Add to PATH automatically

**If the install script fails**, you can manually create the CLI command:

```bash
# Build the project first
./mvnw clean install -DskipTests

# Get the project directory (run this from the project root)
PROJECT_DIR=$(pwd)

# Create the CLI command manually
mkdir -p ~/.local/bin
cat > ~/.local/bin/cicd << EOF
#!/bin/bash
exec java -jar "${PROJECT_DIR}/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar" "\$@"
EOF
chmod +x ~/.local/bin/cicd

# Add to PATH
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

**Or use a simple one-liner alias** (run from project root directory):
```bash
# Replace /path/to/tb-cicd with your actual project path
echo 'alias cicd="java -jar /path/to/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar"' >> ~/.zshrc && source ~/.zshrc
```

**Or even simpler - direct one-liner** (run from project root):
```bash
echo "alias cicd='java -jar $(pwd)/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar'" >> ~/.zshrc && source ~/.zshrc
```

#### Linux VM Installation

```bash
# Run the install script (it will build and install automatically)
sudo ./install.sh
```

The install script will:
1. ✅ Check Java installation
2. ✅ Build the project using Maven (`./mvnw clean package`)
3. ✅ Install the CLI to `/usr/local/bin/cicd`
4. ✅ Add to PATH automatically

**If the install script fails**, you can manually create the CLI command:

```bash
# Build the project first
./mvnw clean install -DskipTests

# Get the project directory (run this from the project root)
PROJECT_DIR=$(pwd)

# Create the CLI command manually (no sudo needed for user directory)
mkdir -p ~/.local/bin
cat > ~/.local/bin/cicd << EOF
#!/bin/bash
exec java -jar "${PROJECT_DIR}/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar" "\$@"
EOF
chmod +x ~/.local/bin/cicd

# Add to PATH
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc
source ~/.bashrc
```

**Or use a simple one-liner alias** (run from project root directory):
```bash
# Replace /path/to/tb-cicd with your actual project path
echo 'alias cicd="java -jar /path/to/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar"' >> ~/.bashrc && source ~/.bashrc
```

**Or even simpler - direct one-liner** (run from project root):
```bash
echo "alias cicd='java -jar $(pwd)/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar'" >> ~/.bashrc && source ~/.bashrc
```

**Verify installation:**
```bash
cicd --help
```

✅ **Done!** This method is simpler because you don't need to deal with GitHub API tokens or asset IDs.

---

## Option B: Download from GitHub Releases (Alternative)

If you prefer to download a pre-built JAR without building from source:

### Step 1: Download from GitHub Releases Page

1. **Go to the Releases page:**
   - Open: https://github.com/CS7580-SEA-2025/tb-cicd/releases
   - You'll need to be logged in to GitHub and have access to this private repository

2. **Find the latest release:**
   - Look for the latest release (e.g., `v0.2.0`)
   - Click on the release tag to view details

3. **Download the CLI archive:**
   - In the "Assets" section, find `cicd-cli-v0.2.0.tar.gz` (or the latest version)
   - Click to download the file
   - Save it to your Downloads folder or any convenient location

### Step 2: Extract and Install (macOS)

```bash
# Navigate to where you downloaded the file (e.g., ~/Downloads)
cd ~/Downloads

# Extract the archive
tar -xzf cicd-cli-v0.2.0.tar.gz

# Install
mkdir -p ~/.local/bin
mv cicd-cli.jar ~/.local/bin/
chmod +x ~/.local/bin/cicd-cli.jar

# Create wrapper script
cat > ~/.local/bin/cicd << 'EOF'
#!/bin/bash
exec java -jar ~/.local/bin/cicd-cli.jar "$@"
EOF
chmod +x ~/.local/bin/cicd

# Add to PATH
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc

# Verify
cicd --help
```

### Step 2: Extract and Install (Linux VM)

```bash
# Navigate to where you downloaded the file (e.g., ~/Downloads)
cd ~/Downloads

# Extract the archive
tar -xzf cicd-cli-v0.2.0.tar.gz

# Install
mkdir -p ~/.local/bin
mv cicd-cli.jar ~/.local/bin/
chmod +x ~/.local/bin/cicd-cli.jar

# Create wrapper script
cat > ~/.local/bin/cicd << 'EOF'
#!/bin/bash
exec java -jar ~/.local/bin/cicd-cli.jar "$@"
EOF
chmod +x ~/.local/bin/cicd

# Add to PATH
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc
source ~/.bashrc

# Verify
cicd --help
```

**Note:** Replace `v0.2.0` with the actual version you downloaded.

---

## Summary

**For private repositories, we recommend Option A (Clone + Build)** because:
- ✅ Simpler - no need to deal with GitHub API tokens
- ✅ Always gets the latest code
- ✅ Works with standard git clone
- ✅ Install script handles everything automatically

**Option B (Download from Releases)** is useful if:
- You don't want to build from source
- You want a specific release version
- You're not a developer and just need the CLI

✅ **CLI installation complete!**

---

## Deploy Services

### Option 1: Using Docker Hub Images (Recommended - Fastest)

This uses pre-built Docker images, no compilation needed!

```bash
# Clone the repository if you haven't done so
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Deploy to Kubernetes using Docker Hub images
make k8s-up-dockerhub

# Wait for services to be ready 
kubectl -n cicd get pods
```

**What this does:**
- Starts Minikube (if not running)
- Deploys pipeline-service and job-executor-service using Docker Hub images
- Sets up external services (PostgreSQL, RabbitMQ) connections
- Much faster than building images locally (3-5 minutes → 30 seconds)

**To stop services:**
```bash
make k8s-down
```

### Option 2: Using Local Image

```bash
# Clone the repository (you need access to this private repo)
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Deploy to Kubernetes using Docker Hub images
make k8s-up

# Wait for services to be ready 
kubectl -n cicd get pods
```

✅ **Services are now running!**

---

## Set Up Port Forwarding (REQUIRED)

**⚠️ IMPORTANT**: Port forwarding is **REQUIRED** for CLI access. The CLI runs on your local machine and needs to communicate with the Pipeline Service running in Kubernetes.

### Step 1: Start Port Forwarding

Open a **new terminal window** and keep it running:

```bash
# Port forward Pipeline Service (REQUIRED for CLI commands)
kubectl -n cicd port-forward svc/pipeline-service 8080:8080
```

**Important Notes:**
- **Keep this terminal window open** - Port forwarding must run continuously
- You should see: `Forwarding from 127.0.0.1:8080 -> 8080`
- **Without port forwarding, CLI commands will fail** (`cicd run`, `cicd status`, `cicd report`)

### Step 2: Verify Port Forwarding

In another terminal, test the connection:

```bash
# Test Pipeline Service health
curl http://localhost:8080/api/pipelines/health
```

You should see a response like:
```json
{"status":"UP"}
```

### Optional: Port Forward Job Executor (for debugging only)

**Note**: Job Executor port forwarding is **NOT required** for normal operation. Pipeline Service communicates with Job Executor via RabbitMQ, not direct HTTP. Only use this for debugging:

```bash
# Open another terminal (optional - for debugging only)
kubectl -n cicd port-forward svc/job-executor 8082:8082
```

### Stop Port Forwarding

**⚠️ Warning**: Stopping port forwarding on 8080 will disable CLI access.

To stop port forwarding:
- Press `Ctrl+C` in the terminal running port forwarding
- Or kill the process: `lsof -ti:8080 | xargs kill -9 2>/dev/null`

✅ **Port forwarding is now set up!**

---

## Test with Example Pipelines

We'll use the example project: [Distributed Ski Resort System](https://github.com/Di-123-Di/Distributed-Ski-Resort-System)

### Step 1: Clone Example Project

```bash
# Clone the example project
git clone https://github.com/Di-123-Di/Distributed-Ski-Resort-System.git
cd Distributed-Ski-Resort-System
```

### Step 2: Test Pipeline 1: success-pipeline.yaml

```bash
# Verify the pipeline
cicd verify .pipelines/success-pipeline.yaml

# Preview execution plan (dry run)
cicd dryrun .pipelines/success-pipeline.yaml

# Run the pipeline
cicd run --name "success-pipeline"

# Check status
cicd status --repo https://github.com/Di-123-Di/Distributed-Ski-Resort-System.git

# Generate report
cicd report --pipeline "success-pipeline" --run 1
```

### Step 3: Test Pipeline 2: failure-pipeline.yaml

```bash
# Verify the pipeline
cicd verify .pipelines/failure-pipeline.yaml

# Preview execution plan
cicd dryrun .pipelines/failure-pipeline.yaml

# Run the pipeline (this one will fail intentionally)
cicd run --name "failure-pipeline"

# Check status
cicd status --repo https://github.com/Di-123-Di/Distributed-Ski-Resort-System.git

# Generate report to see failure details
cicd report --pipeline "failure-pipeline" --run 1
```

### Step 4: Test Pipeline 3: artifacts-success-pipeline.yaml

```bash
# Verify the pipeline
cicd verify .pipelines/artifacts-success-pipeline.yaml

# Preview execution plan
cicd dryrun .pipelines/artifacts-success-pipeline.yaml

# Run the pipeline
cicd run --name "artifacts-success-pipeline"

# Check status
cicd status --repo https://github.com/Di-123-Di/Distributed-Ski-Resort-System.git

# Generate report (will show artifact information)
cicd report --pipeline "artifacts-success-pipeline" --run 1
```

---

## Common Commands

### Verify Pipeline

Validates pipeline YAML syntax and configuration:

```bash
cicd verify .pipelines/pipeline.yaml
```

**Example output:**
```
✓ Pipeline configuration is valid
```

### Dry Run (Preview Execution Plan)

Shows what would be executed without actually running:

```bash
cicd dryrun .pipelines/pipeline.yaml
```

**Example output:**
```
Execution Plan:
- Stage: build
  - Job: compile (no dependencies)
  - Job: package (depends on: compile)
- Stage: test
  - Job: unit-test (depends on: package)
```

### Run Pipeline

Executes the pipeline:

```bash
cicd run --name "My Pipeline"
```

**Note**: Pipeline name must match the `name` field in your pipeline YAML file.

### Check Status

View pipeline execution status:

```bash
cicd status --repo https://github.com/username/repo.git
```

**Example output:**
```
Pipeline: My Pipeline
Status: RUNNING
Jobs: 2/5 completed
```

### Generate Report

Get detailed execution report:

```bash
# Report for specific pipeline run
cicd report --pipeline "My Pipeline" --run 1

# Report for latest run
cicd report --pipeline "My Pipeline"

# Report for specific stage
cicd report --pipeline "My Pipeline" --run 1 --stage "build"

# Report for specific job
cicd report --pipeline "My Pipeline" --run 1 --job "compile"
```

**Example output:**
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

---

## Troubleshooting

### CLI Command Not Found

**Problem**: `cicd: command not found`

**Solution**:
```bash
# Check if CLI is installed
ls ~/.local/bin/cicd

# Add to PATH
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc  # macOS
# or
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc  # Linux
source ~/.zshrc  # or source ~/.bashrc
```

### Cannot Download CLI (Private Repo)

**Problem**: 401 Unauthorized when downloading release

**Solution**:
- Make sure you have a valid GitHub Personal Access Token
- Token must have `repo` scope
- Use the token in the download command as shown in [Download and Install CLI](#download-and-install-cli)

### Services Not Running

**Problem**: `cicd run` fails with connection errors

**Solution**:
```bash
# Check if services are running
kubectl -n cicd get pods  # For Kubernetes

# Check if port forwarding is running (REQUIRED)
lsof -i:8080 || echo "Port forwarding not running - start it with: kubectl -n cicd port-forward svc/pipeline-service 8080:8080"

# Check service logs
kubectl -n cicd logs deployment/pipeline-service
kubectl -n cicd logs deployment/job-executor
```

### Port Forwarding Not Running

**Problem**: `cicd run` fails with "Connection refused" or "Unable to connect"

**Solution**:
```bash
# Check if port forwarding is running
lsof -i:8080

# If not running, start it (REQUIRED)
kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &

# Verify it's working
curl http://localhost:8080/api/pipelines/health
```

**Note**: Port forwarding must be running in a separate terminal and kept open while using CLI commands.

### PostgreSQL Connection Error

**Problem**: Cannot connect to PostgreSQL

**Solution**:
```bash
# macOS
brew services restart postgresql@15

# Linux
sudo systemctl restart postgresql

# Verify connection
psql -h localhost -U cicd_user -d cicd_db -c "SELECT 1;"
```

### RabbitMQ Connection Error

**Problem**: Cannot connect to RabbitMQ

**Solution**:
```bash
# macOS
brew services restart rabbitmq

# Linux
sudo systemctl restart rabbitmq-server

# Verify
rabbitmqctl status
```

### Minikube Not Starting

**Problem**: Minikube fails to start

**Solution**:
```bash
# Check Docker is running
docker ps

# Start Minikube with verbose output
minikube start --driver=docker --v=7

# If issues persist, reset Minikube
minikube delete
minikube start --driver=docker
```

### Package Installation Errors

**Problem**: `E: Unable to locate package <package-name>` errors

**Solution**:
```bash
# First, ensure package list is updated
sudo apt update

# If a package is not found, check if it's available under a different name
apt-cache search <package-name>

# For our installation guide, all required packages should be available
# If you encounter issues, try:
sudo apt update && sudo apt upgrade -y
```

### Architecture Mismatch Errors

**Problem**: `cannot execute binary file: Exec format error` when running kubectl or minikube

**Cause**: Downloaded binary doesn't match your system architecture (e.g., downloaded amd64 but system is arm64).

**Solution**:

1. **Check your system architecture:**
   ```bash
   uname -m
   # Should show: x86_64 (for amd64) or aarch64/arm64 (for ARM)
   ```

2. **Remove incorrectly installed binaries:**
   ```bash
   sudo rm -f /usr/local/bin/kubectl /usr/local/bin/minikube
   ```

3. **Reinstall with correct architecture:**
   ```bash
   # Detect architecture
   ARCH=$(uname -m)
   case $ARCH in
     x86_64) KUBECTL_ARCH="amd64"; MINIKUBE_ARCH="amd64" ;;
     aarch64|arm64) KUBECTL_ARCH="arm64"; MINIKUBE_ARCH="arm64" ;;
     *) echo "Unsupported architecture: $ARCH"; exit 1 ;;
   esac
   
   # Install kubectl
   curl -LO "https://dl.k8s.io/release/$(curl -L -s https://dl.k8s.io/release/stable.txt)/bin/linux/${KUBECTL_ARCH}/kubectl"
   sudo install -o root -g root -m 0755 kubectl /usr/local/bin/kubectl
   rm kubectl
   
   # Install Minikube
   curl -LO "https://storage.googleapis.com/minikube/releases/latest/minikube-linux-${MINIKUBE_ARCH}"
   sudo install "minikube-linux-${MINIKUBE_ARCH}" /usr/local/bin/minikube
   rm "minikube-linux-${MINIKUBE_ARCH}"
   
   # Verify
   kubectl version --client
   minikube version
   ```

**Note**: The installation guide now automatically detects your architecture, but if you manually downloaded binaries, make sure they match your system.

---

## Quick Reference

### Installation Checklist

- [ ] Java 21 installed
- [ ] Docker installed and running
- [ ] PostgreSQL installed and running
- [ ] RabbitMQ installed and running
- [ ] Minikube and kubectl installed (for Kubernetes)
- [ ] CLI downloaded and installed
- [ ] Services deployed (`make k8s-up-dockerhub`)
- [ ] Port forwarding set up (`kubectl -n cicd port-forward svc/pipeline-service 8080:8080`)

### Common Workflow

1. **Verify pipeline**: `cicd verify .pipelines/pipeline.yaml`
2. **Preview plan**: `cicd dryrun .pipelines/pipeline.yaml`
3. **Run pipeline**: `cicd run --name "Pipeline Name"`
4. **Check status**: `cicd status --repo <repo-url>`
5. **View report**: `cicd report --pipeline "Pipeline Name"`

---

## Next Steps

- Read [README.md](README.md) for more features
- Check [GETTING_STARTED.md](GETTING_STARTED.md) for advanced usage
- See [TROUBLESHOOTING.md](TROUBLESHOOTING.md) for more solutions

---

**Need Help?** Check the troubleshooting section or open an issue on GitHub.

