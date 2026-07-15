<template>
  <div class="dashboard">
    <div class="page-header">
      <h2>工作台</h2>
      <p>欢迎回来，{{ authStore.userInfo?.nickName || authStore.userInfo?.username || '商户用户' }}</p>
    </div>

    <el-row :gutter="20" class="stat-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value">{{ stats.totalProducts }}</div>
          <div class="stat-label">商品总数</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :span="14">
        <div class="section-card">
          <div class="section-header">
            <h3>最近订单</h3>
            <el-button text type="primary" @click="$router.push('/orders')">查看全部</el-button>
          </div>
          <el-table :data="recentOrders" v-loading="orderLoading" stripe style="width: 100%">
            <el-table-column prop="orderNo" label="订单号" width="160" />
            <el-table-column prop="totalAmount" label="金额" width="100">
              <template #default="{ row }">
                ¥{{ row.totalAmount?.toFixed(2) }}
              </template>
            </el-table-column>
            <el-table-column prop="statusDesc" label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.statusDesc)" size="small">
                  {{ statusLabel(row.statusDesc) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="时间" width="160" />
          </el-table>
        </div>
      </el-col>
      <el-col :span="10">
        <div class="section-card">
          <div class="section-header">
            <h3>低库存预警</h3>
            <el-button text type="primary" @click="$router.push('/inventory')">管理库存</el-button>
          </div>
          <div v-if="lowStockProducts.length === 0 && !stockLoading" class="empty-tip">
            <el-empty description="暂无低库存商品" :image-size="80" />
          </div>
          <div v-for="item in lowStockProducts" :key="item.productId || item.productName" class="stock-item">
            <div class="stock-info">
              <span class="stock-name">{{ item.productName }}</span>
              <span class="stock-detail">可用: {{ item.availableStock }} / 总: {{ item.totalStock }}</span>
            </div>
            <el-tag type="danger" size="small" v-if="item.availableStock <= 0">缺货</el-tag>
            <el-tag type="warning" size="small" v-else>库存不足</el-tag>
          </div>
          <div v-if="lowStockProducts.length > 0 && !stockLoading" class="stock-count">
            共 {{ lowStockProducts.length }} 个商品库存低于阈值
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useAuthStore } from '../../stores/auth'
import { getProductPage } from '../../api/product'
import { getOrderPage } from '../../api/order'
import { getInventoryPage } from '../../api/inventory'

const authStore = useAuthStore()

const stats = ref({
  totalProducts: 0
})

const recentOrders = ref([])
const orderLoading = ref(false)
const lowStockProducts = ref([])
const stockLoading = ref(false)

const STATUS_CODE_MAP = {
  0: { label: '待支付', type: 'warning', desc: 'PENDING_PAYMENT' },
  1: { label: '已支付', type: 'success', desc: 'PAID' },
  2: { label: '已发货', type: 'primary', desc: 'SHIPPED' },
  3: { label: '已完成', type: 'info', desc: 'COMPLETED' },
  4: { label: '已取消', type: 'danger', desc: 'CANCELLED' },
  5: { label: '退款中', type: 'danger', desc: 'REFUNDING' },
  6: { label: '已退款', type: 'danger', desc: 'REFUNDED' }
}

function statusLabel(statusDesc) {
  const entry = Object.values(STATUS_CODE_MAP).find(v => v.desc === statusDesc)
  return entry?.label || statusDesc
}

function statusTagType(statusDesc) {
  const entry = Object.values(STATUS_CODE_MAP).find(v => v.desc === statusDesc)
  return entry?.type || 'info'
}

async function loadStats() {
  try {
    const productRes = await getProductPage({ pageSize: 1, pageNum: 1 })
    stats.value.totalProducts = productRes.data?.total || productRes.total || 0
  } catch { /* ignore */ }
}

async function loadRecentOrders() {
  orderLoading.value = true
  try {
    const res = await getOrderPage({ pageNum: 1, pageSize: 10, sort: 'createTime,desc' })
    recentOrders.value = res.data?.list || res.list || []
  } catch { /* ignore */ }
  orderLoading.value = false
}

async function loadStockAlerts() {
  stockLoading.value = true
  try {
    const res = await getInventoryPage({ pageSize: 100, pageNum: 1 })
    const items = res.data?.list || res.list || []
    // Filter items where available stock is below a threshold (e.g., 10)
    lowStockProducts.value = items.filter(item => item.availableStock < 10 && item.availableStock !== undefined)
  } catch { /* ignore */ }
  stockLoading.value = false
}

onMounted(() => {
  loadStats()
  loadRecentOrders()
  loadStockAlerts()
})
</script>

<style scoped>
.dashboard {
  max-width: 1400px;
}

.stat-row {
  margin-bottom: 0;
}

.section-card {
  background: #fff;
  border-radius: 8px;
  padding: 20px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.section-header h3 {
  font-size: 16px;
  color: #303133;
}

.stock-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 0;
  border-bottom: 1px solid #f0f0f0;
}

.stock-item:last-child {
  border-bottom: none;
}

.stock-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stock-name {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}

.stock-detail {
  font-size: 12px;
  color: #909399;
}

.stock-count {
  margin-top: 12px;
  font-size: 12px;
  color: #909399;
  text-align: center;
}

.empty-tip {
  padding: 20px 0;
}
</style>
