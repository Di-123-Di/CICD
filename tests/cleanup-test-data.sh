#!/bin/bash

# Test Data Cleanup Script
# This script cleans up test data and containers after E2E tests

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

echo -e "${BLUE}=== E2E Test Data Cleanup ===${NC}"
echo

# Stop and remove test containers
print_status "Stopping and removing test containers..."

# Stop test containers
docker stop postgres-test rabbitmq-test pipeline-service-test job-executor-service-test test-data-setup 2>/dev/null || true

# Remove test containers
docker rm postgres-test rabbitmq-test pipeline-service-test job-executor-service-test test-data-setup 2>/dev/null || true

print_success "Test containers stopped and removed"

# Remove test networks
print_status "Removing test networks..."

docker network rm cicd-test-network 2>/dev/null || true

print_success "Test networks removed"

# Remove test volumes
print_status "Removing test volumes..."

docker volume rm cicd-test-network_postgres_test_data 2>/dev/null || true
docker volume rm cicd-test-network_rabbitmq_test_data 2>/dev/null || true

print_success "Test volumes removed"

# Clean up test database data (if using local PostgreSQL)
print_status "Cleaning up test database data..."

# Check if local PostgreSQL is running
if pg_isready -h localhost -p 5433 -U cicd_user 2>/dev/null; then
    PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "
        DELETE FROM job_executions WHERE pipeline_name LIKE 'test-%' OR pipeline_name LIKE 'e2e-%';
        DELETE FROM stage_executions WHERE pipeline_name LIKE 'test-%' OR pipeline_name LIKE 'e2e-%';
        DELETE FROM pipeline_executions WHERE pipeline_name LIKE 'test-%' OR pipeline_name LIKE 'e2e-%';
    " 2>/dev/null || true
    
    print_success "Test database data cleaned"
else
    print_warning "Local PostgreSQL not running, skipping database cleanup"
fi

# Clean up RabbitMQ test queues
print_status "Cleaning up RabbitMQ test queues..."

# Check if RabbitMQ is running
if docker ps | grep -q cicd-rabbitmq; then
    docker exec cicd-rabbitmq rabbitmqctl delete_queue test.job.queue 2>/dev/null || true
    docker exec cicd-rabbitmq rabbitmqctl delete_queue test.job.dlq 2>/dev/null || true
    docker exec cicd-rabbitmq rabbitmqctl delete_queue test.job.status.queue 2>/dev/null || true
    
    print_success "RabbitMQ test queues cleaned"
else
    print_warning "RabbitMQ not running, skipping queue cleanup"
fi

# Clean up temporary test files
print_status "Cleaning up temporary test files..."

# Remove any temporary test directories
find /tmp -name "cicd-test-*" -type d -exec rm -rf {} + 2>/dev/null || true
find /tmp -name "bats-test-*" -type d -exec rm -rf {} + 2>/dev/null || true

print_success "Temporary test files cleaned"

# Clean up Docker images (optional)
if [ "$1" = "--clean-images" ]; then
    print_status "Cleaning up test Docker images..."
    
    # Remove test images
    docker rmi cicd-pipeline-service_test cicd-job-executor-service_test 2>/dev/null || true
    
    # Remove dangling images
    docker image prune -f 2>/dev/null || true
    
    print_success "Test Docker images cleaned"
fi

# Clean up test logs
print_status "Cleaning up test logs..."

# Remove test log files
rm -f /tmp/cicd-test-*.log 2>/dev/null || true
rm -f /tmp/bats-test-*.log 2>/dev/null || true

print_success "Test logs cleaned"

# Summary
echo
print_success "E2E test data cleanup completed successfully!"
echo
echo "Cleaned up:"
echo "  - Test containers (postgres-test, rabbitmq-test, pipeline-service-test, job-executor-service-test, test-data-setup)"
echo "  - Test networks (cicd-test-network)"
echo "  - Test volumes (postgres_test_data, rabbitmq_test_data)"
echo "  - Test database data (test-* and e2e-* pipelines)"
echo "  - RabbitMQ test queues"
echo "  - Temporary test files and directories"
echo "  - Test logs"
if [ "$1" = "--clean-images" ]; then
    echo "  - Test Docker images"
fi
echo
echo "Usage: $0 [--clean-images]"
echo "  --clean-images: Also remove test Docker images"
