#!/bin/bash
# Script to build and push Docker images to Docker Hub
# Usage: ./scripts/build-and-push-docker-images.sh [DOCKERHUB_USERNAME] [VERSION] [--push]

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Default values
DOCKERHUB_USERNAME="${1:-your-username}"
VERSION="${2:-latest}"
PUSH_IMAGES="${3:-}"

# Image names
PIPELINE_SERVICE_IMAGE="${DOCKERHUB_USERNAME}/cicd-pipeline-service:${VERSION}"
JOB_EXECUTOR_IMAGE="${DOCKERHUB_USERNAME}/cicd-job-executor-service:${VERSION}"

echo -e "${GREEN}=== Building and Publishing Docker Images ===${NC}"
echo ""
echo "Docker Hub Username: ${DOCKERHUB_USERNAME}"
echo "Version: ${VERSION}"
echo "Pipeline Service Image: ${PIPELINE_SERVICE_IMAGE}"
echo "Job Executor Image: ${JOB_EXECUTOR_IMAGE}"
echo ""

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo -e "${RED}❌ Docker is not running. Please start Docker Desktop.${NC}"
    exit 1
fi

# Check if logged in to Docker Hub (if pushing)
if [ "$PUSH_IMAGES" = "--push" ]; then
    if ! docker info | grep -q "Username"; then
        echo -e "${YELLOW}⚠️  Not logged in to Docker Hub. Attempting to login...${NC}"
        docker login
    fi
fi

# Build Maven artifacts first
echo -e "${GREEN}--- Step 1: Building Maven artifacts ---${NC}"
echo "Building pipeline-service..."
cd "$(dirname "$0")/.."
./mvnw clean package -DskipTests -pl cicd-pipeline-service -am -q

echo "Building job-executor-service..."
./mvnw clean package -DskipTests -pl cicd-job-executor-service -am -q

echo -e "${GREEN}✅ Maven artifacts built${NC}"
echo ""

# Build Docker images
echo -e "${GREEN}--- Step 2: Building Docker images ---${NC}"

echo "Building pipeline-service image..."
docker build -t "${PIPELINE_SERVICE_IMAGE}" \
    -f cicd-pipeline-service/Dockerfile \
    cicd-pipeline-service

echo "Building job-executor-service image..."
docker build -t "${JOB_EXECUTOR_IMAGE}" \
    -f cicd-job-executor-service/Dockerfile \
    cicd-job-executor-service

echo -e "${GREEN}✅ Docker images built${NC}"
echo ""

# Also tag as latest if version is not latest
if [ "$VERSION" != "latest" ]; then
    echo -e "${GREEN}--- Step 3: Tagging as latest ---${NC}"
    docker tag "${PIPELINE_SERVICE_IMAGE}" "${DOCKERHUB_USERNAME}/cicd-pipeline-service:latest"
    docker tag "${JOB_EXECUTOR_IMAGE}" "${DOCKERHUB_USERNAME}/cicd-job-executor-service:latest"
    echo -e "${GREEN}✅ Images tagged as latest${NC}"
    echo ""
fi

# Push images if requested
if [ "$PUSH_IMAGES" = "--push" ]; then
    echo -e "${GREEN}--- Step 4: Pushing images to Docker Hub ---${NC}"
    
    echo "Pushing pipeline-service..."
    docker push "${PIPELINE_SERVICE_IMAGE}"
    
    if [ "$VERSION" != "latest" ]; then
        docker push "${DOCKERHUB_USERNAME}/cicd-pipeline-service:latest"
    fi
    
    echo "Pushing job-executor-service..."
    docker push "${JOB_EXECUTOR_IMAGE}"
    
    if [ "$VERSION" != "latest" ]; then
        docker push "${DOCKERHUB_USERNAME}/cicd-job-executor-service:latest"
    fi
    
    echo -e "${GREEN}✅ Images pushed to Docker Hub${NC}"
    echo ""
    echo -e "${GREEN}=== Success! Images are now available on Docker Hub ===${NC}"
    echo ""
    echo "Images pushed:"
    echo "  - ${PIPELINE_SERVICE_IMAGE}"
    echo "  - ${JOB_EXECUTOR_IMAGE}"
    echo ""
    echo "To deploy using these images:"
    echo ""
    echo "  # Kubernetes deployment:"
    echo "  DOCKERHUB_USERNAME=${DOCKERHUB_USERNAME} IMAGE_VERSION=${VERSION} make k8s-up-dockerhub"
    echo ""
    echo "  # Or using the script directly:"
    echo "  ./scripts/deploy-k8s-with-dockerhub.sh ${DOCKERHUB_USERNAME} ${VERSION}"
    echo ""
    echo "  # Docker Compose:"
    echo "  export DOCKERHUB_USERNAME=${DOCKERHUB_USERNAME}"
    echo "  export IMAGE_VERSION=${VERSION}"
    echo "  docker compose -f docker-compose.dockerhub.yml up -d"
else
    echo -e "${YELLOW}⚠️  Images built but not pushed. Use --push to publish to Docker Hub.${NC}"
    echo ""
    echo "To push images, run:"
    echo "  $0 ${DOCKERHUB_USERNAME} ${VERSION} --push"
fi

echo ""
echo -e "${GREEN}=== Done ===${NC}"

