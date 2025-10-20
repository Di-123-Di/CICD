# CI/CD 系统完整测试指南

## 概述

本文档提供了完整的 CI/CD 系统测试流程，专注于使用真实项目 `/Users/di/Downloads/DistributedSkiResortSystem` 进行端到端测试。

## 终端使用建议

在测试过程中，建议使用多个终端窗口来并行监控不同组件：

- **Terminal 1**: 主要操作终端，执行测试命令
- **Terminal 2**: 监控服务日志和状态
- **Terminal 3**: 监控数据库记录变化
- **Terminal 4**: 监控 RabbitMQ 队列状态
- **浏览器**: 访问 RabbitMQ 管理界面 (http://localhost:15672)

## 开始测试

请按照下面的详细步骤进行完整的端到端测试。

## 第一阶段：环境准备和编译

### 1.1 检查端口占用
**Terminal 1**: 执行以下命令
```bash
./check-ports.sh
```

**预期结果**: 所有端口都应该空闲，或者显示当前占用的进程。

### 1.2 启动 Docker 容器（仅在需要时）
**Terminal 1**: 如果端口检查显示容器未运行，执行以下命令
```bash
# 启动 PostgreSQL 容器
docker start postgres-cicd

# 启动 RabbitMQ 容器
docker start cicd-rabbitmq

# 验证容器运行状态
docker ps | grep -E "(postgres-cicd|cicd-rabbitmq)"
```

**预期结果**: 两个容器都应该显示 `Up` 状态。

**如果容器已经在运行，跳过此步骤。**

### 1.3 编译项目
**Terminal 1**: 执行以下命令
```bash
mvn clean package -DskipTests
```

**预期结果**: 所有模块编译成功，生成 JAR 文件。

---

## 第二阶段：数据库设置和验证

### 2.1 设置数据库
**Terminal 1**: 执行以下命令
```bash
./setup-database.sh
```

**预期结果**: 数据库表创建成功，显示 "Database setup completed successfully"。

**重要**: 脚本执行完成后会停留在 psql 提示符（显示 `cicd_db=>`），需要按 `Ctrl+C` 退出才能继续执行下一个命令。

### 2.2 验证数据库连接
**Terminal 1**: 执行以下命令
```bash
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT 1;"
```

**预期结果**: 返回 `?column?` 和 `1`。

### 2.3 检查数据库表
**Terminal 1**: 执行以下命令
```bash
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "\dt"
```

**预期结果**: 显示以下表：
- `pipeline_executions`
- `stage_executions` 
- `job_executions`
- `flyway_schema_history` (Flyway 版本管理表)

---

## 第三阶段：RabbitMQ 设置和验证

### 3.1 验证 RabbitMQ 连接
**Terminal 1**: 执行以下命令
```bash
./test-rabbitmq-connection.sh
```

**预期结果**: 所有测试都应该通过，显示 "✓" 标记。

### 3.2 检查 RabbitMQ 管理界面
**浏览器**: 打开浏览器访问
访问: http://localhost:15672
- 用户名: admin
- 密码: admin

**预期结果**: 能够成功登录，看到 RabbitMQ 管理界面。

### 3.3 检查队列状态
**Terminal 1**: 执行以下命令
```bash
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers
```

**预期结果**: 
此时，由于 CI/CD 服务尚未启动，RabbitMQ 中应该**没有**任何业务队列。

你可能会看到类似这样的输出：
```
Timeout: 60.0 seconds ...
Listing queues for vhost / ...
```

这表明 `rabbitmqctl` 命令正在执行，但由于没有业务队列，输出会显示为空或者超时。

**重要提示**: 业务队列（`cicd.job.queue` 等）将在 **第四阶段：启动 CI/CD 服务** 后自动创建。

---

## 第四阶段：启动 CI/CD 服务

### 4.1 检查服务状态
**Terminal 1**: 执行以下命令
```bash
ps aux | grep java | grep -E "(cicd-pipeline|cicd-job-executor)"
```

**如果服务已经在运行，跳过启动步骤，直接进行验证。**

### 4.2 启动 Pipeline Service（仅在需要时）
**Terminal 1**: 执行以下命令
```bash
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar &
```

**预期结果**: 服务启动成功，显示 "Started PipelineServiceApplication"。

**注意**: 使用 `&` 让服务在后台运行，终端会立即返回，可以继续输入命令。如果服务在前台运行（显示启动日志后没有返回命令提示符），请按 `Ctrl+C` 终止服务，然后重新启动。

### 4.3 启动 Job Executor Service（仅在需要时）
**Terminal 2**: 执行以下命令
```bash
# 打开新终端，进入项目目录
cd /Users/di/tb-cicd

# 启动 Job Executor Service
java -jar cicd-job-executor-service/target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar &
```

**预期结果**: 服务启动成功，显示 "Started JobExecutorServiceApplication"。

### 4.4 准备功能测试
**打开新的 Terminal 3**: 准备进行端到端测试

**注意**: 确保 Terminal 1 和 Terminal 2 中的服务都已成功启动，然后可以直接进行下一步测试。

### 4.5 验证 CI/CD 队列创建
**Terminal 3**: 执行以下命令
```bash
# 进入项目目录
cd /Users/di/tb-cicd

# 检查队列状态
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers
```

**预期结果**: 应该看到以下队列：
- `cicd.job.queue` - 作业队列（应该有 1 个消费者）
- `cicd.job.dlq` - 死信队列
- `cicd.job.status.queue` - 状态更新队列
- `job.retry.exhausted.dlq` - 重试耗尽死信队列

**注意**: 队列是在 CI/CD 服务启动时自动创建的，现在验证服务是否正确连接到队列。

---

## 第五阶段：真实项目端到端测试

### 5.1 准备真实项目
**Terminal 3**: 执行以下命令
```bash
# 进入真实项目目录
cd /Users/di/Downloads/DistributedSkiResortSystem

# 检查项目结构
ls -la
```

**预期结果**: 看到项目文件和 `cicd-pipeline.yaml` 文件。

### 5.2 运行 CI/CD 管道
**Terminal 3**: 执行以下命令
```bash
java -jar /Users/di/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml
```

**预期结果**: 
- 显示 "Starting pipeline execution via Pipeline Service..."
- 显示 "✓ Jobs ordered and ready for execution"
- 显示 "Execution ID: X"
- 显示 "Status: RUNNING"

### 5.3 监控数据库记录变化
**打开新的 Terminal 4**: 执行以下命令进行监控

**注意**: 如果系统提示 `zsh: command not found: watch`，需要先安装 watch 命令：
```bash
# 安装 watch 命令（macOS 用户）
brew install watch
```

```bash
# 进入项目目录
cd /Users/di/tb-cicd

# 监控 pipeline_executions 表
watch -n 2 "PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c \"SELECT id, pipeline_name, status, start_time FROM pipeline_executions ORDER BY id DESC LIMIT 3;\""
```

**预期结果**: 看到新的 pipeline 记录被创建，状态从 PENDING 变为 RUNNING。

### 5.4 监控 RabbitMQ 队列状态
**打开新的 Terminal 5**: 执行以下命令进行监控

**注意**: 如果系统提示 `zsh: command not found: watch`，需要先安装 watch 命令（参考 5.3 的安装说明）。

```bash
# 进入项目目录
cd /Users/di/tb-cicd

# 监控队列消息
watch -n 2 "docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers"
```

**预期结果**: 
- 消费者数量保持为 1（Job Executor Service 已连接）
- 消息数量通常为 0（消息被快速消费）
- 如果看到消息数量 > 0，说明有作业正在处理中

### 5.5 监控服务日志
**打开新的 Terminal 6**: 执行以下命令进行监控

```bash
# 进入项目目录
cd /Users/di/tb-cicd

# 监控 Pipeline Service 日志（如果服务在前台运行，会直接显示日志）
# 如果服务在后台运行，可以通过以下方式查看进程
ps aux | grep java | grep -E "(cicd-pipeline|cicd-job-executor)"
```

**预期结果**: 看到服务处理消息的日志输出。

**注意**: 由于服务在后台运行，日志可能不会直接显示。可以通过 RabbitMQ 管理界面和数据库监控来观察系统状态。

### 5.6 检查 RabbitMQ 管理界面
**浏览器**: 打开新标签页访问

访问: http://localhost:15672
- 进入 "Queues" 页面
- 查看 `cicd.job.queue` 的消息数量变化

**预期结果**: 看到消息在队列中传递，消息数量实时变化。

---

## 第六阶段：验证测试结果

### 6.1 检查 Pipeline 状态
**Terminal 1**: 执行以下命令
```bash
curl http://localhost:8080/api/pipelines/1/status
```

**预期结果**: 返回 JSON 格式的 pipeline 状态信息。

### 6.2 检查数据库最终状态
**Terminal 1**: 执行以下命令
```bash
# 检查 pipeline 执行记录
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, start_time, end_time FROM pipeline_executions ORDER BY id DESC LIMIT 3;"

# 检查 job 执行记录
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT job_name, stage_name, status, start_time, end_time FROM job_executions ORDER BY id DESC LIMIT 5;"
```

**预期结果**: 看到完整的执行记录，包括开始和结束时间。

### 6.3 检查 RabbitMQ 最终状态
**Terminal 1**: 执行以下命令
```bash
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers
```

**预期结果**: 队列中应该没有未处理的消息，消费者数量为 1。

---

## 第七阶段：故障恢复测试

### 7.1 数据库中断测试
**Terminal 1**: 执行以下命令进行测试

```bash
# 停止 PostgreSQL 容器
docker stop postgres-cicd

# 尝试运行新的 pipeline
java -jar /Users/di/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml

# 重新启动 PostgreSQL
docker start postgres-cicd
```

**预期结果**: 数据库中断时 pipeline 应该失败，重启后应该恢复正常。

### 7.2 RabbitMQ 中断测试
**Terminal 1**: 执行以下命令进行测试

```bash
# 停止 RabbitMQ 容器
docker stop cicd-rabbitmq

# 尝试运行新的 pipeline
java -jar /Users/di/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml

# 重新启动 RabbitMQ
docker start cicd-rabbitmq
```

**预期结果**: RabbitMQ 中断时 pipeline 应该失败，重启后应该恢复正常。

---

## 第八阶段：清理和总结

### 8.1 停止服务
**Terminal 1**: 执行以下命令
```bash
# 停止 Java 服务
pkill -f "cicd-pipeline-service"
pkill -f "cicd-job-executor-service"

# 停止 Docker 容器
docker stop postgres-cicd cicd-rabbitmq
```

### 8.2 清理端口
**Terminal 1**: 执行以下命令
```bash
./check-ports.sh
```

**预期结果**: 所有端口都应该空闲。

### 8.3 测试总结
检查以下项目是否都正常工作：

- ✅ PostgreSQL 数据库连接和表创建
- ✅ RabbitMQ 队列创建和消息传递
- ✅ Pipeline Service 和 Job Executor Service 启动
- ✅ 真实项目 CI/CD 管道执行
- ✅ 数据库记录正确写入
- ✅ 服务日志正常输出
- ✅ 故障恢复机制工作正常

---

## 常见问题排查

### 问题1: 端口被占用
**Terminal 1**: 执行以下命令
```bash
# 查看端口占用
lsof -i :8080
lsof -i :8082
lsof -i :5433
lsof -i :5672

# 杀死占用进程
kill -9 <PID>
```

### 问题2: 数据库连接失败
**Terminal 1**: 执行以下命令
```bash
# 检查 PostgreSQL 容器状态
docker ps | grep postgres

# 检查数据库日志
docker logs postgres-cicd
```

### 问题3: RabbitMQ 连接失败
**Terminal 1**: 执行以下命令
```bash
# 检查 RabbitMQ 容器状态
docker ps | grep rabbitmq

# 检查 RabbitMQ 日志
docker logs cicd-rabbitmq
```

### 问题4: 服务启动失败
**Terminal 1**: 执行以下命令
```bash
# 检查 Java 版本
java -version

# 检查 Maven 编译
mvn clean package -DskipTests

# 检查服务日志
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```


## 总结

本测试指南专注于使用真实项目进行端到端测试，通过监控数据库记录、RabbitMQ 队列状态和服务日志来验证 CI/CD 系统的完整功能。测试过程简单明了，重点关注系统的核心功能和数据流。