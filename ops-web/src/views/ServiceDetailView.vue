<template>
  <div class="page" v-if="service">
    <div class="head">
      <div>
        <h1 class="page-title">{{ service.displayName }}</h1>
        <p class="page-sub mono">{{ service.serviceKey }} · owners={{ service.owners }} · {{ service.status }}</p>
      </div>
      <el-select v-model="env" style="width:140px" @change="reloadTabs">
        <el-option label="DEV" value="DEV" />
        <el-option label="TEST" value="TEST" />
        <el-option label="STAGING" value="STAGING" />
        <el-option label="PROD" value="PROD" />
      </el-select>
    </div>

    <el-tabs v-model="tab">
      <el-tab-pane label="概览" name="overview">
        <div class="stat-grid">
          <div class="stat-card"><div class="label">健康实例</div><div class="value">{{ instances.healthyCount ?? '-' }}</div></div>
          <div class="stat-card"><div class="label">预期副本</div><div class="value">{{ instances.expectedReplicas ?? '-' }}</div></div>
          <div class="stat-card"><div class="label">错误率%</div><div class="value">{{ obs.sli?.errorRate ?? '-' }}</div></div>
          <div class="stat-card"><div class="label">P99 ms</div><div class="value">{{ obs.sli?.p99Ms ?? '-' }}</div></div>
        </div>
        <div class="panel">
          <h3>进行中 / 最近工单</h3>
          <el-table :data="tickets.slice(0, 8)" size="small">
            <el-table-column prop="ticketNo" label="单号" width="170" />
            <el-table-column prop="changeType" label="类型" width="120" />
            <el-table-column prop="env" label="环境" width="90" />
            <el-table-column prop="state" label="状态" />
            <el-table-column prop="title" label="标题" />
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="配置" name="config">
        <div class="toolbar">
          <el-button @click="loadConfig">刷新</el-button>
          <el-button @click="loadDiff">DEV vs PROD Diff</el-button>
          <el-button @click="loadSnapshots">历史快照</el-button>
          <el-input-number v-model="grayPercent" :min="1" :max="100" style="width:140px" />
          <span class="muted">灰度%</span>
          <el-button type="primary" @click="openConfigTicket">提交配置变更</el-button>
        </div>
        <div class="panel">
          <div class="muted" style="margin-bottom:8px">version={{ config.version }} · {{ config.dataId }}</div>
          <el-input v-model="config.content" type="textarea" :rows="14" class="mono" />
        </div>
        <div class="panel" style="margin-top:12px" v-if="snapshots.length">
          <h3>配置快照（回滚）</h3>
          <el-table :data="snapshots" size="small">
            <el-table-column prop="version" label="版本" width="90" />
            <el-table-column prop="createdAt" label="时间" width="190" />
            <el-table-column prop="ticketId" label="工单" />
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <el-button size="small" @click="rollbackConfig(row)">回滚</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="实例" name="instances">
        <el-alert v-if="instances.mismatch" type="warning" show-icon :closable="false"
          title="预期副本与健康实例数不一致" style="margin-bottom:12px" />
        <div class="panel">
          <el-table :data="instances.instances || []">
            <el-table-column prop="ip" label="IP" />
            <el-table-column prop="port" label="端口" width="90" />
            <el-table-column label="健康" width="100">
              <template #default="{ row }">
                <el-tag :type="row.healthy ? 'success' : 'danger'" size="small">{{ row.healthy ? 'UP' : 'DOWN' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button size="small" @click="discoveryOp(row, false)">下线工单</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="发版" name="release">
        <div class="panel">
          <el-form label-width="110px" style="max-width:560px">
            <el-form-item label="策略">
              <el-radio-group v-model="releaseForm.strategy">
                <el-radio value="ROLLING">滚动</el-radio>
                <el-radio value="CANARY">金丝雀</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="金丝雀%" v-if="releaseForm.strategy==='CANARY'">
              <el-input-number v-model="releaseForm.canaryPercent" :min="5" :max="50" />
            </el-form-item>
            <el-form-item label="目标 revision">
              <el-input v-model="releaseForm.revision" placeholder="git sha / tag" />
            </el-form-item>
            <el-form-item label="上一版本">
              <el-input v-model="releaseForm.previousRevision" placeholder="用于护栏失败回滚" />
            </el-form-item>
            <el-form-item label="回滚计划">
              <el-input v-model="releaseForm.rollbackPlan" />
            </el-form-item>
            <el-button type="primary" @click="createReleaseTicket">提交发版工单</el-button>
          </el-form>
        </div>
        <div class="panel" style="margin-top:12px">
          <h3>发版相关工单</h3>
          <el-table :data="tickets.filter(t => t.changeType==='RELEASE')" size="small">
            <el-table-column prop="ticketNo" label="单号" width="170" />
            <el-table-column prop="env" label="环境" width="90" />
            <el-table-column prop="state" label="状态" />
            <el-table-column prop="externalRef" label="外部ID" />
            <el-table-column prop="title" label="标题" />
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="观测" name="obs">
        <div class="panel">
          <p class="muted">Portal 不做第二套时序库，提供深链与 SLI 摘要。</p>
          <div class="link-row">
            <a :href="obs.grafana" target="_blank" rel="noreferrer"><el-button type="primary">Grafana</el-button></a>
            <a :href="obs.trace" target="_blank" rel="noreferrer"><el-button>Trace</el-button></a>
            <a :href="obs.logs" target="_blank" rel="noreferrer"><el-button>Logs</el-button></a>
          </div>
          <pre class="pre" style="margin-top:12px">{{ JSON.stringify(obs.sli || {}, null, 2) }}</pre>
        </div>
      </el-tab-pane>

      <el-tab-pane label="SQL" name="sql">
        <div class="panel">
          <el-input v-model="sqlText" type="textarea" :rows="8" placeholder="输入 SQL，将创建 SQL 工单" />
          <div style="margin-top:12px">
            <el-button type="primary" @click="createSqlTicket">提交 SQL 工单</el-button>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="告警" name="alerts">
        <div class="panel">
          <el-table :data="alerts">
            <el-table-column prop="alertName" label="告警" />
            <el-table-column prop="severity" label="级别" width="100" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column prop="claimedBy" label="认领人" />
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="Binding" name="binding">
        <div class="panel">
          <el-table :data="bindings">
            <el-table-column prop="env" label="环境" width="100" />
            <el-table-column prop="bindingType" label="类型" width="160" />
            <el-table-column prop="refJson" label="引用" />
          </el-table>
        </div>
      </el-tab-pane>

      <el-tab-pane label="审计" name="audit">
        <div class="panel">
          <el-table :data="audits" size="small">
            <el-table-column prop="createdAt" label="时间" width="190" />
            <el-table-column prop="actor" label="操作者" width="100" />
            <el-table-column prop="action" label="动作" width="150" />
            <el-table-column prop="ticketId" label="工单" />
            <el-table-column prop="result" label="结果" width="100" />
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getService, listBindings, listTickets, getConfig, diffConfig, getInstances,
  createTicket, listAlerts, listSnapshots, getObsLinks, listAudits
} from '../api'

const route = useRoute()
const service = ref(null)
const bindings = ref([])
const tickets = ref([])
const alerts = ref([])
const audits = ref([])
const snapshots = ref([])
const env = ref('DEV')
const tab = ref('overview')
const config = reactive({ content: '', version: '', dataId: '' })
const diff = ref(null)
const instances = reactive({})
const obs = reactive({})
const sqlText = ref('UPDATE amp_merchant SET updated_at = NOW() WHERE id = 1;')
const grayPercent = ref(100)
const releaseForm = reactive({
  strategy: 'ROLLING',
  canaryPercent: 20,
  revision: 'main',
  previousRevision: 'previous',
  rollbackPlan: 'Argo 回滚到 previousRevision'
})

async function loadBase() {
  const id = route.params.id
  const [s, b, t, a] = await Promise.all([
    getService(id), listBindings(id), listTickets(id), listAlerts()
  ])
  service.value = s.data
  bindings.value = b.data || []
  tickets.value = t.data || []
  alerts.value = (a.data || []).filter(x => x.serviceKey === s.data.serviceKey)
  const au = await listAudits({ resourceId: id, size: 30 })
  audits.value = au.data?.content || []
  await reloadTabs()
}

async function reloadTabs() {
  await Promise.all([loadConfig(), loadInstances(), loadObs(), loadSnapshots()])
}

async function loadConfig() {
  const res = await getConfig(route.params.id, env.value)
  Object.assign(config, res.data || {})
  if (!config.content) config.content = ''
}

async function loadDiff() {
  const res = await diffConfig(route.params.id, 'DEV', 'PROD')
  diff.value = res.data
  ElMessage.success('已加载 Diff（见配置区下方，可扩展展示）')
}

async function loadInstances() {
  const res = await getInstances(route.params.id, env.value)
  Object.keys(instances).forEach(k => delete instances[k])
  Object.assign(instances, res.data || {})
}

async function loadObs() {
  const res = await getObsLinks(route.params.id, env.value)
  Object.keys(obs).forEach(k => delete obs[k])
  Object.assign(obs, res.data || {})
}

async function loadSnapshots() {
  const res = await listSnapshots(route.params.id, env.value)
  snapshots.value = res.data || []
}

async function openConfigTicket() {
  const { value: rollbackPlan } = await ElMessageBox.prompt('回滚计划（生产必填）', '配置变更工单', {
    inputValue: '回滚到上一配置快照'
  })
  await createTicket({
    serviceId: service.value.id,
    changeType: 'CONFIG',
    env: env.value,
    title: `配置发布 ${service.value.serviceKey}`,
    rollbackPlan,
    payload: {
      dataId: config.dataId,
      content: config.content,
      namespace: 'amp',
      group: 'DEFAULT_GROUP',
      grayPercent: grayPercent.value
    }
  })
  ElMessage.success('已创建配置工单，请到变更中心推进')
  tickets.value = (await listTickets(service.value.id)).data
}

async function rollbackConfig(row) {
  await createTicket({
    serviceId: service.value.id,
    changeType: 'CONFIG',
    env: env.value,
    title: `配置回滚 -> v${row.version}`,
    rollbackPlan: `确认回滚到 version=${row.version}`,
    payload: {
      rollback: true,
      targetVersion: row.version,
      dataId: row.dataId,
      namespace: row.namespace,
      group: row.groupName
    }
  })
  ElMessage.success('已创建回滚工单')
  tickets.value = (await listTickets(service.value.id)).data
}

async function createSqlTicket() {
  await createTicket({
    serviceId: service.value.id,
    changeType: 'SQL',
    env: env.value,
    title: `SQL ${service.value.serviceKey}`,
    rollbackPlan: '准备反向 DML / 从备份恢复',
    payload: { sql: sqlText.value }
  })
  ElMessage.success('已创建 SQL 工单')
  tickets.value = (await listTickets(service.value.id)).data
}

async function createReleaseTicket() {
  await createTicket({
    serviceId: service.value.id,
    changeType: 'RELEASE',
    env: env.value,
    title: `发版 ${service.value.serviceKey} @ ${releaseForm.revision}`,
    rollbackPlan: releaseForm.rollbackPlan,
    payload: {
      revision: releaseForm.revision,
      previousRevision: releaseForm.previousRevision,
      strategy: releaseForm.strategy,
      canary: releaseForm.strategy === 'CANARY',
      canaryPercent: releaseForm.canaryPercent
    }
  })
  ElMessage.success('已创建发版工单')
  tickets.value = (await listTickets(service.value.id)).data
}

async function discoveryOp(row, enabled) {
  await createTicket({
    serviceId: service.value.id,
    changeType: 'DISCOVERY_OP',
    env: env.value,
    title: `实例下线 ${row.ip}:${row.port}`,
    rollbackPlan: '重新上线该实例',
    payload: { ip: row.ip, port: row.port, enabled }
  })
  ElMessage.success('已创建发现写操作工单')
}

onMounted(loadBase)
</script>

<style scoped>
.head { display:flex; justify-content:space-between; align-items:flex-start; margin-bottom: 8px; }
.toolbar { display:flex; gap:8px; margin-bottom:12px; flex-wrap: wrap; }
.link-row { display:flex; gap:10px; flex-wrap: wrap; }
.pre {
  background: #0a1020; border: 1px solid var(--line); border-radius: 10px;
  padding: 12px; white-space: pre-wrap; font-family: var(--mono); font-size: 12px; min-height: 80px;
}
</style>
