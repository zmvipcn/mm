<template>
  <section>
    <div class="tutorial">
      <div class="tutorial-head" @click="showTutorial = !showTutorial">
        <div>
          <b>H5/WebView 小程序 · 部署教程</b>
          <span>从静态页面、JSBridge 到管理后台发布的完整流程</span>
        </div>
        <div class="tutorial-actions">
          <el-button text type="primary" @click.stop="docsVisible = true">完整文档</el-button>
          <el-button text type="primary">{{ showTutorial ? '收起' : '展开' }}</el-button>
        </div>
      </div>

      <el-collapse-transition>
        <div v-show="showTutorial" class="tutorial-body">
          <el-steps :active="5" simple finish-status="success">
            <el-step title="编写 H5" />
            <el-step title="接入 JSBridge" />
            <el-step title="构建部署" />
            <el-step title="后台配置" />
            <el-step title="APP 验证" />
          </el-steps>

          <div class="step-grid">
            <article class="step-card">
              <h4>1. 编写 H5 页面</h4>
              <p>在 <code>web/public/mini/&lt;app_id&gt;/</code> 下放置纯静态页面（index.html + css + js），无需额外构建。</p>
              <pre>web/public/mini/demo/index.html
web/public/mini/demo/style.css
web/public/mini/demo/app.js</pre>
              <p>小程序入口必须使用 HTTPS，且与本 APP 同源（当前为 <code>https://mm.zmvip.cn</code>），否则原生桥会被安全策略拒绝。</p>
            </article>

            <article class="step-card">
              <h4>2. 接入 JSBridge</h4>
              <p>APP 会注入全局对象 <code>window.MM</code>，所有调用返回 Promise：</p>
              <pre>const user = await MM.invoke('getUserInfo')
await MM.invoke('toast', { text: '你好' })
await MM.invoke('storageSet', { key: 'k', value: 'v' })
const token = await MM.invoke('getToken')</pre>
              <p>浏览器直接打开时无原生桥，可自行降级为 Mock（示例已实现）。</p>
            </article>

            <article class="step-card">
              <h4>3. 构建与部署</h4>
              <pre>cd web
npm run typecheck
npm run build
# 备份并同步 dist 到服务器
ssh 服务器 'cp -a /www/wwwroot/mm.zmvip.cn/web/dist \
  /www/wwwroot/mm.zmvip.cn/web/dist.bak-$(date +%Y%m%d-%H%M%S)'
