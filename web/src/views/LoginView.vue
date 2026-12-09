<template>
  <div class="login-page">
    <div class="orb orb-a" />
    <div class="orb orb-b" />
    <div class="orb orb-c" />

    <div class="login-shell">
      <section class="brand-panel">
        <div class="brand-top">
          <div class="brand-mark">M</div>
          <div>
            <h1>MM<span>.zmvip.cn</span></h1>
            <p>轻盈、安全、实时的沟通空间</p>
          </div>
        </div>

        <div class="brand-copy">
          <h2>让每一句对话<br />都值得期待。</h2>
          <p>多端同步 · 即时送达 · 群组协作 · 精细权限</p>
        </div>

        <ul class="feature-list">
          <li v-for="item in features" :key="item.title">
            <span class="feature-icon"><el-icon><component :is="item.icon" /></el-icon></span>
            <div>
              <strong>{{ item.title }}</strong>
              <small>{{ item.desc }}</small>
            </div>
          </li>
        </ul>

        <div class="brand-foot">
          <span class="pulse" />
          服务运行中 · {{ greeting }}
        </div>
      </section>

      <section class="form-panel">
        <div class="form-card">
          <button v-if="adding" class="add-back" @click="router.replace('/settings')">
            <el-icon><ArrowLeft /></el-icon>
            返回账号设置
          </button>
          <div v-if="!adding" class="tabs">
            <button :class="{ active: mode === 'login' }" @click="switchMode('login')">登录</button>
            <button :class="{ active: mode === 'register' }" @click="switchMode('register')">
              注册
            </button>
          </div>

          <div class="form-head">
            <h3>{{ adding ? '添加账号' : mode === 'login' ? '欢迎回来' : '创建新账号' }}</h3>
            <p v-if="adding">登录后会保留当前账号，可在设置中随时切换</p>
            <p v-else>{{ mode === 'login' ? '使用用户名或用户 ID 登录' : '注册后将自动分配连续用户 ID' }}</p>
          </div>

          <el-form class="form" @submit.prevent="submit">
            <template v-if="mode === 'login'">
              <label class="field-label">账号</label>
              <el-input
                v-model="loginForm.account"
                size="large"
                placeholder="用户名或用户 ID"
                :prefix-icon="User"
                autocomplete="username"
              />
              <label class="field-label">密码</label>
              <el-input
                v-model="loginForm.password"
                size="large"
                type="password"
                show-password
                placeholder="请输入密码"
                :prefix-icon="Lock"
                autocomplete="current-password"
                @keyup.enter="submit"
              />
            </template>

            <template v-else>
              <label class="field-label">用户名</label>
              <el-input
                v-model="registerForm.username"
                size="large"
                placeholder="3-32 位字母、数字或下划线"
                :prefix-icon="User"
              />
              <label class="field-label">昵称</label>
              <el-input
                v-model="registerForm.nickname"
                size="large"
                placeholder="展示给好友的名字（可选）"
                :prefix-icon="Star"
              />
              <label class="field-label">密码</label>
              <el-input
                v-model="registerForm.password"
                size="large"
                type="password"
                show-password
                placeholder="至少 6 位"
                :prefix-icon="Lock"
              />
              <label class="field-label">确认密码</label>
              <el-input
                v-model="registerForm.confirm"
                size="large"
                type="password"
                show-password
                placeholder="再次输入密码"
                :prefix-icon="Lock"
                @keyup.enter="submit"
              />
            </template>

            <el-button
              class="submit-btn"
              type="primary"
              size="large"
              :loading="loading"
              @click="submit"
            >
              {{ adding ? '添加并登录' : mode === 'login' ? '进入聊天' : '立即注册' }}
              <el-icon class="btn-arrow"><ArrowRight /></el-icon>
            </el-button>
          </el-form>

          <div class="hint-row">
            <span><el-icon><CircleCheck /></el-icon> 端到端账号体系</span>
            <span><el-icon><CircleCheck /></el-icon> 多端实时同步</span>
          </div>

          <div v-if="!adding" class="demo-tip">
            首次登录请使用超级管理员账号（UID 1000），登录后请立即修改密码。
          </div>

          <router-link v-if="!adding" class="download-entry" to="/download">
            <el-icon><Download /></el-icon>
            下载 Android APP
          </router-link>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowLeft,
  ArrowRight,
  ChatDotRound,
  CircleCheck,
  Connection,
  Download,
  Iphone,
  Lock,
  Star,
  User,
  UserFilled
} from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const mode = ref<'login' | 'register'>('login')
const loading = ref(false)
const adding = computed(() => route.query.add === '1')

