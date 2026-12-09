<template>
  <div class="wallet-shell">
    <NavRail active="me" />
    <div class="wallet-page">
      <header class="topbar">
        <button class="back-btn" @click="router.push('/me')">
          <el-icon><ArrowLeft /></el-icon>
        </button>
        <span class="topbar-title">M豆钱包</span>
        <button class="back-btn" :class="{ spin: loading }" @click="loadAll">
          <el-icon><Refresh /></el-icon>
        </button>
      </header>

      <main class="wallet-scroll">
        <section class="balance-card">
          <span class="orb one" />
          <span class="orb two" />
          <div class="balance-head">
            <span class="balance-label">我的 M豆</span>
            <el-tag v-if="wallet?.trade_password_set" size="small" effect="light" round class="safe-tag">
              交易密码已设置
            </el-tag>
            <el-tag v-else size="small" effect="light" type="warning" round class="safe-tag">
              未设置交易密码
            </el-tag>
          </div>
          <div class="balance-value">
            <b>{{ formatAmount(wallet?.balance ?? 0) }}</b>
            <span>M豆</span>
          </div>
          <div class="balance-actions">
            <button class="bal-btn primary" @click="openTransfer">
              <el-icon><Promotion /></el-icon>
              转账
            </button>
            <button class="bal-btn" @click="openTradePassword">
              <el-icon><Lock /></el-icon>
              {{ wallet?.trade_password_set ? '修改交易密码' : '设置交易密码' }}
            </button>
            <button class="bal-btn" @click="openRecharge">
              <el-icon><Plus /></el-icon>
              如何获取
            </button>
          </div>
        </section>

        <section class="flow-card">
          <div class="flow-head">
            <h2>账单明细</h2>
            <div class="flow-filters">
              <button
                v-for="f in flowFilters"
                :key="f.key"
                :class="['flow-chip', { active: flowFilter === f.key }]"
                @click="flowFilter = f.key"
              >
                {{ f.label }}
              </button>
            </div>
          </div>

          <div v-if="loading && !transactions.length" class="empty">
            <el-icon class="loading-icon"><Loading /></el-icon>
            正在加载账单…
          </div>
          <div v-else-if="!filtered.length" class="empty">
            <el-icon><Tickets /></el-icon>
            暂无账单记录
          </div>
          <div v-else class="flow-list">
            <div v-for="item in filtered" :key="item.id" class="flow-row">
              <div :class="['flow-icon', item.amount >= 0 ? 'in' : 'out']">
                <el-icon><component :is="item.amount >= 0 ? Bottom : Top" /></el-icon>
              </div>
              <div class="flow-main">
                <b>{{ flowTitle(item) }}</b>
                <span>{{ item.remark || typeLabel(item.type) }}</span>
                <small>{{ formatTime(item.created_at) }} · 余额 {{ formatAmount(item.balance_after) }}</small>
              </div>
              <div :class="['flow-amount', item.amount >= 0 ? 'in' : 'out']">
                {{ item.amount >= 0 ? '+' : '-' }}{{ formatAmount(Math.abs(item.amount)) }}
              </div>
            </div>
          </div>

          <div v-if="total > transactions.length" class="load-more">
            <el-button text :loading="loadingMore" @click="loadMore">加载更多</el-button>
          </div>
        </section>
      </main>

      <nav class="mobile-nav">
        <button class="mnav-btn" @click="router.push('/')">
          <el-icon><ChatDotRound /></el-icon>
          <span>消息</span>
        </button>
        <button class="mnav-btn" @click="router.push({ path: '/', query: { tab: 'contacts' } })">
          <el-icon><User /></el-icon>
          <span>通讯录</span>
        </button>
        <button class="mnav-btn active" @click="router.push('/me')">
          <AppAvatar :src="auth.user?.avatar" :name="auth.user?.nickname" :uid="auth.user?.uid" :size="22" :radius="7" />
          <span>我的</span>
        </button>
      </nav>
    </div>

    <el-dialog v-model="transferVisible" title="M豆转账" width="440px" class="wallet-dialog">
      <div v-if="!selectedUser" class="user-picker">
        <el-input
          v-model="userQuery"
          placeholder="搜索用户名 / 昵称 / UID"
          clearable
          :prefix-icon="Search"
        />
        <div v-if="searching" class="picker-tip">搜索中…</div>
        <div v-else-if="userQuery && !searchResults.length" class="picker-tip">未找到用户</div>
        <div class="picker-list">
          <button
            v-for="user in searchResults"
            :key="user.uid"
            class="picker-row"
            @click="pickUser(user)"
          >
            <AppAvatar :src="user.avatar" :name="user.nickname" :uid="user.uid" :size="38" :radius="12" />
            <div>
              <b>{{ user.nickname || user.username }}</b>
              <span>UID {{ user.uid }} · @{{ user.username }}</span>
            </div>
            <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
      </div>
      <div v-else class="picked-user">
        <AppAvatar :src="selectedUser.avatar" :name="selectedUser.nickname" :uid="selectedUser.uid" :size="44" :radius="14" />
        <div>
          <b>{{ selectedUser.nickname || selectedUser.username }}</b>
          <span>UID {{ selectedUser.uid }} · @{{ selectedUser.username }}</span>
        </div>
        <el-button text size="small" @click="selectedUser = null">更换</el-button>
      </div>

      <template v-if="selectedUser">
        <label class="label">转账数量</label>
        <el-input-number
          v-model="transferAmount"
          :min="1"
          :max="1000000"
          :step="100"
          controls-position="right"
          style="width: 100%"
        />
        <label class="label">备注</label>
        <el-input v-model="transferRemark" maxlength="60" placeholder="选填，最多 60 个字符" />
        <label class="label">交易密码</label>
        <el-input
          v-model="transferPassword"
          type="password"
          maxlength="6"
          show-password
          placeholder="6 位数字交易密码"
        />
        <p v-if="wallet && !wallet.trade_password_set" class="dialog-tip">
          还没有设置交易密码，请先
          <a href="javascript:;" @click="goSetTradePassword">设置交易密码</a>
        </p>
      </template>

      <template #footer>
        <el-button @click="transferVisible = false">取消</el-button>
        <el-button type="primary" :loading="transferBusy" :disabled="!canTransfer" @click="doTransfer">
          确认转账
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="tradeVisible"
      :title="wallet?.trade_password_set ? '修改交易密码' : '设置交易密码'"
      width="420px"
    >
      <p class="dialog-tip">交易密码为 6 位数字，用于转账等资金操作，请勿与登录密码相同。</p>
      <template v-if="wallet?.trade_password_set">
        <label class="label">原交易密码</label>
        <el-input v-model="tradeForm.old_password" type="password" maxlength="6" show-password placeholder="6 位数字" />
      </template>
      <label class="label">新交易密码</label>
      <el-input v-model="tradeForm.new_password" type="password" maxlength="6" show-password placeholder="6 位数字" />
      <label class="label">确认新交易密码</label>
      <el-input v-model="tradeForm.confirm" type="password" maxlength="6" show-password placeholder="再次输入" />
      <template #footer>
        <el-button @click="tradeVisible = false">取消</el-button>
        <el-button type="primary" :loading="tradeBusy" @click="saveTradePassword">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rechargeVisible" title="如何获取 M豆" width="420px">
      <div class="recharge-body">
        <p>M豆是 MM 内的虚拟积分，可用于用户之间的转账与互动。</p>
        <ul>
          <li>新用户注册即赠送 <b>1000 M豆</b></li>
          <li>可邀请好友或联系管理员充值</li>
          <li>转账实时到账，可在账单中查看明细</li>
        </ul>
      </div>
      <template #footer>
        <el-button type="primary" @click="rechargeVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import {
  ArrowLeft,
  ArrowRight,
  Bottom,
  ChatDotRound,
  Coin,
  Loading,
  Lock,
  Plus,
  Promotion,
  Refresh,
  Search,
  Tickets,
  Top,
  User
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { userApi, walletApi } from '../api'
import type { ContactUser, Wallet, WalletTransaction } from '../api/types'
import { useAuthStore } from '../stores/auth'
import AppAvatar from '../components/AppAvatar.vue'
import NavRail from '../components/NavRail.vue'

