<template>
  <div class="page">
    <div class="head">
      <div>
        <h1 class="page-title">告警中心</h1>
        <p class="page-sub">事件 · 静默 · 复盘 · 规则深链 · P1 升级</p>
      </div>
      <div class="actions">
        <el-button @click="openRules">规则深链</el-button>
        <el-button type="primary" @click="showSilence = true">新建静默</el-button>
      </div>
    </div>

    <el-tabs>
      <el-tab-pane label="事件">
        <div class="panel">
          <el-table :data="alerts">
            <el-table-column prop="alertName" label="告警" min-width="140" />
            <el-table-column prop="serviceKey" label="服务" width="140" />
            <el-table-column prop="severity" label="级别" width="100" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column prop="claimedBy" label="认领人" width="120" />
            <el-table-column label="操作" width="280">
              <template #default="{ row }">
                <el-button size="small" v-if="row.status==='FIRING'" @click="claim(row)">认领</el-button>
                <el-button size="small" type="primary" v-if="row.status!=='CLOSED'" @click="close(row)">关闭</el-button>
                <el-button size="small" @click="openPm(row)">复盘</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
      <el-tab-pane label="静默">
        <div class="panel">
          <el-table :data="silences">
            <el-table-column prop="serviceKey" label="服务" width="140" />
            <el-table-column prop="matcher" label="匹配" />
            <el-table-column prop="reason" label="原因" />
            <el-table-column prop="endsAt" label="结束" width="190" />
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <el-button size="small" @click="expire(row)">提前结束</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="showSilence" title="创建静默" width="480px">
      <el-form label-width="90px">
        <el-form-item label="服务"><el-input v-model="silenceForm.serviceKey" placeholder="amp-merchant" /></el-form-item>
        <el-form-item label="匹配"><el-input v-model="silenceForm.matcher" placeholder="alertname 或 *" /></el-form-item>
        <el-form-item label="分钟"><el-input-number v-model="silenceForm.minutes" :min="1" :max="1440" /></el-form-item>
        <el-form-item label="原因"><el-input v-model="silenceForm.reason" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showSilence=false">取消</el-button>
        <el-button type="primary" @click="createSil">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listAlerts, claimAlert, closeAlert, listSilences, createSilence, expireSilence,
  createPostmortem, alertRulesLink
} from '../../api'

const alerts = ref([])
const silences = ref([])
const showSilence = ref(false)
const silenceForm = reactive({ serviceKey: 'amp-merchant', matcher: 'HighErrorRate', minutes: 30, reason: '发版窗口抖动' })

async function load() {
  alerts.value = (await listAlerts()).data || []
  silences.value = (await listSilences()).data || []
}
async function claim(row) {
  await claimAlert(row.id)
  ElMessage.success('已认领')
  await load()
}
async function close(row) {
  const { value } = await ElMessageBox.prompt('处理备注', '关闭告警', { inputValue: '已处理' })
  await closeAlert(row.id, value)
  ElMessage.success('已关闭')
  await load()
}
async function openPm(row) {
  const { value } = await ElMessageBox.prompt('复盘摘要', '告警复盘', { inputValue: '根因与改进' })
  await createPostmortem(row.id, {
    summary: value,
    rootCause: value,
    actionItems: '补充监控/加固变更护栏',
    ticketId: ''
  })
  ElMessage.success('复盘已记录')
}
async function createSil() {
  await createSilence(silenceForm)
  showSilence.value = false
  ElMessage.success('静默已创建')
  await load()
}
async function expire(row) {
  await expireSilence(row.id)
  ElMessage.success('已结束')
  await load()
}
async function openRules() {
  const res = await alertRulesLink('amp-merchant')
  window.open(res.data.rulesUrl, '_blank')
}
onMounted(load)
</script>

<style scoped>
.head { display:flex; justify-content:space-between; align-items:flex-start; gap:12px; }
.actions { display:flex; gap:8px; }
</style>
