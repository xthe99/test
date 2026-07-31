<template>
  <div class="page">
    <h1 class="page-title">审计</h1>
    <p class="page-sub">追加写审计事件，支持按 actor / ticket / resource 检索</p>
    <div class="filters">
      <el-input v-model="actor" placeholder="actor" style="width:160px" clearable />
      <el-input v-model="ticketId" placeholder="ticketId" style="width:220px" clearable />
      <el-input v-model="resourceId" placeholder="resourceId" style="width:220px" clearable />
      <el-button type="primary" @click="load">查询</el-button>
    </div>
    <div class="panel">
      <el-table :data="rows">
        <el-table-column prop="createdAt" label="时间" width="190" />
        <el-table-column prop="actor" label="操作者" width="100" />
        <el-table-column prop="action" label="动作" width="150" />
        <el-table-column prop="resourceType" label="资源类型" width="110" />
        <el-table-column prop="resourceId" label="资源ID" min-width="160" />
        <el-table-column prop="ticketId" label="工单" min-width="160" />
        <el-table-column prop="result" label="结果" width="100" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { listAudits } from '../../api'

const rows = ref([])
const actor = ref('')
const ticketId = ref('')
const resourceId = ref('')

async function load() {
  const res = await listAudits({
    actor: actor.value || undefined,
    ticketId: ticketId.value || undefined,
    resourceId: resourceId.value || undefined,
    page: 0,
    size: 50
  })
  rows.value = res.data?.content || []
}
onMounted(load)
</script>

<style scoped>
.filters { display:flex; gap:8px; margin-bottom:12px; flex-wrap: wrap; }
</style>
