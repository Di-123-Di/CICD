#!/bin/bash

# CI/CD Service Health Check and Auto-Restart Script
# This script monitors the CI/CD services and restarts them if they fail

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Service configurations
PIPELINE_SERVICE_PORT=8080
JOB_EXECUTOR_SERVICE_PORT=8082
PIPELINE_SERVICE_NAME="cicd-pipeline-service"
JOB_EXECUTOR_SERVICE_NAME="cicd-job-executor-service"

# Log file
LOG_FILE="/Users/di/tb-cicd/health-check.log"

# Function to log messages
log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a "$LOG_FILE"
}

# Function to check if a service is running
check_service() {
    local port=$1
    local service_name=$2
    
    if lsof -i :$port > /dev/null 2>&1; then
        return 0  # Service is running
    else
        return 1  # Service is not running
    fi
}

# Function to restart a service
restart_service() {
    local service_name=$1
    local port=$2
    
    log "${YELLOW}Restarting $service_name on port $port...${NC}"
    
    # Kill existing process if any
    pkill -f "$service_name" || true
    sleep 2
    
    # Start the service
    if [ "$service_name" = "$PIPELINE_SERVICE_NAME" ]; then
        cd /Users/di/tb-cicd/cicd-pipeline-service
        nohup mvn spring-boot:run > pipeline-service.log 2>&1 &
    elif [ "$service_name" = "$JOB_EXECUTOR_SERVICE_NAME" ]; then
        cd /Users/di/tb-cicd/cicd-job-executor-service
        nohup mvn spring-boot:run > service.log 2>&1 &
    fi
    
    # Wait for service to start
    local max_attempts=30
    local attempt=0
    
    while [ $attempt -lt $max_attempts ]; do
        if check_service $port $service_name; then
            log "${GREEN}$service_name is now running on port $port${NC}"
            return 0
        fi
        sleep 2
        attempt=$((attempt + 1))
    done
    
    log "${RED}Failed to start $service_name after $max_attempts attempts${NC}"
    return 1
}

# Function to check and restart services
check_and_restart_services() {
    local pipeline_restarted=false
    local job_executor_restarted=false
    
    # Check Pipeline Service
    if ! check_service $PIPELINE_SERVICE_PORT $PIPELINE_SERVICE_NAME; then
        log "${RED}Pipeline Service is not running on port $PIPELINE_SERVICE_PORT${NC}"
        if restart_service $PIPELINE_SERVICE_NAME $PIPELINE_SERVICE_PORT; then
            pipeline_restarted=true
        fi
    else
        log "${GREEN}Pipeline Service is running on port $PIPELINE_SERVICE_PORT${NC}"
    fi
    
    # Check Job Executor Service
    if ! check_service $JOB_EXECUTOR_SERVICE_PORT $JOB_EXECUTOR_SERVICE_NAME; then
        log "${RED}Job Executor Service is not running on port $JOB_EXECUTOR_SERVICE_PORT${NC}"
        if restart_service $JOB_EXECUTOR_SERVICE_NAME $JOB_EXECUTOR_SERVICE_PORT; then
            job_executor_restarted=true
        fi
    else
        log "${GREEN}Job Executor Service is running on port $JOB_EXECUTOR_SERVICE_PORT${NC}"
    fi
    
    # Summary
    if [ "$pipeline_restarted" = true ] || [ "$job_executor_restarted" = true ]; then
        log "${YELLOW}Services restarted. Waiting 10 seconds for stabilization...${NC}"
        sleep 10
    fi
}

# Main execution
main() {
    log "Starting CI/CD Service Health Check..."
    
    # Check if we're in the right directory
    if [ ! -f "/Users/di/tb-cicd/pom.xml" ]; then
        log "${RED}Error: Not in CI/CD project directory${NC}"
        exit 1
    fi
    
    # Check and restart services
    check_and_restart_services
    
    log "Health check completed"
}

# Run main function
main "$@"
