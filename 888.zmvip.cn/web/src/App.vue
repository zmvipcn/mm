<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import LineChart from './components/LineChart.vue'
import {
  api,
  ApiError,
  getToken,
  setToken,
  type AdminFileRow,
  type AdminIndexRow,
  type AdminNoteRow,
  type AdminProduct,
  type AdminProfile,
  type AdminSystemInfo,
  type AppVersionRow,
  type AssetRow,
  type ChangeRequest,
  type FeedbackRow,
  type FundDetail,
  type FundSummary,
  type IndexRow,
  type InvestOptions,
  type InvestSummary,
  type MMUser,
  type MyStockRow,
  type NetValueRow,
  type NoteRow,
  type NotificationRow,
  type Overview,
  type Profile,
  type ReturnChart,
  type StockRow,
  type StockSettings,
  type TransactionRow,
  type TransferRow,
  type TransferStatRow,
} from './api'

type ViewId =
  | 'dashboard'
  | 'assets'
  | 'net'
  | 'notes'
  | 'stocks'
  | 'ttrading'
  | 'transfers'
  | 'products'
  | 'notifications'
  | 'settings'
  | 'feedback'
  | 'admin'

const nav = [
  { id: 'dashboard' as ViewId, label: '总览', section: '交易管理' },
  { id: 'assets' as ViewId, label: '资产总额', section: '交易管理' },
  { id: 'net' as ViewId, label: '净值管理', section: '交易管理' },
  { id: 'notes' as ViewId, label: '炒股笔记', section: '交易管理' },
  { id: 'stocks' as ViewId, label: '交易持仓', section: '交易管理' },
  { id: 'ttrading' as ViewId, label: '做T记录', section: '交易管理' },
  { id: 'transfers' as ViewId, label: '基金管理', section: '资金管理' },
  { id: 'products' as ViewId, label: '对外投资', section: '资金管理' },
  { id: 'notifications' as ViewId, label: '通知中心', section: '消息' },
  { id: 'settings' as ViewId, label: '个人设置', section: '个人中心' },
  { id: 'feedback' as ViewId, label: '帮助与反馈', section: '个人中心' },
  { id: 'admin' as ViewId, label: '管理后台', section: '管理' },
]

const token = ref(getToken())
const user = ref<MMUser | null>(null)
const profile = ref<Profile | null>(null)
const booting = ref(true)
const active = ref<ViewId>('dashboard')
const loading = ref(false)
const error = ref('')
const sidebarOpen = ref(false)

const loginForm = reactive({ account: '', password: '' })
const loginBusy = ref(false)
const loginError = ref('')

const overview = ref<Overview | null>(null)
const chartAssets = ref<AssetRow[]>([])
const chartPeriod = ref<'1m' | '3m' | '6m' | '1y' | 'all'>('6m')
const assets = ref<AssetRow[]>([])
const netValues = ref<NetValueRow[]>([])
const stocks = ref<StockRow[]>([])
const myStocks = ref<MyStockRow[]>([])
const indices = ref<IndexRow[]>([])
const notifications = ref<NotificationRow[]>([])
const notificationUnread = ref(0)
const notes = ref<NoteRow[]>([])
const dateFrom = ref(monthsAgo(6))
const dateTo = ref(today())
const netFrom = ref(monthsAgo(6))
const netTo = ref(today())

const assetForm = reactive({ asset_date: today(), total_asset: '', cash: '', stock_value: '' })
const assetBusy = ref(false)
const assetMessage = ref('')

const txForm = reactive({ trade_type: 'buy', stock_code: '', trade_date: today(), trade_price: '', shares: '', notes: '' })
const txBusy = ref(false)
const txMessage = ref('')
const transactions = ref<TransactionRow[]>([])
const txTotal = ref(0)
const txPage = ref(1)
const settings = ref<StockSettings | null>(null)
const settingsForm = reactive({ default_commission: '', commission_rate_bp: '', min_commission: '', stamp_duty_rate_permille: '', sh_transfer_fee_rate_bp: '', sz_transfer_fee_rate_bp: '' })
const settingsBusy = ref(false)
const settingsMessage = ref('')

const fund = ref<FundSummary | null>(null)
const fundPage = ref(1)
const fundFilters = reactive({ date: '', product: '', investor: '', type: '' })
const fundMessage = ref('')
const fundBusy = ref(false)
const fundEdit = reactive({ open: false, id: 0, start_date: '', notes: '', password: '' })

const invest = ref<InvestSummary | null>(null)
const investPage = ref(1)
const investFilters = reactive({ date: '', product: '', manager: '', type: '' })
const investMessage = ref('')

const noteForm = reactive({ id: 0, stock_code: '', stock_name: '', title: '', content: '', tags: '' })
const noteBusy = ref(false)
const noteMessage = ref('')

const adminTab = ref<
  'overview' | 'users' | 'products' | 'indices' | 'settings' | 'files' | 'stocks' | 'notes' | 'transfers' | 'notifications' | 'versions' | 'feedback'
>('overview')
const adminOverview = ref<Record<string, number>>({})
const adminSystem = ref<AdminSystemInfo | null>(null)
const adminUsers = ref<AdminProfile[]>([])
const adminUserKeyword = ref('')
const adminProducts = ref<AdminProduct[]>([])
const adminIndices = ref<AdminIndexRow[]>([])
const adminFiles = ref<AdminFileRow[]>([])
const adminNotes = ref<AdminNoteRow[]>([])
const adminTransfers = ref<TransferRow[]>([])
const adminNotifications = ref<NotificationRow[]>([])
const adminVersions = ref<AppVersionRow[]>([])
const adminStocksList = ref<StockRow[]>([])
const adminFeedback = ref<FeedbackRow[]>([])
const adminMessage = ref('')
const noticeForm = reactive({ uid: '0', type: 'system', title: '', content: '', link: '' })
const productForm = reactive({ product_type: 'A', name: '', dividend_method: '分红', dividend_ratio: '50', remark: '', sort_order: '0' })
const settingsFields = reactive({
  name: '',
  description: '',
  version: '',
  site_url: '',
  stock_refresh_interval: '',
  allow_register: '',
  default_role: '',
  login_page_title: '',
  login_page_subtitle: '',
  icp_start_year: '',
  icp_number: '',
  police_icp_number: '',
  copyright_owner: '',
})


const feedbackList = ref<FeedbackRow[]>([])
const feedbackForm = reactive({ type: 'bug', title: '', content: '' })
const feedbackBusy = ref(false)
const feedbackMessage = ref('')

const isAdmin = computed(() => user.value?.role === 'admin' || user.value?.role === 'super_admin')
const visibleNav = computed(() => nav.filter((item) => item.id !== 'admin' || isAdmin.value))
const sections = computed(() => {
  const map = new Map<string, typeof nav>()
  for (const item of visibleNav.value) {
    const list = map.get(item.section) || []
    list.push(item)
    map.set(item.section, list)
  }
  return [...map.entries()]
})

const netChartSeries = computed(() => {
  let cumulative = 0
  const netPoints = chartAssets.value.map((row) => ({ label: row.asset_date.slice(5), value: Number(row.net_value) }))
  const profitPoints = chartAssets.value.map((row) => {
    cumulative += Number(row.daily_profit || 0)
    return { label: row.asset_date.slice(5), value: Math.round(cumulative * 100) / 100 }
  })
  return [
    {
      name: '净值',
      points: netPoints,
      color: '#4dabf7',
      axis: 'left' as const,
      fill: false,
      valueFormatter: (value: number) => value.toFixed(4),
    },
    {
      name: '总收益',
      points: profitPoints,
      color: '#ff69b4',
      axis: 'right' as const,
      fill: false,
      valueFormatter: (value: number) => `${value >= 0 ? '+' : ''}${value.toFixed(0)}`,
    },
  ]
})

const netValueSeries = computed(() => {
  const rows = netValues.value
  const base = rows.length ? Number(rows[0].net_value) : 0
  return [
    {
      name: '净值',
      points: rows.map((row) => ({ label: row.value_date.slice(5), value: Number(row.net_value) })),
      color: '#4dabf7',
      axis: 'left' as const,
      fill: false,
      valueFormatter: (value: number) => value.toFixed(4),
    },
    {
      name: '收益率(%)',
      points: rows.map((row) => ({
        label: row.value_date.slice(5),
        value: base > 0 ? Math.round((Number(row.net_value) / base - 1) * 10000) / 100 : 0,
      })),
      color: '#ff69b4',
      axis: 'right' as const,
      fill: false,
      valueFormatter: (value: number) => `${value >= 0 ? '+' : ''}${value.toFixed(2)}%`,
    },
  ]
})

const latestAssetAll = computed(() => {
  const rows = assetHistory.value
  return rows.length ? rows[rows.length - 1] : latestAsset.value
})

const latestNetRow = computed(() => (netValues.value.length ? netValues.value[netValues.value.length - 1] : latestNet.value))

const profitTab = ref<'day' | 'month' | 'year'>('day')
const calendarMonth = ref('')
const calendarYear = ref('')
const calendarMonthOptions = computed(() => {
  const months = [...new Set(assetHistory.value.map((row) => row.asset_date.slice(0, 7)))]
  return months.sort().reverse()
})
const calendarYearOptions = computed(() => {
  const years = [...new Set(assetHistory.value.map((row) => row.asset_date.slice(0, 4)))]
  return years.sort().reverse()
})
const activeCalendarMonth = computed(() => calendarMonth.value || calendarMonthOptions.value[0] || '')
const activeCalendarYear = computed(() => calendarYear.value || calendarYearOptions.value[0] || '')
const dayCalendar = computed(() => {
  const month = activeCalendarMonth.value
  if (!month) return []
  const [year, mon] = month.split('-').map(Number)
  const byDate = new Map(assetHistory.value.map((row) => [row.asset_date.slice(0, 10), row]))
  const days = new Date(year, mon, 0).getDate()
  const rows: { cells: ({ day: number; profit: number } | null)[]; weekly: number }[] = []
  let current: { cells: ({ day: number; profit: number } | null)[]; weekly: number } | null = null
  const firstDow = new Date(year, mon - 1, 1).getDay()
  const leading = (firstDow + 6) % 7
  if (leading) {
    current = { cells: [null, null, null, null, null], weekly: 0 }
    for (let i = 0; i < leading; i++) current.cells[i] = null
  }
  for (let day = 1; day <= days; day++) {
    const date = new Date(year, mon - 1, day)
    const dow = date.getDay()
    if (dow === 0 || dow === 6) continue
    if (!current) current = { cells: [null, null, null, null, null], weekly: 0 }
    const key = `${month}-${String(day).padStart(2, '0')}`
    const row = byDate.get(key)
    const profit = row ? Number(row.daily_profit || 0) : 0
    current.cells[dow - 1] = { day, profit }
    current.weekly += profit
    if (dow === 5) {
      rows.push(current)
      current = null
    }
  }
  if (current && current.cells.some((cell) => cell)) rows.push(current)
  return rows
})
const monthCalendar = computed(() => {
  const year = activeCalendarYear.value
  if (!year) return []
  const cells = Array.from({ length: 12 }, (_, index) => {
    const month = String(index + 1).padStart(2, '0')
    const list = assetHistory.value.filter((row) => row.asset_date.slice(0, 7) === `${year}-${month}`)
    const profit = list.reduce((sum, row) => sum + Number(row.daily_profit || 0), 0)
    return { month: Number(month), profit, hasData: list.length > 0 }
  })
  return [cells.slice(0, 4), cells.slice(4, 8), cells.slice(8, 12)]
})
const yearCalendar = computed(() => {
  const map = new Map<string, number>()
  for (const row of assetHistory.value) {
    const year = row.asset_date.slice(0, 4)
    map.set(year, (map.get(year) || 0) + Number(row.daily_profit || 0))
  }
  return [...map.entries()].sort((a, b) => b[0].localeCompare(a[0])).map(([year, profit]) => ({ year, profit }))
})

const returnChart = ref<ReturnChart | null>(null)
const returnPeriod = ref('this_month')
const returnStart = ref('')
const returnEnd = ref('')
const returnBusy = ref(false)
const returnSeries = computed(() => {
  const data = returnChart.value
  if (!data) return []
  return [
    {
      name: '我的账户',
      points: data.dates.map((date, index) => ({ label: date.slice(5), value: Number(data.my_returns[index] || 0) })),
      color: '#ff69b4',
      axis: 'left' as const,
      fill: false,
      valueFormatter: (value: number) => `${value >= 0 ? '+' : ''}${value.toFixed(2)}%`,
    },
    {
      name: '上证指数',
      points: data.dates.map((date, index) => ({ label: date.slice(5), value: Number(data.shanghai_returns[index] || 0) })),
      color: '#4dabf7',
      axis: 'left' as const,
      fill: false,
      valueFormatter: (value: number) => `${value >= 0 ? '+' : ''}${value.toFixed(2)}%`,
    },
  ]
})

const transferStats = ref<TransferStatRow[]>([])
const transferStatTotal = ref(0)
const transferStatPage = ref(1)

const fundDetail = ref<FundDetail | null>(null)
const fundDetailBusy = ref(false)

const investOptions = ref<InvestOptions | null>(null)
const investDetail = ref<FundDetail | null>(null)
const investDetailBusy = ref(false)
const investForm = reactive({ manager_id: '', product_id: '', amount: '', transfer_date: today(), notes: '', password: '' })
const investAddBusy = ref(false)


const assetHistory = ref<AssetRow[]>([])
const pageSize = 20
const assetPage = ref(1)
const netPage = ref(1)
const netPeriod = ref<'1m' | '3m' | '6m' | '1y' | 'all'>('6m')
const pagedAssets = computed(() =>
  assets.value.slice().reverse().slice((assetPage.value - 1) * pageSize, assetPage.value * pageSize),
)
const assetPageCount = computed(() => Math.max(1, Math.ceil(assets.value.length / pageSize)))
const pagedNet = computed(() =>
  netValues.value.slice().reverse().slice((netPage.value - 1) * pageSize, netPage.value * pageSize),
)
const netPageCount = computed(() => Math.max(1, Math.ceil(netValues.value.length / pageSize)))
const noteFilters = reactive({ keyword: '', stock_code: '', tag: '', drafts: false })
const watchForm = reactive({ stock_code: '' })
const watchMessage = ref('')
const feedbackAll = ref<FeedbackRow[]>([])

