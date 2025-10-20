#!/bin/bash

# RabbitMQ Connection Test Script for CI/CD System
# This script tests the connection and basic functionality of RabbitMQ

set -e

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Configuration variables
RABBITMQ_CONTAINER_NAME="cicd-rabbitmq"
RABBITMQ_HOST="localhost"
RABBITMQ_PORT_AMQP="5672"
RABBITMQ_PORT_MANAGEMENT="15672"
RABBITMQ_USERNAME="admin"
RABBITMQ_PASSWORD="admin"
RABBITMQ_VHOST="/"

# Test results
TESTS_PASSED=0
TESTS_FAILED=0
TOTAL_TESTS=0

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

# Function to run a test
run_test() {
    local test_name="$1"
    local test_command="$2"
    local expected_result="$3"
    
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    print_status "Running test: $test_name"
    
    if eval "$test_command" >/dev/null 2>&1; then
        print_success "✓ $test_name"
        TESTS_PASSED=$((TESTS_PASSED + 1))
        return 0
    else
        print_error "✗ $test_name"
        TESTS_FAILED=$((TESTS_FAILED + 1))
        return 1
    fi
}

# Function to check if Docker is running
check_docker() {
    print_status "Checking Docker status..."
    
    if ! command -v docker >/dev/null 2>&1; then
        print_error "Docker is not installed"
        return 1
    fi
    
    if ! docker info >/dev/null 2>&1; then
        print_error "Docker is not running"
        return 1
    fi
    
    print_success "Docker is running"
    return 0
}

# Function to check if RabbitMQ container exists and is running
check_container() {
    print_status "Checking RabbitMQ container status..."
    
    if ! docker ps --format "table {{.Names}}" | grep -q "^${RABBITMQ_CONTAINER_NAME}$"; then
        print_error "RabbitMQ container '$RABBITMQ_CONTAINER_NAME' is not running"
        print_status "Available containers:"
        docker ps --format "table {{.Names}}\t{{.Status}}"
        return 1
    fi
    
    print_success "RabbitMQ container is running"
    return 0
}

# Function to test RabbitMQ status
test_rabbitmq_status() {
    print_status "Testing RabbitMQ status..."
    
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl status >/dev/null 2>&1; then
        print_success "RabbitMQ is responding to status command"
        return 0
    else
        print_error "RabbitMQ is not responding to status command"
        return 1
    fi
}

# Function to test AMQP port connectivity
test_amqp_port() {
    print_status "Testing AMQP port connectivity..."
    
    if nc -z "$RABBITMQ_HOST" "$RABBITMQ_PORT_AMQP" 2>/dev/null; then
        print_success "AMQP port $RABBITMQ_PORT_AMQP is accessible"
        return 0
    else
        print_error "AMQP port $RABBITMQ_PORT_AMQP is not accessible"
        return 1
    fi
}

# Function to test management port connectivity
test_management_port() {
    print_status "Testing management port connectivity..."
    
    if nc -z "$RABBITMQ_HOST" "$RABBITMQ_PORT_MANAGEMENT" 2>/dev/null; then
        print_success "Management port $RABBITMQ_PORT_MANAGEMENT is accessible"
        return 0
    else
        print_error "Management port $RABBITMQ_PORT_MANAGEMENT is not accessible"
        return 1
    fi
}

# Function to test management interface
test_management_interface() {
    print_status "Testing management interface..."
    
    local response
    response=$(curl -s -w "%{http_code}" -o /dev/null "http://$RABBITMQ_HOST:$RABBITMQ_PORT_MANAGEMENT" 2>/dev/null || echo "000")
    
    if [ "$response" = "200" ]; then
        print_success "Management interface is accessible"
        return 0
    else
        print_error "Management interface returned HTTP $response"
        return 1
    fi
}

# Function to test authentication
test_authentication() {
    print_status "Testing RabbitMQ authentication..."
    
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl authenticate_user "$RABBITMQ_USERNAME" "$RABBITMQ_PASSWORD" >/dev/null 2>&1; then
        print_success "Authentication successful"
        return 0
    else
        print_error "Authentication failed"
        return 1
    fi
}

# Function to test queue management
test_queue_management() {
    print_status "Testing queue management..."
    
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_queues >/dev/null 2>&1; then
        print_success "Queue management is working"
        return 0
    else
        print_error "Queue management is not working"
        return 1
    fi
}

# Function to test exchange management
test_exchange_management() {
    print_status "Testing exchange management..."
    
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_exchanges >/dev/null 2>&1; then
        print_success "Exchange management is working"
        return 0
    else
        print_error "Exchange management is not working"
        return 1
    fi
}

