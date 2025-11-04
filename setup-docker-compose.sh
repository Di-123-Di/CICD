#!/bin/bash

# Setup Docker Compose configuration for CI/CD Pipeline Management System
# This script detects the environment and creates the appropriate docker-compose.yml

set -e

echo "============================================"
echo "CI/CD Docker Compose Environment Setup"
echo "============================================"
echo ""

# Detect operating system
if [[ "$OSTYPE" == "darwin"* ]]; then
    echo "✓ Detected: macOS"
    ENV_TYPE="macos"
elif [[ "$OSTYPE" == "linux-gnu"* ]]; then
    echo "✓ Detected: Linux"
    ENV_TYPE="linux"
elif [[ "$OSTYPE" == "msys" ]] || [[ "$OSTYPE" == "win32" ]]; then
    echo "✓ Detected: Windows"
    ENV_TYPE="windows"
else
    echo "⚠ Unknown OS type: $OSTYPE"
    echo "Using Linux configuration as default"
    ENV_TYPE="linux"
fi

# Backup existing docker-compose.yml if it exists
if [ -f "docker-compose.yml" ]; then
    echo "Backing up existing docker-compose.yml..."
    cp docker-compose.yml docker-compose.yml.backup.$(date +%Y%m%d_%H%M%S)
fi

# Copy appropriate configuration
echo "Creating docker-compose.yml for $ENV_TYPE environment..."
cp "docker-compose.$ENV_TYPE.yml" docker-compose.yml

echo ""
echo "✓ Successfully created docker-compose.yml for $ENV_TYPE"
echo ""

# Check if .env file exists
if [ ! -f ".env" ]; then
    echo "Creating .env file..."
    cat > .env << 'EOF'
# Database Configuration
DB_HOST=localhost
DB_PORT=5432
DB_NAME=cicd_db
DB_USER=cicd_user
DB_PASSWORD=cicd_password

# RabbitMQ Configuration
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=admin
RABBITMQ_PASSWORD=admin

# Application Configuration
SPRING_PROFILES_ACTIVE=local
LOG_LEVEL_CICD=INFO
TZ=UTC
EOF
    echo "✓ Created .env file"
    echo "  Please edit .env if you need to change configuration"
    echo ""
fi

# Pull Docker images
echo "Pulling required Docker images..."
docker pull python:3.11 || echo "⚠ Could not pull python:3.11"
docker pull node:18 || echo "⚠ Could not pull node:18"
docker pull openjdk:21-jdk || echo "⚠ Could not pull openjdk:21-jdk"
docker pull eclipse-temurin:21-jdk-jammy || echo "⚠ Could not pull eclipse-temurin:21-jdk-jammy"
docker pull golang:1.21 || echo "⚠ Could not pull golang:1.21"

echo ""
echo "============================================"
echo "Setup Complete!"
echo "============================================"
echo ""
echo "To start the Job Executor Service:"
echo "  docker compose up job-executor-service"
echo ""
echo "To start in background:"
echo "  docker compose up -d job-executor-service"
echo ""
echo "Configuration files:"
echo "  - docker-compose.yml (active)"
echo "  - docker-compose.$ENV_TYPE.yml (template)"
if [ -f "docker-compose.yml.backup."* ]; then
    echo "  - docker-compose.yml.backup.* (backup)"
fi
echo ""
echo "Environment: $ENV_TYPE"
echo ""

