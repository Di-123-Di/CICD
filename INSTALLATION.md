# CI/CD System Installation Guide

**Purpose**: Install and configure all required dependencies for the CI/CD system.

**Related Guides**:
- [GETTING_STARTED.md](GETTING_STARTED.md) - Configure and run your first pipeline
- [DATABASE_SETUP.md](DATABASE_SETUP.md) - Database queries (optional)
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Database and RabbitMQ issues

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Install by Operating System](#install-by-operating-system)
3. [Post-Installation Setup](#post-installation-setup)
4. [Verification](#verification)

## Prerequisites

- Git
- Internet connection
- sudo/admin access

## Install by Operating System

**Important**: All installation sections below include **complete setup** - they install all dependencies AND create the required database users and RabbitMQ admin user. You can skip manual configuration steps after installation.

### macOS

```bash
# Install Homebrew (if not installed)
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"

# Install all dependencies
brew install openjdk@21 maven docker docker-compose postgresql@15 rabbitmq

# Start services
brew services start postgresql@15
brew services start rabbitmq

# Wait for services to start
sleep 5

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

# Configure RabbitMQ
rabbitmq-plugins enable rabbitmq_management
rabbitmqctl add_user admin admin
rabbitmqctl set_user_tags admin administrator
rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"

# Verify installations
java -version    # Should show Java 21
mvn -version     # Should show Maven 3.9+
docker --version
psql --version
rabbitmqctl status
```

### Ubuntu/Debian (VM or Native)

#### 1. Update System Packages

```bash
# Update package list and upgrade existing packages
sudo apt update && sudo apt upgrade -y

# Install essential build tools
sudo apt install -y build-essential curl wget git unzip software-properties-common
```

#### 2. Install Java 21

```bash
# Install OpenJDK
sudo apt install -y openjdk-21-jdk

# Verify Java installation
java -version
javac -version

# Set JAVA_HOME
JAVA_PATH=$(update-alternatives --list java | head -n 1 | sed 's|/bin/java||')
echo "export JAVA_HOME=$JAVA_PATH" >> ~/.bashrc
echo 'export PATH=$JAVA_HOME/bin:$PATH' >> ~/.bashrc
source ~/.bashrc
```

#### 3. Install Maven 3.9+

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

#### 4. Install Docker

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

# Apply group changes immediately
newgrp docker

# Verify Docker installation
docker --version
docker compose version
```

#### 5. Install PostgreSQL

```bash
# Install PostgreSQL
sudo apt install -y postgresql postgresql-contrib

# Start and enable PostgreSQL service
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

# Test database connection
psql -U cicd_user -d cicd_db -c "SELECT 'Database connection successful' as status;"
```

#### 6. Install RabbitMQ

```bash
# Install Erlang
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
```

#### 7. Install BATS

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

### Windows

**Note**: Windows installation requires manual database and RabbitMQ configuration after package installation.

```powershell
# Install Chocolatey (if not installed)
Set-ExecutionPolicy Bypass -Scope Process -Force
[System.Net.ServicePointManager]::SecurityProtocol = [System.Net.ServicePointManager]::SecurityProtocol -bor 3072
iex ((New-Object System.Net.WebClient).DownloadString('https://community.chocolatey.org/install.ps1'))

# Install all dependencies
choco install openjdk21 maven docker-desktop postgresql15

# Install RabbitMQ (manual download required)
# Download from: https://www.rabbitmq.com/download.html
```

**After installing packages, you need to manually set up:**

1. **Create PostgreSQL database and user**:
   ```powershell
   # Open PowerShell as admin and run:
   $env:PGPASSWORD='postgres'  # Default PostgreSQL password
   psql -U postgres -c "CREATE DATABASE cicd_db;"
   psql -U postgres -c "CREATE USER cicd_user WITH PASSWORD 'cicd_password' CREATEDB CREATEROLE;"
   psql -U postgres -c "GRANT ALL PRIVILEGES ON DATABASE cicd_db TO cicd_user;"
   ```

2. **Configure RabbitMQ** (after installing from download):
   ```powershell
   rabbitmq-plugins enable rabbitmq_management
   rabbitmqctl add_user admin admin
   rabbitmqctl set_user_tags admin administrator
   rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
   ```

3. **Run database migrations**:
   ```powershell
   # Install Flyway or use the Maven plugin
   mvn flyway:migrate -pl cicd-database
   ```

## Post-Installation Configuration

After installing all dependencies, run the setup script to configure Docker Compose and environment:

```bash
# macOS/Linux: Run the setup script (creates .env file)
./setup-docker-compose.sh

# Windows: Use Git Bash or WSL to run the same script
bash setup-docker-compose.sh
```

This script will:
- ✓ Create `docker-compose.yml` for your OS (macOS/Linux/Windows)
- ✓ Create `.env` file with default configuration
- ✓ Pull required Docker images

**Note**: The `.env` file uses the database and RabbitMQ credentials created during installation.

## Verification

Verify installations are working:

```bash
java -version    # Should show Java 21
mvn -version     # Should show Maven 3.9+
docker --version
psql --version
rabbitmqctl status
```

## Next Steps

1. **Configure**: Run `./setup-docker-compose.sh` (creates `.env` file)
2. **Run first pipeline**: See [GETTING_STARTED.md](GETTING_STARTED.md)
3. **Troubleshoot**: See [TROUBLESHOOTING.md](TROUBLESHOOTING.md) if you encounter issues

For advanced topics:
- [DATABASE_SETUP.md](DATABASE_SETUP.md) - Database queries and verification
- [RABBITMQ_SETUP.md](RABBITMQ_SETUP.md) - RabbitMQ management

## Troubleshooting

### Common Issues

**Port conflicts**: Check what's using ports 5432, 5672, 8080, 8082
```bash
lsof -i :5432  # PostgreSQL
lsof -i :5672  # RabbitMQ
```

**Services not starting**: Check service status
```bash
# macOS
brew services list

# Linux
sudo systemctl status postgresql rabbitmq-server docker
```

**Permission denied**: Check user permissions
```bash
# PostgreSQL
sudo -u postgres psql -c "SELECT 1"

# RabbitMQ
sudo rabbitmqctl status

# Docker (Linux)
groups $USER  # Should include 'docker'
```

## Support

For environment-specific issues:
- **Ubuntu VMs**: See [ADVANCED.md](ADVANCED.md) for VM-specific troubleshooting
- **Database issues**: See [DATABASE_SETUP.md](DATABASE_SETUP.md#troubleshooting)
- **RabbitMQ issues**: See [RABBITMQ_SETUP.md](RABBITMQ_SETUP.md#troubleshooting)

