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
        <OverviewTab :instances="instances" :obs="obs" :tickets="tickets" />
      </el-tab-pane>
      <el-tab-pane label="配置" name="config">
        <ConfigTab
          :config="config"
          :snapshots="snapshots"
          :diff="diff"
          v-model:gray-percent="grayPercent"
          @refresh="loadConfig"
          @diff="loadDiff"
          @snapshots="loadSnapshots"
          @submit="openConfigTicket"
          @rollback="rollbackConfig"
        />
      </el-tab-pane>
      <el-tab-pane label="实例" name="instances">
        <InstancesTab :instances="instances" @offline="(row) => discoveryOp(row, false)" />
      </el-tab-pane>
      <el-tab-pane label="发版" name="release">
        <ReleaseTab :form="releaseForm" :tickets="tickets" @submit="createReleaseTicket" />
      </el-tab-pane>
      <el-tab-pane label="观测" name="obs">
        <ObsTab :obs="obs" />
      </el-tab-pane>
      <el-tab-pane label="SQL" name="sql">
        <SqlTab v-model:sql-text="sqlText" @submit="createSqlTicket" />
      </el-tab-pane>
      <el-tab-pane label="告警" name="alerts">
        <SimpleTableTab :rows="alerts" :columns="alertColumns" />
      </el-tab-pane>
      <el-tab-pane label="Binding" name="binding">
        <SimpleTableTab :rows="bindings" :columns="bindingColumns" />
      </el-tab-pane>
      <el-tab-pane label="审计" name="audit">
        <SimpleTableTab :rows="audits" :columns="auditColumns" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useServiceWorkspace } from '../../composables/useServiceWorkspace'
import OverviewTab from './tabs/OverviewTab.vue'
import ConfigTab from './tabs/ConfigTab.vue'
import InstancesTab from './tabs/InstancesTab.vue'
import ReleaseTab from './tabs/ReleaseTab.vue'
import ObsTab from './tabs/ObsTab.vue'
import SqlTab from './tabs/SqlTab.vue'
import SimpleTableTab from './tabs/SimpleTableTab.vue'

const route = useRoute()
const {
  service, bindings, tickets, alerts, audits, snapshots,
  env, tab, config, diff, instances, obs, sqlText, grayPercent, releaseForm,
  loadBase, reloadTabs, loadConfig, loadDiff, loadSnapshots,
  openConfigTicket, rollbackConfig, createSqlTicket, createReleaseTicket, discoveryOp
} = useServiceWorkspace(() => route.params.id)

const alertColumns = [
  { prop: 'alertName', label: '告警' },
  { prop: 'severity', label: '级别', width: 100 },
  { prop: 'status', label: '状态', width: 110 },
  { prop: 'claimedBy', label: '认领人' }
]
const bindingColumns = [
  { prop: 'env', label: '环境', width: 100 },
  { prop: 'bindingType', label: '类型', width: 160 },
  { prop: 'refJson', label: '引用' }
]
const auditColumns = [
  { prop: 'createdAt', label: '时间', width: 190 },
  { prop: 'actor', label: '操作者', width: 100 },
  { prop: 'action', label: '动作', width: 150 },
  { prop: 'ticketId', label: '工单' },
  { prop: 'result', label: '结果', width: 100 }
]

onMounted(loadBase)
</script>

<style scoped>
.head { display:flex; justify-content:space-between; align-items:flex-start; margin-bottom: 8px; }
</style>
