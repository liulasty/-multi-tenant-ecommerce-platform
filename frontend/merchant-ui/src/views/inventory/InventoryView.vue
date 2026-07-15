<template>
  <div>
    <div class="page-header">
      <h2>库存管理</h2>
      <p>查看和管理商品库存信息</p>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索商品名称"
        clearable
        style="width: 240px"
        @clear="handleSearch"
      />
      <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
    </div>

    <el-card shadow="never">
      <el-table :data="inventoryList" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="totalStock" label="总库存" width="100" align="center" />
        <el-table-column prop="lockedStock" label="锁定库存" width="100" align="center" />
        <el-table-column prop="availableStock" label="可用库存" width="100" align="center">
          <template #default="{ row }">
            <span :style="{ color: row.availableStock <= 0 ? '#f56c6c' : row.availableStock < 10 ? '#e6a23c' : '#67c23a' }">
              {{ row.availableStock }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="库存占比" width="180">
          <template #default="{ row }">
            <el-progress
              :percentage="stockPercentage(row)"
              :color="stockColor(row)"
              :stroke-width="16"
            >
              <span style="font-size: 12px">{{ row.availableStock }}/{{ row.totalStock }}</span>
            </el-progress>
          </template>
        </el-table-column>
        <el-table-column prop="lastUpdateTime" label="最后更新" width="160" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="handleEdit(row)">调整库存</el-button>
            <el-button text type="success" size="small" :loading="row._preloading" @click="handlePreload(row)">
              预加载到Redis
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
          @size-change="loadInventory"
          @current-change="loadInventory"
        />
      </div>
    </el-card>

    <!-- Edit Stock Dialog -->
    <el-dialog v-model="dialogVisible" title="调整库存" width="400px">
      <el-form :model="editForm" label-width="100px">
        <el-form-item label="商品名称">
          <el-input :model-value="editForm.productName" disabled />
        </el-form-item>
        <el-form-item label="当前总库存">
          <el-input-number :model-value="editForm.currentStock" disabled style="width: 200px" />
        </el-form-item>
        <el-form-item label="调整数量" prop="quantity">
          <el-input-number
            v-model="editForm.quantity"
            :min="-99999"
            :max="99999"
            style="width: 200px"
          />
          <span style="margin-left: 8px; font-size: 12px; color: #909399">正数增加，负数减少</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSaveStock">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import { getInventoryPage, updateInventory, preloadToRedis } from '../../api/inventory'

const loading = ref(false)
const inventoryList = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const searchKeyword = ref('')
const dialogVisible = ref(false)
const saving = ref(false)

const editForm = reactive({
  productId: null,
  productName: '',
  currentStock: 0,
  quantity: 0
})

async function loadInventory() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchKeyword.value) params.productName = searchKeyword.value

    const res = await getInventoryPage(params)
    const list = res.data?.list || res.list || []
    inventoryList.value = list.map(item => ({ ...item, _preloading: false }))
    total.value = res.data?.total || res.total || 0
  } catch {
    inventoryList.value = []
  } finally {
    loading.value = false
  }
}

function stockPercentage(row) {
  if (!row.totalStock) return 0
  return Math.round((row.availableStock / row.totalStock) * 100)
}

function stockColor(row) {
  const pct = stockPercentage(row)
  if (pct <= 20) return '#f56c6c'
  if (pct <= 50) return '#e6a23c'
  return '#67c23a'
}

function handleSearch() {
  pageNum.value = 1
  loadInventory()
}

function handleReset() {
  searchKeyword.value = ''
  pageNum.value = 1
  loadInventory()
}

function handleEdit(row) {
  editForm.productId = row.productId
  editForm.productName = row.productName
  editForm.currentStock = row.totalStock || 0
  editForm.quantity = 0
  dialogVisible.value = true
}

async function handleSaveStock() {
  if (editForm.quantity === 0) {
    ElMessage.warning('调整数量不能为0')
    return
  }
  saving.value = true
  try {
    await updateInventory(editForm.productId, { quantity: editForm.quantity })
    ElMessage.success('库存调整成功')
    dialogVisible.value = false
    loadInventory()
  } catch { /* ignore */ }
  saving.value = false
}

async function handlePreload(row) {
  row._preloading = true
  try {
    await preloadToRedis(row.productId)
    ElMessage.success(`${row.productName} 已预加载到Redis`)
  } catch { /* ignore */ }
  row._preloading = false
}

onMounted(() => {
  loadInventory()
})
</script>
