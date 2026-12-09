<template>
  <div class="me-shell">
    <NavRail active="me" />
    <div class="me-page">
    <header class="topbar">
      <button class="back-btn" @click="goChat">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <span class="topbar-title">我的</span>
      <span class="topbar-tail" />
    </header>

    <main class="me-scroll">
      <section class="hero-card">
        <div class="hero-cover">
          <span class="cover-orb one" />
          <span class="cover-orb two" />
        </div>
        <div class="hero-body">
          <AppAvatar
            :src="auth.user?.avatar"
            :name="auth.user?.nickname"
            :uid="auth.user?.uid"
            :size="82"
            :radius="26"
            :online="chat.wsConnected"
          />
          <div class="hero-info">
            <h1>{{ auth.user?.nickname || 'MM 用户' }}</h1>
            <p>ID {{ auth.user?.uid }} · @{{ auth.user?.username }}</p>
            <span class="role-pill">{{ roleText }}</span>
          </div>
          <button class="edit-btn" @click="openProfile('profile')">
            <el-icon><EditPen /></el-icon>
          </button>
        </div>

        <p class="bio">{{ auth.user?.bio || '还没有个性签名，点击右侧编辑添加。' }}</p>

        <div class="hero-stats">
          <div class="stat">
            <b>{{ chat.friends.length }}</b>
            <span>好友</span>
          </div>
          <div class="stat">
            <b>{{ chat.conversations.length }}</b>
            <span>会话</span>
          </div>
          <div class="stat">
            <b class="conn-text"><i :class="['conn-dot', { on: chat.wsConnected }]" />{{ chat.wsConnected ? '在线' : '离线' }}</b>
            <span>连接状态</span>
          </div>
        </div>
      </section>

      <section class="menu-card">
        <div class="menu-title">账号</div>
        <button class="menu-row" @click="router.push('/wallet')">
          <span class="menu-icon wallet"><el-icon><Coin /></el-icon></span>
          <span class="menu-label">M豆钱包</span>
          <span class="menu-extra">{{ wallet ? `${wallet.balance.toLocaleString('zh-CN')} M豆` : '余额与转账' }}</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
        <button class="menu-row" @click="router.push('/settings')">
          <span class="menu-icon"><el-icon><Setting /></el-icon></span>
          <span class="menu-label">设置</span>
          <span class="menu-extra">账号、切换账号与退出</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
        <button class="menu-row" @click="openProfile('profile')">
          <span class="menu-icon"><el-icon><User /></el-icon></span>
          <span class="menu-label">个人资料</span>
          <span class="menu-extra">{{ auth.user?.nickname }}</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
        <button class="menu-row" @click="openProfile('password')">
          <span class="menu-icon"><el-icon><Lock /></el-icon></span>
          <span class="menu-label">修改密码</span>
          <span class="menu-extra">保护账号安全</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
      </section>

      <section class="menu-card">
        <div class="menu-title">更多</div>
        <button v-if="auth.isAdmin" class="menu-row" @click="router.push('/admin')">
          <span class="menu-icon admin"><el-icon><DataAnalysis /></el-icon></span>
          <span class="menu-label">管理后台</span>
          <span class="menu-tag">管理员</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
        <button class="menu-row" @click="router.push('/download')">
          <span class="menu-icon download"><el-icon><Download /></el-icon></span>
          <span class="menu-label">下载 APP</span>
          <span class="menu-extra">Android 可用</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
        <button class="menu-row" @click="router.push('/about')">
          <span class="menu-icon about"><el-icon><InfoFilled /></el-icon></span>
          <span class="menu-label">关于</span>
          <span class="menu-extra">软件更新、帮助与反馈</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
      </section>

      <p class="version">MM · v1.0.0</p>
    </main>

    <nav class="mobile-nav">
      <button class="mnav-btn" @click="goChat">
        <el-icon><ChatDotRound /></el-icon>
        <span>消息</span>
      </button>
      <button class="mnav-btn" @click="goContacts">
        <el-icon><User /></el-icon>
        <span>通讯录</span>
      </button>
      <button class="mnav-btn active">
        <AppAvatar
          :src="auth.user?.avatar"
          :name="auth.user?.nickname"
          :uid="auth.user?.uid"
          :size="22"
          :radius="7"
        />
        <span>我的</span>
      </button>
    </nav>

      <ProfileDialog v-model="showProfile" :initial-tab="profileTab" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowLeft,
  ArrowRight,
  ChatDotRound,
  Coin,
  DataAnalysis,
  Download,
  EditPen,
  InfoFilled,
  Lock,
  Setting,
  User
} from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { useChatStore } from '../stores/chat'
import { walletApi } from '../api'
import type { Wallet } from '../api/types'
import { roleLabel } from '../utils/format'
import AppAvatar from '../components/AppAvatar.vue'
import NavRail from '../components/NavRail.vue'
import ProfileDialog from '../components/ProfileDialog.vue'

