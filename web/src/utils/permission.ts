import { useAuthStore } from '../stores/auth'

export function can(permission?: string | string[]): boolean {
  if (!permission) return true
  const auth = useAuthStore()
  if (auth.user?.role === 'super_admin' || auth.user?.is_super) return true
  const list = Array.isArray(permission) ? permission : [permission]
  if (!list.length) return true
  const owned = auth.user?.permissions || []
  return list.some((key) => owned.includes(key))
}

export function canAll(permission?: string | string[]): boolean {
  if (!permission) return true
  const auth = useAuthStore()
  if (auth.user?.role === 'super_admin' || auth.user?.is_super) return true
  const list = Array.isArray(permission) ? permission : [permission]
  if (!list.length) return true
  const owned = auth.user?.permissions || []
  return list.every((key) => owned.includes(key))
}
