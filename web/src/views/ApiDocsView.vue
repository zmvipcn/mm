<template>
  <div class="docs-page">
    <header class="docs-head">
      <div class="brand">
        <div class="brand-mark">M</div>
        <div>
          <h1>MM 开放接口</h1>
          <p>部署与接入说明 · 无需登录即可查看</p>
        </div>
      </div>
      <el-button round @click="goBack">
        <el-icon><ArrowLeft /></el-icon>
        {{ auth.isLogged ? '返回' : '登录' }}
      </el-button>
    </header>

    <main class="docs-main">
      <section class="hero">
        <span class="hero-tag">Open API v1</span>
        <h2>把 MM 的账号、联系方式、聊天、M豆与反馈能力接入你的网站</h2>
        <p>所有接口使用 HTTPS，且只允许从 API 密钥配置的安全域名调用；API 密钥只保存在第三方服务端，用户登录后返回的令牌用于代表用户操作。</p>
        <div class="url-box">
          <code>{{ pageUrl }}</code>
          <el-button type="primary" plain :icon="CopyDocument" @click="copyUrl">复制地址</el-button>
        </div>
      </section>

      <section class="doc-card">
        <h3>1. 基础信息</h3>
        <div class="kv"><span>接口地址</span><code>https://mm.zmvip.cn/api/open</code></div>
        <div class="kv"><span>API 密钥</span><code>X-Api-Key: mm_xxxxxxxx</code></div>
        <div class="kv"><span>用户令牌</span><code>Authorization: Bearer &lt;登录返回的 token&gt;</code></div>
        <p class="tip">「查询用户资料」「提交反馈」只需 API 密钥；聊天、钱包、联系方式接口需同时携带 API 密钥和用户令牌。</p>
      </section>

      <section class="doc-card">
        <h3>2. 获取用户令牌</h3>
        <pre class="code">curl -X POST https://mm.zmvip.cn/api/open/login \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Content-Type: application/json" \
  -d '{"account":"1001","password":"******"}'</pre>
        <p class="tip">返回 <code>token</code>、<code>expires_at</code> 与 <code>user</code>。token 建议由第三方后端保存，不要下发到不可信客户端。</p>
      </section>

      <section class="doc-card">
        <h3>3. 权限范围</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>scope</th><th>说明</th></tr></thead>
            <tbody>
              <tr><td><code>user:read</code></td><td>查询用户资料、手机号、邮箱、实名与签名，读取和更新本人联系方式</td></tr>
              <tr><td><code>login</code></td><td>校验账号密码并签发用户令牌</td></tr>
              <tr><td><code>chat</code></td><td>好友、会话与消息读写</td></tr>
              <tr><td><code>wallet</code></td><td>M豆余额、账单与转账</td></tr>
              <tr><td><code>feedback</code></td><td>第三方网站提交用户反馈</td></tr>
              <tr><td><code>notice</code></td><td>拉取本站推送给该网站的系统通知（需在网站授权中开启）</td></tr>
              <tr><td><code>app</code></td><td>获取本站推送给该网站的客户端（需在网站授权中开启）</td></tr>
            </tbody>
          </table>
        </div>
      </section>

      <section class="doc-card">
        <h3>4. 接口清单</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>方法</th><th>路径</th><th>权限</th><th>说明</th></tr></thead>
            <tbody>
              <tr v-for="item in endpoints" :key="item.method + item.path">
                <td><span class="method" :class="item.method.toLowerCase()">{{ item.method }}</span></td>
                <td><code>{{ item.path }}</code></td>
                <td><code>{{ item.scope }}</code></td>
                <td>{{ item.desc }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <section class="doc-card">
        <h3>5. 调用示例</h3>
        <pre class="code"># 查询用户资料（含手机号、邮箱，仅需 API 密钥）
curl https://mm.zmvip.cn/api/open/users/1001 \
  -H "X-Api-Key: mm_xxxxxxxx"

# 读取 / 更新本人手机号与邮箱（API 密钥 + 用户令牌）
curl https://mm.zmvip.cn/api/open/me/contacts \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Authorization: Bearer &lt;token&gt;"

curl -X PUT https://mm.zmvip.cn/api/open/me/contacts \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Authorization: Bearer &lt;token&gt;" \
  -H "Content-Type: application/json" \
  -d '{"phone":"13800138000","email":"user@example.com"}'

# 聊天 / 钱包（API 密钥 + 用户令牌）
curl https://mm.zmvip.cn/api/open/conversations \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Authorization: Bearer &lt;token&gt;"

# 第三方网站提交反馈（仅需 API 密钥）
curl -X POST https://mm.zmvip.cn/api/open/feedback \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Origin: https://partner.example.com" \
  -H "Content-Type: application/json" \
  -d '{"type":"bug","content":"页面打不开","contact":"user@example.com","source_name":"合作站点"}'

# 拉取本站推送给第三方网站的系统通知
curl "https://mm.zmvip.cn/api/open/notices?since_id=0&limit=50" \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Origin: https://partner.example.com"

# 获取推送给第三方网站的客户端
curl "https://mm.zmvip.cn/api/open/app/latest?platform=android" \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Origin: https://partner.example.com"</pre>
      </section>

      <section class="doc-card">
        <h3>6. 安全建议</h3>
        <ul class="list">
          <li>API 密钥只放在第三方服务端，禁止写进前端 JS、APP 包或公开仓库。</li>
          <li>按最小权限选择 scope，只读用户资料就不要勾选聊天、钱包、反馈、通知与 APP 推送。</li>
          <li>所有接口调用必须携带 Origin 或 Referer，且主机名命中密钥配置的安全域名或其子域名；未携带或未命中一律拒绝，服务端调用也需显式设置 Origin。</li>
          <li>怀疑泄露时立即在管理后台轮换密钥，旧密钥会立即失效。</li>
          <li>所有请求必须走 HTTPS，建议第三方服务端按用户维度做登录态与频率限制。</li>
          <li>手机号、邮箱属于敏感信息，请仅在获得用户授权后查询和存储。</li>
        </ul>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, CopyDocument } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const pageUrl = computed(() => `${window.location.origin}/api-docs`)

