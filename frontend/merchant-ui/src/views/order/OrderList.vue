<template>
  <div>
    <div class="page-header">
      <h2>订单管理</h2>
      <p>查看和管理所有订单</p>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="searchForm.orderNo"
        placeholder="搜索订单号"
        clearable
        style="width: 200px"
        @clear="handleSearch"
      />
      <el-select
        v-model="searchForm.status"
        placeholder="订单状态"
        clearable
        style="width: 140px"
        @change="handleSearch"
      >
        <el-option label="待支付" value="PENDING_PAYMENT" />
        <el-option label="已支付" value="PAID" />
        <el-option label="已发货" value="SHIPPED" />
        <el-option label="已完成" value="COMPLETED" />
        <el-option label="已取消" value="CANCELLED" />
        <el-option label="退款中" value="REFUNDING" />
        <el-option label="已退款" value="REFUNDED" />
      </el-select>
      <el-date-picker
        v-model="dateRange"
        type="daterange"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        value-format="YYYY-MM-DD"
        style="width: 240px"
        @change="handleSearch"
      />
      <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <el-card shadow="never">
      <el-table :data="orderList" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="orderNo" label="订单号" width="180">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="goToDetail(row)">
              {{ row.orderNo }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="金额" width="120" align="right">
          <template #default="{ row }">
            ¥{{ row.totalAmount?.toFixed(2) }}
          </template>
        </el-table-column>
        <el-table-column prop="statusDesc" label="状态" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.statusDesc)" size="small" effect="dark">
              {{ statusLabel(row.statusDesc) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="goToDetail(row)">详情</el-button>
            <el-button
              v-if="row.statusDesc === 'PENDING_PAYMENT'"
              text
              type="danger"
              size="small"
              @click="handleCancel(row)"
            >
              取消
            </el-button>
            <el-button
              v-if="row.statusDesc === 'PAID'"
              text
              type="primary"
              size="small"
              @click="handleShip(row)"
            >
              发货
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 20px; display: flex; justify-content: flex-end">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadOrders"
          @current-change="loadOrders"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import { getOrderPage, cancelOrder, updateOrderStatus } from '../../api/order'

const router = useRouter()
const loading = ref(false)
const orderList = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const dateRange = ref(null)

const searchForm = reactive({
  orderNo: '',
  status: ''
})

// 后端 Integer 状态码 → 前端状态描述映射
// 与 OrderStatus.java 枚举定义一致: 0=PENDING_PAYMENT, 1=PAID, 2=SHIPPED, ...
const STATUS_CODE_MAP = {
  0: { label: '待支付', type: 'warning', desc: 'PENDING_PAYMENT' },
  1: { label: '已支付', type: 'success', desc: 'PAID' },
  2: { label: '已发货', type: 'primary', desc: 'SHIPPED' },
  3: { label: '已完成', type: 'info', desc: 'COMPLETED' },
  4: { label: '已取消', type: 'danger', desc: 'CANCELLED' },
  5: { label: '退款中', type: 'danger', desc: 'REFUNDING' },
  6: { label: '已退款', type: 'danger', desc: 'REFUNDED' }
}

// statusDesc 字符串 → 后端 Integer 状态码查找
const STATUS_DESC_TO_CODE = Object.fromEntries(
  Object.entries(STATUS_CODE_MAP).map(([code, v]) => [v.desc, Number(code)])
)

function statusLabel(statusDesc) {
  const entry = Object.values(STATUS_CODE_MAP).find(v => v.desc === statusDesc)
  return entry?.label || statusDesc
}

function statusTagType(statusDesc) {
  const entry = Object.values(STATUS_CODE_MAP).find(v => v.desc === statusDesc)
  return entry?.type || 'info'
}

async function loadOrders() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchForm.orderNo) params.orderNo = searchForm.orderNo
    // 状态筛选: 前端传 statusDesc 字符串, 转为后端 Integer 状态码
    if (searchForm.status) params.status = STATUS_DESC_TO_CODE[searchForm.status]
    if (dateRange.value && dateRange.value.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }

    const res = await getOrderPage(params)
    orderList.value = res.data?.list || res.list || []
    total.value = res.data?.total || res.total || 0
  } catch {
    orderList.value = []
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pageNum.value = 1
  loadOrders()
}

function handleReset() {
  searchForm.orderNo = ''
  searchForm.status = ''
  dateRange.value = null
  pageNum.value = 1
  loadOrders()
}

function goToDetail(row) {
  router.push(`/orders/${row.orderNo}`)
}

async function handleCancel(row) {
  try {
    await ElMessageBox.confirm(`确定要取消订单 ${row.orderNo} 吗？`, '确认取消', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await cancelOrder(row.orderNo)
    ElMessage.success('订单已取消')
    loadOrders()
  } catch { /* ignore */ }
}

async function handleShip(row) {
  try {
    await ElMessageBox.confirm(`确定要标记订单 ${row.orderNo} 为已发货吗？`, '确认发货', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'info'
    })
    await updateOrderStatus(row.orderNo, 'SHIPPED')
    ElMessage.success('订单已标记为已发货')
    loadOrders()
  } catch { /* ignore */ }
}

onMounted(() => {
  loadOrders()
})
</script>
