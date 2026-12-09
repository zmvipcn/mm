<template>
  <div class="page-shell">
    <NavRail active="me" />
    <div class="settings-page">
    <header class="topbar">
      <button class="back-btn" @click="router.push('/me')">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <span class="topbar-title">设置</span>
      <span class="topbar-tail" />
    </header>

    <main class="settings-scroll">
      <section class="account-card">
        <div class="current-account">
          <AppAvatar
            :src="auth.user?.avatar"
            :name="auth.user?.nickname"
            :uid="auth.user?.uid"
            :size="58"
            :radius="18"
            :online="true"
          />
          <div class="current-info">
            <b>{{ auth.user?.nickname }}</b>
            <span>ID {{ auth.user?.uid }} · @{{ auth.user?.username }}</span>
          </div>
          <span class="current-badge">当前</span>
        </div>
      </section>

      <section class="menu-card">
        <div class="menu-title">账号与安全</div>
        <button class="menu-row" @click="openProfile('profile')">
          <span class="menu-icon"><el-icon><User /></el-icon></span>
          <span class="menu-label">个人资料</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
        <button class="menu-row" @click="openProfile('password')">
          <span class="menu-icon"><el-icon><Lock /></el-icon></span>
          <span class="menu-label">修改密码</span>
          <el-icon class="menu-chevron"><ArrowRight /></el-icon>
        </button>
      </section>

      <section class="menu-card">
        <div class="menu-title accounts-title">
          <span>切换账号</span>
          <span class="accounts-count">{{ auth.accounts.length }} 个已保存账号</span>
        </div>
        <div
          v-for="account in auth.accounts"
          :key="account.uid"
          class="account-row"
        >
          <AppAvatar
            :src="account.avatar"
            :name="account.nickname"
            :uid="account.uid"
            :size="42"
            :radius="13"
          />
          <div class="account-info">
            <b>{{ account.nickname }}</b>
            <span>ID {{ account.uid }} · @{{ account.username }}</span>
          </div>
          <span v-if="account.uid === auth.user?.uid" class="account-current">使用中</span>
          <template v-else>
            <button
              class="switch-btn"
              :disabled="!account.token || switching === account.uid"
              @click="switchTo(account.uid)"
            >
              {{ account.token ? '切换' : '需重新登录' }}
            </button>
            <button class="remove-btn" title="移除账号" @click="removeAccount(account)">
              <el-icon><Delete /></el-icon>
            </button>
          </template>
        </div>

        <button class="add-account" @click="router.push('/login?add=1')">
          <el-icon><Plus /></el-icon>
          添加账号
        </button>
      </section>

      <button class="logout-btn" @click="logout">
        <el-icon><SwitchButton /></el-icon>
        退出当前账号
      </button>

      <p class="version">MM · v1.0.0</p>
    </main>

    <ProfileDialog v-model="showProfile" :initial-tab="profileTab" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowLeft,
  ArrowRight,
  Delete,
  Lock,
  Plus,
  SwitchButton,
  User
} from '@element-plus/icons-vue'
import { useAuthStore, type SavedAccount } from '../stores/auth'
import { useChatStore } from '../stores/chat'
import AppAvatar from '../components/AppAvatar.vue'
import NavRail from '../components/NavRail.vue'
import ProfileDialog from '../components/ProfileDialog.vue'

const router = useRouter()
const auth = useAuthStore()
const chat = useChatStore()

const showProfile = ref(false)
const profileTab = ref<'profile' | 'password'>('profile')
const switching = ref(0)

function openProfile(tab: 'profile' | 'password') {
  profileTab.value = tab
  showProfile.value = true
}

async function switchTo(uid: number) {
  if (switching.value) return
  switching.value = uid
  try {
    await auth.switchAccount(uid)
    chat.reset()
    ElMessage.success('已切换账号')
    router.replace('/')
  } catch (err: any) {
    ElMessage.error(err?.message || '切换失败，请重新登录')
  } finally {
    switching.value = 0
  }
}

