# RabbitMQ Local Setup Guide

## Overview

This guide explains how to set up RabbitMQ locally (without Docker) for the CI/CD system. The system has been updated to support both Docker and local RabbitMQ installations.

## Quick Start

### 1. Install RabbitMQ Locally

```bash
# Run the automated setup script
./setup-rabbitmq-local.sh

# Or follow the manual installation guide
# See RABBITMQ_SETUP.md for detailed instructions
```

### 2. Test the Installation

```bash
# Test RabbitMQ connection
./test-rabbitmq-local.sh

# Or use the simple test script
./test-rabbitmq-connection-simple.sh
```

### 3. Start the CI/CD Services

```bash
# Terminal 1: Pipeline Service
cd cicd-pipeline-service
mvn spring-boot:run

# Terminal 2: Job Executor Service
cd cicd-job-executor-service
mvn spring-boot:run

# Terminal 3: Use CLI
./cicd run --name sample-pipeline --branch main
```

## What Changed

### 1. Updated Documentation

- **RABBITMQ_SETUP.md**: Updated to prioritize local installation over Docker
- **README.md**: Added prerequisites section with local RabbitMQ setup
- **docker-compose.yml**: Removed RabbitMQ service, added local connection config

### 2. New Scripts

- **setup-rabbitmq-local.sh**: Automated local installation script
- **test-rabbitmq-local.sh**: Comprehensive local RabbitMQ testing
- **test-rabbitmq-connection-simple.sh**: Simple connection test

### 3. Configuration Updates

- **docker-compose.yml**: Updated Job Executor Service to connect to local RabbitMQ
- **Application configs**: Already configured to use localhost:5672

## Installation Methods

### macOS (Homebrew)
```bash
brew install rabbitmq
brew services start rabbitmq
```

### Ubuntu/Debian
```bash
# Add repository and install
curl -1sLf "https://keys.openpgp.org/vks/v1/by-fingerprint/0A9AF2115F4687BD29803A206B73A36E6026DFCA" | sudo gpg --dearmor | sudo tee /usr/share/keyrings/com.rabbitmq.team.gpg > /dev/null
echo "deb [signed-by=/usr/share/keyrings/com.rabbitmq.team.gpg] https://ppa1.novemberain.com/rabbitmq/rabbitmq-server/deb/ubuntu $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/rabbitmq.list
sudo apt update
sudo apt install rabbitmq-server
sudo systemctl start rabbitmq-server
sudo systemctl enable rabbitmq-server
```

### CentOS/RHEL
```bash
# Install Erlang and RabbitMQ
sudo yum install -y https://github.com/rabbitmq/erlang-rpm/releases/download/v25.3.2/erlang-25.3.2-1.el8.x86_64.rpm
sudo yum install -y rabbitmq-server
sudo systemctl start rabbitmq-server
sudo systemctl enable rabbitmq-server
```

## Configuration

### Enable Management Plugin
```bash
# Enable management plugin
sudo rabbitmq-plugins enable rabbitmq_management

# Create admin user
sudo rabbitmqctl add_user admin admin
sudo rabbitmqctl set_user_tags admin administrator
sudo rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
```

### Connection Settings
- **Host**: localhost
- **Port**: 5672 (AMQP)
- **Management Port**: 15672
- **Username**: admin
- **Password**: admin
- **Management URL**: http://localhost:15672

## Verification

### Test Connection
```bash
# Check RabbitMQ status
sudo rabbitmqctl status

# Test management interface
curl -u admin:admin http://localhost:15672/api/overview

# Check ports
nc -z localhost 5672
nc -z localhost 15672
```

### View Queues
```bash
# List all queues
sudo rabbitmqctl list_queues

# List exchanges
sudo rabbitmqctl list_exchanges

# List users
sudo rabbitmqctl list_users
```

## Troubleshooting

### Common Issues

1. **Service won't start**
   ```bash
   sudo systemctl status rabbitmq-server
   sudo journalctl -u rabbitmq-server -f
   ```

2. **Permission denied**
   ```bash
   sudo chown -R rabbitmq:rabbitmq /var/lib/rabbitmq
   sudo chown -R rabbitmq:rabbitmq /var/log/rabbitmq
   ```

3. **Ports not accessible**
   ```bash
   sudo netstat -tlnp | grep :5672
   sudo netstat -tlnp | grep :15672
   ```

### Logs
```bash
# View RabbitMQ logs
sudo tail -f /var/log/rabbitmq/rabbit@$(hostname).log

# View systemd logs
sudo journalctl -u rabbitmq-server -f
```

## Management

### Start/Stop Service
```bash
# Start
sudo systemctl start rabbitmq-server

# Stop
sudo systemctl stop rabbitmq-server

# Restart
sudo systemctl restart rabbitmq-server

# Enable auto-start
sudo systemctl enable rabbitmq-server
```

### Reset RabbitMQ (Remove all data)
```bash
sudo systemctl stop rabbitmq-server
sudo rabbitmqctl stop_app
sudo rabbitmqctl reset
sudo rabbitmqctl start_app
sudo systemctl start rabbitmq-server
```

## Integration with CI/CD System

The CI/CD services are already configured to connect to localhost:5672. No additional configuration is needed.

### Service Configuration
```yaml
# application.yml (already configured)
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin
    virtual-host: /
```

### Docker Services
If you're running Job Executor Service in Docker, it will connect to the host's RabbitMQ using `host.docker.internal:5672`.

## Benefits of Local Installation

1. **No Docker dependency**: RabbitMQ runs natively on your system
2. **Better performance**: Direct system integration
3. **Easier debugging**: Direct access to logs and configuration
4. **System integration**: Can be managed with systemd/launchd
5. **Persistence**: Data survives system reboots

## Migration from Docker

If you were previously using Docker for RabbitMQ:

1. **Stop Docker RabbitMQ**:
   ```bash
   docker stop cicd-rabbitmq
   docker rm cicd-rabbitmq
   ```

2. **Install locally**:
   ```bash
   ./setup-rabbitmq-local.sh
   ```

3. **Test connection**:
   ```bash
   ./test-rabbitmq-local.sh
   ```

4. **Start CI/CD services** as usual

## Support

For issues or questions:
1. Check the troubleshooting section above
2. Review RabbitMQ logs: `sudo journalctl -u rabbitmq-server`
3. Test connection: `./test-rabbitmq-local.sh`
4. Check the detailed guide: `RABBITMQ_SETUP.md`