const endpoints = [
  { method: 'POST', path: '/open/login', scope: 'login', desc: '账号密码登录，返回用户 token' },
  { method: 'GET', path: '/open/users/:uid', scope: 'user:read', desc: '用户资料，含手机号、邮箱、实名与签名' },
  { method: 'GET', path: '/open/me', scope: 'user:read', desc: '当前登录用户信息，含手机号与邮箱' },
  { method: 'GET', path: '/open/me/contacts', scope: 'user:read', desc: '读取当前用户手机号与邮箱' },
  { method: 'PUT', path: '/open/me/contacts', scope: 'user:read', desc: '更新当前用户手机号与邮箱' },
  { method: 'GET', path: '/open/friends', scope: 'chat', desc: '好友列表' },
  { method: 'GET', path: '/open/conversations', scope: 'chat', desc: '会话列表' },
  { method: 'GET', path: '/open/conversations/:id/messages', scope: 'chat', desc: '消息列表' },
  { method: 'POST', path: '/open/conversations/:id/messages', scope: 'chat', desc: '发送消息' },
  { method: 'GET', path: '/open/wallet', scope: 'wallet', desc: '钱包余额与状态' },
  { method: 'GET', path: '/open/wallet/transactions', scope: 'wallet', desc: '钱包账单' },
  { method: 'POST', path: '/open/wallet/transfer', scope: 'wallet', desc: 'M豆转账' },
  { method: 'POST', path: '/open/feedback', scope: 'feedback', desc: '第三方网站提交用户反馈（仅需 API 密钥）' },
  { method: 'GET', path: '/open/notices', scope: 'notice', desc: '拉取推送给本站的系统通知' },
  { method: 'GET', path: '/open/app/latest', scope: 'app', desc: '获取推送给本站的客户端版本' }
]