async function removeAccount(account: SavedAccount) {
  try {
    await ElMessageBox.confirm(
      `从本机移除账号 ${account.nickname}（ID ${account.uid}）？`,
      '移除账号',
      { type: 'warning', confirmButtonText: '移除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  auth.forgetAccount(account.uid)
  ElMessage.success('已移除')
}

async function logout() {
  try {
    await ElMessageBox.confirm('确定退出当前账号？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  showProfile.value = false
  await auth.logout()
  chat.reset()
  router.replace('/login')
}

onMounted(async () => {
  try {
    await auth.fetchMe()
  } catch {
    router.replace('/login')
  }
})
</script>

<style scoped>
.page-shell {
  height: var(--app-height, 100vh);
  min-height: var(--app-height, 100vh);
  display: flex;
  overflow: hidden;
}

.settings-page {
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
}

.back-btn:hover {
  color: var(--mm-primary);
  border-color: #c7d2fe;
  background: var(--mm-primary-soft);
}

.topbar-title {
  font-size: 17px;
  font-weight: 700;
}

.settings-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 18px 18px calc(28px + env(safe-area-inset-bottom, 0px));
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 15px;
}

.account-card,
.menu-card,
.logout-btn,
.version {
  width: 100%;
  max-width: 680px;
}

.account-card {
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  border-radius: 22px;
  padding: 16px;
  box-shadow: 0 18px 38px rgba(99, 102, 241, 0.26);
}

.current-account {
  display: flex;
  align-items: center;
  gap: 13px;
}

.current-account :deep(.avatar) {
  border: 3px solid rgba(255, 255, 255, 0.55);
}

.current-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.current-info b {
  color: #fff;
  font-size: 17px;
}

.current-info span {
  color: rgba(255, 255, 255, 0.78);
  font-size: 11.5px;
}

.current-badge {
  padding: 3px 10px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
  font-size: 10.5px;
  font-weight: 700;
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

.accounts-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.accounts-count {
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0;
  text-transform: none;
  color: #b6c0d2;
}

.menu-row,
.account-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 11px;
  border: none;
  border-radius: 15px;
  background: transparent;
  text-align: left;
}

.menu-row {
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

.menu-label {
  flex: 1;
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
}

.menu-chevron {
  color: #cbd5e1;
  font-size: 14px;
}

.account-row + .account-row {
  border-top: 1px solid #f1f5f9;
}

.account-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.account-info b {
  font-size: 13.5px;
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-info span {
  font-size: 10.5px;
  color: #94a3b8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-current {
  padding: 3px 9px;
  border-radius: 20px;
  background: #eef2ff;
  color: var(--mm-primary);
  font-size: 10.5px;
  font-weight: 700;
}

.switch-btn {
  padding: 5px 11px;
  border: 1px solid #c7d2fe;
  border-radius: 9px;
  background: #eef2ff;
  color: var(--mm-primary);
  font-size: 11px;
  font-weight: 650;
  cursor: pointer;
}

.switch-btn:disabled {
  border-color: #e2e8f0;
  background: #f8fafc;
  color: #94a3b8;
  cursor: not-allowed;
}

.remove-btn {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #cbd5e1;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.remove-btn:hover {
  background: #fef2f2;
  color: #ef4444;
}

.add-account {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 6px;
  padding: 11px;
  border: 1px dashed #c7d2fe;
  border-radius: 14px;
  background: #f8faff;
  color: var(--mm-primary);
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
}

.add-account:hover {
  background: #eef2ff;
}

.logout-btn {
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 1px solid #fee2e2;
  border-radius: 16px;
  background: #fff;
  color: #dc2626;
  font-size: 13.5px;
  font-weight: 650;
  cursor: pointer;
}

.logout-btn:hover {
  background: #fef2f2;
  border-color: #fecaca;
}

.version {
  margin: 0;
  text-align: center;
  font-size: 10.5px;
  color: #a8b3c7;
}

@media (max-width: 768px) {
  .topbar {
    height: 54px;
    padding: 0 14px;
  }
  .settings-scroll {
    padding: 13px 13px calc(18px + env(safe-area-inset-bottom, 0px));
    gap: 13px;
  }
  .account-card {
    border-radius: 20px;
  }
  .menu-card {
    border-radius: 19px;
  }
}
</style>
