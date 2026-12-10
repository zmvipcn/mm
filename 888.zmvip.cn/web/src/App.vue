<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { fetchHealth, fetchSiteConfig, type SiteConfig } from './api'

type State = 'checking' | 'online' | 'offline'

const state = ref<State>('checking')
const latency = ref<number | null>(null)
const checkedAt = ref('')
const config = ref<SiteConfig | null>(null)
const error = ref('')

const statusText = computed(() => {
  if (state.value === 'checking') return '检测中'
  if (state.value === 'online') return 'API 正常'
  return 'API 未连接'
})

const statusClass = computed(() => `status status--${state.value}`)

const stack = [
  {
    index: '01',
    name: 'Web 端',
    tech: 'Vue 3 + Vite + TypeScript',
    desc: '面向桌面与移动浏览器的响应式门户，后续承载用户中心、内容与业务后台。',
    tags: ['Vue 3', 'Vite 6', 'TS'],
  },
  {
    index: '02',
    name: '后端',
    tech: 'Go + REST + PostgreSQL',
    desc: '独立 API 服务，默认仅监听本机，由 Nginx 反向代理；数据库迁移随二进制启动执行。',
    tags: ['Go 1.25', 'REST', 'Nginx'],
  },
  {
    index: '03',
    name: '客户端 APP',
    tech: 'ArkUI-X + ArkTS',
    desc: '一套 ArkTS 代码面向 Android、HarmonyOS、iOS，共享页面、状态与业务逻辑。',
    tags: ['Android', 'HarmonyOS', 'iOS'],
  },
  {
    index: '04',
    name: '云端数据库',
    tech: 'PostgreSQL',
    desc: '生产数据唯一事实来源：账号、内容、消息、配置与迁移映射统一存储在云端。',
    tags: ['PostgreSQL', '云端', '主库'],
  },
  {
    index: '05',
    name: '端侧数据库',
    tech: 'DuckDB',
    desc: '手机端本地缓存与离线查询，弱网可用；通过同步协议与云端 PostgreSQL 对账。',
    tags: ['DuckDB', '离线', '本地'],
  },
]

async function checkApi() {
  state.value = 'checking'
  error.value = ''
  const started = performance.now()
  try {
    const [health, site] = await Promise.all([fetchHealth(), fetchSiteConfig()])
    latency.value = Math.round(performance.now() - started)
    checkedAt.value = new Date().toLocaleTimeString()
    if (health.data?.status === 'ok') {
      state.value = 'online'
      config.value = site.data
    } else {
      state.value = 'offline'
      error.value = '健康检查返回异常'
    }
  } catch (e) {
    state.value = 'offline'
    latency.value = null
    checkedAt.value = new Date().toLocaleTimeString()
    error.value = e instanceof Error ? e.message : '网络请求失败'
  }
}

onMounted(checkApi)
</script>

