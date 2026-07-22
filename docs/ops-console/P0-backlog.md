# Ops Console P0  backlog（可执行拆分）

对应主设计：[README.md](./README.md) 第 10 章 P0。目标：**生产写操作可控**，而不是功能堆满。

## Epic A — 服务中枢

| ID | 故事 | 验收 |
|----|------|------|
| A1 | 服务档案 CRUD + `serviceKey` 唯一约束 | 创建/查询/废弃服务 |
| A2 | ServiceBinding 维护（Nacos/K8s/Grafana/Bytebase） | 缺 Binding 时 prod 写拒绝 |
| A3 | 服务详情工作台骨架（概览 Tab） | 展示健康占位 + 待办工单 |
| A4 | 从 Nacos naming 导入候选服务 | 人工确认后入库 |

## Epic B — 统一身份与审计

| ID | 故事 | 验收 |
|----|------|------|
| B1 | SSO 登录 / 登出 / 会话 | 无 SSO 不可用业务 API |
| B2 | RBAC：角色 + 服务/环境资源权限 | 默认拒绝；矩阵可测 |
| B3 | prod 写 Step-up | 过期需二次认证 |
| B4 | AuditEvent 追加写与检索 | 按 actor/service/ticket 查询；不可改 |

## Epic C — 统一工单引擎

| ID | 故事 | 验收 |
|----|------|------|
| C1 | 通用状态机 + 审批/驳回/撤回 | 状态流转单测覆盖 |
| C2 | 变更窗口 / 冻结日历 | 窗外 prod 不可 QUEUED |
| C3 | 同服务互斥锁 | 并行执行被拒绝并提示 |
| C4 | 执行器框架 + 幂等键 | 重试不双写 |

## Epic D — Nacos 配置 / 发现

| ID | 故事 | 验收 |
|----|------|------|
| D1 | 配置只读浏览（按服务 Binding） | Diff 两环境 |
| D2 | 配置发布工单 → Nacos publish | 成功回写 version；本地快照 |
| D3 | 配置回滚工单 | 回滚到快照/指定 version |
| D4 | 实例列表只读 + 健康字段 | 与 expected replicas 对比（可先手工填 expected） |
| D5 | 发现写操作（上下线）工单化 | 仅 SRE；有审计 |

## Epic E — 告警事件

| ID | 故事 | 验收 |
|----|------|------|
| E1 | Alertmanager Webhook 接入 | 事件落库并关联 service（按 label） |
| E2 | 认领 / 关闭 / 备注 | 生命周期完整 |
| E3 | 值班表 + IM 通知 | 通知带 Portal 深链 |
| E4 | 规则只读深链 | 不在 P0 做规则编辑器 |

## Epic F — SQL 工单（Bytebase）

| ID | 故事 | 验收 |
|----|------|------|
| F1 | 提交 SQL 工单（选服务/库/环境） | payload 完整 |
| F2 | 同步 Bytebase 风险检测结果 | 展示在审批页 |
| F3 | 审批通过后触发执行 | 结果/日志回写；失败可重试 |
| F4 | 禁止研发直连：流程与账号核查 | 检查清单签字 |

## Epic G — 平台自身

| ID | 故事 | 验收 |
|----|------|------|
| G1 | Adapter health 进总览 | Nacos/AM/Bytebase 探活 |
| G2 | Portal 指标与错误日志 | 基础告警 |
| G3 | Vault 凭证加载按 env | 串环境调用失败 |
| G4 | Go-Live Checklist 评审会 | 文档第 12 章逐项勾选 |

## 明确推迟到 P1+

- Argo CD 发版闭环与自动护栏回滚
- 告警规则 CRUD、金丝雀、配置灰度
- gh-ost / pt-osc
- 依赖拓扑自动发现
- 变更风险评分与复盘报告自动生成
