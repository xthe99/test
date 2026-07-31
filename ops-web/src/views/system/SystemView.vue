<template>
  <div class="page">
    <h1 class="page-title">系统管理</h1>
    <p class="page-sub">变更窗口、值班表、资源授权与演示账号</p>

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
          <h3>值班表</h3>
          <el-table :data="oncall" size="small">
            <el-table-column prop="groupName" label="组" />
            <el-table-column prop="primaryUser" label="主值班" width="100" />
            <el-table-column prop="backupUser" label="备值班" width="100" />
            <el-table-column prop="channel" label="渠道" width="90" />
            <el-table-column prop="members" label="成员" />
          </el-table>
        </div>
      </el-col>
    </el-row>

    <div class="panel" style="margin-top:14px">
      <h3>资源授权（RBAC）</h3>
      <el-table :data="grants" size="small">
        <el-table-column prop="userId" label="用户ID" min-width="180" />
        <el-table-column prop="serviceId" label="服务" min-width="160" />
        <el-table-column prop="env" label="环境" width="100" />
        <el-table-column prop="permission" label="权限" width="110" />
      </el-table>
    </div>

    <div class="panel" style="margin-top:14px">
      <h3>演示账号</h3>
      <p class="muted">密码均为 <span class="mono">ops123</span></p>
      <ul>
        <li>admin — 全部权限</li>
        <li>sre — 审批 / 执行 / 值班（全局 WRITE/APPROVE）</li>
        <li>dev — amp-merchant DEV 可写，PROD 只读</li>
        <li>dba — SQL 审批</li>
        <li>auditor — 仅审计只读</li>
      </ul>
      <p class="muted">Adapter 默认 mock；切 http 时在 `application.yml` / 环境变量配置 `ops.credentials.adapters.*`。</p>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { getPolicy, listOncall, listGrants } from '../../api'

const policy = reactive({ windows: [], freezes: [] })
const oncall = ref([])
const grants = ref([])

onMounted(async () => {
  const [p, o, g] = await Promise.all([getPolicy(), listOncall(), listGrants()])
  Object.assign(policy, p.data || {})
  oncall.value = o.data || []
  grants.value = g.data || []
})
</script>
