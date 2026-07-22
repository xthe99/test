# Ops Console 生产级设计方案（优化版）

> **一句话定位**：统一运维门户，自研「变更治理与编排」，集成成熟执行面（Nacos / K8s / Argo CD / Prometheus / Bytebase），把配置、发现、发版、观测、告警、SQL 收敛到同一套权限、审计、环境与工单流。

本文是对初版方案的**可上生产优化**：收紧边界、统一变更模型、明确适配器契约、补齐生产准入与失败兜底，避免做成「伪 Nacos / 伪监控 / 巨石运维系统」。

---

## 0. 相对初版的关键优化点

| 优化项 | 初版问题 | 优化后 |
|--------|----------|--------|
| 产品边界 | 六大能力并列，易发散成巨石 | 以 **服务目录 + 统一变更工单** 为中枢；其余能力是「围绕服务的视图与动作」 |
| 工单 | 配置/发版/SQL 各自流程易分叉 | **一套变更状态机**，按 `changeType` 挂不同执行器 |
| 集成方式 | 「调 OpenAPI」过于笼统 | 统一 **Adapter 契约**（鉴权、超时、幂等、审计、只读/写分离） |
| 导航 | 工具型菜单（配置中心、发现中心…） | **服务优先**：先选服务/环境，再进配置/实例/发版/告警 |
| 生产安全 | 有原则、缺准入清单 | 增加 **生产准入门禁（Go-Live Checklist）** 与二次认证 |
| 分期 | 按周估算，范围偏宽 | 按 **可验收产出** 分期；P0 必须「能管住生产写操作」 |
| 自身运维 | 一笔带过 | Portal 自己必须有 SLO、审计完整性、依赖降级策略 |

---

## 1. 产品原则（不可妥协）

### 1.1 做什么

1. **统一门户**：一套登录、一套 RBAC、一套审计、一套环境模型。
2. **变更治理**：生产写操作（配置发布、发版、SQL、危险上下线、告警规则变更）必须走工单。
3. **编排自研、执行外置**：Portal 负责流程、护栏、回滚决策入口；真正改配置/发版/跑 SQL 的是 Nacos / Argo / Bytebase 等。
4. **服务中枢**：所有能力挂在「服务档案」上，禁止各模块各自维护一份服务名映射。

### 1.2 明确不做什么

| 不做 | 原因 |
|------|------|
| 重写 Nacos / Prometheus / K8s / Bytebase | 成本高、可靠性差、永跟不上上游 |
| 通用低代码 / 万能工作流平台 | 偏离运维主线，维护成本爆炸 |
| 第二套时序库 / 日志存储 | 只做深链、摘要、上下文串联 |
| 全自动无人值守生产变更（首期） | 人审 + 自动执行；自动回滚仅在护栏明确触发时 |
| 把业务后台（如 amp-merchant）塞进同一仓库 | 独立 `ops-*` 域，降低耦合与权限面 |

### 1.3 目标用户与「成功标准」

| 角色 | 核心诉求 | 成功标准（可验收） |
|------|----------|-------------------|
| 研发 | 查配置/实例、看观测、提 SQL/发版 | 5 分钟内从服务页跳到配置 Diff / Grafana / 提单 |
| 运维 | 审批、发布、回滚、值班 | 生产发版/配置/SQL 全链路有工单号与审计 |
| DBA | SQL 审核、执行、影响面 | 研发无生产写账号；执行只经 Bytebase |
| 管理员 | 租户/环境/RBAC/审计 | 任意写操作可追溯 ≥ 180 天 |

---

## 2. 总体架构

