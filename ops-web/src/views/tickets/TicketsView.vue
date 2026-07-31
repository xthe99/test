<template>
  <div class="page">
    <h1 class="page-title">变更中心</h1>
    <p class="page-sub">统一工单：配置 / SQL / 发现写操作 / 发版（P1）</p>

    <div class="panel">
      <el-table :data="tickets">
        <el-table-column prop="ticketNo" label="单号" width="170" />
        <el-table-column prop="changeType" label="类型" width="120" />
        <el-table-column prop="serviceKey" label="服务" width="140" />
        <el-table-column prop="env" label="环境" width="90" />
        <el-table-column prop="riskLevel" label="风险" width="80" />
        <el-table-column prop="state" label="状态" width="150" />
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column prop="createdBy" label="创建人" width="100" />
        <el-table-column label="操作" width="420" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="showRisk(row)">风险</el-button>
            <el-button size="small" @click="act(row, 'submit')" v-if="row.state==='DRAFT'">提交</el-button>
            <el-button size="small" type="success" @click="act(row, 'approve')" v-if="row.state==='PENDING_APPROVAL'">审批</el-button>
            <el-button size="small" type="danger" @click="reject(row)" v-if="row.state==='PENDING_APPROVAL'">驳回</el-button>
            <el-button size="small" @click="act(row, 'queue')" v-if="row.state==='APPROVED'">入队</el-button>
            <el-button size="small" type="primary" @click="act(row, 'execute')" v-if="row.state==='QUEUED' || row.state==='FAILED'">执行</el-button>
            <el-button size="small" @click="act(row, 'close')" v-if="['SUCCEEDED','FAILED','PARTIAL','ROLLED_BACK'].includes(row.state)">关闭</el-button>
            <el-button size="small" text @click="showDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-drawer v-model="detailVisible" size="40%" title="工单详情">
      <pre class="pre" v-if="current">{{ JSON.stringify(current, null, 2) }}</pre>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listTickets, ticketAction, scoreTicket } from '../../api'

const tickets = ref([])
const current = ref(null)
const detailVisible = ref(false)

async function load() {
  tickets.value = (await listTickets()).data || []
}
async function act(row, action) {
  await ticketAction(row.id, action)
  ElMessage.success(`${action} 成功`)
  await load()
}
async function reject(row) {
  const { value } = await ElMessageBox.prompt('驳回原因')
  await ticketAction(row.id, 'reject', { reason: value })
  ElMessage.success('已驳回')
  await load()
}
function showDetail(row) {
  current.value = row
  detailVisible.value = true
}
async function showRisk(row) {
  const res = await scoreTicket(row.id)
  current.value = res.data
  detailVisible.value = true
}
onMounted(load)
</script>

<style scoped>
.pre {
  background: #0a1020; border: 1px solid var(--line); border-radius: 10px;
  padding: 12px; white-space: pre-wrap; font-family: var(--mono); font-size: 12px;
}
</style>
