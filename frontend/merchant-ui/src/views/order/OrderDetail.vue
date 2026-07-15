<template>
  <div>
    <div class="page-header" style="display: flex; justify-content: space-between; align-items: flex-start">
      <div>
        <h2>订单详情</h2>
        <p>订单号: {{ order?.orderNo }}</p>
      </div>
      <el-button @click="$router.push('/orders')">返回列表</el-button>
    </div>

    <el-card shadow="never" v-loading="loading" style="margin-bottom: 20px">
      <template #header>
        <span>订单信息</span>
      </template>
      <el-descriptions :column="3" border v-if="order">
        <el-descriptions-item label="订单号">{{ order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="订单状态">
          <el-tag :type="statusTagType(order.statusDesc)" effect="dark" size="small">
            {{ statusLabel(order.statusDesc) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="总金额">
          ¥{{ order.totalAmount?.toFixed(2) }}
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ order.createTime }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ order.paymentTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="发货时间">{{ order.shipTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card shadow="never" style="margin-bottom: 20px" v-if="order">
      <template #header>
        <span>收货信息</span>
      </template>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="收货人">{{ order.receiverName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ order.receiverPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="3">{{ order.receiverAddress || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card shadow="never" style="margin-bottom: 20px" v-if="order">
      <template #header>
        <span>商品明细</span>
      </template>
      <el-table :data="orderItems" stripe>
        <el-table-column prop="productName" label="商品名称" min-width="180" />
        <el-table-column prop="price" label="单价" width="100" align="right">
          <template #default="{ row }">
            ¥{{ row.price?.toFixed(2) }}
          </template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="80" align="center" />
        <el-table-column label="小计" width="120" align="right">
          <template #default="{ row }">
            ¥{{ ((row.price || 0) * (row.quantity || 0)).toFixed(2) }}
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" style="margin-bottom: 20px" v-if="order">
      <template #header>
        <span>状态变更记录</span>
      </template>
      <el-timeline>
        <el-timeline-item
          v-for="(status, index) in statusHistory"
          :key="index"
          :timestamp="status.time || status.createTime || '-'"
          :type="statusTagType(status.status)"
          :hollow="true"
        >
          {{ statusLabel(status.status) }}
          <span v-if="status.remark" style="color: #909399; margin-left: 8px">({{ status.remark }})</span>
        </el-timeline-item>
        <el-timeline-item
          v-if="!statusHistory || statusHistory.length === 0"
          timestamp="创建订单"
          type="info"
          :hollow="true"
        >
          暂无详细状态记录
        </el-timeline-item>
      </el-timeline>
    </el-card>

    <div style="display: flex; gap: 12px; margin-top: 16px" v-if="order">
      <el-button
        v-if="order.statusDesc === 'PENDING_PAYMENT'"
        type="danger"
        @click="handleCancel"
      >
        取消订单
      </el-button>
      <el-button
        v-if="order.statusDesc === 'PAID'"
        type="primary"
        @click="handleShip"
      >
        确认发货
      </el-button>
      <el-button
        v-if="order.statusDesc === 'SHIPPED'"
        type="success"
        @click="handleComplete"
      >
        确认完成
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrderByOrderNo, cancelOrder, payOrder, updateOrderStatus } from '../../api/order'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const order = ref(null)
const orderItems = ref([])
const statusHistory = ref([])

// 与 OrderStatus.java 枚举一致: 0=PENDING_PAYMENT, 1=PAID, 2=SHIPPED, 3=COMPLETED, 4=CANCELLED, 5=REFUNDING, 6=REFUNDED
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

async function loadOrder() {
  loading.value = true
  try {
    const orderNo = route.params.orderNo
    const res = await getOrderByOrderNo(orderNo)
    order.value = res.data || res
    orderItems.value = res.data?.items || res.items || []

    // Build status history from order fields
    const history = []
    if (order.value.createTime) {
      history.push({ status: 'PENDING_PAYMENT', time: order.value.createTime, remark: '订单创建' })
    }
    if (order.value.paymentTime) {
      history.push({ status: 'PAID', time: order.value.paymentTime, remark: '支付完成' })
    }
    if (order.value.shipTime) {
      history.push({ status: 'SHIPPED', time: order.value.shipTime, remark: '已发货' })
    }
    if (order.value.completeTime) {
      history.push({ status: 'COMPLETED', time: order.value.completeTime, remark: '已完成' })
    }
    if (order.value.cancelTime) {
      history.push({ status: 'CANCELLED', time: order.value.cancelTime, remark: '已取消' })
    }
    statusHistory.value = history
  } catch {
    ElMessage.error('加载订单详情失败')
    router.push('/orders')
  } finally {
    loading.value = false
  }
}

async function handleCancel() {
  try {
    await ElMessageBox.confirm('确定要取消此订单吗？', '确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await cancelOrder(route.params.orderNo)
    ElMessage.success('订单已取消')
    loadOrder()
  } catch { /* ignore */ }
}

async function handleShip() {
  try {
    await ElMessageBox.confirm('确定要标记为已发货吗？', '确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'info'
    })
    await updateOrderStatus(route.params.orderNo, 2)
    ElMessage.success('订单已标记为已发货')
    loadOrder()
  } catch { /* ignore */ }
}

async function handleComplete() {
  try {
    await ElMessageBox.confirm('确定要标记为已完成吗？', '确认', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'success'
    })
    await updateOrderStatus(route.params.orderNo, 3)
    ElMessage.success('订单已完成')
    loadOrder()
  } catch { /* ignore */ }
}

onMounted(() => {
  loadOrder()
})
</script>
