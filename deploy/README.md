# Ops Console 部署到内网机

目标：在 `http://192.168.0.99/` 通过 Nginx 提供前端，并反代 `/api` 到本机 `8088` 后端。

## 前置

在一台**能 SSH 登录目标机**的电脑上执行（与 `192.168.0.99` 同网段或已 VPN）。

需要：`git`、`node/npm`、`ssh`、`scp`、`sshpass`（脚本可尝试自动安装）。

## 一键部署

```bash
git clone <你的仓库地址>
cd test
git checkout cursor/code-structure-cleanup-55c8

OPS_SSH_HOST=192.168.0.99 \
OPS_SSH_USER=xthe \
OPS_SSH_PASS='你的密码' \
./deploy/deploy.sh
```

部署成功后访问：

- 门户：http://192.168.0.99/
- 演示账号：`sre` / `ops123`

## 目录与进程

| 路径/服务 | 说明 |
|-----------|------|
| `/opt/ops-console/web` | 前端静态资源 |
| `/opt/ops-console/ops-server.jar` | 后端 |
| `ops-server.service` | systemd 后端服务 |
| nginx site `ops-console` | 80 端口入口 |

## 说明

Cursor 云端 Agent 处于公网，通常无法直连 `192.168.x.x` 内网地址完成 SSH 部署；请在可访问该主机的环境执行本脚本。