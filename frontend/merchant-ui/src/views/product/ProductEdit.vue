<template>
  <div>
    <div class="page-header">
      <h2>编辑商品</h2>
      <p>修改商品信息</p>
    </div>

    <el-card shadow="never" style="max-width: 800px" v-loading="loading">
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="120px"
        label-position="right"
        v-if="!loading"
      >
        <el-form-item label="商品名称" prop="productName">
          <el-input v-model="form.productName" placeholder="请输入商品名称" />
        </el-form-item>

        <el-form-item label="商品分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option
              v-for="cat in categories"
              :key="cat.id"
              :label="cat.categoryName"
              :value="cat.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="价格" prop="price">
          <el-input-number
            v-model="form.price"
            :precision="2"
            :min="0"
            :step="0.1"
            style="width: 200px"
          />
        </el-form-item>

        <el-form-item label="商品描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            placeholder="请输入商品描述"
          />
        </el-form-item>

        <el-form-item label="商品图片" prop="imageUrl">
          <el-input v-model="form.imageUrl" placeholder="请输入图片URL地址" />
        </el-form-item>

        <el-form-item label="标签" prop="tags">
          <el-select
            v-model="form.tags"
            multiple
            allow-create
            filterable
            default-first-option
            placeholder="请输入标签后回车"
            style="width: 100%"
          >
            <el-option
              v-for="tag in form.tags"
              :key="tag"
              :label="tag"
              :value="tag"
            />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
          <el-button @click="$router.push('/products')">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getProductById, updateProduct } from '../../api/product'
import { getCategoryTree } from '../../api/category'

const route = useRoute()
const router = useRouter()
const formRef = ref(null)
const loading = ref(true)
const submitting = ref(false)
const categories = ref([])

const form = reactive({
  productName: '',
  categoryId: null,
  price: 0,
  description: '',
  imageUrl: '',
  tags: []
})

const rules = {
  productName: [
    { required: true, message: '请输入商品名称', trigger: 'blur' }
  ],
  categoryId: [
    { required: true, message: '请选择商品分类', trigger: 'change' }
  ],
  price: [
    { required: true, message: '请输入商品价格', trigger: 'blur' }
  ]
}

async function loadProduct() {
  loading.value = true
  try {
    const id = route.params.id
    const res = await getProductById(id)
    const product = res.data || res
    form.productName = product.productName || ''
    form.categoryId = product.categoryId || null
    form.price = product.price || 0
    form.description = product.description || ''
    form.imageUrl = product.imageUrl || ''
    if (product.tags) {
      form.tags = typeof product.tags === 'string' ? product.tags.split(',').filter(Boolean) : (Array.isArray(product.tags) ? product.tags : [])
    }
  } catch {
    ElMessage.error('加载商品信息失败')
    router.push('/products')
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

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const id = route.params.id
    const submitData = { ...form }
    if (submitData.tags && Array.isArray(submitData.tags)) {
      submitData.tags = submitData.tags.join(',')
    }
    await updateProduct(id, submitData)
    ElMessage.success('商品更新成功')
    router.push('/products')
  } catch { /* ignore */ }
  submitting.value = false
}

onMounted(() => {
  loadCategories()
  loadProduct()
})
</script>
