# Ops Console

面向研发 / 运维 / DBA 的统一运维门户（前后端分离）。

- **控制面自研**：服务目录、统一变更工单、策略、审计、告警、风险评分、值班
- **执行面集成**：Nacos / Bytebase / Argo CD / Notify（`mock|http` 可切换）
- **密钥**：Vault HTTP + 本地 `vault-secrets.json` 文件模拟
- **登录**：本地账号 + SSO/OIDC（可接企业 IdP，未配置时走 demo 回调）

设计文档见 [`docs/ops-console/README.md`](docs/ops-console/README.md)。

## 结构

```text
ops-server/                 Java 21 + Spring Boot 3.4（按限界上下文分包）
  auth/ adapter/ alert/ audit/ cmdb/ ticket/ policy/ oncall/
  vault/ observability/ overview/ common/ config/
ops-web/                    Vue3 + Vite + Element Plus
  api/                      按域拆分（auth/services/tickets/alerts/system）
  views/{overview,services,tickets,alerts,audits,system,auth}/
  composables/
docs/ops-console/
```

本地演示数据由 `ops.demo.enabled`（默认 true）控制；生产请设 `OPS_DEMO_ENABLED=false`。

## 快速启动

```bash
cd ops-server && mvn spring-boot:run   # :8088
cd ops-web && npm i && npm run dev     # :5173
```

演示账号：`sre` / `ops123`（admin / dev / dba / auditor）

## 能力清单（当前）

| 模块 | 状态 |
|------|------|
| 服务目录 + Binding | ✅ |
| 统一工单状态机 | ✅ |
| 配置发布/回滚/灰度 | ✅（mock/http） |
| 发现实例上下线工单 | ✅ |
| SQL 工单 | ✅（mock/http） |
| 发版滚动/金丝雀 + SLI 护栏 | ✅（mock/http） |
| 告警事件/静默/复盘/P1 升级扫描 | ✅ |
| 观测深链 | ✅ |
| 资源级 RBAC + 值班 | ✅ |
| 风险评分 | ✅ |
| SSO/OIDC | ✅（demo + 可接真实 IdP） |
| Vault 凭证 | ✅（file + http） |

## 生产联调开关

```bash
# 企业 SSO
export OPS_SSO_MODE=oidc
export OPS_SSO_AUTH_URI=https://idp.example/authorize
export OPS_SSO_TOKEN_URI=https://idp.example/token
export OPS_SSO_USERINFO_URI=https://idp.example/userinfo
export OPS_SSO_CLIENT_ID=...
export OPS_SSO_CLIENT_SECRET=...

# Vault
export OPS_VAULT_ENABLED=true
export OPS_VAULT_ADDR=https://vault.example
export OPS_VAULT_TOKEN=...

# 真实执行面
# application.yml: ops.adapters.nacos/bytebase/argocd.mode=http
# 并配置 OPS_NACOS_* / OPS_ARGO_* / OPS_BYTEBASE_* 或写入 Vault KV
```
