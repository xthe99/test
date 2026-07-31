<template>
  <div class="panel">
    <el-input :model-value="sqlText" @update:model-value="$emit('update:sqlText', $event)" type="textarea" :rows="8" placeholder="输入 SQL，将创建 SQL 工单" />
    <div style="margin-top:12px">
      <el-button type="primary" @click="$emit('submit')">提交 SQL 工单</el-button>
    </div>
  </div>
</template>

<script setup>
defineProps({ sqlText: { type: String, default: '' } })
defineEmits(['submit', 'update:sqlText'])
</script>
