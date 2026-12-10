export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export class ApiError extends Error {
  status: number
  constructor(message: string, status = 0) {
    super(message)
    this.status = status
  }
}

export interface MMUser {
  uid: number
  username: string
  nickname: string
  avatar: string
  bio: string
  real_name: string
  phone: string
  email: string
  signature: string
  role: string
  user_group: string
  status: number
  created_at: string
}

export interface Profile {
  uid: number
  real_name: string
  push_group: string
  status: number
}

export interface AdminProfile extends Profile {
  created_at?: string
  updated_at?: string
}

export interface AuthResult {
  token: string
  user: MMUser
}

export interface AssetRow {
  id: number
  asset_date: string
  total_asset: number
  cash: number
  stock_value: number
  daily_profit: number
  daily_rate: number
  weekly_profit: number
  monthly_profit: number
  net_value: number
  shanghai_change?: number | null
}

export interface NetValueRow {
  id: number
  value_date: string
  net_value: number
  total_asset: number
  total_shares: number
  transfer_in: number
  transfer_out: number
  daily_change: number
}

export interface TransferRow {
  id: number
  from_uid: number
  to_uid: number
  amount: number
  transfer_type: string
  transfer_date: string
  notes: string
  product_name: string
  confirmed: number
  confirmed_by_from: number
  confirmed_by_to: number
  created_at: string
  confirmed_at?: string | null
}

export interface StockRow {
  id: number
  stock_code: string
  stock_name: string
  current_price: number
  prev_close: number
  open_price: number
  high_price: number
  low_price: number
  change_percent: number
  change_amount: number
  volume: number
  amount: number
  last_update: string
}

export interface MyStockRow {
  id: number
  stock_code: string
  stock_name: string
  total_shares: number
  avg_cost: number
  total_cost: number
  is_watchlist: number
  current_price: number | null
  change_percent: number | null
}

export interface IndexRow {
  id: number
  index_date: string
  shanghai_index: number
  shanghai_change: number
  shenzhen_index: number
  shenzhen_change: number
  chinext_index: number
  chinext_change: number
}

export interface NotificationRow {
  id: number
  uid: number
  type: string
  title: string
  content: string
  link: string
  product_name: string
  is_read: number
  created_at: string
}

export interface ProductRow {
  id: number
  product_type: string
  name: string
  dividend_method: string
  dividend_ratio: number
  status: number
  can_disable: number
  remark: string
  sort_order: number
  owned: number
  user_product_id: number
}

export interface NoteRow {
  id: number
  stock_code: string
  stock_name: string
  title: string
  content: string
  tags: string
  status: number
  created_at: string
  updated_at: string
}

export interface AppVersionRow {
  id: number
  version: string
  version_code: number
  platform: string
  file_path: string
  file_size: number
  update_log: string
  is_force: number
  status: number
  created_at: string
}

export interface FeedbackRow {
  id: number
  uid: number
  title: string
  content: string
  type: string
  status: string
  admin_reply: string
  replied_at: string | null
  created_at: string
}

export interface Overview {
  latest_asset: AssetRow | null
  latest_net: NetValueRow | null
  indices: IndexRow | null
  unread: number
  notifications: NotificationRow[]
  my_stocks: MyStockRow[]
}

export interface Paged<T> {
  list: T[]
  total: number
  page: number
  size: number
}

const BASE = (import.meta.env.VITE_API_BASE || '').replace(/\/$/, '')
const TOKEN_KEY = 'mm888_token'

let token = localStorage.getItem(TOKEN_KEY) || ''

export function setToken(value: string) {
  token = value
  if (value) localStorage.setItem(TOKEN_KEY, value)
  else localStorage.removeItem(TOKEN_KEY)
}

export function getToken() {
  return token
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const controller = new AbortController()
  const timer = window.setTimeout(() => controller.abort(), 12000)
  try {
    const response = await fetch(`${BASE}${path}`, {
      ...init,
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(init.headers || {}),
      },
    })
    const body = (await response.json().catch(() => null)) as ApiResponse<T> | null
    if (!response.ok || !body || body.code !== 0) {
      throw new ApiError(body?.message || `HTTP ${response.status}`, response.status)
    }
    return body.data
  } finally {
    window.clearTimeout(timer)
  }
}

function query(params: Record<string, string | number | undefined>) {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') search.set(key, String(value))
  }
  const text = search.toString()
  return text ? `?${text}` : ''
}