```mermaid
flowchart TB
  subgraph portal [Ops Portal - 统一入口]
    Web[ops-web Vue3]
    BFF[ops-server BFF/API]
    Auth[SSO + RBAC + Step-up Auth]
    Audit[Audit Append-only]
  end

  subgraph control [Control Plane - 自研差异化]
    CMDB[服务目录 Service Registry]
    Ticket[统一变更工单引擎]
    Policy[策略: 窗口/冻结/护栏]
    Oncall[值班与升级策略]
  end

  subgraph adapters [Integration Adapters]
    ANacos[NacosAdapter]
    AProm[PrometheusAdapter]
    AArgo[ArgoCDAdapter]
    AK8s[K8sAdapter]
    ASql[BytebaseAdapter]
    ANotify[NotifyAdapter]
    AObs[Grafana/SW/Loki DeepLink]
  end

  subgraph dataplane [Data Plane - 成熟组件]
    Nacos[Nacos]
    Prom[Prometheus + Alertmanager]
    Argo[Argo CD]
    K8s[Kubernetes]
    BB[Bytebase]
    Vault[Vault / KMS]
    IM[飞书/企微/邮件/短信]
  end

  Web --> BFF
  BFF --> Auth
  BFF --> Audit
  BFF --> CMDB
  BFF --> Ticket
  BFF --> Policy
  BFF --> Oncall
  Ticket --> ANacos & AArgo & ASql & ANotify
  CMDB --> ANacos & AK8s
  Oncall --> AProm & ANotify
  BFF --> AObs
  ANacos --> Nacos
  AProm --> Prom
  AArgo --> Argo
  AK8s --> K8s
  ASql --> BB
  ANotify --> IM
  BFF -.-> Vault
```

### 2.1 分层职责（写进团队共识）

| 层 | 拥有什么 | 不拥有什么 |
|----|----------|------------|
| **Portal** | UI、会话、菜单、深链拼装 | 业务执行真相 |
| **Control Plane** | 服务档案、工单状态机、策略、值班、审计索引 | 配置内容本体、指标原始点、SQL 执行引擎 |
| **Adapter** | 协议翻译、凭证注入、重试/幂等、错误归一化 | 业务规则（审批谁批由 Control 定） |
| **Data Plane** | 执行与存储真相源 | 公司级 RBAC / 工单语义 |

**核心原则**：Portal 可以缓存/快照以提升体验与容灾，但**写路径以 Data Plane 成功为准**；本地快照用于审计、回滚辅助、Nacos 故障时的只读恢复，不能成为第二真相源而不自知。

---

## 3. 领域模型（先把中枢建对）

### 3.1 聚合与关系

```mermaid
erDiagram
  Tenant ||--o{ Environment : has
  Environment ||--o{ Service : hosts
  Service ||--o{ ServiceBinding : binds
  Service ||--o{ ChangeTicket : changes
  Service ||--o{ AlertPolicyBinding : alerts
  ChangeTicket ||--o{ TicketApproval : approvals
  ChangeTicket ||--o{ TicketExecution : executions
  ChangeTicket ||--o{ AuditEvent : audits
  OncallSchedule ||--o{ OncallShift : shifts
```

### 3.2 关键实体（建议表级字段）

#### Service（服务档案）——唯一服务身份

| 字段 | 说明 |
|------|------|
| `serviceId` | 平台内部 UUID |
| `serviceKey` | 稳定键，建议 = `spring.application.name`，如 `amp-merchant` |
| `displayName` | 展示名 |
| `owners[]` / `oncallGroupId` | 负责人与值班组 |
| `repo` / `artifact` | 仓库与制品坐标 |
| `healthPath` | 如 `/actuator/health` |
| `labels` | `team=amp`, `tier=p0` 等 |
| `status` | `active` / `deprecated` |

#### ServiceBinding（环境绑定）——跨系统映射的唯一来源

同一 `serviceKey` 在不同环境的外部 ID 映射，**禁止各模块硬编码**：

| 绑定类型 | 示例值 |
|----------|--------|
| `NACOS_CONFIG` | `{ namespace, group, dataIds[] }` |
| `NACOS_NAMING` | `{ namespace, serviceName }` |
| `K8S_DEPLOYMENT` | `{ cluster, namespace, name }` |
| `ARGO_APP` | `{ appName, project }` |
| `PROM_JOB` / `GRAFANA_UID` | 指标任务与大盘 UID |
| `BYTEBASE_DB` | `{ project, instance, database }` |
| `ALERT_RULE_GROUP` | Alertmanager / PrometheusRule 引用 |

