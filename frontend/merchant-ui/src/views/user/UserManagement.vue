<template>
  <div>
    <div class="page-header">
      <h2>用户管理</h2>
      <p>管理商户平台的用户账号</p>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="searchForm.username"
        placeholder="搜索用户名"
        clearable
        style="width: 180px"
        @clear="handleSearch"
      />
      <el-input
        v-model="searchForm.phone"
        placeholder="搜索手机号"
        clearable
        style="width: 180px"
        @clear="handleSearch"
      />
      <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      <div style="flex: 1" />
      <el-button type="primary" :icon="Plus" @click="showCreateDialog = true">创建用户</el-button>
    </div>

    <el-card shadow="never">
      <el-table
        :data="userList"
        v-loading="loading"
        stripe
        style="width: 100%"
        @row-click="handleRowClick"
        row-key="id"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div style="padding: 16px 40px">
              <el-descriptions :column="3" border size="small">
                <el-descriptions-item label="用户ID">{{ row.id }}</el-descriptions-item>
                <el-descriptions-item label="用户名">{{ row.username }}</el-descriptions-item>
                <el-descriptions-item label="昵称">{{ row.nickName || '-' }}</el-descriptions-item>
                <el-descriptions-item label="手机号">{{ row.phone || '-' }}</el-descriptions-item>
                <el-descriptions-item label="邮箱">{{ row.email || '-' }}</el-descriptions-item>
                <el-descriptions-item label="状态">
                  <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
                    {{ row.status === 1 ? '正常' : '禁用' }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="最后登录">{{ row.lastLoginTime || '-' }}</el-descriptions-item>
                <el-descriptions-item label="创建时间">{{ row.createTime || '-' }}</el-descriptions-item>
              </el-descriptions>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="username" label="用户名" width="140" />
        <el-table-column prop="nickName" label="昵称" width="140" />
        <el-table-column prop="phone" label="手机号" width="140" />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '正常' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="lastLoginTime" label="最后登录" width="160" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click.stop="handleEdit(row)">编辑</el-button>
            <el-button
              text
              :type="row.status === 1 ? 'warning' : 'success'"
              size="small"
              @click.stop="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '禁用' : '启用' }}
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
          @size-change="loadUsers"
          @current-change="loadUsers"
        />
      </div>
    </el-card>

    <!-- Edit User Dialog -->
    <el-dialog v-model="editDialogVisible" title="编辑用户" width="500px">
      <el-form :model="editForm" :rules="editRules" ref="editFormRef" label-width="100px">
        <el-form-item label="用户名">
          <el-input :model-value="editForm.username" disabled />
        </el-form-item>
        <el-form-item label="昵称" prop="nickName">
          <el-input v-model="editForm.nickName" placeholder="请输入昵称" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="editForm.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="editForm.email" placeholder="请输入邮箱" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSaveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- Create User Dialog -->
    <el-dialog v-model="showCreateDialog" title="创建用户" width="500px">
      <el-form :model="createForm" :rules="createRules" ref="createFormRef" label-width="100px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="createForm.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="createForm.password" type="password" placeholder="请输入密码" show-password />
        </el-form-item>
        <el-form-item label="昵称" prop="nickName">
          <el-input v-model="createForm.nickName" placeholder="请输入昵称" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="createForm.phone" placeholder="请输入手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="handleCreate">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { getUserPage, updateUser, updateUserStatus } from '../../api/user'
import { register } from '../../api/auth'

const loading = ref(false)
const userList = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const editDialogVisible = ref(false)
const saving = ref(false)
const editFormRef = ref(null)
const showCreateDialog = ref(false)
const creating = ref(false)
const createFormRef = ref(null)

const searchForm = reactive({
  username: '',
  phone: ''
})

const editForm = reactive({
  id: null,
  username: '',
  nickName: '',
  phone: '',
  email: ''
})

const editRules = {
  nickName: [
    { max: 50, message: '昵称长度不能超过50个字符', trigger: 'blur' }
  ],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }
  ],
  email: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
  ]
}

const createForm = reactive({
  username: '', password: '', nickName: '', phone: ''
})

const createRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, message: '密码至少 8 位', trigger: 'blur' }
  ]
}

async function loadUsers() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    if (searchForm.username) params.username = searchForm.username
    if (searchForm.phone) params.phone = searchForm.phone

    const res = await getUserPage(params)
    userList.value = res.data?.list || res.list || []
    total.value = res.data?.total || res.total || 0
  } catch {
    userList.value = []
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pageNum.value = 1
  loadUsers()
}

function handleReset() {
  searchForm.username = ''
  searchForm.phone = ''
  pageNum.value = 1
  loadUsers()
}

function handleRowClick(row) {
  // Toggle expand
  const table = document.querySelector('.el-table')
  if (table) {
    const event = new CustomEvent('expand-row', { detail: row })
    // Handled by el-table type="expand" - clicking anywhere toggles
  }
}

function handleEdit(row) {
  editForm.id = row.id
  editForm.username = row.username
  editForm.nickName = row.nickName || ''
  editForm.phone = row.phone || ''
  editForm.email = row.email || ''
  editDialogVisible.value = true
}

async function handleSaveEdit() {
  if (!editFormRef.value) return
  const valid = await editFormRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    await updateUser(editForm.id, {
      nickName: editForm.nickName,
      phone: editForm.phone,
      email: editForm.email
    })
    ElMessage.success('用户信息更新成功')
    editDialogVisible.value = false
    loadUsers()
  } catch { /* ignore */ }
  saving.value = false
}

async function handleToggleStatus(row) {
  const newStatus = row.status === 1 ? 0 : 1
  const actionText = newStatus === 0 ? '禁用' : '启用'
  try {
    await ElMessageBox.confirm(`确定要${actionText}用户 ${row.username} 吗？`, '确认操作', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await updateUserStatus(row.id, newStatus === 1 ? 'ACTIVE' : 'INACTIVE')
    ElMessage.success(`${actionText}成功`)
    loadUsers()
  } catch { /* ignore */ }
}

async function handleCreate() {
  if (!createFormRef.value) return
  const valid = await createFormRef.value.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await register({ ...createForm })
    ElMessage.success('用户创建成功')
    showCreateDialog.value = false
    loadUsers()
  } catch { /* ignore */ }
  creating.value = false
}

onMounted(() => {
  loadUsers()
})
</script>
