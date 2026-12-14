<template>
  <div class="system-msg-config" v-loading="loading">
    <div class="sm-head">
      <div>
        <h4>系统消息推送</h4>
        <p>接收 888 等项目的系统消息，按规则投递到系统订阅号；支持延迟、定时和转发。</p>
      </div>
      <div class="sm-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Promotion" @click="openTest">测试推送</el-button>
      </div>
    </div>

    <el-alert type="info" :closable="false" show-icon class="sm-alert">
      <template #title>
        开放接口
        <code>POST {{ config?.open_path || '/api/open/system-push' }}</code>
        或
        <code>POST {{ config?.open_path || '/api/open/system-push' }}/{接口标识}</code>
      </template>
      <div class="sm-alert-body">
        888 使用 MM API 密钥调用，需要勾选「系统消息」授权；请求体包含 event、title、content、uids、dedupe_key 等字段。
      </div>
    </el-alert>

    <el-tabs v-model="tab" class="sm-tabs">
      <el-tab-pane label="推送规则" name="rules">
        <div class="sm-toolbar">
          <span class="sm-muted">规则决定哪些事件会推送、推送给谁、是否延迟或定时。</span>
          <el-button type="primary" size="small" :icon="Plus" @click="openRule()">新增规则</el-button>
        </div>
        <el-table :data="config?.rules || []" size="small" row-key="id">
          <el-table-column prop="name" label="名称" min-width="130" show-overflow-tooltip />
          <el-table-column label="接口" width="110">
            <template #default="{ row }">{{ endpointName(row.endpoint_id) }}</template>
          </el-table-column>
          <el-table-column prop="event_key" label="触发事件" min-width="120" show-overflow-tooltip />
          <el-table-column label="方式" width="150">
            <template #default="{ row }">{{ ruleModeLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="接收范围" width="150">
            <template #default="{ row }">{{ scopeLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="启用" width="80">
            <template #default="{ row }">
              <el-switch :model-value="row.enabled === 1" @change="(v: boolean) => toggleRule(row, v)" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" type="primary" :icon="Edit" @click="openRule(row)">编辑</el-button>
              <el-button text size="small" type="danger" :icon="Delete" @click="removeRule(row)" />
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="推送接口" name="endpoints">
        <div class="sm-toolbar">
          <span class="sm-muted">为不同项目创建独立接口标识，888 对应 /system-push/888。</span>
          <el-button type="primary" size="small" :icon="Plus" @click="openEndpoint()">新增接口</el-button>
        </div>
        <el-table :data="config?.endpoints || []" size="small" row-key="id">
          <el-table-column prop="name" label="名称" min-width="120" />
          <el-table-column label="接口标识" width="120">
            <template #default="{ row }"><code>{{ row.slug }}</code></template>
          </el-table-column>
          <el-table-column prop="description" label="说明" min-width="180" show-overflow-tooltip />
          <el-table-column label="允许事件" min-width="160">
            <template #default="{ row }">
              <span class="sm-muted">{{ (row.events || []).join('、') || '全部' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="启用" width="80">
            <template #default="{ row }">
              <el-switch :model-value="row.enabled === 1" @change="(v: boolean) => toggleEndpoint(row, v)" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" type="primary" :icon="Edit" @click="openEndpoint(row)">编辑</el-button>
              <el-button text size="small" type="danger" :icon="Delete" @click="removeEndpoint(row)" />
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="转发 Webhook" name="webhooks">
        <div class="sm-toolbar">
          <span class="sm-muted">系统消息发送后，可转发到第三方地址；支持 HMAC-SHA256 签名。</span>
          <el-button type="primary" size="small" :icon="Plus" @click="openWebhook()">新增转发</el-button>
        </div>
        <el-table :data="config?.webhooks || []" size="small" row-key="id">
          <el-table-column prop="name" label="名称" min-width="110" />
          <el-table-column prop="url" label="地址" min-width="220" show-overflow-tooltip />
          <el-table-column label="事件" min-width="120">
            <template #default="{ row }">{{ (row.events || []).join('、') || '全部' }}</template>
          </el-table-column>
          <el-table-column label="最近状态" width="120">
            <template #default="{ row }">
              <el-tag v-if="row.last_status" :type="row.last_status === 'ok' ? 'success' : 'danger'" size="small">
                {{ row.last_status === 'ok' ? '成功' : '失败' }}
              </el-tag>
              <span v-else class="sm-muted">未发送</span>
            </template>
          </el-table-column>
          <el-table-column label="启用" width="80">
            <template #default="{ row }">
              <el-switch :model-value="row.enabled === 1" @change="(v: boolean) => toggleWebhook(row, v)" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" type="primary" :icon="Edit" @click="openWebhook(row)">编辑</el-button>
              <el-button text size="small" type="danger" :icon="Delete" @click="removeWebhook(row)" />
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="发送记录" name="tasks">
        <div class="sm-toolbar">
          <el-radio-group v-model="taskStatus" size="small" @change="loadTasks">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="pending">等待</el-radio-button>
            <el-radio-button value="sent">已发送</el-radio-button>
            <el-radio-button value="failed">失败</el-radio-button>
          </el-radio-group>
          <el-button size="small" :icon="Refresh" @click="loadTasks">刷新</el-button>
        </div>
        <el-table :data="tasks" size="small" row-key="id">
          <el-table-column prop="id" label="#" width="70" />
          <el-table-column prop="event_key" label="事件" width="140" show-overflow-tooltip />
          <el-table-column label="内容" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.title || row.content }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="taskTagType(row.status)" size="small">{{ taskStatusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="sent_count" label="送达" width="70" />
          <el-table-column label="计划时间" width="165">
            <template #default="{ row }">{{ formatFullTime(row.scheduled_at) }}</template>
          </el-table-column>
          <el-table-column label="错误" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.last_error || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.status === 'failed'"
                text
                size="small"
                type="primary"
                @click="retryTask(row)"
              >
                重试
              </el-button>
              <span v-else class="sm-muted">-</span>
            </template>
          </el-table-column>
        </el-table>
        <div class="sm-pager">
          <span class="sm-muted">共 {{ taskTotal }} 条</span>
          <el-pagination
            v-model:current-page="taskPage"
            :page-size="taskSize"
            :total="taskTotal"
            layout="prev, pager, next"
            background
            @current-change="loadTasks"
          />
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="ruleVisible" :title="ruleForm.id ? '编辑推送规则' : '新增推送规则'" width="min(680px, 96vw)">
      <div class="sm-form-grid">
        <div>
          <label class="label">规则名称</label>
          <el-input v-model="ruleForm.name" maxlength="64" placeholder="例如：买入基金提醒" />
        </div>
        <div>
          <label class="label">来源接口</label>
          <el-select v-model="ruleForm.endpoint_id" style="width: 100%">
            <el-option label="全部接口" :value="0" />
            <el-option v-for="e in config?.endpoints || []" :key="e.id" :label="e.name" :value="e.id" />
          </el-select>
        </div>
        <div>
          <label class="label">触发事件</label>
          <el-select
            v-model="ruleForm.event_key"
            filterable
            allow-create
            default-first-option
            style="width: 100%"
            placeholder="选择或输入事件，如 fund.buy"
          >
            <el-option v-for="ev in config?.events || []" :key="ev.key" :label="`${ev.label}（${ev.key}）`" :value="ev.key" />
          </el-select>
        </div>
        <div>
          <label class="label">推送方式</label>
          <el-select v-model="ruleForm.mode" style="width: 100%">
            <el-option label="即时推送" value="immediate" />
            <el-option label="延迟推送" value="delayed" />
            <el-option label="定时推送" value="scheduled" />
          </el-select>
        </div>
        <div v-if="ruleForm.mode === 'delayed'">
          <label class="label">延迟时间（秒）</label>
          <el-input-number v-model="ruleForm.delay_seconds" :min="0" :max="2592000" style="width: 100%" />
        </div>
        <div v-if="ruleForm.mode === 'scheduled'">
          <label class="label">Cron 表达式（分 时 日 月 周）</label>
          <el-input v-model="ruleForm.schedule_cron" placeholder="例如：0 9 * * * 每天 9 点" />
        </div>
        <div>
          <label class="label">接收范围</label>
          <el-select v-model="ruleForm.target_scope" style="width: 100%">
            <el-option label="全部用户" value="all" />
            <el-option label="指定 UID" value="uids" />
            <el-option label="按用户分组" value="group" />
            <el-option label="使用推送请求指定" value="request" />
          </el-select>
        </div>
        <div v-if="ruleForm.target_scope === 'group'">
          <label class="label">用户分组</label>
          <el-select v-model="ruleForm.target_group" style="width: 100%">
            <el-option label="测试用户" value="test" />
            <el-option label="尝鲜用户" value="trial" />
            <el-option label="正式用户" value="formal" />
          </el-select>
        </div>
        <div v-if="ruleForm.target_scope === 'uids'" class="sm-span">
          <label class="label">接收用户 UID（逗号或换行分隔）</label>
          <el-input v-model="ruleForm.uidsText" type="textarea" :rows="2" placeholder="1001, 1002" />
        </div>
        <div class="sm-span">
          <label class="label" v-pre>标题模板（可用 {{event}} / {{title}} / {{data.xxx}}）</label>
          <el-input v-model="ruleForm.title_template" maxlength="200" placeholder="留空则使用推送请求里的 title" />
        </div>
        <div class="sm-span">
          <label class="label" v-pre>内容模板（可用 {{event}} / {{content}} / {{data.xxx}}）</label>
          <el-input
            v-model="ruleForm.content_template"
            type="textarea"
            :rows="3"
            maxlength="4000"
            placeholder="留空则使用推送请求里的 content"
          />
        </div>
        <div class="sm-span">
          <label class="label">点击跳转链接（可选）</label>
          <el-input v-model="ruleForm.link" placeholder="https://888.zmvip.cn/..." />
        </div>
        <div class="sm-span sm-switch-row">
          <div>
            <b>启用规则</b>
            <span>关闭后该事件不会触发系统消息</span>
          </div>
          <el-switch v-model="ruleForm.enabled" />
        </div>
      </div>
      <template #footer>
        <el-button @click="ruleVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRule">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="endpointVisible" :title="endpointForm.id ? '编辑推送接口' : '新增推送接口'" width="min(520px, 96vw)">
      <label class="label">接口名称</label>
      <el-input v-model="endpointForm.name" maxlength="64" placeholder="例如：888 项目" />
      <label class="label">接口标识</label>
      <el-input v-model="endpointForm.slug" maxlength="64" placeholder="例如：888，对应 /api/open/system-push/888" />
      <label class="label">说明</label>
      <el-input v-model="endpointForm.description" type="textarea" :rows="2" maxlength="512" />
      <label class="label">允许的事件（留空表示全部）</label>
      <el-select v-model="endpointForm.events" multiple filterable allow-create default-first-option style="width: 100%">
        <el-option v-for="ev in config?.events || []" :key="ev.key" :label="`${ev.label}（${ev.key}）`" :value="ev.key" />
      </el-select>
      <div class="sm-switch-row">
        <div><b>启用接口</b><span>停用后该标识的推送请求会被拒绝</span></div>
        <el-switch v-model="endpointForm.enabled" />
      </div>
      <template #footer>
        <el-button @click="endpointVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEndpoint">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="webhookVisible" :title="webhookForm.id ? '编辑转发' : '新增转发'" width="min(560px, 96vw)">
      <label class="label">名称</label>
      <el-input v-model="webhookForm.name" maxlength="64" placeholder="例如：数据同步" />
      <label class="label">转发地址</label>
      <el-input v-model="webhookForm.url" placeholder="https://example.com/hooks/mm" />
      <label class="label">签名密钥（可选）</label>
      <el-input v-model="webhookForm.secret" placeholder="用于生成 X-MM-Signature" />
      <label class="label">事件范围（留空表示全部）</label>
      <el-select v-model="webhookForm.events" multiple filterable allow-create default-first-option style="width: 100%">
        <el-option v-for="ev in config?.events || []" :key="ev.key" :label="`${ev.label}（${ev.key}）`" :value="ev.key" />
      </el-select>
      <div class="sm-switch-row">
        <div><b>启用转发</b><span>系统消息发送成功后异步 POST 到该地址</span></div>
        <el-switch v-model="webhookForm.enabled" />
      </div>
      <template #footer>
        <el-button @click="webhookVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveWebhook">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="testVisible" title="测试系统推送" width="min(520px, 96vw)">
      <label class="label">标题（可选）</label>
      <el-input v-model="testForm.title" maxlength="200" />
      <label class="label">内容</label>
      <el-input v-model="testForm.content" type="textarea" :rows="3" maxlength="4000" />
      <label class="label">接收范围</label>
      <el-select v-model="testForm.scope" style="width: 100%">
        <el-option label="指定 UID（默认自己）" value="uids" />
        <el-option label="按用户分组" value="group" />
        <el-option label="全部用户" value="all" />
      </el-select>
      <template v-if="testForm.scope === 'uids'">
        <label class="label">UID（逗号或换行分隔，留空则发给自己）</label>
        <el-input v-model="testForm.uidsText" type="textarea" :rows="2" />
      </template>
      <template v-if="testForm.scope === 'group'">
        <label class="label">用户分组</label>
        <el-select v-model="testForm.group" style="width: 100%">
          <el-option label="测试用户" value="test" />
          <el-option label="尝鲜用户" value="trial" />
          <el-option label="正式用户" value="formal" />
        </el-select>
      </template>
      <template #footer>
        <el-button @click="testVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="sendTest">发送测试</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Promotion, Refresh } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type {
  SystemMessageConfig,
  SystemPushEndpoint,
  SystemPushRule,
  SystemPushTask,
  SystemWebhookTarget
} from '../../api/types'
import { formatFullTime } from '../../utils/format'

const props = defineProps<{ accountId: number }>()

const loading = ref(false)
const saving = ref(false)
const tab = ref('rules')
const config = ref<SystemMessageConfig | null>(null)

const ruleVisible = ref(false)
const endpointVisible = ref(false)
const webhookVisible = ref(false)
const testVisible = ref(false)

const ruleForm = reactive<any>({})
const endpointForm = reactive<any>({})
const webhookForm = reactive<any>({})
const testForm = reactive<any>({})

const tasks = ref<SystemPushTask[]>([])
const taskTotal = ref(0)
const taskPage = ref(1)
const taskSize = 20
const taskStatus = ref('')

function endpointName(id: number) {
  if (!id) return '全部'
  return config.value?.endpoints.find((e) => e.id === id)?.name || `#${id}`
}

function ruleModeLabel(row: SystemPushRule) {
  if (row.mode === 'delayed') return `延迟 ${row.delay_seconds} 秒`
  if (row.mode === 'scheduled') return `定时 ${row.schedule_cron}`
  return '即时'
}

function scopeLabel(row: SystemPushRule) {
  if (row.target_scope === 'all') return '全部用户'
  if (row.target_scope === 'uids') return `${(row.target_uids || []).length} 个 UID`
  if (row.target_scope === 'group') return `分组：${row.target_group}`
  return '请求指定'
}

function taskStatusLabel(status: string) {
  if (status === 'sent') return '已发送'
  if (status === 'failed') return '失败'
  if (status === 'processing') return '发送中'
  return '等待'
}

function taskTagType(status: string) {
  if (status === 'sent') return 'success'
  if (status === 'failed') return 'danger'
  if (status === 'processing') return 'warning'
  return 'info'
}

function parseUIDs(text: string): number[] {
  return String(text || '')
    .split(/[\s,，;；]+/)
    .map((v) => Number(v))
    .filter((v) => Number.isInteger(v) && v > 0)
}

async function load() {
  loading.value = true
  try {
    config.value = await adminApi.systemMessages(props.accountId)
  } finally {
    loading.value = false
  }
}

async function loadTasks() {
  const res = await adminApi.systemTasks({
    account_id: props.accountId,
    page: taskPage.value,
    size: taskSize,
    status: taskStatus.value
  })
  tasks.value = res.list
  taskTotal.value = res.total
}

function openRule(row?: SystemPushRule) {
  Object.keys(ruleForm).forEach((k) => delete ruleForm[k])
  if (row) {
    Object.assign(ruleForm, {
      ...row,
      enabled: row.enabled === 1,
      uidsText: (row.target_uids || []).join(', ')
    })
  } else {
    Object.assign(ruleForm, {
      id: 0,
      name: '',
      endpoint_id: 0,
      event_key: '*',
      mode: 'immediate',
      delay_seconds: 0,
      schedule_cron: '',
      title_template: '',
      content_template: '',
      link: '',
      target_scope: 'all',
      target_group: '',
      uidsText: '',
      enabled: true
    })
  }
  ruleVisible.value = true
}

async function saveRule() {
  if (!ruleForm.name?.trim()) {
    ElMessage.warning('请输入规则名称')
    return
  }
  if (!ruleForm.event_key?.trim()) {
    ElMessage.warning('请选择触发事件')
    return
  }
  saving.value = true
  try {
    await adminApi.saveSystemRule(Number(ruleForm.id || 0), {
      name: ruleForm.name.trim(),
      endpoint_id: Number(ruleForm.endpoint_id || 0),
      event_key: ruleForm.event_key.trim(),
      mode: ruleForm.mode,
      delay_seconds: Number(ruleForm.delay_seconds || 0),
      schedule_cron: ruleForm.schedule_cron || '',
      title_template: ruleForm.title_template || '',
      content_template: ruleForm.content_template || '',
      link: ruleForm.link || '',
      target_scope: ruleForm.target_scope,
      target_uids: parseUIDs(ruleForm.uidsText),
      target_group: ruleForm.target_group || '',
      enabled: ruleForm.enabled ? 1 : 0
    }, props.accountId)
    ElMessage.success('规则已保存')
    ruleVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleRule(row: SystemPushRule, value: boolean) {
  await adminApi.saveSystemRule(row.id, {
    name: row.name,
    endpoint_id: row.endpoint_id,
    event_key: row.event_key,
    mode: row.mode,
    delay_seconds: row.delay_seconds,
    schedule_cron: row.schedule_cron,
    title_template: row.title_template,
    content_template: row.content_template,
    link: row.link,
    target_scope: row.target_scope,
    target_uids: row.target_uids || [],
    target_group: row.target_group,
    enabled: value ? 1 : 0
  }, props.accountId)
  row.enabled = value ? 1 : 0
  ElMessage.success(value ? '已启用' : '已停用')
}

async function removeRule(row: SystemPushRule) {
  await ElMessageBox.confirm(`删除规则「${row.name}」？`, '删除规则', { type: 'warning' })
  await adminApi.deleteSystemRule(row.id, props.accountId)
  ElMessage.success('已删除')
  await load()
}

function openEndpoint(row?: SystemPushEndpoint) {
  Object.keys(endpointForm).forEach((k) => delete endpointForm[k])
  if (row) {
    Object.assign(endpointForm, { ...row, enabled: row.enabled === 1, events: row.events || [] })
  } else {
    Object.assign(endpointForm, { id: 0, name: '', slug: '', description: '', events: [], enabled: true })
  }
  endpointVisible.value = true
}

async function saveEndpoint() {
  if (!endpointForm.name?.trim() || !endpointForm.slug?.trim()) {
    ElMessage.warning('请填写接口名称和标识')
    return
  }
  saving.value = true
  try {
    await adminApi.saveSystemEndpoint(Number(endpointForm.id || 0), {
      name: endpointForm.name.trim(),
      slug: endpointForm.slug.trim(),
      description: endpointForm.description || '',
      events: endpointForm.events || [],
      enabled: endpointForm.enabled ? 1 : 0
    }, props.accountId)
    ElMessage.success('接口已保存')
    endpointVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleEndpoint(row: SystemPushEndpoint, value: boolean) {
  await adminApi.saveSystemEndpoint(row.id, {
    name: row.name,
    slug: row.slug,
    description: row.description,
    events: row.events || [],
    enabled: value ? 1 : 0
  }, props.accountId)
  row.enabled = value ? 1 : 0
}

async function removeEndpoint(row: SystemPushEndpoint) {
  await ElMessageBox.confirm(`删除接口「${row.name}」？`, '删除接口', { type: 'warning' })
  await adminApi.deleteSystemEndpoint(row.id, props.accountId)
  ElMessage.success('已删除')
  await load()
}

function openWebhook(row?: SystemWebhookTarget) {
  Object.keys(webhookForm).forEach((k) => delete webhookForm[k])
  if (row) {
    Object.assign(webhookForm, { ...row, enabled: row.enabled === 1, events: row.events || [] })
  } else {
    Object.assign(webhookForm, { id: 0, name: '', url: '', secret: '', events: [], enabled: true })
  }
  webhookVisible.value = true
}

async function saveWebhook() {
  if (!webhookForm.name?.trim() || !webhookForm.url?.trim()) {
    ElMessage.warning('请填写名称和转发地址')
    return
  }
  saving.value = true
  try {
    await adminApi.saveSystemWebhook(Number(webhookForm.id || 0), {
      name: webhookForm.name.trim(),
      url: webhookForm.url.trim(),
      secret: webhookForm.secret || '',
      events: webhookForm.events || [],
      enabled: webhookForm.enabled ? 1 : 0
    }, props.accountId)
    ElMessage.success('转发配置已保存')
    webhookVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleWebhook(row: SystemWebhookTarget, value: boolean) {
  await adminApi.saveSystemWebhook(row.id, {
    name: row.name,
    url: row.url,
    secret: row.secret,
    events: row.events || [],
    enabled: value ? 1 : 0
  }, props.accountId)
  row.enabled = value ? 1 : 0
}

async function removeWebhook(row: SystemWebhookTarget) {
  await ElMessageBox.confirm(`删除转发「${row.name}」？`, '删除转发', { type: 'warning' })
  await adminApi.deleteSystemWebhook(row.id, props.accountId)
  ElMessage.success('已删除')
  await load()
}

function openTest() {
  Object.keys(testForm).forEach((k) => delete testForm[k])
  Object.assign(testForm, { title: '', content: '', scope: 'uids', uidsText: '', group: 'test' })
  testVisible.value = true
}

async function sendTest() {
  if (!testForm.content?.trim()) {
    ElMessage.warning('请输入测试内容')
    return
  }
  saving.value = true
  try {
    const res = await adminApi.testSystemPush({
      title: testForm.title || '',
      content: testForm.content.trim(),
      scope: testForm.scope,
      uids: parseUIDs(testForm.uidsText),
      group: testForm.group || ''
    }, props.accountId)
    ElMessage.success(`已发送，送达 ${res.sent} 人`)
    testVisible.value = false
    taskPage.value = 1
    taskStatus.value = ''
    await loadTasks()
  } finally {
    saving.value = false
  }
}

async function retryTask(row: SystemPushTask) {
  await adminApi.retrySystemTask(row.id, props.accountId)
  ElMessage.success('已重新发送')
  await loadTasks()
}

async function reloadAll() {
  await load()
  await loadTasks()
}

onMounted(reloadAll)

watch(
  () => props.accountId,
  () => {
    taskPage.value = 1
    reloadAll()
  }
)
</script>

<style scoped>
.system-msg-config { padding: 4px 2px 8px; }
.sm-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 14px; margin-bottom: 12px; }
.sm-head h4 { margin: 0; font-size: 17px; color: #0f172a; }
.sm-head p { margin: 5px 0 0; font-size: 12px; color: #94a3b8; }
.sm-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.sm-alert { border-radius: 12px; margin-bottom: 10px; }
.sm-alert code { background: #eef2ff; color: #4338ca; padding: 1px 6px; border-radius: 5px; font-size: 11.5px; }
.sm-alert-body { margin-top: 4px; font-size: 11.5px; color: #64748b; line-height: 1.6; }
.sm-tabs :deep(.el-tabs__header) { margin-bottom: 10px; }
.sm-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 10px; }
.sm-muted { color: #94a3b8; font-size: 11.5px; }
.sm-pager { display: flex; align-items: center; justify-content: space-between; margin-top: 10px; }
.sm-form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.sm-span { grid-column: 1 / -1; }
.sm-switch-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 10px 0 2px; }
.sm-switch-row b { display: block; font-size: 13px; color: #1e293b; }
.sm-switch-row span { display: block; margin-top: 3px; color: #94a3b8; font-size: 11px; }
.label { display: block; margin: 0 0 6px; color: #475569; font-size: 12px; font-weight: 600; }
@media (max-width: 680px) {
  .sm-form-grid { grid-template-columns: minmax(0, 1fr); }
  .sm-head { flex-direction: column; }
}
</style>
