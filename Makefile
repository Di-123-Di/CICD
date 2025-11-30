# Makefile for Local K8s Development and Testing
#
# This Makefile provides convenient targets for setting up, testing, and tearing down
# the CI/CD system in a local Minikube environment.

.PHONY: all k8s-up k8s-down k8s-smoke k8s-smoke-only clean-minikube help clean check-prerequisites

# Variables
PROJECT_ROOT := $(shell pwd)
DEPLOY_DIR := $(PROJECT_ROOT)/deploy/minikube
CLI_DIR := $(PROJECT_ROOT)
JOB_EXECUTOR_SERVICE_DIR := $(PROJECT_ROOT)/cicd-job-executor-service
PIPELINE_SERVICE_DIR := $(PROJECT_ROOT)/cicd-pipeline-service
NAMESPACE := cicd
JOB_EXECUTOR_IMAGE := cicd-job-executor:local
PIPELINE_SERVICE_IMAGE := cicd-pipeline-service:local
SAMPLE_PIPELINE_NAME := make-smoke-test-pipeline
SAMPLE_PIPELINE_FILE := /tmp/make-smoke-test-pipeline.yaml
# Test repository for smoke tests (can be overridden via environment variable)
SMOKE_TEST_REPO ?= https://github.com/Di-123-Di/Distributed-Ski-Resort-System.git
# Docker Hub configuration (for k8s-up-dockerhub target)
# Default uses linmengl28's images. Override with: DOCKERHUB_USERNAME=your-username make k8s-up-dockerhub
DOCKERHUB_USERNAME ?= linmengl28
IMAGE_VERSION ?= latest

# Default target
all: help

help:
	@echo "Usage: make <command>"
	@echo ""
	@echo "Commands:"
	@echo "  k8s-up              : Builds Docker images locally, loads to Minikube, applies K8s manifests,"
	@echo "                        sets up external services. (SLOW: 3-5 minutes for image build)"
	@echo "  k8s-up-dockerhub    : Deploys to Minikube using Docker Hub images (FAST: no build required)."
	@echo "                        Set DOCKERHUB_USERNAME and IMAGE_VERSION to customize."
	@echo "  k8s-down            : Deletes K8s resources (deployments, services, configmaps,"
	@echo "                        secrets, namespaces) and releases ports."
	@echo "  k8s-smoke           : Runs a complete smoke test: sets up environment (k8s-up),"
	@echo "                        publishes a sample pipeline job, and tails logs."
	@echo "  k8s-smoke-only      : Runs smoke test only (assumes k8s-up was already executed)."
	@echo "  clean-minikube      : Stops and deletes the Minikube cluster for a fresh start."
	@echo "  clean               : Cleans up build artifacts."
	@echo "  check-prerequisites  : Checks if all required services are running."
	@echo ""
	@echo "Variables:"
	@echo "  PROJECT_ROOT=$(PROJECT_ROOT)"
	@echo "  DEPLOY_DIR=$(DEPLOY_DIR)"
	@echo "  DOCKERHUB_USERNAME=$(DOCKERHUB_USERNAME) (for k8s-up-dockerhub)"
	@echo "  IMAGE_VERSION=$(IMAGE_VERSION) (for k8s-up-dockerhub)"
	@echo ""

