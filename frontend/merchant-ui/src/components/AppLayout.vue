<template>
  <div class="app-container">
    <MerchantSidebar />
    <div class="main-content">
      <header class="app-header">
        <div class="header-left">
          <el-icon :size="22"><Operation /></el-icon>
          <span>商户工作台</span>
        </div>
        <div class="header-right">
          <el-tag type="warning" size="small" effect="dark" v-if="authStore.currentTenantId">
            商户ID: {{ authStore.currentTenantId }}
          </el-tag>
          <el-dropdown @command="handleCommand">
            <span class="user-dropdown">
              <el-icon><UserFilled /></el-icon>
              {{ authStore.userInfo?.nickName || authStore.userInfo?.username || '商户用户' }}
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><InfoFilled /></el-icon>个人信息
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>
      <div class="app-body">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup>
import { useAuthStore } from '../stores/auth'
import { ElMessageBox } from 'element-plus'
import MerchantSidebar from './MerchantSidebar.vue'

const authStore = useAuthStore()

function handleCommand(command) {
  if (command === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }).then(() => {
      authStore.logout()
    }).catch(() => {})
  } else if (command === 'profile') {
    ElMessageBox.alert(
      `用户名：${authStore.userInfo?.username || '-'}\n昵称：${authStore.userInfo?.nickName || '-'}\n商户ID：${authStore.currentTenantId}`,
      '个人信息',
      { confirmButtonText: '知道了' }
    )
  }
}
</script>

<style scoped>
.user-dropdown {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  color: #303133;
  font-size: 14px;
}

.user-dropdown:hover {
  color: #409eff;
}
</style>