const router = useRouter()
const auth = useAuthStore()

const wallet = ref<Wallet | null>(null)
const transactions = ref<WalletTransaction[]>([])
const total = ref(0)
const page = ref(1)
const loading = ref(false)
const loadingMore = ref(false)

const flowFilter = ref<'all' | 'in' | 'out'>('all')
const flowFilters = [
  { key: 'all', label: '全部' },
  { key: 'in', label: '收入' },
  { key: 'out', label: '支出' }
] as const

const filtered = computed(() => {
  if (flowFilter.value === 'all') return transactions.value
  if (flowFilter.value === 'in') return transactions.value.filter((t) => t.amount >= 0)
  return transactions.value.filter((t) => t.amount < 0)
})

const transferVisible = ref(false)
const transferBusy = ref(false)
const userQuery = ref('')
const userResults = ref<ContactUser[]>([])
const searching = ref(false)
const selectedUser = ref<ContactUser | null>(null)
const transferAmount = ref(100)
const transferRemark = ref('')
const transferPassword = ref('')
let searchTimer: ReturnType<typeof setTimeout> | undefined

const searchResults = computed(() => userResults.value)

const canTransfer = computed(
  () =>
    !!selectedUser.value &&
    transferAmount.value > 0 &&
    /^\d{6}$/.test(transferPassword.value) &&
    !!wallet.value?.trade_password_set
)

