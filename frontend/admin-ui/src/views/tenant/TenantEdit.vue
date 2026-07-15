<template>
  <div class="tenant-form-page">
    <div class="page-header">
      <h2>编辑租户</h2>
    </div>

    <el-card shadow="never" v-loading="loading">
      <el-form
        v-if="!loading"
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="120px"
        style="max-width: 700px"
      >
        <el-form-item label="租户ID" prop="tenantId">
          <el-input v-model="form.tenantId" disabled />
        </el-form-item>
        <el-form-item label="租户名称" prop="tenantName">
          <el-input v-model="form.tenantName" placeholder="请输入租户名称" />
        </el-form-item>
        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" placeholder="请输入联系人姓名" />
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="联系邮箱" prop="contactEmail">
          <el-input v-model="form.contactEmail" placeholder="请输入联系邮箱" />
        </el-form-item>
        <el-form-item label="过期时间" prop="expireTime">
          <el-date-picker
            v-model="form.expireTime"
            type="datetime"
            placeholder="选择过期时间"
            style="width: 100%"
            value-format="YYYY-MM-DDTHH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="最大用户数" prop="maxUserCount">
          <el-input-number
            v-model="form.maxUserCount"
            :min="1"
            :max="999999"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="3"
            placeholder="请输入备注信息"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            {{ submitting ? '保存中...' : '保存' }}
          </el-button>
          <el-button @click="goBack">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getTenant, updateTenant } from '../../api/tenant'

const route = useRoute()
const router = useRouter()
const formRef = ref(null)
const loading = ref(false)
const submitting = ref(false)

const form = reactive({
  tenantId: '',
  tenantName: '',
  contactName: '',
  contactPhone: '',
  contactEmail: '',
  expireTime: '',
  maxUserCount: 100,
  remark: ''
})

const rules = {
  tenantName: [
    { required: true, message: '请输入租户名称', trigger: 'blur' }
  ],
  contactName: [
    { required: true, message: '请输入联系人姓名', trigger: 'blur' }
  ],
  contactEmail: [
    { type: 'email', message: '请输入正确的邮箱格式', trigger: 'blur' }
  ]
}

async function loadTenant() {
  const id = route.params.id
  if (!id) {
    ElMessage.error('缺少租户ID')
    router.push('/tenants')
    return
  }
  loading.value = true
  try {
    const res = await getTenant(id)
    const data = res.data || res
    Object.assign(form, {
      tenantId: data.tenantId || '',
      tenantName: data.tenantName || '',
      contactName: data.contactName || '',
      contactPhone: data.contactPhone || '',
      contactEmail: data.contactEmail || '',
      expireTime: data.expireTime || '',
      maxUserCount: data.maxUserCount ?? 100,
      remark: data.remark || ''
    })
  } catch (err) {
    console.error('Failed to load tenant:', err)
  } finally {
    loading.value = false
  }
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  submitting.value = true
  try {
    await updateTenant(form.tenantId, { ...form })
    ElMessage.success('租户信息已更新')
    router.push('/tenants')
  } catch (err) {
    console.error('Update tenant failed:', err)
  } finally {
    submitting.value = false
  }
}

function goBack() {
  router.push('/tenants')
}

onMounted(() => {
  loadTenant()
})
</script>

<style scoped>
.tenant-form-page {
  max-width: 900px;
}

.page-header {
  margin-bottom: 20px;
}

.page-header h2 {
  margin: 0;
  font-size: 22px;
  color: #303133;
}
</style>