<template>
  <div class="page">
    <header class="topbar">
      <a class="brand" href="/" aria-label="888.zmvip.cn 首页">
        <span class="brand-mark">888</span>
        <span class="brand-text">
          <strong>zmvip</strong>
          <small>next generation</small>
        </span>
      </a>
      <nav class="nav">
        <a href="#stack">技术底座</a>
        <a href="#architecture">架构</a>
        <a href="#migration">迁移</a>
      </nav>
      <div :class="statusClass">
        <span class="dot"></span>
        {{ statusText }}
      </div>
    </header>

    <main>
      <section class="hero">
        <div class="hero-copy">
          <p class="eyebrow">888.ZMVIP.CN / NEW PROJECT</p>
          <h1>一次重写，<br /><span>三端同源。</span></h1>
          <p class="lede">
            为原网站 <strong>888.zmvip.cn</strong> 迁移准备的新一代项目底座。
            Web 使用 Vue 3 + Go，客户端使用 ArkUI-X + ArkTS，
            云端 PostgreSQL，手机端 DuckDB。
          </p>
          <div class="actions">
            <a class="button button--primary" href="#stack">查看技术底座</a>
            <button class="button button--ghost" type="button" @click="checkApi">
              重新检测 API
            </button>
          </div>
          <p class="note">
            当前为独立新项目，旧站仍在线；切换将单独走备份、验收与回滚流程。
          </p>
        </div>

        <aside class="console" aria-label="运行状态">
          <div class="console-head">
            <span>service status</span>
            <span class="console-time">{{ checkedAt || '--:--:--' }}</span>
          </div>
          <div class="console-row">
            <span>API</span>
            <strong>{{ statusText }}</strong>
          </div>
          <div class="console-row">
            <span>延迟</span>
            <strong>{{ latency === null ? '—' : `${latency} ms` }}</strong>
          </div>
          <div class="console-row">
            <span>版本</span>
            <strong>{{ config?.version || '0.1.0' }}</strong>
          </div>
          <div class="console-row">
            <span>云端库</span>
            <strong>PostgreSQL</strong>
          </div>
          <div class="console-row">
            <span>端侧库</span>
            <strong>DuckDB</strong>
          </div>
          <div class="console-bar">
            <span :style="{ width: state === 'online' ? '100%' : state === 'checking' ? '55%' : '18%' }"></span>
          </div>
          <p v-if="error" class="console-error">{{ error }}</p>
        </aside>
      </section>

      <section id="stack" class="section">
        <div class="section-head">
          <p class="eyebrow">TECH STACK</p>
          <h2>五个部分，一套交付</h2>
        </div>
        <div class="stack-grid">
          <article v-for="item in stack" :key="item.index" class="card">
            <span class="card-index">{{ item.index }}</span>
            <h3>{{ item.name }}</h3>
            <p class="card-tech">{{ item.tech }}</p>
            <p class="card-desc">{{ item.desc }}</p>
            <div class="tags">
              <span v-for="tag in item.tags" :key="tag">{{ tag }}</span>
            </div>
          </article>
        </div>
      </section>

      <section id="architecture" class="section section--split">
        <div>
          <p class="eyebrow">ARCHITECTURE</p>
          <h2>云端主库，端侧缓存</h2>
          <p class="section-copy">
            Web 与 APP 通过 HTTPS 访问 Go API；Go 只监听 <code>127.0.0.1</code>，
            由 Nginx 统一处理证书、静态资源与反向代理。
          </p>
          <p class="section-copy">
            手机端使用 DuckDB 保存本地会话、消息与同步游标，离线可读；
            恢复网络后按版本号与云端 PostgreSQL 增量同步。
          </p>
        </div>
        <div class="flow" aria-label="数据流">
          <div class="flow-node">
            <span>Web / APP</span>
            <small>Vue 3 · ArkUI-X</small>
          </div>
          <div class="flow-arrow">HTTPS</div>
          <div class="flow-node flow-node--accent">
            <span>Nginx</span>
            <small>443 · 静态 · 反代</small>
          </div>
          <div class="flow-arrow">127.0.0.1:18081</div>
          <div class="flow-node">
            <span>Go API</span>
            <small>REST · 迁移 · 鉴权</small>
          </div>
          <div class="flow-arrow">SQL</div>
          <div class="flow-node flow-node--db">
            <span>PostgreSQL</span>
            <small>云端主库</small>
          </div>
          <div class="flow-side">
            <span>APP 本地</span>
            <small>DuckDB · 离线缓存</small>
          </div>
        </div>
      </section>

      <section id="migration" class="section section--banner">
        <div>
          <p class="eyebrow">MIGRATION READY</p>
          <h2>旧站迁移，不急于切换</h2>
          <p class="section-copy">
            新项目部署在独立目录与独立后端端口，复用现有通配符证书。
            上线前完成旧站备份、数据映射、双端验收与 DNS 回滚预案。
          </p>
        </div>
        <div class="banner-stats">
          <div><strong>Vue 3</strong><span>Web</span></div>
          <div><strong>Go</strong><span>API</span></div>
          <div><strong>ArkUI-X</strong><span>Android / HarmonyOS / iOS</span></div>
          <div><strong>PostgreSQL</strong><span>Cloud</span></div>
          <div><strong>DuckDB</strong><span>Mobile</span></div>
        </div>
      </section>
    </main>

    <footer class="footer">
      <span>888.zmvip.cn · 新项目骨架 v0.1.0</span>
      <span>旧站仍在线，迁移前不会覆盖生产数据</span>
    </footer>
  </div>
</template>