const tradeVisible = ref(false)
const tradeBusy = ref(false)
const tradeForm = reactive({ old_password: '', new_password: '', confirm: '' })

const rechargeVisible = ref(false)

watch(userQuery, (q) => {
  if (searchTimer) clearTimeout(searchTimer)
  selectedUser.value = null
  if (!q.trim()) {
    userResults.value = []
    return
  }
  searching.value = true
  searchTimer = setTimeout(async () => {
    try {
      const list = await userApi.search(q.trim())
      userResults.value = list.filter((u) => u.uid !== auth.user?.uid)
    } catch {
      userResults.value = []
    } finally {
      searching.value = false
    }
  }, 260)
})

function formatAmount(v: number) {
  return Number(v || 0).toLocaleString('zh-CN')
}

function formatTime(v: string) {
  return dayjs(v).format('YYYY-MM-DD HH:mm')
}

function typeLabel(type: string) {
  if (type === 'welcome') return '新用户赠送'
  if (type === 'admin_adjust') return '管理员调整'
  return 'M豆转账'
}

function flowTitle(item: WalletTransaction) {
  if (item.type === 'welcome') return '新用户赠送'
  if (item.type === 'admin_adjust') return '管理员调整'
  if (item.amount >= 0) return item.counterparty_name ? `${item.counterparty_name} 转入` : '转入'
  return item.counterparty_name ? `转给 ${item.counterparty_name}` : '转出'
}

async function loadWallet() {
  wallet.value = await walletApi.info()
}

