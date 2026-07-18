<template>
  <div>
    <div class="page-header">
      <h2>商品商店</h2>
      <p>浏览并选购商品</p>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="searchForm.keyword"
        placeholder="搜索商品名称"
        clearable
        style="width: 240px"
        @clear="handleSearch"
        @keyup.enter="handleSearch"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-select
        v-model="searchForm.categoryId"
        placeholder="全部分类"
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
    </div>

    <div v-loading="loading" class="product-grid">
      <div v-if="productList.length === 0 && !loading" style="text-align: center; padding: 80px 0">
        <el-empty description="暂无商品" :image-size="120" />
      </div>

      <div
        v-for="product in productList"
        :key="product.id"
        class="product-card"
        @click="router.push(`/shop/products/${product.id}`)"
      >
        <div class="card-image">
          <el-image
            :src="product.imageUrl || '/placeholder.png'"
            :alt="product.productName"
            style="width: 100%; height: 200px; object-fit: cover"
          >
            <template #error>
              <div class="image-placeholder">
                <el-icon :size="40"><Picture /></el-icon>
              </div>
            </template>
          </el-image>
        </div>
        <div class="card-body">
          <div class="card-name">{{ product.productName }}</div>
          <div class="card-desc" v-if="product.description">{{ product.description }}</div>
          <div class="card-footer">
            <span class="card-price">¥{{ product.price?.toFixed(2) }}</span>
            <el-tag v-if="product.categoryName" size="small" type="info">{{ product.categoryName }}</el-tag>
          </div>
        </div>
      </div>
    </div>

    <div style="margin-top: 24px; display: flex; justify-content: center">
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[12, 24, 48]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="loadProducts"
        @current-change="loadProducts"
        background
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Picture } from '@element-plus/icons-vue'
import { getProductPage } from '../../api/product'
import { getCategoryTree } from '../../api/category'

const router = useRouter()
const loading = ref(false)
const productList = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(12)
const categories = ref([])

const searchForm = reactive({
  keyword: '',
  categoryId: null
})

async function loadProducts() {
  loading.value = true
  try {
    const params = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      status: 1
    }
    if (searchForm.keyword) params.keyword = searchForm.keyword
    if (searchForm.categoryId) params.categoryId = searchForm.categoryId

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

onMounted(() => {
  loadProducts()
  loadCategories()
})
</script>

<style scoped>
.filter-bar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 20px;
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 20px;
  min-height: 200px;
}

.product-card {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
  background: #fff;
}

.product-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
}

.card-image {
  width: 100%;
  height: 200px;
  overflow: hidden;
  background: #f5f7fa;
}

.card-body {
  padding: 14px;
}

.card-name {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-desc {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
}

.card-price {
  font-size: 18px;
  font-weight: 700;
  color: #f56c6c;
}

.image-placeholder {
  width: 100%;
  height: 200px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  color: #c0c4cc;
}
</style>
