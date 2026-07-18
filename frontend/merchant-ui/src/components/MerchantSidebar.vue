<template>
  <div class="sidebar">
    <div class="sidebar-logo">
      <el-icon :size="24"><ShoppingCart /></el-icon>
      <span class="logo-text">商户管理后台</span>
    </div>
    <el-menu
      :default-active="activeMenu"
      router
      :collapse="false"
      background-color="#001529"
      text-color="#ffffffaa"
      active-text-color="#fff"
    >
      <el-menu-item index="/dashboard">
        <el-icon><DataAnalysis /></el-icon>
        <span>工作台</span>
      </el-menu-item>
      <el-menu-item index="/shop">
        <el-icon><Shop /></el-icon>
        <span>商品商店</span>
      </el-menu-item>
      <el-menu-item index="/products">
        <el-icon><Goods /></el-icon>
        <span>商品管理</span>
      </el-menu-item>
      <el-menu-item index="/cart">
        <el-icon><ShoppingCart /></el-icon>
        <span>购物车</span>
      </el-menu-item>
      <el-menu-item index="/categories">
        <el-icon><CollectionTag /></el-icon>
        <span>分类管理</span>
      </el-menu-item>
      <el-menu-item index="/inventory">
        <el-icon><Coin /></el-icon>
        <span>库存管理</span>
      </el-menu-item>
      <el-menu-item index="/orders">
        <el-icon><List /></el-icon>
        <span>订单管理</span>
      </el-menu-item>
      <el-menu-item index="/users">
        <el-icon><User /></el-icon>
        <span>用户管理</span>
      </el-menu-item>
    </el-menu>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ShoppingCart, DataAnalysis, Goods, CollectionTag, Coin, List, User, Shop } from '@element-plus/icons-vue'

const route = useRoute()
const activeMenu = computed(() => {
  const path = route.path
  if (path.startsWith('/shop')) return '/shop'
  if (path.startsWith('/cart')) return '/cart'
  if (path.startsWith('/products')) return '/products'
  if (path.startsWith('/categories')) return '/categories'
  if (path.startsWith('/inventory')) return '/inventory'
  if (path.startsWith('/orders')) return '/orders'
  if (path.startsWith('/users')) return '/users'
  return '/dashboard'
})
</script>

<style scoped>
.sidebar {
  width: 220px;
  height: 100vh;
  background: #001529;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}

.sidebar-logo {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.logo-text {
  white-space: nowrap;
}

.el-menu {
  border-right: none;
}
</style>
