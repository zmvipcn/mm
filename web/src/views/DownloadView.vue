<template>
  <div class="download-page">
    <header class="dl-head">
      <div class="brand">
        <div class="brand-mark">M</div>
        <div>
          <h1>下载 MM</h1>
          <p>Android · HarmonyOS · iOS</p>
        </div>
      </div>
      <el-button round @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        {{ auth.isLogged ? '返回我的' : '登录' }}
      </el-button>
    </header>

    <main class="dl-main">
      <section class="hero">
        <span class="hero-tag">跨平台即时通讯</span>
        <h2>把 MM 装进口袋</h2>
        <p>消息多端同步，图片随手发送，随时随地保持联系。</p>
      </section>

      <section class="cards">
        <article class="dl-card ready">
          <div class="platform-icon android">
            <el-icon><Cellphone /></el-icon>
          </div>
          <div class="card-head">
            <h3>Android</h3>
            <span class="status-pill">可下载</span>
          </div>
          <p class="require">Android 7.0 及以上</p>
          <p class="desc">支持登录注册、单聊群聊、图片发送、好友管理与实时消息。</p>
          <a class="dl-btn" :href="androidLink">
            <el-icon><Download /></el-icon>
            下载 APK
          </a>
          <span class="file-meta">
            v{{ androidRelease?.version || '1.0.0' }} · 测试签名包 · {{ androidSize }}
          </span>
        </article>

        <article class="dl-card">
          <div class="platform-icon harmony">
            <el-icon><Platform /></el-icon>
          </div>
          <div class="card-head">
            <h3>HarmonyOS</h3>
            <span class="status-pill soon">即将上线</span>
          </div>
          <p class="require">HarmonyOS NEXT / API 12</p>
          <p class="desc">ArkTS 原生客户端已完成源码与界面，等待 DevEco Studio 签名构建。</p>
          <button class="dl-btn disabled" disabled>
            <el-icon><Clock /></el-icon>
            构建中
          </button>
          <span class="file-meta">HAP 安装包稍后提供</span>
        </article>

        <article class="dl-card">
          <div class="platform-icon ios">
            <el-icon><Iphone /></el-icon>
          </div>
          <div class="card-head">
            <h3>iOS</h3>
            <span class="status-pill soon">即将上线</span>
          </div>
          <p class="require">iOS 16.0 及以上</p>
          <p class="desc">SwiftUI 原生客户端已完成源码，等待 macOS + Xcode 签名归档。</p>
          <button class="dl-btn disabled" disabled>
            <el-icon><Clock /></el-icon>
            构建中
          </button>
          <span class="file-meta">TestFlight / IPA 稍后提供</span>
        </article>
      </section>

      <section class="tips">
        <h3>安装说明</h3>
        <ul>
          <li>
            <el-icon><CircleCheck /></el-icon>
            Android 下载后如提示风险，请在系统设置中允许安装未知来源应用。
          </li>
          <li>
            <el-icon><CircleCheck /></el-icon>
            当前 APK 为测试签名包，正式发布前会替换为正式签名版本。
          </li>
          <li>
            <el-icon><CircleCheck /></el-icon>
            HarmonyOS 与 iOS 需分别通过 DevEco Studio、Xcode 构建签名后安装。
          </li>
        </ul>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowLeft,
  Cellphone,
  CircleCheck,
  Clock,
  Download,
  Iphone,
  Platform
} from '@element-plus/icons-vue'
import { siteApi } from '../api'
import type { AppRelease } from '../api/types'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const androidRelease = ref<AppRelease | null>(null)

const androidLink = computed(() =>
  androidRelease.value
    ? `/api/app/download/${androidRelease.value.id}`
    : '/downloads/mm-android-latest.apk'
)
const androidSize = computed(() => {
  const size = androidRelease.value?.file_size
  if (!size) return '约 17 MB'
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(0)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
})

function goBack() {
  router.push(auth.isLogged ? '/me' : '/login')
}

onMounted(async () => {
  try {
    const res = await siteApi.latestApp({
      platform: 'android',
      group: auth.user?.user_group || 'formal'
    })
    androidRelease.value = res.release
  } catch {
    // fallback to static package
  }
})
</script>

