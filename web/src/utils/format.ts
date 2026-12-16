import dayjs from 'dayjs'

export function formatTime(value?: string) {
  if (!value) return ''
  const t = dayjs(value)
  const now = dayjs()
  if (t.isSame(now, 'day')) return t.format('HH:mm')
  if (t.isSame(now.subtract(1, 'day'), 'day')) return '昨天'
  if (t.isSame(now, 'year')) return t.format('MM-DD')
  return t.format('YYYY-MM-DD')
}

export function formatFullTime(value?: string) {
  if (!value) return ''
  return dayjs(value).format('YYYY-MM-DD HH:mm')
}

export function formatMessageTime(value?: string) {
  if (!value) return ''
  return dayjs(value).format('HH:mm')
}

export function dayLabel(value?: string) {
  if (!value) return ''
  const t = dayjs(value)
  const now = dayjs()
  if (t.isSame(now, 'day')) return '今天'
  if (t.isSame(now.subtract(1, 'day'), 'day')) return '昨天'
  return t.format('M月D日')
}

const palette = [
  ['#6366f1', '#8b5cf6'],
  ['#0ea5e9', '#06b6d4'],
  ['#f59e0b', '#f97316'],
  ['#10b981', '#22c55e'],
  ['#ec4899', '#f43f5e'],
  ['#8b5cf6', '#d946ef'],
  ['#14b8a6', '#0ea5e9'],
  ['#ef4444', '#f97316']
]

export function avatarColor(seed: number | string) {
  const n =
    typeof seed === 'number'
      ? seed
      : Array.from(String(seed)).reduce((acc, ch) => acc + ch.charCodeAt(0), 0)
  const [a, b] = palette[Math.abs(n) % palette.length]
  return `linear-gradient(135deg, ${a}, ${b})`
}

export function initials(name?: string) {
  if (!name) return '?'
  const trimmed = name.trim()
  if (!trimmed) return '?'
  return /[\u4e00-\u9fa5]/.test(trimmed) ? trimmed.slice(-2) : trimmed.slice(0, 2).toUpperCase()
}

export function groupLabel(group?: string) {
  if (group === 'test') return '测试用户'
  if (group === 'trial') return '尝鲜用户'
  if (group === 'formal') return '正式用户'
  return group || '未分组'
}

export function roleLabel(role?: string) {
  if (role === 'super_admin') return '超级管理员'
  if (role === 'admin') return '管理员'
  return '普通用户'
}
export function avatarTextRows(value?: string, max = 9) {
  const chars = Array.from((value || '').trim()).slice(0, max)
  if (!chars.length) return [] as string[]
  const rowCount = chars.length <= 3 ? 1 : chars.length <= 6 ? 2 : 3
  const perRow = Math.ceil(chars.length / rowCount)
  const rows: string[] = []
  for (let i = 0; i < chars.length; i += perRow) {
    rows.push(chars.slice(i, i + perRow).join(''))
  }
  return rows
}
