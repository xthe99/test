<template>
  <div class="login">
    <div class="card">
      <div class="logo">Ops Console</div>
      <p class="desc">统一门户 · 变更治理 · 成熟组件集成</p>
      <el-form @submit.prevent="onSubmit">
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="admin / sre / dev / dba" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="ops123" />
        </el-form-item>
        <el-button type="primary" style="width:100%" :loading="loading" @click="onSubmit">登录</el-button>
      </el-form>
      <p class="hint muted">演示账号密码均为 ops123</p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({ username: 'sre', password: 'ops123' })

async function onSubmit() {
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    router.push('/overview')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login {
  min-height: 100%;
  display: grid;
  place-items: center;
  padding: 24px;
}
.card {
  width: min(420px, 100%);
  padding: 28px;
  border-radius: 18px;
  border: 1px solid var(--line);
  background: rgba(14, 20, 34, 0.8);
  box-shadow: 0 20px 60px rgba(0,0,0,0.35);
}
.logo { font-size: 28px; font-weight: 700; }
.desc { color: var(--muted); margin: 6px 0 22px; }
.hint { margin-top: 14px; font-size: 12px; }
</style>
