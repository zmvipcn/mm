#!/usr/bin/env bash
set -euo pipefail

# 默认部署到独立目录，绝不覆盖线上 /www/wwwroot/888.zmvip.cn。
ROOT="${ROOT:-/www/wwwroot/mm.zmvip.cn/888.zmvip.cn}"
SERVICE="zmvip888-server"
NGINX_CONF="/www/server/panel/vhost/nginx/888.zmvip.cn.conf"
NEW_NGINX="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/nginx/888.zmvip.cn.new.conf"
UNIT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/systemd/zmvip888.service"

mkdir -p "$ROOT"/{web/dist,server/bin,server/private,uploads,downloads,logs}
mkdir -p /www/wwwlogs

if [ ! -f "$ROOT/server/.env" ]; then
  : "${DATABASE_URL:?请先设置 DATABASE_URL（PostgreSQL 连接串）}"
  PUBLIC_URL="${PUBLIC_URL:-https://888.zmvip.cn}"
  CORS_ORIGINS="${CORS_ORIGINS:-https://888.zmvip.cn}"
  cat > "$ROOT/server/.env" <<EOF
APP_ENV=production
APP_ADDR=127.0.0.1:18081
DATABASE_URL=${DATABASE_URL}
AUTO_MIGRATE=true
PUBLIC_URL=${PUBLIC_URL}
CORS_ORIGINS=${CORS_ORIGINS}
READ_TIMEOUT_SECONDS=15
WRITE_TIMEOUT_SECONDS=30
EOF
  chmod 600 "$ROOT/server/.env"
fi

if [ ! -x "$ROOT/server/bin/zmvip888-server" ]; then
  echo "缺少后端二进制：$ROOT/server/bin/zmvip888-server" >&2
  exit 1
fi
if [ ! -f "$ROOT/web/dist/index.html" ]; then
  echo "缺少前端构建产物：$ROOT/web/dist/index.html" >&2
  exit 1
fi

chown -R www:www "$ROOT"
chmod 600 "$ROOT/server/.env"

install -m 644 "$UNIT" "/etc/systemd/system/${SERVICE}.service"
systemctl daemon-reload
systemctl enable "$SERVICE" >/dev/null 2>&1 || true
systemctl restart "$SERVICE"
sleep 2

if ! systemctl is-active --quiet "$SERVICE"; then
  echo "服务启动失败：" >&2
  journalctl -u "$SERVICE" -n 80 --no-pager >&2
  exit 1
fi

echo "后端已启动：$(systemctl is-active "$SERVICE")"
curl -fsS http://127.0.0.1:18081/api/healthz >/dev/null && echo "健康检查：OK"

if [ "${CUTOVER:-0}" = "1" ]; then
  STAMP="$(date +%Y%m%d-%H%M%S)"
  if [ -f "$NGINX_CONF" ]; then
    cp -a "$NGINX_CONF" "${NGINX_CONF}.bak-${STAMP}"
    echo "已备份旧 Nginx 配置：${NGINX_CONF}.bak-${STAMP}"
  fi
  install -m 644 "$NEW_NGINX" "$NGINX_CONF"
  /www/server/nginx/sbin/nginx -t
  systemctl reload nginx
  echo "已切换 888.zmvip.cn 到新项目（CUTOVER=1）"
else
  echo "未切换线上 Nginx。配置模板：$NEW_NGINX"
  echo "确认旧站备份与验收后，执行：CUTOVER=1 bash deploy/install.sh"
fi