# Function to test virtual host
test_virtual_host() {
    print_status "Testing virtual host..."
    
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_vhosts | grep -q "^$RABBITMQ_VHOST$"; then
        print_success "Virtual host '$RABBITMQ_VHOST' exists"
        return 0
    else
        print_error "Virtual host '$RABBITMQ_VHOST' does not exist"
        return 1
    fi
}

# Function to test message publishing (basic)
test_message_publishing() {
    print_status "Testing basic message publishing..."
    
    # Create a test queue using rabbitmqadmin with authentication
    local test_queue="test_queue_$(date +%s)"
    
    # Create queue using rabbitmqadmin with admin credentials
    if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqadmin -u admin -p admin declare queue name="$test_queue" >/dev/null 2>&1; then
        # Publish a test message using rabbitmqadmin with admin credentials
        if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqadmin -u admin -p admin publish exchange=amq.default routing_key="$test_queue" payload="test_message" >/dev/null 2>&1; then
            # Check if message was published
            local message_count
            message_count=$(docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_queues name messages | grep "$test_queue" | awk '{print $2}' || echo "0")
            
            if [ "$message_count" -gt 0 ]; then
                print_success "Message publishing is working"
                # Clean up test queue
                docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqadmin -u admin -p admin delete queue name="$test_queue" >/dev/null 2>&1 || true
                return 0
            else
                print_error "Message was not published successfully"
                return 1
            fi
        else
            print_error "Failed to publish test message"
            return 1
        fi
    else
        print_error "Failed to create test queue"
        return 1
    fi
}

# Function to test CI/CD specific queues
test_cicd_queues() {
    print_status "Testing CI/CD specific queues..."
    
    local queues=("cicd.job.queue" "cicd.job.dlq" "cicd.job.status.queue")
    local all_queues_exist=true
    
    for queue in "${queues[@]}"; do
        if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_queues name | grep -q "^$queue$"; then
            print_success "Queue '$queue' exists"
        else
            print_warning "Queue '$queue' does not exist (will be created when services start)"
        fi
    done
    
    return 0
}

# Function to test CI/CD specific exchanges
test_cicd_exchanges() {
    print_status "Testing CI/CD specific exchanges..."
    
    local exchanges=("cicd.job.exchange" "cicd.job.status.exchange")
    local all_exchanges_exist=true
    
    for exchange in "${exchanges[@]}"; do
        if docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_exchanges name | grep -q "^$exchange$"; then
            print_success "Exchange '$exchange' exists"
        else
            print_warning "Exchange '$exchange' does not exist (will be created when services start)"
        fi
    done
    
    return 0
}

# Function to display connection information
display_connection_info() {
    print_status "RabbitMQ Connection Information:"
    echo
    echo "  Host: $RABBITMQ_HOST"
    echo "  AMQP Port: $RABBITMQ_PORT_AMQP"
    echo "  Management Port: $RABBITMQ_PORT_MANAGEMENT"
    echo "  Username: $RABBITMQ_USERNAME"
    echo "  Password: $RABBITMQ_PASSWORD"
    echo "  Virtual Host: $RABBITMQ_VHOST"
    echo
    echo "  Management Interface: http://$RABBITMQ_HOST:$RABBITMQ_PORT_MANAGEMENT"
    echo "  Container Name: $RABBITMQ_CONTAINER_NAME"
    echo
}

# Function to display detailed status
display_detailed_status() {
    print_status "Detailed RabbitMQ Status:"
    echo
    echo "=== Container Status ==="
    docker ps --filter "name=$RABBITMQ_CONTAINER_NAME" --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
    echo
    
    echo "=== RabbitMQ Status ==="
    docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl status | head -20
    echo
    
    echo "=== Queues ==="
    docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_queues name messages consumers
    echo
    
    echo "=== Exchanges ==="
    docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_exchanges name type
    echo
    
    echo "=== Virtual Hosts ==="
    docker exec "$RABBITMQ_CONTAINER_NAME" rabbitmqctl list_vhosts
    echo
}

