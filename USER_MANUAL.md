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
# Configure PostgreSQL to listen on all interfaces (required for Minikube access)
# Note: On macOS with Homebrew, PostgreSQL usually listens on all interfaces by default
# But we'll verify and configure if needed

# Check current configuration
brew services info postgresql@15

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

# Verify PostgreSQL is listening (should show 0.0.0.0:5432 or *:5432)
lsof -i :5432 || netstat -an | grep 5432
```

### Step 4: Configure RabbitMQ

```bash
# Configure RabbitMQ to listen on all interfaces (required for Minikube access)
# Note: On macOS with Homebrew, RabbitMQ usually listens on all interfaces by default
# But we'll verify and configure if needed

# Check RabbitMQ configuration file location
RABBITMQ_CONF=$(brew --prefix)/etc/rabbitmq/rabbitmq.conf
if [ -f "$RABBITMQ_CONF" ]; then
    # Ensure RabbitMQ listens on all interfaces
    if ! grep -q "listeners.tcp.default = 0.0.0.0:5672" "$RABBITMQ_CONF"; then
        echo "listeners.tcp.default = 0.0.0.0:5672" >> "$RABBITMQ_CONF"
    fi
    # Allow guest user from remote (development only)
    if ! grep -q "loopback_users.guest = false" "$RABBITMQ_CONF"; then
        echo "loopback_users.guest = false" >> "$RABBITMQ_CONF"
    fi
    brew services restart rabbitmq
    sleep 2
fi

# Enable management plugin
rabbitmq-plugins enable rabbitmq_management

# Create admin user
rabbitmqctl add_user admin admin || true  # Ignore if user already exists
rabbitmqctl set_user_tags admin administrator
rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"

# Verify RabbitMQ is listening (should show 0.0.0.0:5672 or *:5672)
lsof -i :5672 || netstat -an | grep 5672
```

### Step 5: Install MinIO (Object Storage for Logs)

**Recommended: Use the provided script** (automatically installs and configures MinIO):

```bash
# Clone the repository first (if you haven't)
git clone https://YOUR_TOKEN@github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Run the MinIO setup script (works on both macOS and Linux)
cd deploy/minikube
./start_minio.sh
cd ../..
```

The script will:
- ✅ Automatically install MinIO Server and Client (if not installed)
- ✅ Start MinIO server
- ✅ Create and configure the `cicd-logs` bucket
- ✅ Set up permissions

**Alternative: Manual installation** (if you prefer to install manually):

```bash
# Install MinIO Server
if ! command -v minio &> /dev/null; then
    brew install minio
fi

# Install MinIO Client (mc)
if ! command -v mc &> /dev/null; then
    brew install minio/stable/mc
fi

# Create data directory
mkdir -p ~/minio-data

# Start MinIO (run in background)
echo "Starting MinIO server..."
if ! ps aux | grep -v grep | grep -q "minio server"; then
    MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin \
        minio server ~/minio-data --console-address :9001 > /dev/null 2>&1 &
    sleep 3
    echo "✅ MinIO server started"
else
    echo "✅ MinIO server is already running"
fi

# Wait for MinIO to be ready and set up bucket
echo "Setting up MinIO bucket..."
mc alias set local http://localhost:9000 minioadmin minioadmin 2>/dev/null || true
for i in $(seq 1 30); do
    if mc admin info local > /dev/null 2>&1; then
        echo "✅ MinIO is ready"
        break
    fi
    [ $((i % 5)) -eq 0 ] && echo "Waiting for MinIO... (attempt $i/30)"
    sleep 2
done

# Create bucket and set permissions
mc ls local/cicd-logs > /dev/null 2>&1 || mc mb local/cicd-logs
mc anonymous set download local/cicd-logs 2>/dev/null || true
echo "✅ MinIO bucket 'cicd-logs' configured"

# Verify MinIO is running
echo "Verifying MinIO..."
curl -s http://localhost:9000/minio/health/live > /dev/null && echo "✅ MinIO is accessible" || echo "⚠️  MinIO may not be ready yet"
```

**Note**: MinIO is used to store job execution logs. The default configuration uses `minioadmin/minioadmin` credentials. For production, change these credentials.

### Step 6: Verify Installation

```bash
java -version    # Should show Java 21
mvn --version    # Verify Maven (or use ./mvnw -version if using Maven Wrapper)
docker --version
psql --version
rabbitmqctl status
minio --version
mc --version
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