const loginForm = reactive({ account: '', password: '' })
const registerForm = reactive({ username: '', nickname: '', password: '', confirm: '' })

const features = [
  { icon: ChatDotRound, title: '实时消息', desc: 'WebSocket 毫秒级送达' },
  { icon: Iphone, title: '全端覆盖', desc: 'Web / Android / 鸿蒙 / iOS' },
  { icon: UserFilled, title: '分组权限', desc: '测试 / 尝鲜 / 正式用户' },
  { icon: Connection, title: '稳定可靠', desc: 'Redis + MySQL 双引擎' }
]

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 18) return '下午好'
  return '晚上好'
})

function switchMode(next: 'login' | 'register') {
  mode.value = next
}

async function submit() {
  if (loading.value) return
  if (mode.value === 'login') {
    if (!loginForm.account || !loginForm.password) {
      ElMessage.warning('请输入账号和密码')
      return
    }
    loading.value = true
    try {
      await auth.login(loginForm.account.trim(), loginForm.password)
      const redirect = adding.value ? '/settings' : (route.query.redirect as string) || '/'
      router.replace(redirect)
    } finally {
      loading.value = false
    }
    return
  }

  if (!/^[a-zA-Z0-9_]{3,32}$/.test(registerForm.username)) {
    ElMessage.warning('用户名需为 3-32 位字母、数字或下划线')
    return
  }
  if (registerForm.password.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  if (registerForm.password !== registerForm.confirm) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    await auth.register(registerForm.username, registerForm.password, registerForm.nickname)
    ElMessage.success('注册成功，已自动登录')
    router.replace('/')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  position: relative;
  min-height: var(--app-height, 100vh);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
  overflow: hidden;
  background:
    radial-gradient(circle at 12% 18%, #e0e7ff 0%, transparent 38%),
    radial-gradient(circle at 88% 82%, #fce7f3 0%, transparent 40%),
    linear-gradient(135deg, #f8faff 0%, #eef2ff 100%);
}

.orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(10px);
  opacity: 0.55;
  animation: float 9s ease-in-out infinite;
}

.orb-a {
  width: 280px;
  height: 280px;
  left: -80px;
  top: -60px;
  background: linear-gradient(135deg, #a5b4fc, #818cf8);
}

.orb-b {
  width: 340px;
  height: 340px;
  right: -120px;
  bottom: -100px;
  background: linear-gradient(135deg, #f0abfc, #c084fc);
  animation-delay: -3s;
}

.orb-c {
  width: 180px;
  height: 180px;
  right: 18%;
  top: 8%;
  background: linear-gradient(135deg, #7dd3fc, #38bdf8);
  opacity: 0.35;
  animation-delay: -6s;
}

@keyframes float {
  0%,
  100% {
    transform: translate3d(0, 0, 0) scale(1);
  }
  50% {
    transform: translate3d(0, -24px, 0) scale(1.06);
  }
}

.login-shell {
  position: relative;
  z-index: 1;
  width: min(1120px, 100%);
  min-height: 660px;
  display: grid;
  grid-template-columns: 1.05fr 0.95fr;
  border-radius: 32px;
  overflow: hidden;
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(24px);
  box-shadow: 0 40px 100px rgba(79, 70, 229, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.8);
}

.brand-panel {
  position: relative;
  padding: 48px;
  color: #e2e8f0;
  background:
    radial-gradient(circle at 80% 10%, rgba(99, 102, 241, 0.55), transparent 45%),
    radial-gradient(circle at 10% 90%, rgba(139, 92, 246, 0.4), transparent 45%),
    linear-gradient(150deg, #0b1226 0%, #131f42 55%, #1e1b4b 100%);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.brand-top {
  display: flex;
  gap: 16px;
  align-items: center;
}

.brand-mark {
  width: 54px;
  height: 54px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  font-size: 26px;
  font-weight: 800;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 12px 30px rgba(99, 102, 241, 0.45);
}

.brand-top h1 {
  margin: 0;
  font-size: 24px;
  letter-spacing: 0.5px;
}

.brand-top h1 span {
  color: #a5b4fc;
  font-weight: 500;
}

.brand-top p {
  margin: 4px 0 0;
  font-size: 13px;
  color: #94a3b8;
}

.brand-copy h2 {
  margin: 0 0 14px;
  font-size: 44px;
  line-height: 1.22;
  letter-spacing: -1px;
  color: #fff;
}

.brand-copy p {
  margin: 0;
  color: #94a3b8;
  font-size: 14px;
  letter-spacing: 0.4px;
}

.feature-list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.feature-list li {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  padding: 14px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.08);
}

.feature-icon {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 18px;
  color: #c7d2fe;
  background: rgba(99, 102, 241, 0.22);
  flex-shrink: 0;
}

.feature-list strong {
  display: block;
  font-size: 14px;
  color: #f1f5f9;
}

.feature-list small {
  font-size: 12px;
  color: #94a3b8;
}

.brand-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #94a3b8;
}

.pulse {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 0 4px rgba(34, 197, 94, 0.18);
  animation: pulse 2s infinite;
}

@keyframes pulse {
  50% {
    box-shadow: 0 0 0 8px rgba(34, 197, 94, 0.06);
  }
}

.form-panel {
  padding: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.form-card {
  width: min(380px, 100%);
}

.add-back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 26px;
  padding: 8px 12px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #fff;
  color: #64748b;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}

.add-back:hover {
  color: var(--mm-primary);
  border-color: #c7d2fe;
}

.tabs {
  display: inline-flex;
  padding: 5px;
  border-radius: 14px;
  background: #eef2ff;
  margin-bottom: 30px;
}

.tabs button {
  border: none;
  background: transparent;
  padding: 9px 26px;
  border-radius: 10px;
  font-size: 14px;
  font-weight: 600;
  color: #64748b;
  cursor: pointer;
  transition: all 0.2s ease;
}

.tabs button.active {
  background: #fff;
  color: var(--mm-primary);
  box-shadow: 0 6px 18px rgba(99, 102, 241, 0.16);
}

.form-head h3 {
  margin: 0 0 6px;
  font-size: 28px;
  letter-spacing: -0.5px;
}

.form-head p {
  margin: 0 0 26px;
  font-size: 13px;
  color: var(--mm-muted);
}

.field-label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin: 16px 0 8px;
}

.field-label:first-child {
  margin-top: 0;
}

.submit-btn {
  width: 100%;
  height: 48px;
  margin-top: 26px;
  border: none;
  border-radius: 12px;
  font-size: 15px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 14px 30px rgba(99, 102, 241, 0.3);
}

.submit-btn:hover {
  transform: translateY(-1px);
}

.btn-arrow {
  margin-left: 6px;
}

.hint-row {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 22px;
  font-size: 11px;
  color: #94a3b8;
}

.hint-row span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.demo-tip {
  margin-top: 26px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #fff7ed;
  border: 1px dashed #fdba74;
  font-size: 12px;
  color: #9a3412;
}

.download-entry {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin-top: 14px;
  padding: 9px 14px;
  border-radius: 11px;
  color: var(--mm-primary);
  background: var(--mm-primary-soft);
  font-size: 12.5px;
  font-weight: 600;
  transition: background 0.16s ease;
}

.download-entry:hover {
  background: #e0e7ff;
}

@media (max-width: 900px) {
  .login-shell {
    grid-template-columns: 1fr;
    min-height: auto;
  }
  .brand-panel {
    display: none;
  }
  .form-panel {
    padding: 36px 26px;
  }
  .login-page {
    padding: 16px;
  }
}
</style>