> **没有完整 Binding，不允许对该服务发起生产写操作。** 这是防配置漂移与误操作的硬门禁。

#### ChangeTicket（统一变更单）

| 字段 | 说明 |
|------|------|
| `ticketId` / `ticketNo` | 业务可读单号，如 `CFG-20260722-001` |
| `changeType` | `CONFIG` / `RELEASE` / `SQL` / `DISCOVERY_OP` / `ALERT_SILENCE` / `ALERT_RULE` |
| `serviceId` / `env` | 影响范围 |
| `riskLevel` | `L1~L4`（策略引擎计算 + 人工可上调） |
| `payload` | JSON：各类型的业务载荷 |
| `state` | 见状态机 |
| `windowId` / `freezeExempt` | 变更窗口与紧急豁免标记 |
| `rollbackPlan` | 必填（生产） |
| `createdBy` / `closedAt` | |

#### AuditEvent（追加写审计）

`actor, action, resourceType, resourceId, ticketId, before, after, requestId, ip, ua, result, createdAt`  
存储要求：追加写、不可改、保留 ≥ 180 天；关键操作可双写对象存储。

---

## 4. 统一变更工单引擎（Control Plane 核心）

### 4.1 状态机（所有变更类型共用）

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> PENDING_APPROVAL: submit
  DRAFT --> CANCELLED: withdraw
  PENDING_APPROVAL --> APPROVED: approve
  PENDING_APPROVAL --> REJECTED: reject
  PENDING_APPROVAL --> CANCELLED: withdraw
  REJECTED --> DRAFT: revise
  APPROVED --> QUEUED: schedule/window ok
  APPROVED --> CANCELLED: withdraw before exec
  QUEUED --> EXECUTING: executor claim
  EXECUTING --> SUCCEEDED: data plane ok
  EXECUTING --> FAILED: data plane fail
  EXECUTING --> PARTIAL: partial ok
  FAILED --> EXECUTING: retry(idempotent)
  FAILED --> ROLLING_BACK: rollback
  SUCCEEDED --> ROLLING_BACK: manual rollback
  ROLLING_BACK --> ROLLED_BACK: ok
  ROLLING_BACK --> FAILED: rollback fail
  SUCCEEDED --> CLOSED: close
  ROLLED_BACK --> CLOSED: close
  PARTIAL --> CLOSED: close with note
  CANCELLED --> [*]
  CLOSED --> [*]
