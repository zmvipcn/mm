#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$ROOT/server/.env"

mkdir -p "$ROOT/uploads" "$ROOT/downloads" "$ROOT/server/bin" "$ROOT/server/private" "$ROOT/logs"

if [ ! -f "$ENV_FILE" ]; then
  : "${DB_PASS:?请先设置 DB_PASS 环境变量（MySQL 密码）}"
  : "${ADMIN_PASSWORD:?请先设置 ADMIN_PASSWORD 环境变量（至少 8 位）}"
  if [ "${#ADMIN_PASSWORD}" -lt 8 ]; then
    echo "ADMIN_PASSWORD 至少 8 位" >&2
    exit 1
  fi
  JWT_SECRET="${JWT_SECRET:-$(openssl rand -hex 32)}"
  REDIS_PASSWORD="${REDIS_PASSWORD:-}"
  APP_HOST="${APP_HOST:-127.0.0.1}"
  APP_PORT="${APP_PORT:-18080}"
  cat > "$ENV_FILE" <<EOF
APP_ENV=production
APP_HOST=${APP_HOST}
APP_PORT=${APP_PORT}
MYSQL_DSN=mm_zmvip_cn:${DB_PASS}@tcp(127.0.0.1:3306)/mm_zmvip_cn?charset=utf8mb4&parseTime=true&loc=Local
REDIS_ADDR=127.0.0.1:6379
REDIS_PASSWORD=${REDIS_PASSWORD}
REDIS_DB=0
JWT_SECRET=${JWT_SECRET}
JWT_HOURS=168
UPLOAD_DIR=${ROOT}/uploads
DOWNLOAD_DIR=${ROOT}/downloads
PRIVATE_DIR=${ROOT}/server/private
PUBLIC_BASE_URL=https://mm.zmvip.cn
ADMIN_USERNAME=admin
ADMIN_PASSWORD=${ADMIN_PASSWORD}
CORS_ORIGINS=https://mm.zmvip.cn
EOF
  chmod 600 "$ENV_FILE"
fi

if [ ! -x "$ROOT/server/bin/mm-server" ]; then
  echo "缺少后端二进制：$ROOT/server/bin/mm-server" >&2
  exit 1
fi

mkdir -p /www/server/panel/vhost/nginx/well-known /www/server/panel/vhost/nginx/extension/mm.zmvip.cn /www/server/panel/vhost/rewrite
if [ ! -f /www/server/panel/vhost/nginx/well-known/mm.zmvip.cn.conf ]; then
  printf 'location ^~ /.well-known/acme-challenge/ {\n    default_type text/plain;\n    root /www/wwwroot/mm.zmvip.cn/well-known;\n}\n' > /www/server/panel/vhost/nginx/well-known/mm.zmvip.cn.conf
fi
if [ ! -f /www/server/panel/vhost/rewrite/mm.zmvip.cn.conf ]; then
  : > /www/server/panel/vhost/rewrite/mm.zmvip.cn.conf
fi

if [ ! -f /www/server/panel/vhost/cert/888.zmvip.cn/fullchain.pem ]; then
  echo "警告：未找到 888.zmvip.cn 的 *.zmvip.cn 通配符证书" >&2
fi

chattr -i "$ROOT/.user.ini" 2>/dev/null || true
rm -f "$ROOT/.user.ini" "$ROOT/.htaccess" "$ROOT/404.html" "$ROOT/index.html"
if [ ! -f "$ROOT/web/dist/index.html" ]; then
  echo "缺少前端构建产物：$ROOT/web/dist/index.html" >&2
  exit 1
fi
chown -R www:www "$ROOT"
chmod 700 "$ROOT/keys" || true

install -m 644 "$ROOT/deploy/systemd/mm-server.service" /etc/systemd/system/mm-server.service
systemctl daemon-reload
systemctl enable mm-server >/dev/null 2>&1 || true

install -m 644 "$ROOT/deploy/nginx/mm.zmvip.cn.conf" /www/server/panel/vhost/nginx/mm.zmvip.cn.conf
/www/server/nginx/sbin/nginx -t

systemctl restart mm-server
systemctl reload nginx

echo "部署完成：https://mm.zmvip.cn"
echo "后端日志：journalctl -u mm-server -f"