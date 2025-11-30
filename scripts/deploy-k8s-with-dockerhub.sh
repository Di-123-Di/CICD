#!/bin/bash
# Script to deploy to Kubernetes using Docker Hub images
# This avoids the slow image build process in Minikube (3-5 minutes)
# Usage: ./scripts/deploy-k8s-with-dockerhub.sh [DOCKERHUB_USERNAME] [IMAGE_VERSION]

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Default values - uses linmengl28's images by default
# Override by passing username as first argument: ./scripts/deploy-k8s-with-dockerhub.sh your-username
DOCKERHUB_USERNAME="${1:-linmengl28}"
IMAGE_VERSION="${2:-latest}"
DEPLOY_DIR="deploy/minikube"
NAMESPACE="cicd"

echo -e "${GREEN}=== Deploying to Kubernetes using Docker Hub images ===${NC}"
echo ""
echo "Docker Hub Username: ${DOCKERHUB_USERNAME}"
echo "Image Version: ${IMAGE_VERSION}"
echo ""

# Check prerequisites
echo -e "${GREEN}--- Step 1: Checking prerequisites ---${NC}"

if ! kubectl version --client >/dev/null 2>&1; then
    echo -e "${RED}❌ kubectl is not installed${NC}"
    exit 1
fi

if ! minikube status >/dev/null 2>&1; then
    echo -e "${YELLOW}⚠️  Minikube is not running. Starting Minikube...${NC}"
    minikube start --driver=docker
fi

echo -e "${GREEN}✅ Prerequisites met${NC}"
echo ""

# Create namespace
echo -e "${GREEN}--- Step 2: Creating namespace ---${NC}"
kubectl create namespace ${NAMESPACE} 2>/dev/null || echo "Namespace already exists"
echo -e "${GREEN}✅ Namespace ready${NC}"
echo ""

# Apply base manifests
echo -e "${GREEN}--- Step 3: Applying base Kubernetes manifests ---${NC}"
kubectl apply -f ${DEPLOY_DIR}/namespace.yaml >/dev/null 2>&1 || true
kubectl apply -f ${DEPLOY_DIR}/config.yaml >/dev/null 2>&1 || true
kubectl apply -f ${DEPLOY_DIR}/pipeline-service-config.yaml >/dev/null 2>&1 || true
kubectl apply -f ${DEPLOY_DIR}/pipeline-service-secrets.yaml >/dev/null 2>&1 || true
echo -e "${GREEN}✅ Base manifests applied${NC}"
echo ""

# Substitute environment variables in YAML files and apply
echo -e "${GREEN}--- Step 4: Deploying services with Docker Hub images ---${NC}"

# Apply YAML files (default uses linmengl28's images)
# If DOCKERHUB_USERNAME or IMAGE_VERSION are set and different from default, replace them
if [ "$DOCKERHUB_USERNAME" != "linmengl28" ] || [ "$IMAGE_VERSION" != "latest" ]; then
    echo "Using custom images: ${DOCKERHUB_USERNAME}/cicd-*-service:${IMAGE_VERSION}"
    echo "Substituting Docker Hub image references..."
    sed "s|linmengl28/cicd-pipeline-service:latest|${DOCKERHUB_USERNAME}/cicd-pipeline-service:${IMAGE_VERSION}|g" \
        ${DEPLOY_DIR}/pipeline-service.dockerhub.yaml | kubectl apply -f -
    sed "s|linmengl28/cicd-job-executor-service:latest|${DOCKERHUB_USERNAME}/cicd-job-executor-service:${IMAGE_VERSION}|g" \
        ${DEPLOY_DIR}/job-executor.dockerhub.yaml | kubectl apply -f -
else
    echo "Using default images: linmengl28/cicd-*-service:latest"
    kubectl apply -f ${DEPLOY_DIR}/pipeline-service.dockerhub.yaml
    kubectl apply -f ${DEPLOY_DIR}/job-executor.dockerhub.yaml
fi

echo -e "${GREEN}✅ Services deployed${NC}"
echo ""

# Setup external services
echo -e "${GREEN}--- Step 5: Setting up external services (PostgreSQL/RabbitMQ) ---${NC}"
cd ${DEPLOY_DIR} && ./setup-external-services.sh 2>&1 | grep -v "^===" | grep -v "^Next steps" | grep -v "^kubectl" | head -20 || true
cd - >/dev/null
echo -e "${GREEN}✅ External services configured${NC}"
echo ""

# Wait for pods to be ready
echo -e "${GREEN}--- Step 6: Waiting for pods to be ready ---${NC}"
echo "This may take 2-5 minutes (pulling images + Spring Boot startup + database migrations)..."
echo "Please be patient, especially on first run when images need to be pulled."
echo ""