const positions = computed(() => myStocks.value.filter((row) => !row.is_watchlist))
const watchlist = computed(() => myStocks.value.filter((row) => row.is_watchlist))
const noteStockOptions = computed(() => [...new Set(notes.value.map((n) => n.stock_code).filter(Boolean))])
const noteTagOptions = computed(() =>
  [...new Set(notes.value.flatMap((n) => n.tags.split(/[,，]/).map((t) => t.trim()).filter(Boolean)))],
)
const filteredNotes = computed(() => {
  const keyword = noteFilters.keyword.trim().toLowerCase()
  return notes.value.filter((row) => {
    if (noteFilters.drafts && row.status !== 0) return false
    if (noteFilters.stock_code && row.stock_code !== noteFilters.stock_code) return false
    if (noteFilters.tag && !row.tags.split(/[,，]/).map((t) => t.trim()).includes(noteFilters.tag)) return false
    if (keyword) {
      const hay = `${row.title} ${row.content} ${row.stock_code} ${row.stock_name}`.toLowerCase()
      if (!hay.includes(keyword)) return false
    }
    return true
  })
})

const latestAsset = computed(() => overview.value?.latest_asset || null)
const latestNet = computed(() => overview.value?.latest_net || null)

function today() {
  return new Date().toISOString().slice(0, 10)
}

function monthsAgo(months: number) {
  const date = new Date()
  date.setMonth(date.getMonth() - months)
  return date.toISOString().slice(0, 10)
}

