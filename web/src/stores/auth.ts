import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '../api'
import type { AuthResult, User } from '../api/types'

export interface SavedAccount {
  uid: number
  username: string
  nickname: string
  avatar: string
  role: string
  user_group: string
  token: string
  user: User
  saved_at: number
}

function readAccounts(): SavedAccount[] {
  try {
    const raw = JSON.parse(localStorage.getItem('mm_accounts') || '[]')
    return Array.isArray(raw) ? raw : []
  } catch {
    return []
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('mm_token') || '')
  const user = ref<User | null>(JSON.parse(localStorage.getItem('mm_user') || 'null'))
  const accounts = ref<SavedAccount[]>(readAccounts())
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

  function persistAccounts() {
    localStorage.setItem('mm_accounts', JSON.stringify(accounts.value))
  }

  function upsertAccount(u: User, t: string) {
    const entry: SavedAccount = {
      uid: u.uid,
      username: u.username,
      nickname: u.nickname,
      avatar: u.avatar,
      role: u.role,
      user_group: u.user_group,
      token: t,
      user: u,
      saved_at: Date.now()
    }
    const idx = accounts.value.findIndex((a) => a.uid === u.uid)
    if (idx >= 0) accounts.value[idx] = entry
    else accounts.value.push(entry)
    persistAccounts()
  }

  function applyAuth(res: AuthResult) {
    token.value = res.token
    user.value = res.user
    persist()
    upsertAccount(res.user, res.token)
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
    if (token.value) upsertAccount(res.user, token.value)
    return res.user
  }

  async function updateProfile(payload: { nickname: string; avatar: string; bio: string }) {
    const res = await authApi.updateProfile(payload)
    user.value = res.user
    persist()
    if (token.value) upsertAccount(res.user, token.value)
    return res.user
  }

  async function switchAccount(uid: number) {
    const acc = accounts.value.find((a) => a.uid === uid)
    if (!acc || !acc.token) {
      throw new Error('该账号需要重新登录')
    }
    const prev = { token: token.value, user: user.value }
    token.value = acc.token
    user.value = acc.user
    persist()
    try {
      const res = await authApi.me()
      user.value = res.user
      persist()
      upsertAccount(res.user, acc.token)
      return res.user
    } catch (err) {
      token.value = prev.token
      user.value = prev.user
      persist()
      acc.token = ''
      persistAccounts()
      throw err
    }
  }

  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // ignore
    }
    const uid = user.value?.uid
    if (uid) {
      const acc = accounts.value.find((a) => a.uid === uid)
      if (acc) acc.token = ''
      persistAccounts()
    }
    token.value = ''
    user.value = null
    persist()
  }

  function forgetAccount(uid: number) {
    accounts.value = accounts.value.filter((a) => a.uid !== uid)
    persistAccounts()
  }

  return {
    token,
    user,
    accounts,
    isLogged,
    isAdmin,
    login,
    register,
    fetchMe,
    updateProfile,
    switchAccount,
    logout,
    forgetAccount,
    applyAuth
  }
})
