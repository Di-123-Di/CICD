# MINIO 配置说明

## 关于 MINIO

**MINIO 不需要注册账号！** MINIO 是一个**自托管**的对象存储服务（类似 AWS S3），用于存储 CI/CD pipeline 的执行日志。

## 快速开始

### 在本地运行 MINIO

在本地 Mac 上使用 Docker 运行 MINIO：

```bash
docker run -d \
  --name minio \
  -p 9000:9000 \
  -p 9001:9001 \
  -e "MINIO_ROOT_USER=minioadmin" \
  -e "MINIO_ROOT_PASSWORD=minioadmin" \
  -v minio_data:/data \
  minio/minio server /data --console-address ":9001"
```

然后：
1. 访问 http://localhost:9001 打开 MINIO 控制台
2. 使用 `minioadmin` / `minioadmin` 登录
3. 创建一个名为 `cicd-logs` 的 bucket（存储桶）

## 环境变量配置

代码中已经提供了**默认值**，所以即使不配置环境变量也能运行（使用默认值）。但为了正确连接到你的 MINIO 服务，建议配置以下环境变量：

### 在 `.env` 文件中配置（推荐）

```bash
# MINIO 配置
MINIO_ENDPOINT=http://localhost:9000        # MINIO 服务器地址
MINIO_ACCESS_KEY=minioadmin                  # 访问密钥（类似用户名）
MINIO_SECRET_KEY=minioadmin                  # 密钥（类似密码）
MINIO_BUCKET=cicd-logs                       # 存储桶名称
```

### 默认值说明

代码中的默认值（如果环境变量未设置）：
- `MINIO_ENDPOINT`: `http://localhost:9000`
- `MINIO_ACCESS_KEY`: `minioadmin`
- `MINIO_SECRET_KEY`: `minioadmin`
- `MINIO_BUCKET`: `cicd-logs`

## 验证配置

### 1. 检查 MINIO 服务是否运行

```bash
# 检查 MINIO 是否可访问
curl http://localhost:9000/minio/health/live
```

### 2. 检查 bucket 是否存在

访问 MINIO 控制台（http://localhost:9001），确认 `cicd-logs` bucket 已创建。

### 3. 查看日志

如果配置正确，在作业执行后，你应该能在日志中看到：
```
Successfully uploaded logs to MINIO for jobId: xxx
```

如果配置错误，会看到：
```
Error uploading logs to MINIO for jobId: xxx: Connection refused (non-fatal)
```

## 重要提示

1. **不需要注册账号**：MINIO 是自托管服务，不需要任何外部账号
2. **默认值可用**：代码已有默认值，可以直接测试（如果 MINIO 运行在 localhost:9000）
3. **错误不影响作业执行**：即使 MINIO 连接失败，作业仍会正常执行（只是日志不会上传）
4. **生产环境**：请修改默认密码，使用强密码

## 故障排查

### 问题：连接被拒绝
- 检查 MINIO 服务是否运行：`docker ps | grep minio`
- 检查端口是否正确：默认是 9000
- 检查防火墙设置

### 问题：认证失败
- 检查 `MINIO_ACCESS_KEY` 和 `MINIO_SECRET_KEY` 是否正确
- 如果是新安装的 MINIO，默认是 `minioadmin` / `minioadmin`

### 问题：Bucket 不存在
- 在 MINIO 控制台创建 `cicd-logs` bucket
- 或者修改 `MINIO_BUCKET` 环境变量使用已存在的 bucket

## 日志保留机制

**重要**：代码已经实现了在 pod 退出前自动保存日志的机制：

1. **自动上传**：在作业执行完成后（无论成功或失败），`DockerJobExecutor` 会自动调用 `MinioLogStorageService` 上传日志
2. **数据库记录**：日志上传后，`log_location` 会被保存到数据库的 `job_executions` 表中
3. **用户访问**：用户可以通过以下方式获取 MINIO 链接：
   - **API 端点**：`GET /api/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs`
   - **报告命令**：运行 `cicd report` 命令，报告中的每个作业都会显示 `logs: <MINIO_URL>`
   - **数据库查询**：直接从数据库查询 `log_location` 字段

## MINIO 链接格式

生成的 MINIO 链接格式：
- **Stdout**: `http://localhost:9000/cicd-logs/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stdout.log`
- **Stderr**: `http://localhost:9000/cicd-logs/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stderr.log`
- **目录链接**（在报告中显示）: `http://localhost:9000/cicd-logs/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`

## 用户如何访问日志

1. **通过 CLI 报告**：
   ```bash
   cicd report --pipeline test-pipeline --run 1
   ```
   报告会显示每个作业的 `logs: <MINIO_URL>`，用户可以复制链接访问

2. **通过 API**：
   ```bash
   curl http://localhost:8080/api/pipelines/test-pipeline/runs/1/stages/build/jobs/compile/logs
   ```
   返回 JSON：
   ```json
   {
     "log_location": "logs/test-pipeline/1/build/compile/",
     "stdout_url": "http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log",
     "stderr_url": "http://localhost:9000/cicd-logs/logs/test-pipeline/1/build/compile/stderr.log"
   }
   ```

3. **直接在 MINIO 控制台浏览**：
   - 访问 MINIO 控制台（http://localhost:9001）
   - 进入 `cicd-logs` bucket
   - 按照路径 `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/` 查找日志文件

## 数据存储位置

当 MINIO 部署在本地时，logs 实际存储在本地 Mac 的 Docker volume 中：

```
你的 Mac 硬盘
└── ~/Library/Containers/com.docker.docker/Data/vms/0/data/docker/volumes/minio_data/_data/
    └── cicd-logs/
        └── logs/
            └── {pipelineName}/
                └── {runNo}/
                    └── {stageName}/
                        └── {jobName}/
                            ├── stdout.log  ← 实际文件
                            └── stderr.log  ← 实际文件
```

**注意**：如果删除这个本地文件夹，MINIO 中的数据也会丢失，链接会失效。

## 下一步

配置完成后，运行一个测试作业，检查日志是否成功上传到 MINIO！
