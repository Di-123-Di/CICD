# RabbitMQ Setup Guide

## Overview

This guide provides step-by-step instructions for setting up RabbitMQ for the CI/CD system. RabbitMQ is used for asynchronous job processing and message queuing between the Pipeline Service and Job Executor Service.

## Prerequisites

### Required Software
- RabbitMQ Server (version 3.12+)
- Erlang/OTP (version 25.0+)

### System Requirements
- Minimum 2GB RAM
- 1GB free disk space
- Ports 5672 and 15672 available

## Installation Methods

### Method 1: Local Installation (Recommended)

#### 1.1 Install RabbitMQ on macOS
```bash
# Install using Homebrew
brew install rabbitmq

# Or download from official site
# https://www.rabbitmq.com/download.html
```

#### 1.2 Install RabbitMQ on Ubuntu/Debian
```bash
# Add RabbitMQ repository
curl -1sLf "https://keys.openpgp.org/vks/v1/by-fingerprint/0A9AF2115F4687BD29803A206B73A36E6026DFCA" | sudo gpg --dearmor | sudo tee /usr/share/keyrings/com.rabbitmq.team.gpg > /dev/null

# Add repository
echo "deb [signed-by=/usr/share/keyrings/com.rabbitmq.team.gpg] https://ppa1.novemberain.com/rabbitmq/rabbitmq-server/deb/ubuntu $(lsb_release -cs) main" | sudo tee /etc/apt/sources.list.d/rabbitmq.list

# Update package list
sudo apt update

# Install RabbitMQ
sudo apt install rabbitmq-server
```

#### 1.3 Install RabbitMQ on CentOS/RHEL
```bash
# Add RabbitMQ repository
sudo yum install -y https://github.com/rabbitmq/erlang-rpm/releases/download/v25.3.2/erlang-25.3.2-1.el8.x86_64.rpm

# Install RabbitMQ
sudo yum install -y rabbitmq-server
```

#### 1.4 Start RabbitMQ Service
```bash
# Start RabbitMQ service
sudo systemctl start rabbitmq-server

# Enable auto-start on boot
sudo systemctl enable rabbitmq-server

# Check status
sudo systemctl status rabbitmq-server
```

#### 1.5 Enable Management Plugin
```bash
# Enable management plugin
sudo rabbitmq-plugins enable rabbitmq_management

# Create admin user
sudo rabbitmqctl add_user admin admin
sudo rabbitmqctl set_user_tags admin administrator
sudo rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
```

#### 1.6 Verify Installation
```bash
# Check RabbitMQ status
sudo rabbitmqctl status

# Check if management interface is accessible
curl -u admin:admin http://localhost:15672/api/overview
```

### Method 2: Docker Installation (Alternative)

#### 2.1 Run RabbitMQ Container
```bash
# Create a named volume for data persistence
docker volume create rabbitmq_data

# Run RabbitMQ container
docker run -d \
  --name cicd-rabbitmq \
  --hostname rabbitmq \
  -p 5672:5672 \
  -p 15672:15672 \
  -e RABBITMQ_DEFAULT_USER=admin \
  -e RABBITMQ_DEFAULT_PASS=admin \
  -v rabbitmq_data:/var/lib/rabbitmq \
  rabbitmq:3.12-management
```

#### 2.2 Verify Container Status
```bash
# Check container status
docker ps | grep rabbitmq

# Check container health
docker inspect cicd-rabbitmq | grep -A 5 "Health"
```

## Configuration

### Default Configuration

| Setting | Value | Description |
|---------|-------|-------------|
| Host | localhost | RabbitMQ server host |
| Port | 5672 | AMQP port for client connections |
| Management Port | 15672 | Web management interface port |
| Username | admin | Default administrator username |
| Password | admin | Default administrator password |
| Virtual Host | / | Default virtual host |

### Queue Configuration

The CI/CD system automatically creates the following queues:

| Queue Name | Purpose | Type |
|------------|---------|------|
| `cicd.job.queue` | Main job execution queue | Durable |
| `cicd.job.dlq` | Dead letter queue for failed jobs | Durable |
| `cicd.job.status.queue` | Job status updates queue | Durable |

### Exchange Configuration

| Exchange Name | Type | Purpose |
|---------------|------|---------|
| `cicd.job.exchange` | Direct | Job execution routing |
| `cicd.job.status.exchange` | Direct | Job status routing |

## Verification

### 3.1 Test Connection
```bash
# Run the connection test script
./test-rabbitmq-connection.sh

# Or test manually using rabbitmqctl
sudo rabbitmqctl status
```