async function loadTransactions(reset = false) {
  if (reset) {
    page.value = 1
    loading.value = true
  } else {
    loadingMore.value = true
  }
  try {
    const res = await walletApi.transactions(page.value, 20)
    transactions.value = reset ? res.list : [...transactions.value, ...res.list]
    total.value = res.total
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

async function loadAll() {
  try {
    await Promise.all([loadWallet(), loadTransactions(true)])
  } catch {
    // handled by interceptor
  }
}

async function loadMore() {
  page.value += 1
  await loadTransactions(false)
}

function openTransfer() {
  transferVisible.value = true
  userQuery.value = ''
  userResults.value = []
  selectedUser.value = null
  transferAmount.value = 100
  transferRemark.value = ''
  transferPassword.value = ''
}

function pickUser(user: ContactUser) {
  selectedUser.value = user
  userResults.value = []
}

async function doTransfer() {
  if (!selectedUser.value) return
  if (!/^\d{6}$/.test(transferPassword.value)) {
    ElMessage.warning('请输入 6 位数字交易密码')
    return
  }
  transferBusy.value = true
  try {
    const res = await walletApi.transfer({
      to_uid: selectedUser.value.uid,
      amount: transferAmount.value,
      password: transferPassword.value,
      remark: transferRemark.value.trim()
    })
    ElMessage.success(`已向 ${res.to_nickname || selectedUser.value.nickname} 转账 ${formatAmount(transferAmount.value)} M豆`)
    transferVisible.value = false
    await loadAll()
  } finally {
    transferBusy.value = false
  }
}

function openTradePassword() {
  tradeForm.old_password = ''
  tradeForm.new_password = ''
  tradeForm.confirm = ''
  tradeVisible.value = true
}

function goSetTradePassword() {
  transferVisible.value = false
  openTradePassword()
}

async function saveTradePassword() {
  if (!/^\d{6}$/.test(tradeForm.new_password)) {
    ElMessage.warning('交易密码需为 6 位数字')
    return
  }
  if (tradeForm.new_password !== tradeForm.confirm) {
    ElMessage.warning('两次输入的交易密码不一致')
    return
  }
  if (wallet.value?.trade_password_set && !/^\d{6}$/.test(tradeForm.old_password)) {
    ElMessage.warning('请输入原交易密码')
    return
  }
  tradeBusy.value = true
  try {
    await walletApi.setTradePassword(
      tradeForm.new_password,
      wallet.value?.trade_password_set ? tradeForm.old_password : undefined
    )
    ElMessage.success(wallet.value?.trade_password_set ? '交易密码已修改' : '交易密码已设置')
    tradeVisible.value = false
    await loadWallet()
  } finally {
    tradeBusy.value = false
  }
}

function openRecharge() {
  rechargeVisible.value = true
}

onMounted(async () => {
  try {
    await auth.fetchMe()
  } catch {
    router.replace('/login')
    return
  }
  await loadAll()
})
</script>

<style scoped>
.wallet-shell {
  height: var(--app-height, 100vh);
  min-height: var(--app-height, 100vh);
  display: flex;
  overflow: hidden;
}

.wallet-page {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background:
    radial-gradient(circle at 8% 0%, #eef2ff 0%, transparent 34%),
    radial-gradient(circle at 100% 4%, #fdf4ff 0%, transparent 32%),
    var(--mm-bg);
}

.topbar {
  height: 62px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  background: rgba(255, 255, 255, 0.78);
  border-bottom: 1px solid rgba(232, 236, 244, 0.8);
  backdrop-filter: blur(16px);
}

.back-btn {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  border: 1px solid var(--mm-line);
  background: #fff;
  color: #64748b;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: all 0.18s ease;
}

.back-btn:hover {
  color: #6366f1;
  border-color: #c7d2fe;
}

.back-btn.spin .el-icon {
  animation: spin 0.9s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.topbar-title {
  font-weight: 700;
  font-size: 16px;
  color: #1e293b;
}

.wallet-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 22px 26px 40px;
  max-width: 860px;
  width: 100%;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.balance-card {
  position: relative;
  overflow: hidden;
  border-radius: 26px;
  padding: 26px 28px;
  color: #fff;
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 55%, #c026d3 100%);
  box-shadow: 0 24px 50px -22px rgba(99, 102, 241, 0.75);
}

.orb {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.18);
  filter: blur(2px);
}

.orb.one {
  width: 190px;
  height: 190px;
  right: -60px;
  top: -90px;
}

.orb.two {
  width: 130px;
  height: 130px;
  right: 70px;
  bottom: -80px;
  background: rgba(255, 255, 255, 0.12);
}

.balance-head {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
}

.balance-label {
  font-size: 13px;
  letter-spacing: 0.5px;
  opacity: 0.86;
}

.safe-tag {
  background: rgba(255, 255, 255, 0.9) !important;
  border: none !important;
}

.balance-value {
  position: relative;
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 8px 0 22px;
}

.balance-value b {
  font-size: 46px;
  font-weight: 800;
  letter-spacing: -1px;
  line-height: 1.1;
}

.balance-value span {
  font-size: 15px;
  opacity: 0.85;
}

.balance-actions {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.bal-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px solid rgba(255, 255, 255, 0.4);
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  padding: 9px 16px;
  border-radius: 12px;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.18s ease;
  backdrop-filter: blur(6px);
}

.bal-btn:hover {
  background: rgba(255, 255, 255, 0.28);
}

.bal-btn.primary {
  background: #fff;
  color: #4f46e5;
  border-color: #fff;
  font-weight: 600;
}

.flow-card {
  background: #fff;
  border-radius: 22px;
  padding: 18px 20px 12px;
  border: 1px solid var(--mm-line);
  box-shadow: 0 14px 34px -26px rgba(30, 41, 59, 0.4);
}

.flow-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.flow-head h2 {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
  margin: 0;
}

.flow-filters {
  display: flex;
  gap: 6px;
}

.flow-chip {
  border: 1px solid var(--mm-line);
  background: #f8fafc;
  color: #64748b;
  border-radius: 999px;
  padding: 5px 13px;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.16s ease;
}

.flow-chip.active {
  background: #eef2ff;
  border-color: #c7d2fe;
  color: #4f46e5;
  font-weight: 600;
}

.flow-list {
  display: flex;
  flex-direction: column;
}

.flow-row {
  display: flex;
  align-items: center;
  gap: 13px;
  padding: 12px 2px;
  border-bottom: 1px solid #f1f5f9;
}

.flow-row:last-child {
  border-bottom: none;
}

.flow-icon {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 14px;
  display: grid;
  place-items: center;
  font-size: 18px;
}

.flow-icon.in {
  background: #ecfdf5;
  color: #059669;
}

.flow-icon.out {
  background: #fef2f2;
  color: #dc2626;
}

.flow-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.flow-main b {
  font-size: 13.5px;
  color: #1e293b;
}

.flow-main span {
  font-size: 12px;
  color: #64748b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.flow-main small {
  font-size: 11px;
  color: #94a3b8;
}

.flow-amount {
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
}

.flow-amount.in {
  color: #059669;
}

.flow-amount.out {
  color: #dc2626;
}

.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 44px 0;
  color: #94a3b8;
  font-size: 13px;
}

.empty .el-icon {
  font-size: 28px;
}

.loading-icon {
  animation: spin 0.9s linear infinite;
}

.load-more {
  display: flex;
  justify-content: center;
  padding: 8px 0 4px;
}

.label {
  display: block;
  margin: 14px 0 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: #475569;
}

.dialog-tip {
  font-size: 12px;
  color: #94a3b8;
  line-height: 1.7;
  margin: 0;
}

.dialog-tip a {
  color: #4f46e5;
  font-weight: 600;
  text-decoration: none;
}

.user-picker {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.picker-tip {
  font-size: 12px;
  color: #94a3b8;
  padding: 4px 2px;
}

.picker-list {
  display: flex;
  flex-direction: column;
  max-height: 250px;
  overflow-y: auto;
}

.picker-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  border: none;
  background: transparent;
  padding: 9px 8px;
  border-radius: 12px;
  cursor: pointer;
  text-align: left;
}

.picker-row:hover {
  background: #f8fafc;
}

.picker-row div {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.picker-row b {
  font-size: 13.5px;
  color: #1e293b;
}

.picker-row span {
  font-size: 11.5px;
  color: #94a3b8;
}

.picker-row .el-icon {
  color: #cbd5e1;
}

.picked-user {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: 14px;
  background: #f8fafc;
  border: 1px solid var(--mm-line);
}

.picked-user div {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.picked-user b {
  font-size: 14px;
  color: #1e293b;
}

.picked-user span {
  font-size: 11.5px;
  color: #94a3b8;
}

.recharge-body {
  font-size: 13px;
  color: #475569;
  line-height: 1.9;
}

.recharge-body ul {
  padding-left: 18px;
  margin: 8px 0 0;
}

.mobile-nav {
  display: none;
}

@media (max-width: 860px) {
  .wallet-scroll {
    padding: 16px 14px 88px;
  }

  .balance-value b {
    font-size: 38px;
  }

  .mobile-nav {
    display: flex;
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    height: 64px;
    background: rgba(255, 255, 255, 0.94);
    border-top: 1px solid var(--mm-line);
    backdrop-filter: blur(16px);
    z-index: 20;
  }

  .mnav-btn {
    flex: 1;
    border: none;
    background: transparent;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 3px;
    font-size: 11px;
    color: #94a3b8;
  }

  .mnav-btn.active {
    color: #4f46e5;
  }

  .mnav-btn .el-icon {
    font-size: 20px;
  }
}
</style>