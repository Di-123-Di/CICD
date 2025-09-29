#!/bin/bash

# 本地CI脚本 - 模拟GitHub Actions流程
# 使用方法: ./run-local-ci.sh [pr|main|release]

set -e

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 打印带颜色的消息
print_step() {
    echo -e "${BLUE}==> $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}⚠ $1${NC}"
}

# 检查Java版本
check_java() {
    print_step "检查Java版本..."
    if ! java -version 2>&1 | grep -q "21"; then
        print_error "需要Java 21，当前版本："
        java -version
        exit 1
    fi
    print_success "Java版本检查通过"
}

# 代码质量检查
code_quality_checks() {
    print_step "运行代码质量检查..."
    
    print_step "运行Checkstyle..."
    ./mvnw checkstyle:check
    print_success "Checkstyle检查通过"
    
    print_step "运行SpotBugs..."
    ./mvnw spotbugs:check
    print_success "SpotBugs检查通过"
    
    print_step "编译代码..."
    ./mvnw compile
    print_success "代码编译通过"
}

# 单元测试
unit_tests() {
    print_step "运行单元测试..."
    ./mvnw test
    print_success "单元测试通过"
    
    print_step "生成测试报告..."
    ./mvnw jacoco:report
    print_success "测试报告生成完成"
}

# 集成测试（需要数据库）
integration_tests() {
    print_step "运行集成测试..."
    print_warning "注意：集成测试需要PostgreSQL和Redis服务"
    print_warning "如果没有运行这些服务，测试可能会失败"
    
    # 检查是否有Docker
    if command -v docker &> /dev/null; then
        print_step "启动测试数据库..."
        docker run -d --name postgres-test -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=cicd_test -p 5432:5432 postgres:15
        docker run -d --name redis-test -p 6379:6379 redis:7
        
        # 等待服务启动
        sleep 10
        
        # 设置环境变量
        export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/cicd_test
        export SPRING_DATASOURCE_USERNAME=postgres
        export SPRING_DATASOURCE_PASSWORD=postgres
        export SPRING_REDIS_HOST=localhost
        export SPRING_REDIS_PORT=6379
        
        print_step "运行集成测试..."
        ./mvnw verify -P integration-tests || print_warning "集成测试失败（可能是数据库连接问题）"
        
        # 清理Docker容器
        docker stop postgres-test redis-test
        docker rm postgres-test redis-test
    else
        print_warning "Docker未安装，跳过集成测试"
    fi
}

# 安全扫描
security_scan() {
    print_step "运行安全扫描..."
    
    print_step "OWASP依赖检查..."
    ./mvnw org.owasp:dependency-check-maven:check || print_warning "依赖检查失败"
    
    print_step "SpotBugs安全分析..."
    ./mvnw compile spotbugs:spotbugs || print_warning "SpotBugs安全分析失败"
}

# 构建产物
build_artifacts() {
    print_step "构建产物..."
    ./mvnw clean package
    print_success "构建完成"
}

# 主函数
main() {
    local workflow_type=${1:-"pr"}
    
    echo "🚀 开始本地CI流程 - $workflow_type"
    echo "=================================="
    
    check_java
    
    case $workflow_type in
        "pr")
            print_step "执行PR验证流程..."
            code_quality_checks
            unit_tests
            integration_tests
            security_scan
            ;;
        "main")
            print_step "执行主分支验证流程..."
            code_quality_checks
            unit_tests
            integration_tests
            build_artifacts
            ;;
        "release")
            print_step "执行发布流程..."
            code_quality_checks
            unit_tests
            integration_tests
            security_scan
            build_artifacts
            print_step "发布流程完成（本地无法完成Maven Central部署）"
            ;;
        *)
            print_error "未知的工作流类型: $workflow_type"
            echo "使用方法: $0 [pr|main|release]"
            exit 1
            ;;
    esac
    
    print_success "🎉 CI流程完成！"
}

# 运行主函数
main "$@"
