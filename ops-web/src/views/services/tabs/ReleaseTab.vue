<template>
  <div>
    <div class="panel">
      <el-form label-width="110px" style="max-width:560px">
        <el-form-item label="策略">
          <el-radio-group v-model="form.strategy">
            <el-radio value="ROLLING">滚动</el-radio>
            <el-radio value="CANARY">金丝雀</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="金丝雀%" v-if="form.strategy==='CANARY'">
          <el-input-number v-model="form.canaryPercent" :min="5" :max="50" />
        </el-form-item>
        <el-form-item label="目标 revision">
          <el-input v-model="form.revision" placeholder="git sha / tag" />
        </el-form-item>
        <el-form-item label="上一版本">
          <el-input v-model="form.previousRevision" placeholder="用于护栏失败回滚" />
        </el-form-item>
        <el-form-item label="回滚计划">
          <el-input v-model="form.rollbackPlan" />
        </el-form-item>
        <el-button type="primary" @click="$emit('submit')">提交发版工单</el-button>
      </el-form>
    </div>
    <div class="panel" style="margin-top:12px">
      <h3>发版相关工单</h3>
      <el-table :data="tickets.filter(t => t.changeType==='RELEASE')" size="small">
        <el-table-column prop="ticketNo" label="单号" width="170" />
        <el-table-column prop="env" label="环境" width="90" />
        <el-table-column prop="state" label="状态" />
        <el-table-column prop="externalRef" label="外部ID" />
        <el-table-column prop="title" label="标题" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
defineProps({
  form: { type: Object, required: true },
  tickets: { type: Array, default: () => [] }
})
defineEmits(['submit'])
</script>
