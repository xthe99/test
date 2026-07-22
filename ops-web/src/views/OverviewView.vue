<template>
  <div class="page">
    <h1 class="page-title">总览</h1>
    <p class="page-sub">环境健康、待审变更、未关闭告警与依赖探活</p>

    <div class="stat-grid">
      <div class="stat-card"><div class="label">纳管服务</div><div class="value">{{ data.serviceCount ?? '-' }}</div></div>
      <div class="stat-card"><div class="label">待审批</div><div class="value">{{ data.pendingApproval ?? '-' }}</div></div>
      <div class="stat-card"><div class="label">失败工单</div><div class="value">{{ data.failedTickets ?? '-' }}</div></div>
      <div class="stat-card"><div class="label">未关闭告警</div><div class="value">{{ data.openAlerts ?? '-' }}</div></div>
    </div>

    <div class="panel">
      <h3 style="margin:0 0 12px">Adapter 健康</h3>
      <el-table :data="data.adapters || []" size="small">
        <el-table-column prop="name" label="组件" />
        <el-table-column label="状态">
          <template #default="{ row }">
            <el-tag :type="row.up ? 'success' : 'danger'" size="small">{{ row.up ? 'UP' : 'DOWN' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="detail" label="详情" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive } from 'vue'
import { getOverview } from '../api'

const data = reactive({})
onMounted(async () => {
  const res = await getOverview()
  Object.assign(data, res.data)
})
</script>
