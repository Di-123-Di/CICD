#!/bin/bash

# RabbitMQ Setup Script for CI/CD System
# This script automates the setup and configuration of RabbitMQ for the CI/CD system
# Supports both Docker and local installations

set -e

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Configuration variables
RABBITMQ_CONTAINER_NAME="cicd-rabbitmq"
RABBITMQ_IMAGE="rabbitmq:3.12-management"
RABBITMQ_PORT_AMQP="5672"
RABBITMQ_PORT_MANAGEMENT="15672"
RABBITMQ_USERNAME="admin"
RABBITMQ_PASSWORD="admin"
RABBITMQ_VHOST="/"
VOLUME_NAME="rabbitmq_data"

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

# Function to check if command exists
command_exists() {
    command -v "$1" >/dev/null 2>&1
}

# Function to check if Docker is running
check_docker() {
    print_status "Checking Docker installation and status..."
    
    if ! command_exists docker; then
        print_error "Docker is not installed. Please install Docker first."
        print_status "Visit: https://docs.docker.com/get-docker/"
        exit 1
    fi
    
    if ! docker info >/dev/null 2>&1; then
        print_error "Docker is not running. Please start Docker first."
        exit 1
    fi
    
    print_success "Docker is installed and running"
}

# Function to check if Docker Compose is available
check_docker_compose() {
    print_status "Checking Docker Compose availability..."
    
    if command_exists docker-compose; then
        COMPOSE_CMD="docker-compose"
    elif docker compose version >/dev/null 2>&1; then
        COMPOSE_CMD="docker compose"
    else
        print_error "Docker Compose is not available. Please install Docker Compose first."
        print_status "Visit: https://docs.docker.com/compose/install/"
        exit 1
    fi
    
    print_success "Docker Compose is available"
}

# Function to check if ports are available
check_ports() {
    print_status "Checking if required ports are available..."
    
    local ports=("$RABBITMQ_PORT_AMQP" "$RABBITMQ_PORT_MANAGEMENT")
    
    for port in "${ports[@]}"; do
        if lsof -i ":$port" >/dev/null 2>&1; then
            print_warning "Port $port is already in use"
            print_status "Processes using port $port:"
            lsof -i ":$port"
            
            read -p "Do you want to continue anyway? (y/N): " -n 1 -r
            echo
            if [[ ! $REPLY =~ ^[Yy]$ ]]; then
                print_error "Setup cancelled by user"
                exit 1
            fi
        else
            print_success "Port $port is available"
        fi
    done
}

# Function to create Docker volume
create_volume() {
    print_status "Creating Docker volume for RabbitMQ data persistence..."
    
    if docker volume inspect "$VOLUME_NAME" >/dev/null 2>&1; then
        print_warning "Volume $VOLUME_NAME already exists"
        read -p "Do you want to recreate it? This will delete existing data. (y/N): " -n 1 -r
        echo
        if [[ $REPLY =~ ^[Yy]$ ]]; then
            print_status "Removing existing volume..."
            docker volume rm "$VOLUME_NAME"
            print_status "Creating new volume..."
            docker volume create "$VOLUME_NAME"
            print_success "Volume recreated successfully"
        else
            print_status "Using existing volume"
        fi
    else
        docker volume create "$VOLUME_NAME"
        print_success "Volume created successfully"
    fi
}

# Function to start RabbitMQ using Docker Compose
start_with_docker_compose() {
    print_status "Starting RabbitMQ using Docker Compose..."
    
    # Check if docker-compose.yml exists
    if [ ! -f "docker-compose.yml" ]; then
        print_error "docker-compose.yml not found in current directory"
        print_status "Please run this script from the project root directory"
        exit 1
    fi
    
    # Start RabbitMQ service
    $COMPOSE_CMD up -d rabbitmq
    
    print_success "RabbitMQ started using Docker Compose"
}