# Check prerequisites (PostgreSQL, RabbitMQ, Minikube)
check-prerequisites:
	@echo "=== Checking Prerequisites ==="
	@echo ""
	@echo "1. Docker:"
	@if command -v docker >/dev/null 2>&1; then \
		DOCKER_HOST_VAR=$$(echo $$DOCKER_HOST); \
		if [ -n "$$DOCKER_HOST_VAR" ]; then \
			echo "  ⚠️  DOCKER_HOST is set to: $$DOCKER_HOST_VAR"; \
			echo "     This may point to an unavailable remote Docker daemon."; \
			echo "     Checking if it's accessible..."; \
		fi; \
		if docker info >/dev/null 2>&1; then \
			echo "  ✅ Docker is running"; \
		else \
			echo "  ❌ Docker daemon is not accessible"; \
			DOCKER_ERROR=$$(docker info 2>&1 | grep -i "error\|connect\|host is down" | head -2 || echo "Connection failed"); \
			if [ -n "$$DOCKER_HOST_VAR" ]; then \
				echo "     Error: $$DOCKER_ERROR"; \
				echo ""; \
				echo "     Solution: Reset Docker context to use local Docker Desktop"; \
				echo "     Run this command, then try again:"; \
				echo "     eval \$$(minikube docker-env -u)"; \
				echo "     Or: unset DOCKER_HOST DOCKER_TLS_VERIFY DOCKER_CERT_PATH"; \
			else \
				echo "     Error: $$DOCKER_ERROR"; \
				echo ""; \
				echo "     Troubleshooting:"; \
				echo "     - Make sure Docker Desktop is running: open -a Docker"; \
				echo "     - Wait a few seconds after opening Docker Desktop"; \
				echo "     - Check Docker status: docker ps"; \
			fi; \
			exit 1; \
		fi; \
	else \
		echo "  ❌ Docker command not found"; \
		echo "     Please install Docker Desktop"; \
		exit 1; \
	fi
	@echo ""
	@echo "2. Minikube:"
	@if minikube status >/dev/null 2>&1; then \
		echo "  ✅ Minikube is running"; \
	else \
		echo "  → Minikube will be started automatically"; \
	fi
	@echo ""
	@echo "3. PostgreSQL:"
	@if PGPASSWORD=cicd_password psql -h localhost -U cicd_user -d postgres -c "SELECT 1;" >/dev/null 2>&1; then \
		echo "  ✅ PostgreSQL is running"; \
	else \
		echo "  ❌ PostgreSQL is not running - Please start PostgreSQL service"; \
		exit 1; \
	fi
	@echo ""
	@echo "4. RabbitMQ:"
	@if systemctl is-active --quiet rabbitmq-server 2>/dev/null; then \
		echo "  ✅ RabbitMQ is running (systemd)"; \
	elif command -v rabbitmqctl >/dev/null 2>&1 && rabbitmqctl status >/dev/null 2>&1; then \
		echo "  ✅ RabbitMQ is running"; \
	elif lsof -i :5672 >/dev/null 2>&1 || sudo lsof -i :5672 >/dev/null 2>&1; then \
		echo "  ✅ RabbitMQ is running (port check)"; \
	elif netstat -tln 2>/dev/null | grep -q :5672 || (command -v netstat >/dev/null 2>&1 && sudo netstat -tln 2>/dev/null | grep -q :5672); then \
		echo "  ✅ RabbitMQ is running (port check)"; \
	elif ss -tln 2>/dev/null | grep -q :5672 || (command -v ss >/dev/null 2>&1 && sudo ss -tln 2>/dev/null | grep -q :5672); then \
		echo "  ✅ RabbitMQ is running (port check)"; \
	else \
		echo "  ❌ RabbitMQ is not running"; \
		echo "     Try: sudo systemctl start rabbitmq-server"; \
		echo "     Or: sudo rabbitmq-server -detached"; \
		exit 1; \
	fi
	@echo ""
	@echo "5. kubectl:"
	@if kubectl version --client >/dev/null 2>&1; then \
		echo "  ✅ kubectl is installed"; \
	else \
		echo "  ❌ kubectl is not installed"; \
		exit 1; \
	fi
	@echo ""
	@echo "✅ All prerequisites are met"

