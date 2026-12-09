<template>
  <div class="page-shell">
    <NavRail active="me" />
    <div class="about-page">
    <header class="topbar">
      <button class="back-btn" @click="router.push('/me')">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <span class="topbar-title">关于</span>
      <span class="topbar-tail" />
    </header>

    <main class="about-scroll">
      <section class="brand-card">
        <div class="brand-logo">M</div>
        <h1>{{ site.site_name || 'MM' }}</h1>
        <p>{{ site.site_description || '跨平台即时通讯' }}</p>
        <span class="version-pill">版本 1.0.0 · build 1</span>
      </section>

      <section class="update-card">
        <div class="section-head">
          <div>
            <h3>软件更新</h3>
            <p>当前平台：{{ platformLabel }}</p>
          </div>
          <el-button :icon="Refresh" :loading="checking" round @click="checkUpdate">
            检查更新
          </el-button>
        </div>

        <div v-if="checked && !release" class="update-empty">
          <el-icon><CircleCheck /></el-icon>
          已是最新版本
        </div>

        <div v-if="release" class="release-box">
          <div class="release-top">
            <div>
              <b>发现新版本 {{ release.version }}</b>
              <span>构建号 {{ release.build }} · {{ formatSize(release.file_size) }}</span>
            </div>
            <el-tag v-if="release.force_update" type="danger" effect="dark" round>强制更新</el-tag>
            <el-tag v-else type="success" effect="light" round>可更新</el-tag>
          </div>
          <p class="changelog">{{ release.changelog || '本次更新优化了稳定性与使用体验。' }}</p>
          <a class="update-btn" :href="`/api/app/download/${release.id}`">
            <el-icon><Download /></el-icon>
            下载更新
          </a>
        </div>

        <p v-if="supportEmail" class="support-line">
          如需帮助可联系：<a :href="`mailto:${supportEmail}`">{{ supportEmail }}</a>
        </p>
      </section>

      <section class="help-card">
        <div class="section-head">
          <div>
            <h3>帮助与反馈</h3>
            <p>常见问题与意见反馈</p>
          </div>
        </div>

        <el-collapse v-model="faqOpen" class="faq">
          <el-collapse-item v-for="item in faqs" :key="item.q" :title="item.q" :name="item.q">
            <p>{{ item.a }}</p>
          </el-collapse-item>
        </el-collapse>

        <div class="feedback-block">
          <h4>提交反馈</h4>
          <template v-if="site.feedback_enabled">
            <el-select v-model="form.type" style="width: 100%">
              <el-option label="功能异常" value="bug" />
              <el-option label="功能建议" value="feature" />
              <el-option label="其他问题" value="other" />
            </el-select>
            <el-input
              v-model="form.content"
              type="textarea"
              :rows="4"
              maxlength="2000"
              show-word-limit
              placeholder="请描述遇到的问题或建议，我们会尽快处理"
            />
            <el-input v-model="form.contact" maxlength="128" placeholder="联系方式（选填）" />
            <el-button
              type="primary"
              class="feedback-btn"
              :loading="submitting"
              @click="submitFeedback"
            >
              <el-icon><Promotion /></el-icon>
              提交反馈
            </el-button>
          </template>
          <p v-else class="feedback-off">反馈功能暂未开放。</p>
        </div>
      </section>

      <p class="footer">MM · {{ site.site_name || 'zmvip.cn' }} · 让沟通更简单</p>
    </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowLeft,
  CircleCheck,
  Download,
  Promotion,
  Refresh
} from '@element-plus/icons-vue'
import { feedbackApi, siteApi } from '../api'
import type { AppRelease, SiteConfig } from '../api/types'
import { useAuthStore } from '../stores/auth'
import NavRail from '../components/NavRail.vue'

const router = useRouter()
const auth = useAuthStore()

const site = ref<SiteConfig>({
  site_name: 'MM',
  site_description: '跨平台即时通讯',
  announcement: '',
  support_email: '',
  register_enabled: true,
  maintenance_mode: false,
  feedback_enabled: true,
  app_download_note: ''
})
const release = ref<AppRelease | null>(null)
const checking = ref(false)
const checked = ref(false)
const submitting = ref(false)
const faqOpen = ref(['如何添加好友？'])
const form = reactive({ type: 'bug', content: '', contact: '' })

const platform = computed(() => {
  const ua = navigator.userAgent
  if (/iPhone|iPad|iPod/i.test(ua)) return 'ios'
  if (/HarmonyOS/i.test(ua)) return 'harmony'
  return 'android'
})
const platformLabel = computed(() => {
  if (platform.value === 'ios') return 'iOS'
  if (platform.value === 'harmony') return 'HarmonyOS'
  return 'Android'
})
const supportEmail = computed(() => site.value.support_email)

const faqs = [
  {
    q: '如何添加好友？',
    a: '进入「通讯录」，点击右上角 + 输入对方的用户名或 UID，发送好友申请，对方同意后即可开始聊天。'
  },
  {
    q: '如何切换账号？',
    a: '打开「我的 - 设置 - 切换账号」，可添加多个账号并在本机快速切换，无需反复输入密码。'
  },
  {
    q: '消息会多端同步吗？',
    a: '会。Web、Android、HarmonyOS 与 iOS 使用同一账号登录后，消息与会话会实时同步。'
  },
  {
    q: '忘记密码怎么办？',
    a: '请联系管理员重置密码，重置后使用新密码登录，并尽快在设置中修改为个人密码。'
  }
]

