# CI/CD Pipeline 完整测试指南

本指南将引导您测试完整的 CI/CD 项目流程，包括 Pipeline Service、Job Executor、RabbitMQ 和 PostgreSQL。

## 快速清理：释放所有端口（从头开始测试）

**⚠️ 注意：此命令会停止所有占用端口的进程，包括 PostgreSQL 和 RabbitMQ。执行后需要重新启动这些服务。**

```bash
# 释放所有端口（8080, 8082, 5432, 5672, 15672）
lsof -ti:8080 -ti:8082 -ti:5432 -ti:5672 -ti:15672 | xargs kill -9 2>/dev/null || echo "没有进程需要释放"
```

**执行此命令后，需要重新启动服务：**
1. PostgreSQL
2. RabbitMQ

## 从头开始测试：清理和准备

### 检查并释放端口（仅释放测试服务端口）

如果只想释放 Pipeline Service 和 Job Executor 的端口（保留 PostgreSQL 和 RabbitMQ 运行）：

```bash
# 检查端口占用情况
echo "=== 检查端口占用 ==="
lsof -i :5432 && echo "PostgreSQL (5432) 被占用" || echo "PostgreSQL (5432) 空闲"
lsof -i :5672 && echo "RabbitMQ (5672) 被占用" || echo "RabbitMQ (5672) 空闲"
lsof -i :8080 && echo "Pipeline Service (8080) 被占用" || echo "Pipeline Service (8080) 空闲"
lsof -i :8082 && echo "Job Executor port-forward (8082) 被占用" || echo "Job Executor port-forward (8082) 空闲"

# 仅释放 Pipeline Service 和 Job Executor 端口（保留 PostgreSQL 和 RabbitMQ）
echo ""
echo "=== 释放测试服务端口（8080, 8082）==="
lsof -ti:8080,8082 | xargs kill -9 2>/dev/null || echo "没有进程需要释放"
```

**说明：**
- **PostgreSQL (5432)** 和 **RabbitMQ (5672)**：通常需要保持运行，不需要释放
- **Pipeline Service (8080)**：如果之前启动过，需要停止后重新启动
- **Job Executor port-forward (8082)**：如果之前设置过，需要停止后再重新设置

### 清理 Kubernetes 资源（可选）

如果之前的测试留下了资源，可以清理后重新部署：

```bash
# 删除 job-executor deployment（会重新创建）
kubectl -n cicd delete deployment job-executor

# 或者清理整个 namespace（注意：会删除所有资源）
# kubectl delete namespace cicd
# kubectl create namespace cicd
```

## 前置条件

### 快速检查所有服务状态

**如果服务未运行，请先启动：**

```bash
minikube start

# PostgreSQL
echo 'DImuhappy32!' | sudo -S launchctl bootstrap system /Library/LaunchDaemons/postgresql-17.plist 2>/dev/null || echo "PostgreSQL already running or started"

# RabbitMQ
rabbitmq-server -detached
```

运行以下命令检查所有服务状态：

```bash
echo "=== 服务状态检查 ==="
echo ""
echo "1. Minikube:"
if minikube status >/dev/null 2>&1; then
  echo "  ✅ Minikube 正在运行"
else
  echo "  ❌ Minikube 未运行 - 运行: minikube start"
fi
echo ""
echo "2. PostgreSQL:"
if PGPASSWORD=cicd_password psql -h localhost -U cicd_user -d postgres -c "SELECT 1;" >/dev/null 2>&1; then
  echo "  ✅ PostgreSQL 正在运行"
else
  echo "  ❌ PostgreSQL 未运行 - 运行: echo 'DImuhappy32!' | sudo -S launchctl bootstrap system /Library/LaunchDaemons/postgresql-17.plist"
fi
echo ""
echo "3. RabbitMQ:"
if lsof -i :5672 >/dev/null 2>&1; then
  echo "  ✅ RabbitMQ 正在运行"
else
  echo "  ❌ RabbitMQ 未运行 - 运行: rabbitmq-server -detached"
fi
echo ""
echo "4. kubectl:"
if kubectl version --client >/dev/null 2>&1; then
  echo "  ✅ kubectl 已安装"
else
  echo "  ❌ kubectl 未安装"
fi
echo ""
echo "5. rabbitmqadmin:"
if rabbitmqadmin --version >/dev/null 2>&1; then
  echo "  ✅ rabbitmqadmin 可用"
else
  echo "  ⚠️  rabbitmqadmin 不可用（可能需要启用管理插件）"
fi
```

---

## 步骤执行说明：哪些步骤需要每次都操作？

### 首次完整设置（需要执行所有步骤）

第一次设置或代码/配置有变化时，需要执行所有步骤。

### 日常测试（代码和配置无变化）

**必须每次执行的步骤：**
- **步骤 3.1**：设置 Job Executor 的 port-forward（如果还没运行）
- **步骤 3.2**：启动 Pipeline Service（如果还没运行）
- **步骤 5**：执行 Pipeline（这是实际的测试）

