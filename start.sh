#!/bin/bash
# ============================================================================
# 金序 MES V1.0 一键启动脚本
# 用法：./start.sh [all|db|backend|frontend]
#   all      - 全部启动（Docker 方式，最省事）
#   db       - 仅启动 PostgreSQL + Redis
#   backend  - 启动后端（Docker 构建）
#   frontend - 启动前端（npm install + dev）
# ============================================================================
set -e

BASE_DIR="$(cd "$(dirname "$0")" && pwd)"
DOCKER_DIR="$BASE_DIR/docker"
BACKEND_DIR="$BASE_DIR/backend"
FRONTEND_DIR="$BASE_DIR/frontend"

MODE="${1:-all}"

echo "=============================================="
echo "  金序 MES V1.0 启动脚本  模式: $MODE"
echo "=============================================="

case $MODE in

  db)
    echo "📦 启动 PostgreSQL + Redis..."
    cd "$DOCKER_DIR"
    docker compose up -d db redis
    echo "⏳ 等待数据库初始化（10秒）..."
    sleep 10
    docker exec jinxu-mes-db psql -U postgres -d jinxumes -c "SELECT count(*) as tables FROM information_schema.tables WHERE table_schema='public';"
    echo "✅ 数据库就绪：http://localhost:5432 (jinxumes)"
    ;;

  backend)
    echo "🔨 构建并启动后端（容器内 Maven 构建，首次较慢约 3-5 分钟）..."
    cd "$DOCKER_DIR"
    docker compose up -d --build backend
    echo "⏳ 等待后端启动（30秒）..."
    sleep 30
    docker logs jinxu-mes-backend --tail 20
    echo "✅ 后端就绪：http://localhost:8080/api"
    echo "   接口文档：http://localhost:8080/api/doc.html"
    ;;

  frontend)
    echo "🎨 安装前端依赖并启动..."
    cd "$FRONTEND_DIR"
    if [ ! -d node_modules ]; then
      echo "📥 首次安装依赖（使用国内镜像加速）..."
      npm install --registry=https://registry.npmmirror.com
    fi
    npm run dev
    # 注意：dev 模式会占用当前终端，Ctrl+C 停止
    ;;

  all)
    echo "🚀 一键启动全部服务（Docker Compose）..."
    cd "$DOCKER_DIR"
    docker compose up -d --build
    echo "⏳ 等待所有服务启动（60秒）..."
    sleep 60
    echo ""
    echo "=============================================="
    echo "  金序 MES V1.0 启动完成！"
    echo "=============================================="
    echo "  后台管理: http://localhost"
    echo "  H5 工人端: http://localhost/h5"
    echo "  接口文档: http://localhost/doc.html"
    echo ""
    echo "  登录账号："
    echo "    租户: metal_demo"
    echo "    用户: admin"
    echo "    密码: 123456"
    echo "=============================================="
    ;;

  *)
    echo "❌ 未知模式: $MODE"
    echo "用法: $0 [all|db|backend|frontend]"
    exit 1
    ;;
esac
