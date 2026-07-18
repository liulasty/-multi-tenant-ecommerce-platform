import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import AppLayout from '../components/AppLayout.vue'
import LoginView from '../views/login/LoginView.vue'
import DashboardView from '../views/dashboard/DashboardView.vue'
import ProductList from '../views/product/ProductList.vue'
import ProductCreate from '../views/product/ProductCreate.vue'
import ProductEdit from '../views/product/ProductEdit.vue'
import ProductShop from '../views/product/ProductShop.vue'
import ProductDetail from '../views/product/ProductDetail.vue'
import CartView from '../views/cart/CartView.vue'
import CategoryManagement from '../views/category/CategoryManagement.vue'
import InventoryView from '../views/inventory/InventoryView.vue'
import OrderList from '../views/order/OrderList.vue'
import OrderDetail from '../views/order/OrderDetail.vue'
import UserManagement from '../views/user/UserManagement.vue'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: LoginView,
    meta: { requiresAuth: false }
  },
  {
    path: '/',
    component: AppLayout,
    meta: { requiresAuth: true },
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: DashboardView
      },
      {
        path: 'shop',
        name: 'ProductShop',
        component: ProductShop
      },
      {
        path: 'shop/products/:id',
        name: 'ProductDetail',
        component: ProductDetail
      },
      {
        path: 'products',
        name: 'ProductList',
        component: ProductList
      },
      {
        path: 'products/create',
        name: 'ProductCreate',
        component: ProductCreate
      },
      {
        path: 'products/:id/edit',
        name: 'ProductEdit',
        component: ProductEdit
      },
      {
        path: 'cart',
        name: 'CartView',
        component: CartView
      },
      {
        path: 'categories',
        name: 'CategoryManagement',
        component: CategoryManagement
      },
      {
        path: 'inventory',
        name: 'InventoryView',
        component: InventoryView
      },
      {
        path: 'orders',
        name: 'OrderList',
        component: OrderList
      },
      {
        path: 'orders/:orderNo',
        name: 'OrderDetail',
        component: OrderDetail
      },
      {
        path: 'users',
        name: 'UserManagement',
        component: UserManagement
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const authStore = useAuthStore()
  if (to.meta.requiresAuth !== false) {
    if (!authStore.isAuthenticated || !authStore.currentTenantId) {
      next('/login')
    } else {
      next()
    }
  } else {
    next()
  }
})

export default router