# Target to build Docker image and deploy to Minikube
k8s-up: check-prerequisites
	@echo "=== [k8s-up] Starting Minikube K8s environment setup ==="
	@echo ""
	@echo "--- [k8s-up] 1. Ensuring Minikube is running ---"
	@minikube status >/dev/null 2>&1 || minikube start --driver=docker
	@echo "✅ Minikube is running"
	@echo ""
	@echo "--- [k8s-up] 2. Building Job Executor JAR ---"
	@if [ ! -f "$(JOB_EXECUTOR_SERVICE_DIR)/target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar" ]; then \
		echo "  JAR not found, building..."; \
		cd $(JOB_EXECUTOR_SERVICE_DIR) && mvn clean package -DskipTests -q; \
	else \
		echo "  JAR exists, skipping build (use 'make clean' to force rebuild)"; \
	fi
	@echo "✅ Job Executor JAR ready"
	@echo ""
	@echo "--- [k8s-up] 3. Building Pipeline Service JAR ---"
	@if [ ! -f "$(PIPELINE_SERVICE_DIR)/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar" ]; then \
		echo "  JAR not found, building..."; \
		cd $(PIPELINE_SERVICE_DIR) && mvn clean package -DskipTests -q; \
	else \
		echo "  JAR exists, skipping build (use 'make clean' to force rebuild)"; \
	fi
	@echo "✅ Pipeline Service JAR ready"
	@echo ""
	@echo "--- [k8s-up] 4. Building Docker images and loading to Minikube ---"
	@echo "  Building images (this may take 3-5 minutes, especially on first run)..."
	@eval $$(minikube docker-env) && \
		docker build -t $(JOB_EXECUTOR_IMAGE) $(JOB_EXECUTOR_SERVICE_DIR) -q && \
		docker build -t $(PIPELINE_SERVICE_IMAGE) $(PIPELINE_SERVICE_DIR) -q
	@echo "✅ Docker images built and available in Minikube"
	@echo ""
	@echo "--- [k8s-up] 5. Applying Kubernetes manifests ---"
	@kubectl apply -f $(DEPLOY_DIR)/namespace.yaml >/dev/null 2>&1
	@kubectl apply -f $(DEPLOY_DIR)/config.yaml >/dev/null 2>&1
	@kubectl apply -f $(DEPLOY_DIR)/job-executor.yaml >/dev/null 2>&1
	@kubectl apply -f $(DEPLOY_DIR)/pipeline-service-config.yaml >/dev/null 2>&1
	@kubectl apply -f $(DEPLOY_DIR)/pipeline-service-secrets.yaml >/dev/null 2>&1
	@kubectl apply -f $(DEPLOY_DIR)/pipeline-service.yaml >/dev/null 2>&1
	@echo "✅ Kubernetes manifests applied"
	@echo ""
	@echo "--- [k8s-up] 6. Setting up external services (PostgreSQL/RabbitMQ Endpoints) ---"
	@cd $(DEPLOY_DIR) && ./setup-external-services.sh 2>&1 | grep -v "^===" | grep -v "^Next steps" | grep -v "^kubectl" | head -20 || true
	@echo "✅ External services configured"
	@echo ""
	@echo "--- [k8s-up] 7. Waiting for Job Executor pod to be ready ---"
	@echo "  This may take 2-5 minutes (Spring Boot startup + database migrations)..."
	@echo "  Please be patient, especially on first run when images need to be built."
	@if ! kubectl -n $(NAMESPACE) wait --for=condition=ready pod -l app=job-executor --timeout=300s >/dev/null 2>&1; then \
		echo ""; \
		echo "⚠️  Job Executor pod failed to become ready"; \
		echo ""; \
		echo "Pod status:"; \
		kubectl -n $(NAMESPACE) get pods -l app=job-executor; \
		echo ""; \
		echo "Pod logs (last 30 lines):"; \
		kubectl -n $(NAMESPACE) logs -l app=job-executor --tail=30 2>&1 || kubectl -n $(NAMESPACE) logs -l app=job-executor -c job-executor --tail=30 2>&1 || echo "Could not retrieve logs"; \
		echo ""; \
		echo "To debug further:"; \
		echo "  kubectl -n $(NAMESPACE) describe pod -l app=job-executor"; \
		echo "  kubectl -n $(NAMESPACE) logs -l app=job-executor --tail=100"; \
		exit 1; \
	fi
	@echo "✅ Job Executor pod is ready"
	@echo ""
	@echo "--- [k8s-up] 8. Waiting for Pipeline Service pod to be ready ---"
	@echo "  This may take 2-5 minutes (Spring Boot startup + database migrations)..."
	@echo "  Please be patient, especially on first run when images need to be built."
	@if ! kubectl -n $(NAMESPACE) wait --for=condition=ready pod -l app=pipeline-service --timeout=300s >/dev/null 2>&1; then \
		echo ""; \
		echo "⚠️  Pipeline Service pod failed to become ready"; \
		echo ""; \
		echo "Pod status:"; \
		kubectl -n $(NAMESPACE) get pods -l app=pipeline-service; \
		echo ""; \
		echo "Pod logs (last 30 lines):"; \
		kubectl -n $(NAMESPACE) logs -l app=pipeline-service --tail=30 2>&1 || echo "Could not retrieve logs"; \
		echo ""; \
		echo "To debug further:"; \
		echo "  kubectl -n $(NAMESPACE) describe pod -l app=pipeline-service"; \
		echo "  kubectl -n $(NAMESPACE) logs -l app=pipeline-service --tail=100"; \
		exit 1; \
	fi
	@echo "✅ Pipeline Service pod is ready"
	@echo ""
	@echo "=== [k8s-up] Minikube K8s environment setup complete ==="