function goBack() {
  if (auth.isLogged) {
    router.back()
  } else {
    router.push('/login')
  }
}

async function copyUrl() {
  try {
    await navigator.clipboard.writeText(pageUrl.value)
    ElMessage.success('文档地址已复制')
  } catch {
    ElMessage.info(pageUrl.value)
  }
}
</script>

<style scoped>
.docs-page {
  min-height: var(--app-height, 100vh);
  background: linear-gradient(180deg, #eef2ff 0%, #f8fafc 34%, #f8fafc 100%);
  padding: 26px 18px 48px;
  color: #0f172a;
}

.docs-head {
  max-width: 1080px;
  margin: 0 auto 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand-mark {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-size: 22px;
  font-weight: 800;
  display: grid;
  place-items: center;
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.28);
}

.brand h1 {
  margin: 0;
  font-size: 20px;
}

.brand p {
  margin: 3px 0 0;
  font-size: 12px;
  color: #64748b;
}

.docs-main {
  max-width: 1080px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.hero,
.doc-card {
  background: #fff;
  border-radius: 20px;
  padding: 22px;
  box-shadow: 0 12px 34px rgba(15, 23, 42, 0.06);
}

.hero {
  background: linear-gradient(135deg, #4f46e5, #7c3aed 60%, #6366f1);
  color: #fff;
}

.hero-tag {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.18);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.hero h2 {
  margin: 12px 0 8px;
  font-size: 24px;
  line-height: 1.4;
}

.hero p {
  margin: 0;
  font-size: 13px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.82);
}

.url-box {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.url-box code {
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  padding: 8px 12px;
  border-radius: 10px;
  font-size: 12px;
  word-break: break-all;
}

.doc-card h3 {
  margin: 0 0 12px;
  font-size: 16px;
}

.kv {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 7px 0;
  border-bottom: 1px dashed #eef2f7;
  font-size: 13px;
}

.kv:last-of-type {
  border-bottom: none;
}

.kv span {
  width: 90px;
  color: #94a3b8;
  flex: none;
}

.kv code,
td code {
  color: #4f46e5;
  background: #eef2ff;
  padding: 3px 7px;
  border-radius: 7px;
  font-size: 12px;
  word-break: break-all;
}

.tip {
  margin: 10px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: #64748b;
}

.tip code {
  color: #4f46e5;
}

.code {
  margin: 0;
  padding: 16px;
  border-radius: 14px;
  background: #0f172a;
  color: #e2e8f0;
  font-size: 12px;
  line-height: 1.7;
  overflow-x: auto;
  white-space: pre-wrap;
  word-break: break-all;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12.5px;
}

th,
td {
  padding: 10px 12px;
  text-align: left;
  border-bottom: 1px solid #f1f5f9;
  vertical-align: top;
}

th {
  color: #94a3b8;
  font-size: 11px;
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.method {
  display: inline-block;
  min-width: 46px;
  padding: 2px 7px;
  border-radius: 7px;
  font-size: 10.5px;
  font-weight: 800;
  text-align: center;
}

.method.get {
  color: #047857;
  background: #ecfdf5;
}

.method.post {
  color: #1d4ed8;
  background: #eff6ff;
}

.method.put {
  color: #b45309;
  background: #fffbeb;
}

.list {
  margin: 0;
  padding-left: 18px;
  font-size: 12.5px;
  line-height: 2;
  color: #475569;
}

@media (max-width: 640px) {
  .docs-page {
    padding: 16px 12px 36px;
  }
  .hero h2 {
    font-size: 20px;
  }
  .hero,
  .doc-card {
    padding: 16px;
  }
  .kv {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }
}
</style>
