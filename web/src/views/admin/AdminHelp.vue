<template>
  <div class="help-page">
    <section class="help-card">
      <div class="card-head">
        <div>
          <h3>使用帮助</h3>
          <p>管理后台常用操作说明</p>
        </div>
      </div>
      <div class="help-grid">
        <article v-for="item in guides" :key="item.title" class="guide">
          <span class="guide-num">{{ item.no }}</span>
          <div>
            <b>{{ item.title }}</b>
            <p>{{ item.desc }}</p>
          </div>
        </article>
      </div>
      <div class="help-tip">
        <el-icon><InfoFilled /></el-icon>
        测试用户固定为 UID 1001，密码 zmvip1001，请勿删除或禁用。
      </div>
    </section>

    <section class="table-card">
      <div class="table-head">
        <div>
          <h3>用户反馈</h3>
          <p>来自客户端「帮助与反馈」的提交</p>
        </div>
        <div class="filters">
          <el-select v-model="status" placeholder="状态" clearable style="width: 120px" @change="load(1)">
            <el-option label="待处理" value="pending" />
            <el-option label="处理中" value="processing" />
            <el-option label="已完成" value="done" />
          </el-select>
          <el-input
            v-model="q"
            placeholder="搜索内容 / 用户 / 来源"
            :prefix-icon="Search"
            clearable
            style="width: 200px"
            @keyup.enter="load(1)"
          />
          <el-button :icon="Refresh" @click="load(1)">刷新</el-button>
        </div>
      </div>

      <el-table :data="list" v-loading="loading" row-key="id">
        <el-table-column label="用户" width="150">
          <template #default="{ row }">
            <div class="user-cell">
              <b>{{ row.nickname || '用户 ' + row.user_uid }}</b>
              <span>@{{ row.username || row.user_uid }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="typeTag(row.type)" effect="plain" round>{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="反馈内容" min-width="300">
          <template #default="{ row }">
            <div class="feedback-content">
              <p>{{ row.content }}</p>
              <span v-if="row.reply">回复：{{ row.reply }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="190">
          <template #default="{ row }">
            <div class="source-cell">
              <b>{{ row.source_name || sourceLabel(row.source_type) }}</b>
              <span v-if="row.source_domain">{{ row.source_domain }}</span>
              <span v-else>{{ sourceLabel(row.source_type, true) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="联系方式" width="140">
          <template #default="{ row }">
            <span class="contact">{{ row.contact || '未填写' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" effect="light" round>{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.created_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-if="can('feedback.edit')" size="small" text type="primary" :icon="ChatLineSquare" @click="openReply(row)">
                回复
              </el-button>
              <el-button v-if="can('feedback.delete')" size="small" text type="danger" :icon="Delete" @click="remove(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <span class="total-text">共 {{ total }} 条反馈</span>
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="load"
        />
      </div>
    </section>

    <el-dialog v-model="replyVisible" title="处理反馈" width="min(500px, 94vw)">
      <p class="dialog-tip">{{ replyRow?.content }}</p>
      <label class="label">状态</label>
      <el-select v-model="replyForm.status" style="width: 100%">
        <el-option label="待处理" value="pending" />
        <el-option label="处理中" value="processing" />
        <el-option label="已完成" value="done" />
      </el-select>
      <label class="label">回复内容</label>
      <el-input
        v-model="replyForm.reply"
        type="textarea"
        :rows="4"
        maxlength="2000"
        show-word-limit
        placeholder="填写给用户的回复（选填）"
      />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveReply">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ChatLineSquare, Delete, InfoFilled, Refresh, Search } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { Feedback } from '../../api/types'
import { formatFullTime } from '../../utils/format'
import { can } from '../../utils/permission'

const list = ref<Feedback[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(15)
const status = ref('')
const q = ref('')
const loading = ref(false)
const saving = ref(false)

const replyVisible = ref(false)
const replyRow = ref<Feedback | null>(null)
const replyForm = reactive({ status: 'processing', reply: '' })

const guides = [
  { no: '01', title: '用户管理', desc: '创建、编辑、禁用用户，调整角色与测试/尝鲜/正式分组。' },
  { no: '02', title: '文件管理', desc: '查看聊天上传文件和安装包，支持打开、复制链接与删除。' },
  { no: '03', title: '客户端管理', desc: '上传 APK / HAP / IPA，编辑版本信息，按分组推送或下线。' },
  { no: '04', title: '系统配置', desc: '修改站点信息、注册开关、反馈开关和下载提示。' },
  { no: '05', title: '测试推送', desc: '上传时选择「测试用户」，即可直接推送给测试分组验证。' }
]

function typeLabel(t: string) {
  if (t === 'bug') return '异常'
  if (t === 'feature') return '建议'
  return '其他'
}

function typeTag(t: string) {
  if (t === 'bug') return 'danger'
  if (t === 'feature') return 'warning'
  return 'info'
}

function sourceLabel(t: string, fallback = false) {
  if (t === 'api') return fallback ? '第三方服务端' : '第三方网站'
  if (t === 'web') return fallback ? '本站 Web' : 'Web 端'
  return fallback ? '客户端' : '客户端'
}

function statusLabel(s: string) {
  if (s === 'pending') return '待处理'
  if (s === 'processing') return '处理中'
  return '已完成'
}

function statusTag(s: string) {
  if (s === 'pending') return 'danger'
  if (s === 'processing') return 'warning'
  return 'success'
}

async function load(targetPage = page.value) {
  loading.value = true
  try {
    const params: Record<string, any> = { page: targetPage, size: size.value }
    if (status.value) params.status = status.value
    if (q.value.trim()) params.q = q.value.trim()
    const res = await adminApi.feedback(params)
    list.value = res.list
    total.value = res.total
    page.value = res.page
  } finally {
    loading.value = false
  }
}

function openReply(row: Feedback) {
  replyRow.value = row
  replyForm.status = row.status
  replyForm.reply = row.reply || ''
  replyVisible.value = true
}

async function saveReply() {
  if (!replyRow.value) return
  saving.value = true
  try {
    await adminApi.updateFeedback(replyRow.value.id, {
      status: replyForm.status,
      reply: replyForm.reply
    })
    ElMessage.success('已保存')
    replyVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: Feedback) {
  await ElMessageBox.confirm('确定删除这条反馈？', '删除反馈', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  await adminApi.deleteFeedback(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(() => load(1))
</script>

<style scoped>
.help-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.help-card,
.table-card {
  background: #fff;
  border-radius: 20px;
  padding: 20px;
  box-shadow: var(--mm-shadow);
}

.card-head h3,
.table-head h3 {
  margin: 0;
  font-size: 16px;
}

.card-head p,
.table-head p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #94a3b8;
}

.help-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 12px;
  margin-top: 16px;
}

.guide {
  display: flex;
  gap: 10px;
  padding: 13px;
  border: 1px solid #f1f5f9;
  border-radius: 14px;
  background: #fcfdff;
}

.guide-num {
  font-size: 11px;
  font-weight: 800;
  color: #a5b4fc;
}

.guide b {
  font-size: 12.5px;
}

.guide p {
  margin: 3px 0 0;
  font-size: 11.5px;
  line-height: 1.55;
  color: #94a3b8;
}

.help-tip {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-top: 14px;
  padding: 11px 13px;
  border-radius: 12px;
  background: #fff7ed;
  color: #9a3412;
  font-size: 11.5px;
}

.table-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}

.user-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.user-cell b {
  font-size: 12.5px;
}

.user-cell span {
  font-size: 10.5px;
  color: #94a3b8;
}

.source-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.source-cell b {
  font-size: 12px;
  color: #334155;
  word-break: break-all;
}

.source-cell span {
  font-size: 10.5px;
  color: #94a3b8;
  word-break: break-all;
}

.feedback-content p {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.55;
  color: #334155;
  white-space: pre-wrap;
}

.feedback-content span {
  display: block;
  margin-top: 4px;
  font-size: 11px;
  color: #6366f1;
}

.contact {
  font-size: 11.5px;
  color: #64748b;
  word-break: break-all;
}

.time-text {
  font-size: 11.5px;
  color: #94a3b8;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 2px;
}

.pager {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.total-text {
  font-size: 12px;
  color: #94a3b8;
}

.dialog-tip {
  margin: 0 0 8px;
  padding: 11px 13px;
  border-radius: 12px;
  background: #f8fafc;
  font-size: 12px;
  line-height: 1.6;
  color: #475569;
  white-space: pre-wrap;
}

.label {
  display: block;
  margin: 14px 0 7px;
  font-size: 12px;
  font-weight: 650;
  color: #475569;
}

@media (max-width: 768px) {
  .help-card,
  .table-card {
    padding: 14px;
  }
}
</style>