rsync -av web/dist/ 服务器:/www/wwwroot/mm.zmvip.cn/web/dist/
ssh 服务器 'chown -R www:www /www/wwwroot/mm.zmvip.cn/web/dist'</pre>
              <p>Nginx 默认静态托管无需额外配置；建议对 <code>index.html</code> 不缓存，静态资源带 hash。</p>
            </article>

            <article class="step-card">
              <h4>4. 管理后台配置</h4>
              <p>在下方「新建小程序」填写：app_id、名称、入口地址、版本、可见分组（all/test/formal）与能力权限。</p>
              <p>APP 通过 <code>GET /api/miniapps</code> 拉取当前用户分组可见且已启用的小程序。</p>
              <p>更新静态页面后，修改版本号即可让用户端感知更新（入口 URL 可加 <code>?v=</code> 参数）。</p>
            </article>

            <article class="step-card">
              <h4>5. APP 端验证</h4>
              <p>打开 APP → 底部「发现」→ 点击小程序进入 WebView（也可从「我的」或左侧抽屉进入）。</p>
              <p>验证「获取用户信息」「Toast」「存储」「打开官网」「关闭」。Android 可用 Chrome <code>chrome://inspect</code> 调试 WebView。</p>
            </article>

            <article class="step-card">
              <h4>安全说明</h4>
              <p>APP 使用 <code>WebViewCompat.addWebMessageListener</code> 并限定来源为 <code>https://mm.zmvip.cn</code>，未使用不安全的 <code>addJavascriptInterface</code>。</p>
              <p>Token 只在原生桥内按需下发；H5 请求后端时携带 <code>Authorization: Bearer &lt;token&gt;</code>，请勿写入日志或第三方上报。</p>
            </article>
          </div>

          <el-table :data="bridgeDocs" size="small" class="docs-table">
            <el-table-column prop="api" label="API" width="130" />
            <el-table-column prop="params" label="参数" width="220" />
            <el-table-column prop="result" label="返回" min-width="260" />
          </el-table>
        </div>
      </el-collapse-transition>
    </div>

    <div class="table-card" style="margin-top: 14px">
      <div class="table-head">
        <div class="filters">
          <el-input
            v-model="keyword"
            placeholder="搜索 app_id / 名称"
            :prefix-icon="Search"
            clearable
            style="width: 240px"
            @keyup.enter="load"
          />
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </div>
        <div class="table-actions">
          <el-button v-if="can('miniapps.create')" type="primary" :icon="Plus" @click="openCreate">
            新建小程序
          </el-button>
        </div>
      </div>

      <el-table :data="list" v-loading="loading" row-key="id">
        <el-table-column label="小程序" min-width="210">
          <template #default="{ row }">
            <div class="app-cell">
              <div class="app-icon">
                <img v-if="row.icon" :src="row.icon" alt="" />
                <span v-else>{{ (row.name || 'M').slice(0, 1) }}</span>
              </div>
              <div>
                <b>{{ row.name }}</b>
                <span class="muted">{{ row.app_id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="入口地址" min-width="260">
          <template #default="{ row }">
            <a :href="row.entry_url" target="_blank" rel="noreferrer" class="entry-link">
              {{ row.entry_url }}
            </a>
          </template>
        </el-table-column>
        <el-table-column label="版本" width="100">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="分组" width="95">
          <template #default="{ row }">
            <el-tag :type="groupTag(row.target_group)" effect="plain" round>
              {{ groupLabel(row.target_group) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="排序" prop="sort" width="70" />
        <el-table-column label="启用" width="85">
          <template #default="{ row }">
            <el-switch
              :model-value="row.enabled"
              :disabled="!can('miniapps.edit')"
              @change="(value: boolean) => toggleEnabled(row, value)"
            />
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="165">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.updated_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-if="can('miniapps.edit')" size="small" text type="primary" :icon="Edit" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button v-if="can('miniapps.delete')" size="small" text type="danger" :icon="Delete" @click="remove(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑小程序' : '新建小程序'" width="560px">
      <div class="form-grid">
        <label class="form-item">
          <span>app_id</span>
          <el-input v-model="form.app_id" :disabled="editing" placeholder="如 demo，2-64 位字母数字_-" />
        </label>
        <label class="form-item">
          <span>名称</span>
          <el-input v-model="form.name" placeholder="如 示例小程序" />
        </label>
        <label class="form-item full">
          <span>入口地址</span>
          <el-input v-model="form.entry_url" :placeholder="entryPlaceholder" />
          <small class="form-hint">
            每个小程序必须使用自己的 <code>/mini/&lt;app_id&gt;/</code> 目录，不能借用其它小程序目录。
          </small>
        </label>
        <label class="form-item full">
          <span>描述</span>
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="小程序简介" />
        </label>
        <label class="form-item">
          <span>版本</span>
          <el-input v-model="form.version" placeholder="1.0.0" />
        </label>
        <label class="form-item">
          <span>图标地址</span>
          <el-input v-model="form.icon" placeholder="/uploads/... 或 https://..." />
        </label>
        <label class="form-item">
          <span>可见分组</span>
          <el-select v-model="form.target_group" style="width: 100%">
            <el-option label="全部用户" value="all" />
            <el-option label="测试分组" value="test" />
            <el-option label="正式分组" value="formal" />
          </el-select>
        </label>
        <label class="form-item">
          <span>排序（越大越前）</span>
          <el-input-number v-model="form.sort" :min="0" :max="9999" style="width: 100%" />
        </label>
        <label class="form-item full">
          <span>原生能力权限</span>
          <el-checkbox-group v-model="form.permissions">
            <el-checkbox v-for="cap in capabilities" :key="cap" :label="cap" :value="cap">
              {{ cap }}
            </el-checkbox>
          </el-checkbox-group>
        </label>
        <label class="form-item full inline">
          <span>启用</span>
          <el-switch v-model="form.enabled" />
        </label>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="docsVisible" title="小程序接入与部署文档" :size="docsSize">
      <AdminMiniDocs />
    </el-drawer>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Refresh, Search } from '@element-plus/icons-vue'
import AdminMiniDocs from './AdminMiniDocs.vue'
import { adminApi } from '../../api'
import type { MiniApp } from '../../api/types'
import { can } from '../../utils/permission'
import { formatFullTime } from '../../utils/format'

const list = ref<MiniApp[]>([])
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const dialogVisible = ref(false)
const editing = ref(false)
const editingId = ref(0)
const showTutorial = ref(true)
const docsVisible = ref(false)
const docsSize = window.innerWidth < 768 ? '100%' : '72%'

const capabilities = ['getUserInfo', 'getToken', 'toast', 'storage', 'openPage', 'close']

const emptyForm = () => ({
  app_id: '',
  name: '',
  description: '',
  icon: '',
  entry_url: 'https://mm.zmvip.cn/mini/demo/index.html',
  version: '1.0.0',
  permissions: ['getUserInfo', 'getToken', 'toast', 'storage', 'openPage', 'close'] as string[],
  target_group: 'all' as 'all' | 'test' | 'formal',
  sort: 0,
  enabled: true
})

const form = reactive(emptyForm())

const entryPlaceholder = computed(() => {
  const appId = form.app_id.trim() || 'your-app'
  return `https://mm.zmvip.cn/mini/${appId}/index.html`
})

const bridgeDocs = [
  { api: 'getUserInfo', params: '无', result: '{ uid, username, nickname, avatar, bio }' },
  { api: 'getToken', params: '无', result: '当前登录 token（短期/当前会话）' },
  { api: 'getAppInfo', params: '无', result: '{ app_id, version }' },
  { api: 'toast', params: '{ text }', result: '{ shown: true }' },
  { api: 'storageSet', params: '{ key, value }', result: '{ saved: true }' },
  { api: 'storageGet', params: '{ key }', result: '{ value }' },
  { api: 'storageRemove', params: '{ key }', result: '{ removed: true }' },
  { api: 'openPage', params: '{ url, external? }', result: '{ opened: true }' },
  { api: 'close', params: '无', result: '关闭当前小程序容器' }
]

function groupLabel(group: string) {
  return group === 'all' ? '全部' : group === 'test' ? '测试' : '正式'
}

function groupTag(group: string) {
  return group === 'all' ? 'success' : group === 'test' ? 'warning' : 'primary'
}

async function load() {
  loading.value = true
  try {
    const result = await adminApi.miniApps({ keyword: keyword.value })
    list.value = result.list || []
  } catch (e: any) {
    ElMessage.error(e?.message || '加载小程序失败')
  } finally {
    loading.value = false
  }
}

function reset() {
  keyword.value = ''
  load()
}

function openCreate() {
  editing.value = false
  editingId.value = 0
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row: MiniApp) {
  editing.value = true
  editingId.value = row.id
  Object.assign(form, {
    app_id: row.app_id,
    name: row.name,
    description: row.description,
    icon: row.icon,
    entry_url: row.entry_url,
    version: row.version,
    permissions: [...(row.permissions || [])],
    target_group: row.target_group,
    sort: row.sort,
    enabled: row.enabled
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.app_id.trim() || !form.name.trim() || !form.entry_url.trim()) {
    ElMessage.warning('请填写 app_id、名称和入口地址')
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await adminApi.updateMiniApp(editingId.value, { ...form })
      ElMessage.success('已更新')
    } else {
      await adminApi.createMiniApp({ ...form })
      ElMessage.success('已创建')
    }
    dialogVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function toggleEnabled(row: MiniApp, value: boolean) {
  try {
    await adminApi.updateMiniApp(row.id, {
      app_id: row.app_id,
      name: row.name,
      description: row.description,
      icon: row.icon,
      entry_url: row.entry_url,
      version: row.version,
      permissions: row.permissions,
      target_group: row.target_group,
      sort: row.sort,
      enabled: value
    })
    row.enabled = value
    ElMessage.success(value ? '已启用' : '已停用')
  } catch (e: any) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function remove(row: MiniApp) {
  try {
    await ElMessageBox.confirm(`确定删除小程序「${row.name}」？`, '删除确认', { type: 'warning' })
    await adminApi.deleteMiniApp(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e: any) {
    if (e !== 'cancel') ElMessage.error(e?.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.tutorial {
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.05);
  overflow: hidden;
}

.tutorial-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px;
  cursor: pointer;
  background: linear-gradient(135deg, #eef2ff, #f5f3ff);
}

.tutorial-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.tutorial-head b {
  display: block;
  font-size: 14px;
}

.tutorial-head span {
  font-size: 11.5px;
  color: #6b7280;
}

.tutorial-body {
  padding: 16px 18px 20px;
}

.step-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: 12px;
  margin-top: 14px;
}

.step-card {
  border: 1px solid #eef0f6;
  border-radius: 12px;
  padding: 14px;
  background: #fbfcff;
}

.step-card h4 {
  margin: 0 0 8px;
  font-size: 13px;
}

.step-card p {
  margin: 6px 0;
  font-size: 11.5px;
  line-height: 1.65;
  color: #4b5563;
}

.step-card pre {
  margin: 8px 0;
  padding: 10px;
  border-radius: 9px;
  background: #0f172a;
  color: #cbd5e1;
  font-size: 10.5px;
  line-height: 1.6;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
}

.step-card code {
  background: #eef2ff;
  color: #4f46e5;
  padding: 1px 5px;
  border-radius: 5px;
}

.docs-table {
  margin-top: 16px;
}

.app-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.app-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  font-weight: 700;
}

.app-icon img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.app-cell b {
  display: block;
  font-size: 13px;
}

.app-cell .muted {
  font-size: 11px;
}

.entry-link {
  font-size: 11.5px;
  color: #4f46e5;
  word-break: break-all;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 14px;
}

.form-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: #4b5563;
}

.form-item.full {
  grid-column: 1 / -1;
}

.form-item.inline {
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
}

.form-hint {
  font-size: 11px;
  color: #94a3b8;
  line-height: 1.5;
}

.form-hint code {
  color: #4f46e5;
}
</style>
