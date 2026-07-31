<template>
  <div>
    <div class="toolbar">
      <el-button @click="$emit('refresh')">刷新</el-button>
      <el-button @click="$emit('diff')">DEV vs PROD Diff</el-button>
      <el-button @click="$emit('snapshots')">历史快照</el-button>
      <el-input-number :model-value="grayPercent" @update:model-value="$emit('update:grayPercent', $event)" :min="1" :max="100" style="width:140px" />
      <span class="muted">灰度%</span>
      <el-button type="primary" @click="$emit('submit')">提交配置变更</el-button>
    </div>
    <div class="panel" v-if="diff">
      <h3>环境 Diff 摘要</h3>
      <pre class="pre">DEV v{{ diff.left?.version ?? '-' }} ({{ (diff.left?.content || '').length }} chars)
PROD v{{ diff.right?.version ?? '-' }} ({{ (diff.right?.content || '').length }} chars)
内容相同：{{ (diff.left?.content || '') === (diff.right?.content || '') ? '是' : '否' }}</pre>
    </div>
    <div class="panel">
      <div class="muted" style="margin-bottom:8px">version={{ config.version }} · {{ config.dataId }}</div>
      <el-input :model-value="config.content" @update:model-value="onContent" type="textarea" :rows="14" class="mono" />
    </div>
    <div class="panel" style="margin-top:12px" v-if="snapshots.length">
      <h3>配置快照（回滚）</h3>
      <el-table :data="snapshots" size="small">
        <el-table-column prop="version" label="版本" width="90" />
        <el-table-column prop="createdAt" label="时间" width="190" />
        <el-table-column prop="ticketId" label="工单" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button size="small" @click="$emit('rollback', row)">回滚</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
const props = defineProps({
  config: { type: Object, required: true },
  snapshots: { type: Array, default: () => [] },
  grayPercent: { type: Number, default: 100 },
  diff: { type: Object, default: null }
})
const emit = defineEmits(['refresh', 'diff', 'snapshots', 'submit', 'rollback', 'update:grayPercent', 'update:content'])

function onContent(v) {
  props.config.content = v
  emit('update:content', v)
}
</script>

<style scoped>
.toolbar { display:flex; gap:8px; margin-bottom:12px; flex-wrap: wrap; }
.pre {
  background: #0a1020; border: 1px solid var(--line); border-radius: 10px;
  padding: 12px; white-space: pre-wrap; font-family: var(--mono); font-size: 12px;
}
</style>
