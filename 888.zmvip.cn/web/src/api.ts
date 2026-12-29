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

export interface StockSuggestion {
  code: string
  name: string
  market: string
  quote_id?: string
}

export interface StockQuote {
  code: string
  name: string
  current_price: number
  prev_close: number
  change_percent: number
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
  beijing_index: number
  beijing_change: number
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

export interface TTradingPlan {
  id: number
  stock_code: string
  stock_name: string
  start_date: string
  ratio: number
  base_price: number
  suggest_mode: 'direction' | 'grid' | string
  current_price: number
  buy_qty: number
  sell_qty: number
  fee_rate: number
  fee_rate_unit: string
  min_fee: number
  stamp_duty_rate: number
  transfer_fee_rate: number
  note: string
  status: number
  created_at: string
  updated_at: string
  last_trade_side: string
  last_trade_price: number
  last_trade_date: string
  position_qty: number
  avg_cost: number
  realized_profit: number
  unrealized_profit: number
  total_profit: number
  suggest_buy: number
  suggest_sell: number
  next_side: string
  next_price: number
}

export interface TTradingTrade {
  id: number
  plan_id: number
  trade_date: string
  side: 'buy' | 'sell' | 'dividend' | string
  price: number
  qty: number
  fee: number
  commission: number
  stamp_duty: number
  transfer_fee: number
  realized_profit: number
  note: string
  created_at: string
}

export interface TTradingDetail {
  plan: TTradingPlan
  trades: TTradingTrade[]
}

export interface AppVersionRow {
  id: number
  version: string
  version_code: number
  platform: string
  file_path: string
  file_size: number
  sha256?: string
  update_log: string
  is_force: number
  status: number
  push_test?: number
  push_early?: number
  push_formal?: number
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

export interface TransactionRow {
  id: number
  stock_code: string
  stock_name: string
  trade_type: string
  trade_date: string
  trade_price: number
  shares: number
  commission: number
  stamp_duty: number
  transfer_fee: number
  total_amount: number
  notes: string
  created_at: string
}

export interface StockSettings {
  default_commission: number
  commission_rate: number
  min_commission: number
  stamp_duty_rate: number
  transfer_fee_rate: number
  sh_transfer_fee_rate: number
  sz_transfer_fee_rate: number
  commission_rate_bp: number
  stamp_duty_rate_permille: number
  sh_transfer_fee_rate_bp: number
  sz_transfer_fee_rate_bp: number
  transfer_fee_rate_bp: number
}

export interface FundInvestorRecord {
  investor_id: number
  product_id: string
  investor_name: string
  start_date: string
  shares: number
  principal: number
  total_asset: number
  profit: number
}

export interface FundInvestor {
  id: number
  investor_id: number
  start_date: string
  end_date: string
  status: string
  notes: string
  real_name: string
  total_shares: number
  earliest_transfer_date?: string
}

export interface FundProduct {
  id: number
  product_type: string
  name: string
  display_name: string
  dividend_method: string
  dividend_ratio: number
  status: number
  remark: string
  user_status: boolean
  can_disable: number
}

export interface ChangeRequest {
  id: number
  investor_rel_id: number
  investor_id: number
  old_start_date: string
  new_start_date: string
  old_notes: string
  new_notes: string
  status: string
  created_at?: string
  investor_name?: string
  manager_name?: string
}

export interface FundTransfer {
  id: number
  from_uid: number
  to_uid: number
  amount: number
  transfer_type: string
  transfer_date: string
  price_per_share: number
  shares: number
  remaining_shares: number
  notes: string
  product_id: string
  product_name: string
  product_type?: string
  confirmed: number
  delete_requested?: number
  delete_requester_id?: number
  investor_name?: string
  manager_name?: string
  from_name?: string
  confirmed_at?: string
}

export interface FundSummary {
  investor_records: FundInvestorRecord[]
  investors: FundInvestor[]
  products: FundProduct[]
  transfers: FundTransfer[]
  total: number
  page: number
  size: number
  all_products: { product_id: string }[]
  all_investors: { id: number; real_name: string }[]
  pending_transfers: FundTransfer[]
  pending_change_requests: ChangeRequest[]
  stats: { total_in: number; total_out: number; total_shares: number }
  dividends: {
    total_asset: number
    profit: number
    net_value_total: number
    investor_total: number
  }
}

export interface InvestRecord {
  manager_id: number
  product_id: string
  manager_name: string
  start_date: string
  shares: number
  principal: number
  total_asset: number
  profit: number
  daily_profit: number
}

export interface InvestManager {
  manager_id: number
  real_name: string
  start_date: string
  principal: number
  shares: number
  share_ratio: number
  status: string
}

export interface InvestSummary {
  invest_records: InvestRecord[]
  managers: InvestManager[]
  transfers: FundTransfer[]
  total: number
  page: number
  size: number
  all_products: { product_id: string }[]
  all_managers: { id: number; real_name: string }[]
  pending_transfers: FundTransfer[]
  pending_change_requests: ChangeRequest[]
  products: { id: number; product_type: string; name: string; dividend_method: string; dividend_ratio: number; remark: string }[]
  totals: { total_asset: number; total_principal: number; total_profit: number; daily_profit: number }
}

export interface FriendUser {
  id: number
  uid: number
  real_name: string
}

export interface ManagerProduct {
  id: number
  product_id: string
  product_name: string
  display_name: string
  product_type: string
  name: string
  dividend_method: string
  dividend_ratio: number
  user_status: number
  remark?: string
}

export interface FundAssetSnapshot {
  total_asset: number
  principal: number
  shares: number
  previous_date: string | null
}

export interface Overview {
  latest_asset: AssetRow | null
  latest_net: NetValueRow | null
  indices: IndexRow | null
  unread: number
  notifications: NotificationRow[]
  my_stocks: MyStockRow[]
}

export interface InvestChartPoint {
  date: string
  value: number
}

export interface FundAssetRecord {
  date: string
  net_value: number
  shares: number
  principal: number
  total_asset: number
  daily_profit: number | null
  daily_rate: number | null
}

export interface FundDetail {
  investor_id?: number
  investor_name?: string
  manager_id?: number
  manager_name?: string
  start_date: string
  product: { product_id: string; product_name: string; product_type: string; dividend_ratio: number; dividend_method: string; remark: string }
  net_value: number
  assets: FundAssetRecord[]
  transfers: FundTransfer[]
  net_series: InvestChartPoint[]
  return_series: InvestChartPoint[]
}

export interface InvestOptions {
  managers: { id: number; real_name: string; start_date?: string }[]
  products: { id: number; product_type: string; name: string; dividend_method: string; dividend_ratio: number; remark: string }[]
}

export interface ReturnChart {
  dates: string[]
  my_returns: number[]
  shanghai_returns: number[]
  my_daily_returns: number[]
  shanghai_daily_returns: number[]
  my_cumulative_return: number
  shanghai_cumulative_return: number
  my_daily_return: number
  shanghai_daily_return: number
  outperform: number
  start_date: string
  end_date: string
}

export interface TransferStatRow {
  transfer_date: string
  total_in: number
  total_out: number
  net_amount: number
}

export interface AdminProduct {
  id: number
  product_type: string
  name: string
  dividend_method: string
  dividend_ratio: number
  status: number
  can_disable: number
  remark: string
  sort_order: number
}

export interface AdminIndexRow {
  id: number
  index_date: string
  shanghai_index: number
  shanghai_change: number
  shenzhen_index: number
  shenzhen_change: number
  chinext_index: number
  chinext_change: number
  beijing_index: number
  beijing_change: number
}

export interface AdminNoteRow {
  id: number
  uid: number
  stock_code: string
  stock_name: string
  title: string
  content: string
  tags: string
  status: number
  created_at: string
  updated_at: string
}

export interface AdminSystemInfo {
  users: number
  daily_assets: number
  net_values: number
  transfers: number
  trading_notes: number
  postgres_version: string
}

export interface ScheduledJobs {
  auto_asset: { enabled: boolean; time: string }
  corporate_action: { enabled: boolean; time: string }
  index_worker: { enabled: boolean; start_time: string; end_time: string; interval_minutes: number }
  fund_notice: { enabled: boolean; poll_seconds: number; delay_minutes: number }
  trading_calendar: { enabled: boolean; interval_hours: number }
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
  transferStats(page = 1, size = 20) {
    return request<Paged<TransferStatRow>>(`/api/net/transfer-stats${query({ page, size })}`)
  },
  returnChart(period: string, startDate = '', endDate = '') {
    return request<ReturnChart>(`/api/assets/return-chart${query({ period, start_date: startDate, end_date: endDate })}`)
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
  transactions(page = 1, size = 20) {
    return request<Paged<TransactionRow>>(`/api/my/transactions${query({ page, size })}`)
  },
  addTransaction(payload: { trade_type: string; stock_code: string; trade_date: string; trade_price: number; shares: number; notes: string }) {
    return request<{ success: boolean; message: string }>('/api/my/transactions', { method: 'POST', body: JSON.stringify(payload) })
  },
  stockSettings() {
    return request<StockSettings>('/api/my/stock-settings')
  },
  saveStockSettings(payload: Partial<StockSettings>) {
    return request<{ success: boolean; message: string }>('/api/my/stock-settings', { method: 'PUT', body: JSON.stringify(payload) })
  },
  addAsset(payload: { asset_date: string; total_asset: number; cash: number; stock_value: number; force_add: boolean }) {
    return request<{ success?: boolean; exists?: boolean; existing_asset?: number; new_asset?: number; asset_date?: string; message: string }>(
      '/api/assets/daily',
      { method: 'POST', body: JSON.stringify(payload) },
    )
  },
  deleteAsset(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/assets/daily/${id}`, {
      method: 'DELETE',
      body: JSON.stringify({ password }),
    })
  },
  setAssetCash(payload: { asset_date: string; cash: number }) {
    return request<{ success: boolean; message: string }>('/api/assets/cash', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },
  fundSummary(page = 1, size = 20, filters: { date?: string; product?: string; investor?: string; type?: string } = {}) {
    return request<FundSummary>(`/api/fund/summary${query({ page, size, ...filters })}`)
  },
  editInvestor(id: number, payload: { start_date: string; notes: string; password: string }) {
    return request<{ success: boolean; message: string }>(`/api/fund/investors/${id}/edit`, { method: 'POST', body: JSON.stringify(payload) })
  },
  removeInvestor(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/fund/investors/${id}/remove`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  cancelChangeRequest(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/fund/change-requests/${id}/cancel`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  confirmChangeRequest(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/fund/change-requests/${id}/confirm`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  rejectChangeRequest(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/fund/change-requests/${id}/reject`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  toggleProduct(id: number) {
    return request<{ success: boolean }>(`/api/fund/products/${id}/toggle`, { method: 'POST' })
  },
  fundTransferAction(id: number, action: 'cancel' | 'confirm' | 'reject' | 'delete-request' | 'delete-confirm' | 'delete-cancel', password: string) {
    return request<{ success: boolean; message: string }>(`/api/fund/transfers/${id}/${action}`, {
      method: 'POST',
      body: JSON.stringify({ password }),
    })
  },
  investSummary(page = 1, size = 20, filters: { date?: string; product?: string; manager?: string; type?: string } = {}) {
    return request<InvestSummary>(`/api/invest/summary${query({ page, size, ...filters })}`)
  },
  fundInvestorDetail(investorId: number, productId: string) {
    return request<FundDetail>(`/api/fund/investor-detail${query({ investor_id: investorId, product_id: productId })}`)
  },
  investDetail(managerId: number, productId: string) {
    return request<FundDetail>(`/api/invest/detail${query({ manager_id: managerId, product_id: productId })}`)
  },
  investOptions() {
    return request<InvestOptions>('/api/invest/options')
  },
  friendList(keyword = '', includeSelf = false) {
    return request<FriendUser[]>(`/api/friend-list${query({ keyword: keyword || undefined, include_self: includeSelf ? 1 : undefined })}`)
  },
  managerProducts(managerId: number, transferType = '') {
    return request<ManagerProduct[]>(`/api/manager-products${query({ manager_id: managerId, transfer_type: transferType || undefined })}`)
  },
  myFundAsset(id: number, productId = '', date = '') {
    return request<FundAssetSnapshot>(`/api/my-fund-asset${query({ id, product_id: productId || undefined, date: date || undefined })}`)
  },
  investorAsset(id: number, date = '') {
    return request<{ total_asset: number; previous_date: string | null }>(`/api/investor-asset${query({ id, date: date || undefined })}`)
  },
  cancelInvestTransfer(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/invest/transfers/${id}/cancel`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  confirmInvestChangeRequest(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/invest/change-requests/${id}/confirm`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  rejectInvestChangeRequest(id: number, password: string) {
    return request<{ success: boolean; message: string }>(`/api/invest/change-requests/${id}/reject`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  fundAddRequest(payload: { manager_id: number; product_id: string; transfer_type?: string; amount: number; transfer_date: string; notes: string; password: string }) {
    return request<{ id: number; success: boolean; message: string }>('/api/fund/requests', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },
  indices() {
    return request<IndexRow[]>('/api/stocks/indices')
  },
  searchStocks(keyword: string) {
    return request<StockSuggestion[]>(`/api/stocks/search${query({ keyword })}`)
  },
  stockQuote(code: string) {
    return request<StockQuote>(`/api/stocks/quote${query({ code })}`)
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
  tTradingNotes(filters: { keyword?: string; stock_code?: string; tag?: string; drafts?: boolean } = {}) {
    return request<{ notes: NoteRow[]; my_tags: string[]; total: number }>(
      `/api/t-trading-notes${query({ keyword: filters.keyword, stock_code: filters.stock_code, tag: filters.tag, drafts: filters.drafts ? 1 : undefined })}`,
    )
  },
  tTradingPlans(filters: { keyword?: string; status?: string } = {}) {
    return request<{ plans: TTradingPlan[]; total: number }>(
      `/api/t-trading/plans${query({ keyword: filters.keyword, status: filters.status })}`,
    )
  },
  tTradingPlan(id: number) {
    return request<TTradingDetail>(`/api/t-trading/plans/${id}`)
  },
  createTPlan(payload: Partial<TTradingPlan>) {
    return request<TTradingDetail>('/api/t-trading/plans', { method: 'POST', body: JSON.stringify(payload) })
  },
  updateTPlan(id: number, payload: Partial<TTradingPlan>) {
    return request<TTradingDetail>(`/api/t-trading/plans/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  deleteTPlan(id: number, password: string) {
    return request<{ ok: boolean }>(`/api/t-trading/plans/${id}/remove`, { method: 'POST', body: JSON.stringify({ password }) })
  },
  createTTrade(planId: number, payload: Partial<TTradingTrade>) {
    return request<TTradingDetail>(`/api/t-trading/plans/${planId}/trades`, { method: 'POST', body: JSON.stringify(payload) })
  },
  updateTTrade(id: number, payload: Partial<TTradingTrade>) {
    return request<TTradingDetail>(`/api/t-trading/trades/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  deleteTTrade(id: number, password: string) {
    return request<TTradingDetail>(`/api/t-trading/trades/${id}/remove`, { method: 'POST', body: JSON.stringify({ password }) })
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
  adminUpdateStock(id: number, payload: Partial<StockRow>) {
    return request<{ ok: boolean }>(`/api/admin/stocks/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  adminAppVersions() {
    return request<AppVersionRow[]>('/api/admin/app-versions')
  },
  adminUploadAppVersion(form: FormData) {
    const controller = new AbortController()
    const timer = window.setTimeout(() => controller.abort(), 300000)
    return fetch(`${BASE}/api/admin/app-versions/upload`, {
      method: 'POST',
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: form,
    })
      .then(async (response) => {
        const body = (await response.json().catch(() => null)) as ApiResponse<{ id: number }> | null
        if (!response.ok || !body || body.code !== 0) {
          throw new ApiError(body?.message || `HTTP ${response.status}`, response.status)
        }
        return body.data
      })
      .finally(() => window.clearTimeout(timer))
  },
  adminUpdateAppVersion(id: number, payload: Partial<AppVersionRow>) {
    return request<{ ok: boolean }>(`/api/admin/app-versions/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  adminDeleteAppVersion(id: number) {
    return request<{ ok: boolean }>(`/api/admin/app-versions/${id}`, { method: 'DELETE' })
  },
  adminFeedback(page = 1, size = 50) {
    return request<Paged<FeedbackRow>>(`/api/admin/feedback${query({ page, size })}`)
  },
  adminUsers(page = 1, size = 50, keyword = '') {
    return request<Paged<AdminProfile>>(`/api/admin/users${query({ page, size, keyword })}`)
  },
  adminUpdateUser(uid: number, payload: { real_name?: string; push_group?: string; status?: number }) {
    return request<{ ok: boolean }>(`/api/admin/users/${uid}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  adminProducts() {
    return request<AdminProduct[]>('/api/admin/products')
  },
  adminCreateProduct(payload: Partial<AdminProduct>) {
    return request<{ id: number }>('/api/admin/products', { method: 'POST', body: JSON.stringify(payload) })
  },
  adminUpdateProduct(id: number, payload: Partial<AdminProduct>) {
    return request<{ ok: boolean }>(`/api/admin/products/${id}`, { method: 'PUT', body: JSON.stringify(payload) })
  },
  adminIndices(page = 1, size = 30) {
    return request<Paged<AdminIndexRow>>(`/api/admin/indices${query({ page, size })}`)
  },
  adminFetchIndices() {
    return request<{ saved: boolean; message: string; date?: string; data?: AdminIndexRow }>('/api/admin/indices/fetch', { method: 'POST' })
  },
  adminSettings() {
    return request<Record<string, unknown>>('/api/admin/settings')
  },
  adminSaveSettings(settings: Record<string, unknown>) {
    return request<{ ok: boolean }>('/api/admin/settings', { method: 'PUT', body: JSON.stringify({ settings }) })
  },
  adminTradingNotes(page = 1, size = 30) {
    return request<Paged<AdminNoteRow>>(`/api/admin/trading-notes${query({ page, size })}`)
  },
  adminSystemInfo() {
    return request<AdminSystemInfo>('/api/admin/system-info')
  },
  adminScheduledJobs() {
    return request<ScheduledJobs>('/api/admin/scheduled-jobs')
  },
  adminSaveScheduledJobs(jobs: ScheduledJobs) {
    return request<ScheduledJobs>('/api/admin/scheduled-jobs', { method: 'PUT', body: JSON.stringify(jobs) })
  },
}