function formatSize(size: number) {
  if (!size) return '未知大小'
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(0)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

async function checkUpdate() {
  if (checking.value) return
  checking.value = true
  try {
    const res = await siteApi.latestApp({
      platform: platform.value,
      group: auth.user?.user_group || 'formal',
      version: '1.0.0',
      build: 1
    })
    checked.value = true
    release.value = res.update_available ? res.release : null
    if (!release.value) ElMessage.success('当前已是最新版本')
  } finally {
    checking.value = false
  }
}

async function submitFeedback() {
  if (form.content.trim().length < 2) {
    ElMessage.warning('请填写至少 2 个字的反馈内容')
    return
  }
  submitting.value = true
  try {
    await feedbackApi.submit({
      type: form.type,
      content: form.content.trim(),
      contact: form.contact.trim()
    })
    ElMessage.success('反馈已提交，感谢你的建议')
    form.content = ''
    form.contact = ''
    form.type = 'bug'
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try {
    site.value = await siteApi.config()
  } catch {
    // keep defaults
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

.about-page {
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

.about-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 18px 18px calc(28px + env(safe-area-inset-bottom, 0px));
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 15px;
}

.brand-card,
.update-card,
.help-card,
.footer {
  width: 100%;
  max-width: 680px;
}

.brand-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 30px 20px 26px;
  border-radius: 26px;
  color: #fff;
  background:
    radial-gradient(circle at 80% 0%, rgba(255, 255, 255, 0.25), transparent 38%),
    linear-gradient(135deg, #6366f1, #8b5cf6 60%, #d946ef);
  box-shadow: 0 20px 44px rgba(99, 102, 241, 0.28);
}

.brand-logo {
  width: 76px;
  height: 76px;
  border-radius: 23px;
  display: grid;
  place-items: center;
  font-size: 36px;
  font-weight: 800;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(255, 255, 255, 0.3);
}

.brand-card h1 {
  margin: 14px 0 5px;
  font-size: 23px;
  letter-spacing: -0.4px;
}

.brand-card p {
  margin: 0;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.82);
}

.version-pill {
  margin-top: 12px;
  padding: 4px 12px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.16);
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.92);
}

.update-card,
.help-card {
  background: #fff;
  border-radius: 22px;
  padding: 18px;
  box-shadow: 0 14px 36px rgba(15, 23, 42, 0.06);
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.section-head h3 {
  margin: 0;
  font-size: 15.5px;
}

.section-head p {
  margin: 4px 0 0;
  font-size: 11.5px;
  color: #94a3b8;
}

.update-empty {
  margin-top: 15px;
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 12px 14px;
  border-radius: 13px;
  background: #ecfdf5;
  color: #059669;
  font-size: 12.5px;
  font-weight: 600;
}

.release-box {
  margin-top: 15px;
  padding: 14px;
  border: 1px solid #e0e7ff;
  border-radius: 16px;
  background: #f8faff;
}

.release-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.release-top div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.release-top b {
  font-size: 14px;
  color: #1e293b;
}

.release-top span {
  font-size: 11px;
  color: #94a3b8;
}

.changelog {
  margin: 10px 0 12px;
  font-size: 12.5px;
  line-height: 1.65;
  color: #475569;
  white-space: pre-wrap;
}

.update-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-size: 13px;
  font-weight: 650;
}

.support-line {
  margin: 14px 0 0;
  font-size: 11.5px;
  color: #94a3b8;
}

.support-line a {
  color: var(--mm-primary);
}

.faq {
  margin-top: 14px;
  --el-collapse-header-bg-color: transparent;
  --el-collapse-content-bg-color: transparent;
  border: none;
}

.faq :deep(.el-collapse-item__header) {
  font-size: 13px;
  font-weight: 600;
  border-bottom: 1px solid #f1f5f9;
}

.faq :deep(.el-collapse-item__content) {
  font-size: 12.5px;
  line-height: 1.7;
  color: #64748b;
  padding-bottom: 14px;
}

.feedback-block {
  margin-top: 8px;
  padding-top: 16px;
  border-top: 1px solid #f1f5f9;
}

.feedback-block h4 {
  margin: 0 0 10px;
  font-size: 13.5px;
}

.feedback-block .el-select,
.feedback-block .el-textarea,
.feedback-block .el-input {
  margin-bottom: 10px;
}

.feedback-btn {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
}

.feedback-off {
  padding: 14px;
  border-radius: 12px;
  background: #f8fafc;
  color: #94a3b8;
  font-size: 12px;
  text-align: center;
}

.footer {
  margin: 2px 0 0;
  text-align: center;
  font-size: 10.5px;
  color: #a8b3c7;
}

@media (max-width: 768px) {
  .topbar {
    height: 54px;
    padding: 0 14px;
  }
  .about-scroll {
    padding: 13px 13px calc(18px + env(safe-area-inset-bottom, 0px));
    gap: 13px;
  }
  .brand-card {
    border-radius: 22px;
    padding: 26px 18px 22px;
  }
  .update-card,
  .help-card {
    border-radius: 19px;
    padding: 15px;
  }
}
</style>
