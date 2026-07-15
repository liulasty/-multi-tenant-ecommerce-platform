import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import router from '../router'

export const useAuthStore = defineStore('auth', () => {
  const token = ref('')
  const userInfo = ref(null)
  const tenantId = ref('')

  const isAuthenticated = computed(() => !!token.value)
  const currentTenantId = computed(() => tenantId.value)

  function saveLogin(newToken, newUserInfo, newTenantId) {
    token.value = newToken
    userInfo.value = newUserInfo
    tenantId.value = newTenantId
    localStorage.setItem('merchant_token', newToken)
    localStorage.setItem('merchant_userInfo', JSON.stringify(newUserInfo))
    localStorage.setItem('merchant_tenantId', newTenantId)
  }

  function logout() {
    token.value = ''
    userInfo.value = null
    tenantId.value = ''
    localStorage.removeItem('merchant_token')
    localStorage.removeItem('merchant_userInfo')
    localStorage.removeItem('merchant_tenantId')
    router.push('/login')
  }

  function initFromStorage() {
    const savedToken = localStorage.getItem('merchant_token')
    const savedUserInfo = localStorage.getItem('merchant_userInfo')
    const savedTenantId = localStorage.getItem('merchant_tenantId')
    if (savedToken) {
      token.value = savedToken
      tenantId.value = savedTenantId || ''
      if (savedUserInfo) {
        try {
          userInfo.value = JSON.parse(savedUserInfo)
        } catch {
          userInfo.value = null
        }
      }
    }
  }

  return {
    token,
    userInfo,
    tenantId,
    isAuthenticated,
    currentTenantId,
    saveLogin,
    logout,
    initFromStorage
  }
})
