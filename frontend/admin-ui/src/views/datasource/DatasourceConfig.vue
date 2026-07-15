<template>
  <div class="datasource-config">
    <div class="page-header flex-between">
      <div>
        <h2>数据源配置</h2>
        <p class="subtitle">租户: {{ tenantId }}</p>
      </div>
      <el-button @click="goBack">
        <el-icon><Back /></el-icon>返回租户列表
      </el-button>
    </div>

    <el-card shadow="never" v-loading="loading">
      <el-form
        v-if="!loading"
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="140px"
        style="max-width: 700px"
      >
        <el-form-item label="数据库URL" prop="dbUrl">
          <el-input
            v-model="form.dbUrl"
            placeholder="jdbc:mysql://localhost:3306/tenant_db?useSSL=false"
          />
        </el-form-item>
        <el-form-item label="用户名" prop="dbUsername">
          <el-input v-model="form.dbUsername" placeholder="请输入数据库用户名" />
        </el-form-item>
        <el-form-item label="密码" prop="dbPassword">
          <el-input
            v-model="form.dbPassword"
            type="password"
            show-password
            placeholder="请输入数据库密码"
          />
        </el-form-item>
        <el-form-item label="驱动类" prop="driverClassName">
          <el-select v-model="form.driverClassName" style="width: 100%">
            <el-option label="MySQL 8.x" value="com.mysql.cj.jdbc.Driver" />
            <el-option label="MySQL 5.x" value="com.mysql.jdbc.Driver" />
            <el-option label="PostgreSQL" value="org.postgresql.Driver" />
            <el-option label="H2" value="org.h2.Driver" />
          </el-select>
        </el-form-item>
        <el-form-item label="最大连接数" prop="maxPoolSize">
          <el-input-number
            v-model="form.maxPoolSize"
            :min="1"
            :max="200"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">
            {{ saving ? '保存中...' : '保存配置' }}
          </el-button>
          <el-button :loading="validating" @click="handleValidate">
            {{ validating ? '验证中...' : '测试连接' }}
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getConfig, updateConfig, validateConnection } from '../../api/datasource'

const route = useRoute()
const router = useRouter()
const formRef = ref(null)
const loading = ref(false)
const saving = ref(false)
const validating = ref(false)

const tenantId = route.params.tenantId

const form = reactive({
  dbUrl: '',
  dbUsername: '',
  dbPassword: '',
  driverClassName: 'com.mysql.cj.jdbc.Driver',
  maxPoolSize: 10
})

const rules = {
  dbUrl: [
    { required: true, message: '请输入数据库URL', trigger: 'blur' }
  ],
  dbUsername: [
    { required: true, message: '请输入数据库用户名', trigger: 'blur' }
  ],
  driverClassName: [
    { required: true, message: '请选择驱动类', trigger: 'change' }
  ]
}

async function loadConfig() {
  loading.value = true
  try {
    const res = await getConfig(tenantId)
    const data = res.data || res
    if (data) {
      form.dbUrl = data.dbUrl || ''
      form.dbUsername = data.dbUsername || ''
      form.dbPassword = data.dbPassword || ''
      form.driverClassName = data.driverClassName || 'com.mysql.cj.jdbc.Driver'
      form.maxPoolSize = data.maxPoolSize ?? 10
    }
  } catch {
    // API might return error if config doesn't exist yet — that's OK
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  try {
    await updateConfig(tenantId, { ...form })
    ElMessage.success('数据源配置已保存')
  } catch (err) {
    console.error('Save datasource config failed:', err)
  } finally {
    saving.value = false
  }
}

async function handleValidate() {
  validating.value = true
  try {
    await validateConnection(tenantId)
    ElMessage.success('数据库连接测试成功')
  } catch (err) {
    console.error('Validate connection failed:', err)
  } finally {
    validating.value = false
  }
}

function goBack() {
  router.push('/tenants')
}

onMounted(() => {
  loadConfig()
})
</script>

<style scoped>
.datasource-config {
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

.subtitle {
  margin: 5px 0 0;
  color: #909399;
  font-size: 14px;
}
</style>
