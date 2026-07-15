<template>
  <div>
    <div class="page-header" style="display: flex; justify-content: space-between; align-items: center">
      <div>
        <h2>购物车</h2>
        <p>管理您的购物车商品</p>
      </div>
      <div style="display: flex; gap: 12px; align-items: center">
        <el-checkbox
          v-model="allSelected"
          :indeterminate="partialSelected"
          :disabled="cartItems.length === 0"
          @change="handleSelectAll"
        >
          全选
        </el-checkbox>
        <el-button text type="danger" :disabled="cartItems.length === 0" @click="handleClear">
          清空购物车
        </el-button>
      </div>
    </div>

    <el-card shadow="never" v-loading="loading">
      <div v-if="cartItems.length === 0" style="text-align: center; padding: 60px 0">
        <el-empty description="购物车是空的" :image-size="120">
          <el-button type="primary" @click="$router.push('/products')">去选购商品</el-button>
        </el-empty>
      </div>

      <div v-else class="cart-list">
        <div v-for="item in cartItems" :key="item.productId" class="cart-item">
          <el-checkbox
            :model-value="item.selected"
            @change="(val) => handleToggleSelect(item.productId, val)"
          />
          <div class="item-image">
            <el-image
              :src="item.productImage || '/placeholder.png'"
              :alt="item.productName"
              style="width: 80px; height: 80px; object-fit: cover; border-radius: 4px"
            >
              <template #error>
                <div class="image-placeholder">
                  <el-icon :size="24"><Picture /></el-icon>
                </div>
              </template>
            </el-image>
          </div>
          <div class="item-info">
            <div class="item-name">{{ item.productName }}</div>
            <div class="item-price">¥{{ item.productPrice?.toFixed(2) }}</div>
          </div>
          <div class="item-quantity">
            <el-input-number
              :model-value="item.quantity"
              :min="1"
              :max="99"
              size="small"
              @change="(val) => handleQuantityChange(item.productId, val)"
            />
          </div>
          <div class="item-subtotal">
            ¥{{ ((item.productPrice || 0) * (item.quantity || 0)).toFixed(2) }}
          </div>
          <el-button
            text
            type="danger"
            :icon="Delete"
            size="small"
            @click="handleRemove(item.productId)"
          />
        </div>
      </div>

      <div v-if="cartItems.length > 0" class="cart-footer">
        <div class="summary">
          <span>已选 <strong>{{ selectedCount }}</strong> 件</span>
          <span class="total-label">合计: </span>
          <span class="total-amount">¥{{ totalAmount.toFixed(2) }}</span>
        </div>
        <el-button type="primary" size="large" style="width: 180px" @click="handleCheckout">
          去结算
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Picture } from '@element-plus/icons-vue'
import {
  getCartItems, updateCartItem, removeCartItem,
  toggleSelect, selectAll, clearCart
} from '../../api/cart'
import { createOrder } from '../../api/order'

const router = useRouter()
const loading = ref(false)
const cartItems = ref([])

const allSelected = computed(() =>
  cartItems.value.length > 0 && cartItems.value.every(item => item.selected)
)
const partialSelected = computed(() =>
  cartItems.value.some(item => item.selected) && !allSelected.value
)
const selectedItems = computed(() =>
  cartItems.value.filter(item => item.selected)
)
const selectedCount = computed(() =>
  selectedItems.value.reduce((sum, item) => sum + (item.quantity || 0), 0)
)
const totalAmount = computed(() =>
  selectedItems.value.reduce((sum, item) =>
    sum + (item.productPrice || 0) * (item.quantity || 0), 0
  )
)

async function loadCart() {
  loading.value = true
  try {
    const res = await getCartItems()
    const items = res.data || res || []
    cartItems.value = (Array.isArray(items) ? items : []).map(item => ({
      ...item,
      selected: item.selected !== false
    }))
  } catch {
    cartItems.value = []
  } finally {
    loading.value = false
  }
}

async function handleQuantityChange(productId, quantity) {
  try {
    await updateCartItem(productId, { quantity })
    const item = cartItems.value.find(i => i.productId === productId)
    if (item) item.quantity = quantity
  } catch { /* ignore */ }
}

async function handleToggleSelect(productId, selected) {
  try {
    await toggleSelect(productId, selected)
    const item = cartItems.value.find(i => i.productId === productId)
    if (item) item.selected = selected
  } catch { /* ignore */ }
}

async function handleSelectAll(selected) {
  try {
    await selectAll(selected)
    cartItems.value.forEach(item => { item.selected = selected })
  } catch { /* ignore */ }
}

async function handleRemove(productId) {
  try {
    await removeCartItem(productId)
    cartItems.value = cartItems.value.filter(i => i.productId !== productId)
    ElMessage.success('已移除')
  } catch { /* ignore */ }
}

async function handleClear() {
  try {
    await ElMessageBox.confirm('确定要清空购物车吗？', '确认', {
      type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消'
    })
    await clearCart()
    cartItems.value = []
    ElMessage.success('购物车已清空')
  } catch { /* ignore */ }
}

async function handleCheckout() {
  const items = selectedItems.value
  if (items.length === 0) {
    ElMessage.warning('请先选择商品')
    return
  }
  try {
    const orderItems = items.map(item => ({
      productId: item.productId,
      productName: item.productName,
      productImage: item.productImage,
      price: item.productPrice,
      quantity: item.quantity
    }))
    const res = await createOrder({ items: orderItems })
    const orderNo = res.data?.orderNo
    if (orderNo) {
      ElMessage.success('下单成功')
      router.push(`/orders/${orderNo}`)
    } else {
      ElMessage.success('下单成功')
      router.push('/orders')
    }
  } catch { /* ignore */ }
}

onMounted(() => { loadCart() })
</script>

<style scoped>
.cart-list { display: flex; flex-direction: column; gap: 0; }
.cart-item {
  display: flex; align-items: center; gap: 16px;
  padding: 16px 0; border-bottom: 1px solid #ebeef5;
}
.cart-item:last-child { border-bottom: none; }
.item-info { flex: 1; min-width: 0; }
.item-name { font-weight: 500; margin-bottom: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.item-price { color: #909399; font-size: 13px; }
.item-subtotal { font-weight: 600; color: #f56c6c; min-width: 80px; text-align: right; }
.cart-footer {
  display: flex; justify-content: flex-end; align-items: center;
  gap: 24px; padding-top: 20px; border-top: 1px solid #dcdfe6;
}
.summary { font-size: 14px; }
.total-label { margin-left: 8px; }
.total-amount { font-size: 22px; font-weight: 700; color: #f56c6c; }
.image-placeholder {
  width: 80px; height: 80px; display: flex; align-items: center;
  justify-content: center; background: #f5f7fa; border-radius: 4px; color: #c0c4cc;
}
</style>
