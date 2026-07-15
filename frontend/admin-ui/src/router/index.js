import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/login/LoginView.vue'),
    meta: { requiresAuth: false }
  },
  {
    path: '/',
    component: () => import('../components/AppLayout.vue'),
    meta: { requiresAuth: true },
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('../views/dashboard/DashboardView.vue')
      },
      {
        path: 'tenants',
        name: 'TenantList',
        component: () => import('../views/tenant/TenantList.vue')
      },
      {
        path: 'tenants/create',
        name: 'TenantCreate',
        component: () => import('../views/tenant/TenantCreate.vue')
      },
      {
        path: 'tenants/:id/edit',
        name: 'TenantEdit',
        component: () => import('../views/tenant/TenantEdit.vue')
      },
      {
        path: 'tenants/:tenantId/datasource',
        name: 'DatasourceConfig',
        component: () => import('../views/datasource/DatasourceConfig.vue')
      },
      {
        path: 'tenants/:tenantId/features',
        name: 'FeatureFlags',
        component: () => import('../views/feature/FeatureFlags.vue')
      },
      {
        path: 'tenants/:tenantId/monitor',
        name: 'MonitorView',
        component: () => import('../views/monitor/MonitorView.vue')
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// Navigation guard
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('admin_token')
  if (to.meta.requiresAuth !== false && !token) {
    next('/login')
  } else if (to.path === '/login' && token) {
    next('/dashboard')
  } else {
    next()
  }
})

export default router
