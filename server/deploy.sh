#!/usr/bin/env bash
set -euo pipefail

# API Tool Server 部署脚本
# 用法: bash deploy.sh [server_ip_or_domain]

SERVER_IP="${1:-}"

if [ "$(id -u)" -ne 0 ]; then
    echo "请使用 root 或 sudo 运行此脚本"
    exit 1
fi

echo "=== API Tool Server 部署 ==="

# 1. 安装 Docker
if ! command -v docker &>/dev/null; then
    echo "[1/5] 安装 Docker..."
    curl -fsSL https://get.docker.com | bash
    systemctl enable --now docker
else
    echo "[1/5] Docker 已安装"
fi

# 2. 创建项目目录
INSTALL_DIR="/opt/apitool-server"
echo "[2/5] 创建项目目录: $INSTALL_DIR"
mkdir -p "$INSTALL_DIR/data"

# 3. 复制文件（假设脚本在项目目录中执行）
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "[3/5] 从 $SCRIPT_DIR 复制文件..."
cp -r "$SCRIPT_DIR/app" "$INSTALL_DIR/"
cp "$SCRIPT_DIR/requirements.txt" "$INSTALL_DIR/"
cp "$SCRIPT_DIR/Dockerfile" "$INSTALL_DIR/"
cp "$SCRIPT_DIR/docker-compose.yml" "$INSTALL_DIR/"
cp "$SCRIPT_DIR/.env.example" "$INSTALL_DIR/.env" 2>/dev/null || true

# 4. 配置 .env
if [ ! -f "$INSTALL_DIR/.env" ]; then
    echo "[4/5] 生成 .env 配置..."
    SECRET=$(openssl rand -hex 32)
    cat > "$INSTALL_DIR/.env" <<EOF
SECRET_KEY=$SECRET
ADMIN_EMAIL=admin@example.com
EOF
    echo "  随机 SECRET_KEY 已生成"
fi

# 5. 安装 systemd 服务
echo "[5/5] 安装 systemd 服务..."
cp "$SCRIPT_DIR/apitool-server.service" /etc/systemd/system/apitool-server.service
systemctl daemon-reload
systemctl enable apitool-server

# 6. 创建快捷命令
cat > /usr/local/bin/apitool <<'EOF'
#!/usr/bin/env bash
cd /opt/apitool-server
case "${1:-}" in
    start)   docker compose up -d ;;
    stop)    docker compose down ;;
    restart) docker compose restart ;;
    status)  docker compose ps ;;
    logs)    docker compose logs -f ;;
    *)       echo "用法: apitool {start|stop|restart|status|logs}" ;;
esac
EOF
chmod +x /usr/local/bin/apitool

# 7. 启动服务
echo ""
echo "=== 部署完成 ==="
echo "启动服务: apitool start"
echo "查看状态: apitool status"
echo "查看日志: apitool logs"
echo ""
echo "WebUI: http://${SERVER_IP:-localhost}:8000/web/login"
echo "API:   http://${SERVER_IP:-localhost}:8000/docs"
echo "健康检查: http://${SERVER_IP:-localhost}:8000/health"
echo ""
echo "请在浏览器中打开 WebUI 注册管理员账号"
echo "（配置 ADMIN_EMAIL 的邮箱注册后自动成为管理员）"
