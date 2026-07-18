<template>
  <div>
    <div class="page-header">
      <el-button text :icon="ArrowLeft" @click="router.push('/shop')">
        返回商店
      </el-button>
    </div>

    <el-card shadow="never" v-loading="loading">
      <div v-if="!product" style="text-align: center; padding: 80px 0">
        <el-empty description="商品不存在" :image-size="120" />
      </div>

      <div v-else class="product-detail">
        <div class="product-image">
          <el-image
            :src="product.imageUrl || '/placeholder.png'"
            :alt="product.productName"
            style="width: 100%; max-width: 480px; border-radius: 8px"
          >
            <template #error>
              <div class="image-placeholder">
                <el-icon :size="48"><Picture /></el-icon>
              </div>
            </template>
          </el-image>
        </div>

        <div class="product-info">
          <h1 class="product-name">{{ product.productName }}</h1>
          <el-tag v-if="product.categoryName" size="small" type="info" style="margin-bottom: 12px">
            {{ product.categoryName }}
          </el-tag>
          <div class="product-price">¥{{ product.price?.toFixed(2) }}</div>
          <div class="product-desc" v-if="product.description">
            {{ product.description }}
          </div>

          <div class="product-actions">
            <div class="quantity-selector">
              <span class="label">数量：</span>
              <el-input-number
                v-model="quantity"
                :min="1"
                :max="99"
              />
            </div>
            <el-button
              type="primary"
              size="large"
              :icon="ShoppingCart"
              :loading="adding"
              @click="handleAddToCart"
              style="width: 200px"
            >
              加入购物车
            </el-button>
          </div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Picture, ShoppingCart } from '@element-plus/icons-vue'
import { getProductById } from '../../api/product'
import { addToCart } from '../../api/cart'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const adding = ref(false)
const product = ref(null)
const quantity = ref(1)

async function loadProduct() {
  const id = route.params.id
  if (!id) return
  loading.value = true
  try {
    const res = await getProductById(id)
    product.value = res.data || res
  } catch {
    product.value = null
  } finally {
    loading.value = false
  }
}

async function handleAddToCart() {
  if (!product.value) return
  adding.value = true
  try {
    await addToCart({
      productId: product.value.id,
      productName: product.value.productName,
      productImage: product.value.imageUrl,
      productPrice: product.value.price,
      quantity: quantity.value
    })
    ElMessage.success('已加入购物车')
  } catch {
    ElMessage.error('加入购物车失败')
  } finally {
    adding.value = false
  }
}

onMounted(() => { loadProduct() })
</script>

<style scoped>
.product-detail {
  display: flex;
  gap: 48px;
  padding: 20px 0;
}

.product-image {
  flex-shrink: 0;
  width: 480px;
}

.product-info {
  flex: 1;
  min-width: 0;
}

.product-name {
  font-size: 24px;
  font-weight: 600;
  color: #303133;
  margin: 0 0 8px 0;
}

.product-price {
  font-size: 28px;
  font-weight: 700;
  color: #f56c6c;
  margin-bottom: 16px;
}

.product-desc {
  font-size: 14px;
  color: #606266;
  line-height: 1.6;
  margin-bottom: 24px;
  white-space: pre-wrap;
}

.product-actions {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.quantity-selector {
  display: flex;
  align-items: center;
  gap: 8px;
}

.quantity-selector .label {
  font-size: 14px;
  color: #606266;
}

.image-placeholder {
  width: 100%;
  height: 400px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  border-radius: 8px;
  color: #c0c4cc;
}
</style>
