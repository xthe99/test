<template>
  <div>
    <el-alert v-if="instances.mismatch" type="warning" show-icon :closable="false"
      title="预期副本与健康实例数不一致" style="margin-bottom:12px" />
    <div class="panel">
      <el-table :data="instances.instances || []">
        <el-table-column prop="ip" label="IP" />
        <el-table-column prop="port" label="端口" width="90" />
        <el-table-column label="健康" width="100">
          <template #default="{ row }">
            <el-tag :type="row.healthy ? 'success' : 'danger'" size="small">{{ row.healthy ? 'UP' : 'DOWN' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button size="small" @click="$emit('offline', row)">下线工单</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
defineProps({ instances: { type: Object, required: true } })
defineEmits(['offline'])
</script>