<style scoped>
.download-page {
  min-height: var(--app-height, 100vh);
  background:
    radial-gradient(circle at 8% 0%, #eef2ff 0%, transparent 36%),
    radial-gradient(circle at 100% 90%, #fdf4ff 0%, transparent 42%),
    #f4f6fb;
}

.dl-head {
  height: 84px;
  padding: 0 34px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(255, 255, 255, 0.82);
  border-bottom: 1px solid var(--mm-line);
  backdrop-filter: blur(16px);
  position: sticky;
  top: 0;
  z-index: 10;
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

.dl-main {
  max-width: 1120px;
  margin: 0 auto;
  padding: 44px 28px 70px;
}

.hero {
  text-align: center;
  margin-bottom: 32px;
}

.hero-tag {
  display: inline-block;
  padding: 5px 12px;
  border-radius: 999px;
  color: var(--mm-primary);
  background: var(--mm-primary-soft);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.hero h2 {
  margin: 14px 0 8px;
  font-size: 32px;
  letter-spacing: -0.8px;
}

.hero p {
  margin: 0;
  color: var(--mm-muted);
  font-size: 14px;
}

.cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 18px;
}

.dl-card {
  background: #fff;
  border-radius: 22px;
  padding: 24px;
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 18px 50px rgba(15, 23, 42, 0.07);
  display: flex;
  flex-direction: column;
  min-height: 340px;
}

.dl-card.ready {
  border-color: #dbe1ff;
  box-shadow: 0 22px 60px rgba(99, 102, 241, 0.16);
}

.platform-icon {
  width: 58px;
  height: 58px;
  border-radius: 18px;
  display: grid;
  place-items: center;
  font-size: 28px;
  margin-bottom: 16px;
}

.platform-icon.android {
  color: #16a34a;
  background: #ecfdf5;
}

.platform-icon.harmony {
  color: #2563eb;
  background: #eff6ff;
}

.platform-icon.ios {
  color: #475569;
  background: #f1f5f9;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.card-head h3 {
  margin: 0;
  font-size: 21px;
}

.status-pill {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  color: #15803d;
  background: #dcfce7;
}

.status-pill.soon {
  color: #9a3412;
  background: #ffedd5;
}

.require {
  margin: 8px 0 0;
  font-size: 12px;
  color: #94a3b8;
}

.desc {
  margin: 12px 0 20px;
  font-size: 13px;
  line-height: 1.7;
  color: #64748b;
  flex: 1;
}

.dl-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 44px;
  border: none;
  border-radius: 13px;
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 12px 26px rgba(99, 102, 241, 0.28);
  cursor: pointer;
  transition: transform 0.16s ease;
}

.dl-btn:hover {
  transform: translateY(-1px);
}

.dl-btn.disabled {
  color: #94a3b8;
  background: #f1f5f9;
  box-shadow: none;
  cursor: not-allowed;
}

.dl-btn.disabled:hover {
  transform: none;
}

.file-meta {
  margin-top: 10px;
  text-align: center;
  font-size: 11px;
  color: #a8b3c7;
}

.tips {
  margin-top: 24px;
  padding: 22px 26px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(255, 255, 255, 0.9);
  border-radius: 18px;
}

.tips h3 {
  margin: 0 0 10px;
  font-size: 14px;
}

.tips ul {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.tips li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: #64748b;
  font-size: 12.5px;
  line-height: 1.6;
}

.tips li .el-icon {
  color: #10b981;
  margin-top: 2px;
  flex-shrink: 0;
}

@media (max-width: 900px) {
  .cards {
    grid-template-columns: 1fr;
  }
  .dl-card {
    min-height: auto;
  }
}

@media (max-width: 768px) {
  .dl-head {
    height: 72px;
    padding: 0 16px;
  }
  .brand-mark {
    width: 40px;
    height: 40px;
    border-radius: 12px;
    font-size: 18px;
  }
  .brand h1 {
    font-size: 16px;
  }
  .brand p {
    font-size: 10.5px;
  }
  .dl-main {
    padding: 26px 14px 50px;
  }
  .hero h2 {
    font-size: 25px;
  }
  .hero p {
    padding: 0 10px;
    font-size: 12.5px;
  }
  .dl-card {
    padding: 20px;
    border-radius: 18px;
  }
  .tips {
    padding: 18px;
  }
}
</style>
