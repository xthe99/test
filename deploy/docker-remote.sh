#!/usr/bin/env bash
# 在「能 SSH 到真实内网机」的电脑上执行：
#   OPS_SSH_PASS='***' ./deploy/docker-remote.sh
# 脚本会登录目标机，git clone/pull 后 docker compose up。
set -euo pipefail

HOST="${OPS_SSH_HOST:-192.168.0.99}"
USER="${OPS_SSH_USER:-xthe}"
PASS="${OPS_SSH_PASS:-}"
REPO_URL="${OPS_REPO_URL:-https://github.com/xthe99/test.git}"
BRANCH="${OPS_BRANCH:-cursor/code-structure-cleanup-55c8}"
APP_DIR="${OPS_APP_DIR:-/home/${USER}/ops-console}"

if [[ -z "$PASS" ]]; then
  echo "请设置 OPS_SSH_PASS" >&2
  exit 1
fi

command -v sshpass >/dev/null || { echo "需要 sshpass" >&2; exit 1; }

SSH=(sshpass -p "$PASS" ssh -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null -o ConnectTimeout=15 -p 22)

echo "==> SSH ${USER}@${HOST}"
"${SSH[@]}" "${USER}@${HOST}" "echo ok; uname -a"

echo "==> 远端拉取并 Docker 部署"
"${SSH[@]}" "${USER}@${HOST}" "PASS=$(printf '%q' "$PASS") REPO_URL=$(printf '%q' "$REPO_URL") BRANCH=$(printf '%q' "$BRANCH") APP_DIR=$(printf '%q' "$APP_DIR") bash -s" <<'EOF'
set -euo pipefail
sudo_run() {
  if sudo -n true 2>/dev/null; then sudo "$@"; else printf '%s\n' "$PASS" | sudo -S -p '' "$@"; fi
}

# Docker
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sudo_run sh
  sudo_run usermod -aG docker "$(whoami)" || true
fi
sudo_run systemctl enable --now docker || true

# compose plugin
if ! docker compose version >/dev/null 2>&1; then
  sudo_run apt-get update -y || true
  sudo_run apt-get install -y docker-compose-plugin || true
fi

# git
command -v git >/dev/null 2>&1 || sudo_run apt-get install -y git

if [[ -d "$APP_DIR/.git" ]]; then
  cd "$APP_DIR"
  git fetch --all
  git checkout "$BRANCH"
  git pull --ff-only origin "$BRANCH" || git reset --hard "origin/$BRANCH"
else
  rm -rf "$APP_DIR"
  git clone --branch "$BRANCH" "$REPO_URL" "$APP_DIR"
  cd "$APP_DIR"
fi

# 80 端口可能被占用，先停系统 nginx
sudo_run systemctl stop nginx 2>/dev/null || true

cd "$APP_DIR"
sudo_run docker compose down --remove-orphans || true
sudo_run docker compose up -d --build

sleep 5
sudo_run docker compose ps
curl -fsSI http://127.0.0.1/ | head -8 || true
curl -fsS http://127.0.0.1/api/auth/sso/status || curl -fsS http://127.0.0.1:8088/actuator/health || true
echo "DOCKER_DEPLOY_OK http://$(hostname -I | awk '{print $1}')/"
EOF

echo "完成：http://${HOST}/"
