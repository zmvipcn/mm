<template>
  <section class="api-page">
    <div class="api-card">
      <div class="api-head">
        <div class="api-title">
          <h3>API 密钥</h3>
          <p>为其它网站或 APP 授权本项目的用户信息、登录、聊天与交易能力。</p>
        </div>
        <div class="api-actions">
          <el-input
            v-model="q"
            placeholder="搜索名称 / 备注 / 前缀"
            :prefix-icon="Search"
            clearable
            style="width: 220px"
            @keyup.enter="load(1)"
          />
          <el-button :icon="Refresh" @click="load(1)">刷新</el-button>
          <el-button v-if="can('api_keys.create')" type="primary" :icon="Plus" @click="openCreate">新建密钥</el-button>
        </div>
      </div>

      <el-table :data="keys" v-loading="loading" row-key="id">
        <el-table-column label="名称" min-width="160">
          <template #default="{ row }">
            <div class="name-cell">
              <b>{{ row.name }}</b>
              <span v-if="row.remark" class="ellipsis">{{ row.remark }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="密钥前缀" width="150">
          <template #default="{ row }">
            <code class="key-prefix">{{ row.key_prefix }}…</code>
          </template>
        </el-table-column>
        <el-table-column label="权限" min-width="220">
          <template #default="{ row }">
            <div class="scope-list">
              <el-tag v-for="scope in splitScopes(row.scopes)" :key="scope" size="small" effect="plain" round>
                {{ scopeLabel(scope) }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="安全域名" min-width="200">
          <template #default="{ row }">
            <div v-if="splitDomains(row.domains).length" class="scope-list">
              <el-tag v-for="domain in splitDomains(row.domains)" :key="domain" size="small" effect="plain" round>
                {{ domain }}
              </el-tag>
            </div>
            <span v-else class="time-text">未配置，禁止调用</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" round>
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近使用" width="160">
          <template #default="{ row }">
            <span class="time-text">{{ row.last_used_at ? formatFullTime(row.last_used_at) : '从未使用' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.created_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-if="can('api_keys.edit')" size="small" text type="primary" :icon="Edit" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button v-if="can('api_keys.rotate')" size="small" text type="warning" :icon="RefreshRight" @click="rotateKey(row)">
                轮换
              </el-button>
              <el-button v-if="can('api_keys.delete')" size="small" text type="danger" :icon="Delete" @click="removeKey(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="还没有 API 密钥，点击右上角新建" />
        </template>
      </el-table>

      <div class="api-pager">
        <span>共 {{ total }} 个密钥</span>
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          @current-change="load()"
        />
      </div>
    </div>

    <div class="api-card docs-card">
      <div class="api-head">
        <div class="api-title">
          <h3>部署与接入说明</h3>
          <p>把 MM 的账号、联系方式、聊天、M豆与反馈能力接入其它网站或 APP。</p>
        </div>
      </div>

      <el-alert type="warning" :closable="false" show-icon>
        <template #title>密钥只在创建 / 轮换时完整显示一次，请立即保存到服务端环境变量，切勿暴露在前端代码或仓库中。</template>
      </el-alert>

      <div class="docs-link">
        <span>公开文档</span>
        <a :href="docsUrl" target="_blank" rel="noopener">{{ docsUrl }}</a>
        <el-button size="small" :icon="CopyDocument" @click="copyDocsUrl">复制地址</el-button>
      </div>

      <div class="docs-block">
        <h4>1. 基础信息</h4>
        <div class="kv">
          <span>接口地址</span>
          <code>https://mm.zmvip.cn/api/open</code>
        </div>
        <div class="kv">
          <span>鉴权请求头</span>
          <code>X-Api-Key: mm_xxxxxxxx</code>
        </div>
        <div class="kv">
          <span>用户令牌</span>
          <code>Authorization: Bearer &lt;登录返回的 token&gt;</code>
        </div>
        <p class="docs-tip">
          所有接口请求必须来自密钥配置的安全域名（Origin/Referer 主机名）。「查询用户资料」「提交反馈」只需 API 密钥；聊天、钱包、联系方式接口必须同时携带 API 密钥和用户令牌。系统通知与 APP 推送还需在「网站授权」中开启对应授权。
        </p>
      </div>

      <div class="docs-block">
        <h4>2. 用户登录并获取令牌</h4>
        <pre class="code">curl -X POST https://mm.zmvip.cn/api/open/login \\
  -H "X-Api-Key: mm_xxxxxxxx" \\
  -H "Content-Type: application/json" \\
  -d '{"account":"1001","password":"******"}'</pre>
        <p class="docs-tip">返回 <code>token</code>、<code>expires_at</code> 与 <code>user</code>。token 建议由第三方后端保存，不要下发到不可信客户端。</p>
      </div>

      <div class="docs-block">
        <h4>3. 可用接口</h4>
        <el-table :data="endpoints" size="small" border>
          <el-table-column prop="method" label="方法" width="80" />
          <el-table-column prop="path" label="路径" min-width="240" />
          <el-table-column prop="scope" label="所需密钥权限" width="130" />
          <el-table-column prop="desc" label="说明" min-width="200" />
        </el-table>
      </div>

      <div class="docs-block">
        <h4>4. 调用示例</h4>
        <pre class="code"># 查询用户资料（仅需 API 密钥）
curl https://mm.zmvip.cn/api/open/users/1001 \\
  -H "X-Api-Key: mm_xxxxxxxx"

# 读取会话列表（API 密钥 + 用户令牌）
curl https://mm.zmvip.cn/api/open/conversations \\
  -H "X-Api-Key: mm_xxxxxxxx" \\
  -H "Authorization: Bearer &lt;token&gt;"

# 发送消息
curl -X POST https://mm.zmvip.cn/api/open/conversations/12/messages \\
  -H "X-Api-Key: mm_xxxxxxxx" \\
  -H "Authorization: Bearer &lt;token&gt;" \\
  -H "Content-Type: application/json" \\
  -d '{"type":"text","content":"你好，来自第三方应用"}'

# 查询钱包 / 转账
curl https://mm.zmvip.cn/api/open/wallet \\
  -H "X-Api-Key: mm_xxxxxxxx" \\
  -H "Authorization: Bearer &lt;token&gt;"

# 读取 / 更新手机号与邮箱
curl https://mm.zmvip.cn/api/open/me/contacts \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Authorization: Bearer &lt;token&gt;"

curl -X PUT https://mm.zmvip.cn/api/open/me/contacts \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Authorization: Bearer &lt;token&gt;" \
  -H "Content-Type: application/json" \
  -d '{"phone":"13800138000","email":"user@example.com"}'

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

# 获取推送给第三方网站的客户端版本
curl "https://mm.zmvip.cn/api/open/app/latest?platform=android" \
  -H "X-Api-Key: mm_xxxxxxxx" \
  -H "Origin: https://partner.example.com"</pre>
      </div>

      <div class="docs-block">
        <h4>5. 安全建议</h4>
        <ul class="docs-list">
          <li>API 密钥只放在第三方服务端，禁止写进前端 JS、APP 包或公开仓库。</li>
          <li>按最小权限选择 scope；只读用户信息就不要勾选聊天和钱包。</li>
          <li>怀疑泄露时立即「轮换」密钥，旧密钥会立即失效。</li>
          <li>所有 API 调用必须携带 Origin 或 Referer，且主机名命中密钥配置的安全域名或其子域名；未携带或未命中一律拒绝，服务端调用也需显式设置 Origin。</li>
          <li>所有请求必须走 HTTPS；建议第三方服务端按用户维度做登录态与频率限制。</li>
          <li>新建、编辑、轮换、删除密钥均需管理员 6 位交易密码。</li>
        </ul>
      </div>
    </div>

    <el-dialog v-model="formVisible" :title="editId ? '编辑 API 密钥' : '新建 API 密钥'" width="480px">
      <label class="label">名称</label>
      <el-input v-model="form.name" maxlength="32" placeholder="例如：官网登录 / 客服系统" />
      <label class="label">权限</label>
      <el-checkbox-group v-model="form.scopes" class="scope-checks">
        <el-checkbox v-for="option in scopeOptions" :key="option.value" :value="option.value">
          {{ option.label }}
          <span class="scope-desc">{{ option.desc }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <label class="label">安全域名</label>
      <el-input
        v-model="form.domains"
        maxlength="1000"
        placeholder="必填，多个域名用逗号分隔，如 m.zmvip.cn, api.abc.com"
      />
      <p class="field-tip">必填：只有来自这些域名的请求才能调用，授权主域名后其子域名自动放行。</p>
      <label class="label">备注</label>
      <el-input v-model="form.remark" maxlength="120" placeholder="用途说明（选填）" />
      <template v-if="editId">
        <label class="label">状态</label>
        <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
      </template>
      <label class="label">操作交易密码</label>
      <el-input
        v-model="form.tradePassword"
        type="password"
        show-password
        maxlength="6"
        placeholder="请输入你的 6 位交易密码"
      />
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="keyVisible" title="API 密钥已生成" width="520px">
      <el-alert type="success" :closable="false" show-icon>
        <template #title>请立即复制保存，关闭后无法再次查看完整密钥。</template>
      </el-alert>
      <div class="key-result">
        <code>{{ newKey }}</code>
        <el-button :icon="CopyDocument" type="primary" plain @click="copyKey">复制</el-button>
      </div>
      <template #footer>
        <el-button type="primary" @click="keyVisible = false">我已保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  CopyDocument,
  Delete,
  Edit,
  Plus,
  Refresh,
  RefreshRight,
  Search
} from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { ApiKeyInfo } from '../../api/types'
import { formatFullTime } from '../../utils/format'
import { can } from '../../utils/permission'

const docsUrl = `${window.location.origin}/api-docs`
const keys = ref<ApiKeyInfo[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const q = ref('')
const loading = ref(false)
const saving = ref(false)

const formVisible = ref(false)
const editId = ref(0)
const form = reactive({
  name: '',
  scopes: ['user:read', 'login', 'chat', 'wallet', 'feedback'] as string[],
  domains: '',
  remark: '',
  enabled: true,
  tradePassword: ''
})

const keyVisible = ref(false)
const newKey = ref('')

const scopeOptions = [
  { value: 'user:read', label: '用户资料', desc: '查询用户资料，包含手机号与邮箱' },
  { value: 'login', label: '用户登录', desc: '校验账号密码并签发令牌' },
  { value: 'chat', label: '聊天', desc: '好友、会话与消息读写' },
  { value: 'wallet', label: 'M豆钱包', desc: '余额、账单与转账' },
  { value: 'feedback', label: '用户反馈', desc: '接收来自第三方网站的用户反馈' },
  { value: 'notice', label: '系统通知', desc: '接收本站推送的通知消息' },
  { value: 'app', label: 'APP 推送', desc: '获取本站为该网站上传的客户端' }
]

const endpoints = [
  { method: 'POST', path: '/open/login', scope: 'login', desc: '账号密码登录，返回 token' },
  { method: 'GET', path: '/open/users/:uid', scope: 'user:read', desc: '查询用户公开资料' },
  { method: 'GET', path: '/open/me', scope: 'user:read', desc: '当前登录用户信息（含手机/邮箱）' },
  { method: 'GET', path: '/open/me/contacts', scope: 'user:read', desc: '读取当前用户手机号/邮箱' },
  { method: 'PUT', path: '/open/me/contacts', scope: 'user:read', desc: '更新当前用户手机号/邮箱' },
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

function splitScopes(value: string) {
  return value.split(',').map((item) => item.trim()).filter(Boolean)
}

function splitDomains(value: string) {
  return value.split(/[,\n]/).map((item) => item.trim()).filter(Boolean)
}

function scopeLabel(value: string) {
  return scopeOptions.find((item) => item.value === value)?.label || value
}

async function copyDocsUrl() {
  try {
    await navigator.clipboard.writeText(docsUrl)
    ElMessage.success('文档地址已复制')
  } catch {
    ElMessage.info(docsUrl)
  }
}

async function load(target = page.value) {
  loading.value = true
  try {
    const res = await adminApi.apiKeys({ page: target, size: size.value, q: q.value.trim() })
    keys.value = res.list
    total.value = res.total
    page.value = res.page
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editId.value = 0
  form.name = ''
  form.scopes = ['user:read', 'login', 'chat', 'wallet', 'feedback']
  form.domains = ''
  form.remark = ''
  form.enabled = true
  form.tradePassword = ''
  formVisible.value = true
}

function openEdit(row: ApiKeyInfo) {
  editId.value = row.id
  form.name = row.name
  form.scopes = splitScopes(row.scopes)
  form.domains = row.domains
  form.remark = row.remark
  form.enabled = row.status === 1
  form.tradePassword = ''
  formVisible.value = true
}

async function submitForm() {
  if (!form.name.trim()) {
    ElMessage.warning('请输入密钥名称')
    return
  }
  if (!form.scopes.length) {
    ElMessage.warning('请至少选择一个权限')
    return
  }
  if (!splitDomains(form.domains).length) {
    ElMessage.warning('请至少填写一个安全域名')
    return
  }
  if (!/^\d{6}$/.test(form.tradePassword)) {
    ElMessage.warning('请输入 6 位数字交易密码')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await adminApi.updateApiKey(editId.value, {
        name: form.name.trim(),
        scopes: form.scopes,
        domains: splitDomains(form.domains),
        remark: form.remark.trim(),
        status: form.enabled ? 1 : 0,
        trade_password: form.tradePassword
      })
      ElMessage.success('密钥已更新')
      formVisible.value = false
      load()
    } else {
      const res = await adminApi.createApiKey({
        name: form.name.trim(),
        scopes: form.scopes,
        domains: splitDomains(form.domains),
        remark: form.remark.trim(),
        trade_password: form.tradePassword
      })
      formVisible.value = false
      newKey.value = res.key
      keyVisible.value = true
      load(1)
    }
  } finally {
    saving.value = false
  }
}

async function rotateKey(row: ApiKeyInfo) {
  try {
    const { value } = await ElMessageBox.prompt(
      `轮换后旧密钥会立即失效。请为「${row.name}」输入交易密码确认。`,
      '轮换 API 密钥',
      {
        confirmButtonText: '确认轮换',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '6 位交易密码',
        inputPattern: /^\d{6}$/,
        inputErrorMessage: '请输入 6 位数字交易密码'
      }
    )
    const res = await adminApi.rotateApiKey(row.id, value)
    newKey.value = res.key
    keyVisible.value = true
    load()
  } catch {
    // cancelled
  }
}

async function removeKey(row: ApiKeyInfo) {
  try {
    const { value } = await ElMessageBox.prompt(
      `确定删除「${row.name}」？使用该密钥的第三方应用将立即失效。请输入交易密码确认。`,
      '删除 API 密钥',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '6 位交易密码',
        inputPattern: /^\d{6}$/,
        inputErrorMessage: '请输入 6 位数字交易密码'
      }
    )
    await adminApi.deleteApiKey(row.id, value)
    ElMessage.success('密钥已删除')
    load()
  } catch {
    // cancelled
  }
}

async function copyKey() {
  try {
    await navigator.clipboard.writeText(newKey.value)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选择复制')
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.api-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.api-card {
  background: #fff;
  border-radius: 18px;
  padding: 20px 22px;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.06);
}

.api-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.api-title h3 {
  margin: 0;
  font-size: 18px;
  color: #0f172a;
}

.api-title p {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #64748b;
}

.api-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.name-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.name-cell span {
  font-size: 11.5px;
  color: #94a3b8;
}

.key-prefix {
  font-size: 12px;
  background: #f1f5f9;
  color: #475569;
  padding: 3px 8px;
  border-radius: 7px;
}

.scope-list {
  display: flex;
  gap: 5px;
  flex-wrap: wrap;
}

.time-text {
  font-size: 12px;
  color: #64748b;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
}

.api-pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 14px;
  font-size: 12px;
  color: #64748b;
}

.docs-card :deep(.el-alert) {
  margin-bottom: 8px;
}

.docs-link {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin: 14px 0 2px;
  padding: 10px 12px;
  border-radius: 12px;
  background: #eef2ff;
}

.docs-link span {
  font-size: 11.5px;
  font-weight: 700;
  color: #6366f1;
}

.docs-link a {
  flex: 1;
  min-width: 200px;
  font-size: 12px;
  color: #4f46e5;
  word-break: break-all;
}

.docs-block {
  margin-top: 20px;
}

.docs-block h4 {
  margin: 0 0 10px;
  font-size: 14px;
  color: #0f172a;
}

.kv {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 7px 0;
  border-bottom: 1px dashed #e2e8f0;
  font-size: 12.5px;
}

.kv span {
  width: 90px;
  color: #64748b;
}

.kv code,
.docs-tip code {
  background: #f1f5f9;
  color: #334155;
  padding: 2px 7px;
  border-radius: 6px;
  font-size: 12px;
}

.docs-tip {
  margin: 10px 0 0;
  font-size: 12px;
  color: #64748b;
  line-height: 1.7;
}

.code {
  margin: 10px 0 0;
  padding: 14px 16px;
  background: #0f172a;
  color: #e2e8f0;
  border-radius: 12px;
  font-size: 12px;
  line-height: 1.7;
  overflow-x: auto;
  white-space: pre;
}

.docs-list {
  margin: 0;
  padding-left: 18px;
  font-size: 12.5px;
  line-height: 1.9;
  color: #475569;
}

.label {
  display: block;
  margin: 14px 0 7px;
  font-size: 12.5px;
  color: #475569;
  font-weight: 600;
}

.scope-checks {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.field-tip {
  margin: 6px 0 0;
  font-size: 11px;
  color: #94a3b8;
}

.scope-desc {
  margin-left: 6px;
  font-size: 11px;
  color: #94a3b8;
}

.key-result {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
}

.key-result code {
  flex: 1;
  padding: 12px 14px;
  background: #f8fafc;
  border: 1px dashed #cbd5e1;
  border-radius: 10px;
  word-break: break-all;
  font-size: 12px;
  color: #0f172a;
}

.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
