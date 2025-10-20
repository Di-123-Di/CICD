# CI/CD 系统完整测试指南

## 概述

本文档提供了完整的 CI/CD 系统测试流程，包括数据库连接、RabbitMQ 集成、服务启动、API 测试和端到端测试。

## 终端使用建议

在测试过程中，建议使用多个终端窗口来并行监控不同组件：

- **终端1**: 主要操作终端，执行测试命令
- **终端2**: 监控服务日志和状态
- **终端3**: 监控数据库记录变化
- **终端4**: 监控 RabbitMQ 队列状态
- **浏览器**: 访问 RabbitMQ 管理界面 (http://localhost:15672)

> **💡 提示**: 文档中标注了 `💡 提示` 的地方，建议打开新的终端窗口进行监控操作。

## 前置条件

### 1. 环境准备
- Java 21 (已配置)
- Maven 3.8+
- Docker 和 Docker Compose
- PostgreSQL 14+

### 2. 服务依赖
- PostgreSQL 数据库 (端口 5433, 数据库名: cicd_db, 用户: cicd_user)
- RabbitMQ (端口 5672, 管理界面 15672)

### 3. 数据库配置

#### CI/CD 系统配置 (推荐)
- **主机**: localhost
- **端口**: 5433
- **数据库名**: cicd_db
- **用户名**: cicd_user
- **密码**: cicd_password
- **表**: pipeline_executions, stage_executions, job_executions

#### 不同 PostgreSQL 安装方式
1. **Docker PostgreSQL** (推荐用于 CI/CD)
   - 端口: 5433
   - 无需密码认证
   - 容器名: postgres-cicd

2. **系统 PostgreSQL**
   - 端口: 5432
   - 需要密码认证
   - 用户: postgres

3. **Homebrew PostgreSQL**
   - 端口: 5432
   - 通过 brew services 管理
   - 用户: postgres

## 测试流程

### 第一阶段：环境验证

#### 1.1 检查 Java 版本
```bash
java -version
# 应该显示 Java 21
```

#### 1.2 检查 Maven 版本
```bash
mvn -version
# 应该使用 Java 21
```

### 第二阶段：编译项目

#### 2.1 编译项目
```bash
# 清理并编译所有模块
mvn clean package -DskipTests

# 检查编译结果
ls -la cicd-pipeline-service/target/*.jar
ls -la cicd-job-executor-service/target/*.jar
ls -la cicd-cli/target/*.jar
```

### 第三阶段：数据库设置和验证

#### 3.1 启动 PostgreSQL
```bash
# 方法1: 检查系统 PostgreSQL (端口 5432)
ps aux | grep postgres
netstat -an | grep 5432

# 方法2: 检查 Docker PostgreSQL (端口 5433) - 推荐用于 CI/CD
docker ps | grep postgres
lsof -i :5433

# 方法3: 如果使用 Homebrew 安装的 PostgreSQL
brew services list | grep postgresql
brew services start postgresql

# 方法4: 如果使用 Docker PostgreSQL (推荐)
# 首先检查容器是否存在
docker ps -a | grep postgres-cicd

# 如果容器不存在，先创建它
if ! docker ps -a | grep -q postgres-cicd; then
  echo "创建 PostgreSQL 容器..."
  docker run -d --name postgres-cicd \
    -e POSTGRES_DB=cicd_db \
    -e POSTGRES_USER=cicd_user \
    -e POSTGRES_PASSWORD=cicd_password \
    -p 5433:5432 \
    postgres:14
  echo "等待容器启动..."
  sleep 10
fi

# 启动容器
docker start postgres-cicd
```

#### 3.2 设置数据库
```bash
# 运行数据库设置脚本 (使用 cicd_user 用户)
./setup-database.sh
```

#### 3.3 验证数据库连接
```bash
# 测试数据库连接
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT 1;"

# 检查表是否创建
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "\dt"

# 预期输出: 应该看到 pipeline_executions, stage_executions, job_executions 表
```

#### 3.4 检查数据库记录
```bash
# 查看所有 pipeline 执行记录
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "
SELECT 
    pe.id,
    pe.pipeline_name,
    pe.status,
    pe.start_time,
    COUNT(se.id) as stage_count,
    COUNT(je.id) as job_count
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
LEFT JOIN job_executions je ON se.id = je.stage_execution_id
GROUP BY pe.id, pe.pipeline_name, pe.status, pe.start_time
ORDER BY pe.start_time DESC
LIMIT 5;
"
```

### 第四阶段：RabbitMQ 设置和验证

> **💡 提示**: RabbitMQ 必须在 CI/CD 服务之前启动，因为服务启动时需要连接到 RabbitMQ。

#### 4.1 设置 RabbitMQ
```bash
# 方法1: 使用自动化设置脚本 (推荐)
./setup-rabbitmq.sh

# 方法2: 使用 Docker Compose
docker-compose up -d rabbitmq

# 方法3: 使用自定义配置
./setup-rabbitmq.sh -u myuser -p mypass -P 5672 -M 15672
```

#### 4.2 验证 RabbitMQ 连接
```bash
# 运行连接测试脚本
./test-rabbitmq-connection.sh

# 运行集成测试脚本
./test-rabbitmq.sh

# 运行详细测试
./test-rabbitmq-connection.sh -d
```

#### 4.3 检查 RabbitMQ 管理界面
- 打开浏览器访问: http://localhost:15672
- 用户名: admin
- 密码: admin
- 检查基础队列: 应该看到 `job.retry.exhausted.dlq` 等基础队列
- **注意**: CI/CD 专用队列 (`cicd.job.queue`, `cicd.job.dlq`, `cicd.job.status.queue`) 将在第五阶段启动 CI/CD 服务后自动创建

> **💡 提示**: 建议打开新的终端窗口来监控 RabbitMQ 管理界面，这样可以同时进行命令行操作和 Web 界面监控。

#### 4.4 验证队列状态
```bash
# 检查基础队列状态
docker exec -it cicd-rabbitmq rabbitmqctl list_queues name messages consumers

# 检查交换机状态
docker exec -it cicd-rabbitmq rabbitmqctl list_exchanges name type

# 检查绑定状态
docker exec -it cicd-rabbitmq rabbitmqctl list_bindings
```

**预期结果**: 此时应该只看到基础队列（如 `job.retry.exhausted.dlq`），CI/CD 专用队列将在服务启动后创建。

### 第五阶段：启动 CI/CD 服务

> **💡 提示**: 确保 PostgreSQL 和 RabbitMQ 都已启动并运行正常，然后再启动 CI/CD 服务。

#### 5.0 依赖检查
```bash
# 检查 PostgreSQL 是否运行
docker ps | grep postgres-cicd
lsof -i :5433

# 检查 RabbitMQ 是否运行
docker ps | grep rabbitmq
lsof -i :5672
lsof -i :15672

# 如果任何服务未运行，请先启动它们
```

#### 5.1 启动 CI/CD 服务

**启动 Pipeline Service:**
```bash
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar &
```

**启动 Job Executor Service:**
```bash
java -jar cicd-job-executor-service/target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar &
```

> **💡 提示**: 服务启动后会在后台运行，你可以继续在当前终端进行后续操作，或者打开新的终端窗口进行监控。

#### 5.2 验证服务状态
```bash
# 检查服务进程
ps aux | grep java | grep -E "(pipeline|job-executor)"

# 检查端口占用
lsof -i :8080  # Pipeline Service
lsof -i :8082  # Job Executor Service (如果有)
```

#### 5.3 验证 CI/CD 队列创建
```bash
# 检查 CI/CD 专用队列是否已创建
docker exec -it cicd-rabbitmq rabbitmqctl list_queues name messages consumers

# 预期看到以下队列:
# - cicd.job.queue (主要作业队列)
# - cicd.job.dlq (死信队列)
# - cicd.job.status.queue (状态更新队列)
# - job.retry.exhausted.dlq (重试耗尽死信队列)
```

**💡 提示**: 如果队列没有创建，检查服务日志：
```bash
# 检查 Pipeline Service 日志
docker logs cicd-pipeline-service 2>&1 | tail -20

# 检查 Job Executor Service 日志  
docker logs cicd-job-executor-service 2>&1 | tail -20
```

### 第六阶段：API 测试

#### 6.1 测试 Pipeline Service 健康检查
```bash
# 测试健康检查端点
curl -f http://localhost:8080/api/actuator/health

# 预期响应: {"status":"UP"}
```

#### 6.2 测试 Pipeline 执行 API
```bash
# 创建测试 pipeline 配置
cat > test-pipeline.yaml << 'EOF'
name: "Test Pipeline"
stages:
  - name: "Build"
    jobs:
      - name: "Test Job"
        image: "alpine:latest"
        script:
          - "echo 'Hello World'"
          - "sleep 2"
        workingDirectory: "/tmp"
EOF

# 使用 CLI 提交 pipeline 执行请求（推荐方式）
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file test-pipeline.yaml

# 或者直接使用 API（需要完整的 pipeline 配置）
curl -X POST http://localhost:8080/api/pipelines/execute \
  -H "Content-Type: application/json" \
  -d '{
    "pipelineName": "Test Pipeline",
    "workingDirectory": "/tmp",
    "repositoryType": "LOCAL",
    "gitHash": "test-hash",
    "gitBranch": "main",
    "gitRepo": "test-repo",
    "stages": [
      {
        "name": "Build",
        "jobs": [
          {
            "name": "Test Job",
            "image": "alpine:latest",
            "script": ["echo '\''Hello World'\''", "sleep 2"],
            "workingDirectory": "/tmp"
          }
        ]
      }
    ]
  }'
```

#### 6.3 检查 Pipeline 状态
```bash
# 获取 pipeline 状态 (替换 {pipelineId} 为实际 ID)
curl http://localhost:8080/api/pipelines/{pipelineId}/status

# 预期响应包含 pipeline 执行状态
# 示例响应:
# {
#   "executionId": "12345",
#   "status": "RUNNING",
#   "pipelineName": "Test Pipeline",
#   "totalJobs": 1,
#   "completedJobs": 0,
#   "failedJobs": 0,
#   "startedAt": "2025-10-19T18:27:25.350639",
#   "completedAt": null,
#   "orderedJobs": [...]
# }
```

**💡 提示**: 如果不知道 pipeline ID，可以先列出所有 pipelines：
```bash
# 列出所有 pipelines
curl http://localhost:8080/api/pipelines

# 或者使用 CLI 查看状态
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar status
```

### 第七阶段：RabbitMQ 消息验证

#### 7.1 检查队列状态
```bash
# 使用 rabbitmqctl 检查队列
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers

# 预期看到:
# cicd.job.queue    0    1
# cicd.job.dlq      0    0
# cicd.job.status.queue    0    1
# job.retry.exhausted.dlq  0    0
```

#### 7.2 监控消息流
```bash
# 监控队列消息
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers

# 提交 pipeline 后再次检查，应该看到消息计数变化
```

> **💡 提示**: 建议打开新的终端窗口来持续监控消息流，这样可以实时观察队列状态变化。

### 第八阶段：端到端测试

#### 8.1 使用真实项目测试

**项目准备:**
```bash
# 切换到测试项目目录
cd /Users/di/Downloads/DistributedSkiResortSystem

# 检查项目结构
ls -la
# 应该看到: client-part1/, consumer/, server-spring/, pom.xml 等

# 检查 CI/CD 配置文件
ls -la cicd*.yaml
# 应该看到: cicd-pipeline.yaml
```

**运行完整测试:**
```bash
# 方法1: 使用自动化测试脚本（如果存在）
./test-cicd.sh

# 方法2: 使用 CI/CD CLI 运行完整 pipeline
java -jar /Users/di/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml

# 方法3: 从 CI/CD 项目目录运行
cd /Users/di/tb-cicd
java -jar cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file /Users/di/Downloads/DistributedSkiResortSystem/cicd-pipeline.yaml
```

**测试配置文件说明:**
- `cicd-pipeline.yaml`: 完整的 CI/CD pipeline，包含构建、测试、部署、集成测试等所有阶段

#### 8.2 验证数据库记录更新
```bash
# 检查最新的 pipeline 执行记录
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "
SELECT 
    pe.id,
    pe.pipeline_name,
    pe.status,
    pe.start_time,
    pe.end_time,
    se.stage_name,
    se.status as stage_status,
    je.job_id,
    je.job_name,
    je.status as job_status
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
LEFT JOIN job_executions je ON se.id = je.stage_execution_id
WHERE pe.pipeline_name LIKE '%DistributedSkiResortSystem%'
ORDER BY pe.start_time DESC, se.stage_order, je.job_order
LIMIT 20;
"
```

> **💡 提示**: 建议打开新的终端窗口来持续监控数据库记录，这样可以实时观察 pipeline 执行状态的变化。

### 第九阶段：错误处理和恢复测试

#### 9.1 测试服务重启
```bash
# 停止服务
pkill -f "cicd-pipeline-service"
pkill -f "cicd-job-executor-service"

# 重新启动服务
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar &
java -jar cicd-job-executor-service/target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar &
```

#### 9.2 测试数据库连接中断
```bash
# 停止 PostgreSQL 容器
docker stop postgres-cicd

# 尝试提交 pipeline (应该失败)
curl -X POST http://localhost:8080/api/pipelines/execute \
  -H "Content-Type: application/json" \
  -d '{"pipelineName": "Test Pipeline", "workingDirectory": "/tmp", "repositoryType": "LOCAL"}'

# 重启 PostgreSQL 容器
docker start postgres-cicd

# 等待容器启动
sleep 10
```

#### 9.3 测试 RabbitMQ 连接中断
```bash
# 停止 RabbitMQ 容器
docker stop cicd-rabbitmq

# 尝试提交 pipeline (应该失败)
curl -X POST http://localhost:8080/api/pipelines/execute \
  -H "Content-Type: application/json" \
  -d '{"pipelineName": "Test Pipeline", "workingDirectory": "/tmp", "repositoryType": "LOCAL"}'

# 重启 RabbitMQ 容器
docker start cicd-rabbitmq

# 等待容器启动
sleep 10
```

## 📝 修复说明

**本指南已修复以下问题：**

1. **第四阶段 4.3**: 修正了队列检查期望，明确说明 CI/CD 专用队列在服务启动后创建
2. **第六阶段 6.2**: 修复了 API 测试格式，添加了完整的 pipeline 配置和 CLI 使用方式
3. **第六阶段 6.3**: 添加了详细的响应示例和获取 pipeline ID 的方法
4. **第七阶段**: 修复了容器名称，使用 `cicd-rabbitmq` 而不是动态查询
5. **第八阶段**: 添加了多种运行方式，包括从不同目录运行 CLI
6. **第九阶段**: 修复了数据库和 RabbitMQ 连接中断测试，使用正确的容器名称

## 验证清单

### ✅ 数据库验证
- [ ] PostgreSQL 服务运行正常 (Docker/系统/Homebrew)
- [ ] 数据库连接成功 (端口 5433 用于 CI/CD)
- [ ] 表结构创建正确
- [ ] Pipeline 执行记录正确存储
- [ ] 状态更新正确传播
- [ ] 正确的数据库配置 (cicd_db, cicd_user)

### ✅ RabbitMQ 验证
- [ ] RabbitMQ 容器运行正常
- [ ] 连接测试通过 (`./test-rabbitmq-connection.sh`)
- [ ] 队列创建成功 (`cicd.job.queue`, `cicd.job.dlq`, `cicd.job.status.queue`)
- [ ] 交换机创建成功 (`cicd.job.exchange`, `cicd.job.status.exchange`)
- [ ] 消息发送和接收正常
- [ ] 死信队列配置正确
- [ ] 管理界面可访问 (http://localhost:15672)
- [ ] 认证功能正常
- [ ] 虚拟主机配置正确

### ✅ 服务验证
- [ ] Pipeline Service 启动成功
- [ ] Job Executor Service 启动成功
- [ ] API 端点响应正常
- [ ] 健康检查通过
- [ ] 日志输出正常

### ✅ 集成验证
- [ ] CLI 到 Pipeline Service 通信正常
- [ ] Pipeline Service 到 Job Executor Service 通信正常
- [ ] 数据库状态实时更新
- [ ] 错误处理机制工作正常
- [ ] 端到端流程完整

## 故障排除

### 常见问题

#### 1. 端口冲突
```bash
# 检查端口占用
lsof -i :8080
lsof -i :5433
lsof -i :5672

# 终止占用进程
kill -9 <PID>
```

#### 2. 数据库连接失败
```bash
# 检查 PostgreSQL 状态 (多种方式)

# 方式1: 检查系统 PostgreSQL (端口 5432)
ps aux | grep postgres
netstat -an | grep 5432

# 方式2: 检查 Docker PostgreSQL (端口 5433) - CI/CD 推荐
docker ps | grep postgres
lsof -i :5433

# 方式3: 检查 Homebrew PostgreSQL
brew services list | grep postgresql

# 重启 PostgreSQL (根据安装方式选择)
# Docker 方式 (推荐)
docker start postgres-cicd

# Homebrew 方式
brew services restart postgresql

# 系统方式 (需要密码)
sudo launchctl load -w /Library/LaunchDaemons/com.edb.launchd.postgresql-*.plist

# 重新设置数据库
./setup-database.sh

# 验证数据库配置
# CI/CD 配置: 主机 localhost, 端口 5433, 数据库 cicd_db, 用户 cicd_user
# 系统配置: 主机 localhost, 端口 5432, 数据库 postgres, 用户 postgres (需要密码)
```

#### 3. RabbitMQ 连接失败
```bash
# 检查容器状态
docker ps | grep rabbitmq

# 使用自动化脚本重新设置
./setup-rabbitmq.sh -f

# 或手动重启 RabbitMQ
docker-compose down
docker-compose up -d rabbitmq

# 运行连接测试
./test-rabbitmq-connection.sh

# 检查详细日志
docker logs $(docker ps -q --filter "name=rabbitmq")
```

#### 4. 服务启动失败
```bash
# 检查 Java 版本
java -version

# 检查 JAR 文件
ls -la */target/*.jar

# 重新编译
mvn clean package -DskipTests
```

## 性能测试

### 负载测试
```bash
# 并发提交多个 pipeline
for i in {1..10}; do
  curl -X POST http://localhost:8080/api/pipelines/execute \
    -H "Content-Type: application/json" \
    -d "{\"pipelineName\": \"Load Test $i\", \"workingDirectory\": \"/tmp\", \"repositoryType\": \"LOCAL\"}" &
done
```

> **💡 提示**: 负载测试期间，建议打开新的终端窗口来监控系统资源使用情况和队列状态。

### 监控资源使用
```bash
# 监控 CPU 和内存使用
top -p $(pgrep -f "cicd-.*-service")

# 监控数据库连接
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT count(*) FROM pg_stat_activity WHERE datname = 'cicd_db';"
```

## 清理

### 停止所有服务
```bash
# 停止 Java 服务
pkill -f "cicd-.*-service"

# 停止 RabbitMQ
docker-compose down

# 停止 PostgreSQL (可选)
brew services stop postgresql
```

### 清理数据
```bash
# 清理数据库 (谨慎使用)
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "
TRUNCATE TABLE job_executions CASCADE;
TRUNCATE TABLE stage_executions CASCADE;
TRUNCATE TABLE pipeline_executions CASCADE;
"
```

## 相关文档和脚本

### 设置脚本
- `setup-database.sh` - 数据库自动化设置脚本
- `setup-rabbitmq.sh` - RabbitMQ 自动化设置脚本

### 测试脚本
- `test-database.sh` - 数据库连接和功能测试
- `test-rabbitmq.sh` - RabbitMQ 集成测试
- `test-rabbitmq-connection.sh` - RabbitMQ 连接测试

### 文档
- `DATABASE_SETUP.md` - 数据库设置详细指南
- `RABBITMQ_SETUP.md` - RabbitMQ 设置详细指南
- `COMPLETE_TESTING_GUIDE.md` - 本文件，完整测试指南

### 快速开始
```bash
# 1. 编译项目
mvn clean package -DskipTests

# 2. 创建并启动 PostgreSQL 容器 (使用 cicd_user 用户)
docker run -d --name postgres-cicd \
  -e POSTGRES_DB=cicd_db \
  -e POSTGRES_USER=cicd_user \
  -e POSTGRES_PASSWORD=cicd_password \
  -p 5433:5432 \
  postgres:14

# 等待容器启动
sleep 10

# 设置数据库 (使用 cicd_user 用户)
./setup-database.sh

# 3. 设置 RabbitMQ
./setup-rabbitmq.sh

# 4. 启动 CI/CD 服务
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar &
java -jar cicd-job-executor-service/target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar &

# 5. 运行完整测试
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "\dt"
./test-rabbitmq-connection.sh

# 6. 运行端到端测试
cd /path/to/test-project
./test-cicd.sh
```

> **💡 提示**: 建议在步骤3后打开新的终端窗口来监控服务状态，在步骤6前打开另一个终端来监控数据库和队列状态。

### 数据库配置说明
- **CI/CD 端口**: 5433 (Docker PostgreSQL)
- **系统端口**: 5432 (系统/Homebrew PostgreSQL)
- **数据库名**: cicd_db (不是 cicd_pipeline)
- **连接字符串**: `jdbc:postgresql://localhost:5433/cicd_db`
- **测试脚本**: `./test-database.sh` 已配置正确的端口和数据库名

### PostgreSQL 安装方式选择
1. **Docker 方式** (推荐): 无需密码，端口 5433，适合 CI/CD
2. **系统方式**: 需要密码，端口 5432，需要额外配置
3. **Homebrew 方式**: 通过 brew services 管理，端口 5432

## 总结

本测试指南涵盖了 CI/CD 系统的完整测试流程，从基础环境验证到端到端集成测试。按照此指南执行测试，可以确保系统的各个组件正常工作，数据库和 RabbitMQ 集成正确，整个 CI/CD 流程能够顺利执行。

### 新增功能
- **自动化设置脚本**: 提供一键设置数据库和 RabbitMQ 的功能
- **详细测试脚本**: 包含连接测试、集成测试和功能测试
- **完整文档**: 提供详细的设置和故障排除指南

建议定期执行这些测试，特别是在系统更新或配置更改后，以确保系统的稳定性和可靠性。