const router = useRouter()
const auth = useAuthStore()
const chat = useChatStore()

const showProfile = ref(false)
const profileTab = ref<'profile' | 'password'>('profile')
const wallet = ref<Wallet | null>(null)
const roleText = computed(() => roleLabel(auth.user?.role))

function openProfile(tab: 'profile' | 'password') {
  profileTab.value = tab
  showProfile.value = true
}

function goChat() {
  if (chat.activeId) chat.closeActive()
  router.push('/')
}

function goContacts() {
  if (chat.activeId) chat.closeActive()
  router.push({ path: '/', query: { tab: 'contacts' } })
}

onMounted(async () => {
  try {
    await auth.fetchMe()
    await chat.init()
    wallet.value = await walletApi.info().catch(() => null)
  } catch {
    router.replace('/login')
  }
})
</script>

<style scoped>
.me-shell {
  height: var(--app-height, 100vh);
  min-height: var(--app-height, 100vh);
  display: flex;
  overflow: hidden;
}

.me-page {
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

.back-btn,
.topbar-tail {
  width: 38px;
  height: 38px;
}

.back-btn {
  border: 1px solid var(--mm-line);
  border-radius: 12px;
  background: #fff;
  color: #475569;
  display: grid;
  place-items: center;
  cursor: pointer;
  font-size: 17px;
  transition: all 0.16s ease;
}

.back-btn:hover {
  color: var(--mm-primary);
  border-color: #c7d2fe;
  background: var(--mm-primary-soft);
}

.topbar-title {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.2px;
}

.me-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 18px 18px 28px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 15px;
}

.hero-card,
.menu-card,
.version {
  width: 100%;
  max-width: 680px;
}

.hero-card {
  position: relative;
  background: #fff;
  border-radius: 26px;
  overflow: hidden;
  box-shadow: 0 20px 46px rgba(15, 23, 42, 0.09);
}

.hero-cover {
  position: relative;
  height: 112px;
  overflow: hidden;
  background:
    radial-gradient(circle at 80% 10%, rgba(255, 255, 255, 0.35), transparent 35%),
    linear-gradient(135deg, #6366f1, #8b5cf6 58%, #d946ef);
}

.cover-orb {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.16);
}

.cover-orb.one {
  width: 150px;
  height: 150px;
  right: -38px;
  top: -60px;
}

.cover-orb.two {
  width: 82px;
  height: 82px;
  left: 42%;
  bottom: -54px;
}

.hero-body {
  position: relative;
  display: flex;
  align-items: flex-end;
  gap: 15px;
  padding: 0 22px;
  margin-top: -43px;
}

.hero-body :deep(.avatar) {
  border: 4px solid #fff;
  box-shadow: 0 10px 22px rgba(15, 23, 42, 0.16);
  flex-shrink: 0;
}

.hero-info {
  flex: 1;
  min-width: 0;
  padding-bottom: 4px;
}

.hero-info h1 {
  margin: 0;
  font-size: 22px;
  letter-spacing: -0.5px;
  color: #0f172a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hero-info p {
  margin: 4px 0 6px;
  font-size: 12px;
  color: #94a3b8;
}

.role-pill {
  display: inline-flex;
  padding: 2px 9px;
  border-radius: 20px;
  background: var(--mm-primary-soft);
  color: var(--mm-primary);
  font-size: 10.5px;
  font-weight: 700;
}

