<template>
  <div class="login-container">
    <div class="login-card">
      <div class="login-header">
        <el-icon :size="36" color="#409eff"><ShoppingCart /></el-icon>
        <h2>商户管理后台</h2>
        <p>请登录您的商户账号</p>
      </div>
      <el-form
        ref="formRef"
        :model="loginForm"
        :rules="rules"
        label-position="top"
        size="large"
        @keyup.enter="handleLogin"
      >
        <el-form-item label="商户ID" prop="tenantId">
          <el-input
            v-model="loginForm.tenantId"
            placeholder="请输入商户ID"
            :prefix-icon="OfficeBuilding"
          />
        </el-form-item>
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="loginForm.username"
            placeholder="请输入用户名"
            :prefix-icon="User"
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="loginForm.password"
            type="password"
            placeholder="请输入密码"
            show-password
            :prefix-icon="Lock"
          />
        </el-form-item>
        <el-form-item>
          <el-button
            type="primary"
            size="large"
            style="width: 100%"
            :loading="loading"
            @click="handleLogin"
          >
            {{ loading ? '登录中...' : '登 录' }}
          </el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, OfficeBuilding } from '@element-plus/icons-vue'
import { login } from '../../api/auth'
import { useAuthStore } from '../../stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const formRef = ref(null)
const loading = ref(false)

const loginForm = reactive({
  tenantId: '',
  username: '',
  password: ''
})

const rules = {
  tenantId: [
    { required: true, message: '请输入商户ID', trigger: 'blur' }
  ],
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' }
  ]
}

async function handleLogin() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  // Store tenantId before login so the request interceptor can set X-Tenant-Id header
  localStorage.setItem('merchant_tenantId', loginForm.tenantId)
  authStore.saveLogin('', null, loginForm.tenantId)
  authStore.initFromStorage()

  loading.value = true
  try {
    const res = await login({
      username: loginForm.username,
      password: loginForm.password
    })
    authStore.saveLogin(res.data?.token || res.token, res.data?.userInfo || res.userInfo, loginForm.tenantId)
    ElMessage.success('登录成功')
    router.push('/dashboard')
  } catch (err) {
    // Error handled by interceptor
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-container {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.login-card {
  width: 420px;
  padding: 40px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.15);
}

.login-header {
  text-align: center;
  margin-bottom: 32px;
}

.login-header h2 {
  margin-top: 12px;
  font-size: 24px;
  color: #303133;
}

.login-header p {
  margin-top: 8px;
  color: #909399;
  font-size: 14px;
}
</style>