### 3.2 Access Management Interface
1. Open web browser
2. Navigate to: http://localhost:15672
3. Login with credentials:
   - Username: `admin`
   - Password: `admin`
4. Verify queues are created (may take a moment after service startup)

### 3.3 Check Queue Status
```bash
# List all queues
sudo rabbitmqctl list_queues name messages consumers

# Expected output:
# name                    messages  consumers
# cicd.job.queue         0         1
# cicd.job.dlq           0         0
# cicd.job.status.queue  0         1
```

## Troubleshooting

### Common Issues

#### Issue 1: Port Already in Use
```bash
# Check what's using the ports
lsof -i :5672
lsof -i :15672

# Kill processes using the ports
sudo kill -9 <PID>

# Or change ports in docker-compose.yml
```

#### Issue 2: Service Won't Start
```bash
# Check systemd service status
sudo systemctl status rabbitmq-server

# Check available disk space
df -h

# Check RabbitMQ logs
sudo journalctl -u rabbitmq-server -f
```

#### Issue 3: Permission Denied
```bash
# Fix RabbitMQ data directory permissions
sudo chown -R rabbitmq:rabbitmq /var/lib/rabbitmq

# Fix log directory permissions
sudo chown -R rabbitmq:rabbitmq /var/log/rabbitmq
```

#### Issue 4: Connection Refused
```bash
# Check if RabbitMQ is fully started
sudo rabbitmqctl status

# Wait for startup to complete (usually 30-60 seconds)
sleep 60

# Test connection again
sudo rabbitmqctl status

# Check if ports are listening
sudo netstat -tlnp | grep :5672
sudo netstat -tlnp | grep :15672
```

### Log Analysis

#### View Application Logs
```bash
# View recent logs
sudo journalctl -u rabbitmq-server --tail 100

# Follow logs in real-time
sudo journalctl -u rabbitmq-server -f

# View logs with timestamps
sudo journalctl -u rabbitmq-server -t
```

#### Check RabbitMQ Logs
```bash
# View RabbitMQ application logs
sudo tail -f /var/log/rabbitmq/rabbit@$(hostname).log

# View startup logs
sudo tail -f /var/log/rabbitmq/rabbit@$(hostname)-startup.log

# View error logs
sudo tail -f /var/log/rabbitmq/rabbit@$(hostname)-error.log
```

## Security Considerations

### Production Setup

#### 1. Change Default Credentials
```bash
# Stop container
docker stop cicd-rabbitmq

# Remove container
docker rm cicd-rabbitmq

# Run with custom credentials
docker run -d \
  --name cicd-rabbitmq \
  --hostname rabbitmq \
  -p 5672:5672 \
  -p 15672:15672 \
  -e RABBITMQ_DEFAULT_USER=your_username \
  -e RABBITMQ_DEFAULT_PASS=your_secure_password \
  -v rabbitmq_data:/var/lib/rabbitmq \
  rabbitmq:3.12-management
```

#### 2. Enable SSL/TLS
```bash
# Create SSL certificates directory
mkdir -p rabbitmq-ssl

# Generate self-signed certificate (for testing)
openssl req -x509 -newkey rsa:4096 -keyout rabbitmq-ssl/key.pem -out rabbitmq-ssl/cert.pem -days 365 -nodes

# Run with SSL configuration
docker run -d \
  --name cicd-rabbitmq \
  --hostname rabbitmq \
  -p 5671:5671 \
  -p 15671:15671 \
  -e RABBITMQ_DEFAULT_USER=admin \
  -e RABBITMQ_DEFAULT_PASS=admin \
  -e RABBITMQ_SSL_CERTFILE=/etc/ssl/cert.pem \
  -e RABBITMQ_SSL_KEYFILE=/etc/ssl/key.pem \
  -v $(pwd)/rabbitmq-ssl:/etc/ssl \
  -v rabbitmq_data:/var/lib/rabbitmq \
  rabbitmq:3.12-management
```

#### 3. Network Security
```bash
# Create custom network
docker network create --driver bridge cicd-network

# Run with custom network
docker run -d \
  --name cicd-rabbitmq \
  --network cicd-network \
  --hostname rabbitmq \
  -p 5672:5672 \
  -p 15672:15672 \
  -e RABBITMQ_DEFAULT_USER=admin \
  -e RABBITMQ_DEFAULT_PASS=admin \
  -v rabbitmq_data:/var/lib/rabbitmq \
  rabbitmq:3.12-management
```

## Maintenance

