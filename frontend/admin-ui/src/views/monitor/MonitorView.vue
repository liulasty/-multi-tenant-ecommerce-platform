<template>
  <div class="monitor-view">
    <div class="page-header flex-between">
      <div>
        <h2>监控信息</h2>
        <p class="subtitle">租户: {{ tenantId }}</p>
      </div>
      <div>
        <el-button type="primary" :loading="refreshing" @click="refreshData">
          <el-icon><Refresh /></el-icon>{{ refreshing ? '刷新中...' : '刷新数据' }}
        </el-button>
        <el-button @click="goBack" class="ml-10">
          <el-icon><Back /></el-icon>返回租户列表
        </el-button>
      </div>
    </div>

    <el-row :gutter="20">
      <el-col :span="12">
        <el-card shadow="never" class="mb-20">
          <template #header>
            <span>连接池状态</span>
          </template>
          <el-descriptions :column="2" border v-loading="loading">
            <el-descriptions-item label="活跃连接" label-class-name="desc-label">
              <el-tag :type="poolUsage >= 80 ? 'danger' : poolUsage >= 50 ? 'warning' : 'success'">
                {{ poolData.active }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="空闲连接">
              <el-tag type="info">{{ poolData.idle }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="总连接数">
              <el-tag>{{ poolData.total }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="等待连接数">
              <el-tag :type="poolData.waiting > 0 ? 'warning' : 'info'">{{ poolData.waiting }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="QPS">
              <el-tag :type="poolData.qps > 100 ? 'danger' : poolData.qps > 50 ? 'warning' : 'success'">
                {{ poolData.qps != null ? poolData.qps.toFixed(1) : '-' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="缓存命中率">
              <el-tag :type="poolData.cacheHitRate != null && poolData.cacheHitRate < 0.5 ? 'warning' : 'success'">
                {{ poolData.cacheHitRate != null ? (poolData.cacheHitRate * 100).toFixed(1) + '%' : '-' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="最大连接数">
              <el-tag>{{ poolData.maxActive }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="池使用率">
              <el-progress
                :percentage="poolUsage"
                :status="poolUsage >= 80 ? 'exception' : poolUsage >= 50 ? 'warning' : 'success'"
                :stroke-width="18"
                :text-inside="true"
              />
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="never" class="mb-20">
          <template #header>
            <span>使用率概览</span>
          </template>
          <div class="gauge-grid">
            <div class="gauge-card">
              <div class="gauge-value" :style="{ color: poolUsage >= 80 ? '#f56c6c' : poolUsage >= 50 ? '#e6a23c' : '#67c23a' }">
                {{ poolUsage }}%
              </div>
              <div class="gauge-label">连接池使用率</div>
              <el-progress
                type="dashboard"
                :percentage="poolUsage"
                :status="poolUsage >= 80 ? 'exception' : poolUsage >= 50 ? 'warning' : 'success'"
                :width="120"
              />
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never">
      <template #header>
        <span>指标数据</span>
      </template>
      <el-table :data="metricsData" v-loading="loading" stripe empty-text="暂无指标数据">
        <el-table-column label="指标名称" prop="name" min-width="180" />
        <el-table-column label="当前值" prop="value" width="120" />
        <el-table-column label="最大值" prop="max" width="120" />
        <el-table-column label="阈值" prop="threshold" width="120">
          <template #default="{ row }">
            <el-tag v-if="row.threshold" :type="row.value > row.threshold ? 'danger' : 'success'" size="small">
              {{ row.threshold }}
            </el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.threshold && row.value > row.threshold" type="danger" size="small">告警</el-tag>
            <el-tag v-else type="success" size="small">正常</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="采集时间" prop="timestamp" width="180">
          <template #default="{ row }">
            {{ formatTime(row.timestamp) }}
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getConnectionPool, getMetrics } from '../../api/monitor'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const refreshing = ref(false)

const tenantId = route.params.tenantId

const poolData = reactive({
  active: 0,
  idle: 0,
  total: 0,
  waiting: 0,
  maxActive: 10,
  qps: null,
  cacheHitRate: null
})

const metricsData = ref([])

const poolUsage = computed(() => {
  if (poolData.maxActive <= 0) return 0
  return Math.round((poolData.active / poolData.maxActive) * 100)
})

function formatTime(time) {
  if (!time) return '-'
  const d = new Date(time)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

async function loadPoolData() {
  try {
    const res = await getConnectionPool(tenantId)
    const data = res.data || res
    if (data) {
      poolData.active = data.active ?? 0
      poolData.idle = data.idle ?? 0
      poolData.total = data.total ?? 0
      poolData.waiting = data.waiting ?? 0
      poolData.maxActive = data.maxActive ?? data.maxTotal ?? 10
      poolData.qps = data.qps ?? null
      poolData.cacheHitRate = data.cacheHitRate ?? null
    }
  } catch {
    // Keep defaults
  }
}

async function loadMetrics() {
  try {
    const res = await getMetrics(tenantId, {})
    const data = res.data || res
    const list = data.list || data.records || data
    if (Array.isArray(list)) {
      metricsData.value = list
    }
  } catch {
    metricsData.value = []
  }
}

async function refreshData() {
  refreshing.value = true
  try {
    await Promise.all([loadPoolData(), loadMetrics()])
  } finally {
    refreshing.value = false
  }
}

function goBack() {
  router.push('/tenants')
}

onMounted(() => {
  loading.value = true
  Promise.all([loadPoolData(), loadMetrics()]).finally(() => {
    loading.value = false
  })
})
</script>

<style scoped>
.monitor-view {
  max-width: 1200px;
}

.page-header {
  margin-bottom: 20px;
}

.page-header h2 {
  margin: 0;
  font-size: 22px;
  color: #303133;
}

.subtitle {
  margin: 5px 0 0;
  color: #909399;
  font-size: 14px;
}

.mb-20 {
  margin-bottom: 20px;
}

.ml-10 {
  margin-left: 10px;
}

.gauge-grid {
  display: flex;
  justify-content: center;
  padding: 10px 0;
}

.gauge-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.gauge-value {
  font-size: 28px;
  font-weight: 700;
}

.gauge-label {
  font-size: 14px;
  color: #909399;
}
</style>
