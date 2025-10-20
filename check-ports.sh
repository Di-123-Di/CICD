#!/bin/bash

# CI/CD 系统端口检查脚本
# 检查所有相关端口的使用状态

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}=== CI/CD 系统端口状态检查 ===${NC}"
echo

# 检查端口 5433 (PostgreSQL)
if lsof -i :5433 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ 端口 5433 (PostgreSQL CI/CD): 被占用${NC}"
    lsof -i :5433 | head -2 | tail -1
else
    echo -e "${RED}❌ 端口 5433 (PostgreSQL CI/CD): 空闲${NC}"
fi
echo

# 检查端口 5672 (RabbitMQ AMQP)
if lsof -i :5672 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ 端口 5672 (RabbitMQ AMQP): 被占用${NC}"
    lsof -i :5672 | head -2 | tail -1
else
    echo -e "${RED}❌ 端口 5672 (RabbitMQ AMQP): 空闲${NC}"
fi
echo

# 检查端口 15672 (RabbitMQ Management)
if lsof -i :15672 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ 端口 15672 (RabbitMQ Management): 被占用${NC}"
    lsof -i :15672 | head -2 | tail -1
else
    echo -e "${RED}❌ 端口 15672 (RabbitMQ Management): 空闲${NC}"
fi
echo

# 检查端口 8080 (Pipeline Service)
if lsof -i :8080 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ 端口 8080 (Pipeline Service): 被占用${NC}"
    lsof -i :8080 | head -2 | tail -1
else
    echo -e "${RED}❌ 端口 8080 (Pipeline Service): 空闲${NC}"
fi
echo

# 检查端口 8082 (Job Executor Service)
if lsof -i :8082 >/dev/null 2>&1; then
    echo -e "${GREEN}✅ 端口 8082 (Job Executor Service): 被占用${NC}"
    lsof -i :8082 | head -2 | tail -1
else
    echo -e "${RED}❌ 端口 8082 (Job Executor Service): 空闲${NC}"
fi
echo

# 检查重复进程
echo -e "${BLUE}=== 检查重复进程 ===${NC}"

# 检查 Pipeline Service
pipeline_count=$(ps aux | grep "cicd-pipeline-service" | grep -v grep | wc -l)
if [ $pipeline_count -gt 1 ]; then
    echo -e "${YELLOW}⚠️  发现 $pipeline_count 个 Pipeline Service 进程${NC}"
    ps aux | grep "cicd-pipeline-service" | grep -v grep
else
    echo -e "${GREEN}✅ Pipeline Service 进程正常${NC}"
fi

# 检查 Job Executor Service
job_executor_count=$(ps aux | grep "cicd-job-executor-service" | grep -v grep | wc -l)
if [ $job_executor_count -gt 1 ]; then
    echo -e "${YELLOW}⚠️  发现 $job_executor_count 个 Job Executor Service 进程${NC}"
    ps aux | grep "cicd-job-executor-service" | grep -v grep
else
    echo -e "${GREEN}✅ Job Executor Service 进程正常${NC}"
fi

echo
echo -e "${BLUE}=== 端口管理建议 ===${NC}"
echo "1. 启动服务前先检查端口状态: ./check-ports.sh"
echo "2. 停止重复进程: pkill -f 'service-name'"
echo "3. 释放端口: kill -9 <PID>"
echo "4. 重启服务: 先停止，再启动"
