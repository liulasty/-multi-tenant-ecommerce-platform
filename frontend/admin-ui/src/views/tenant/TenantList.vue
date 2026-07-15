<template>
  <div class="tenant-list">
    <div class="page-header flex-between">
      <h2>租户管理</h2>
      <el-button type="primary" @click="goToCreate">
        <el-icon><Plus /></el-icon>创建租户
      </el-button>
    </div>

    <el-card shadow="never" class="search-card">
      <el-form :model="searchForm" inline>
        <el-form-item label="租户名称">
          <el-input
            v-model="searchForm.tenantName"
            placeholder="请输入租户名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="租户ID">
          <el-input
            v-model="searchForm.tenantId"
            placeholder="请输入租户ID"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table
        :data="tenants"
        v-loading="loading"
        stripe
        style="width: 100%"
        empty-text="暂无数据"
      >
        <el-table-column prop="tenantId" label="租户ID" min-width="120" />
        <el-table-column prop="tenantName" label="租户名称" min-width="150" />
        <el-table-column prop="contactName" label="联系人" min-width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="[1, 'ENABLED', 'ACTIVE'].includes(row.status) ? 'success' : 'danger'" effect="dark" size="small">
              {{ [1, 'ENABLED', 'ACTIVE'].includes(row.status) ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="350" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="goToEdit(row)">
              <el-icon><Edit /></el-icon>编辑
            </el-button>
            <el-button type="success" link size="small" @click="goToDatasource(row)">
              <el-icon><DataAnalysis /></el-icon>数据源
            </el-button>
            <el-button type="warning" link size="small" @click="goToFeatures(row)">
              <el-icon><Setting /></el-icon>功能
            </el-button>
            <el-button type="info" link size="small" @click="goToMonitor(row)">
              <el-icon><Monitor /></el-icon>监控
            </el-button>
            <el-dropdown trigger="click" @command="(cmd) => handleMoreCommand(cmd, row)">
              <el-button link size="small" type="primary">
                更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    :command="[1, 'ENABLED', 'ACTIVE'].includes(row.status) ? 'disable' : 'enable'"
                  >
                    {{ [1, 'ENABLED', 'ACTIVE'].includes(row.status) ? '禁用' : '启用' }}
                  </el-dropdown-item>
                  <el-dropdown-item command="delete" divided>删除</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getTenants, enableTenant, disableTenant, deleteTenant } from '../../api/tenant'

const router = useRouter()
const loading = ref(false)
const tenants = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)

const searchForm = reactive({
  tenantName: '',
  tenantId: ''
})

function formatTime(time) {
  if (!time) return '-'
  const d = new Date(time)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

async function loadTenants() {
  loading.value = true
  try {
    const params = {
      pageNum: currentPage.value,
      pageSize: pageSize.value
    }
    if (searchForm.tenantName) params.tenantName = searchForm.tenantName
    if (searchForm.tenantId) params.tenantId = searchForm.tenantId

    const res = await getTenants(params)
    const data = res.data || res
    tenants.value = data.list || data.records || []
    total.value = data.total || 0
  } catch (err) {
    console.error('Failed to load tenants:', err)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  currentPage.value = 1
  loadTenants()
}

function handleReset() {
  searchForm.tenantName = ''
  searchForm.tenantId = ''
  currentPage.value = 1
  loadTenants()
}

function handleSizeChange(val) {
  pageSize.value = val
  loadTenants()
}

function handleCurrentChange(val) {
  currentPage.value = val
  loadTenants()
}

function goToCreate() {
  router.push('/tenants/create')
}

function goToEdit(row) {
  router.push(`/tenants/${row.tenantId || row.tenantId}/edit`)
}

function goToDatasource(row) {
  router.push(`/tenants/${row.tenantId || row.tenantId}/datasource`)
}

function goToFeatures(row) {
  router.push(`/tenants/${row.tenantId || row.tenantId}/features`)
}

function goToMonitor(row) {
  router.push(`/tenants/${row.tenantId || row.tenantId}/monitor`)
}

async function handleMoreCommand(cmd, row) {
  const id = row.tenantId
  if (cmd === 'enable') {
    try {
      await ElMessageBox.confirm('确定要启用该租户吗？', '确认', { type: 'info' })
      await enableTenant(id)
      ElMessage.success('租户已启用')
      await loadTenants()
    } catch {
      // cancelled
    }
  } else if (cmd === 'disable') {
    try {
      await ElMessageBox.confirm('禁用后该租户将无法正常使用，确定要禁用吗？', '确认', { type: 'warning' })
      await disableTenant(id)
      ElMessage.success('租户已禁用')
      await loadTenants()
    } catch {
      // cancelled
    }
  } else if (cmd === 'delete') {
    try {
      await ElMessageBox.confirm('确定要删除该租户吗？此操作不可恢复！', '警告', { type: 'warning', confirmButtonClass: 'el-button--danger' })
      await deleteTenant(id)
      ElMessage.success('租户已删除')
      await loadTenants()
    } catch {
      // cancelled
    }
  }
}

onMounted(() => {
  loadTenants()
})
</script>

<style scoped>
.tenant-list {
  max-width: 1400px;
}

.page-header {
  margin-bottom: 20px;
}

.page-header h2 {
  margin: 0;
  font-size: 22px;
  color: #303133;
}

.search-card {
  margin-bottom: 20px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}
</style>
