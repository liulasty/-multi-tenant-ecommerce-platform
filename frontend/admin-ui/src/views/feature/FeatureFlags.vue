<template>
  <div class="feature-flags">
    <div class="page-header flex-between">
      <div>
        <h2>功能开关</h2>
        <p class="subtitle">租户: {{ tenantId }}</p>
      </div>
      <el-button @click="goBack">
        <el-icon><Back /></el-icon>返回租户列表
      </el-button>
    </div>

    <el-card shadow="never" v-loading="loading">
      <template v-if="!loading">
        <el-alert
          title="功能开关说明"
          type="info"
          :closable="false"
          show-icon
          description="开启或关闭当前租户的各项功能特性。关闭后，该租户将无法使用对应功能。"
          class="mb-20"
        />

        <el-table :data="flags" stripe style="width: 100%" empty-text="暂无功能开关配置">
          <el-table-column label="功能标识" prop="featureKey" width="180">
            <template #default="{ row }">
              <el-tag>{{ row.featureKey }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="功能名称" width="160">
            <template #default="{ row }">
              {{ getFeatureLabel(row.featureKey) }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <el-switch
                :model-value="row.enabled"
                active-text="开启"
                inactive-text="关闭"
                @change="(val) => handleToggle(row, val)"
              />
            </template>
          </el-table-column>
          <el-table-column label="说明">
            <template #default="{ row }">
              {{ getFeatureDescription(row.featureKey) }}
            </template>
          </el-table-column>
        </el-table>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getFlags, updateFlag } from '../../api/feature'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const flags = ref([])

const tenantId = route.params.tenantId

const featureMeta = {
  'seckill': { label: '秒杀功能', description: '允许租户使用秒杀活动功能，包括创建秒杀商品、设置秒杀时间等' },
  'es_search': { label: 'ES搜索引擎', description: '启用Elasticsearch搜索引擎，提供更高效的商品搜索能力' },
  'mq_async': { label: 'MQ异步消息', description: '启用消息队列异步处理，提升系统响应速度和吞吐量' }
}

function getFeatureLabel(key) {
  return featureMeta[key]?.label || key
}

function getFeatureDescription(key) {
  return featureMeta[key]?.description || ''
}

async function loadFlags() {
  loading.value = true
  try {
    const res = await getFlags(tenantId)
    const data = res.data || res
    const list = data.list || data.records || data
    if (Array.isArray(list)) {
      flags.value = list.map(item => ({
        featureKey: item.featureKey || item.feature_key,
        enabled: item.enabled || item.status === 'ENABLED' || item.enabled === true
      }))
    } else {
      // Initialize default flags if API returns empty
      flags.value = [
        { featureKey: 'seckill', enabled: false },
        { featureKey: 'es_search', enabled: false },
        { featureKey: 'mq_async', enabled: false }
      ]
    }
  } catch {
    // Initialize default flags on error
    flags.value = [
      { featureKey: 'seckill', enabled: false },
      { featureKey: 'es_search', enabled: false },
      { featureKey: 'mq_async', enabled: false }
    ]
  } finally {
    loading.value = false
  }
}

async function handleToggle(row, val) {
  try {
    await updateFlag(tenantId, {
      featureKey: row.featureKey,
      enabled: val
    })
    row.enabled = val
    ElMessage.success(`${getFeatureLabel(row.featureKey)}已${val ? '开启' : '关闭'}`)
  } catch (err) {
    console.error('Update feature flag failed:', err)
    // Revert on failure
    row.enabled = !val
  }
}

function goBack() {
  router.push('/tenants')
}

onMounted(() => {
  loadFlags()
})
</script>

<style scoped>
.feature-flags {
  max-width: 1000px;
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

.mb-20 {
  margin-bottom: 20px;
}
</style>
