<template>
  <div class="admin-page">
    <header class="admin-head">
      <div class="head-left">
        <button class="back-btn" @click="router.push('/me')">
          <el-icon><ArrowLeft /></el-icon>
        </button>
        <div class="brand">
          <div class="brand-mark">M</div>
          <div>
            <h1>管理控制台</h1>
            <p>用户、文件、客户端与系统配置</p>
          </div>
        </div>
      </div>
      <div class="head-right">
        <div class="admin-user">
          <AppAvatar
            :src="auth.user?.avatar"
            :name="auth.user?.nickname"
            :uid="auth.user?.uid"
            :size="38"
            :radius="12"
          />
          <div>
            <b>{{ auth.user?.nickname }}</b>
            <span>{{ roleLabel(auth.user?.role) }} · ID {{ auth.user?.uid }}</span>
          </div>
        </div>
        <el-button :icon="ChatDotRound" @click="router.push('/me')">返回我的</el-button>
      </div>
    </header>

    <div class="admin-body">
      <aside class="admin-side">
        <button
          v-for="item in menus"
          :key="item.key"
          :class="['side-btn', { active: menu === item.key }]"
          @click="menu = item.key"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <i v-if="item.key === 'messages' && stats.feedback_pending" class="side-badge">
            {{ stats.feedback_pending }}
          </i>
        </button>
        <div class="side-foot">MM Admin<br />v1.0.0</div>
      </aside>

      <main class="admin-main">
      <template v-if="menu === 'home'">
      <section class="stat-grid">
        <div class="stat-card">
          <span class="stat-icon i1"><el-icon><User /></el-icon></span>
          <div>
            <small>用户总数</small>
            <b>{{ stats.users }}</b>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon i2"><el-icon><Connection /></el-icon></span>
          <div>
            <small>当前在线</small>
            <b>{{ stats.online }}</b>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon i3"><el-icon><ChatDotRound /></el-icon></span>
          <div>
            <small>消息总数</small>
            <b>{{ stats.messages }}</b>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon i4"><el-icon><DataAnalysis /></el-icon></span>
          <div>
            <small>会话总数</small>
            <b>{{ stats.conversations }}</b>
          </div>
        </div>
      </section>

      <section class="group-overview">
        <div class="group-chip test">
          <span>测试用户</span>
          <b>{{ stats.groups.test || 0 }}</b>
        </div>
        <div class="group-chip trial">
          <span>尝鲜用户</span>
          <b>{{ stats.groups.trial || 0 }}</b>
        </div>
        <div class="group-chip formal">
          <span>正式用户</span>
          <b>{{ stats.groups.formal || 0 }}</b>
        </div>
        <div class="group-chip admin">
          <span>管理员</span>
          <b>{{ stats.admins }}</b>
        </div>
        <div class="group-chip disabled">
          <span>已禁用</span>
          <b>{{ stats.disabled }}</b>
        </div>
      </section>

      <section class="quick-grid">
        <button v-if="can(['apps.view', 'files.view'])" class="quick-card" @click="filesTab = 'apps'; menu = 'files'">
          <span class="quick-icon apps"><el-icon><Cellphone /></el-icon></span>
          <div>
            <b>客户端管理</b>
            <span>{{ stats.apps }} 个版本 · 上传 / 推送</span>
          </div>
          <el-icon class="quick-arrow"><ArrowRight /></el-icon>
        </button>
        <button v-if="can('feedback.view')" class="quick-card" @click="messagesTab = 'feedback'; menu = 'messages'">
          <span class="quick-icon feedback"><el-icon><ChatLineSquare /></el-icon></span>
          <div>
            <b>用户反馈</b>
            <span>{{ stats.feedback_pending }} 条待处理</span>
          </div>
          <el-icon class="quick-arrow"><ArrowRight /></el-icon>
        </button>
        <button v-if="can('settings.view')" class="quick-card" @click="menu = 'settings'">
          <span class="quick-icon config"><el-icon><Setting /></el-icon></span>
          <div>
            <b>系统配置</b>
            <span>站点信息 / 注册 / 反馈</span>
          </div>
          <el-icon class="quick-arrow"><ArrowRight /></el-icon>
        </button>
      </section>
      </template>

      <section v-else-if="menu === 'users'" class="table-card">
        <div class="table-head">
          <div class="filters">
            <el-input
              v-model="filters.q"
              placeholder="搜索用户名 / 昵称 / 手机 / 邮箱 / ID"
              :prefix-icon="Search"
              clearable
              style="width: 230px"
              @keyup.enter="loadUsers(1)"
            />
            <el-select v-model="filters.role" placeholder="角色" clearable style="width: 130px">
              <el-option label="超级管理员" value="super_admin" />
              <el-option label="管理员" value="admin" />
              <el-option label="普通用户" value="user" />
            </el-select>
            <el-select v-model="filters.group" placeholder="分组" clearable style="width: 130px">
              <el-option label="测试用户" value="test" />
              <el-option label="尝鲜用户" value="trial" />
              <el-option label="正式用户" value="formal" />
            </el-select>
            <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
              <el-option label="正常" value="1" />
              <el-option label="禁用" value="0" />
            </el-select>
            <el-button type="primary" :icon="Search" @click="loadUsers(1)">查询</el-button>
            <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
          </div>
          <div class="table-actions">
            <el-button v-if="can('users.create')" type="primary" :icon="Plus" @click="openCreate">新建用户</el-button>
            <el-button :icon="Refresh" circle @click="loadAll" />
          </div>
        </div>

        <el-table :data="users" v-loading="loading" row-key="uid" class="user-table">
          <el-table-column label="UID" prop="uid" width="80">
            <template #default="{ row }">
              <span class="uid-badge">{{ row.uid }}</span>
            </template>
          </el-table-column>
          <el-table-column label="用户" min-width="200">
            <template #default="{ row }">
              <div class="user-cell">
                <AppAvatar
                  :src="row.avatar"
                  :name="row.nickname"
                  :uid="row.uid"
                  :size="38"
                  :radius="12"
                />
                <div>
                  <b>{{ row.nickname }}</b>
                  <span>@{{ row.username }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="角色" width="120">
            <template #default="{ row }">
              <el-tag :type="roleTagType(row.role)" effect="light" round>
                {{ roleLabel(row.role) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="分组" width="110">
            <template #default="{ row }">
              <el-tag :type="groupTagType(row.user_group)" effect="plain" round>
                {{ groupLabel(row.user_group) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.role === 'super_admin'" type="success" effect="light" round>
                {{ row.status === 1 ? '正常' : '已禁用' }}
              </el-tag>
              <el-switch
                v-else
                :model-value="row.status === 1"
                :disabled="!canManage(row) || !can('users.status')"
                @change="(v: boolean) => toggleStatus(row, v)"
              />
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="160">
            <template #default="{ row }">
              <span class="time-text">{{ formatFullTime(row.created_at) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="286" fixed="right">
            <template #default="{ row }">
              <div class="row-actions">
                <el-button v-if="can('users.edit')" size="small" text type="primary" :icon="Edit" @click="openEdit(row)">
                  编辑
                </el-button>
                <el-button
                  v-if="canManage(row) && can('users.wallet_view')"
                  size="small"
                  text
                  type="warning"
                  :icon="Coin"
                  @click="openWallet(row)"
                >
                  M豆
                </el-button>
                <el-button v-if="can('users.reset_password')" size="small" text :icon="Key" @click="openReset(row)">改密</el-button>
                <el-button
                  v-if="can('users.delete')"
                  size="small"
                  text
                  type="danger"
                  :icon="Delete"
                  :disabled="row.uid === 1000 || row.uid === auth.user?.uid || !canManage(row)"
                  @click="removeUser(row)"
                >
                  删除
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>

        <div class="pager">
          <span class="total-text">共 {{ total }} 位用户</span>
          <el-pagination
            v-model:current-page="page"
            :page-size="size"
            :total="total"
            layout="prev, pager, next"
            background
            @current-change="loadUsers"
          />
        </div>
      </section>

      <AdminMessages v-else-if="menu === 'messages'" :tab="messagesTab" />
      <AdminSubscriptions v-else-if="menu === 'subscriptions'" />
      <AdminMiniFronts v-else-if="menu === 'minifronts'" />
      <AdminMiniBackends v-else-if="menu === 'minibackends'" />
      <AdminFilesHub v-else-if="menu === 'files'" :tab="filesTab" />
      <AdminSiteAuth v-else-if="menu === 'sites'" />
      <AdminSettings v-else-if="menu === 'settings'" />
      <AdminApiKeys v-else-if="menu === 'api'" />
      <AdminPush v-else-if="menu === 'push'" />
      <AdminPermissions v-else-if="menu === 'permissions'" />
      </main>
    </div>

    <el-dialog v-model="createVisible" title="新建用户" width="460px">
      <label class="label">用户名</label>
      <el-input v-model="createForm.username" placeholder="3-32 位字母、数字或下划线" />
      <label class="label">昵称</label>
      <el-input v-model="createForm.nickname" placeholder="可选" />
      <label class="label">初始密码</label>
      <el-input v-model="createForm.password" type="password" show-password placeholder="至少 6 位" />
      <label class="label">角色</label>
      <el-select v-model="createForm.role" style="width: 100%" :disabled="!isSuper">
        <el-option label="普通用户" value="user" />
        <el-option v-if="isSuper" label="管理员" value="admin" />
      </el-select>
      <label class="label">用户分组</label>
      <el-select v-model="createForm.user_group" style="width: 100%">
        <el-option label="测试用户" value="test" />
        <el-option label="尝鲜用户" value="trial" />
        <el-option label="正式用户" value="formal" />
      </el-select>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createUser">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑用户" width="460px">
      <div class="edit-head">
        <AppAvatar :src="editForm.avatar" :name="editForm.nickname" :uid="editForm.uid" :size="46" :radius="14" />
        <div>
          <b>{{ editForm.nickname }}</b>
          <span>ID {{ editForm.uid }} · @{{ editForm.username }}</span>
        </div>
      </div>
      <label class="label">昵称</label>
      <el-input v-model="editForm.nickname" maxlength="32" />
      <label class="label">真实姓名</label>
      <el-input v-model="editForm.real_name" maxlength="50" placeholder="选填" />
      <label class="label">手机号</label>
      <el-input v-model="editForm.phone" maxlength="20" placeholder="选填" />
      <label class="label">邮箱</label>
      <el-input v-model="editForm.email" maxlength="100" placeholder="选填" />
      <label class="label">个性签名</label>
      <el-input v-model="editForm.signature" maxlength="100" placeholder="选填" />
      <template v-if="canChangeRole(editForm)">
        <label class="label">角色</label>
        <el-select v-model="editForm.role" style="width: 100%">
          <el-option label="普通用户" value="user" />
          <el-option label="管理员" value="admin" />
        </el-select>
      </template>
      <label class="label">用户分组</label>
      <el-select v-model="editForm.user_group" style="width: 100%">
        <el-option label="测试用户" value="test" />
        <el-option label="尝鲜用户" value="trial" />
        <el-option label="正式用户" value="formal" />
      </el-select>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="walletVisible" title="M豆管理" width="440px">
      <div class="edit-head">
        <AppAvatar :src="walletTarget?.avatar" :name="walletTarget?.nickname" :uid="walletTarget?.uid" :size="46" :radius="14" />
        <div>
          <b>{{ walletTarget?.nickname }}</b>
          <span>ID {{ walletTarget?.uid }} · @{{ walletTarget?.username }}</span>
        </div>
        <div class="wallet-balance">
          <small>当前余额</small>
          <strong>{{ (walletBalance ?? 0).toLocaleString('zh-CN') }}</strong>
        </div>
      </div>
      <p v-if="walletLoading" class="reset-tip">正在读取钱包…</p>
      <template v-else-if="can('users.wallet_adjust')">
        <label class="label">调整数量</label>
        <el-input-number v-model="walletAdjust" :step="100" controls-position="right" style="width: 100%" />
        <p class="wallet-hint">正数增加，负数扣除；调整后余额不能为负数。</p>
        <label class="label">备注</label>
        <el-input v-model="walletRemark" maxlength="60" placeholder="例如：活动奖励 / 违规扣除" />
        <label class="label">交易密码</label>
        <el-input
          v-model="walletTradePassword"
          type="password"
          show-password
          maxlength="6"
          placeholder="请输入你的 6 位交易密码"
        />
        <p class="wallet-hint">敏感操作需验证交易密码，可在「我的 - M豆钱包」设置或修改。</p>
      </template>
      <p v-else class="wallet-hint">仅可查看余额，没有调整 M豆 的权限。</p>
      <template #footer>
        <el-button @click="walletVisible = false">取消</el-button>
        <el-button
          v-if="can('users.wallet_adjust')"
          type="primary"
          :loading="saving"
          :disabled="walletLoading"
          @click="doAdjustWallet"
        >
          确认调整
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetVisible" title="重置密码" width="420px">
      <p class="reset-tip">正在为 <b>{{ resetTarget?.nickname }}</b>（ID {{ resetTarget?.uid }}）设置新密码</p>
      <el-input v-model="resetPassword" type="password" show-password placeholder="至少 6 位" />
      <label class="label">交易密码</label>
      <el-input
        v-model="resetTradePassword"
        type="password"
        show-password
        maxlength="6"
        placeholder="请输入你的 6 位交易密码"
      />
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowLeft,
  ArrowRight,
  Bell,
  Cellphone,
  ChatDotRound,
  ChatLineSquare,
  Coin,
  Connection,
  DataAnalysis,
  Delete,
  Edit,
  FolderOpened,
  Grid,
  HomeFilled,
  Key,
  Link,
  Lock,
  Plus,
  Promotion,
  Refresh,
  Search,
  Setting,
  User
} from '@element-plus/icons-vue'
import { adminApi } from '../api'
import type { User as UserType } from '../api/types'
import { useAuthStore } from '../stores/auth'
import { formatFullTime, groupLabel, roleLabel } from '../utils/format'
import { can } from '../utils/permission'
import AppAvatar from '../components/AppAvatar.vue'
import AdminSettings from './admin/AdminSettings.vue'
import AdminApiKeys from './admin/AdminApiKeys.vue'
import AdminMessages from './admin/AdminMessages.vue'
import AdminFilesHub from './admin/AdminFilesHub.vue'
import AdminSiteAuth from './admin/AdminSiteAuth.vue'
import AdminSubscriptions from './admin/AdminSubscriptions.vue'
import AdminPush from './admin/AdminPush.vue'
import AdminPermissions from './admin/AdminPermissions.vue'
import AdminMiniFronts from './admin/AdminMiniFronts.vue'
import AdminMiniBackends from './admin/AdminMiniBackends.vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const isSuper = computed(
  () => auth.user?.role === 'super_admin' || auth.user?.is_super === true
)

const roleRank = (role?: string) =>
  role === 'super_admin' ? 3 : role === 'admin' ? 2 : role === 'user' ? 1 : 0

function canManage(row: { role: string }) {
  return roleRank(auth.user?.role) > roleRank(row.role)
}

function canChangeRole(row: { role: string }) {
  return isSuper.value && roleRank(auth.user?.role) > roleRank(row.role)
}

type MenuKey =
  | 'home'
  | 'users'
  | 'messages'
  | 'subscriptions'
  | 'minifronts'
  | 'minibackends'
  | 'files'
  | 'sites'
  | 'api'
  | 'push'
  | 'settings'
  | 'permissions'

interface MenuItem {
  key: MenuKey
  label: string
  icon: unknown
  permission?: string | string[]
  superOnly?: boolean
}

const allMenus: MenuItem[] = [
  { key: 'home', label: '首页', icon: HomeFilled, permission: 'dashboard.view' },
  { key: 'users', label: '用户管理', icon: User, permission: 'users.view' },
  {
    key: 'messages',
    label: '消息',
    icon: ChatDotRound,
    permission: ['notices.view', 'feedback.view']
  },
  { key: 'subscriptions', label: '订阅号', icon: Promotion, permission: 'subscriptions.view' },
  {
    key: 'minifronts',
    label: '小程序前台',
    icon: Grid,
    permission: 'miniapps.view'
  },
  {
    key: 'minibackends',
    label: '小程序后台',
    icon: Setting,
    permission: ['miniapps.view', 'miniapps.signup.view']
  },
  {
    key: 'files',
    label: '文件',
    icon: FolderOpened,
    permission: ['apps.view', 'files.view']
  },
  { key: 'sites', label: '网站授权', icon: Link, permission: 'sites.view' },
  { key: 'api', label: 'API 密钥', icon: Key, permission: 'api_keys.view' },
  { key: 'push', label: '推送配置', icon: Bell, permission: 'push.view' },
  { key: 'settings', label: '系统配置', icon: Setting, permission: 'settings.view' },
  { key: 'permissions', label: '权限管理', icon: Lock, superOnly: true }
]

const menus = computed(() =>
  allMenus.filter(
    (item) => (!item.superOnly || isSuper.value) && can(item.permission)
  )
)

function menuFromQuery(): MenuKey {
  let key = typeof route.query.menu === 'string' ? route.query.menu : ''
  if (key === 'signup' || key === 'h5' || key === 'miniapps') key = 'minibackends'
  return allMenus.some((item) => item.key === key) ? (key as MenuKey) : 'home'
}

function ensureMenu() {
  if (!menus.value.some((item) => item.key === menu.value)) {
    menu.value = menus.value[0]?.key || 'home'
  }
}

const menu = ref<MenuKey>(menuFromQuery())
const messagesTab = ref('notices')
const filesTab = ref('apps')

const users = ref<UserType[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)
const saving = ref(false)

const filters = reactive({ q: '', role: '', group: '', status: '' })
const stats = ref({
  users: 0,
  online: 0,
  admins: 0,
  messages: 0,
  conversations: 0,
  disabled: 0,
  apps: 0,
  feedback_pending: 0,
  groups: { test: 0, trial: 0, formal: 0 } as Record<string, number>
})

const createVisible = ref(false)
const createForm = reactive({
  username: '',
  nickname: '',
  password: '',
  role: 'user',
  user_group: 'test'
})

const editVisible = ref(false)
const editForm = reactive({
  uid: 0,
  username: '',
  nickname: '',
  avatar: '',
  real_name: '',
  phone: '',
  email: '',
  signature: '',
  role: 'user',
  user_group: 'test'
})

const resetVisible = ref(false)
const resetTarget = ref<UserType | null>(null)
const resetPassword = ref('')
const resetTradePassword = ref('')

const walletVisible = ref(false)
const walletTarget = ref<UserType | null>(null)
const walletBalance = ref<number>(0)
const walletAdjust = ref(0)
const walletRemark = ref('')
const walletTradePassword = ref('')
const walletLoading = ref(false)

function roleTagType(role: string) {
  if (role === 'super_admin') return 'danger'
  if (role === 'admin') return 'warning'
  return 'info'
}

function groupTagType(group: string) {
  if (group === 'formal') return 'success'
  if (group === 'trial') return 'warning'
  return 'info'
}

async function loadUsers(targetPage = page.value) {
  loading.value = true
  try {
    const params: Record<string, any> = {
      page: targetPage,
      size: size.value
    }
    if (filters.q.trim()) params.q = filters.q.trim()
    if (filters.role) params.role = filters.role
    if (filters.group) params.group = filters.group
    if (filters.status !== '') params.status = filters.status
    const res = await adminApi.users(params)
    users.value = res.list
    total.value = res.total
    page.value = res.page
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  stats.value = await adminApi.stats()
}

function loadAll() {
  if (can('users.view')) loadUsers()
  if (can('dashboard.view')) loadStats()
}

function resetFilters() {
  filters.q = ''
  filters.role = ''
  filters.group = ''
  filters.status = ''
  loadUsers(1)
}

function openCreate() {
  createForm.username = ''
  createForm.nickname = ''
  createForm.password = ''
  createForm.role = 'user'
  createForm.user_group = 'test'
  createVisible.value = true
}

async function createUser() {
  if (!/^[a-zA-Z0-9_]{3,32}$/.test(createForm.username)) {
    ElMessage.warning('用户名需为 3-32 位字母、数字或下划线')
    return
  }
  if (createForm.password.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  saving.value = true
  try {
    await adminApi.create({ ...createForm })
    ElMessage.success('用户已创建')
    createVisible.value = false
    loadAll()
  } finally {
    saving.value = false
  }
}

function openEdit(row: UserType) {
  editForm.uid = row.uid
  editForm.username = row.username
  editForm.nickname = row.nickname
  editForm.avatar = row.avatar
  editForm.real_name = row.real_name || ''
  editForm.phone = row.phone || ''
  editForm.email = row.email || ''
  editForm.signature = row.signature || ''
  editForm.role = row.role
  editForm.user_group = row.user_group
  editVisible.value = true
}

async function saveEdit() {
  saving.value = true
  try {
    const payload: Record<string, any> = {
      nickname: editForm.nickname,
      real_name: editForm.real_name,
      phone: editForm.phone,
      email: editForm.email,
      signature: editForm.signature,
      user_group: editForm.user_group
    }
    if (canChangeRole(editForm)) payload.role = editForm.role
    await adminApi.update(editForm.uid, payload)
    ElMessage.success('已保存')
    editVisible.value = false
    loadAll()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: UserType, enabled: boolean) {
  try {
    await adminApi.update(row.uid, { status: enabled ? 1 : 0 })
    row.status = enabled ? 1 : 0
    ElMessage.success(enabled ? '已启用' : '已禁用')
    if (can('dashboard.view')) loadStats()
  } catch {
    // handled
  }
}

function openReset(row: UserType) {
  resetTarget.value = row
  resetPassword.value = ''
  resetTradePassword.value = ''
  resetVisible.value = true
}

async function doReset() {
  if (!resetTarget.value) return
  if (resetPassword.value.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  if (!/^\d{6}$/.test(resetTradePassword.value)) {
    ElMessage.warning('请输入 6 位数字交易密码')
    return
  }
  saving.value = true
  try {
    await adminApi.resetPassword(
      resetTarget.value.uid,
      resetPassword.value,
      resetTradePassword.value
    )
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } finally {
    saving.value = false
  }
}

async function openWallet(row: UserType) {
  walletTarget.value = row
  walletVisible.value = true
  walletLoading.value = true
  walletAdjust.value = 0
  walletRemark.value = ''
  walletTradePassword.value = ''
  walletBalance.value = 0
  try {
    const res = await adminApi.wallet(row.uid)
    walletBalance.value = res.wallet.balance
  } catch {
    walletVisible.value = false
  } finally {
    walletLoading.value = false
  }
}

async function doAdjustWallet() {
  if (!walletTarget.value) return
  if (!walletAdjust.value) {
    ElMessage.warning('调整数量不能为 0')
    return
  }
  if (!/^\d{6}$/.test(walletTradePassword.value)) {
    ElMessage.warning('请输入 6 位数字交易密码')
    return
  }
  saving.value = true
  try {
    const res = await adminApi.adjustWallet(
      walletTarget.value.uid,
      walletAdjust.value,
      walletRemark.value.trim(),
      walletTradePassword.value
    )
    walletBalance.value = res.balance
    walletAdjust.value = 0
    walletRemark.value = ''
    ElMessage.success('M豆已调整')
  } finally {
    saving.value = false
  }
}

async function removeUser(row: UserType) {
  let tradePassword = ''
  try {
    const { value } = await ElMessageBox.prompt(
      `确定删除用户 ${row.nickname}（ID ${row.uid}）？删除后该 ID 可被新用户复用。请输入交易密码确认。`,
      '删除用户',
      {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '6 位交易密码',
        inputPattern: /^\d{6}$/,
        inputErrorMessage: '请输入 6 位数字交易密码'
      }
    )
    tradePassword = value
  } catch {
    return
  }
  await adminApi.remove(row.uid, tradePassword)
  ElMessage.success('用户已删除')
  loadAll()
}

onMounted(async () => {
  try {
    await auth.fetchMe()
  } catch {
    // keep cached login state
  }
  ensureMenu()
  loadAll()
})
</script>

<style scoped>
.admin-page {
  min-height: var(--app-height, 100vh);
  background:
    radial-gradient(circle at 8% 0%, #eef2ff 0%, transparent 36%),
    radial-gradient(circle at 100% 100%, #fdf4ff 0%, transparent 40%),
    #f4f6fb;
}

.admin-head {
  height: 84px;
  padding: 0 34px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(255, 255, 255, 0.8);
  backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--mm-line);
  position: sticky;
  top: 0;
  z-index: 10;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.back-btn {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  border: 1px solid var(--mm-line);
  background: #fff;
  color: #64748b;
  cursor: pointer;
  display: grid;
  place-items: center;
  font-size: 18px;
}

.back-btn:hover {
  color: var(--mm-primary);
  border-color: #c7d2fe;
}

.brand {
  display: flex;
  align-items: center;
  gap: 13px;
}

.brand-mark {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  color: #fff;
  font-weight: 800;
  font-size: 21px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.32);
}

.brand h1 {
  margin: 0;
  font-size: 19px;
}

.brand p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--mm-muted);
}

.head-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.admin-user {
  display: flex;
  align-items: center;
  gap: 10px;
}

.admin-user div {
  display: flex;
  flex-direction: column;
}

.admin-user b {
  font-size: 13px;
}

.admin-user span {
  font-size: 11px;
  color: #94a3b8;
}

.admin-body {
  max-width: 1460px;
  margin: 0 auto;
  padding: 24px 34px 60px;
  display: flex;
  align-items: flex-start;
  gap: 22px;
}

.admin-side {
  width: 190px;
  flex-shrink: 0;
  position: sticky;
  top: 108px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px;
  background: #fff;
  border-radius: 20px;
  box-shadow: 0 14px 34px rgba(15, 23, 42, 0.06);
}

.side-btn {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border: none;
  border-radius: 12px;
  background: transparent;
  color: #64748b;
  font-size: 13px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
  transition: all 0.16s ease;
}

.side-btn .el-icon {
  font-size: 18px;
}

.side-btn:hover {
  background: #f7f9ff;
  color: var(--mm-primary);
}

.side-btn.active {
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  box-shadow: 0 8px 20px rgba(99, 102, 241, 0.28);
}

.side-badge {
  position: absolute;
  right: 10px;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 9px;
  background: #ef4444;
  color: #fff;
  font-size: 9.5px;
  font-style: normal;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.side-foot {
  margin-top: 8px;
  padding: 12px 12px 4px;
  border-top: 1px solid #f1f5f9;
  font-size: 10px;
  line-height: 1.7;
  color: #a8b3c7;
}

.admin-main {
  flex: 1;
  min-width: 0;
  margin: 0;
  padding: 0;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
  margin-top: 20px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  border: 1px solid #eef1f7;
  border-radius: 16px;
  background: #fff;
  text-align: left;
  cursor: pointer;
  box-shadow: 0 10px 26px rgba(15, 23, 42, 0.04);
  transition: all 0.16s ease;
}

.quick-card:hover {
  transform: translateY(-1px);
  border-color: #c7d2fe;
  box-shadow: 0 14px 30px rgba(99, 102, 241, 0.12);
}

.quick-icon {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 13px;
  display: grid;
  place-items: center;
  font-size: 19px;
  background: #eef2ff;
  color: #6366f1;
}

.quick-icon.feedback {
  background: #fff7ed;
  color: #f97316;
}

.quick-icon.config {
  background: #f5f3ff;
  color: #7c3aed;
}

.quick-card div {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.quick-card b {
  font-size: 13px;
  color: #1e293b;
}

.quick-card span {
  font-size: 10.5px;
  color: #94a3b8;
}

.quick-arrow {
  color: #cbd5e1;
  font-size: 14px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.stat-card {
  background: #fff;
  border-radius: 18px;
  padding: 20px;
  display: flex;
  align-items: center;
  gap: 16px;
  box-shadow: 0 12px 34px rgba(15, 23, 42, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.9);
}

.stat-icon {
  width: 52px;
  height: 52px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  font-size: 23px;
}

.i1 {
  background: #eef2ff;
  color: #6366f1;
}

.i2 {
  background: #ecfdf5;
  color: #10b981;
}

.i3 {
  background: #fff7ed;
  color: #f97316;
}

.i4 {
  background: #fdf4ff;
  color: #c026d3;
}

.stat-card small {
  display: block;
  font-size: 12px;
  color: var(--mm-muted);
  margin-bottom: 3px;
}

.stat-card b {
  font-size: 25px;
  letter-spacing: -0.5px;
}

.group-overview {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin: 16px 0 20px;
}

.group-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid var(--mm-line);
  font-size: 12px;
  color: #64748b;
}

.group-chip b {
  font-size: 15px;
  color: #0f172a;
}

.group-chip.test {
  border-left: 3px solid #94a3b8;
}

.group-chip.trial {
  border-left: 3px solid #f59e0b;
}

.group-chip.formal {
  border-left: 3px solid #10b981;
}

.group-chip.admin {
  border-left: 3px solid #ef4444;
}

.group-chip.disabled {
  border-left: 3px solid #cbd5e1;
}

.table-card {
  background: #fff;
  border-radius: 20px;
  padding: 20px;
  box-shadow: var(--mm-shadow);
}

.table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}

.table-actions {
  display: flex;
  gap: 8px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-cell div {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.user-cell b {
  font-size: 13px;
}

.user-cell span {
  font-size: 11px;
  color: #94a3b8;
}

.uid-badge {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 8px;
  background: #f1f5f9;
  color: #475569;
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.time-text {
  font-size: 12px;
  color: #94a3b8;
}

.row-actions {
  display: flex;
  gap: 2px;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 16px;
}

.total-text {
  font-size: 12px;
  color: #94a3b8;
}

.label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin: 14px 0 7px;
}

.label:first-child {
  margin-top: 4px;
}

.edit-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 6px;
}

.edit-head div {
  display: flex;
  flex-direction: column;
}

.edit-head b {
  font-size: 15px;
}

.edit-head span {
  font-size: 11px;
  color: #94a3b8;
}

.edit-head .wallet-balance {
  margin-left: auto;
  align-items: flex-end;
  gap: 2px;
}

.wallet-balance small {
  font-size: 11px;
  color: #94a3b8;
}

.wallet-balance strong {
  font-size: 20px;
  font-weight: 800;
  color: #b45309;
  font-variant-numeric: tabular-nums;
}

.wallet-hint {
  margin: 6px 0 0;
  font-size: 11.5px;
  color: #94a3b8;
}

.reset-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--mm-muted);
}

@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .admin-head {
    padding: 0 16px;
  }
  .admin-body {
    flex-direction: column;
    padding: 14px 14px 40px;
    gap: 14px;
  }
  .admin-side {
    position: static;
    width: 100%;
    flex-direction: row;
    overflow-x: auto;
    padding: 8px;
    border-radius: 16px;
  }
  .side-btn {
    flex-shrink: 0;
    padding: 9px 12px;
    white-space: nowrap;
  }
  .side-foot {
    display: none;
  }
  .admin-main {
    width: 100%;
  }
  .quick-grid {
    grid-template-columns: 1fr;
  }
  .admin-user {
    display: none;
  }
  .table-head {
    flex-direction: column;
    align-items: stretch;
  }
  .filters {
    overflow-x: auto;
  }
}
</style>