# Function to show usage
show_usage() {
    echo "Usage: $0 [OPTIONS]"
    echo
    echo "Options:"
    echo "  -h, --help              Show this help message"
    echo "  -c, --container NAME    RabbitMQ container name (default: $RABBITMQ_CONTAINER_NAME)"
    echo "  -H, --host HOST         RabbitMQ host (default: $RABBITMQ_HOST)"
    echo "  -p, --port PORT         AMQP port (default: $RABBITMQ_PORT_AMQP)"
    echo "  -m, --mgmt-port PORT    Management port (default: $RABBITMQ_PORT_MANAGEMENT)"
    echo "  -u, --username USER     Username (default: $RABBITMQ_USERNAME)"
    echo "  -P, --password PASS     Password (default: $RABBITMQ_PASSWORD)"
    echo "  -v, --vhost VHOST       Virtual host (default: $RABBITMQ_VHOST)"
    echo "  -d, --detailed          Show detailed status information"
    echo "  -q, --quiet             Quiet mode (only show results)"
    echo
    echo "Examples:"
    echo "  $0                      # Run all tests with default settings"
    echo "  $0 -d                   # Run tests and show detailed status"
    echo "  $0 -q                   # Run tests in quiet mode"
    echo "  $0 -c my-rabbitmq       # Test specific container"
}

# Function to run all tests
run_all_tests() {
    print_status "Starting RabbitMQ connection tests..."
    echo
    
    # Basic connectivity tests
    run_test "Docker is running" "check_docker"
    run_test "RabbitMQ container is running" "check_container"
    run_test "RabbitMQ status command" "test_rabbitmq_status"
    run_test "AMQP port connectivity" "test_amqp_port"
    run_test "Management port connectivity" "test_management_port"
    run_test "Management interface accessibility" "test_management_interface"
    
    # Authentication and management tests
    run_test "Authentication" "test_authentication"
    run_test "Queue management" "test_queue_management"
    run_test "Exchange management" "test_exchange_management"
    run_test "Virtual host exists" "test_virtual_host"
    
    # Message handling tests
    run_test "Message publishing" "test_message_publishing"
    
    # CI/CD specific tests
    run_test "CI/CD queues" "test_cicd_queues"
    run_test "CI/CD exchanges" "test_cicd_exchanges"
    
    echo
    print_status "Test Results Summary:"
    echo "  Total Tests: $TOTAL_TESTS"
    echo "  Passed: $TESTS_PASSED"
    echo "  Failed: $TESTS_FAILED"
    
    if [ $TESTS_FAILED -eq 0 ]; then
        print_success "All tests passed! RabbitMQ is ready for CI/CD system."
        return 0
    else
        print_error "Some tests failed. Please check the issues above."
        return 1
    fi
}

# Parse command line arguments
QUIET=false
DETAILED=false

while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--help)
            show_usage
            exit 0
            ;;
        -c|--container)
            RABBITMQ_CONTAINER_NAME="$2"
            shift 2
            ;;
        -H|--host)
            RABBITMQ_HOST="$2"
            shift 2
            ;;
        -p|--port)
            RABBITMQ_PORT_AMQP="$2"
            shift 2
            ;;
        -m|--mgmt-port)
            RABBITMQ_PORT_MANAGEMENT="$2"
            shift 2
            ;;
        -u|--username)
            RABBITMQ_USERNAME="$2"
            shift 2
            ;;
        -P|--password)
            RABBITMQ_PASSWORD="$2"
            shift 2
            ;;
        -v|--vhost)
            RABBITMQ_VHOST="$2"
            shift 2
            ;;
        -d|--detailed)
            DETAILED=true
            shift
            ;;
        -q|--quiet)
            QUIET=true
            shift
            ;;
        *)
            print_error "Unknown option: $1"
            show_usage
            exit 1
            ;;
    esac
done

# Main execution
main() {
    if [ "$QUIET" = false ]; then
        echo "=========================================="
        echo "RabbitMQ Connection Test for CI/CD System"
        echo "=========================================="
        echo
    fi
    
    # Run all tests
    if run_all_tests; then
        if [ "$QUIET" = false ]; then
            echo
            display_connection_info
        fi
        
        if [ "$DETAILED" = true ]; then
            display_detailed_status
        fi
        
        exit 0
    else
        if [ "$QUIET" = false ]; then
            echo
            print_status "Troubleshooting tips:"
            echo "  1. Make sure RabbitMQ container is running: docker ps | grep rabbitmq"
            echo "  2. Check container logs: docker logs $RABBITMQ_CONTAINER_NAME"
            echo "  3. Verify ports are accessible: nc -z $RABBITMQ_HOST $RABBITMQ_PORT_AMQP"
            echo "  4. Check management interface: curl http://$RABBITMQ_HOST:$RABBITMQ_PORT_MANAGEMENT"
            echo "  5. Run setup script: ./setup-rabbitmq.sh"
        fi
        exit 1
    fi
}

# Run main function
main "$@"
