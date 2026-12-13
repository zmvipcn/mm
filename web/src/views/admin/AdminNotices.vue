<template>
  <section class="notice-page">
    <div class="table-card">
      <div class="table-head">
        <div>
          <h3>通知消息</h3>
          <p>向本站用户推送系统消息，并可同步推送到已授权的第三方网站</p>
        </div>
        <div class="table-actions">
          <el-button :icon="Refresh" @click="load(1)">刷新</el-button>
          <el-button v-if="can('notices.create')" type="primary" :icon="Plus" @click="openCompose">新建通知</el-button>
        </div>
      </div>

      <el-table :data="list" v-loading="loading" row-key="id">
        <el-table-column label="标题" min-width="180">
          <template #default="{ row }">
            <div class="notice-title">
              <b>{{ row.title }}</b>
              <span>{{ row.content }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="本站用户" width="130">
          <template #default="{ row }">
            <el-tag effect="light" round>{{ groupLabel(row.target_group) }} · {{ row.user_count }} 人</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="第三方网站" min-width="180">
          <template #default="{ row }">
            <span v-if="row.sites" class="site-names">{{ row.sites }}</span>
            <span v-else class="muted">未推送</span>
          </template>
        </el-table-column>
        <el-table-column label="发送时间" width="165">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.created_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button v-if="can('notices.delete')" size="small" text type="danger" :icon="Delete" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <span class="total-text">共 {{ total }} 条通知</span>
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="composeVisible" title="新建通知消息" width="min(600px, 94vw)" @closed="resetForm">
      <label class="label">标题</label>
      <el-input v-model="form.title" maxlength="120" show-word-limit placeholder="例如：系统维护通知" />

      <label class="label">内容</label>
      <el-input
        v-model="form.content"
        type="textarea"
        :rows="5"
        maxlength="4000"
        show-word-limit
        placeholder="请输入要推送的消息内容"
      />

      <div class="form-row">
        <div>
          <label class="label">本站用户分组</label>
          <el-select v-model="form.target_group" style="width: 100%">
            <el-option label="全部用户" value="all" />
            <el-option label="测试用户" value="test" />
            <el-option label="尝鲜用户" value="trial" />
            <el-option label="正式用户" value="formal" />
          </el-select>
        </div>
        <div class="switch-box">
          <div>
            <b>发送给本站用户</b>
            <span>以「系统通知」会话推送到用户消息列表</span>
          </div>
          <el-switch v-model="form.send_users" />
        </div>
      </div>

      <label class="label">同步推送到第三方网站</label>
      <div v-if="noticeSites.length" class="site-picker">
        <el-checkbox-group v-model="form.site_ids">
          <el-checkbox v-for="site in noticeSites" :key="site.id" :value="site.id" border>
            {{ site.name }}<small>{{ site.domains }}</small>
          </el-checkbox>
        </el-checkbox-group>
      </div>
      <el-empty v-else :image-size="52" description="暂无获得系统消息授权的网站，请先在「网站授权」中勾选" />

      <template #footer>
        <el-button @click="composeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">发送通知</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { Notice, SiteAuth } from '../../api/types'
import { formatFullTime } from '../../utils/format'
import { can } from '../../utils/permission'

const list = ref<Notice[]>([])
const sites = ref<SiteAuth[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)
const saving = ref(false)
const composeVisible = ref(false)

const form = reactive({
  title: '',
  content: '',
  target_group: 'all',
  send_users: true,
  site_ids: [] as number[]
})

const noticeSites = computed(() => sites.value.filter((s) => s.allow_notice && s.status === 1))

function groupLabel(g: string) {
  if (g === 'test') return '测试'
  if (g === 'trial') return '尝鲜'
  if (g === 'formal') return '正式'
  return '全部'
}

async function load(p = page.value) {
  page.value = p
  loading.value = true
  try {
    const res = await adminApi.notices({ page: p, size: size.value })
    list.value = res.list
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function loadSites() {
  const res = await adminApi.sites()
  sites.value = res.list
}

function openCompose() {
  composeVisible.value = true
  if (can('sites.view')) loadSites()
}

function resetForm() {
  form.title = ''
  form.content = ''
  form.target_group = 'all'
  form.send_users = true
  form.site_ids = []
}

async function submit() {
  if (!form.title.trim()) return ElMessage.warning('请填写标题')
  if (!form.content.trim()) return ElMessage.warning('请填写内容')
  saving.value = true
  try {
    await adminApi.createNotice({
      title: form.title.trim(),
      content: form.content.trim(),
      target_group: form.target_group,
      send_users: form.send_users,
      site_ids: form.site_ids
    })
    ElMessage.success('通知已发送')
    composeVisible.value = false
    load(1)
  } finally {
    saving.value = false
  }
}

async function remove(row: Notice) {
  await ElMessageBox.confirm(`确定删除通知「${row.title}」？`, '删除通知', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  await adminApi.deleteNotice(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(() => {
  load(1)
  loadSites()
})
</script>

<style scoped>
.table-card {
  background: #fff;
  border-radius: 20px;
  padding: 20px;
  box-shadow: var(--mm-shadow);
}
.table-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}
.table-head h3 {
  margin: 0;
  font-size: 16px;
}
.table-head p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #94a3b8;
}
.table-actions {
  display: flex;
  gap: 8px;
}
.notice-title {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.notice-title span {
  color: #64748b;
  font-size: 12px;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.site-names {
  font-size: 12px;
  color: #4f46e5;
}
.muted {
  color: #94a3b8;
  font-size: 12px;
}
.time-text {
  color: #64748b;
  font-size: 12px;
}
.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 16px;
}
.total-text {
  font-size: 12px;
  color: #94a3b8;
}
.label {
  display: block;
  margin: 14px 0 6px;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}
.form-row {
  display: flex;
  gap: 16px;
  align-items: flex-end;
}
.form-row > div:first-child {
  flex: 1;
}
.switch-box {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 2px;
}
.switch-box b {
  display: block;
  font-size: 13px;
}
.switch-box span {
  display: block;
  font-size: 11px;
  color: #94a3b8;
}
.site-picker {
  max-height: 220px;
  overflow: auto;
  padding: 4px;
}
.site-picker :deep(.el-checkbox) {
  width: 100%;
  margin: 0 0 8px;
  height: auto;
  padding: 10px 12px;
}
.site-picker small {
  display: block;
  color: #94a3b8;
  font-size: 11px;
}
</style>
