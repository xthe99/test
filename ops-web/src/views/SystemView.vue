<template>
  <div class="page">
    <h1 class="page-title">系统管理</h1>
    <p class="page-sub">变更窗口、冻结日历与演示账号说明</p>

    <el-row :gutter="14">
      <el-col :span="12">
        <div class="panel">
          <h3>变更窗口</h3>
          <el-table :data="policy.windows || []" size="small">
            <el-table-column prop="name" label="名称" />
            <el-table-column prop="env" label="环境" width="90" />
            <el-table-column prop="dayOfWeek" label="星期" width="110" />
            <el-table-column label="时段">
              <template #default="{ row }">{{ row.startTime }} - {{ row.endTime }}</template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="panel">
          <h3>冻结日历</h3>
          <el-empty v-if="!(policy.freezes || []).length" description="当前无冻结期" />
          <el-table v-else :data="policy.freezes" size="small">
            <el-table-column prop="name" label="名称" />
            <el-table-column prop="env" label="环境" />
            <el-table-column prop="startAt" label="开始" />
            <el-table-column prop="endAt" label="结束" />
          </el-table>
        </div>
      </el-col>
    </el-row>

    <div class="panel" style="margin-top:14px">
      <h3>演示账号</h3>
      <p class="muted">密码均为 <span class="mono">ops123</span></p>
      <ul>
        <li>admin — 全部权限</li>
        <li>sre — 审批 / 执行 / 值班</li>
        <li>dev — 提单与只读</li>
        <li>dba — SQL 审批</li>
        <li>auditor — 审计只读角色（演示）</li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive } from 'vue'
import { getPolicy } from '../api'

const policy = reactive({ windows: [], freezes: [] })
onMounted(async () => {
  const res = await getPolicy()
  Object.assign(policy, res.data || {})
})
</script>