# Function to start RabbitMQ using Docker run
start_with_docker_run() {
    print_status "Starting RabbitMQ using Docker run..."
    
    # Check if container already exists
    if docker ps -a --format "table {{.Names}}" | grep -q "^${RABBITMQ_CONTAINER_NAME}$"; then
        print_warning "Container $RABBITMQ_CONTAINER_NAME already exists"
        read -p "Do you want to remove and recreate it? (y/N): " -n 1 -r
        echo
        if [[ $REPLY =~ ^[Yy]$ ]]; then
            print_status "Stopping and removing existing container..."
            docker stop "$RABBITMQ_CONTAINER_NAME" >/dev/null 2>&1 || true
            docker rm "$RABBITMQ_CONTAINER_NAME" >/dev/null 2>&1 || true
        else
            print_status "Starting existing container..."
            docker start "$RABBITMQ_CONTAINER_NAME"
            wait_for_rabbitmq
            return
        fi
    fi
    
    # Run RabbitMQ container
    docker run -d \
        --name "$RABBITMQ_CONTAINER_NAME" \
        --hostname rabbitmq \
        -p "$RABBITMQ_PORT_AMQP:$RABBITMQ_PORT_AMQP" \
        -p "$RABBITMQ_PORT_MANAGEMENT:$RABBITMQ_PORT_MANAGEMENT" \
        -e "RABBITMQ_DEFAULT_USER=$RABBITMQ_USERNAME" \
        -e "RABBITMQ_DEFAULT_PASS=$RABBITMQ_PASSWORD" \
        -e "RABBITMQ_DEFAULT_VHOST=$RABBITMQ_VHOST" \
        -v "$VOLUME_NAME:/var/lib/rabbitmq" \
        --restart unless-stopped \
        "$RABBITMQ_IMAGE"
    
    print_success "RabbitMQ container started"
}

# Function to wait for RabbitMQ to be ready
wait_for_rabbitmq() {
    print_status "Waiting for RabbitMQ to be ready..."
    
    local max_attempts=30
    local attempt=1
    
    while [ $attempt -le $max_attempts ]; do
        if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl status >/dev/null 2>&1; then
            print_success "RabbitMQ is ready"
            return 0
        fi
        
        print_status "Attempt $attempt/$max_attempts - RabbitMQ not ready yet, waiting 2 seconds..."
        sleep 2
        ((attempt++))
    done
    
    print_error "RabbitMQ failed to start within expected time"
    print_status "Checking container logs..."
    docker logs "$RABBITMQ_CONTAINER_NAME"
    exit 1
}

# Function to verify RabbitMQ setup
verify_setup() {
    print_status "Verifying RabbitMQ setup..."
    
    # Check container status
    if ! docker ps --format "table {{.Names}}" | grep -q "^${RABBITMQ_CONTAINER_NAME}$"; then
        print_error "RabbitMQ container is not running"
        exit 1
    fi
    
    # Check RabbitMQ status
    if ! docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl status >/dev/null 2>&1; then
        print_error "RabbitMQ is not responding"
        exit 1
    fi
    
    # Check management interface
    if ! curl -s -f "http://localhost:$RABBITMQ_PORT_MANAGEMENT" >/dev/null 2>&1; then
        print_warning "Management interface is not accessible"
    else
        print_success "Management interface is accessible"
    fi
    
    print_success "RabbitMQ setup verification completed"
}

# Function to display connection information
display_connection_info() {
    print_status "RabbitMQ Connection Information:"
    echo
    echo "  Host: localhost"
    echo "  AMQP Port: $RABBITMQ_PORT_AMQP"
    echo "  Management Port: $RABBITMQ_PORT_MANAGEMENT"
    echo "  Username: $RABBITMQ_USERNAME"
    echo "  Password: $RABBITMQ_PASSWORD"
    echo "  Virtual Host: $RABBITMQ_VHOST"
    echo
    echo "  Management Interface: http://localhost:$RABBITMQ_PORT_MANAGEMENT"
    echo "  Container Name: $RABBITMQ_CONTAINER_NAME"
    echo
}

# Function to run basic tests
run_basic_tests() {
    print_status "Running basic RabbitMQ tests..."
    
    # Test 1: Check container status
    print_status "Test 1: Checking container status..."
    if docker ps --format "table {{.Names}}" | grep -q "^${RABBITMQ_CONTAINER_NAME}$"; then
        print_success "Container is running"
    else
        print_error "Container is not running"
        return 1
    fi
    
    # Test 2: Check RabbitMQ status
    print_status "Test 2: Checking RabbitMQ status..."
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl status >/dev/null 2>&1; then
        print_success "RabbitMQ is responding"
    else
        print_error "RabbitMQ is not responding"
        return 1
    fi
    
    # Test 3: Check management interface
    print_status "Test 3: Checking management interface..."
    if curl -s -f "http://localhost:$RABBITMQ_PORT_MANAGEMENT" >/dev/null 2>&1; then
        print_success "Management interface is accessible"
    else
        print_warning "Management interface is not accessible"
    fi
    
    # Test 4: Check if queues will be created (this happens when services start)
    print_status "Test 4: Checking queue creation capability..."
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_queues >/dev/null 2>&1; then
        print_success "Queue management is working"
    else
        print_error "Queue management is not working"
        return 1
    fi
    
    print_success "All basic tests passed"
}