```

### 4.2 按类型挂载执行器

| changeType | 审批策略（建议默认） | 执行器 | 成功判据 |
|------------|----------------------|--------|----------|
| `CONFIG` | prod：双人 + 窗口 | NacosAdapter.publish + 本地快照 | Nacos 版本号变更 + 快照落库 |
| `RELEASE` | prod：双人 + 窗口 + 变更说明 | ArgoCDAdapter.sync | sync Healthy + 护栏通过 |
| `SQL` | prod：DBA + owner；高危双人 | BytebaseAdapter | 任务成功 + 影响行数落审计 |
| `DISCOVERY_OP` | prod：运维角色 + 二次认证 | Nacos naming 写接口 | 实例状态符合预期 |
| `ALERT_SILENCE` | 值班/运维 | AM silence API | silenceId 回写 |
| `ALERT_RULE` | 运维负责人 | 规则仓库 PR / AM API | 规则生效探测 |

### 4.3 策略引擎（Policy）——把「口头规范」变成代码

生产默认启用：

1. **环境隔离**：`prod` 写操作不可复用 `test` 凭证；BFF 按 env 选 Adapter 配置。
2. **变更窗口**：非窗口拒绝进入 `QUEUED`（紧急变更走 `freezeExempt` + 更高审批）。
3. **冻结日历**：大促/故障期禁止常规发版与 DDL。
4. **互斥锁**：同一 `serviceId+env+changeType` 同时仅一张执行中工单（可配置例外）。
5. **二次认证（Step-up）**：prod 写操作要求近期 MFA / 再次 SSO。
6. **幂等键**：`ticketId + executionAttempt`；Adapter 必须支持或模拟幂等。

---

## 5. 六大能力（按「服务动作」重述）

### 5.1 服务目录（CMDB 轻量版）——强制中枢

**能力**

- 服务 CRUD、Binding 维护、依赖声明（同步/异步依赖，首期可手工）
- 服务首页：配置摘要、实例健康、最近发版、未关闭告警、待审工单
- 导入助手：从 Nacos naming / K8s Deployment 批量发现候选服务，人工确认入库

**生产要求**

- `serviceKey` 全局唯一；与 Nacos `spring.application.name` 对齐
- Binding 缺失时：只读可浏览，写操作拒绝
- 废弃服务：`deprecated` 后禁止新发版，配置只读

### 5.2 配置中心（Nacos 集成）

**Portal 负责**

- 按服务/环境浏览、多环境 Diff、发布/回滚入口（一律工单）
- 发布前后快照（本地）、审计、与发版单关联

**Nacos 负责**

- 配置存储、推送、自身历史版本

**灰度策略（务实）**

| 条件 | 做法 |
|------|------|
| Nacos 版本支持按 IP/百分比灰度 | Adapter 调用灰度发布 API |
| 不支持 | **标准路径**：配置工单通过 → 滚动发版带出；禁止「只改配置赌推送」无观测 |

生产禁止：绕过 Portal 直连 Nacos 控制台改 prod（用网络策略 + 独立只读账号管控；运维紧急通道需事后补单）。

### 5.3 服务发现

**默认权限**

- 研发：只读
- 运维：prod 上下线需工单 + 二次认证
- 与发版联动：发版中标记 `releasing`；结束后核对「预期副本 vs 注册实例」

**交叉校验（强烈建议）**

```
expected = K8s Deployment.spec.replicas (或 HPA 当前)
actual   = Nacos healthy instances
```

偏差超阈值 → 告警事件，并可阻断「发版结单」。

### 5.4 服务发版（GitOps 优先）

推荐：**Git 声明式 + Argo CD Sync + 观测护栏**。

```mermaid
sequenceDiagram
  participant Dev as 研发
  participant Portal as Ops Portal
  participant Ticket as 发版工单
  participant Policy as 策略引擎
  participant Argo as Argo CD
  participant K8s as Kubernetes
  participant Nacos as Nacos
  participant Obs as Prometheus

  Dev->>Portal: 提交发版(版本/说明/回滚计划)
  Portal->>Ticket: 创建 RELEASE 工单
  Ticket->>Policy: 窗口/冻结/互斥/权限校验
  Policy-->>Ticket: pass
  Note over Ticket: 审批通过
  Ticket->>Argo: sync(revision) idempotent
  Argo->>K8s: RollingUpdate
  K8s->>Nacos: 新实例注册
  loop 护栏窗口
    Obs-->>Portal: errorRate/P99/healthy
  end
  alt 护栏失败
    Portal->>Argo: rollback 上一 revision
    Portal->>Ticket: ROLLED_BACK
  else 稳定
    Portal->>Ticket: SUCCEEDED → CLOSED
  end
