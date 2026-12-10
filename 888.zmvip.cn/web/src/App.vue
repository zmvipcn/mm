<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import LineChart from './components/LineChart.vue'
import {
  api,
  ApiError,
  getToken,
  setToken,
  type AdminProfile,
  type AppVersionRow,
  type AssetRow,
  type FeedbackRow,
  type IndexRow,
  type MMUser,
  type MyStockRow,
  type NetValueRow,
  type NoteRow,
  type NotificationRow,
  type Overview,
  type ProductRow,
  type Profile,
  type StockRow,
  type TransferRow,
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
const transfers = ref<TransferRow[]>([])
const transferTotal = ref(0)
const stocks = ref<StockRow[]>([])
const myStocks = ref<MyStockRow[]>([])
const indices = ref<IndexRow[]>([])
const products = ref<ProductRow[]>([])
const notifications = ref<NotificationRow[]>([])
const notificationUnread = ref(0)
const notes = ref<NoteRow[]>([])
const dateFrom = ref(monthsAgo(6))
const dateTo = ref(today())

const transferForm = reactive({ to_uid: '', amount: '', password: '', notes: '' })
const transferBusy = ref(false)
const transferMessage = ref('')

const noteForm = reactive({ id: 0, stock_code: '', stock_name: '', title: '', content: '', tags: '' })
const noteBusy = ref(false)
const noteMessage = ref('')

const adminTab = ref<'overview' | 'profiles' | 'transfers' | 'notifications' | 'versions' | 'feedback'>('overview')
const adminOverview = ref<Record<string, number>>({})
const adminProfiles = ref<AdminProfile[]>([])
const adminTransfers = ref<TransferRow[]>([])
const adminNotifications = ref<NotificationRow[]>([])
const adminVersions = ref<AppVersionRow[]>([])
const adminFeedback = ref<FeedbackRow[]>([])
const adminMessage = ref('')
const noticeForm = reactive({ uid: '0', type: 'system', title: '', content: '', link: '' })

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

const netChart = computed(() =>
  chartAssets.value.map((row) => ({ label: row.asset_date.slice(5), value: Number(row.net_value) })),
)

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

function localDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function isoWeekKey(date: Date) {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  const day = (d.getDay() + 6) % 7
  d.setDate(d.getDate() - day)
  return localDate(d)
}

const assetWeekRows = computed(() => {
  const rows = assetHistory.value
  if (!rows.length) return []
  const latestMonth = rows[rows.length - 1].asset_date.slice(0, 7)
  const byDate = new Map(rows.map((r) => [r.asset_date.slice(0, 10), r]))
  const [y, m] = latestMonth.split('-').map(Number)
  const days = new Date(y, m, 0).getDate()
  const groups = new Map<string, { cells: ({ day: number; profit: number } | null)[]; weekly: number }>()
  for (let d = 1; d <= days; d++) {
    const date = new Date(y, m - 1, d)
    const dow = date.getDay()
    if (dow === 0 || dow === 6) continue
    const key = isoWeekKey(date)
    const entry = groups.get(key) || { cells: [null, null, null, null, null], weekly: 0 }
    const row = byDate.get(`${latestMonth}-${String(d).padStart(2, '0')}`)
    if (row) {
      entry.cells[dow - 1] = { day: d, profit: Number(row.daily_profit) }
      entry.weekly += Number(row.daily_profit)
    }
    groups.set(key, entry)
  }
  return [...groups.values()].filter((group) => group.cells.some((cell) => cell))
})

const assetMonthRows = computed(() => {
  const rows = assetHistory.value
  if (!rows.length) return []
  const year = rows[rows.length - 1].asset_date.slice(0, 4)
  const months = Array.from({ length: 12 }, (_, i) => `${year}-${String(i + 1).padStart(2, '0')}`)
  const cells = months.map((mo) => {
    const list = rows.filter((r) => r.asset_date.slice(0, 7) === mo)
    const last = list[list.length - 1]
    return { label: `${Number(mo.slice(5))}月`, value: last ? Number(last.monthly_profit) : null }
  })
  return [cells.slice(0, 4), cells.slice(4, 8), cells.slice(8, 12)]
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
    } else if (id === 'net') {
      let rows = await api.netValues(dateFrom.value, dateTo.value)
      if (!rows.length) {
        rows = await api.netValues('2000-01-01', today())
        if (rows.length) {
          dateFrom.value = rows[0].value_date
          dateTo.value = rows[rows.length - 1].value_date
        }
      }
      netValues.value = rows
      netPage.value = 1
    } else if (id === 'stocks') {
      const [market, mine, indexRows] = await Promise.all([api.stocks(), api.myStocks(), api.indices()])
      stocks.value = market
      myStocks.value = mine
      indices.value = indexRows
    } else if (id === 'ttrading') {
      // 旧站该页为「功能开发中」占位，这里保持一致
    } else if (id === 'transfers') {
      const page = await api.transfers()
      transfers.value = page.list
      transferTotal.value = page.total
    } else if (id === 'products') {
      products.value = await api.products()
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
  transferMessage.value = ''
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
  dateFrom.value = period === 'all' ? '2000-01-01' : monthsAgo(periodMonths(period))
  dateTo.value = today()
  await loadView('net')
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

async function submitTransfer() {
  transferForm.to_uid = transferForm.to_uid.trim()
  transferForm.amount = transferForm.amount.trim()
  transferForm.password = transferForm.password.trim()
  if (!transferForm.to_uid || !transferForm.amount || !transferForm.password) {
    transferMessage.value = '请填写对方 UID、金额和交易密码'
    return
  }
  transferBusy.value = true
  transferMessage.value = ''
  try {
    await api.createTransfer({
      to_uid: Number(transferForm.to_uid),
      amount: Number(transferForm.amount),
      password: transferForm.password,
      notes: transferForm.notes,
    })
    transferMessage.value = '转让记录已创建，等待双方确认'
    transferForm.amount = ''
    transferForm.password = ''
    transferForm.notes = ''
    await loadView('transfers')
  } catch (err) {
    transferMessage.value = messageOf(err)
  } finally {
    transferBusy.value = false
  }
}

async function confirmTransfer(row: TransferRow) {
  try {
    await api.confirmTransfer(row.id)
    await loadView('transfers')
  } catch (err) {
    transferMessage.value = messageOf(err)
  }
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
  if (adminTab.value === 'overview') adminOverview.value = await api.adminOverview()
  if (adminTab.value === 'profiles') adminProfiles.value = (await api.adminProfiles()).list
  if (adminTab.value === 'transfers') adminTransfers.value = (await api.adminTransfers()).list
  if (adminTab.value === 'notifications') adminNotifications.value = (await api.adminNotifications()).list
  if (adminTab.value === 'versions') adminVersions.value = await api.adminAppVersions()
  if (adminTab.value === 'feedback') adminFeedback.value = (await api.adminFeedback()).list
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
          <LineChart :points="netChart" :height="280" />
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
        <div class="panel">
          <div class="panel-head">
            <div><p class="eyebrow">ASSETS</p><h2>每日资产</h2></div>
            <div class="date-range"><input v-model="dateFrom" type="date" /><span>至</span><input v-model="dateTo" type="date" /><button class="button" type="button" @click="loadView('assets')">查询</button></div>
          </div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>总资产</th><th>现金</th><th>股票市值</th><th>日盈亏</th><th>日收益率</th><th>上证指数</th><th>周盈亏</th><th>月盈亏</th><th>净值</th></tr></thead>
              <tbody>
                <tr v-for="row in pagedAssets" :key="row.id">
                  <td>{{ row.asset_date }}</td><td>¥{{ money(row.total_asset) }}</td><td>¥{{ money(row.cash) }}</td><td>¥{{ money(row.stock_value) }}</td>
                  <td :class="tone(row.daily_profit)">{{ signedMoney(row.daily_profit) }}</td><td :class="tone(row.daily_rate)">{{ signedPercent(row.daily_rate) }}</td>
                  <td :class="tone(row.shanghai_change)">{{ signedPercent(row.shanghai_change) }}</td>
                  <td :class="tone(row.weekly_profit)">{{ signedMoney(row.weekly_profit) }}</td><td :class="tone(row.monthly_profit)">{{ signedMoney(row.monthly_profit) }}</td>
                  <td>{{ Number(row.net_value).toFixed(6) }}</td>
                </tr>
                <tr v-if="!assets.length"><td colspan="10" class="empty">暂无资产记录</td></tr>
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
        <div class="two-col">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">WEEKLY</p><h2>周收益率走势</h2></div></div>
            <div class="table-wrap">
              <table>
                <thead><tr><th>一</th><th>二</th><th>三</th><th>四</th><th>五</th><th>周</th></tr></thead>
                <tbody>
                  <tr v-for="(row, index) in assetWeekRows" :key="index">
                    <td v-for="(cell, ci) in row.cells" :key="ci" :class="tone(cell?.profit)">
                      {{ cell ? cell.day + '日 ' + (cell.profit >= 0 ? '+' : '') + money(cell.profit) : '—' }}
                    </td>
                    <td :class="tone(row.weekly)"><strong>{{ signedMoney(row.weekly) }}</strong></td>
                  </tr>
                  <tr v-if="!assetWeekRows.length"><td colspan="6" class="empty">暂无数据</td></tr>
                </tbody>
              </table>
            </div>
          </div>
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">MONTHLY</p><h2>月收益率走势</h2></div></div>
            <div class="table-wrap">
              <table>
                <tbody>
                  <tr v-for="(row, index) in assetMonthRows" :key="index">
                    <td v-for="cell in row" :key="cell.label" :class="tone(cell.value)">{{ cell.label }} {{ signedMoney(cell.value) }}</td>
                  </tr>
                  <tr v-if="!assetMonthRows.length"><td class="empty">暂无数据</td></tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'net'" class="view">
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">NET VALUE</p><h2>净值曲线</h2></div>
            <div class="panel-tools">
              <div class="period-tabs">
                <button v-for="p in ([['1m','近1月'],['3m','近3月'],['6m','近6月'],['1y','近1年'],['all','全部']] as const)" :key="p[0]" class="button tiny" :class="{ primary: netPeriod === p[0] }" type="button" @click="setNetPeriod(p[0])">{{ p[1] }}</button>
              </div>
              <div class="date-range"><input v-model="dateFrom" type="date" /><span>至</span><input v-model="dateTo" type="date" /><button class="button" type="button" @click="loadView('net')">查询</button></div>
            </div>
          </div>
          <LineChart :points="netValues.map((row) => ({ label: row.value_date.slice(5), value: Number(row.net_value) }))" :height="300" />
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">DETAIL</p><h2>净值明细</h2></div></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>日期</th><th>净值</th><th>总资产</th><th>总份额</th><th>转入</th><th>转出</th><th>净额</th><th>日变化</th></tr></thead>
              <tbody>
                <tr v-for="row in pagedNet" :key="row.id">
                  <td>{{ row.value_date }}</td><td>{{ Number(row.net_value).toFixed(6) }}</td><td>¥{{ money(row.total_asset) }}</td>
                  <td>{{ money(row.total_shares) }}</td><td>¥{{ money(row.transfer_in) }}</td><td>¥{{ money(row.transfer_out) }}</td>
                  <td :class="tone(Number(row.transfer_in) - Number(row.transfer_out))">{{ signedMoney(Number(row.transfer_in) - Number(row.transfer_out)) }}</td>
                  <td :class="tone(row.daily_change)">{{ signedPercent(row.daily_change) }}</td>
                </tr>
                <tr v-if="!netValues.length"><td colspan="8" class="empty">暂无净值记录</td></tr>
              </tbody>
            </table>
          </div>
          <div class="pager">
            <button class="button tiny" type="button" :disabled="netPage <= 1" @click="netPage--">上一页</button>
            <span>{{ netPage }} / {{ netPageCount }}</span>
            <button class="button tiny" type="button" :disabled="netPage >= netPageCount" @click="netPage++">下一页</button>
            <span class="muted">共 {{ netValues.length }} 条</span>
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
        <div class="two-col">
          <div class="panel">
            <div class="panel-head"><div><p class="eyebrow">NEW TRANSFER</p><h2>发起转让</h2></div></div>
            <div class="form-grid">
              <label><span>对方 UID</span><input v-model="transferForm.to_uid" inputmode="numeric" placeholder="例如 1001" /></label>
              <label><span>金额</span><input v-model="transferForm.amount" inputmode="decimal" placeholder="0.00" /></label>
              <label><span>交易密码</span><input v-model="transferForm.password" type="password" inputmode="numeric" placeholder="6 位数字" /></label>
              <label class="full"><span>备注</span><input v-model="transferForm.notes" placeholder="可选" /></label>
              <button class="button primary" type="button" :disabled="transferBusy" @click="submitTransfer">{{ transferBusy ? '提交中…' : '提交转让' }}</button>
            </div>
            <p v-if="transferMessage" class="form-message">{{ transferMessage }}</p>
          </div>
          <div class="panel soft">
            <p class="eyebrow">RULE</p>
            <h2>确认规则</h2>
            <p class="muted">发起方提交后默认确认；对方在列表中确认后，该笔转让完成。管理员可在后台统一确认。</p>
          </div>
        </div>
        <div class="panel">
          <div class="panel-head"><div><p class="eyebrow">RECORDS</p><h2>转让记录</h2></div><span class="muted">共 {{ transferTotal }} 条</span></div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>时间</th><th>方向</th><th>对方</th><th>金额</th><th>产品</th><th>备注</th><th>状态</th><th></th></tr></thead>
              <tbody>
                <tr v-for="row in transfers" :key="row.id">
                  <td>{{ dateTime(row.created_at) }}</td>
                  <td>{{ row.from_uid === user.uid ? '转出' : '转入' }}</td>
                  <td>{{ row.from_uid === user.uid ? row.to_uid : row.from_uid }}</td>
                  <td>¥{{ money(row.amount) }}</td>
                  <td>{{ row.product_name || '—' }}</td>
                  <td>{{ row.notes || '—' }}</td>
                  <td><span class="tag" :class="{ ok: row.confirmed }">{{ row.confirmed ? '已确认' : '待确认' }}</span></td>
                  <td><button v-if="!row.confirmed && ((row.from_uid === user.uid && !row.confirmed_by_from) || (row.to_uid === user.uid && !row.confirmed_by_to))" class="button tiny" type="button" @click="confirmTransfer(row)">确认</button></td>
                </tr>
                <tr v-if="!transfers.length"><td colspan="8" class="empty">暂无转让记录</td></tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <section v-else-if="active === 'products'" class="view">
        <div class="product-grid">
          <article v-for="row in products" :key="row.id" class="product-card">
            <div class="product-head"><span class="tag">{{ row.product_type || '产品' }}</span><span class="tag" :class="{ ok: row.owned }">{{ row.owned ? '已持有' : '未持有' }}</span></div>
            <h2>{{ row.name }}</h2>
            <p class="muted">{{ row.remark || '暂无说明' }}</p>
            <dl><div><dt>分红方式</dt><dd>{{ row.dividend_method || '—' }}</dd></div><div><dt>分红比例</dt><dd>{{ Number(row.dividend_ratio).toFixed(2) }}%</dd></div><div><dt>状态</dt><dd>{{ row.status ? '启用' : '停用' }}</dd></div></dl>
          </article>
          <p v-if="!products.length" class="empty">暂无产品</p>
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
          <button v-for="tab in ([['overview','总览'],['profiles','会员'],['transfers','转让'],['notifications','通知'],['versions','版本'],['feedback','反馈']] as const)" :key="tab[0]" class="button" :class="{ primary: adminTab === tab[0] }" type="button" @click="switchAdmin(tab[0])">{{ tab[1] }}</button>
        </div>
        <p v-if="adminMessage" class="form-message">{{ adminMessage }}</p>

        <div v-if="adminTab === 'overview'" class="stat-grid">
          <article v-for="(value, key) in adminOverview" :key="key" class="stat-card"><span>{{ key }}</span><strong>{{ value }}</strong></article>
        </div>

        <div v-else-if="adminTab === 'profiles'" class="panel"><div class="table-wrap"><table><thead><tr><th>UID</th><th>真实姓名</th><th>分组</th><th>状态</th><th>创建时间</th></tr></thead><tbody><tr v-for="row in adminProfiles" :key="row.uid"><td>{{ row.uid }}</td><td>{{ row.real_name || '—' }}</td><td>{{ row.push_group }}</td><td>{{ row.status ? '正常' : '停用' }}</td><td>{{ dateTime(row.created_at) }}</td></tr></tbody></table></div></div>

        <div v-else-if="adminTab === 'transfers'" class="panel"><div class="table-wrap"><table><thead><tr><th>时间</th><th>转出</th><th>转入</th><th>金额</th><th>状态</th><th></th></tr></thead><tbody><tr v-for="row in adminTransfers" :key="row.id"><td>{{ dateTime(row.created_at) }}</td><td>{{ row.from_uid }}</td><td>{{ row.to_uid }}</td><td>¥{{ money(row.amount) }}</td><td>{{ row.confirmed ? '已确认' : '待确认' }}</td><td><button v-if="!row.confirmed" class="button tiny" type="button" @click="adminConfirm(row)">确认</button></td></tr></tbody></table></div></div>

        <div v-else-if="adminTab === 'notifications'" class="two-col">
          <div class="panel"><div class="panel-head"><div><p class="eyebrow">SEND</p><h2>发送通知</h2></div></div><div class="form-grid"><label><span>UID（0 为全体）</span><input v-model="noticeForm.uid" inputmode="numeric" /></label><label><span>类型</span><input v-model="noticeForm.type" /></label><label class="full"><span>标题</span><input v-model="noticeForm.title" /></label><label class="full"><span>内容</span><textarea v-model="noticeForm.content" rows="4"></textarea></label><label class="full"><span>链接</span><input v-model="noticeForm.link" placeholder="可选" /></label><button class="button primary" type="button" @click="sendNotice">发送</button></div></div>
          <div class="panel"><div class="notice-list large"><div v-for="row in adminNotifications" :key="row.id" class="notice"><strong>{{ row.title }}</strong><span>{{ row.content }}</span><small>UID {{ row.uid }} · {{ dateTime(row.created_at) }}</small></div><p v-if="!adminNotifications.length" class="empty">暂无通知</p></div></div>
        </div>

        <div v-else-if="adminTab === 'versions'" class="panel"><div class="table-wrap"><table><thead><tr><th>版本</th><th>代码</th><th>平台</th><th>大小</th><th>状态</th><th>创建时间</th></tr></thead><tbody><tr v-for="row in adminVersions" :key="row.id"><td>{{ row.version }}</td><td>{{ row.version_code }}</td><td>{{ row.platform }}</td><td>{{ bytes(row.file_size) }}</td><td>{{ row.status ? '启用' : '停用' }}</td><td>{{ dateTime(row.created_at) }}</td></tr></tbody></table></div></div>

        <div v-else class="panel"><div class="notice-list large"><div v-for="row in adminFeedback" :key="row.id" class="notice"><strong>{{ row.title }}</strong><span>{{ row.content }}</span><small>UID {{ row.uid }} · {{ row.type }} · {{ row.status }}</small></div><p v-if="!adminFeedback.length" class="empty">暂无反馈</p></div></div>
      </section>
    </main>
  </div>
</template>
