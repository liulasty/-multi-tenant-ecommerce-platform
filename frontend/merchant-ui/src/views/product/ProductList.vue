<template>
  <div>
    <div class="page-header">
      <h2>商品管理</h2>
      <p>管理您的商品信息</p>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="searchForm.keyword"
        placeholder="搜索商品名称"
        clearable
        style="width: 200px"
        @clear="handleSearch"
      />
      <el-select
        v-model="searchForm.categoryId"
        placeholder="选择分类"
        clearable
        style="width: 160px"
        @change="handleSearch"
      >
        <el-option
          v-for="cat in categories"
          :key="cat.id"
          :label="cat.categoryName"
          :value="cat.id"
        />
      </el-select>
      <el-select
        v-model="searchForm.status"
        placeholder="商品状态"
        clearable
        style="width: 140px"
        @change="handleSearch"
      >
        <el-option label="上架" :value="1" />
        <el-option label="下架" :value="2" />
        <el-option label="草稿" :value="0" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <div style="flex: 1" />
      <el-button type="primary" :icon="Plus" @click="$router.push('/products/create')">添加商品</el-button>
    </div>

    <el-card shadow="never">
      <el-table :data="productList" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="categoryName" label="分类" width="120" />
        <el-table-column prop="price" label="价格" width="100">
          <template #default="{ row }">
            ¥{{ row.price?.toFixed(2) }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="PRODUCT_STATUS_CODE_MAP[row.status]?.type || 'info'" size="small">
              {{ PRODUCT_STATUS_CODE_MAP[row.status]?.label || '未知' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button
              text
              :type="row.status === 1 ? 'warning' : 'success'"
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-popconfirm title="确定要删除该商品吗？" @confirm="handleDelete(row)">
              <template #reference>
                <el-button text type="danger" size="small">删除</el-button>
              </template>
            </el-popconfirm>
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
          @size-change="loadProducts"
          @current-change="loadProducts"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { getProductPage, enableProduct, disableProduct, deleteProduct } from '../../api/product'
import { getCategoryTree } from '../../api/category'

// 商品状态码映射: 0=DRAFT(草稿), 1=ENABLED(上架), 2=DISABLED(下架)
// 与后端 ProductVO.status (Integer) 对齐
const PRODUCT_STATUS_CODE_MAP = {
  0: { label: '草稿', type: 'info' },
  1: { label: '上架', type: 'success' },
  2: { label: '下架', type: 'danger' }
}

const router = useRouter()
const loading = ref(false)
const productList = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const categories = ref([])

const searchForm = reactive({
  keyword: '',
  categoryId: null,
  status: ''
})

async function loadProducts() {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value
    }
    if (searchForm.keyword) params.keyword = searchForm.keyword
    if (searchForm.categoryId) params.categoryId = searchForm.categoryId
    // 状态筛选: 后端 ProductVO.status 为 Integer (0=DRAFT, 1=ENABLED, 2=DISABLED)
    if (searchForm.status !== '' && searchForm.status !== null) params.status = searchForm.status

    const res = await getProductPage(params)
    productList.value = res.data?.list || res.list || []
    total.value = res.data?.total || res.total || 0
  } catch {
    productList.value = []
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  try {
    const res = await getCategoryTree()
    const tree = res.data || res || []
    const flat = []
    ;(function flatten(items) {
      if (!items) return
      items.forEach(item => {
        flat.push({ id: item.id, categoryName: item.categoryName })
        if (item.children) flatten(item.children)
      })
    })(tree)
    categories.value = flat
  } catch { /* ignore */ }
}

function handleSearch() {
  pageNum.value = 1
  loadProducts()
}

function handleReset() {
  searchForm.keyword = ''
  searchForm.categoryId = null
  searchForm.status = ''
  pageNum.value = 1
  loadProducts()
}

function handleEdit(row) {
  router.push(`/products/${row.id}/edit`)
}

async function handleToggleStatus(row) {
  const isActive = row.status === 1  // ENABLED
  try {
    if (isActive) {
      await disableProduct(row.id)
    } else {
      await enableProduct(row.id)
    }
    ElMessage.success(isActive ? '下架成功' : '上架成功')
    loadProducts()
  } catch { /* ignore */ }
}

async function handleDelete(row) {
  try {
    await deleteProduct(row.id)
    ElMessage.success('删除成功')
    loadProducts()
  } catch { /* ignore */ }
}

onMounted(() => {
  loadProducts()
  loadCategories()
})
</script>

<style scoped>
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}
</style>
