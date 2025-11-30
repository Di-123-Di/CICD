#!/bin/bash
# Setup script for connecting local PostgreSQL and RabbitMQ to Minikube
# This script resolves the host.minikube.internal IP and updates Kubernetes Endpoints
# Works on both Linux and macOS

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NAMESPACE="${NAMESPACE:-cicd}"

echo "=== Setting up external services (PostgreSQL & RabbitMQ) for Minikube ==="
echo ""

# Check if kubectl is available
if ! command -v kubectl &> /dev/null; then
    echo "Error: kubectl is not installed or not in PATH"
    exit 1
fi

# Check if minikube is running
if ! minikube status &> /dev/null; then
    echo "Error: Minikube is not running. Please start Minikube first:"
    echo "  minikube start"
    exit 1
fi

# Get the host machine IP that Minikube can reach
# Use multiple methods to reliably resolve host.minikube.internal
echo "Resolving host.minikube.internal IP..."
HOST_IP=""

# Method 1: Use minikube ssh (most reliable and doesn't require creating pods)
echo "  Trying method 1: minikube ssh..."
HOST_IP=$(minikube ssh 'getent hosts host.minikube.internal' 2>/dev/null | awk '{print $1}' | head -n 1 || echo "")

if [ -n "$HOST_IP" ] && [[ "$HOST_IP" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "  ✓ Resolved host.minikube.internal to: $HOST_IP"
else
    HOST_IP=""
fi

# Method 2: Use kubectl run with netshoot (fallback, requires -i but we'll use --rm=false)
if [ -z "$HOST_IP" ] || [ "$HOST_IP" == "" ]; then
    echo "  Trying method 2: DNS resolution from pod..."
    TEMP_POD="temp-netshoot-$$"
    HOST_IP=$(kubectl run -n "${NAMESPACE}" "${TEMP_POD}" --restart=Never --image=nicolaka/netshoot -- \
        getent hosts host.minikube.internal 2>/dev/null | awk '{print $1}' | head -n 1 || echo "")
    kubectl -n "${NAMESPACE}" delete pod "${TEMP_POD}" >/dev/null 2>&1 || true
    
    if [ -n "$HOST_IP" ] && [[ "$HOST_IP" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
        echo "  ✓ Resolved via pod DNS: $HOST_IP"
    else
        HOST_IP=""
    fi
fi

# Method 3: Use busybox nslookup (fallback)
if [ -z "$HOST_IP" ] || [ "$HOST_IP" == "" ]; then
    echo "  Trying method 3: nslookup from pod..."
    TEMP_POD="temp-busybox-$$"
    NSLOOKUP_OUTPUT=$(kubectl run -n "${NAMESPACE}" "${TEMP_POD}" --restart=Never --image=busybox:1.36 -- \
        nslookup host.minikube.internal 2>/dev/null || echo "")
    kubectl -n "${NAMESPACE}" delete pod "${TEMP_POD}" >/dev/null 2>&1 || true
    
    if [ -n "$NSLOOKUP_OUTPUT" ]; then
        HOST_IP=$(echo "$NSLOOKUP_OUTPUT" | grep -A 1 "Name:" | grep "Address" | awk '{print $2}' | head -n 1 || echo "")
        if [ -n "$HOST_IP" ] && [[ "$HOST_IP" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
            echo "  ✓ Resolved via nslookup: $HOST_IP"
        else
            HOST_IP=""
        fi
    fi
fi

# Method 4: Try to get from minikube IP and common gateway patterns
if [ -z "$HOST_IP" ] || [ "$HOST_IP" == "" ]; then
    echo "  Trying method 4: Gateway detection..."
    MINIKUBE_IP=$(minikube ip 2>/dev/null || echo "")
    
    if [ -n "$MINIKUBE_IP" ] && [[ "$MINIKUBE_IP" =~ ^([0-9]+\.[0-9]+\.[0-9]+)\. ]]; then
        SUBNET="${BASH_REMATCH[1]}"
        # Try common gateway addresses (works for both Linux and macOS)
        # 192.168.65.1 is common for Docker Desktop on macOS
        # 10.0.2.2 is common for VirtualBox/Vagrant
        # ${SUBNET}.1 is the typical gateway for most setups
        for GATEWAY in "${SUBNET}.1" "192.168.65.1" "10.0.2.2"; do
            # Quick connectivity test
            if timeout 2 bash -c "echo > /dev/tcp/$GATEWAY/5432" 2>/dev/null || \
               ping -c 1 -W 1 "$GATEWAY" &> /dev/null; then
                HOST_IP="$GATEWAY"
                echo "  ✓ Using detected gateway IP: $HOST_IP"
                break
            fi
        done
    fi
fi

# Final fallback: Manual input
if [ -z "$HOST_IP" ] || [ "$HOST_IP" == "" ]; then
    echo "  ⚠ Could not automatically resolve host IP"
    echo ""
    echo "Please manually determine the IP address that Minikube can use to reach your host machine."
    echo "You can find it by running one of these commands:"
    echo "  kubectl run -n ${NAMESPACE} --rm -it --image=nicolaka/netshoot --restart=Never -- getent hosts host.minikube.internal"
    echo "  minikube ssh 'getent hosts host.minikube.internal'"
    echo ""
    echo "Alternatively, you can find your host IP with:"
    echo "  # On Linux: ip addr show | grep 'inet ' | grep -v '127.0.0.1'"
    echo "  # On macOS: ifconfig | grep 'inet ' | grep -v '127.0.0.1'"
    echo ""
    read -p "Enter the host IP address: " MANUAL_IP
    if [ -n "$MANUAL_IP" ] && [[ "$MANUAL_IP" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
        HOST_IP="$MANUAL_IP"
        echo "  ✓ Using manual IP: $HOST_IP"
    else
        echo "Error: Invalid IP address format or empty. IP address is required for Endpoints."
        exit 1
    fi
fi

echo "Using host IP: $HOST_IP"
echo ""

# Ensure namespace exists
echo "Ensuring namespace exists..."
kubectl create namespace "${NAMESPACE}" --dry-run=client -o yaml | kubectl apply -f -

# Update endpoints with the resolved IP
echo "Updating PostgreSQL endpoints..."
sed "s/PLACEHOLDER_HOST_IP/$HOST_IP/g" "${SCRIPT_DIR}/external-services.yaml" | \
    kubectl apply -f -

echo ""
echo "=== Verification ==="
echo "Checking services..."
kubectl -n "${NAMESPACE}" get svc postgresql-external rabbitmq-external

echo ""
echo "Checking endpoints..."
kubectl -n "${NAMESPACE}" get endpoints postgresql-external rabbitmq-external

echo ""
echo "=== Setup Complete ==="
echo ""
echo "Next steps:"
echo "1. Ensure PostgreSQL and RabbitMQ are running on your host machine and listening on all interfaces"
echo "   (For Linux: see USER_MANUAL.md for configuration steps)"
echo "2. Test connectivity from a pod:"
echo "   kubectl -n ${NAMESPACE} run psql-test --rm -it --image=postgres:16 --restart=Never --env PGPASSWORD=cicd_password -- \\"
echo "     psql -h postgresql-external -U cicd_user -d cicd_db -c 'SELECT 1'"
echo ""
echo "   kubectl -n ${NAMESPACE} run rabbitmq-test --rm -it --image=nicolaka/netshoot --restart=Never -- \\"
echo "     nc -zv rabbitmq-external 5672"
echo ""
echo "3. Apply updated config.yaml:"
echo "   kubectl apply -f ${SCRIPT_DIR}/config.yaml"
echo "   kubectl -n ${NAMESPACE} rollout restart deploy/job-executor"

