import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getService, listBindings, listTickets, getConfig, diffConfig, getInstances,
  createTicket, listAlerts, listSnapshots, getObsLinks, listAudits
} from '../api'

export function useServiceWorkspace(serviceId) {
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

  async function refreshTickets() {
    tickets.value = (await listTickets(serviceId())).data || []
  }

  async function loadBase() {
    const id = serviceId()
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
    const res = await getConfig(serviceId(), env.value)
    Object.assign(config, res.data || {})
    if (!config.content) config.content = ''
  }

  async function loadDiff() {
    const res = await diffConfig(serviceId(), 'DEV', 'PROD')
    diff.value = res.data
    ElMessage.success(diff.value
      ? `Diff 已加载：DEV version=${diff.value.left?.version ?? '-'} / PROD version=${diff.value.right?.version ?? '-'}`
      : 'Diff 已加载')
  }

  async function loadInstances() {
    const res = await getInstances(serviceId(), env.value)
    Object.keys(instances).forEach(k => delete instances[k])
    Object.assign(instances, res.data || {})
  }

  async function loadObs() {
    const res = await getObsLinks(serviceId(), env.value)
    Object.keys(obs).forEach(k => delete obs[k])
    Object.assign(obs, res.data || {})
  }

  async function loadSnapshots() {
    const res = await listSnapshots(serviceId(), env.value)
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
    await refreshTickets()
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
    await refreshTickets()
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
    await refreshTickets()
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
    await refreshTickets()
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

  return {
    service, bindings, tickets, alerts, audits, snapshots,
    env, tab, config, diff, instances, obs, sqlText, grayPercent, releaseForm,
    loadBase, reloadTabs, loadConfig, loadDiff, loadInstances, loadObs, loadSnapshots,
    openConfigTicket, rollbackConfig, createSqlTicket, createReleaseTicket, discoveryOp
  }
}
