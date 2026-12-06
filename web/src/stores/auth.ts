import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '../api'
import type { AuthResult, User } from '../api/types'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('mm_token') || '')
  const user = ref<User | null>(JSON.parse(localStorage.getItem('mm_user') || 'null'))
  const isLogged = computed(() => !!token.value && !!user.value)
  const isAdmin = computed(
    () => user.value?.role === 'admin' || user.value?.role === 'super_admin'
  )

  function persist() {
    if (token.value) localStorage.setItem('mm_token', token.value)
    else localStorage.removeItem('mm_token')
    if (user.value) localStorage.setItem('mm_user', JSON.stringify(user.value))
    else localStorage.removeItem('mm_user')
  }

  function applyAuth(res: AuthResult) {
    token.value = res.token
    user.value = res.user
    persist()
  }

  async function login(account: string, password: string) {
    const res = await authApi.login(account, password)
    applyAuth(res)
    return res
  }

  async function register(username: string, password: string, nickname: string) {
    const res = await authApi.register(username, password, nickname)
    applyAuth(res)
    return res
  }

  async function fetchMe() {
    if (!token.value) return null
    const res = await authApi.me()
    user.value = res.user
    persist()
    return res.user
  }

  async function updateProfile(payload: { nickname: string; avatar: string; bio: string }) {
    const res = await authApi.updateProfile(payload)
    user.value = res.user
    persist()
    return res.user
  }

  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // ignore
    }
    token.value = ''
    user.value = null
    persist()
  }

  return {
    token,
    user,
    isLogged,
    isAdmin,
    login,
    register,
    fetchMe,
    updateProfile,
    logout,
    applyAuth
  }
})