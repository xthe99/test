#!/usr/bin/env bash
# 从「能访问目标机」的电脑执行本脚本，将 Ops Console 部署到 http://HOST/
# 用法：
#   OPS_SSH_HOST=192.168.0.99 OPS_SSH_USER=xthe OPS_SSH_PASS='***' ./deploy/deploy.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
HOST="${OPS_SSH_HOST:-192.168.0.99}"
USER="${OPS_SSH_USER:-xthe}"
PASS="${OPS_SSH_PASS:-}"
REMOTE_DIR="${OPS_REMOTE_DIR:-/opt/ops-console}"
PORTAL_URL="${OPS_PORTAL_URL:-http://${HOST}}"

if [[ -z "$PASS" ]]; then
  echo "请设置 OPS_SSH_PASS 环境变量（不要把密码写进仓库）" >&2
  exit 1
fi

need() { command -v "$1" >/dev/null 2>&1 || { echo "缺少命令: $1" >&2; exit 1; }; }
need ssh
need scp

if ! command -v sshpass >/dev/null 2>&1; then
  echo "正在安装 sshpass..."
  if command -v apt-get >/dev/null 2>&1; then
    sudo apt-get update -y && sudo DEBIAN_FRONTEND=noninteractive apt-get install -y sshpass
  elif command -v brew >/dev/null 2>&1; then
    brew install sshpass || brew install hudochenkov/sshpass/sshpass
  else
    echo "请先安装 sshpass" >&2
    exit 1
  fi
fi

SSH=(sshpass -p "$PASS" ssh -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null -o ConnectTimeout=15)
SCP=(sshpass -p "$PASS" scp -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null -o ConnectTimeout=15)

echo "==> 探测 ${USER}@${HOST}"
"${SSH[@]}" "${USER}@${HOST}" 'echo connected; uname -a; id'

echo "==> 构建前端"
(cd "$ROOT/ops-web" && npm install --silent && npm run build)

echo "==> 构建后端"
(cd "$ROOT/ops-server" && ./mvnw -q -DskipTests package)
JAR="$(ls "$ROOT"/ops-server/target/ops-server-*.jar | head -1)"

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT
mkdir -p "$STAGE/web" "$STAGE/deploy"
cp -a "$ROOT/ops-web/dist/." "$STAGE/web/"
cp "$JAR" "$STAGE/ops-server.jar"
cp "$ROOT/deploy/nginx-ops.conf" "$STAGE/deploy/"
cp "$ROOT/deploy/ops-server.service" "$STAGE/deploy/"
cp "$ROOT/ops-server/vault-secrets.json" "$STAGE/" 2>/dev/null || true

echo "==> 上传到 ${HOST}:${REMOTE_DIR}"
"${SSH[@]}" "${USER}@${HOST}" "sudo mkdir -p '${REMOTE_DIR}/web' '${REMOTE_DIR}/data' && sudo chown -R '${USER}:${USER}' '${REMOTE_DIR}'"
"${SCP[@]}" -r "$STAGE/web" "$STAGE/ops-server.jar" "$STAGE/deploy" "${USER}@${HOST}:${REMOTE_DIR}/"
if [[ -f "$STAGE/vault-secrets.json" ]]; then
  "${SCP[@]}" "$STAGE/vault-secrets.json" "${USER}@${HOST}:${REMOTE_DIR}/"
fi

echo "==> 远端安装 Java / Nginx / systemd"
# 远端 sudo 使用同一登录密码（若已免密 sudo 也可）
"${SSH[@]}" "${USER}@${HOST}" "PASS=$(printf '%q' "$PASS") REMOTE_DIR=$(printf '%q' "$REMOTE_DIR") PORTAL_URL=$(printf '%q' "$PORTAL_URL") USER_NAME=$(printf '%q' "$USER") bash -s" <<'EOF'
set -euo pipefail
sudo_run() {
  if sudo -n true 2>/dev/null; then
    sudo "$@"
  else
    printf '%s\n' "$PASS" | sudo -S -p '' "$@"
  fi
}

if command -v apt-get >/dev/null 2>&1; then
  sudo_run apt-get update -y
  sudo_run env DEBIAN_FRONTEND=noninteractive apt-get install -y openjdk-21-jre-headless nginx || \
  sudo_run env DEBIAN_FRONTEND=noninteractive apt-get install -y openjdk-17-jre-headless nginx
elif command -v yum >/dev/null 2>&1; then
  sudo_run yum install -y java-21-openjdk nginx || sudo_run yum install -y java-17-openjdk nginx
fi

JAVA_BIN=$(command -v java)
echo "java=$JAVA_BIN"; java -version

sudo_run tee /etc/systemd/system/ops-server.service >/dev/null <<UNIT
[Unit]
Description=Ops Console Server
After=network.target

[Service]
Type=simple
User=${USER_NAME}
WorkingDirectory=${REMOTE_DIR}
Environment=OPS_DEMO_ENABLED=true
Environment=OPS_SSO_MODE=local
Environment=OPS_PORTAL_BASE_URL=${PORTAL_URL}
ExecStart=${JAVA_BIN} -Xms256m -Xmx512m -jar ${REMOTE_DIR}/ops-server.jar
Restart=on-failure
RestartSec=5
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
UNIT

if [[ -d /etc/nginx/sites-available ]]; then
  sudo_run cp "${REMOTE_DIR}/deploy/nginx-ops.conf" /etc/nginx/sites-available/ops-console.conf
  sudo_run ln -sfn /etc/nginx/sites-available/ops-console.conf /etc/nginx/sites-enabled/ops-console.conf
  sudo_run rm -f /etc/nginx/sites-enabled/default
elif [[ -d /etc/nginx/conf.d ]]; then
  sudo_run cp "${REMOTE_DIR}/deploy/nginx-ops.conf" /etc/nginx/conf.d/ops-console.conf
fi

sudo_run nginx -t
sudo_run systemctl daemon-reload
sudo_run systemctl enable ops-server nginx
sudo_run systemctl restart ops-server
sudo_run systemctl restart nginx

sleep 2
curl -fsS http://127.0.0.1:8088/actuator/health || true
curl -fsSI http://127.0.0.1/ | head -5 || true
echo "DEPLOY_OK ${PORTAL_URL}"
EOF

echo
echo "部署完成：${PORTAL_URL}"
echo "演示账号：sre / ops123"