# Target to deploy using Docker Hub images (FAST - no build required)
k8s-up-dockerhub: check-prerequisites
	@echo "=== [k8s-up-dockerhub] Deploying to Minikube using Docker Hub images ==="
	@echo ""
	@echo "This is much faster than k8s-up (no image build required)"
	@echo "Docker Hub Username: $(DOCKERHUB_USERNAME)"
	@echo "Image Version: $(IMAGE_VERSION)"
	@echo ""
	@echo "--- [k8s-up-dockerhub] 1. Ensuring Minikube is running ---"
	@minikube status >/dev/null 2>&1 || minikube start --driver=docker
	@echo "✅ Minikube is running"
	@echo ""
	@echo "--- [k8s-up-dockerhub] 2. Deploying using Docker Hub images ---"
	@DOCKERHUB_USERNAME=$(DOCKERHUB_USERNAME) IMAGE_VERSION=$(IMAGE_VERSION) \
		$(PROJECT_ROOT)/scripts/deploy-k8s-with-dockerhub.sh $(DOCKERHUB_USERNAME) $(IMAGE_VERSION)
	@echo ""
	@echo "=== [k8s-up-dockerhub] Deployment complete ==="
	@echo ""
	@echo "✅ Services are now running using Docker Hub images"
	@echo "   This avoids the 3-5 minute image build time!"

# Target to tear down K8s resources
k8s-down:
	@echo "=== [k8s-down] Tearing down Minikube K8s resources ==="
	@echo ""
	@echo "--- [k8s-down] 1. Deleting Kubernetes deployments and services ---"
	@-kubectl delete -f $(DEPLOY_DIR)/pipeline-service.yaml >/dev/null 2>&1 || true
	@-kubectl delete -f $(DEPLOY_DIR)/pipeline-service-config.yaml >/dev/null 2>&1 || true
	@-kubectl delete -f $(DEPLOY_DIR)/pipeline-service-secrets.yaml >/dev/null 2>&1 || true
	@-kubectl delete -f $(DEPLOY_DIR)/job-executor.yaml >/dev/null 2>&1 || true
	@-kubectl delete -f $(DEPLOY_DIR)/config.yaml >/dev/null 2>&1 || true
	@-kubectl delete -f $(DEPLOY_DIR)/external-services.yaml >/dev/null 2>&1 || true
	@-kubectl delete -f $(DEPLOY_DIR)/namespace.yaml >/dev/null 2>&1 || true
	@echo "✅ Kubernetes resources deleted"
	@echo ""
	@echo "--- [k8s-down] 2. Cleaning up any remaining resources in $(NAMESPACE) namespace ---"
	@-kubectl delete all --all -n $(NAMESPACE) --force --grace-period=0 >/dev/null 2>&1 || true
	@-kubectl delete namespace $(NAMESPACE) --force --grace-period=0 >/dev/null 2>&1 || true
	@echo "✅ Namespace cleaned up"
	@echo ""
	@echo "--- [k8s-down] 3. Releasing ports ---"
	@-lsof -ti:8080,8082 | xargs kill -9 >/dev/null 2>&1 || true
	@echo "✅ Ports released"
	@echo ""
	@echo "=== [k8s-down] Minikube K8s resources torn down ==="

# Target to run a smoke test pipeline (includes k8s-up)
k8s-smoke: k8s-up k8s-smoke-only

