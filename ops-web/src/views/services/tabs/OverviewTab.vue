<template>
  <div>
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
  </div>
</template>

<script setup>
defineProps({
  instances: { type: Object, required: true },
  obs: { type: Object, required: true },
  tickets: { type: Array, default: () => [] }
})
</script>
