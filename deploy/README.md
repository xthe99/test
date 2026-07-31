# Ops Console 部署到内网机

目标：`http://192.168.0.99/`（推荐 Docker Compose）。

> Cursor 云端 Agent **无法**登录你的内网 `192.168.0.99`（云侧该网段会路由到 AWS 内网主机，SSH 握手后被重置）。请在能直连该机器的电脑上执行。

## 方式 A：Docker（推荐）

### 已在目标机上时

```bash
ssh xthe@192.168.0.99
git clone -b cursor/code-structure-cleanup-55c8 https://github.com/xthe99/test.git ~/ops-console
cd ~/ops-console
# 若未装 Docker：curl -fsSL https://get.docker.com | sudo sh
sudo docker compose up -d --build
```

### 从同网段电脑远程一键部署

```bash
git clone -b cursor/code-structure-cleanup-55c8 https://github.com/xthe99/test.git
cd test
OPS_SSH_HOST=192.168.0.99 OPS_SSH_USER=xthe OPS_SSH_PASS='你的密码' \
  ./deploy/docker-remote.sh
```

访问：http://192.168.0.99/  
演示账号：`sre` / `ops123`

| 容器 | 说明 |
|------|------|
| `ops-web` | Nginx:80，静态前端 + `/api` 反代 |
| `ops-server` | Spring Boot:8088，数据卷 `ops-data` |

## 方式 B：裸机 Nginx + systemd

```bash
OPS_SSH_HOST=192.168.0.99 OPS_SSH_USER=xthe OPS_SSH_PASS='你的密码' \
  ./deploy/deploy.sh
```