# Target to run smoke test only (assumes k8s-up was already executed)
k8s-smoke-only:
	@echo "=== [k8s-smoke] Running K8s smoke test ==="
	@echo ""
	@echo "--- [k8s-smoke] 1. Checking if Pipeline Service is running ---"
	@PIPELINE_SERVICE_READY=$$(kubectl -n $(NAMESPACE) get pod -l app=pipeline-service -o jsonpath='{.items[0].status.conditions[?(@.type=="Ready")].status}' 2>/dev/null) || PIPELINE_SERVICE_READY=""; \
	if [ "$$PIPELINE_SERVICE_READY" = "True" ]; then \
		echo "✅ Pipeline Service is ready in Kubernetes"; \
		echo "    Setting up port forwarding for CLI access..."; \
		-kubectl -n $(NAMESPACE) port-forward svc/pipeline-service 8080:8080 >/dev/null 2>&1 & \
		sleep 2; \
	elif curl -s http://localhost:8080/api/pipelines/health >/dev/null 2>&1; then \
		echo "✅ Pipeline Service is running locally"; \
	else \
		echo "⚠️  Pipeline Service is not ready in Kubernetes or running locally"; \
		echo "    Please ensure Pipeline Service is deployed to Kubernetes or running locally"; \
		echo "    For Kubernetes: make k8s-up (should deploy Pipeline Service)"; \
		echo "    For local: cd $(PROJECT_ROOT)/cicd-pipeline-service && mvn spring-boot:run"; \
		echo ""; \
		read -p "Press Enter to continue after starting Pipeline Service, or Ctrl+C to cancel..."; \
	fi
	@echo ""
	@echo "--- [k8s-smoke] 2. Ensuring CLI is built ---"
	@if [ ! -f "$(CLI_DIR)/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar" ]; then \
		echo "Building CLI..."; \
		cd $(CLI_DIR) && mvn clean package -DskipTests -pl cicd-cli -am -q; \
	fi
	@echo "✅ CLI is ready"
	@echo ""
	@echo "--- [k8s-smoke] 3. Creating sample pipeline YAML ---"
	@echo "pipeline:" > $(SAMPLE_PIPELINE_FILE)
	@echo "  name: \"$(SAMPLE_PIPELINE_NAME)\"" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  description: \"A sample pipeline for K8s smoke testing\"" >> $(SAMPLE_PIPELINE_FILE)
	@echo "" >> $(SAMPLE_PIPELINE_FILE)
	@echo "stages:" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  - build" >> $(SAMPLE_PIPELINE_FILE)
	@echo "" >> $(SAMPLE_PIPELINE_FILE)
	@echo "smoke-test-build:" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  stage: build" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  image: maven:3.9-eclipse-temurin-17" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  workingDirectory: \"/workspace\"" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  script:" >> $(SAMPLE_PIPELINE_FILE)
	@echo "    - echo \"Starting smoke test build job...\"" >> $(SAMPLE_PIPELINE_FILE)
	@echo "    - cd /workspace/source" >> $(SAMPLE_PIPELINE_FILE)
	@echo "    - mvn -B clean install -DskipTests -T 1C" >> $(SAMPLE_PIPELINE_FILE)
	@echo "    - echo \"Smoke test build job completed successfully.\"" >> $(SAMPLE_PIPELINE_FILE)
	@echo "  needs: []" >> $(SAMPLE_PIPELINE_FILE)
	@echo "✅ Sample pipeline YAML created at $(SAMPLE_PIPELINE_FILE)"
	@echo ""
	@echo "--- [k8s-smoke] 4. Running the sample pipeline via CLI ---"
	@cd $(CLI_DIR) && ./cicd run --file $(SAMPLE_PIPELINE_FILE) || \
		(echo "❌ Pipeline execution failed"; rm -f $(SAMPLE_PIPELINE_FILE); exit 1)
	@echo ""
	@echo "--- [k8s-smoke] 5. Waiting for pipeline to complete ---"
	@sleep 5
	@echo "Checking pipeline status..."
	@PIPELINE_EXEC_ID=$$(PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -t -c "SELECT id FROM pipeline_executions WHERE pipeline_name = '$(SAMPLE_PIPELINE_NAME)' ORDER BY created_at DESC LIMIT 1;" 2>/dev/null | xargs) || PIPELINE_EXEC_ID=""; \
	if [ -z "$$PIPELINE_EXEC_ID" ]; then \
		echo "⚠️  Could not retrieve pipeline execution ID. Pipeline may still be starting."; \
		echo "    Check manually with: ./cicd report --pipeline '$(SAMPLE_PIPELINE_NAME)'"; \
	else \
		echo "Monitoring pipeline execution ID: $$PIPELINE_EXEC_ID"; \
		TIMEOUT=600; \
		ELAPSED=0; \
		while [ $$ELAPSED -lt $$TIMEOUT ]; do \
			STATUS=$$(PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -t -c "SELECT status FROM pipeline_executions WHERE id = $$PIPELINE_EXEC_ID;" 2>/dev/null | xargs) || STATUS=""; \
			if [ "$$STATUS" = "SUCCESS" ]; then \
				echo "✅ Pipeline $$PIPELINE_EXEC_ID completed successfully"; \
				break; \
			elif [ "$$STATUS" = "FAILED" ]; then \
				echo "❌ Pipeline $$PIPELINE_EXEC_ID failed"; \
				exit 1; \
			fi; \
			if [ -n "$$STATUS" ]; then \
				echo "  Pipeline status: $$STATUS (elapsed: $$ELAPSED/$$TIMEOUTs)"; \
			fi; \
			sleep 10; \
			ELAPSED=$$((ELAPSED + 10)); \
		done; \
		if [ $$ELAPSED -ge $$TIMEOUT ]; then \
			echo "⚠️  Timeout: Pipeline did not complete within $$TIMEOUT seconds"; \
		fi; \
	fi
	@echo ""
	@echo "--- [k8s-smoke] 6. Testing status command (by pipeline name) ---"
	@echo "Checking pipeline status using: ./cicd status $(SAMPLE_PIPELINE_NAME)"
	@cd $(CLI_DIR) && ./cicd status $(SAMPLE_PIPELINE_NAME) || \
		(echo "⚠️  Status command failed (pipeline may still be running, this is OK)"; true)
	@echo ""
	@echo "--- [k8s-smoke] 7. Tailing Job Executor logs (last 50 lines) ---"
	@JOB_EXECUTOR_POD=$$(kubectl -n $(NAMESPACE) get pods -l app=job-executor -o jsonpath='{.items[0].metadata.name}' 2>/dev/null) || JOB_EXECUTOR_POD=""; \
	if [ -z "$$JOB_EXECUTOR_POD" ]; then \
		echo "⚠️  Job Executor pod not found to tail logs"; \
	else \
		echo "Job Executor pod: $$JOB_EXECUTOR_POD"; \
		kubectl -n $(NAMESPACE) logs $$JOB_EXECUTOR_POD -c job-executor --tail=50 2>/dev/null || \
			kubectl -n $(NAMESPACE) logs $$JOB_EXECUTOR_POD --tail=50 2>/dev/null || true; \
	fi
	@echo ""
	@echo "--- [k8s-smoke] 8. Cleaning up sample pipeline YAML ---"
	@rm -f $(SAMPLE_PIPELINE_FILE)
	@echo "✅ Sample pipeline YAML removed"
	@echo ""
	@echo "=== [k8s-smoke] K8s smoke test complete ==="
	@echo ""
	@echo "To view detailed pipeline report, run:"
	@echo "  ./cicd report --pipeline '$(SAMPLE_PIPELINE_NAME)'"
	@echo ""
	@echo "To check pipeline status, run:"
	@echo "  ./cicd status $(SAMPLE_PIPELINE_NAME)"
	@echo "  ./cicd status $(SAMPLE_PIPELINE_FILE) --run <run_number>"

# Target to stop and delete Minikube cluster
clean-minikube:
	@echo "=== [clean-minikube] Stopping and deleting Minikube cluster ==="
	@minikube stop >/dev/null 2>&1 || true
	@minikube delete >/dev/null 2>&1 || true
	@echo "✅ Minikube cluster stopped and deleted"

# Target to clean up build artifacts
clean:
	@echo "=== [clean] Cleaning up build artifacts ==="
	@cd $(PROJECT_ROOT) && mvn clean -q
	@echo "✅ Build artifacts cleaned"

# Target to force rebuild (cleans and rebuilds)
rebuild: clean
	@echo "=== [rebuild] Force rebuilding all artifacts ==="
	@cd $(PROJECT_ROOT) && mvn clean package -DskipTests -q
	@echo "✅ All artifacts rebuilt"