**不需要每次执行的步骤：**
- **步骤 1.1**（构建 JAR）：只在 Job Executor 代码改动时需要
- **步骤 1.2**（构建镜像）：只在 Job Executor 代码改动时需要
- **步骤 1.3**（部署）：`kubectl apply` 是幂等的，配置没改不需要重复执行
- **步骤 1.4**（外部服务）：只在 Minikube 重启后需要（IP 可能变化）
- **步骤 2**（构建 CLI）：只在 CLI 代码改动时需要
- **步骤 4**（准备 YAML）：只需要一次，除非修改 pipeline 定义

### Minikube 重启后

Minikube 重启后，需要执行：
- **步骤 1.4**：`cd deploy/minikube && ./setup-external-services.sh`（更新 IP 地址）
- **步骤 3.1**：重新设置 port-forward（如果之前的进程已结束）

### 快速检查清单

在开始测试前，快速检查：

```bash
# 1. 检查 Job Executor 是否运行
kubectl -n cicd get pods | grep job-executor

# 2. 检查 port-forward 是否运行
lsof -i :8082 | grep LISTEN

# 3. 检查 Pipeline Service 是否运行
lsof -i :8080 | grep LISTEN
```

如果以上都正常，只需执行 **步骤 5**（执行 Pipeline）即可。

---

## 步骤 1：构建和部署 Job Executor

### 1.1 构建应用 JAR

```bash
cd /Users/di/tb-cicd
mvn clean package -DskipTests -pl cicd-job-executor-service -am
```

### 1.2 构建 Docker 镜像

```bash
eval $(minikube docker-env)
docker build -t cicd-job-executor:local cicd-job-executor-service
```

### 1.3 部署 Job Executor

```bash
cd deploy/minikube
kubectl apply -f namespace.yaml
kubectl apply -f config.yaml
kubectl apply -f job-executor.yaml
```

### 1.4 设置外部服务

```bash
cd /Users/di/tb-cicd/deploy/minikube
./setup-external-services.sh
```

**注意：** 必须在 `deploy/minikube/` 目录下执行此脚本。

### 1.5 验证部署

```bash
# 检查 Pod 状态
kubectl -n cicd get pods

# 如果 Pod 存在，等待部署完成并查看日志
kubectl -n cicd rollout status deploy/job-executor
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=50
```

**如果显示 "No resources found" 或 "deployment not found"：**
说明 Job Executor 还未部署，需要先执行步骤 1.1-1.3（构建 JAR、构建镜像、部署）。

**检查部署状态：**
```bash
# 检查是否有 JAR 文件
ls -la /Users/di/tb-cicd/cicd-job-executor-service/target/*.jar

# 检查 Docker 镜像是否存在
eval $(minikube docker-env)
docker images | grep cicd-job-executor:local

# 检查 Deployment
kubectl -n cicd get deployment job-executor
```

---

## 步骤 2：构建 CLI

```bash
cd /Users/di/tb-cicd
mvn clean package -DskipTests -pl cicd-cli -am
```

---

## 步骤 3：启动 Pipeline Service

### 3.1 设置 Job Executor 的 port-forward

Pipeline Service 需要访问 Job Executor，需要通过 port-forward 将 K8s 中的服务映射到本地：

```bash
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

**注意：** port-forward 会在后台持续运行，不会自动退出，这是正常行为。它需要保持运行以便 Pipeline Service 访问 Job Executor。

### 3.2 启动 Pipeline Service

```bash
cd /Users/di/tb-cicd/cicd-pipeline-service
mvn spring-boot:run
```

Pipeline Service 默认运行在 `http://localhost:8080`（查看启动日志确认端口）

**注意：** Pipeline Service 需要连接到：
- PostgreSQL：`localhost:5432/cicd_db`
- RabbitMQ：`localhost:5672`
- Job Executor：`http://localhost:8082/job-executor`（通过 port-forward）

---

## 步骤 4：准备 Pipeline YAML 文件

测试用的 pipeline 文件已创建在项目目录中：`/Users/di/Downloads/DistributedSkiResortSystem/.pipelines/test-pipeline.yaml`

该文件使用 `git clone` 方式获取代码（适合 DinD 环境），包含 3 个 jobs：
- `maven-compile`：构建阶段
- `maven-test`：测试阶段（依赖 maven-compile）
- `integration-test`：集成测试阶段（依赖 maven-test）

---

## 步骤 5：执行 Pipeline（使用 CLI）

### 终端 1：执行 Pipeline

```bash
cd /Users/di/tb-cicd
java -jar cicd-cli/target/cicd-cli-*.jar run --file /Users/di/Downloads/DistributedSkiResortSystem/.pipelines/test-pipeline.yaml
```