# Function to show usage
show_usage() {
    echo "Usage: $0 [OPTIONS]"
    echo
    echo "Options:"
    echo "  -h, --help              Show this help message"
    echo "  -m, --method METHOD      Setup method: docker-compose or docker-run (default: docker-compose)"
    echo "  -u, --username USER      RabbitMQ username (default: admin)"
    echo "  -p, --password PASS      RabbitMQ password (default: admin)"
    echo "  -P, --port-amqp PORT     AMQP port (default: 5672)"
    echo "  -M, --port-mgmt PORT     Management port (default: 15672)"
    echo "  -v, --vhost VHOST        Virtual host (default: /)"
    echo "  -t, --test               Run basic tests after setup"
    echo "  -f, --force              Force recreation of existing containers/volumes"
    echo
    echo "Examples:"
    echo "  $0                       # Setup with default settings using docker-compose"
    echo "  $0 -m docker-run         # Setup using docker run command"
    echo "  $0 -u myuser -p mypass   # Setup with custom credentials"
    echo "  $0 -t                    # Setup and run tests"
    echo "  $0 -f                    # Force recreation of existing setup"
}

# Function to cleanup on exit
cleanup() {
    if [ $? -ne 0 ]; then
        print_error "Setup failed. Cleaning up..."
        docker stop "$RABBITMQ_CONTAINER_NAME" >/dev/null 2>&1 || true
        docker rm "$RABBITMQ_CONTAINER_NAME" >/dev/null 2>&1 || true
    fi
}

# Set trap for cleanup
trap cleanup EXIT

# Parse command line arguments
METHOD="docker-compose"
FORCE=false
RUN_TESTS=false

while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--help)
            show_usage
            exit 0
            ;;
        -m|--method)
            METHOD="$2"
            shift 2
            ;;
        -u|--username)
            RABBITMQ_USERNAME="$2"
            shift 2
            ;;
        -p|--password)
            RABBITMQ_PASSWORD="$2"
            shift 2
            ;;
        -P|--port-amqp)
            RABBITMQ_PORT_AMQP="$2"
            shift 2
            ;;
        -M|--port-mgmt)
            RABBITMQ_PORT_MANAGEMENT="$2"
            shift 2
            ;;
        -v|--vhost)
            RABBITMQ_VHOST="$2"
            shift 2
            ;;
        -t|--test)
            RUN_TESTS=true
            shift
            ;;
        -f|--force)
            FORCE=true
            shift
            ;;
        *)
            print_error "Unknown option: $1"
            show_usage
            exit 1
            ;;
    esac
done

# Validate method
if [[ "$METHOD" != "docker-compose" && "$METHOD" != "docker-run" ]]; then
    print_error "Invalid method: $METHOD. Must be 'docker-compose' or 'docker-run'"
    exit 1
fi

# Main execution
main() {
    print_status "Starting RabbitMQ setup for CI/CD system..."
    echo
    
    # Check prerequisites
    check_docker
    check_docker_compose
    check_ports
    
    # Create volume
    create_volume
    
    # Start RabbitMQ
    if [[ "$METHOD" == "docker-compose" ]]; then
        start_with_docker_compose
    else
        start_with_docker_run
    fi
    
    # Wait for RabbitMQ to be ready
    wait_for_rabbitmq
    
    # Verify setup
    verify_setup
    
    # Display connection information
    display_connection_info
    
    # Run tests if requested
    if [[ "$RUN_TESTS" == true ]]; then
        run_basic_tests
    fi
    
    print_success "RabbitMQ setup completed successfully!"
    echo
    print_status "Next steps:"
    echo "  1. Start the CI/CD services to create queues"
    echo "  2. Access the management interface at http://localhost:$RABBITMQ_PORT_MANAGEMENT"
    echo "  3. Run './test-rabbitmq-connection.sh' to test the connection"
    echo "  4. Run './test-rabbitmq.sh' to run integration tests"
}

# Run main function
main "$@"
