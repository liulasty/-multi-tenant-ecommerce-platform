<template>
  <div>
    <div class="page-header">
      <h2>分类管理</h2>
      <p>管理商品分类结构</p>
    </div>

    <el-row :gutter="20">
      <el-col :span="10">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>分类树</span>
              <el-button type="primary" size="small" :icon="Plus" @click="handleAddRoot">添加根分类</el-button>
            </div>
          </template>
          <el-tree
            ref="treeRef"
            :data="treeData"
            :props="treeProps"
            node-key="id"
            highlight-current
            @node-click="handleNodeClick"
            :expand-on-click-node="true"
          >
            <template #default="{ node, data }">
              <span class="tree-node">
                <span>{{ data.categoryName }}</span>
                <span class="tree-actions">
                  <el-button text size="small" type="primary" @click.stop="handleAddChild(data)">添加子级</el-button>
                  <el-button text size="small" type="success" @click.stop="handleEdit(data)">编辑</el-button>
                  <el-popconfirm title="确定要删除该分类吗？" @confirm.stop="handleDelete(data)">
                    <template #reference>
                      <el-button text size="small" type="danger" @click.stop>删除</el-button>
                    </template>
                  </el-popconfirm>
                </span>
              </span>
            </template>
          </el-tree>
          <div v-if="treeData.length === 0 && !treeLoading" style="text-align: center; padding: 40px 0; color: #909399">
            暂无分类数据
          </div>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card shadow="never">
          <template #header>
            <span>{{ isEditing ? '编辑分类' : '添加分类' }}</span>
          </template>
          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-width="100px"
            label-position="right"
          >
            <el-form-item label="分类名称" prop="categoryName">
              <el-input v-model="form.categoryName" placeholder="请输入分类名称" />
            </el-form-item>
            <el-form-item label="上级分类" v-if="form.parentId">
              <el-input :model-value="parentName" disabled />
            </el-form-item>
            <el-form-item label="排序号" prop="sortOrder">
              <el-input-number v-model="form.sortOrder" :min="0" :max="9999" style="width: 200px" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="submitting" @click="handleSubmit">
                {{ isEditing ? '保存修改' : '添加' }}
              </el-button>
              <el-button @click="resetForm">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getCategoryTree, createCategory, updateCategory, deleteCategory } from '../../api/category'

const treeRef = ref(null)
const formRef = ref(null)
const treeLoading = ref(false)
const submitting = ref(false)
const treeData = ref([])
const isEditing = ref(false)
const editingId = ref(null)
const parentId = ref(null)
const parentName = ref('')

const treeProps = {
  children: 'children',
  label: 'categoryName'
}

const form = reactive({
  categoryName: '',
  parentId: null,
  sortOrder: 0
})

const rules = {
  categoryName: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { min: 1, max: 50, message: '分类名称长度在 1-50 个字符', trigger: 'blur' }
  ]
}

async function loadTree() {
  treeLoading.value = true
  try {
    const res = await getCategoryTree()
    treeData.value = res.data || res || []
  } catch {
    treeData.value = []
  } finally {
    treeLoading.value = false
  }
}

function handleNodeClick(data) {
  // Only used for tree highlight
}

function handleAddRoot() {
  isEditing.value = false
  editingId.value = null
  parentId.value = null
  parentName.value = ''
  form.categoryName = ''
  form.parentId = null
  form.sortOrder = 0
}

function handleAddChild(data) {
  isEditing.value = false
  editingId.value = null
  parentId.value = data.id
  parentName.value = data.categoryName
  form.categoryName = ''
  form.parentId = data.id
  form.sortOrder = 0
}

function handleEdit(data) {
  isEditing.value = true
  editingId.value = data.id
  parentId.value = data.parentId || null
  parentName.value = ''
  form.categoryName = data.categoryName
  form.parentId = data.parentId || null
  form.sortOrder = data.sortOrder || 0
}

function resetForm() {
  isEditing.value = false
  editingId.value = null
  parentId.value = null
  parentName.value = ''
  form.categoryName = ''
  form.parentId = null
  form.sortOrder = 0
  if (formRef.value) {
    formRef.value.resetFields()
  }
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const data = {
      categoryName: form.categoryName,
      parentId: form.parentId || null,
      sortOrder: form.sortOrder || 0
    }

    if (isEditing.value && editingId.value) {
      await updateCategory(editingId.value, data)
      ElMessage.success('分类更新成功')
    } else {
      await createCategory(data)
      ElMessage.success('分类创建成功')
    }
    resetForm()
    await loadTree()
  } catch { /* ignore */ }
  submitting.value = false
}

async function handleDelete(data) {
  try {
    await deleteCategory(data.id)
    ElMessage.success('分类删除成功')
    resetForm()
    await loadTree()
  } catch { /* ignore */ }
}

onMounted(() => {
  loadTree()
})
</script>

<style scoped>
.tree-node {
  flex: 1;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  padding-right: 8px;
}

.tree-actions {
  display: none;
  gap: 2px;
}

.tree-node:hover .tree-actions {
  display: inline-flex;
}
</style>
