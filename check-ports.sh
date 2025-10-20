#!/bin/bash

# CI/CD System Port Check Script
# Check usage status of all related ports

set -e

# Color definitions
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}=== CI/CD System Port Status Check ===${NC}"
echo

# Check port 5433 (PostgreSQL)
if lsof -i :5433 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ Port 5433 (PostgreSQL CI/CD): Occupied${NC}"
    lsof -i :5433 | head -2 | tail -1
else
    echo -e "${RED}❌ Port 5433 (PostgreSQL CI/CD): Free${NC}"
fi
echo

# Check port 5672 (RabbitMQ AMQP)
if lsof -i :5672 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ Port 5672 (RabbitMQ AMQP): Occupied${NC}"
    lsof -i :5672 | head -2 | tail -1
else
    echo -e "${RED}❌ Port 5672 (RabbitMQ AMQP): Free${NC}"
fi
echo

# Check port 15672 (RabbitMQ Management)
if lsof -i :15672 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ Port 15672 (RabbitMQ Management): Occupied${NC}"
    lsof -i :15672 | head -2 | tail -1
else
    echo -e "${RED}❌ Port 15672 (RabbitMQ Management): Free${NC}"
fi
echo

# Check port 8080 (Pipeline Service)
if lsof -i :8080 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ Port 8080 (Pipeline Service): Occupied${NC}"
    lsof -i :8080 | head -2 | tail -1
else
    echo -e "${RED}❌ Port 8080 (Pipeline Service): Free${NC}"
fi
echo

# Check port 8082 (Job Executor Service)
if lsof -i :8082 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ Port 8082 (Job Executor Service): Occupied${NC}"
    lsof -i :8082 | head -2 | tail -1
else
    echo -e "${RED}❌ Port 8082 (Job Executor Service): Free${NC}"
fi
echo

# Check duplicate processes
echo -e "${BLUE}=== Check Duplicate Processes ===${NC}"

# Check Pipeline Service
pipeline_count=$(ps aux | grep "cicd-pipeline-service" | grep -v grep | wc -l)
if [ $pipeline_count -gt 1 ]; then
    echo -e "${YELLOW}⚠️  Found $pipeline_count Pipeline Service processes${NC}"
    ps aux | grep "cicd-pipeline-service" | grep -v grep
else
    echo -e "${GREEN}✅ Pipeline Service processes normal${NC}"
fi

# Check Job Executor Service
job_executor_count=$(ps aux | grep "cicd-job-executor-service" | grep -v grep | wc -l)
if [ $job_executor_count -gt 1 ]; then
    echo -e "${YELLOW}⚠️  Found $job_executor_count Job Executor Service processes${NC}"
    ps aux | grep "cicd-job-executor-service" | grep -v grep
else
    echo -e "${GREEN}✅ Job Executor Service processes normal${NC}"
fi

echo
echo -e "${BLUE}=== Port Management Suggestions ===${NC}"
echo "1. Check port status before starting services: ./check-ports.sh"
echo "2. Stop duplicate processes: pkill -f 'service-name'"
echo "3. Free ports: kill -9 <PID>"
echo "4. Restart services: Stop first, then start"