```

**首期策略**：滚动发布 + 手动金丝雀（流量切分可后置）。  
**一键回滚**：Argo 回上一成功 revision；可选连带配置快照回滚（分两个执行步骤，分别确认）。

**发布护栏（最低集）**

- 错误率 / 5xx 比率相对基线上升
- P99 延迟相对基线上升
- 就绪实例数 < 预期
- 健康检查失败率

### 5.5 服务监测（只做编排，不做第二套存储）

| 类型 | 执行面 | Portal 做什么 |
|------|--------|----------------|
| 指标 | Prometheus + Grafana | 服务大盘深链、SLI 摘要卡片 |
| 链路 | SkyWalking / Tempo | Trace 检索深链（带 service/env） |
| 日志 | Loki / ELK | 按 `service` / `traceId` 深链 |

**串联价值（这才是门户意义）**

- 发版单页：一键「发布前后 30 分钟」对比
- 告警事件：一键跳日志/链路并带过滤条件
- 服务页：四个入口固定位置，减少工具切换成本

### 5.6 告警平台

**Alertmanager = 通知执行面；Portal = 策略、值班、事件生命周期**

能力优先级：

1. 事件接入与生命周期：触发 → 认领 → 处理 → 复盘（关联工单/发版）
2. 路由：服务 owner / 值班表 → IM / 电话
3. 收敛：抑制、静默、聚合；P1 升级（如 15 分钟未认领）
4. 与发版联动：发布窗口内可自动创建**有范围的静默**（必须写明服务与结束时间，禁止全局永久静默）

规则管理：首期以「只读展示 + 深链到规则仓库/AM」为主；规则 CRUD 放到 P1，避免首期陷入 YAML 编辑器泥潭。

### 5.7 SQL 工单（Bytebase 集成）

**原则**：Portal 统一入口与审批语义；**执行与权限在 Bytebase**。

| 能力 | 实现归属 |
|------|----------|
| 提交 SQL、选库、环境 | Portal 工单 |
| 语法/危险语句/影响估算 | Bytebase（结果回写工单） |
| 审批（与公司 RBAC 对齐） | Portal 状态机；通过后调 Bytebase 放行/执行 |
| 在线/定时执行、日志 | Bytebase |
| 研发生产写账号 | **禁止**；仅平台服务账号 |

大表变更（gh-ost / pt-osc）放入后期，P0 以 DML/受控 DDL + 备份策略声明为主。

---

## 6. Adapter 契约（集成能不能上生产的分水岭）

每个 Adapter 必须实现统一接口语义：

```text
interface OpsAdapter {
  name(): string
  health(): HealthStatus          // 依赖探活，进总览
  withCredentials(env): this      // 按环境注入，禁止串环境

  // 写操作
  execute(cmd: AdapterCommand): AdapterResult
  // cmd 必须带：ticketId, idempotencyKey, timeout, dryRun?
}
```

**强制要求**

| 项 | 要求 |
|----|------|
| 凭证 | 仅从 Vault/KMS 读取；按 env 分 secret；永不进 Git / 日志 |
| 超时 | 显式超时 + 可取消；BFF 不无限等待 |
| 幂等 | 相同 `idempotencyKey` 重复调用不产生双份变更 |
| 错误 | 归一化为 `RETRYABLE` / `FATAL` / `CONFLICT` |
| 审计 | 调用前后写 AuditEvent（含外部 ID：nacos version / argo syncId / bytebase issueId） |
| 只读分离 | 只读可用低权限账号；写账号仅 Ticket Executor 持有 |
| 熔断 | Data Plane 故障时：读可降级缓存；写直接失败并提示，禁止「假装成功」 |

---

## 7. 横切能力（生产门禁）

```mermaid
flowchart LR
  Req[请求] --> SSO[企业 SSO]
  SSO --> StepUp{prod 写?}
  StepUp -->|yes| MFA[二次认证]
  StepUp -->|no| RBAC
  MFA --> RBAC[RBAC + 资源权限]
  RBAC --> Env[环境上下文]
  Env --> Policy[窗口/冻结/互斥]
  Policy --> Biz[业务模块]
  Biz --> Audit[审计追加写]
  Biz --> Ticket[工单状态机]
