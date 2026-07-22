<template>
  <div class="page">
    <h1 class="page-title">告警中心</h1>
    <p class="page-sub">事件生命周期：触发 → 认领 → 处理 → 关闭</p>
    <div class="panel">
      <el-table :data="alerts">
        <el-table-column prop="alertName" label="告警" min-width="140" />
        <el-table-column prop="serviceKey" label="服务" width="140" />
        <el-table-column prop="severity" label="级别" width="100" />
        <el-table-column prop="status" label="状态" width="110" />
        <el-table-column prop="claimedBy" label="认领人" width="120" />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button size="small" v-if="row.status==='FIRING'" @click="claim(row)">认领</el-button>
            <el-button size="small" type="primary" v-if="row.status!=='CLOSED'" @click="close(row)">关闭</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listAlerts, claimAlert, closeAlert } from '../api'

const alerts = ref([])
async function load() {
  alerts.value = (await listAlerts()).data || []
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
onMounted(load)
</script>
