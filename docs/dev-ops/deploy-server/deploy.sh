#!/usr/bin/env bash
# shiyi-copilot 一键部署（2C2G 云服务器）
#
# 用法（在服务器上执行，需 root）：
#   DASHSCOPE_API_KEY=sk-xxx bash deploy.sh
#
# 做的事：检查 docker → 加 swap → 生成 .env（随机口令）→ 构建并启动 → 健康检查
# 可重复执行：已存在的 .env / swap 不会覆盖。
set -euo pipefail
cd "$(dirname "$0")"

need() { command -v "$1" >/dev/null 2>&1 || { echo "[x] 缺少 $1，请先安装（参考 README 第 0 节）"; exit 1; }; }
need docker
docker compose version >/dev/null 2>&1 || { echo "[x] 需要 docker compose v2（docker compose，不是 docker-compose）"; exit 1; }

[ -f app/shyissh-server-app.jar ] || { echo "[x] 缺少 app/shyissh-server-app.jar：请在本地按 README 第 1 节构建后一起上传"; exit 1; }

# ---------- swap（2G 内存的机器几乎必需） ----------
if ! swapon --show | grep -q .; then
  echo "[*] 未检测到 swap，创建 2G ..."
  fallocate -l 2G /swapfile 2>/dev/null || dd if=/dev/zero of=/swapfile bs=1M count=2048
  chmod 600 /swapfile && mkswap /swapfile >/dev/null && swapon /swapfile
  grep -q '^/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

# ---------- .env ----------
if [ ! -f .env ]; then
  echo "[*] 生成 .env（随机口令）"
  cp .env.example .env
  sed -i "s|^MYSQL_ROOT_PASSWORD=.*|MYSQL_ROOT_PASSWORD=$(openssl rand -hex 16)|" .env
  sed -i "s|^REDIS_PASSWORD=.*|REDIS_PASSWORD=$(openssl rand -hex 16)|" .env
  sed -i "s|^APP_API_KEY=.*|APP_API_KEY=$(openssl rand -hex 24)|" .env
  sed -i "s|^APP_CRYPTO_KEY=.*|APP_CRYPTO_KEY=$(openssl rand -base64 32 | tr -d '\n')|" .env
fi

DS="${DASHSCOPE_API_KEY:-}"
if [ -n "$DS" ]; then
  sed -i "s|^DASHSCOPE_API_KEY=.*|DASHSCOPE_API_KEY=$DS|" .env
fi
if ! grep -qE '^DASHSCOPE_API_KEY=sk-' .env; then
  echo "[x] .env 里的 DASHSCOPE_API_KEY 还没填。重跑：DASHSCOPE_API_KEY=sk-xxx bash deploy.sh"
  exit 1
fi

# ---------- 拉镜像 + 启动 ----------
echo "[*] 构建并启动（首次拉镜像 5~10 分钟）..."
if ! docker compose up -d --build; then
  cat <<'EOF'

[x] 启动失败。若卡在 Pulling（i/o timeout、context deadline exceeded），是 Docker Hub 不通，配置国内镜像加速后重试：

  mkdir -p /etc/docker
  cat > /etc/docker/daemon.json <<'JSON'
{ "registry-mirrors": ["https://docker.m.daocloud.io", "https://docker.1panel.live", "https://dockerproxy.net"] }
JSON
  systemctl daemon-reload && systemctl restart docker
  docker compose up -d --build

其它情况看：docker compose logs --tail=80
EOF
  exit 1
fi

# ---------- 健康检查 ----------
echo "[*] 等待容器就绪 ..."
for i in $(seq 1 30); do
  code=$(curl -s -o /dev/null -w '%{http_code}' -m 3 http://127.0.0.1/ || true)
  [ "$code" = "200" ] && break
  sleep 5
done

echo
docker compose ps
echo
if [ "${code:-000}" = "200" ]; then
  ip=$(curl -s -m 3 https://api.ipify.org 2>/dev/null || echo '服务器IP')
  echo "[ok] 部署完成：http://$ip/   （nginx 已注入鉴权头，访客无需填 key）"
  echo "     接口自查：curl -s -o /dev/null -w '%{http_code}\\n' http://127.0.0.1/api/agent/check   # 200"
else
  echo "[!] 容器起来了但 HTTP 不是 200（当前 $code），看日志：docker compose logs --tail=100 app nginx"
fi