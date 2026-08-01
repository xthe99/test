# 在 Windows 本机执行（需能 SSH 到 192.168.0.99）：
#   cd D:\dev\test
#   .\deploy\docker-remote.ps1
# 会提示输入 SSH 密码，上传代码并用 Docker Compose 部署。
param(
  [string]$HostName = "192.168.0.99",
  [int]$Port = 22,
  [string]$User = "xthe",
  [string]$RemoteDir = "/home/xthe/ops-console"
)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Set-Location $Root

Write-Host "==> 检查 OpenSSH 客户端"
if (-not (Get-Command ssh -ErrorAction SilentlyContinue)) {
  throw "未找到 ssh。请在「可选功能」中安装 OpenSSH 客户端。"
}
if (-not (Get-Command scp -ErrorAction SilentlyContinue)) {
  throw "未找到 scp。"
}

$sshTarget = "${User}@${HostName}"
$sshOpts = @("-p", "$Port", "-o", "StrictHostKeyChecking=accept-new")

Write-Host "==> 测试 SSH: $sshTarget:$Port （请输入密码）"
& ssh @sshOpts $sshTarget "echo CONNECTED; uname -a; id"

Write-Host "==> 创建远端目录 $RemoteDir"
& ssh @sshOpts $sshTarget "mkdir -p '$RemoteDir'"

Write-Host "==> 上传代码（docker-compose / ops-server / ops-web / deploy）"
# 用 scp -r 上传关键目录；Windows OpenSSH 支持
& scp @("-P", "$Port", "-o", "StrictHostKeyChecking=accept-new") `
  "$Root\docker-compose.yml" "${sshTarget}:${RemoteDir}/"
& scp @("-P", "$Port", "-o", "StrictHostKeyChecking=accept-new", "-r") `
  "$Root\ops-server" "$Root\ops-web" "$Root\deploy" "${sshTarget}:${RemoteDir}/"

Write-Host "==> 远端安装 Docker（如需要）并启动 compose"
$remote = @"
set -e
cd '$RemoteDir'
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker `$USER || true
fi
sudo systemctl enable --now docker || true
if ! docker compose version >/dev/null 2>&1; then
  sudo apt-get update -y || true
  sudo apt-get install -y docker-compose-plugin || true
fi
sudo systemctl stop nginx 2>/dev/null || true
sudo docker compose down --remove-orphans || true
sudo docker compose up -d --build
sleep 5
sudo docker compose ps
curl -fsSI http://127.0.0.1/ | head -8 || true
echo DOCKER_DEPLOY_OK
"@

& ssh @sshOpts $sshTarget $remote

Write-Host ""
Write-Host "部署完成：http://${HostName}/"
Write-Host "演示账号：sre / ops123"