**注意：** CLI 默认连接到 `http://localhost:8080` 的 Pipeline Service。确保 Pipeline Service 正在运行。

CLI 会发送请求到 Pipeline Service，Pipeline Service 会：
1. 创建 pipeline execution 记录到数据库
2. 创建 stage execution 记录
3. 创建 job execution 记录（初始状态为 PENDING）
4. 发送 jobs 到 RabbitMQ
5. Job Executor 消费并执行 jobs
6. Job Executor 更新 job execution 状态为 SUCCESS/FAILED

---

## 终端 2：监控日志

### 监控 Job Executor 服务日志

```bash
kubectl -n cicd logs deploy/job-executor -c job-executor -f --tail=200
```

**这是 Job Executor 服务容器的日志**，包含：
- Job 从 RabbitMQ 队列被消费
- Docker 容器创建和启动
- Job 脚本执行输出（来自实际执行的容器）
- 执行完成和状态更新

### 可选：监控 Docker (DinD) 容器日志

如果需要查看 DinD (Docker-in-Docker) 容器的日志：

```bash
kubectl -n cicd logs deploy/job-executor -c dind -f --tail=200
```

**说明：**
- Job Executor 包含两个容器：`job-executor`（主服务）和 `dind`（Docker daemon）
- 通常只需查看 `job-executor` 容器的日志即可，因为它包含了 job 执行的主要信息

---

## 终端 3：验证结果

```bash
# 1. 从日志中提取 job 执行状态和退出码
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i "exit code\|completed\|status"

# 2. 查询数据库中的执行记录（验证完整流程）
# Pipeline Service 会创建完整的执行记录链：pipeline → stage → job
# PAGER=cat 禁用分页器，避免出现重复的表格显示
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, start_time, end_time FROM job_executions WHERE pipeline_name = 'DistributedSkiResortSystem' ORDER BY created_at DESC LIMIT 10;"

# 3. 查看 Pipeline 执行记录
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, run_number, created_at FROM pipeline_executions WHERE pipeline_name = 'DistributedSkiResortSystem' ORDER BY created_at DESC LIMIT 5;"

# 4. 检查 RabbitMQ 队列状态（验证消息是否已被消费）
rabbitmqadmin list queues
```

**验证说明：**
- **命令 1**：从 job-executor 日志中查看执行状态
- **命令 2**：查看 job execution 记录，应该看到所有 3 个 jobs 的状态（SUCCESS/FAILED）
- **命令 3**：查看 pipeline execution 记录，验证完整的执行链
- **命令 4**：确认所有消息已被消费

---

## 终端 4：检查 Kubernetes 运行状态

### 方式 1：使用 kubectl 命令检查

```bash
# 查看 pods 状态
kubectl -n cicd get pods

# 查看所有资源状态
kubectl -n cicd get all

# 查看 pod 详细信息（替换 <pod-name> 为实际的 pod 名称）
kubectl -n cicd describe pod <pod-name>

# 查看 job-executor 日志
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=100

# 实时监控 pods 状态
kubectl -n cicd get pods -w

# 查看事件（了解 pods 的状态变化）
kubectl -n cicd get events --sort-by='.lastTimestamp'
```

### 方式 2：使用 Kubernetes Dashboard（Web 界面）

启用并启动 Dashboard：

```bash
minikube addons enable dashboard
minikube dashboard
```

Dashboard 会自动在浏览器中打开，可以查看：
- Pods、Deployments、Services 状态
- 资源使用情况（CPU、内存）
- 实时日志
- 事件和配置信息

---

## 完整测试流程

1. **部署阶段**：
   - 构建并部署 Job Executor 到 Minikube
   - 设置外部服务（PostgreSQL、RabbitMQ）

2. **启动阶段**：
   - 构建 Pipeline Service 和 CLI
   - 设置 Job Executor port-forward
   - 启动 Pipeline Service

3. **执行阶段**：
   - 准备 Pipeline YAML 文件
   - 使用 CLI 执行 Pipeline
   - Pipeline Service 创建数据库记录并发送 jobs 到 RabbitMQ
   - Job Executor 消费并执行 jobs

4. **验证阶段**：
   - 监控日志查看执行过程
   - 查询数据库验证完整记录
   - 检查队列状态确认消息被消费

---

## 故障排除

```bash
# Job 未被消费
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i rabbitmq
rabbitmqadmin list queues

# Job 失败
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=500
kubectl -n cicd exec -it deployment/job-executor -c dind -- docker ps -a

# 数据库未更新
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i database
PGPASSWORD=cicd_password psql -h localhost -U cicd_user -d cicd_db -c "SELECT COUNT(*) FROM job_executions;"

# Pipeline Service 连接问题
# 检查 port-forward 是否运行：ps aux | grep port-forward
# 检查 Pipeline Service 日志是否有连接错误
# 确认 Job Executor service 端口：kubectl -n cicd get svc job-executor
```
