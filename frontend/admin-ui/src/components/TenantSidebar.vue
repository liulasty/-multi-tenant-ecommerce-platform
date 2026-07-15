<template>
  <div class="tenant-sidebar" v-if="tenantId">
    <el-divider content-position="left">租户操作</el-divider>
    <el-menu
      :default-active="activeMenu"
      class="tenant-sub-menu"
      router
      @select="handleSelect"
    >
      <el-menu-item :index="`/tenants/${tenantId}/datasource`">
        <el-icon><DataAnalysis /></el-icon>
        <span>数据源配置</span>
      </el-menu-item>
      <el-menu-item :index="`/tenants/${tenantId}/features`">
        <el-icon><Setting /></el-icon>
        <span>功能开关</span>
      </el-menu-item>
      <el-menu-item :index="`/tenants/${tenantId}/monitor`">
        <el-icon><Monitor /></el-icon>
        <span>监控信息</span>
      </el-menu-item>
    </el-menu>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const tenantId = computed(() => route.params.tenantId)

const activeMenu = computed(() => route.path)

function handleSelect(index) {
  // handled by router
}
</script>

<style scoped>
.tenant-sidebar {
  margin-top: 10px;
}

.tenant-sub-menu {
  border-right: none;
}
</style>
