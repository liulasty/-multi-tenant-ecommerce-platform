import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export const useAuthStore = defineStore('auth', () => {
  const token = ref('')
  const userInfo = ref(null)

  function initFromStorage() {
    const savedToken = localStorage.getItem('admin_token')
    const savedUser = localStorage.getItem('admin_user')
    if (savedToken) {
      token.value = savedToken
      try {
        // Try to parse JWT payload for basic user info
        const parts = savedToken.split('.')
        if (parts.length === 3) {
          const payload = JSON.parse(atob(parts[1]))
          userInfo.value = {
            username: payload.sub || payload.username || 'Admin',
            ...payload
          }
        }
      } catch {
        // If JWT decode fails, use saved user info
      }
      if (savedUser && !userInfo.value) {
        try {
          userInfo.value = JSON.parse(savedUser)
        } catch {
          userInfo.value = { username: 'Admin' }
        }
      }
    }
  }

  function setAuth(tokenValue, user = null) {
    token.value = tokenValue
    userInfo.value = user
    localStorage.setItem('admin_token', tokenValue)
    if (user) {
      localStorage.setItem('admin_user', JSON.stringify(user))
    }
  }

  function login(loginToken, user = null) {
    setAuth(loginToken, user)
  }

  function logout() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('admin_token')
    localStorage.removeItem('admin_user')
  }

  const isAuthenticated = computed(() => !!token.value)

  return {
    token,
    userInfo,
    initFromStorage,
    setAuth,
    login,
    logout,
    isAuthenticated
  }
})
