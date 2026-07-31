<template>
  <div class="panel">
    <p class="muted">Portal 不做第二套时序库，提供深链与 SLI 摘要。</p>
    <div class="link-row">
      <a :href="obs.grafana" target="_blank" rel="noreferrer"><el-button type="primary">Grafana</el-button></a>
      <a :href="obs.trace" target="_blank" rel="noreferrer"><el-button>Trace</el-button></a>
      <a :href="obs.logs" target="_blank" rel="noreferrer"><el-button>Logs</el-button></a>
    </div>
    <pre class="pre" style="margin-top:12px">{{ JSON.stringify(obs.sli || {}, null, 2) }}</pre>
  </div>
</template>

<script setup>
defineProps({ obs: { type: Object, required: true } })
</script>

<style scoped>
.link-row { display:flex; gap:10px; flex-wrap: wrap; }
.pre {
  background: #0a1020; border: 1px solid var(--line); border-radius: 10px;
  padding: 12px; white-space: pre-wrap; font-family: var(--mono); font-size: 12px; min-height: 80px;
}
</style>
