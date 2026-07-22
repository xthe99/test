import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/login', component: () => import('../views/LoginView.vue') },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    children: [
      { path: '', redirect: '/overview' },
      { path: 'overview', component: () => import('../views/OverviewView.vue') },
      { path: 'services', component: () => import('../views/ServicesView.vue') },
      { path: 'services/:id', component: () => import('../views/ServiceDetailView.vue') },
      { path: 'tickets', component: () => import('../views/TicketsView.vue') },
      { path: 'alerts', component: () => import('../views/AlertsView.vue') },
      { path: 'audits', component: () => import('../views/AuditsView.vue') },
      { path: 'system', component: () => import('../views/SystemView.vue') }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.path !== '/login' && !auth.isLogin) return '/login'
  if (to.path !== '/login' && auth.isLogin && !auth.username) {
    try { await auth.fetchMe() } catch { auth.logout(); return '/login' }
  }
  if (to.path === '/login' && auth.isLogin) return '/overview'
})

export default router