```

| 能力 | 生产要求 |
|------|----------|
| 多环境 | `dev/test/staging/prod` **物理隔离**（独立 Nacos/集群/DB 账号/密钥） |
| 权限 | RBAC + 资源级（服务/库/环境）；默认拒绝；prod 写最小权限 |
| 工单 | 统一状态机；可驳回/撤回；执行可重试且幂等 |
| 审计 | 不可篡改；≥ 180 天；支持按 ticket/service/actor 检索 |
| 密钥 | Vault/KMS；轮换流程；泄漏应急吊销 |
| 变更窗口 | prod 默认约束 CONFIG/RELEASE/SQL |
| HA | Portal 无状态多副本；会话外置；依赖组件各自 HA |
| 狗粮 | Portal 自身指标/日志/告警；Adapter health 进总览 |
| 备份 | 工单库、审计、配置快照定期备份与恢复演练 |

### 建议角色（可裁剪）

`ADMIN` / `SRE` / `DEVELOPER` / `DBA` / `ONCALL` / `AUDITOR(只读审计)`  
数据权限：按 `service.owners`、团队、环境绑定；`AUDITOR` 不可执行写。

---

## 8. 技术栈与仓库边界

| 层 | 建议 | 说明 |
|----|------|------|
| 前端 | `ops-web`：Vue3 + Element Plus | 可与业务前端技术栈对齐，**独立工程** |
| 后端 | `ops-server`：Java 21 + Spring Boot 3 | 包级按限界上下文：`cmdb` / `ticket` / `policy` / `adapter.*` / `audit` |
| 鉴权 | 公司 SSO + 内部会话（Sa-Token 或 Spring Authorization Server） | prod 写 Step-up |
| 集成 | Nacos OpenAPI、Prom API、Argo API、K8s Client、Bytebase API | 全走 Adapter |
| 通知 | 飞书/企微 Webhook + 可选电话网关 | 模板化，带 ticket 深链 |
| 部署 | 平台自身 GitOps；`ops` 独立 namespace | 与业务可同集群不同 ns |

**与 AMP 关系**：独立仓库/服务域 `ops-*`；通过服务目录纳管 `amp-gateway`、`amp-merchant` 等，不反向依赖业务包。

---

## 9. 信息架构（服务优先）

### 9.1 全局导航

1. **总览**：环境健康、今日变更、未关闭告警、失败/阻塞工单、依赖组件探活  
2. **服务目录**：列表 → **服务详情（工作台）**  
3. **变更中心**：全部工单（可按类型筛选：配置/发版/SQL/…）  
4. **告警中心**：事件、静默、值班表（规则深链）  
5. **可观测入口**：统一深链中心（也可只放在服务页）  
6. **系统管理**：用户角色、环境、Binding 模板、审计、通知渠道、变更窗口

### 9.2 服务详情页（核心屏幕）

同一页完成 80% 日常操作，避免「六个子系统六个首页」：

| Tab / 区块 | 内容 |
|------------|------|
| 概览 | 健康摘要、未关闭告警、进行中工单 |
| 配置 | 当前配置、Diff、提交配置变更 |
| 实例 | Nacos + K8s 交叉视图 |
| 发版 | 最近发布、提交发版、回滚 |
| 观测 | Grafana / Trace / Log 深链 |
| 告警 | 该服务事件与策略 |
| SQL | 关联库与工单入口 |
| 审计 | 该服务变更时间线 |

工具型二级页仍保留，供跨服务批量操作（如「今日所有待我审批」）。

---

## 10. 分阶段落地（按验收产出，不按日历估期）

### P0 — 生产可管（必须达到「写操作可控」）

**范围**

- 服务目录 + Binding
- SSO + RBAC + 审计
- Nacos 配置/发现：只读全开；**prod 配置发布走工单**
- 告警事件接入 + 认领/关闭 + 值班表（规则管理可深链）
- SQL 工单对接 Bytebase（prod 双人/DBA）
- Adapter health、变更窗口雏形

**验收标准（Go / No-Go）**

- [ ] 无 Binding 的服务无法发起 prod 写
- [ ] 任意 prod 配置/SQL 变更有 ticketNo + 审计 before/after
- [ ] 研发无生产 DB 写账号；SQL 只经平台
- [ ] Nacos/Bytebase 凭证仅在 Vault；日志无 secret
- [ ] Portal 多副本可滚动发布；会话不丢（或可接受重登）
- [ ] 审计检索与导出可用；保留策略生效
- [ ] Data Plane 故障时写失败可感知，不出现假成功

### P1 — 发版闭环

- 发版工单 ↔ Argo CD sync/rollback
- 发布护栏与一键回滚
- 配置变更与发版关联、实例数结单校验
- 告警升级、发布期定向静默
- 配置本地快照用于辅助回滚

**验收**：一次完整 prod 发版（申请→审批→发布→护栏→结单/回滚）可演示且全审计。

### P2 — 成熟度

- 金丝雀/流量切分、配置灰度
- 自动回滚策略可配置
- 变更风险评分、复盘报告
- 依赖拓扑自动发现、告警规则上层管理

---

## 11. 风险与对策（落地版）

| 风险 | 对策 |
|------|------|
| 做成巨石运维系统 | 编排自研、执行外置；新需求先问「能否 Adapter + 工单」 |
| 账号泄露 | 平台服务账号 + Vault；prod 写 Step-up；定期轮换 |
| 误发布 / 误 SQL | 强制工单、双人审、窗口、互斥锁、回滚计划必填 |
| 多环境漂移 | Binding 强约束；环境 Diff；禁止跨 env 复制时静默覆盖 |
| 告警风暴 | 聚合/抑制；发版定向静默；禁止无限期全局静默 |
| Adapter 假成功 | 以外部 ID 与探活复核为成功判据；失败可重试幂等 |
| 绕过平台 | 网络策略收紧控制台；紧急通道事后强制补单并审计标记 |
| 服务名不一致 | `serviceKey` 规范 + 入库校验 + 与 Nacos 对齐扫描 |

---

## 12. 生产准入清单（Go-Live Checklist）

上线第一个生产环境前，逐项打勾：

**安全与权限**

- [ ] SSO 对接完成；无本地永久高权限口令
- [ ] RBAC 默认拒绝；prod 写角色清单已评审
- [ ] Step-up 对 prod 写生效
- [ ] Vault 中按环境隔离密钥；轮换演练做过

**变更治理**

- [ ] CONFIG / SQL（及已启用的 RELEASE）均强制工单
- [ ] 变更窗口与冻结日历配置完成
- [ ] 回滚演练：配置回滚、（如启用）发版回滚、SQL 备份恢复声明

**可靠性**

- [ ] ops-server / ops-web 多副本 + HPA 或等价
- [ ] 依赖组件探活展示；关键依赖告警
- [ ] 审计与工单库备份 + 恢复演练
- [ ] 限流与超时：防止 Portal 被同步调用拖死

**可观测与运营**

- [ ] Portal 自身 RED/黄金指标与错误告警
- [ ] Oncall 值班表覆盖 P0 服务
- [ ] 跑通「故障时从告警 → 服务页 → 日志/链路 → 关联变更」路径

**组织**

- [ ] 紧急变更 SOP（freezeExempt）已书面化
- [ ] 禁止事项清单已对研发/运维宣贯（直连 prod Nacos/DB 等）

---

## 13. 建议的工程目录（落地时）

```text
ops-web/                 # Vue3 门户
ops-server/
  cmdb/                  # 服务目录
  ticket/                # 统一工单 + 状态机
  policy/                # 窗口/冻结/风险/互斥
  audit/
  oncall/
  adapter/
    nacos/
    prometheus/
    argocd/
    k8s/
    bytebase/
    notify/
  api/                   # BFF controllers
docs/ops-console/        # 本设计与后续 ADR
```

重大决策用 ADR 记录（例如「为何统一工单而不是多套流程引擎」「为何选 Argo 而非 Jenkins 主路径」）。

---

## 14. 总结

把平台做成生产级的关键，不是堆更多菜单，而是：

1. **服务目录 + Binding** 成为唯一映射中枢  
2. **统一变更工单** 管住所有生产写路径  
3. **Adapter 契约** 保证集成可运维、可审计、可失败  
4. **P0 验收以「写操作可控」为准**，而不是功能清单打满  

执行面继续用 Nacos / Prometheus / Argo / Bytebase；Portal 只做公司真正缺的那一层：**权限、流程、护栏、上下文串联**。