.edit-btn {
  align-self: flex-start;
  width: 36px;
  height: 36px;
  margin-left: auto;
  border: 1px solid var(--mm-line);
  border-radius: 12px;
  background: #fff;
  color: #64748b;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: all 0.16s ease;
}

.edit-btn:hover {
  color: var(--mm-primary);
  border-color: #c7d2fe;
  background: var(--mm-primary-soft);
}

.bio {
  margin: 13px 22px 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: #64748b;
  min-height: 20px;
}

.hero-stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  margin-top: 15px;
  border-top: 1px solid var(--mm-line);
  background: #fcfdff;
}

.stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  padding: 13px 6px;
}

.stat + .stat {
  border-left: 1px solid var(--mm-line);
}

.stat b {
  font-size: 17px;
  font-weight: 750;
  color: #1e293b;
}

.stat span {
  font-size: 10.5px;
  color: #94a3b8;
}

.conn-text {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 14px !important;
}

.conn-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #cbd5e1;
}

.conn-dot.on {
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.16);
}

.menu-card {
  background: #fff;
  border-radius: 22px;
  padding: 7px 10px 9px;
  box-shadow: 0 14px 36px rgba(15, 23, 42, 0.06);
}

.menu-title {
  padding: 10px 12px 6px;
  font-size: 10.5px;
  font-weight: 800;
  letter-spacing: 0.09em;
  text-transform: uppercase;
  color: #a0aec4;
}

.menu-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 11px;
  border: none;
  border-radius: 15px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease;
}

.menu-row:hover {
  background: #f7f9ff;
}

.menu-icon {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: #eef2ff;
  color: var(--mm-primary);
  font-size: 18px;
}

.menu-icon.wallet {
  background: linear-gradient(135deg, #fef3c7, #fde68a);
  color: #b45309;
}

.menu-icon.admin {
  background: #fff7ed;
  color: #ea580c;
}

.menu-icon.download {
  background: #ecfdf5;
  color: #059669;
}

.menu-icon.about {
  background: #f5f3ff;
  color: #7c3aed;
}

.menu-label {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
}

.menu-extra {
  max-width: 44%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11.5px;
  color: #a0aec4;
}

.menu-tag {
  padding: 2px 8px;
  border-radius: 20px;
  background: #fff7ed;
  color: #ea580c;
  font-size: 10px;
  font-weight: 700;
}

.menu-chevron {
  color: #cbd5e1;
  font-size: 14px;
  flex-shrink: 0;
}

.version {
  margin: 0;
  text-align: center;
  font-size: 10.5px;
  color: #a8b3c7;
  padding-bottom: 4px;
}

.mobile-nav {
  display: none;
}

.mnav-btn {
  position: relative;
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  color: #94a3b8;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 7px 2px 5px;
  font-size: 10.5px;
  cursor: pointer;
  transition: color 0.16s ease;
}

.mnav-btn .el-icon {
  font-size: 21px;
}

.mnav-btn.active {
  color: var(--mm-primary);
}

.mnav-btn.active :deep(.avatar) {
  box-shadow: 0 0 0 2px var(--mm-primary-soft);
}

@media (max-width: 768px) {
  .topbar {
    height: 54px;
    padding: 0 14px;
  }
  .topbar-title {
    font-size: 16px;
  }
  .me-scroll {
    padding: 13px 13px calc(18px + env(safe-area-inset-bottom, 0px));
    gap: 13px;
  }
  .hero-card {
    border-radius: 22px;
  }
  .hero-cover {
    height: 96px;
  }
  .hero-body {
    margin-top: -38px;
    padding: 0 17px;
    gap: 12px;
  }
  .hero-body :deep(.avatar) {
    width: 70px !important;
    height: 70px !important;
    border-radius: 22px !important;
  }
  .hero-info h1 {
    font-size: 19px;
  }
  .bio {
    margin: 11px 17px 0;
    font-size: 12px;
  }
  .menu-card {
    border-radius: 19px;
  }
  .mobile-nav {
    display: flex;
    flex-shrink: 0;
    align-items: stretch;
    background: rgba(255, 255, 255, 0.97);
    border-top: 1px solid var(--mm-line);
    padding: 4px 6px calc(4px + env(safe-area-inset-bottom, 0px));
    backdrop-filter: blur(16px);
    z-index: 20;
  }
}
</style>
