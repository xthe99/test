<template>
  <div class="layout">
    <aside class="sider">
      <div class="brand">
        <div class="mark">OC</div>
        <div>
          <div class="brand-name">Ops Console</div>
          <div class="brand-sub">统一运维门户</div>
        </div>
      </div>
      <el-menu :default-active="route.path" router class="menu" background-color="transparent" text-color="#c7d2e5" active-text-color="#3dd6c6">
        <el-menu-item index="/overview">总览</el-menu-item>
        <el-menu-item index="/services">服务目录</el-menu-item>
        <el-menu-item index="/tickets">变更中心</el-menu-item>
        <el-menu-item index="/alerts">告警中心</el-menu-item>
        <el-menu-item index="/audits">审计</el-menu-item>
        <el-menu-item index="/system">系统管理</el-menu-item>
      </el-menu>
    </aside>
    <section class="main">
      <header class="topbar">
        <div class="crumb">{{ title }}</div>
        <div class="user">
          <el-tag size="small" type="info" effect="dark">{{ auth.roles.join(', ') }}</el-tag>
          <span>{{ auth.displayName || auth.username }}</span>
          <el-button size="small" @click="doStepUp">二次认证</el-button>
          <el-button size="small" text type="danger" @click="logout">退出</el-button>
        </div>
      </header>
      <div class="content">
        <router-view />
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import { stepUp } from '../api'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const title = computed(() => {
  const map = {
    '/overview': '总览',
    '/services': '服务目录',
    '/tickets': '变更中心',
    '/alerts': '告警中心',
    '/audits': '审计',
    '/system': '系统管理'
  }
  if (route.path.startsWith('/services/')) return '服务工作台'
  return map[route.path] || 'Ops Console'
})

async function doStepUp() {
  const { value } = await ElMessageBox.prompt('请输入密码完成生产写操作二次认证', 'Step-up Auth', {
    inputType: 'password',
    confirmButtonText: '确认',
    cancelButtonText: '取消'
  })
  await stepUp(value)
  ElMessage.success('二次认证成功（30 分钟有效）')
}

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.layout { display: flex; min-height: 100%; }
.sider {
  width: 220px;
  border-right: 1px solid var(--line);
  background: rgba(8, 12, 22, 0.55);
  backdrop-filter: blur(10px);
  padding: 18px 12px;
}
.brand { display: flex; gap: 12px; align-items: center; padding: 6px 10px 18px; }
.mark {
  width: 38px; height: 38px; border-radius: 10px;
  display: grid; place-items: center; font-weight: 700;
  background: linear-gradient(135deg, #3dd6c6, #5b8cff);
  color: #041018;
}
.brand-name { font-weight: 700; }
.brand-sub { font-size: 12px; color: var(--muted); }
.menu { border-right: none; }
.main { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.topbar {
  height: 56px; display: flex; align-items: center; justify-content: space-between;
  padding: 0 22px; border-bottom: 1px solid var(--line);
  background: rgba(10, 14, 24, 0.35);
}
.user { display: flex; align-items: center; gap: 10px; }
.content { flex: 1; overflow: auto; }
</style>