### Backup and Restore

#### Backup RabbitMQ Data
```bash
# Stop RabbitMQ
docker stop cicd-rabbitmq

# Create backup
docker run --rm -v rabbitmq_data:/data -v $(pwd):/backup alpine tar czf /backup/rabbitmq-backup-$(date +%Y%m%d).tar.gz -C /data .

# Start RabbitMQ
docker start cicd-rabbitmq
```

#### Restore RabbitMQ Data
```bash
# Stop RabbitMQ
docker stop cicd-rabbitmq

# Remove old data
docker volume rm rabbitmq_data
docker volume create rabbitmq_data

# Restore from backup
docker run --rm -v rabbitmq_data:/data -v $(pwd):/backup alpine tar xzf /backup/rabbitmq-backup-YYYYMMDD.tar.gz -C /data

# Start RabbitMQ
docker start cicd-rabbitmq
```

### Monitoring

#### Health Check
```bash
# Check RabbitMQ status
sudo rabbitmqctl status

# Check memory usage
sudo rabbitmqctl status | grep -A 10 "Memory"

# Check disk usage
sudo rabbitmqctl status | grep -A 5 "Disk"
```

#### Performance Monitoring
```bash
# Monitor queue lengths
watch -n 5 'sudo rabbitmqctl list_queues name messages consumers'

# Monitor connections
sudo rabbitmqctl list_connections

# Monitor channels
sudo rabbitmqctl list_channels
```

## Cleanup

### Stop RabbitMQ
```bash
# Stop RabbitMQ service
sudo systemctl stop rabbitmq-server

# Disable auto-start on boot
sudo systemctl disable rabbitmq-server
```

### Remove Data (Use with Caution)
```bash
# Stop RabbitMQ first
sudo systemctl stop rabbitmq-server

# Remove RabbitMQ data directory (this will delete all data)
sudo rm -rf /var/lib/rabbitmq

# Remove RabbitMQ logs
sudo rm -rf /var/log/rabbitmq
```

### Complete Cleanup
```bash
# Stop and disable service
sudo systemctl stop rabbitmq-server
sudo systemctl disable rabbitmq-server

# Remove RabbitMQ package
sudo apt remove rabbitmq-server  # Ubuntu/Debian
# or
sudo yum remove rabbitmq-server  # CentOS/RHEL
# or
brew uninstall rabbitmq          # macOS

# Remove configuration files
sudo rm -rf /etc/rabbitmq
sudo rm -rf /var/lib/rabbitmq
sudo rm -rf /var/log/rabbitmq
```

## Integration with CI/CD System

### Service Configuration

The CI/CD services are configured to connect to RabbitMQ with the following settings:

```yaml
# application.yml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: admin
    password: admin
    virtual-host: /
    connection-timeout: 15000
    listener:
      simple:
        acknowledge-mode: auto
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 1000
          max-interval: 10000
          multiplier: 2.0
```

### Queue Dependencies

The CI/CD system depends on the following RabbitMQ components:

1. **Queues**: Created automatically by the services
2. **Exchanges**: Created automatically by the services
3. **Bindings**: Created automatically by the services
4. **Dead Letter Queue**: Handles failed messages

### Testing Integration

```bash
# Run integration tests
./test-rabbitmq.sh

# Test with real pipeline
cd /path/to/test-project
./test-cicd.sh
```

## Support

### Getting Help

1. Check the troubleshooting section above
2. Review RabbitMQ logs: `sudo journalctl -u rabbitmq-server`
3. Check service logs for connection errors
4. Verify network connectivity: `telnet localhost 5672`

### Useful Commands

```bash
# Quick status check
sudo rabbitmqctl status

# List all queues
sudo rabbitmqctl list_queues

# List all exchanges
sudo rabbitmqctl list_exchanges

# List all bindings
sudo rabbitmqctl list_bindings

# Reset RabbitMQ (removes all data)
sudo rabbitmqctl stop_app
sudo rabbitmqctl reset
sudo rabbitmqctl start_app

# Add a new user
sudo rabbitmqctl add_user username password

# Set user permissions
sudo rabbitmqctl set_permissions -p / username ".*" ".*" ".*"

# Delete a user
sudo rabbitmqctl delete_user username

# List all users
sudo rabbitmqctl list_users
```

## Conclusion

This guide provides comprehensive instructions for setting up RabbitMQ for the CI/CD system. Follow the steps carefully, and refer to the troubleshooting section if you encounter any issues. The system is designed to work out-of-the-box with the default configuration, but you can customize it according to your specific requirements.