# Function to wait for a pod to be ready
wait_for_pod() {
    local app_label=$1
    local app_name=$2
    
    echo -e "Waiting for ${app_name} pod..."
    
    # First, wait a bit for deployment to create pods
    echo -e "  → Waiting for ${app_name} deployment to create pods..."
    local max_attempts=30
    local attempt=0
    while [ $attempt -lt $max_attempts ]; do
        if kubectl -n ${NAMESPACE} get pods -l app=${app_label} --no-headers 2>/dev/null | grep -q .; then
            echo -e "  ✓ Pod created"
            break
        fi
        attempt=$((attempt + 1))
        if [ $((attempt % 5)) -eq 0 ]; then
            echo -e "  ... still waiting for pod creation (${attempt}s)..."
        fi
        sleep 1
    done
    
    if [ $attempt -eq $max_attempts ]; then
        echo -e "${RED}❌ ${app_name} pod was not created within 30 seconds${NC}"
        echo ""
        echo "Deployment status:"
        kubectl -n ${NAMESPACE} describe deployment ${app_name} | tail -30
        return 1
    fi
    
    # Now wait for pod to be ready with progress updates
    echo -e "  → Waiting for ${app_name} pod to be ready..."
    echo -e "     (This may take 2-5 minutes - checking every 10 seconds...)"
    
    # Show progress while waiting
    local wait_timeout=300
    local check_interval=10
    local elapsed=0
    while [ $elapsed -lt $wait_timeout ]; do
        if kubectl -n ${NAMESPACE} wait --for=condition=ready pod -l app=${app_label} --timeout=${check_interval}s 2>&1 | grep -q "condition met"; then
            echo -e "${GREEN}✅ ${app_name} pod is ready (took ~${elapsed}s)${NC}"
            return 0
        fi
        
        # Show progress every 30 seconds
        if [ $((elapsed % 30)) -eq 0 ] && [ $elapsed -gt 0 ]; then
            local pod_status=$(kubectl -n ${NAMESPACE} get pods -l app=${app_label} -o jsonpath='{.items[0].status.phase}' 2>/dev/null || echo "unknown")
            echo -e "     ... still waiting (${elapsed}s elapsed, pod status: ${pod_status})..."
        fi
        
        elapsed=$((elapsed + check_interval))
        sleep $check_interval
    done
    
    # Final check
    if kubectl -n ${NAMESPACE} wait --for=condition=ready pod -l app=${app_label} --timeout=5s 2>&1 | grep -q "condition met"; then
        echo -e "${GREEN}✅ ${app_name} pod is ready (took ~${elapsed}s)${NC}"
        return 0
    else
        echo -e "${RED}❌ ${app_name} pod failed to become ready within 5 minutes${NC}"
        echo ""
        echo "Current pod status:"
        kubectl -n ${NAMESPACE} get pods -l app=${app_label}
        echo ""
        echo "Deployment status:"
        kubectl -n ${NAMESPACE} describe deployment ${app_name} | tail -20
        echo ""
        echo "Pod events:"
        kubectl -n ${NAMESPACE} get events --field-selector involvedObject.kind=Pod --sort-by='.lastTimestamp' | grep ${app_label} | tail -10
        echo ""
        echo "Pod logs (last 20 lines):"
        kubectl -n ${NAMESPACE} logs -l app=${app_label} --tail=20 2>&1 || true
        return 1
    fi
}

# Wait for Job Executor pod
if ! wait_for_pod "job-executor" "job-executor"; then
    exit 1
fi
echo ""

# Wait for Pipeline Service pod
if ! wait_for_pod "pipeline-service" "pipeline-service"; then
    exit 1
fi
echo ""

echo -e "${GREEN}✅ All pods are ready${NC}"
echo ""

# Show final status
echo -e "${GREEN}--- Final Deployment Status ---${NC}"
kubectl -n ${NAMESPACE} get pods
echo ""

echo -e "${GREEN}=== Deployment Summary ===${NC}"
echo ""
echo "Services deployed using Docker Hub images:"
echo "  - ${DOCKERHUB_USERNAME}/cicd-pipeline-service:${IMAGE_VERSION}"
echo "  - ${DOCKERHUB_USERNAME}/cicd-job-executor-service:${IMAGE_VERSION}"
echo ""
echo "To check pod status:"
echo "  kubectl -n ${NAMESPACE} get pods"
echo ""
echo "To view logs:"
echo "  kubectl -n ${NAMESPACE} logs -l app=pipeline-service"
echo "  kubectl -n ${NAMESPACE} logs -l app=job-executor"
echo ""
echo -e "${GREEN}✅ Done!${NC}"