export const api = {
  login(account: string, password: string) {
    return request<AuthResult>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ account, password }),
    })
  },
  me() {
    return request<{ user: MMUser; profile: Profile | null }>('/api/auth/me')
  },
  overview() {
    return request<Overview>('/api/overview')
  },
  dailyAssets(from = '', to = '') {
    return request<AssetRow[]>(`/api/assets/daily${query({ from, to })}`)
  },
  netValues(from = '', to = '') {
    return request<NetValueRow[]>(`/api/net-values${query({ from, to })}`)
  },
  transfers(page = 1, size = 20) {
    return request<Paged<TransferRow>>(`/api/transfers${query({ page, size })}`)
  },
  createTransfer(payload: { to_uid: number; amount: number; password: string; notes: string }) {
    return request<{ id: number }>('/api/transfers', { method: 'POST', body: JSON.stringify(payload) })
  },
  confirmTransfer(id: number) {
    return request<{ confirmed: boolean }>(`/api/transfers/${id}/confirm`, { method: 'POST' })
  },
  stocks() {
    return request<StockRow[]>('/api/stocks')
  },
  myStocks() {
    return request<MyStockRow[]>('/api/my/stocks')
  },
  addWatchlist(stockCode: string) {
    return request<{ ok: boolean }>('/api/my/watchlist', { method: 'POST', body: JSON.stringify({ stock_code: stockCode }) })
  },
  removeWatchlist(stockCode: string) {
    return request<{ ok: boolean }>(`/api/my/watchlist/${encodeURIComponent(stockCode)}`, { method: 'DELETE' })
  },
  indices() {
    return request<IndexRow[]>('/api/stocks/indices')
  },
  products() {
    return request<ProductRow[]>('/api/products')
  },
  notifications(page = 1, size = 30) {
    return request<Paged<NotificationRow> & { unread: number }>(`/api/notifications${query({ page, size })}`)
  },
  readNotification(id: number) {
    return request<{ ok: boolean }>(`/api/notifications/${id}/read`, { method: 'POST' })
  },
  readAllNotifications() {
    return request<{ ok: boolean }>('/api/notifications/read-all', { method: 'POST' })
  },
  notes(filters: { keyword?: string; stock_code?: string; tag?: string; drafts?: boolean } = {}) {
    return request<NoteRow[]>(`/api/trading-notes${query({ keyword: filters.keyword, stock_code: filters.stock_code, tag: filters.tag, drafts: filters.drafts ? 1 : undefined })}`)
  },
  createNote(payload: Partial<NoteRow>) {
    return request<{ id: number }>('/api/trading-notes', { method: 'POST', body: JSON.stringify(payload) })
  },
  updateNote(id: number, payload: Partial<NoteRow>) {
    return request<{ ok: boolean }>(`/api/trading-notes/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  deleteNote(id: number) {
    return request<{ ok: boolean }>(`/api/trading-notes/${id}`, { method: 'DELETE' })
  },
  latestApp(platform = 'android') {
    return request<AppVersionRow>(`/api/app/latest${query({ platform })}`)
  },
  feedback() {
    return request<FeedbackRow[]>('/api/feedback')
  },
  createFeedback(payload: { title: string; content: string; type: string }) {
    return request<{ id: number }>('/api/feedback', { method: 'POST', body: JSON.stringify(payload) })
  },
  adminOverview() {
    return request<Record<string, number>>('/api/admin/overview')
  },
  adminProfiles(page = 1, size = 50) {
    return request<Paged<AdminProfile>>(`/api/admin/profiles${query({ page, size })}`)
  },
  adminTransfers(page = 1, size = 50) {
    return request<Paged<TransferRow>>(`/api/admin/transfers${query({ page, size })}`)
  },
  adminConfirmTransfer(id: number) {
    return request<{ ok: boolean }>(`/api/admin/transfers/${id}/confirm`, { method: 'POST' })
  },
  adminNotifications(page = 1, size = 50) {
    return request<Paged<NotificationRow>>(`/api/admin/notifications${query({ page, size })}`)
  },
  adminCreateNotification(payload: { uid: number; type: string; title: string; content: string; link: string }) {
    return request<{ ok: boolean }>('/api/admin/notifications', { method: 'POST', body: JSON.stringify(payload) })
  },
  adminStocks() {
    return request<StockRow[]>('/api/admin/stocks')
  },
  adminAppVersions() {
    return request<AppVersionRow[]>('/api/admin/app-versions')
  },
  adminFeedback(page = 1, size = 50) {
    return request<Paged<FeedbackRow>>(`/api/admin/feedback${query({ page, size })}`)
  },
}
