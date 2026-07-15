<template>
  <div class="dashboard">
    <el-card class="welcome-card" shadow="never">
      <h2>欢迎回来，{{ authStore.userInfo?.username || 'Admin' }}</h2>
      <p class="welcome-text">这里是多租户平台管理后台，您可以在此管理所有租户、配置数据源、控制功能开关及查看监控信息。</p>
    </el-card>

    <div class="stats-grid">
      <el-card shadow="never" class="stat-card">
        <div class="stat-content">
          <div class="stat-info">
            <div class="stat-label">总租户数</div>
            <div class="stat-value">{{ stats.totalTenants }}</div>
          </div>
          <el-icon class="stat-icon" color="#409eff" :size="48"><OfficeBuilding /></el-icon>
        </div>
      </el-card>
      <el-card shadow="never" class="stat-card">
        <div class="stat-content">
          <div class="stat-info">
            <div class="stat-label">已启用</div>
            <div class="stat-value" style="color: #67c23a;">{{ stats.activeTenants }}</div>
          </div>
          <el-icon class="stat-icon" color="#67c23a" :size="48"><CircleCheck /></el-icon>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'
import { useAuthStore } from '../../stores/auth'
import { getTenants } from '../../api/tenant'

const authStore = useAuthStore()

const stats = reactive({
  totalTenants: 0,
  activeTenants: 0
})

async function loadStats() {
  try {
    const res = await getTenants({ pageNum: 1, pageSize: 1000 })
    const tenants = res.data?.list || res.list || []
    stats.totalTenants = tenants.length
    stats.activeTenants = tenants.filter(t => t.status === 'ENABLED' || t.status === 'ACTIVE').length
  } catch {
    // Stats will show 0 if API not available
  }
}

onMounted(() => {
  loadStats()
})
</script>

<style scoped>
.dashboard {
  max-width: 1400px;
}

.welcome-card {
  margin-bottom: 20px;
}

.welcome-card h2 {
  margin: 0 0 8px 0;
  font-size: 20px;
  color: #303133;
}

.welcome-text {
  color: #909399;
  font-size: 14px;
  margin: 0;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px;
  margin-bottom: 20px;
}

.stat-card {
  border-radius: 8px;
}

.stat-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-info {
  display: flex;
  flex-direction: column;
}

.stat-label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 8px;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  color: #303133;
}

.stat-icon {
  opacity: 0.8;
}
</style>
