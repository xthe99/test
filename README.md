# Ops Console

面向研发 / 运维 / DBA 的统一运维门户（前后端分离）。

- **控制面自研**：服务目录、统一变更工单、策略（窗口/冻结/互斥）、审计、告警事件
- **执行面集成（Adapter）**：Nacos / Bytebase / Prometheus / Notify（当前为可替换的 Mock，便于本地演示）

设计文档见 [`docs/ops-console/README.md`](docs/ops-console/README.md)。

## 结构

```text
ops-server/   Java 21 + Spring Boot 3.4（API / 控制面）
ops-web/      Vue3 + Vite + Element Plus（门户）
docs/ops-console/
```

## 快速启动

### 1. 后端

```bash
cd ops-server
mvn spring-boot:run
```

默认：`http://localhost:8088`

### 2. 前端

```bash
cd ops-web
npm install
npm run dev
```

默认：`http://localhost:5173`（已代理 `/api` → `8088`）

### 演示账号

| 用户 | 角色 | 密码 |
|------|------|------|
| admin | ADMIN | ops123 |
| sre | SRE, ONCALL | ops123 |
| dev | DEVELOPER | ops123 |
| dba | DBA | ops123 |

## 推荐体验路径

1. 使用 `sre` 登录 → 总览查看 Adapter 健康
2. 服务目录 → `amp-merchant` → 配置 Tab 修改内容 → **提交配置变更**
3. 变更中心：提交 → 审批 → 入队 → 执行（PROD 需先点顶栏「二次认证」）
4. SQL Tab 提交 SQL 工单，用 `dba`/`sre` 审批后执行
5. 告警中心认领/关闭；审计页检索操作记录

## 生产写操作门禁（已实现）

- PROD 变更缺少对应 Binding → 拒绝创建/入队
- PROD 回滚计划必填
- PROD 入队/执行需要 **Step-up**（30 分钟）
- 同服务同类型执行中互斥
- 配置发布前后本地快照；执行幂等键 `ticketId:attempt`

## 下一步（P1）

- Argo CD 真实发版执行器与发布护栏
- Alertmanager 规则管理 / 值班升级
- Vault 凭证与真实 Nacos/Bytebase HTTP Adapter
