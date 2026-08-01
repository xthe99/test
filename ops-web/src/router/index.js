import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/login', component: () => import('../views/auth/LoginView.vue') },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    children: [
      { path: '', redirect: '/overview' },
      { path: 'overview', component: () => import('../views/overview/OverviewView.vue') },
      { path: 'services', component: () => import('../views/services/ServicesView.vue') },
      { path: 'services/:id', component: () => import('../views/services/ServiceDetailView.vue') },
      { path: 'tickets', component: () => import('../views/tickets/TicketsView.vue') },
      { path: 'alerts', component: () => import('../views/alerts/AlertsView.vue') },
      { path: 'audits', component: () => import('../views/audits/AuditsView.vue') },
      { path: 'system', component: () => import('../views/system/SystemView.vue') }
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