function money(value: number | null | undefined) {
  if (value === null || value === undefined) return '—'
  return Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function signedMoney(value: number | null | undefined) {
  if (value === null || value === undefined) return '—'
  const number = Number(value)
  return `${number >= 0 ? '+' : ''}${money(number)}`
}

function signedPercent(value: number | null | undefined) {
  if (value === null || value === undefined) return '—'
  const number = Number(value)
  return `${number >= 0 ? '+' : ''}${number.toFixed(2)}%`
}

function tone(value: number | null | undefined) {
  if (value === null || value === undefined || Number(value) === 0) return ''
  return Number(value) > 0 ? 'up' : 'down'
}

function dateText(value: string | null | undefined) {
  if (!value) return '—'
  return value.slice(0, 10)
}

function dateTime(value: string | null | undefined) {
  if (!value) return '—'
  return value.replace('T', ' ').slice(0, 16)
}

function bytes(value: number | null | undefined) {
  const size = Number(value || 0)
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

function messageOf(err: unknown) {
  return err instanceof ApiError ? err.message : err instanceof Error ? err.message : '请求失败'
}

async function loadMe() {
  if (!token.value) {
    booting.value = false
    return
  }
  try {
    const result = await api.me()
    user.value = result.user
    profile.value = result.profile
    await loadView(active.value)
  } catch {
    setToken('')
    token.value = ''
    user.value = null
  } finally {
    booting.value = false
  }
}

async function doLogin() {
  if (loginBusy.value) return
  loginError.value = ''
  loginBusy.value = true
  try {
    const result = await api.login(loginForm.account.trim(), loginForm.password)
    setToken(result.token)
    token.value = result.token
    user.value = result.user
    const me = await api.me()
    profile.value = me.profile
    booting.value = false
    active.value = 'dashboard'
    await loadView('dashboard')
  } catch (err) {
    loginError.value = messageOf(err)
  } finally {
    loginBusy.value = false
  }
}

function logout() {
  setToken('')
  token.value = ''
  user.value = null
  profile.value = null
  overview.value = null
}

async function loadView(id: ViewId) {
  if (!user.value) return
  loading.value = true
  error.value = ''
  try {
    if (id === 'dashboard') {
      const info = await api.overview()
      overview.value = info
      await loadDashboardChart()
    } else if (id === 'assets') {
      let rows = await api.dailyAssets(dateFrom.value, dateTo.value)
      if (!rows.length) {
        rows = await api.dailyAssets('2000-01-01', today())
        if (rows.length) {
          dateFrom.value = rows[0].asset_date
          dateTo.value = rows[rows.length - 1].asset_date
        }
      }
      assets.value = rows
      assetPage.value = 1
      assetHistory.value = await api.dailyAssets('2000-01-01', today())
      if (!calendarMonth.value && calendarMonthOptions.value.length) calendarMonth.value = calendarMonthOptions.value[0]
      if (!calendarYear.value && calendarYearOptions.value.length) calendarYear.value = calendarYearOptions.value[0]
      await loadReturnChart()
    } else if (id === 'net') {
      let rows = await api.netValues(netFrom.value, netTo.value)
      if (!rows.length) {
        rows = await api.netValues('2000-01-01', today())
        if (rows.length) {
          netFrom.value = rows[0].value_date
          netTo.value = rows[rows.length - 1].value_date
        }
      }
      netValues.value = rows
      netPage.value = 1
      transferStatPage.value = 1
      const stats = await api.transferStats(1, pageSize)
      transferStats.value = stats.list
      transferStatTotal.value = stats.total
    } else if (id === 'stocks') {
      const [market, mine, indexRows, txPageData, st] = await Promise.all([
        api.stocks(),
        api.myStocks(),
        api.indices(),
        api.transactions(txPage.value),
        api.stockSettings(),
      ])
      stocks.value = market
      myStocks.value = mine
      indices.value = indexRows
      transactions.value = txPageData.list
      txTotal.value = txPageData.total
      applySettings(st)
    } else if (id === 'ttrading') {
      // 旧站该页为「功能开发中」占位，这里保持一致
    } else if (id === 'transfers') {
      await loadFund()
    } else if (id === 'products') {
      await loadInvest()
      investOptions.value = await api.investOptions()
    } else if (id === 'notifications') {
      const page = await api.notifications()
      notifications.value = page.list
      notificationUnread.value = page.unread
    } else if (id === 'notes') {
      notes.value = await api.notes()
    } else if (id === 'feedback') {
      feedbackList.value = await api.feedback()
      if (isAdmin.value) feedbackAll.value = (await api.adminFeedback(1, 100)).list
    } else if (id === 'admin') {
      await loadAdmin()
    }
  } catch (err) {
    error.value = messageOf(err)
  } finally {
    loading.value = false
  }
}

async function selectView(id: ViewId) {
  active.value = id
  sidebarOpen.value = false
  assetMessage.value = ''
  txMessage.value = ''
  settingsMessage.value = ''
  fundMessage.value = ''
  investMessage.value = ''
  noteMessage.value = ''
  await loadView(id)
}

async function reloadDates() {
  await loadView(active.value)
}

function periodMonths(period: string) {
  if (period === '1m') return 1
  if (period === '3m') return 3
  if (period === '1y') return 12
  return 6
}

async function loadDashboardChart() {
  const from = chartPeriod.value === 'all' ? '2000-01-01' : monthsAgo(periodMonths(chartPeriod.value))
  let rows = await api.dailyAssets(from, today())
  if (!rows.length) rows = await api.dailyAssets('2000-01-01', today())
  chartAssets.value = rows
}

async function setChartPeriod(period: '1m' | '3m' | '6m' | '1y' | 'all') {
  chartPeriod.value = period
  try {
    await loadDashboardChart()
  } catch (err) {
    error.value = messageOf(err)
  }
}

async function setNetPeriod(period: '1m' | '3m' | '6m' | '1y' | 'all') {
  netPeriod.value = period
  netFrom.value = period === 'all' ? '2000-01-01' : monthsAgo(periodMonths(period))
  netTo.value = today()
  await loadView('net')
}

async function loadReturnChart(period = returnPeriod.value, start = '', end = '') {
  returnBusy.value = true
  try {
    returnPeriod.value = period
    returnStart.value = start
    returnEnd.value = end
    returnChart.value = await api.returnChart(period, start, end)
  } catch (err) {
    error.value = messageOf(err)
  } finally {
    returnBusy.value = false
  }
}

async function goTransferStatPage(page: number) {
  transferStatPage.value = Math.max(1, page)
  const stats = await api.transferStats(transferStatPage.value, pageSize)
  transferStats.value = stats.list
  transferStatTotal.value = stats.total
}

async function openFundDetail(row: { investor_id: number; product_id: string }) {
  fundDetailBusy.value = true
  try {
    fundDetail.value = await api.fundInvestorDetail(row.investor_id, row.product_id)
  } catch (err) {
    fundMessage.value = messageOf(err)
  } finally {
    fundDetailBusy.value = false
  }
}

async function removeFundInvestor(inv: { id: number; real_name?: string }) {
  const password = window.prompt(`移除投资人「${inv.real_name || inv.id}」，请输入交易密码`)
  if (!password) return
  fundBusy.value = true
  fundMessage.value = ''
  try {
    const res = await api.removeInvestor(inv.id, password)
    fundMessage.value = res.message
    await loadView('transfers')
  } catch (err) {
    fundMessage.value = messageOf(err)
  } finally {
    fundBusy.value = false
  }
}

async function openInvestDetail(row: { manager_id: number; product_id: string }) {
  investDetailBusy.value = true
  try {
    investDetail.value = await api.investDetail(row.manager_id, row.product_id)
  } catch (err) {
    investMessage.value = messageOf(err)
  } finally {
    investDetailBusy.value = false
  }
}

async function submitInvestRequest() {
  investMessage.value = ''
  if (!investForm.manager_id || !investForm.product_id || Number(investForm.amount) <= 0 || !investForm.password) {
    investMessage.value = '请选择基金经理、产品并填写金额和交易密码'
    return
  }
  investAddBusy.value = true
  try {
    const res = await api.fundAddRequest({
      manager_id: Number(investForm.manager_id),
      product_id: `${investForm.manager_id}${investForm.product_id}`,
      amount: Number(investForm.amount),
      transfer_date: investForm.transfer_date || today(),
      notes: investForm.notes,
      password: investForm.password,
    })
    investMessage.value = res.message
    investForm.amount = ''
    investForm.notes = ''
    investForm.password = ''
    await loadView('products')
  } catch (err) {
    investMessage.value = messageOf(err)
  } finally {
    investAddBusy.value = false
  }
}


async function markAllRead() {
  try {
    await api.readAllNotifications()
    notifications.value = notifications.value.map((row) => ({ ...row, is_read: 1 }))
    notificationUnread.value = 0
  } catch (err) {
    error.value = messageOf(err)
  }
}

async function addWatch() {
  const code = watchForm.stock_code.trim()
  if (!code) {
    watchMessage.value = '请输入股票代码'
    return
  }
  watchMessage.value = ''
  try {
    await api.addWatchlist(code)
    watchForm.stock_code = ''
    myStocks.value = await api.myStocks()
    watchMessage.value = '已加入自选'
  } catch (err) {
    watchMessage.value = messageOf(err)
  }
}

async function removeWatch(row: MyStockRow) {
  if (!window.confirm(`将 ${row.stock_name || row.stock_code} 移出自选？`)) return
  try {
    await api.removeWatchlist(row.stock_code)
    myStocks.value = await api.myStocks()
  } catch (err) {
    watchMessage.value = messageOf(err)
  }
}

async function submitFeedback() {
  if (!feedbackForm.title.trim()) {
    feedbackMessage.value = '请填写反馈标题'
    return
  }
  if (!feedbackForm.content.trim()) {
    feedbackMessage.value = '请填写反馈内容'
    return
  }
  feedbackBusy.value = true
  feedbackMessage.value = ''
  try {
    await api.createFeedback({
      title: feedbackForm.title.trim(),
      content: feedbackForm.content.trim(),
      type: feedbackForm.type,
    })
    feedbackForm.title = ''
    feedbackForm.content = ''
    feedbackMessage.value = '反馈已提交，我们会尽快处理'
    feedbackList.value = await api.feedback()
  } catch (err) {
    feedbackMessage.value = messageOf(err)
  } finally {
    feedbackBusy.value = false
  }
}

function feedbackType(type: string) {
  if (type === 'bug') return '问题反馈'
  if (type === 'suggestion') return '功能建议'
  if (type === 'question') return '使用疑问'
  return '其他'
}

function feedbackStatus(status: string) {
  if (status === 'pending') return '待处理'
  if (status === 'replied') return '已回复'
  if (status === 'closed') return '已关闭'
  return status
}

async function submitAsset(force = false) {
  assetMessage.value = ''
  const total = Number(assetForm.total_asset)
  if (!total || total <= 0) {
    assetMessage.value = '请输入有效的总资产'
    return
  }
  assetBusy.value = true
  try {
    const res = await api.addAsset({
      asset_date: assetForm.asset_date || today(),
      total_asset: total,
      cash: Number(assetForm.cash) || 0,
      stock_value: Number(assetForm.stock_value) || 0,
      force_add: force,
    })
    if (res.exists) {
      const merge = window.confirm(`该日期已存在资产 ¥${money(res.existing_asset)}，是否累加 ¥${money(total)}？`)
      if (merge) {
        assetBusy.value = false
        await submitAsset(true)
        return
      }
      assetMessage.value = '已取消，未修改记录'
      return
    }
    assetMessage.value = res.message || '保存成功'
    assetForm.total_asset = ''
    assetForm.cash = ''
    assetForm.stock_value = ''
    await loadView('assets')
  } catch (err) {
    assetMessage.value = messageOf(err)
  } finally {
    assetBusy.value = false
  }
}

async function removeAsset(row: AssetRow) {
  const password = window.prompt(`删除 ${row.asset_date} 的资产记录，请输入交易密码`)
  if (!password) return
  try {
    const res = await api.deleteAsset(row.id, password)
    assetMessage.value = res.message
    await loadView('assets')
  } catch (err) {
    assetMessage.value = messageOf(err)
  }
}

function applySettings(value: StockSettings) {
  settings.value = value
  settingsForm.default_commission = String(value.default_commission)
  settingsForm.commission_rate_bp = String(Number(value.commission_rate_bp.toFixed(2)))
  settingsForm.min_commission = String(value.min_commission)
  settingsForm.stamp_duty_rate_permille = String(Number(value.stamp_duty_rate_permille.toFixed(3)))
  settingsForm.sh_transfer_fee_rate_bp = String(Number(value.sh_transfer_fee_rate_bp.toFixed(2)))
  settingsForm.sz_transfer_fee_rate_bp = String(Number(value.sz_transfer_fee_rate_bp.toFixed(2)))
}

async function submitTransaction() {
  txMessage.value = ''
  if (!txForm.stock_code.trim() || Number(txForm.trade_price) <= 0 || Number(txForm.shares) <= 0) {
    txMessage.value = '请填写有效的股票代码、价格和数量'
    return
  }
  txBusy.value = true
  try {
    const res = await api.addTransaction({
      trade_type: txForm.trade_type,
      stock_code: txForm.stock_code.trim().toUpperCase(),
      trade_date: txForm.trade_date || today(),
      trade_price: Number(txForm.trade_price),
      shares: Number(txForm.shares),
      notes: txForm.notes,
    })
    txMessage.value = res.message || '交易记录已保存'
    txForm.stock_code = ''
    txForm.trade_price = ''
    txForm.shares = ''
    txForm.notes = ''
    await loadView('stocks')
  } catch (err) {
    txMessage.value = messageOf(err)
  } finally {
    txBusy.value = false
  }
}

async function saveSettings() {
  settingsBusy.value = true
  settingsMessage.value = ''
  try {
    const res = await api.saveStockSettings({
      default_commission: Number(settingsForm.default_commission) || 0,
      commission_rate_bp: Number(settingsForm.commission_rate_bp) || 0,
      min_commission: Number(settingsForm.min_commission) || 0,
      stamp_duty_rate_permille: Number(settingsForm.stamp_duty_rate_permille) || 0,
      sh_transfer_fee_rate_bp: Number(settingsForm.sh_transfer_fee_rate_bp) || 0,
      sz_transfer_fee_rate_bp: Number(settingsForm.sz_transfer_fee_rate_bp) || 0,
    })
    settingsMessage.value = res.message || '已保存'
    await loadView('stocks')
  } catch (err) {
    settingsMessage.value = messageOf(err)
  } finally {
    settingsBusy.value = false
  }
}

function fundQuery() {
  return {
    date: fundFilters.date || undefined,
    product: fundFilters.product || undefined,
    investor: fundFilters.investor || undefined,
    type: fundFilters.type || undefined,
  }
}

async function loadFund() {
  fund.value = await api.fundSummary(fundPage.value, pageSize, fundQuery())
}

async function reloadFund() {
  fundPage.value = 1
  await loadFund()
}

async function goFundPage(page: number) {
  fundPage.value = Math.max(1, page)
  await loadFund()
}

async function fundTransferAction(id: number, action: 'confirm' | 'reject' | 'delete-request' | 'delete-confirm' | 'delete-cancel', label: string) {
  const password = window.prompt(`请输入交易密码以${label}`)
  if (!password) return
  fundBusy.value = true
  fundMessage.value = ''
  try {
    const res = await api.fundTransferAction(id, action, password)
    fundMessage.value = res.message
    await loadView('transfers')
  } catch (err) {
    fundMessage.value = messageOf(err)
  } finally {
    fundBusy.value = false
  }
}

function openFundEdit(id: number, startDate: string, notes: string) {
  fundEdit.open = true
  fundEdit.id = id
  fundEdit.start_date = startDate
  fundEdit.notes = notes
  fundEdit.password = ''
}

async function submitFundEdit() {
  if (!fundEdit.password.trim()) {
    fundMessage.value = '请输入交易密码'
    return
  }
  fundBusy.value = true
  fundMessage.value = ''
  try {
    const res = await api.editInvestor(fundEdit.id, {
      start_date: fundEdit.start_date,
      notes: fundEdit.notes,
      password: fundEdit.password,
    })
    fundMessage.value = res.message
    fundEdit.open = false
    await loadView('transfers')
  } catch (err) {
    fundMessage.value = messageOf(err)
  } finally {
    fundBusy.value = false
  }
}

async function toggleFundProduct(id: number) {
  fundMessage.value = ''
  try {
    await api.toggleProduct(id)
    await loadView('transfers')
  } catch (err) {
    fundMessage.value = messageOf(err)
  }
}

async function changeRequestAction(req: ChangeRequest, action: 'cancel' | 'confirm' | 'reject') {
  const password = window.prompt('请输入交易密码')
  if (!password) return
  fundMessage.value = ''
  try {
    const label = action === 'cancel' ? '撤销' : action === 'confirm' ? '确认' : '拒绝'
    const res =
      action === 'cancel'
        ? await api.cancelChangeRequest(req.id, password)
        : action === 'confirm'
          ? await api.confirmChangeRequest(req.id, password)
          : await api.rejectChangeRequest(req.id, password)
    fundMessage.value = res.message || `${label}成功`
    await loadView('transfers')
  } catch (err) {
    fundMessage.value = messageOf(err)
  }
}

async function loadInvest() {
  investPage.value = Math.max(1, investPage.value)
  invest.value = await api.investSummary(investPage.value, pageSize, {
    date: investFilters.date || undefined,
    product: investFilters.product || undefined,
    manager: investFilters.manager || undefined,
    type: investFilters.type || undefined,
  })
}

async function reloadInvest() {
  investPage.value = 1
  await loadInvest()
}

async function goInvestPage(page: number) {
  investPage.value = Math.max(1, page)
  await loadInvest()
}

async function txGoPage(page: number) {
  txPage.value = Math.max(1, page)
  await loadView('stocks')
}

async function markRead(row: NotificationRow) {
  if (row.is_read) return
  try {
    await api.readNotification(row.id)
    row.is_read = 1
    notificationUnread.value = Math.max(0, notificationUnread.value - 1)
  } catch {
    // keep state
  }
}

function editNote(row?: NoteRow) {
  if (!row) {
    Object.assign(noteForm, { id: 0, stock_code: '', stock_name: '', title: '', content: '', tags: '' })
    return
  }
  Object.assign(noteForm, {
    id: row.id,
    stock_code: row.stock_code,
    stock_name: row.stock_name,
    title: row.title,
    content: row.content,
    tags: row.tags,
  })
}

async function saveNote() {
  if (!noteForm.title.trim()) {
    noteMessage.value = '请填写标题'
    return
  }
  noteBusy.value = true
  noteMessage.value = ''
  try {
    if (noteForm.id) {
      await api.updateNote(noteForm.id, { ...noteForm })
      noteMessage.value = '笔记已更新'
    } else {
      await api.createNote({ ...noteForm })
      noteMessage.value = '笔记已保存'
    }
    editNote()
    await loadView('notes')
  } catch (err) {
    noteMessage.value = messageOf(err)
  } finally {
    noteBusy.value = false
  }
}

async function removeNote(row: NoteRow) {
  if (!window.confirm(`删除笔记「${row.title}」？`)) return
  try {
    await api.deleteNote(row.id)
    await loadView('notes')
  } catch (err) {
    noteMessage.value = messageOf(err)
  }
}

async function loadAdmin() {
  adminMessage.value = ''
  if (adminTab.value === 'overview') {
    adminOverview.value = await api.adminOverview()
    adminSystem.value = await api.adminSystemInfo()
  }
  if (adminTab.value === 'users') {
    const page = await api.adminUsers(1, 100, adminUserKeyword.value.trim())
    adminUsers.value = page.list
  }
  if (adminTab.value === 'products') adminProducts.value = await api.adminProducts()
  if (adminTab.value === 'indices') adminIndices.value = (await api.adminIndices(1, 100)).list
  if (adminTab.value === 'settings') {
    const settings = await api.adminSettings()
    for (const key of Object.keys(settingsFields)) {
      const value = settings[key]
      settingsFields[key as keyof typeof settingsFields] = value === undefined || value === null ? '' : String(value)
    }
  }
  if (adminTab.value === 'files') adminFiles.value = (await api.adminFiles(1, 100)).list
  if (adminTab.value === 'notes') adminNotes.value = (await api.adminTradingNotes(1, 100)).list
  if (adminTab.value === 'stocks') adminStocksList.value = await api.adminStocks()
  if (adminTab.value === 'transfers') adminTransfers.value = (await api.adminTransfers()).list
  if (adminTab.value === 'notifications') adminNotifications.value = (await api.adminNotifications()).list
  if (adminTab.value === 'versions') adminVersions.value = await api.adminAppVersions()
  if (adminTab.value === 'feedback') adminFeedback.value = (await api.adminFeedback()).list
}

async function adminEditUser(row: AdminProfile) {
  const realName = window.prompt('真实姓名', row.real_name || '')
  if (realName === null) return
  const group = window.prompt('推送分组（test/early/formal）', row.push_group || 'test')
  if (group === null) return
  try {
    await api.adminUpdateUser(row.uid, { real_name: realName, push_group: group })
    adminMessage.value = '用户已更新'
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminToggleUser(row: AdminProfile) {
  try {
    await api.adminUpdateUser(row.uid, { status: row.status ? 0 : 1 })
    adminMessage.value = row.status ? '用户已停用' : '用户已启用'
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminCreateProduct() {
  if (!productForm.name.trim()) {
    adminMessage.value = '请填写产品名称'
    return
  }
  try {
    await api.adminCreateProduct({
      product_type: productForm.product_type,
      name: productForm.name.trim(),
      dividend_method: productForm.dividend_method,
      dividend_ratio: Number(productForm.dividend_ratio) || 0,
      remark: productForm.remark,
      sort_order: Number(productForm.sort_order) || 0,
    })
    adminMessage.value = '产品已创建'
    productForm.name = ''
    productForm.remark = ''
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminSaveProduct(row: AdminProduct) {
  try {
    await api.adminUpdateProduct(row.id, {
      dividend_method: row.dividend_method,
      dividend_ratio: Number(row.dividend_ratio),
      remark: row.remark,
      status: row.status,
      can_disable: row.can_disable,
      sort_order: Number(row.sort_order),
    })
    adminMessage.value = '产品已保存'
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminToggleProduct(row: AdminProduct) {
  try {
    await api.adminUpdateProduct(row.id, { status: row.status ? 0 : 1 })
    adminMessage.value = row.status ? '产品已停用' : '产品已启用'
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminSaveIndex(row: AdminIndexRow) {
  try {
    await api.adminUpdateIndex(row.id, {
      shanghai_index: Number(row.shanghai_index),
      shanghai_change: Number(row.shanghai_change),
      shenzhen_index: Number(row.shenzhen_index),
      shenzhen_change: Number(row.shenzhen_change),
      chinext_index: Number(row.chinext_index),
      chinext_change: Number(row.chinext_change),
    })
    adminMessage.value = `${row.index_date} 指数已保存`
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminSaveSettings() {
  const payload: Record<string, unknown> = {}
  for (const [key, value] of Object.entries(settingsFields)) {
    if (value !== '') payload[key] = value
  }
  try {
    await api.adminSaveSettings(payload)
    adminMessage.value = '系统设置已保存'
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminDeleteFile(row: AdminFileRow) {
  if (!window.confirm(`删除文件「${row.original_name || row.filename}」？`)) return
  try {
    await api.adminDeleteFile(row.id)
    adminMessage.value = '文件记录已删除'
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}


async function adminEditStock(row: StockRow) {
  const price = window.prompt(`修改「${row.stock_name}」现价`, String(row.current_price ?? ''))
  if (price === null) return
  const change = window.prompt('涨跌幅（%，可留空不变）', String(row.change_percent ?? ''))
  if (change === null) return
  try {
    await api.adminUpdateStock(row.id, {
      current_price: Number(price),
      ...(change === '' ? {} : { change_percent: Number(change) }),
    })
    adminMessage.value = `${row.stock_name} 行情已更新`
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function switchAdmin(tab: typeof adminTab.value) {
  adminTab.value = tab
  try {
    await loadAdmin()
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function adminConfirm(row: TransferRow) {
  try {
    await api.adminConfirmTransfer(row.id)
    await loadAdmin()
    adminMessage.value = '已确认'
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

async function sendNotice() {
  if (!noticeForm.title.trim()) {
    adminMessage.value = '请填写通知标题'
    return
  }
  try {
    await api.adminCreateNotification({
      uid: Number(noticeForm.uid || 0),
      type: noticeForm.type,
      title: noticeForm.title,
      content: noticeForm.content,
      link: noticeForm.link,
    })
    noticeForm.title = ''
    noticeForm.content = ''
    noticeForm.link = ''
    await loadAdmin()
    adminMessage.value = '通知已发送'
  } catch (err) {
    adminMessage.value = messageOf(err)
  }
}

onMounted(loadMe)
</script>

<template>
  <div v-if="booting" class="boot">
    <div class="boot-mark">888</div>
    <p>正在连接 MM 账号服务…</p>
  </div>

  <div v-else-if="!user" class="login-page">
    <div class="login-visual">
      <span class="login-tag">888.ZMVIP.CN</span>
      <h1>资产、净值与交易记录，<br /><span>一处统一管理。</span></h1>
      <p>新站沿用 MM 账号体系，登录后自动读取你的会员档案与 888 业务数据。无需重复注册，也不在会上站内保存密码。</p>
      <div class="login-facts">
        <div><strong>MM 账号</strong><span>统一登录</span></div>
        <div><strong>独立业务库</strong><span>PostgreSQL</span></div>
        <div><strong>旧站数据</strong><span>已迁移</span></div>
      </div>
    </div>
    <form class="login-card" @submit.prevent="doLogin">
      <h2>登录 888</h2>
      <p class="muted">使用 MM 用户名或 UID 登录</p>
      <label>
        <span>账号</span>
        <input v-model="loginForm.account" autocomplete="username" placeholder="用户名或 UID" />
      </label>
      <label>
        <span>密码</span>
        <input v-model="loginForm.password" type="password" autocomplete="current-password" placeholder="MM 登录密码" />
      </label>
      <p v-if="loginError" class="form-error">{{ loginError }}</p>
      <button class="button primary block" type="submit" :disabled="loginBusy">
        {{ loginBusy ? '登录中…' : '登录' }}
      </button>
      <p class="login-foot">账号由 MM 统一创建与管理，888 不提供独立注册。</p>
    </form>
  </div>

  <div v-else class="app-shell">
    <aside class="sidebar" :class="{ open: sidebarOpen }">
      <div class="brand">
        <span class="brand-mark">888</span>
        <span><strong>zmvip</strong><small>investment ledger</small></span>
      </div>
      <nav>
        <div v-for="[section, items] in sections" :key="section" class="nav-section">
          <p>{{ section }}</p>
          <button
            v-for="item in items"
            :key="item.id"
            class="nav-link"
            :class="{ active: active === item.id }"
            type="button"
            @click="selectView(item.id)"
          >
            <span class="nav-dot"></span>{{ item.label }}
          </button>
        </div>
      </nav>
      <div class="sidebar-foot">
        <div class="user-chip">
          <span class="avatar">{{ (user.nickname || user.username).slice(0, 1).toUpperCase() }}</span>
          <span><strong>{{ user.nickname || user.username }}</strong><small>UID {{ user.uid }}</small></span>
        </div>
        <button class="text-button" type="button" @click="logout">退出登录</button>
      </div>
    </aside>

    <main class="main">
      <header class="topbar">
        <button class="menu-button" type="button" @click="sidebarOpen = !sidebarOpen">菜单</button>
        <div>
          <p class="eyebrow">{{ nav.find((item) => item.id === active)?.section }}</p>
          <h1>{{ nav.find((item) => item.id === active)?.label }}</h1>
        </div>
        <div class="topbar-actions">
          <span class="pill">{{ user.user_group === 'formal' ? '正式会员' : user.user_group === 'early' ? '早鸟会员' : '测试会员' }}</span>
          <button class="button ghost" type="button" @click="reloadDates">刷新</button>
        </div>
      </header>

      <p v-if="error" class="alert">{{ error }}</p>
      <div v-if="loading" class="loading">加载中…</div>

      <section v-if="active === 'dashboard'" class="view">
        <div class="quick-actions">
          <button class="button" type="button" @click="selectView('assets')">记录资产</button>
          <button class="button" type="button" @click="selectView('transfers')">资金划转</button>
          <button class="button" type="button" @click="selectView('stocks')">添加交易</button>
        </div>

        <div class="stat-grid">
          <article class="stat-card accent">
            <span>总资产</span>
            <strong>¥{{ money(latestAsset?.total_asset) }}</strong>
            <small>{{ latestAsset ? '截至 ' + dateText(latestAsset.asset_date) : '暂无资产记录' }}</small>
          </article>
          <article class="stat-card">
            <span>当前净值</span>
            <strong>{{ latestNet ? Number(latestNet.net_value).toFixed(4) : '—' }}</strong>
            <small>{{ latestNet ? '截至 ' + dateText(latestNet.value_date) : '暂无净值记录' }}</small>
          </article>
          <article class="stat-card">
            <span>今日盈亏</span>
            <strong :class="tone(latestAsset?.daily_profit)">{{ signedMoney(latestAsset?.daily_profit) }}</strong>
            <small :class="tone(latestAsset?.daily_rate)">{{ signedPercent(latestAsset?.daily_rate) }}</small>
          </article>
          <article class="stat-card">
            <span>本周盈亏</span>
            <strong :class="tone(latestAsset?.weekly_profit)">{{ signedMoney(latestAsset?.weekly_profit) }}</strong>
            <small>截至 {{ latestAsset ? dateText(latestAsset.asset_date) : '—' }}</small>
          </article>
          <article class="stat-card">
            <span>本月盈亏</span>
            <strong :class="tone(latestAsset?.monthly_profit)">{{ signedMoney(latestAsset?.monthly_profit) }}</strong>
            <small>截至 {{ latestAsset ? dateText(latestAsset.asset_date) : '—' }}</small>
          </article>
        </div>

        <div class="panel chart-panel">
          <div class="panel-head">
            <div><p class="eyebrow">NET VALUE</p><h2>净值走势</h2></div>
            <div class="period-tabs">
              <button v-for="p in ([['1m','近1月'],['3m','近3月'],['6m','近6月'],['1y','近1年'],['all','全部']] as const)" :key="p[0]" class="button tiny" :class="{ primary: chartPeriod === p[0] }" type="button" @click="setChartPeriod(p[0])">{{ p[1] }}</button>
            </div>
          </div>
          <LineChart :series="netChartSeries" :height="300" />
        </div>

        <div class="two-col">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">MARKET</p><h2>指数行情</h2></div></div>
            <div v-if="overview?.indices" class="indices">
              <div><span>上证指数</span><strong>{{ money(overview.indices.shanghai_index) }}</strong><small :class="tone(overview.indices.shanghai_change)">{{ signedPercent(overview.indices.shanghai_change) }}</small></div>
              <div><span>深证成指</span><strong>{{ money(overview.indices.shenzhen_index) }}</strong><small :class="tone(overview.indices.shenzhen_change)">{{ signedPercent(overview.indices.shenzhen_change) }}</small></div>
              <div><span>创业板指</span><strong>{{ money(overview.indices.chinext_index) }}</strong><small :class="tone(overview.indices.chinext_change)">{{ signedPercent(overview.indices.chinext_change) }}</small></div>
            </div>
            <p v-else class="empty">暂无指数数据</p>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">NOTICES</p><h2>最新通知</h2></div><span class="pill">{{ overview?.unread || 0 }} 未读</span></div>
            <div v-if="overview?.notifications?.length" class="notice-list">
              <button v-for="item in overview.notifications" :key="item.id" type="button" class="notice" @click="selectView('notifications')">
                <strong>{{ item.title }}</strong>
                <span>{{ item.content }}</span>
                <small>{{ dateTime(item.created_at) }}</small>
              </button>
            </div>
            <p v-else class="empty">暂无通知</p>
          </div>
        </div>

        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">HOLDINGS</p><h2>我的持仓</h2></div><button class="button ghost" type="button" @click="selectView('stocks')">查看全部</button></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>股票</th><th>持仓</th><th>成本</th><th>现价</th><th>涨跌幅</th></tr></thead>
              <tbody>
                <tr v-for="row in overview?.my_stocks || []" :key="row.stock_code">
                  <td><strong>{{ row.stock_name || row.stock_code }}</strong><small>{{ row.stock_code }}</small></td>
                  <td>{{ money(row.total_shares) }}</td>
                  <td>{{ money(row.avg_cost) }}</td>
                  <td>{{ money(row.current_price) }}</td>
                  <td :class="tone(row.change_percent)">{{ signedPercent(row.change_percent) }}</td>
                </tr>
                <tr v-if="!overview?.my_stocks?.length"><td colspan="5" class="empty">暂无持仓</td></tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'assets'" class="view">
        <div class="stat-grid assets-stats">
          <article class="stat-card accent">
            <span>最新总资产</span>
            <strong>¥{{ money(latestAssetAll?.total_asset) }}</strong>
            <small>记录日期：{{ latestAssetAll ? dateText(latestAssetAll.asset_date) : '-' }}</small>
          </article>
          <article class="stat-card">
            <span>今日盈亏</span>
            <strong :class="tone(latestAssetAll?.daily_profit)">{{ signedMoney(latestAssetAll?.daily_profit) }}</strong>
          </article>
          <article class="stat-card">
            <span>今日收益率</span>
            <strong :class="tone(latestAssetAll?.daily_rate)">{{ signedPercent(latestAssetAll?.daily_rate) }}</strong>
          </article>
          <article class="stat-card">
            <span>本月盈亏</span>
            <strong :class="tone(latestAssetAll?.monthly_profit)">{{ signedMoney(latestAssetAll?.monthly_profit) }}</strong>
          </article>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">RECORD ASSET</p><h2>记录资产</h2></div></div>
          <div class="form-grid">
            <label><span>日期</span><input v-model="assetForm.asset_date" type="date" /></label>
            <label><span>总资产</span><input v-model="assetForm.total_asset" inputmode="decimal" placeholder="0.00" /></label>
            <label><span>现金</span><input v-model="assetForm.cash" inputmode="decimal" placeholder="0.00" /></label>
            <label><span>股票市值</span><input v-model="assetForm.stock_value" inputmode="decimal" placeholder="0.00" /></label>
            <button class="button primary" type="button" :disabled="assetBusy" @click="submitAsset(false)">{{ assetBusy ? '保存中…' : '保存资产' }}</button>
          </div>
          <p v-if="assetMessage" class="form-message">{{ assetMessage }}</p>
        </div>
        <div class="panel">
          <div class="panel-head">
            <div><p class="eyebrow">ASSETS</p><h2>资产记录</h2></div>
            <div class="date-range"><input v-model="dateFrom" type="date" /><span>至</span><input v-model="dateTo" type="date" /><button class="button" type="button" @click="loadView('assets')">查询</button></div>
          </div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>总资产</th><th>净值</th><th>日盈亏</th><th>日收益率</th><th>上证指数</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="row in pagedAssets" :key="row.id">
                  <td>{{ row.asset_date }}</td>
                  <td>¥{{ money(row.total_asset) }}</td>
                  <td>{{ Number(row.net_value).toFixed(5) }}</td>
                  <td :class="tone(row.daily_profit)">{{ signedMoney(row.daily_profit) }}</td>
                  <td :class="tone(row.daily_rate)">{{ signedPercent(row.daily_rate) }}</td>
                  <td :class="tone(row.shanghai_change)">{{ signedPercent(row.shanghai_change) }}</td>
                  <td><button class="text-button danger" type="button" @click="removeAsset(row)">删除</button></td>
                </tr>
                <tr v-if="!assets.length"><td colspan="7" class="empty">暂无资产记录</td></tr>
              </tbody>
            </table>
          </div>
          <div class="pager">
            <button class="button tiny" type="button" :disabled="assetPage <= 1" @click="assetPage--">上一页</button>
            <span>{{ assetPage }} / {{ assetPageCount }}</span>
            <button class="button tiny" type="button" :disabled="assetPage >= assetPageCount" @click="assetPage++">下一页</button>
            <span class="muted">共 {{ assets.length }} 条</span>
          </div>
        </div>

        <div class="panel">
          <div class="panel-head">
            <div><p class="eyebrow">PROFIT DETAIL</p><h2>收益明细</h2></div>
            <div class="period-tabs">
              <button class="button tiny" :class="{ primary: profitTab === 'day' }" type="button" @click="profitTab = 'day'">日收益</button>
              <button class="button tiny" :class="{ primary: profitTab === 'month' }" type="button" @click="profitTab = 'month'">月收益</button>
              <button class="button tiny" :class="{ primary: profitTab === 'year' }" type="button" @click="profitTab = 'year'">年收益</button>
            </div>
          </div>
          <template v-if="profitTab === 'day'">
            <div class="filter-bar">
              <select v-model="calendarMonth">
                <option v-for="month in calendarMonthOptions" :key="month" :value="month">{{ month }}</option>
              </select>
            </div>
            <div class="table-wrap">
              <table class="calendar-table">
                <thead><tr><th>一</th><th>二</th><th>三</th><th>四</th><th>五</th><th>周</th></tr></thead>
                <tbody>
                  <tr v-for="(row, index) in dayCalendar" :key="index">
                    <td v-for="(cell, ci) in row.cells" :key="ci" :class="tone(cell?.profit)">
                      <template v-if="cell">
                        <small>{{ cell.day }}日</small>
                        <strong>{{ signedMoney(cell.profit) }}</strong>
                      </template>
                      <span v-else class="muted">-</span>
                    </td>
                    <td class="week-total" :class="tone(row.weekly)"><strong>{{ signedMoney(row.weekly) }}</strong></td>
                  </tr>
                  <tr v-if="!dayCalendar.length"><td colspan="6" class="empty">暂无日收益数据</td></tr>
                </tbody>
              </table>
            </div>
          </template>
          <template v-else-if="profitTab === 'month'">
            <div class="filter-bar">
              <select v-model="calendarYear">
                <option v-for="year in calendarYearOptions" :key="year" :value="year">{{ year }}年</option>
              </select>
            </div>
            <div class="table-wrap">
              <table class="calendar-table month-calendar">
                <tbody>
                  <tr v-for="(row, index) in monthCalendar" :key="index">
                    <td v-for="cell in row" :key="cell.month">
                      <small>{{ cell.month }}月</small>
                      <strong :class="tone(cell.profit)">{{ cell.hasData ? signedMoney(cell.profit) : '-' }}</strong>
                    </td>
                  </tr>
                  <tr v-if="!monthCalendar.length"><td class="empty">暂无月收益数据</td></tr>
                </tbody>
              </table>
            </div>
          </template>
          <template v-else>
            <div class="year-profit-grid">
              <article v-for="item in yearCalendar" :key="item.year" class="year-profit">
                <strong>{{ item.year }}年</strong>
                <span :class="tone(item.profit)">{{ signedMoney(item.profit) }}</span>
              </article>
              <p v-if="!yearCalendar.length" class="empty">暂无年收益数据</p>
            </div>
          </template>
        </div>

        <div class="panel chart-panel">
          <div class="panel-head">
            <div><p class="eyebrow">RETURN TREND</p><h2>收益率走势</h2></div>
            <div class="period-tabs">
              <button v-for="p in ([['this_month','本月'],['last_month','上月'],['this_year','今年'],['all','全部'],['custom','自定义']] as const)" :key="p[0]" class="button tiny" :class="{ primary: returnPeriod === p[0] }" type="button" @click="p[0] === 'custom' ? (returnPeriod = 'custom') : loadReturnChart(p[0])">{{ p[1] }}</button>
            </div>
          </div>
          <div v-if="returnPeriod === 'custom'" class="filter-bar">
            <input v-model="returnStart" type="date" /><span>至</span><input v-model="returnEnd" type="date" />
            <button class="button tiny primary" type="button" :disabled="returnBusy || !returnStart || !returnEnd" @click="loadReturnChart('custom', returnStart, returnEnd)">确定</button>
          </div>
          <div class="return-stats">
            <div class="return-box">
              <strong>我的账户</strong>
              <div><span>累计涨幅</span><b :class="tone(returnChart?.my_cumulative_return)">{{ signedPercent(returnChart?.my_cumulative_return) }}</b></div>
              <div><span>当日涨幅</span><b :class="tone(returnChart?.my_daily_return)">{{ signedPercent(returnChart?.my_daily_return) }}</b></div>
            </div>
            <div class="return-box">
              <strong>上证指数</strong>
              <div><span>累计涨幅</span><b :class="tone(returnChart?.shanghai_cumulative_return)">{{ signedPercent(returnChart?.shanghai_cumulative_return) }}</b></div>
              <div><span>当日涨幅</span><b :class="tone(returnChart?.shanghai_daily_return)">{{ signedPercent(returnChart?.shanghai_daily_return) }}</b></div>
            </div>
            <div class="return-box">
              <strong>跑赢上证指数</strong>
              <div class="outperform"><b :class="tone(returnChart?.outperform)">{{ signedPercent(returnChart?.outperform) }}</b></div>
            </div>
          </div>
          <LineChart :series="returnSeries" :height="340" />
        </div>
      </section>

      <section v-else-if="active === 'net'" class="view">
        <div class="stat-grid net-stats">
          <article class="stat-card accent"><span>当前净值</span><strong>{{ latestNetRow ? Number(latestNetRow.net_value).toFixed(5) : '-' }}</strong><small>{{ latestNetRow ? '截至 ' + dateText(latestNetRow.value_date) : '暂无净值记录' }}</small></article>
          <article class="stat-card"><span>当前份额</span><strong>{{ latestNetRow ? money(latestNetRow.total_shares) : '-' }}</strong><small>份</small></article>
          <article class="stat-card"><span>总资产</span><strong>¥{{ latestNetRow ? money(latestNetRow.total_asset) : '-' }}</strong><small>当前净值 × 份额</small></article>
        </div>
        <div class="panel chart-panel">
          <div class="panel-head"><div><p class="eyebrow">NET VALUE</p><h2>净值走势图</h2></div>
            <div class="panel-tools">
              <div class="period-tabs">
                <button v-for="p in ([['1m','近1月'],['3m','近3月'],['6m','近6月'],['1y','近1年'],['all','全部']] as const)" :key="p[0]" class="button tiny" :class="{ primary: netPeriod === p[0] }" type="button" @click="setNetPeriod(p[0])">{{ p[1] }}</button>
              </div>
              <div class="date-range"><input v-model="netFrom" type="date" /><span>至</span><input v-model="netTo" type="date" /><button class="button" type="button" @click="loadView('net')">查询</button></div>
            </div>
          </div>
          <LineChart :series="netValueSeries" :height="340" />
        </div>
        <div class="two-col">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">DETAIL</p><h2>净值记录</h2></div><span class="muted">共 {{ netValues.length }} 条</span></div>
            <div class="table-wrap">
              <table>
                <thead><tr><th>日期</th><th>净值</th><th>份额</th><th>总资产</th><th>日涨跌</th></tr></thead>
                <tbody>
                  <tr v-for="row in pagedNet" :key="row.id">
                    <td>{{ row.value_date }}</td><td><strong>{{ Number(row.net_value).toFixed(5) }}</strong></td><td>{{ money(row.total_shares) }}</td>
                    <td>¥{{ money(row.total_asset) }}</td><td :class="tone(row.daily_change)">{{ signedPercent(row.daily_change) }}</td>
                  </tr>
                  <tr v-if="!netValues.length"><td colspan="5" class="empty">暂无净值记录</td></tr>
                </tbody>
              </table>
            </div>
            <div class="pager">
              <button class="button tiny" type="button" :disabled="netPage <= 1" @click="netPage--">上一页</button>
              <span>{{ netPage }} / {{ netPageCount }}</span>
              <button class="button tiny" type="button" :disabled="netPage >= netPageCount" @click="netPage++">下一页</button>
            </div>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">TRANSFER STATS</p><h2>资金划转统计</h2></div><span class="muted">共 {{ transferStatTotal }} 天</span></div>
            <div class="table-wrap">
              <table>
                <thead><tr><th>日期</th><th>转入</th><th>转出</th><th>净额</th></tr></thead>
                <tbody>
                  <tr v-for="row in transferStats" :key="row.transfer_date">
                    <td>{{ row.transfer_date }}</td>
                    <td :class="row.total_in > 0 ? 'up' : ''">{{ row.total_in > 0 ? '+¥' + money(row.total_in) : '-' }}</td>
                    <td :class="row.total_out > 0 ? 'down' : ''">{{ row.total_out > 0 ? '-¥' + money(row.total_out) : '-' }}</td>
                    <td :class="tone(row.net_amount)">{{ signedMoney(row.net_amount) }}</td>
                  </tr>
                  <tr v-if="!transferStats.length"><td colspan="4" class="empty">暂无资金划转记录</td></tr>
                </tbody>
              </table>
            </div>
            <div class="pager">
              <button class="button tiny" type="button" :disabled="transferStatPage <= 1" @click="goTransferStatPage(transferStatPage - 1)">上一页</button>
              <span>{{ transferStatPage }} / {{ Math.max(1, Math.ceil(transferStatTotal / pageSize)) }}</span>
              <button class="button tiny" type="button" :disabled="transferStatPage >= Math.ceil(transferStatTotal / pageSize)" @click="goTransferStatPage(transferStatPage + 1)">下一页</button>
            </div>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'stocks'" class="view">
        <div class="index-grid">
          <article v-for="row in indices.slice(0, 1)" :key="row.id" class="stat-card"><span>上证指数</span><strong>{{ money(row.shanghai_index) }}</strong><small :class="tone(row.shanghai_change)">{{ signedPercent(row.shanghai_change) }}</small></article>
          <article v-for="row in indices.slice(0, 1)" :key="`s-${row.id}`" class="stat-card"><span>深证成指</span><strong>{{ money(row.shenzhen_index) }}</strong><small :class="tone(row.shenzhen_change)">{{ signedPercent(row.shenzhen_change) }}</small></article>
          <article v-for="row in indices.slice(0, 1)" :key="`c-${row.id}`" class="stat-card"><span>创业板指</span><strong>{{ money(row.chinext_index) }}</strong><small :class="tone(row.chinext_change)">{{ signedPercent(row.chinext_change) }}</small></article>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">MY POSITIONS</p><h2>我的持仓</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>股票</th><th>持仓</th><th>成本</th><th>成本金额</th><th>现价</th><th>涨跌幅</th></tr></thead>
              <tbody>
                <tr v-for="row in positions" :key="row.id"><td><strong>{{ row.stock_name || row.stock_code }}</strong><small>{{ row.stock_code }}</small></td><td>{{ money(row.total_shares) }}</td><td>{{ money(row.avg_cost) }}</td><td>¥{{ money(row.total_cost) }}</td><td>{{ money(row.current_price) }}</td><td :class="tone(row.change_percent)">{{ signedPercent(row.change_percent) }}</td></tr>
                <tr v-if="!positions.length"><td colspan="6" class="empty">暂无持仓</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">NEW TRADE</p><h2>添加交易</h2></div></div>
          <div class="form-grid">
            <label><span>方向</span><select v-model="txForm.trade_type"><option value="buy">买入</option><option value="sell">卖出</option></select></label>
            <label><span>股票代码</span><input v-model="txForm.stock_code" placeholder="如 600519" /></label>
            <label><span>交易日期</span><input v-model="txForm.trade_date" type="date" /></label>
            <label><span>价格</span><input v-model="txForm.trade_price" inputmode="decimal" placeholder="0.00" /></label>
            <label><span>数量</span><input v-model="txForm.shares" inputmode="decimal" placeholder="0" /></label>
            <label class="full"><span>备注</span><input v-model="txForm.notes" placeholder="可选" /></label>
            <button class="button primary" type="button" :disabled="txBusy" @click="submitTransaction">{{ txBusy ? '保存中…' : '保存交易' }}</button>
          </div>
          <p v-if="txMessage" class="form-message">{{ txMessage }}</p>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">TRANSACTIONS</p><h2>交易记录</h2></div><span class="muted">共 {{ txTotal }} 条</span></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>股票</th><th>方向</th><th>价格</th><th>数量</th><th>佣金</th><th>印花税</th><th>过户费</th><th>总金额</th><th>备注</th></tr></thead>
              <tbody>
                <tr v-for="row in transactions" :key="row.id">
                  <td>{{ row.trade_date }}</td><td>{{ row.stock_name || row.stock_code }}</td>
                  <td><span class="tag" :class="{ ok: row.trade_type === 'buy' }">{{ row.trade_type === 'buy' ? '买入' : '卖出' }}</span></td>
                  <td>{{ money(row.trade_price) }}</td><td>{{ money(row.shares) }}</td><td>¥{{ money(row.commission) }}</td>
                  <td>¥{{ money(row.stamp_duty) }}</td><td>¥{{ money(row.transfer_fee) }}</td><td>¥{{ money(row.total_amount) }}</td><td>{{ row.notes || '—' }}</td>
                </tr>
                <tr v-if="!transactions.length"><td colspan="10" class="empty">暂无交易记录</td></tr>
              </tbody>
            </table>
          </div>
          <div class="pager">
            <button class="button tiny" type="button" :disabled="txPage <= 1" @click="txGoPage(txPage - 1)">上一页</button>
            <span>{{ txPage }} / {{ Math.max(1, Math.ceil(txTotal / pageSize)) }}</span>
            <button class="button tiny" type="button" :disabled="txPage >= Math.ceil(txTotal / pageSize)" @click="txGoPage(txPage + 1)">下一页</button>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">TRADE SETTINGS</p><h2>交易设置</h2></div></div>
          <div class="form-grid">
            <label><span>默认佣金（元）</span><input v-model="settingsForm.default_commission" inputmode="decimal" /></label>
            <label><span>佣金比例（万分之）</span><input v-model="settingsForm.commission_rate_bp" inputmode="decimal" /></label>
            <label><span>最低佣金（元）</span><input v-model="settingsForm.min_commission" inputmode="decimal" /></label>
            <label><span>印花税（‰）</span><input v-model="settingsForm.stamp_duty_rate_permille" inputmode="decimal" /></label>
            <label><span>沪市过户费（万分之）</span><input v-model="settingsForm.sh_transfer_fee_rate_bp" inputmode="decimal" /></label>
            <label><span>深市过户费（万分之）</span><input v-model="settingsForm.sz_transfer_fee_rate_bp" inputmode="decimal" /></label>
            <button class="button primary" type="button" :disabled="settingsBusy" @click="saveSettings">{{ settingsBusy ? '保存中…' : '保存设置' }}</button>
          </div>
          <p v-if="settingsMessage" class="form-message">{{ settingsMessage }}</p>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">WATCHLIST</p><h2>自选股</h2></div>
            <div class="inline-form"><input v-model="watchForm.stock_code" placeholder="如 600519" /><button class="button primary" type="button" @click="addWatch">添加自选</button></div>
          </div>
          <p v-if="watchMessage" class="form-message">{{ watchMessage }}</p>
          <div class="table-wrap">
            <table>
              <thead><tr><th>股票</th><th>现价</th><th>涨跌幅</th><th></th></tr></thead>
              <tbody>
                <tr v-for="row in watchlist" :key="row.id"><td><strong>{{ row.stock_name || row.stock_code }}</strong><small>{{ row.stock_code }}</small></td><td>{{ money(row.current_price) }}</td><td :class="tone(row.change_percent)">{{ signedPercent(row.change_percent) }}</td><td><button class="text-button danger" type="button" @click="removeWatch(row)">移除</button></td></tr>
                <tr v-if="!watchlist.length"><td colspan="4" class="empty">暂无自选股</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">MARKET</p><h2>行情列表</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>代码</th><th>名称</th><th>现价</th><th>昨收</th><th>涨跌幅</th><th>成交额</th><th>更新时间</th></tr></thead>
              <tbody>
                <tr v-for="row in stocks" :key="row.id"><td>{{ row.stock_code }}</td><td>{{ row.stock_name }}</td><td>{{ money(row.current_price) }}</td><td>{{ money(row.prev_close) }}</td><td :class="tone(row.change_percent)">{{ signedPercent(row.change_percent) }}</td><td>¥{{ money(row.amount) }}</td><td>{{ dateTime(row.last_update) }}</td></tr>
                <tr v-if="!stocks.length"><td colspan="7" class="empty">暂无行情</td></tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'ttrading'" class="view">
        <div class="panel placeholder">
          <p class="eyebrow">T-TRADING</p>
          <h2>做T记录</h2>
          <p class="muted">功能正在开发中，敬请期待…</p>
        </div>
      </section>

      <section v-else-if="active === 'transfers'" class="view">
        <p v-if="fundMessage" class="form-message">{{ fundMessage }}</p>
        <div v-if="fund?.pending_transfers?.length" class="panel">
          <div class="panel-head"><div><p class="eyebrow">PENDING</p><h2>待处理资金记录</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>类型</th><th>投资人</th><th>产品</th><th>金额</th><th>备注</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="row in fund.pending_transfers" :key="row.id">
                  <td>{{ row.transfer_date }}</td>
                  <td><span class="tag ok">{{ row.transfer_type === 'in' ? '买入' : '赎回' }}</span></td>
                  <td>{{ row.investor_name || row.to_uid }}</td>
                  <td>{{ row.product_id || '—' }}</td>
                  <td>¥{{ money(row.amount) }}</td>
                  <td>{{ row.notes || '—' }}</td>
                  <td>
                    <button class="button tiny" type="button" :disabled="fundBusy" @click="fundTransferAction(row.id, 'confirm', '确认')">确认</button>
                    <button class="button tiny danger" type="button" :disabled="fundBusy" @click="fundTransferAction(row.id, 'reject', '拒绝')">拒绝</button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
        <div v-if="fund?.pending_change_requests?.length" class="panel">
          <div class="panel-head"><div><p class="eyebrow">CHANGE REQUESTS</p><h2>待确认的修改请求</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>投资人</th><th>修改内容</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="req in fund.pending_change_requests" :key="req.id">
                  <td>{{ req.investor_name || req.investor_id }}</td>
                  <td>
                    <div v-if="req.old_start_date !== req.new_start_date">开始日期：{{ req.old_start_date }} → <strong>{{ req.new_start_date }}</strong></div>
                    <div v-if="req.old_notes !== req.new_notes">备注：{{ req.old_notes || '无' }} → <strong>{{ req.new_notes || '无' }}</strong></div>
                  </td>
                  <td>
                    <button class="button tiny" type="button" @click="changeRequestAction(req, 'confirm')">确认</button>
                    <button class="button tiny danger" type="button" @click="changeRequestAction(req, 'reject')">拒绝</button>
                    <button class="text-button" type="button" @click="changeRequestAction(req, 'cancel')">撤销</button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="dividend-card">
          <div class="dividend-head"><h2>我的分红</h2></div>
          <div class="dividend-grid">
            <div class="dividend-item"><span>总资产</span><strong>¥{{ money(fund?.dividends.total_asset) }}</strong><small>净值总资产 - 投资人总资产</small></div>
            <div class="dividend-item"><span>盈亏</span><strong :class="tone(fund?.dividends.profit)">{{ signedMoney(fund?.dividends.profit) }}</strong><small>净值总资产 - 投资人总资产</small></div>
            <div class="dividend-item"><span>明细</span><div class="dividend-detail"><small>净值总资产：<b>¥{{ money(fund?.dividends.net_value_total) }}</b></small><small>投资人总资产：<b>¥{{ money(fund?.dividends.investor_total) }}</b></small></div></div>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">INVESTMENTS</p><h2>投资记录</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>投资用户</th><th>产品名称</th><th>本金</th><th>份额</th><th>总资产</th><th>盈亏</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="row in (fund?.investor_records || [])" :key="row.investor_id + row.product_id">
                  <td>{{ row.investor_name || 'ID:' + row.investor_id }} (ID:{{ row.investor_id }})</td>
                  <td>{{ row.product_id || '-' }}</td>
                  <td>¥{{ money(row.principal) }}</td>
                  <td>{{ money(row.shares) }}</td>
                  <td>¥{{ money(row.total_asset) }}</td>
                  <td :class="tone(row.profit)">{{ signedMoney(row.profit) }}</td>
                  <td><button class="text-button" type="button" @click="fundDetail = null; openFundDetail(row)">详情</button></td>
                </tr>
                <tr v-if="!(fund?.investor_records || []).length"><td colspan="7" class="empty">暂无投资记录</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">FUND RECORDS</p><h2>资金记录</h2></div><span class="muted">共 {{ fund?.total || 0 }} 条</span></div>
          <div class="filter-bar">
            <input v-model="fundFilters.date" type="date" />
            <select v-model="fundFilters.product"><option value="">全部产品</option><option v-for="p in (fund?.all_products || [])" :key="p.product_id" :value="p.product_id">{{ p.product_id }}</option></select>
            <select v-model="fundFilters.investor"><option value="">全部投资人</option><option v-for="inv in (fund?.all_investors || [])" :key="inv.id" :value="inv.id">{{ inv.real_name || inv.id }}</option></select>
            <select v-model="fundFilters.type"><option value="">全部类型</option><option value="in">买入</option><option value="out">赎回</option></select>
            <button class="button tiny" type="button" @click="reloadFund">查询</button>
            <button class="text-button" type="button" @click="Object.assign(fundFilters, { date: '', product: '', investor: '', type: '' }); reloadFund()">重置</button>
          </div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>产品</th><th>投资人</th><th>类型</th><th>金额</th><th>份额</th><th>剩余份额</th><th>单价</th><th>状态</th><th>备注</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="row in (fund?.transfers || [])" :key="row.id">
                  <td>{{ row.transfer_date }}</td>
                  <td>{{ row.product_id || '—' }}</td>
                  <td>{{ row.notes === '初始资金' ? '—' : (row.investor_name || row.to_uid) }}</td>
                  <td><span class="tag" :class="{ ok: row.transfer_type === 'in' }">{{ row.transfer_type === 'in' ? '买入' : '赎回' }}</span></td>
                  <td :class="tone(row.transfer_type === 'in' ? row.amount : -row.amount)">{{ row.transfer_type === 'in' ? '+' : '-' }}¥{{ money(row.amount) }}</td>
                  <td>{{ money(row.shares) }}</td>
                  <td>{{ money(row.remaining_shares) }}</td>
                  <td>{{ Number(row.price_per_share).toFixed(5) }}</td>
                  <td>
                    <span v-if="row.delete_requested === 1" class="tag">{{ row.delete_requester_id === user.uid ? '待对方确认删除' : '待我确认删除' }}</span>
                    <span v-else class="tag ok">已确认</span>
                  </td>
                  <td>{{ row.notes || '—' }}</td>
                  <td>
                    <template v-if="row.notes === '初始资金'"><span class="muted">系统初始</span></template>
                    <template v-else-if="row.delete_requested === 1">
                      <button v-if="row.delete_requester_id === user.uid" class="text-button" type="button" :disabled="fundBusy" @click="fundTransferAction(row.id, 'delete-cancel', '撤销删除申请')">撤销</button>
                      <button v-else class="text-button danger" type="button" :disabled="fundBusy" @click="fundTransferAction(row.id, 'delete-confirm', '确认删除')">确认删除</button>
                    </template>
                    <button v-else class="text-button danger" type="button" :disabled="fundBusy" @click="fundTransferAction(row.id, 'delete-request', '申请删除')">申请删除</button>
                  </td>
                </tr>
                <tr v-if="!(fund?.transfers || []).length"><td colspan="11" class="empty">暂无资金记录</td></tr>
              </tbody>
            </table>
          </div>
          <div class="pager">
            <button class="button tiny" type="button" :disabled="fundPage <= 1" @click="goFundPage(fundPage - 1)">上一页</button>
            <span>{{ fundPage }} / {{ Math.max(1, Math.ceil((fund?.total || 0) / pageSize)) }}</span>
            <button class="button tiny" type="button" :disabled="fundPage >= Math.ceil((fund?.total || 0) / pageSize)" @click="goFundPage(fundPage + 1)">下一页</button>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">INVESTORS</p><h2>我的投资人</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>投资人</th><th>份额</th><th>开始日期</th><th>结束日期</th><th>状态</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="inv in (fund?.investors || [])" :key="inv.id">
                  <td><strong>{{ inv.real_name || 'ID:' + inv.investor_id }}</strong><small>ID: {{ inv.investor_id }}</small></td>
                  <td>{{ money(inv.total_shares) }}</td>
                  <td>{{ inv.start_date }}</td>
                  <td>{{ inv.end_date || '-' }}</td>
                  <td><span class="tag" :class="{ ok: inv.status === 'active' }">{{ inv.status === 'active' ? '活跃' : '已停止' }}</span></td>
                  <td>
                    <template v-if="inv.status === 'active'">
                      <button class="text-button" type="button" @click="openFundEdit(inv.id, inv.start_date, inv.notes)">修改</button>
                      <button class="text-button danger" type="button" @click="removeFundInvestor(inv)">移除</button>
                    </template>
                    <span v-else class="muted">-</span>
                  </td>
                </tr>
                <tr v-if="!(fund?.investors || []).length"><td colspan="6" class="empty">暂无投资人</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">PRODUCTS</p><h2>基金产品管理</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>产品名称</th><th>类型</th><th>分红方式</th><th>比例/费率</th><th>状态</th><th>备注</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="p in (fund?.products || [])" :key="p.id">
                  <td><strong>{{ p.display_name }}</strong></td>
                  <td><span class="tag">{{ p.product_type === 'A' ? 'A类' : 'B类' }}</span></td>
                  <td>{{ p.dividend_method }}</td>
                  <td>{{ Number(p.dividend_ratio).toFixed(2) }}%</td>
                  <td><span class="tag" :class="{ ok: p.user_status }">{{ p.user_status ? '已启用' : '已禁用' }}</span></td>
                  <td>{{ p.remark || '-' }}</td>
                  <td><button v-if="p.can_disable" class="text-button" type="button" @click="toggleFundProduct(p.id)">{{ p.user_status ? '禁用' : '启用' }}</button><span v-else class="muted">不可禁用</span></td>
                </tr>
                <tr v-if="!(fund?.products || []).length"><td colspan="7" class="empty">暂无产品</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div v-if="fundDetailBusy" class="loading">加载详情中…</div>
        <div v-if="fundDetail" class="panel detail-panel">
          <div class="panel-head">
            <div><p class="eyebrow">INVESTOR DETAIL</p><h2>{{ fundDetail.investor_name || fundDetail.investor_id }} · {{ fundDetail.product.product_name }}</h2></div>
            <button class="text-button" type="button" @click="fundDetail = null">关闭</button>
          </div>
          <div class="detail-meta">
            <div><span>产品名称</span><strong>{{ fundDetail.product.product_id }}</strong></div>
            <div><span>分红方式</span><strong>{{ fundDetail.product.dividend_method || '-' }}</strong></div>
            <div><span>{{ fundDetail.product.product_type === 'A' ? '分红比例' : '费率' }}</span><strong>{{ Number(fundDetail.product.dividend_ratio).toFixed(2) }}%</strong></div>
            <div><span>当前净值</span><strong>{{ Number(fundDetail.net_value).toFixed(5) }}</strong></div>
            <div><span>开始日期</span><strong>{{ fundDetail.start_date }}</strong></div>
          </div>
          <div class="panel-head inner"><div><p class="eyebrow">NET VALUE</p><h2>净值走势图</h2></div></div>
          <LineChart
            :series="[
              { name: '净值', points: fundDetail.net_series.map((i) => ({ label: i.date.slice(5), value: i.value })), color: '#4dabf7', axis: 'left', fill: false, valueFormatter: (v: number) => v.toFixed(4) },
              { name: '收益率(%)', points: fundDetail.return_series.map((i) => ({ label: i.date.slice(5), value: i.value })), color: '#ff69b4', axis: 'right', fill: false, valueFormatter: (v: number) => (v >= 0 ? '+' : '') + v.toFixed(2) + '%' },
            ]"
            :height="260"
          />
          <div class="panel-head inner"><div><p class="eyebrow">ASSETS</p><h2>资产记录</h2></div></div>
          <div class="table-wrap"><table><thead><tr><th>日期</th><th>净值</th><th>份额</th><th>本金</th><th>总资产</th><th>日盈亏</th><th>日收益率</th></tr></thead><tbody>
            <tr v-for="row in fundDetail.assets" :key="row.date"><td>{{ row.date }}</td><td>{{ Number(row.net_value).toFixed(5) }}</td><td>{{ money(row.shares) }}</td><td>¥{{ money(row.principal) }}</td><td>¥{{ money(row.total_asset) }}</td><td :class="tone(row.daily_profit)">{{ signedMoney(row.daily_profit) }}</td><td :class="tone(row.daily_rate)">{{ signedPercent(row.daily_rate) }}</td></tr>
            <tr v-if="!fundDetail.assets.length"><td colspan="7" class="empty">暂无资产记录</td></tr>
          </tbody></table></div>
          <div class="panel-head inner"><div><p class="eyebrow">FUND RECORDS</p><h2>资金记录</h2></div></div>
          <div class="table-wrap"><table><thead><tr><th>日期</th><th>类型</th><th>金额</th><th>交易份额</th><th>剩余份额</th><th>单价</th><th>状态</th><th>备注</th></tr></thead><tbody>
            <tr v-for="row in fundDetail.transfers" :key="row.id"><td>{{ row.transfer_date }}</td><td>{{ row.transfer_type === 'in' ? '买入' : '赎回' }}</td><td>¥{{ money(row.amount) }}</td><td>{{ money(row.shares) }}</td><td>{{ money(row.remaining_shares) }}</td><td>{{ Number(row.price_per_share).toFixed(5) }}</td><td>{{ row.confirmed ? '已确认' : '待确认' }}</td><td>{{ row.notes || '-' }}</td></tr>
            <tr v-if="!fundDetail.transfers.length"><td colspan="8" class="empty">暂无资金记录</td></tr>
          </tbody></table></div>
        </div>
        <div v-if="fundEdit.open" class="panel">
          <div class="panel-head"><div><p class="eyebrow">EDIT INVESTOR</p><h2>修改投资人信息</h2></div><button class="text-button" type="button" @click="fundEdit.open = false">关闭</button></div>
          <div class="form-grid">
            <label><span>开始日期</span><input v-model="fundEdit.start_date" type="date" /></label>
            <label class="full"><span>备注</span><input v-model="fundEdit.notes" placeholder="可选" /></label>
            <label><span>交易密码</span><input v-model="fundEdit.password" type="password" inputmode="numeric" placeholder="请输入交易密码" /></label>
            <button class="button primary" type="button" :disabled="fundBusy" @click="submitFundEdit">{{ fundBusy ? '提交中…' : '提交修改请求' }}</button>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'products'" class="view">
        <p v-if="investMessage" class="form-message">{{ investMessage }}</p>
        <div v-if="investDetailBusy" class="loading">加载详情中…</div>
        <div v-if="investDetail" class="panel detail-panel">
          <div class="panel-head">
            <div><p class="eyebrow">INVESTMENT DETAIL</p><h2>{{ investDetail.manager_name || investDetail.manager_id }} · {{ investDetail.product.product_name }}</h2></div>
            <button class="text-button" type="button" @click="investDetail = null">关闭</button>
          </div>
          <div class="detail-meta">
            <div><span>产品名称</span><strong>{{ investDetail.product.product_id }}</strong></div>
            <div><span>分红方式</span><strong>{{ investDetail.product.dividend_method || '-' }}</strong></div>
            <div><span>{{ investDetail.product.product_type === 'A' ? '分红比例' : '费率' }}</span><strong>{{ Number(investDetail.product.dividend_ratio).toFixed(2) }}%</strong></div>
            <div><span>当前净值</span><strong>{{ Number(investDetail.net_value).toFixed(5) }}</strong></div>
            <div><span>开始日期</span><strong>{{ investDetail.start_date }}</strong></div>
          </div>
          <div class="panel-head inner"><div><p class="eyebrow">NET VALUE</p><h2>净值走势图</h2></div></div>
          <LineChart
            :series="[
              { name: '净值', points: investDetail.net_series.map((i) => ({ label: i.date.slice(5), value: i.value })), color: '#4dabf7', axis: 'left', fill: false, valueFormatter: (v: number) => v.toFixed(4) },
              { name: '收益率(%)', points: investDetail.return_series.map((i) => ({ label: i.date.slice(5), value: i.value })), color: '#ff69b4', axis: 'right', fill: false, valueFormatter: (v: number) => (v >= 0 ? '+' : '') + v.toFixed(2) + '%' },
            ]"
            :height="260"
          />
          <div class="panel-head inner"><div><p class="eyebrow">ASSETS</p><h2>资产记录</h2></div></div>
          <div class="table-wrap"><table><thead><tr><th>日期</th><th>净值</th><th>份额</th><th>本金</th><th>总资产</th><th>日盈亏</th><th>日收益率</th></tr></thead><tbody>
            <tr v-for="row in investDetail.assets" :key="row.date"><td>{{ row.date }}</td><td>{{ Number(row.net_value).toFixed(5) }}</td><td>{{ money(row.shares) }}</td><td>¥{{ money(row.principal) }}</td><td>¥{{ money(row.total_asset) }}</td><td :class="tone(row.daily_profit)">{{ signedMoney(row.daily_profit) }}</td><td :class="tone(row.daily_rate)">{{ signedPercent(row.daily_rate) }}</td></tr>
            <tr v-if="!investDetail.assets.length"><td colspan="7" class="empty">暂无资产记录</td></tr>
          </tbody></table></div>
          <div class="panel-head inner"><div><p class="eyebrow">FUND RECORDS</p><h2>资金记录</h2></div></div>
          <div class="table-wrap"><table><thead><tr><th>日期</th><th>类型</th><th>金额</th><th>交易份额</th><th>剩余份额</th><th>单价</th><th>状态</th><th>备注</th></tr></thead><tbody>
            <tr v-for="row in investDetail.transfers" :key="row.id"><td>{{ row.transfer_date }}</td><td>{{ row.transfer_type === 'in' ? '买入' : '赎回' }}</td><td>¥{{ money(row.amount) }}</td><td>{{ money(row.shares) }}</td><td>{{ money(row.remaining_shares) }}</td><td>{{ Number(row.price_per_share).toFixed(5) }}</td><td>{{ row.confirmed ? '已确认' : '待确认' }}</td><td>{{ row.notes || '-' }}</td></tr>
            <tr v-if="!investDetail.transfers.length"><td colspan="8" class="empty">暂无资金记录</td></tr>
          </tbody></table></div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">ADD RECORD</p><h2>申请添加记录</h2></div></div>
          <div class="form-grid">
            <label><span>基金经理</span>
              <select v-model="investForm.manager_id">
                <option value="">请选择基金经理</option>
                <option v-for="m in (investOptions?.managers || [])" :key="m.id" :value="m.id">{{ m.real_name || ('ID:' + m.id) }} (ID:{{ m.id }})</option>
              </select>
            </label>
            <label><span>产品</span>
              <select v-model="investForm.product_id">
                <option value="">请选择产品</option>
                <option v-for="p in (investOptions?.products || [])" :key="p.id" :value="p.name">{{ p.product_type }}类 · {{ p.name }}（{{ Number(p.dividend_ratio).toFixed(2) }}%）</option>
              </select>
            </label>
            <label><span>记录日期</span><input v-model="investForm.transfer_date" type="date" /></label>
            <label><span>金额</span><input v-model="investForm.amount" inputmode="decimal" placeholder="0.00" /></label>
            <label><span>交易密码</span><input v-model="investForm.password" type="password" inputmode="numeric" placeholder="请输入交易密码" /></label>
            <label class="full"><span>备注</span><input v-model="investForm.notes" placeholder="可选" /></label>
            <button class="button primary" type="button" :disabled="investAddBusy" @click="submitInvestRequest">{{ investAddBusy ? '提交中…' : '申请添加记录' }}</button>
          </div>
        </div>
        <div class="index-grid">
          <article class="stat-card"><span>投资总资产</span><strong>¥{{ money(invest?.totals.total_asset) }}</strong></article>
          <article class="stat-card"><span>投资本金</span><strong>¥{{ money(invest?.totals.total_principal) }}</strong></article>
          <article class="stat-card"><span>累计盈亏</span><strong :class="tone(invest?.totals.total_profit)">{{ signedMoney(invest?.totals.total_profit) }}</strong></article>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">MY INVESTMENTS</p><h2>我的对外投资基金</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>基金经理</th><th>产品</th><th>本金</th><th>份额</th><th>总资产</th><th>盈亏</th><th>日盈亏</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="row in (invest?.invest_records || [])" :key="row.manager_id + row.product_id">
                  <td>{{ row.manager_name || 'ID:' + row.manager_id }} (ID:{{ row.manager_id }})</td>
                  <td>{{ row.product_id || '-' }}</td>
                  <td>¥{{ money(row.principal) }}</td>
                  <td>{{ money(row.shares) }}</td>
                  <td>¥{{ money(row.total_asset) }}</td>
                  <td :class="tone(row.profit)">{{ signedMoney(row.profit) }}</td>
                  <td :class="tone(row.daily_profit)">{{ signedMoney(row.daily_profit) }}</td>
                  <td><button class="text-button" type="button" @click="investDetail = null; openInvestDetail(row)">详情</button></td>
                </tr>
                <tr v-if="!(invest?.invest_records || []).length"><td colspan="8" class="empty">暂无投资记录</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">MANAGERS</p><h2>基金经理</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>基金经理</th><th>本金</th><th>份额</th><th>分红比例</th><th>开始日期</th><th>状态</th></tr></thead>
              <tbody>
                <tr v-for="m in (invest?.managers || [])" :key="m.manager_id">
                  <td><strong>{{ m.real_name || 'ID:' + m.manager_id }}</strong><small>ID: {{ m.manager_id }}</small></td>
                  <td>¥{{ money(m.principal) }}</td>
                  <td>{{ money(m.shares) }}</td>
                  <td>{{ m.share_ratio }}%</td>
                  <td>{{ m.start_date }}</td>
                  <td><span class="tag ok">{{ m.status === 'active' ? '活跃' : m.status }}</span></td>
                </tr>
                <tr v-if="!(invest?.managers || []).length"><td colspan="6" class="empty">暂无基金经理</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div v-if="invest?.pending_transfers?.length" class="panel">
          <div class="panel-head"><div><p class="eyebrow">PENDING</p><h2>待确认资金记录</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>基金经理</th><th>类型</th><th>金额</th><th>产品</th><th>备注</th></tr></thead>
              <tbody>
                <tr v-for="row in invest.pending_transfers" :key="row.id">
                  <td>{{ row.transfer_date }}</td>
                  <td>{{ row.manager_name || row.from_uid }}</td>
                  <td>{{ row.transfer_type === 'in' ? '买入' : '赎回' }}</td>
                  <td>¥{{ money(row.amount) }}</td>
                  <td>{{ row.product_id || '—' }}</td>
                  <td>{{ row.notes || '—' }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">FUND RECORDS</p><h2>资金记录</h2></div><span class="muted">共 {{ invest?.total || 0 }} 条</span></div>
          <div class="filter-bar">
            <input v-model="investFilters.date" type="date" />
            <select v-model="investFilters.product"><option value="">全部产品</option><option v-for="p in (invest?.all_products || [])" :key="p.product_id" :value="p.product_id">{{ p.product_id }}</option></select>
            <select v-model="investFilters.manager"><option value="">全部基金经理</option><option v-for="m in (invest?.all_managers || [])" :key="m.id" :value="m.id">{{ m.real_name || m.id }}</option></select>
            <select v-model="investFilters.type"><option value="">全部类型</option><option value="in">买入</option><option value="out">赎回</option></select>
            <button class="button tiny" type="button" @click="reloadInvest">查询</button>
            <button class="text-button" type="button" @click="Object.assign(investFilters, { date: '', product: '', manager: '', type: '' }); reloadInvest()">重置</button>
          </div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>经理</th><th>产品</th><th>类型</th><th>金额</th><th>份额</th><th>单价</th><th>备注</th></tr></thead>
              <tbody>
                <tr v-for="row in (invest?.transfers || [])" :key="row.id">
                  <td>{{ row.transfer_date }}</td>
                  <td>{{ row.manager_name || row.from_uid }}</td>
                  <td>{{ row.product_id || '—' }}</td>
                  <td><span class="tag" :class="{ ok: row.transfer_type === 'in' }">{{ row.transfer_type === 'in' ? '买入' : '赎回' }}</span></td>
                  <td>¥{{ money(row.amount) }}</td>
                  <td>{{ money(row.shares) }}</td>
                  <td>{{ Number(row.price_per_share).toFixed(5) }}</td>
                  <td>{{ row.notes || '—' }}</td>
                </tr>
                <tr v-if="!(invest?.transfers || []).length"><td colspan="8" class="empty">暂无资金记录</td></tr>
              </tbody>
            </table>
          </div>
          <div class="pager">
            <button class="button tiny" type="button" :disabled="investPage <= 1" @click="goInvestPage(investPage - 1)">上一页</button>
            <span>{{ investPage }} / {{ Math.max(1, Math.ceil((invest?.total || 0) / pageSize)) }}</span>
            <button class="button tiny" type="button" :disabled="investPage >= Math.ceil((invest?.total || 0) / pageSize)" @click="goInvestPage(investPage + 1)">下一页</button>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'notifications'" class="view">
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">NOTIFICATIONS</p><h2>通知中心</h2></div><div class="panel-tools"><span class="pill">{{ notificationUnread }} 未读</span><button class="button tiny" type="button" :disabled="!notificationUnread" @click="markAllRead">全部已读</button></div></div>
          <div class="notice-list large">
            <button v-for="row in notifications" :key="row.id" type="button" class="notice" :class="{ unread: !row.is_read }" @click="markRead(row)">
              <strong>{{ row.title }}</strong><span>{{ row.content }}</span><small>{{ dateTime(row.created_at) }}<em v-if="row.product_name"> · {{ row.product_name }}</em></small>
            </button>
            <p v-if="!notifications.length" class="empty">暂无通知</p>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'notes'" class="view">
        <div class="two-col notes-layout">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">NEW NOTE</p><h2>{{ noteForm.id ? '编辑笔记' : '写笔记' }}</h2></div><button v-if="noteForm.id" class="text-button" type="button" @click="editNote()">取消编辑</button></div>
            <div class="form-grid">
              <label><span>股票代码</span><input v-model="noteForm.stock_code" placeholder="可选" /></label>
              <label><span>股票名称</span><input v-model="noteForm.stock_name" placeholder="可选" /></label>
              <label class="full"><span>标题</span><input v-model="noteForm.title" placeholder="本次交易/复盘主题" /></label>
              <label class="full"><span>内容</span><textarea v-model="noteForm.content" rows="7" placeholder="记录你的判断与复盘"></textarea></label>
              <label class="full"><span>标签</span><input v-model="noteForm.tags" placeholder="用逗号分隔" /></label>
              <button class="button primary" type="button" :disabled="noteBusy" @click="saveNote">{{ noteBusy ? '保存中…' : '保存笔记' }}</button>
            </div>
            <p v-if="noteMessage" class="form-message">{{ noteMessage }}</p>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">HISTORY</p><h2>历史笔记</h2></div><span class="pill">{{ filteredNotes.length }} 条</span></div>
            <div class="filter-bar">
              <input v-model="noteFilters.keyword" placeholder="搜索标题/内容/股票代码..." />
              <select v-model="noteFilters.stock_code"><option value="">全部股票</option><option v-for="code in noteStockOptions" :key="code" :value="code">{{ code }}</option></select>
              <select v-model="noteFilters.tag"><option value="">全部标签</option><option v-for="tag in noteTagOptions" :key="tag" :value="tag">{{ tag }}</option></select>
              <label class="check"><input v-model="noteFilters.drafts" type="checkbox" />草稿箱</label>
              <button class="text-button" type="button" @click="Object.assign(noteFilters, { keyword: '', stock_code: '', tag: '', drafts: false })">重置</button>
            </div>
            <div class="note-list">
              <article v-for="row in filteredNotes" :key="row.id" class="note-card">
                <div class="note-head"><div><strong>{{ row.title }}</strong><small>{{ row.stock_name || row.stock_code || '未关联股票' }} · {{ dateText(row.created_at) }}</small></div><div class="note-actions"><button class="text-button" type="button" @click="editNote(row)">编辑</button><button class="text-button danger" type="button" @click="removeNote(row)">删除</button></div></div>
                <p>{{ row.content }}</p>
                <div v-if="row.tags" class="tags"><span v-for="tag in row.tags.split(',')" :key="tag">{{ tag }}</span></div>
              </article>
              <p v-if="!filteredNotes.length" class="empty">暂无笔记</p>
            </div>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'settings'" class="view">
        <div class="two-col">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">MM ACCOUNT</p><h2>账号信息</h2></div><span class="pill">MM 统一账号</span></div>
            <dl class="profile-list">
              <div><dt>UID</dt><dd>{{ user.uid }}</dd></div>
              <div><dt>用户名</dt><dd>{{ user.username }}</dd></div>
              <div><dt>昵称</dt><dd>{{ user.nickname || '—' }}</dd></div>
              <div><dt>真实姓名</dt><dd>{{ profile?.real_name || user.real_name || '—' }}</dd></div>
              <div><dt>会员分组</dt><dd>{{ user.user_group }}</dd></div>
              <div><dt>角色</dt><dd>{{ user.role }}</dd></div>
              <div><dt>注册时间</dt><dd>{{ dateTime(user.created_at) }}</dd></div>
            </dl>
          </div>
          <div class="panel soft">
            <p class="eyebrow">ACCOUNT RULES</p>
            <h2>账号由 MM 管理</h2>
            <p class="muted">888 新站不提供独立注册、手机号或邮箱修改。昵称、头像、密码与好友关系请在 MM 客户端维护，888 登录时实时读取。</p>
            <button class="button primary" type="button" @click="logout">退出当前账号</button>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'feedback'" class="view">
        <div class="two-col">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">NEW FEEDBACK</p><h2>提交反馈</h2></div></div>
            <div class="form-grid">
              <label class="full"><span>反馈类型</span>
                <select v-model="feedbackForm.type">
                  <option value="bug">问题反馈</option>
                  <option value="suggestion">功能建议</option>
                  <option value="question">使用疑问</option>
                  <option value="other">其他</option>
                </select>
              </label>
              <label class="full"><span>标题</span><input v-model="feedbackForm.title" placeholder="简要描述问题" /></label>
              <label class="full"><span>内容</span><textarea v-model="feedbackForm.content" rows="7" placeholder="请详细描述，便于我们定位处理"></textarea></label>
              <button class="button primary" type="button" :disabled="feedbackBusy" @click="submitFeedback">{{ feedbackBusy ? '提交中…' : '提交反馈' }}</button>
            </div>
            <p v-if="feedbackMessage" class="form-message">{{ feedbackMessage }}</p>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">HISTORY</p><h2>我的反馈</h2></div><span class="pill">{{ feedbackList.length }} 条</span></div>
            <div class="notice-list large">
              <div v-for="row in feedbackList" :key="row.id" class="notice">
                <strong>{{ row.title }}</strong>
                <span>{{ row.content }}</span>
                <small>{{ feedbackType(row.type) }} · {{ feedbackStatus(row.status) }} · {{ dateTime(row.created_at) }}</small>
                <p v-if="row.admin_reply" class="reply"><em>管理员回复：</em>{{ row.admin_reply }}</p>
              </div>
              <p v-if="!feedbackList.length" class="empty">暂无反馈记录</p>
            </div>
          </div>
        </div>
        <div v-if="isAdmin" class="panel">
          <div class="panel-head"><div><p class="eyebrow">ALL FEEDBACK</p><h2>全部反馈（管理员）</h2></div><span class="pill">{{ feedbackAll.length }} 条</span></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>ID</th><th>用户</th><th>标题</th><th>类型</th><th>状态</th><th>提交时间</th></tr></thead>
              <tbody>
                <tr v-for="row in feedbackAll" :key="row.id">
                  <td>{{ row.id }}</td><td>UID {{ row.uid }}</td>
                  <td><strong>{{ row.title }}</strong><small>{{ row.content }}</small></td>
                  <td>{{ feedbackType(row.type) }}</td><td>{{ feedbackStatus(row.status) }}</td><td>{{ dateTime(row.created_at) }}</td>
                </tr>
                <tr v-if="!feedbackAll.length"><td colspan="6" class="empty">暂无反馈</td></tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'admin'" class="view">
        <div class="admin-tabs">
          <button v-for="tab in ([['overview','总览'],['users','用户管理'],['products','产品管理'],['indices','指数管理'],['settings','系统设置'],['files','文件管理'],['stocks','股票数据'],['notes','交易笔记'],['transfers','转让'],['notifications','通知'],['versions','版本'],['feedback','反馈']] as const)" :key="tab[0]" class="button" :class="{ primary: adminTab === tab[0] }" type="button" @click="switchAdmin(tab[0])">{{ tab[1] }}</button>
        </div>
        <p v-if="adminMessage" class="form-message">{{ adminMessage }}</p>

        <template v-if="adminTab === 'overview'">
          <div class="stat-grid">
            <article class="stat-card"><span>会员总数</span><strong>{{ adminOverview.profiles || 0 }}</strong></article>
            <article class="stat-card"><span>资产记录</span><strong>{{ adminOverview.daily_assets || 0 }}</strong></article>
            <article class="stat-card"><span>净值记录</span><strong>{{ adminOverview.net_values || 0 }}</strong></article>
            <article class="stat-card"><span>资金记录</span><strong>{{ adminOverview.transfers || 0 }}</strong></article>
            <article class="stat-card"><span>待确认</span><strong>{{ adminOverview.unconfirmed || 0 }}</strong></article>
            <article class="stat-card"><span>待处理反馈</span><strong>{{ adminOverview.feedback || 0 }}</strong></article>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">SYSTEM</p><h2>系统信息</h2></div></div>
            <dl class="profile-list">
              <div><dt>PostgreSQL 版本</dt><dd>{{ adminSystem?.postgres_version || '-' }}</dd></div>
              <div><dt>交易笔记</dt><dd>{{ adminSystem?.trading_notes || 0 }} 条</dd></div>
              <div><dt>通知总数</dt><dd>{{ adminOverview.notifications || 0 }} 条</dd></div>
            </dl>
          </div>
        </template>

        <div v-else-if="adminTab === 'users'" class="panel">
          <div class="panel-head"><div><p class="eyebrow">USERS</p><h2>用户管理</h2></div>
            <div class="inline-form"><input v-model="adminUserKeyword" placeholder="UID / 姓名" @keyup.enter="loadAdmin" /><button class="button tiny" type="button" @click="loadAdmin">搜索</button></div>
          </div>
          <div class="table-wrap"><table><thead><tr><th>UID</th><th>真实姓名</th><th>推送分组</th><th>状态</th><th>创建时间</th><th>操作</th></tr></thead><tbody>
            <tr v-for="row in adminUsers" :key="row.uid">
              <td>{{ row.uid }}</td><td>{{ row.real_name || '—' }}</td><td>{{ row.push_group || '—' }}</td>
              <td><span class="tag" :class="{ ok: row.status }">{{ row.status ? '正常' : '停用' }}</span></td>
              <td>{{ dateTime(row.created_at) }}</td>
              <td><button class="text-button" type="button" @click="adminEditUser(row)">编辑</button><button class="text-button danger" type="button" @click="adminToggleUser(row)">{{ row.status ? '停用' : '启用' }}</button></td>
            </tr>
            <tr v-if="!adminUsers.length"><td colspan="6" class="empty">暂无用户</td></tr>
          </tbody></table></div>
        </div>

        <div v-else-if="adminTab === 'products'" class="two-col admin-products">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">NEW PRODUCT</p><h2>新增产品</h2></div></div>
            <div class="form-grid">
              <label><span>类型</span><select v-model="productForm.product_type"><option value="A">A 类（分红）</option><option value="B">B 类（费率）</option></select></label>
              <label><span>名称</span><input v-model="productForm.name" placeholder="如 AF" /></label>
              <label><span>分红方式</span><input v-model="productForm.dividend_method" placeholder="如 分红" /></label>
              <label><span>比例/费率（%）</span><input v-model="productForm.dividend_ratio" inputmode="decimal" /></label>
              <label><span>排序</span><input v-model="productForm.sort_order" inputmode="numeric" /></label>
              <label class="full"><span>备注</span><input v-model="productForm.remark" /></label>
              <button class="button primary" type="button" @click="adminCreateProduct">创建产品</button>
            </div>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">ALL PRODUCTS</p><h2>全部产品</h2></div><span class="muted">{{ adminProducts.length }} 个</span></div>
            <div class="table-wrap"><table><thead><tr><th>名称</th><th>类型</th><th>方式</th><th>比例/费率</th><th>备注</th><th>状态</th><th>操作</th></tr></thead><tbody>
              <tr v-for="row in adminProducts" :key="row.id">
                <td><strong>{{ row.name }}</strong></td><td>{{ row.product_type }}</td>
                <td><input v-model="row.dividend_method" class="mini-input" /></td>
                <td><input v-model.number="row.dividend_ratio" class="mini-input" inputmode="decimal" /></td>
                <td><input v-model="row.remark" class="mini-input" /></td>
                <td><span class="tag" :class="{ ok: row.status }">{{ row.status ? '启用' : '停用' }}</span></td>
                <td><button class="text-button" type="button" @click="adminSaveProduct(row)">保存</button><button class="text-button" type="button" @click="adminToggleProduct(row)">{{ row.status ? '停用' : '启用' }}</button></td>
              </tr>
              <tr v-if="!adminProducts.length"><td colspan="7" class="empty">暂无产品</td></tr>
            </tbody></table></div>
          </div>
        </div>

        <div v-else-if="adminTab === 'indices'" class="panel">
          <div class="panel-head"><div><p class="eyebrow">INDICES</p><h2>指数管理</h2></div></div>
          <div class="table-wrap"><table><thead><tr><th>日期</th><th>上证</th><th>上证涨跌</th><th>深证</th><th>深证涨跌</th><th>创业板</th><th>创业板涨跌</th><th></th></tr></thead><tbody>
            <tr v-for="row in adminIndices" :key="row.id">
              <td>{{ row.index_date }}</td>
              <td><input v-model.number="row.shanghai_index" class="mini-input" inputmode="decimal" /></td>
              <td><input v-model.number="row.shanghai_change" class="mini-input" inputmode="decimal" /></td>
              <td><input v-model.number="row.shenzhen_index" class="mini-input" inputmode="decimal" /></td>
              <td><input v-model.number="row.shenzhen_change" class="mini-input" inputmode="decimal" /></td>
              <td><input v-model.number="row.chinext_index" class="mini-input" inputmode="decimal" /></td>
              <td><input v-model.number="row.chinext_change" class="mini-input" inputmode="decimal" /></td>
              <td><button class="text-button" type="button" @click="adminSaveIndex(row)">保存</button></td>
            </tr>
            <tr v-if="!adminIndices.length"><td colspan="8" class="empty">暂无指数数据</td></tr>
          </tbody></table></div>
        </div>

        <div v-else-if="adminTab === 'settings'" class="panel">
          <div class="panel-head"><div><p class="eyebrow">SETTINGS</p><h2>系统设置</h2></div><button class="button primary" type="button" @click="adminSaveSettings">保存设置</button></div>
          <div class="form-grid">
            <label><span>网站名称</span><input v-model="settingsFields.name" /></label>
            <label><span>网站 URL</span><input v-model="settingsFields.site_url" /></label>
            <label><span>股票刷新间隔（秒）</span><input v-model="settingsFields.stock_refresh_interval" inputmode="numeric" /></label>
            <label><span>版本</span><input v-model="settingsFields.version" /></label>
            <label class="full"><span>网站描述</span><input v-model="settingsFields.description" /></label>
            <label><span>允许注册</span><select v-model="settingsFields.allow_register"><option value="1">允许</option><option value="0">禁止</option></select></label>
            <label><span>默认角色</span><select v-model="settingsFields.default_role"><option value="user">user</option><option value="admin">admin</option></select></label>
            <label class="full"><span>登录页标题</span><input v-model="settingsFields.login_page_title" /></label>
            <label class="full"><span>登录页副标题</span><input v-model="settingsFields.login_page_subtitle" /></label>
            <label><span>备案起始年份</span><input v-model="settingsFields.icp_start_year" inputmode="numeric" /></label>
            <label><span>ICP 备案号</span><input v-model="settingsFields.icp_number" /></label>
            <label><span>公安备案号</span><input v-model="settingsFields.police_icp_number" /></label>
            <label><span>版权所有者</span><input v-model="settingsFields.copyright_owner" /></label>
          </div>
        </div>

        <div v-else-if="adminTab === 'files'" class="panel">
          <div class="panel-head"><div><p class="eyebrow">FILES</p><h2>文件管理</h2></div><span class="muted">{{ adminFiles.length }} 个</span></div>
          <div class="table-wrap"><table><thead><tr><th>文件名</th><th>模块</th><th>类型</th><th>大小</th><th>版本</th><th>时间</th><th>操作</th></tr></thead><tbody>
            <tr v-for="row in adminFiles" :key="row.id">
              <td><strong>{{ row.original_name || row.filename }}</strong><small>{{ row.file_path }}</small></td>
              <td>{{ row.module || '—' }}</td><td>{{ row.file_type }}</td><td>{{ bytes(row.file_size) }}</td><td>{{ row.app_version || '—' }}</td><td>{{ dateTime(row.created_at) }}</td>
              <td><button class="text-button danger" type="button" @click="adminDeleteFile(row)">删除</button></td>
            </tr>
            <tr v-if="!adminFiles.length"><td colspan="7" class="empty">暂无文件</td></tr>
          </tbody></table></div>
        </div>

        <div v-else-if="adminTab === 'stocks'" class="panel">
          <div class="panel-head"><div><p class="eyebrow">STOCK DATA</p><h2>股票数据</h2></div><span class="muted">{{ adminStocksList.length }} 支</span></div>
          <div class="table-wrap"><table><thead><tr><th>代码</th><th>名称</th><th>现价</th><th>昨收</th><th>涨跌幅</th><th>成交额</th><th>更新时间</th><th></th></tr></thead><tbody>
            <tr v-for="row in adminStocksList" :key="row.id">
              <td>{{ row.stock_code }}</td><td>{{ row.stock_name }}</td><td>{{ money(row.current_price) }}</td><td>{{ money(row.prev_close) }}</td>
              <td :class="tone(row.change_percent)">{{ signedPercent(row.change_percent) }}</td><td>¥{{ money(row.amount) }}</td><td>{{ dateTime(row.last_update) }}</td>
              <td><button class="text-button" type="button" @click="adminEditStock(row)">改价</button></td>
            </tr>
            <tr v-if="!adminStocksList.length"><td colspan="8" class="empty">暂无行情数据</td></tr>
          </tbody></table></div>
        </div>

        <div v-else-if="adminTab === 'notes'" class="panel">
          <div class="panel-head"><div><p class="eyebrow">NOTES</p><h2>交易笔记</h2></div><span class="muted">{{ adminNotes.length }} 条</span></div>
          <div class="table-wrap"><table><thead><tr><th>ID</th><th>用户</th><th>股票</th><th>标题</th><th>标签</th><th>状态</th><th>时间</th></tr></thead><tbody>
            <tr v-for="row in adminNotes" :key="row.id"><td>{{ row.id }}</td><td>{{ row.uid }}</td><td>{{ row.stock_name || row.stock_code || '—' }}</td><td><strong>{{ row.title }}</strong><small>{{ row.content.slice(0, 60) }}</small></td><td>{{ row.tags || '—' }}</td><td>{{ row.status === 0 ? '草稿' : '已发布' }}</td><td>{{ dateTime(row.created_at) }}</td></tr>
            <tr v-if="!adminNotes.length"><td colspan="7" class="empty">暂无笔记</td></tr>
          </tbody></table></div>
        </div>

        <div v-else-if="adminTab === 'transfers'" class="panel"><div class="table-wrap"><table><thead><tr><th>时间</th><th>转出</th><th>转入</th><th>金额</th><th>状态</th><th></th></tr></thead><tbody><tr v-for="row in adminTransfers" :key="row.id"><td>{{ dateTime(row.created_at) }}</td><td>{{ row.from_uid }}</td><td>{{ row.to_uid }}</td><td>¥{{ money(row.amount) }}</td><td>{{ row.confirmed ? '已确认' : '待确认' }}</td><td><button v-if="!row.confirmed" class="button tiny" type="button" @click="adminConfirm(row)">确认</button></td></tr><tr v-if="!adminTransfers.length"><td colspan="6" class="empty">暂无转让</td></tr></tbody></table></div></div>

        <div v-else-if="adminTab === 'notifications'" class="two-col">
          <div class="panel"><div class="panel-head"><div><p class="eyebrow">SEND</p><h2>发送通知</h2></div></div><div class="form-grid"><label><span>UID（0 为全体）</span><input v-model="noticeForm.uid" inputmode="numeric" /></label><label><span>类型</span><input v-model="noticeForm.type" /></label><label class="full"><span>标题</span><input v-model="noticeForm.title" /></label><label class="full"><span>内容</span><textarea v-model="noticeForm.content" rows="4"></textarea></label><label class="full"><span>链接</span><input v-model="noticeForm.link" placeholder="可选" /></label><button class="button primary" type="button" @click="sendNotice">发送</button></div></div>
          <div class="panel"><div class="notice-list large"><div v-for="row in adminNotifications" :key="row.id" class="notice"><strong>{{ row.title }}</strong><span>{{ row.content }}</span><small>UID {{ row.uid }} · {{ dateTime(row.created_at) }}</small></div><p v-if="!adminNotifications.length" class="empty">暂无通知</p></div></div>
        </div>

        <div v-else-if="adminTab === 'versions'" class="panel"><div class="table-wrap"><table><thead><tr><th>版本</th><th>代码</th><th>平台</th><th>大小</th><th>状态</th><th>创建时间</th></tr></thead><tbody><tr v-for="row in adminVersions" :key="row.id"><td>{{ row.version }}</td><td>{{ row.version_code }}</td><td>{{ row.platform }}</td><td>{{ bytes(row.file_size) }}</td><td>{{ row.status ? '启用' : '停用' }}</td><td>{{ dateTime(row.created_at) }}</td></tr><tr v-if="!adminVersions.length"><td colspan="6" class="empty">暂无版本</td></tr></tbody></table></div></div>

        <div v-else class="panel"><div class="notice-list large"><div v-for="row in adminFeedback" :key="row.id" class="notice"><strong>{{ row.title }}</strong><span>{{ row.content }}</span><small>UID {{ row.uid }} · {{ row.type }} · {{ row.status }}</small></div><p v-if="!adminFeedback.length" class="empty">暂无反馈</p></div></div>
      </section>
    </main>
  </div>
</template>
