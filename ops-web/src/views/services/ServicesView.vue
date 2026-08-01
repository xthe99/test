<template>
  <div class="page">
    <div class="head">
      <div>
        <h1 class="page-title">服务目录</h1>
        <p class="page-sub">服务档案与 Binding 是一切变更的中枢</p>
      </div>
      <div class="actions">
        <el-button @click="openDiscover">从 Nacos 发现</el-button>
        <el-button type="primary" @click="showCreate = true">新建服务</el-button>
      </div>
    </div>

    <div class="panel">
      <el-table :data="services" @row-click="goDetail" style="cursor:pointer">
        <el-table-column prop="serviceKey" label="serviceKey" min-width="140" />
        <el-table-column prop="displayName" label="名称" min-width="140" />
        <el-table-column prop="owners" label="Owners" />
        <el-table-column prop="expectedReplicas" label="预期副本" width="100" />
        <el-table-column prop="status" label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="showCreate" title="新建服务" width="520px">
      <el-form label-width="110px">
        <el-form-item label="serviceKey"><el-input v-model="form.serviceKey" placeholder="amp-xxx" /></el-form-item>
        <el-form-item label="显示名"><el-input v-model="form.displayName" /></el-form-item>
        <el-form-item label="owners"><el-input v-model="form.owners" placeholder="dev,sre" /></el-form-item>
        <el-form-item label="仓库"><el-input v-model="form.repo" /></el-form-item>
        <el-form-item label="预期副本"><el-input-number v-model="form.expectedReplicas" :min="1" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="create">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="showDiscover" title="发现候选服务" width="640px">
      <el-select v-model="discoverEnv" style="width:140px;margin-bottom:12px" @change="loadCandidates">
        <el-option label="DEV" value="DEV" />
        <el-option label="PROD" value="PROD" />
      </el-select>
      <el-table :data="candidates">
        <el-table-column prop="serviceName" label="服务名" />
        <el-table-column prop="instanceCount" label="实例数" width="100" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button size="small" @click="doImport(row.serviceName)">导入</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listServices, createService, discoverCandidates, importCandidate } from '../../api'

const router = useRouter()
const services = ref([])
const showCreate = ref(false)
const showDiscover = ref(false)
const candidates = ref([])
const discoverEnv = ref('DEV')
const form = reactive({ serviceKey: '', displayName: '', owners: '', repo: '', expectedReplicas: 1 })

async function load() {
  const res = await listServices()
  services.value = res.data || []
}
function goDetail(row) {
  router.push(`/services/${row.id}`)
}
async function create() {
  await createService(form)
  ElMessage.success('已创建')
  showCreate.value = false
  await load()
}
async function openDiscover() {
  showDiscover.value = true
  await loadCandidates()
}
async function loadCandidates() {
  const res = await discoverCandidates(discoverEnv.value)
  candidates.value = res.data || []
}
async function doImport(name) {
  await importCandidate({ serviceName: name, env: discoverEnv.value })
  ElMessage.success('已导入')
  await load()
}
onMounted(load)
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }
.actions { display: flex; gap: 8px; }
</style>