# Configure PostgreSQL to listen on all interfaces (required for Minikube access)
echo "Configuring PostgreSQL to listen on all interfaces..."
sudo sed -i "s/#listen_addresses = 'localhost'/listen_addresses = '*'/g" /etc/postgresql/*/main/postgresql.conf

# Allow connections from all IPs (development only - use specific IPs in production)
if ! sudo grep -q "host    all             all             0.0.0.0/0               md5" /etc/postgresql/*/main/pg_hba.conf; then
    echo "host    all             all             0.0.0.0/0               md5" | sudo tee -a /etc/postgresql/*/main/pg_hba.conf
fi

# Restart PostgreSQL to apply changes
sudo systemctl restart postgresql

# Wait for PostgreSQL to be ready
sleep 2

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

# Configure RabbitMQ to listen on all interfaces (required for Minikube access)
echo "Configuring RabbitMQ to listen on all interfaces..."
sudo mkdir -p /etc/rabbitmq
if [ ! -f /etc/rabbitmq/rabbitmq.conf ]; then
    sudo touch /etc/rabbitmq/rabbitmq.conf
fi

# Ensure RabbitMQ listens on all interfaces
if ! sudo grep -q "listeners.tcp.default = 0.0.0.0:5672" /etc/rabbitmq/rabbitmq.conf; then
    echo "listeners.tcp.default = 0.0.0.0:5672" | sudo tee -a /etc/rabbitmq/rabbitmq.conf
fi

# Allow guest user from remote (development only)
if ! sudo grep -q "loopback_users.guest = false" /etc/rabbitmq/rabbitmq.conf; then
    echo "loopback_users.guest = false" | sudo tee -a /etc/rabbitmq/rabbitmq.conf
fi

# Restart RabbitMQ to apply changes
sudo systemctl restart rabbitmq-server

# Wait for RabbitMQ to be ready
sleep 3

# Configure users and permissions
sudo rabbitmq-plugins enable rabbitmq_management
sudo rabbitmqctl add_user admin admin || true  # Ignore if user already exists
sudo rabbitmqctl set_user_tags admin administrator
sudo rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"

```

### Step 6: Install MinIO (Object Storage for Logs)

**Recommended: Use the provided script** (automatically installs and configures MinIO):

```bash
# Clone the repository first (if you haven't)
git clone https://YOUR_TOKEN@github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Run the MinIO setup script (works on both macOS and Linux)
cd deploy/minikube
./start_minio.sh
cd ../..
```

The script will:
- ✅ Automatically detect your system architecture (amd64/arm64)
- ✅ Automatically download and install MinIO Server and Client (if not installed)
- ✅ Start MinIO server
- ✅ Create and configure the `cicd-logs` bucket
- ✅ Set up permissions

**Alternative: Manual installation** (if you prefer to install manually):

```bash
# Detect system architecture
ARCH=$(uname -m)
case $ARCH in
  x86_64|amd64) MINIO_ARCH="amd64" ;;
  aarch64|arm64) MINIO_ARCH="arm64" ;;
  *) echo "Unsupported architecture: $ARCH"; exit 1 ;;
esac

# Install MinIO Server
if ! command -v minio &> /dev/null; then
    echo "Downloading MinIO Server..."
    curl -LO "https://dl.min.io/server/minio/release/linux-${MINIO_ARCH}/minio"
    chmod +x minio
    sudo mv minio /usr/local/bin/
    rm -f minio  # Clean up downloaded file
    echo "✅ MinIO Server installed"
fi

# Install MinIO Client (mc)
if ! command -v mc &> /dev/null; then
    echo "Downloading MinIO Client..."
    curl -LO "https://dl.min.io/client/mc/release/linux-${MINIO_ARCH}/mc"
    chmod +x mc
    sudo mv mc /usr/local/bin/
    rm -f mc  # Clean up downloaded file
    echo "✅ MinIO Client installed"
fi

# Create data directory
mkdir -p ~/minio-data

# Start MinIO (run in background)
echo "Starting MinIO server..."
if ! ps aux | grep -v grep | grep -q "minio server"; then
    MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin \
        minio server ~/minio-data --console-address :9001 > /dev/null 2>&1 &
    sleep 3
    echo "✅ MinIO server started"
else
    echo "✅ MinIO server is already running"
fi

# Wait for MinIO to be ready and set up bucket
echo "Setting up MinIO bucket..."
mc alias set local http://localhost:9000 minioadmin minioadmin 2>/dev/null || true
for i in $(seq 1 30); do
    if mc admin info local > /dev/null 2>&1; then
        echo "✅ MinIO is ready"
        break
    fi
    [ $((i % 5)) -eq 0 ] && echo "Waiting for MinIO... (attempt $i/30)"
    sleep 2
done

# Create bucket and set permissions
mc ls local/cicd-logs > /dev/null 2>&1 || mc mb local/cicd-logs
mc anonymous set download local/cicd-logs 2>/dev/null || true
echo "✅ MinIO bucket 'cicd-logs' configured"

# Verify MinIO is running
echo "Verifying MinIO..."
curl -s http://localhost:9000/minio/health/live > /dev/null && echo "✅ MinIO is accessible" || echo "⚠️  MinIO may not be ready yet"
```

**Note**: MinIO is used to store job execution logs. The default configuration uses `minioadmin/minioadmin` credentials. For production, change these credentials.

### Step 7: Install Minikube and kubectl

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

### Step 8: Verify Installation

```bash
java -version
mvn --version    # Verify Maven (or use ./mvnw -version if using Maven Wrapper)
docker --version
psql --version
sudo rabbitmqctl status
minio --version
mc --version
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

**Important**: This is a **private repository**, so you need authentication.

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

#### macOS

```bash
# Run the install script (it will build and install automatically)
./install-macos.sh
```

The install script will:
- ✅ Check Java installation
- ✅ Build the project using Maven (`./mvnw clean package`)
- ✅ Install the CLI to `~/.local/bin/cicd`
- ✅ Add to PATH automatically

**Verify installation:**
```bash
cicd --help
```

#### Linux

```bash
# Run the install script (it will build and install automatically)
sudo ./install.sh
```

The install script will:
- ✅ Check Java installation
- ✅ Build the project using Maven (`./mvnw clean package`)
- ✅ Install the CLI to `/usr/local/bin/cicd`
- ✅ Add to PATH automatically

**Verify installation:**
```bash
cicd --help
```

**Note**: If the install script fails, you can build manually:
```bash
# Build the project
./mvnw clean install -DskipTests

# Create CLI command (macOS/Linux)
mkdir -p ~/.local/bin
cat > ~/.local/bin/cicd << EOF
#!/bin/bash
exec java -jar "$(pwd)/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar" "\$@"
EOF
chmod +x ~/.local/bin/cicd

# Add to PATH
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc  # macOS
# or
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc  # Linux
source ~/.zshrc  # or source ~/.bashrc
```

---

## Option B: Download from GitHub Releases (Alternative)

If you prefer to download a pre-built JAR without building from source:

### Method 1: Use Installation Script (Recommended)

**This is the easiest way to install from GitHub Releases:**

#### Step 1: Get GitHub Personal Access Token

1. Go to GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)
2. Generate a new token with **`repo`** scope (Full control of private repositories)
3. Copy the token

#### Step 2: Run Installation Script

```bash
# Clone the repository first (if you haven't)
git clone https://YOUR_TOKEN@github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Run the installation script
# Option 1: Pass token as argument
./scripts/install-cli-from-release.sh latest YOUR_GITHUB_TOKEN

# Option 2: Set token as environment variable
export GITHUB_TOKEN=your_token
./scripts/install-cli-from-release.sh

# Or specify a version
./scripts/install-cli-from-release.sh v0.2.0 YOUR_GITHUB_TOKEN
```

The script will:
- ✅ Check Java installation (requires Java 21+)
- ✅ Download the latest CLI from GitHub Releases (or specified version)
- ✅ Install CLI to `~/.local/bin/cicd`
- ✅ Add to PATH automatically (`~/.zshrc` for macOS, `~/.bashrc` for Linux)
- ✅ Create wrapper script for easy usage

#### Step 3: Verify Installation

```bash
# Reload your shell configuration
source ~/.zshrc  # macOS
# or
source ~/.bashrc  # Linux

# Verify installation
cicd --help
```

**Note**: The script works on both macOS and Linux. It automatically tries both tar.gz and zip formats.

---

### Method 2: Manual Download and Install

If you prefer to download and install manually:

#### Step 1: Download from GitHub Releases

1. Go to: https://github.com/CS7580-SEA-2025/tb-cicd/releases
2. Find the latest release (e.g., `v0.2.0`)
3. Download either:
   - `cicd-cli-v0.2.0.tar.gz` (tar.gz format)
   - `cicd-cli-v0.2.0.zip` (zip format)
4. Save to your Downloads folder

#### Step 2: Extract and Install

**Extract the archive:**

**For tar.gz format:**
```bash
cd ~/Downloads
tar -xzf cicd-cli-v0.2.0.tar.gz
```

**For zip format:**
```bash
cd ~/Downloads
unzip cicd-cli-v0.2.0.zip
```

**Install CLI:**

**macOS:**
```bash
# Install CLI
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

**Linux:**
```bash
# Install CLI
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

**Within Option B, we recommend Method 1 (Use Installation Script)** because:
- ✅ Automatic download and installation
- ✅ Works on both macOS and Linux
- ✅ Handles PATH configuration automatically
- ✅ No manual steps required

**Method 2 (Manual Download)** is useful if:
- You want more control over the installation process
- The installation script doesn't work for your environment
- You prefer to download files manually

✅ **CLI installation complete!**

---

## Deploy Services

**Before deploying**, ensure MinIO is running (required for log storage):

```bash
# Start MinIO using the provided script (works on both macOS and Linux)
cd deploy/minikube
./start_minio.sh
cd ../..
```

Or manually start MinIO:
```bash
# Create data directory
mkdir -p ~/minio-data

# Start MinIO
MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin \
    minio server ~/minio-data --console-address :9001 > /dev/null 2>&1 &

# Wait a few seconds for MinIO to start
sleep 3

# Set up bucket (if not already done)
mc alias set local http://localhost:9000 minioadmin minioadmin
mc ls local/cicd-logs > /dev/null 2>&1 || mc mb local/cicd-logs
```

### Option 1: Using Docker Hub Images (Recommended - Fastest)

This uses pre-built Docker images, no compilation needed!

**⚠️ Architecture Limitation**: Docker Hub images are currently only available for **amd64/x86_64** architecture. If you're on **arm64/aarch64** or other architectures, use **Option 2** (local build) instead.

**Check your system architecture:**
```bash
uname -m
# Output: x86_64 → Use Option 1 (Docker Hub images)
# Output: aarch64 or arm64 → Use Option 2 (local build)
```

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
- Much faster than building images locally (3-5 minutes → 1-2 minutes for image pull)

**Note**: This option only works on **amd64/x86_64** systems. On **arm64/aarch64** systems, you'll get an `ImagePullBackOff` error. Use **Option 2** instead.

**To stop services:**
```bash
make k8s-down
```

### Option 2: Using Local Image

```bash
# Clone the repository if you haven't done so
git clone https://github.com/CS7580-SEA-2025/tb-cicd.git
cd tb-cicd

# Build the package if you haven't done so
mvn clean install -DskipTest

# Deploy to Kubernetes using local images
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
cicd report --pipeline "My Pipeline" --run 1 --stage "build" --job "compile"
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

### "No Space Left on Device" Error

**Problem**: `No space left on device` or `Insufficient space for shared memory file` errors

**Solution - Clean up disk space immediately:**

```bash
# 1. Clean up unused Docker resources on host (aggressive cleanup)
docker system prune -a --volumes -f

# 2. Clean up Minikube's Docker daemon
minikube ssh -- docker system prune -a --volumes -f

# 3. Clean up Minikube's unused images and containers
minikube ssh -- docker image prune -a -f
minikube ssh -- docker container prune -f

# 4. Clean up system temporary files
sudo apt clean
sudo apt autoremove -y

# 5. Check disk space after cleanup
df -h
minikube ssh -- df -h

# 6. If still low on space, restart Minikube to free up resources
minikube stop
minikube start --driver=docker
```

**Quick emergency cleanup:**
```bash
# Remove all stopped containers, unused networks, and dangling images
docker system prune -a --volumes -f
minikube ssh -- docker system prune -a --volumes -f
```

**Note**: After cleanup, restart your services:
```bash
# Restart port forwarding (if it was running)
kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &

# Check if pods are running
kubectl -n cicd get pods
```

### Docker/Minikube Disk Space Warning

**Problem**: Minikube warns about low disk space (e.g., "Docker is nearly out of disk space, 85% of capacity")

**Solution - Clean up Docker and Minikube:**

```bash
# 1. Clean up unused Docker resources on host
docker system prune -a --volumes

# 2. Clean up Minikube's Docker daemon
minikube ssh -- docker system prune -a --volumes

# 3. Clean up Minikube's unused images and containers
minikube ssh -- docker image prune -a
minikube ssh -- docker container prune -f

# 4. Check disk space after cleanup
df -h
minikube ssh -- df -h

# 5. If still low on space, you can delete and recreate Minikube (WARNING: This will delete all data)
# minikube delete
# minikube start --driver=docker
```

**Quick cleanup (less aggressive):**
```bash
# Remove only stopped containers and unused images
docker system prune

# Clean Minikube
minikube ssh -- docker system prune
```

**Note**: The `-a` flag removes all unused images (not just dangling ones). Use without `-a` for a safer cleanup that keeps recently used images.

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

**Problem**: `cicd run` or `cicd report` fails with "Pipeline service is not available" or connection errors

**Solution**:
```bash
# 1. Check if services are running
kubectl -n cicd get pods  # For Kubernetes
# All pods should be in "Running" state with "Ready" status

# 2. Check if port forwarding is running (REQUIRED)
lsof -i:8080 || echo "Port forwarding not running - start it with: kubectl -n cicd port-forward svc/pipeline-service 8080:8080"

# 3. If port forwarding is not running, start it:
kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &
# Keep this terminal open or run in background

# 4. Verify port forwarding is working
curl http://localhost:8080/api/pipelines/health
# Should return: {"status":"UP"}

# 5. Check service logs if still having issues
kubectl -n cicd logs deployment/pipeline-service --tail=50
kubectl -n cicd logs deployment/job-executor --tail=50

# 6. If pods are not running, check for disk space issues
df -h
# If disk is full, see "No Space Left on Device" error section above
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

**Problem**: Cannot connect to PostgreSQL from Minikube pods

**Solution**:
```bash
# 1. Verify PostgreSQL is running and listening on all interfaces
# macOS
brew services restart postgresql@15
lsof -i :5432  # Should show 0.0.0.0:5432 or *:5432

# Linux
sudo systemctl restart postgresql
sudo netstat -tlnp | grep 5432  # Should show 0.0.0.0:5432

# 2. Verify local connection
psql -h localhost -U cicd_user -d cicd_db -c "SELECT 1;"

# 3. If pods still can't connect, re-run setup-external-services.sh
# This updates Kubernetes Endpoints with the correct host IP
cd deploy/minikube
./setup-external-services.sh
cd ../..

# 4. Verify Kubernetes Endpoints are configured
kubectl -n cicd get endpoints postgresql-external
# Should show an IP address (not empty)
```

### RabbitMQ Connection Error

**Problem**: Cannot connect to RabbitMQ from Minikube pods

**Solution**:
```bash
# 1. Verify RabbitMQ is running and listening on all interfaces
# macOS
brew services restart rabbitmq
lsof -i :5672  # Should show 0.0.0.0:5672 or *:5672

# Linux
sudo systemctl restart rabbitmq-server
sudo netstat -tlnp | grep 5672  # Should show 0.0.0.0:5672

# 2. Verify local connection
rabbitmqctl status

# 3. If pods still can't connect, re-run setup-external-services.sh
# This updates Kubernetes Endpoints with the correct host IP
cd deploy/minikube
./setup-external-services.sh
cd ../..

# 4. Verify Kubernetes Endpoints are configured
kubectl -n cicd get endpoints rabbitmq-external
# Should show an IP address (not empty)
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

