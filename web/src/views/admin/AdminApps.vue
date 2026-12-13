<template>
  <section class="table-card">
    <div class="table-head">
      <div class="filters">
        <el-select v-model="filters.platform" placeholder="平台" clearable style="width: 120px">
          <el-option label="Android" value="android" />
          <el-option label="Android 管理端" value="android-admin" />
          <el-option label="HarmonyOS" value="harmony" />
          <el-option label="HarmonyOS 管理端" value="harmony-admin" />
          <el-option label="iOS" value="ios" />
        </el-select>
        <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="草稿" value="draft" />
          <el-option label="已推送" value="published" />
          <el-option label="已下线" value="offline" />
        </el-select>
        <el-input
          v-model="filters.q"
          placeholder="搜索版本 / 更新说明"
          :prefix-icon="Search"
          clearable
          style="width: 220px"
          @keyup.enter="load(1)"
        />
        <el-button type="primary" :icon="Search" @click="load(1)">查询</el-button>
        <el-button :icon="Refresh" @click="resetFilters">重置</el-button>
      </div>
      <div class="table-actions">
        <el-button v-if="can('apps.upload')" type="primary" :icon="UploadFilled" @click="openUpload">上传客户端</el-button>
      </div>
    </div>

    <el-table :data="apps" v-loading="loading" row-key="id">
      <el-table-column label="平台" width="105">
        <template #default="{ row }">
          <el-tag :type="platformTag(row.platform)" effect="light" round>
            {{ platformLabel(row.platform) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="版本" width="150">
        <template #default="{ row }">
          <div class="version-cell">
            <b>v{{ row.version }}</b>
            <span>build {{ row.build }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="安装包" min-width="210">
        <template #default="{ row }">
          <div class="package-cell">
            <b class="ellipsis">{{ row.file_name }}</b>
            <span>{{ formatSize(row.file_size) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="推送分组" width="115">
        <template #default="{ row }">
          <el-tag :type="targetTag(row.target_group)" effect="plain" round>
            {{ targetLabel(row.target_group) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="推送去向（单选）" width="135">
        <template #default="{ row }">
          <el-tag v-if="row.target_site" effect="plain" round>{{ siteName(row.target_site) }}</el-tag>
          <span v-else class="muted">本站</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="105">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)" effect="light" round>
            {{ statusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下载" prop="downloads" width="80" />
      <el-table-column label="推送时间" width="160">
        <template #default="{ row }">
          <span class="time-text">{{ row.published_at ? formatFullTime(row.published_at) : '未推送' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="270" fixed="right">
        <template #default="{ row }">
          <div class="row-actions">
            <el-button v-if="can('apps.edit')" size="small" text type="primary" :icon="Edit" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button v-if="can('apps.publish')" size="small" text type="success" :icon="Promotion" @click="openPush(row)">
              推送
            </el-button>
            <el-button
              v-if="row.status === 'published'"
              size="small"
              text
              :icon="Download"
              @click="openDownload(row)"
            >
              下载
            </el-button>
            <el-button
              v-if="row.status === 'published' && can('apps.offline')"
              size="small"
              text
              type="warning"
              :icon="Remove"
              @click="offline(row)"
            >
              下线
            </el-button>
            <el-button v-if="can('apps.delete')" size="small" text type="danger" :icon="Delete" @click="remove(row)">
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <span class="total-text">共 {{ total }} 个客户端版本</span>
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

  <el-dialog v-model="uploadVisible" title="上传客户端" width="min(560px, 94vw)" @closed="resetUpload">
    <div class="form-grid">
      <div>
        <label class="label">平台</label>
        <el-select v-model="uploadForm.platform" style="width: 100%">
          <el-option label="Android" value="android" />
          <el-option label="Android 管理端" value="android-admin" />
          <el-option label="HarmonyOS" value="harmony" />
          <el-option label="HarmonyOS 管理端" value="harmony-admin" />
          <el-option label="iOS" value="ios" />
        </el-select>
      </div>
      <div>
        <label class="label">版本号</label>
        <el-input v-model="uploadForm.version" placeholder="如 1.0.1" />
      </div>
      <div>
        <label class="label">构建号</label>
        <el-input-number v-model="uploadForm.build" :min="0" style="width: 100%" />
      </div>
      <div>
        <label class="label">推送分组</label>
        <el-select v-model="uploadForm.target_group" style="width: 100%">
          <el-option label="测试用户" value="test" />
          <el-option label="尝鲜用户" value="trial" />
          <el-option label="正式用户" value="formal" />
          <el-option label="全部用户" value="all" />
        </el-select>
      </div>
    </div>

    <label class="label">推送去向（单选）</label>
    <el-select v-model="uploadForm.target_site" style="width: 100%">
      <el-option label="仅本站（APP 内更新）" :value="0" />
      <el-option v-for="s in appSites" :key="s.id" :label="s.name + ' · ' + s.domains" :value="s.id" />
    </el-select>

    <label class="label">更新说明</label>
    <el-input
      v-model="uploadForm.changelog"
      type="textarea"
      :rows="3"
      maxlength="2000"
      show-word-limit
      placeholder="本次更新内容"
    />

    <div class="switch-row">
      <div>
        <b>强制更新</b>
        <span>客户端必须更新后才能继续使用</span>
      </div>
      <el-switch v-model="uploadForm.force_update" />
    </div>
    <div class="switch-row">
      <div>
        <b>上传后立即推送</b>
        <span>测试用户选择「测试用户」后可直接收到版本</span>
      </div>
      <el-switch v-model="uploadForm.push_now" />
    </div>

    <label class="label">安装包</label>
    <el-upload
      ref="uploadRef"
      drag
      :auto-upload="false"
      :limit="1"
      :accept="acceptExt"
      :on-change="onFileChange"
      :on-remove="onFileRemove"
    >
      <el-icon class="upload-icon"><UploadFilled /></el-icon>
      <div class="el-upload__text">拖拽安装包到此处，或<em>点击选择</em></div>
      <template #tip>
        <div class="upload-tip">支持 {{ acceptExt }}，最大 300MB</div>
      </template>
    </el-upload>

    <el-progress
      v-if="uploading"
      :percentage="progress"
      :stroke-width="8"
      style="margin-top: 14px"
    />

    <template #footer>
      <el-button @click="uploadVisible = false">取消</el-button>
      <el-button type="primary" :loading="uploading" @click="submitUpload">
        {{ uploadForm.push_now ? '上传并推送' : '上传保存' }}
      </el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="editVisible" title="编辑客户端版本" width="min(520px, 94vw)">
    <div class="form-grid">
      <div>
        <label class="label">版本号</label>
        <el-input v-model="editForm.version" />
      </div>
      <div>
        <label class="label">构建号</label>
        <el-input-number v-model="editForm.build" :min="0" style="width: 100%" />
      </div>
      <div>
        <label class="label">推送分组</label>
        <el-select v-model="editForm.target_group" style="width: 100%">
          <el-option label="测试用户" value="test" />
          <el-option label="尝鲜用户" value="trial" />
          <el-option label="正式用户" value="formal" />
          <el-option label="全部用户" value="all" />
        </el-select>
      </div>
      <div>
        <label class="label">推送去向（单选）</label>
        <el-select v-model="editForm.target_site" style="width: 100%">
          <el-option label="仅本站（APP 内更新）" :value="0" />
          <el-option v-for="s in appSites" :key="s.id" :label="s.name + ' · ' + s.domains" :value="s.id" />
        </el-select>
      </div>
      <div>
        <label class="label">状态</label>
        <el-select v-model="editForm.status" style="width: 100%">
          <el-option label="草稿" value="draft" />
          <el-option label="已推送" value="published" />
          <el-option label="已下线" value="offline" />
        </el-select>
      </div>
    </div>
    <label class="label">更新说明</label>
    <el-input v-model="editForm.changelog" type="textarea" :rows="4" maxlength="2000" show-word-limit />
    <div class="switch-row">
      <div>
        <b>强制更新</b>
        <span>客户端必须更新后才能继续使用</span>
      </div>
      <el-switch v-model="editForm.force_update" />
    </div>
    <template #footer>
      <el-button @click="editVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="pushVisible" title="推送客户端版本" width="min(440px, 94vw)">
    <p class="dialog-tip">
      正在推送 <b>{{ pushRow?.file_name }}</b>（v{{ pushRow?.version }}）。推送去向为单选：仅本站，或某一个合作网站，不会同时推送到所有网站。
    </p>
    <label class="label">目标分组</label>
    <el-select v-model="pushTarget" style="width: 100%">
      <el-option label="测试用户（直接推送）" value="test" />
      <el-option label="尝鲜用户" value="trial" />
      <el-option label="正式用户" value="formal" />
      <el-option label="全部用户" value="all" />
    </el-select>
    <label class="label">推送去向（单选）</label>
    <el-select v-model="pushSite" style="width: 100%">
      <el-option label="仅本站（APP 内更新）" :value="0" />
      <el-option v-for="s in appSites" :key="s.id" :label="s.name + ' · ' + s.domains" :value="s.id" />
    </el-select>
    <template #footer>
      <el-button @click="pushVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="confirmPush">确认推送</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Delete,
  Download,
  Edit,
  Promotion,
  Refresh,
  Remove,
  Search,
  UploadFilled
} from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { AppRelease, SiteAuth } from '../../api/types'
import { formatFullTime } from '../../utils/format'
import { can } from '../../utils/permission'

const apps = ref<AppRelease[]>([])
const appSites = ref<SiteAuth[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)
const saving = ref(false)
const uploading = ref(false)
const progress = ref(0)

const filters = reactive({ platform: '', status: '', q: '' })

const uploadVisible = ref(false)
const uploadRef = ref<any>(null)
const selectedFile = ref<File | null>(null)
const uploadForm = reactive({
  platform: 'android',
  version: '',
  build: 1,
  target_group: 'test',
  target_site: 0,
  changelog: '',
  force_update: false,
  push_now: true
})

const editVisible = ref(false)
const editForm = reactive({
  id: 0,
  version: '',
  build: 0,
  target_group: 'test',
  target_site: 0,
  status: 'draft',
  changelog: '',
  force_update: false
})

const pushVisible = ref(false)
const pushRow = ref<AppRelease | null>(null)
const pushTarget = ref('test')
const pushSite = ref(0)

const acceptExt = computed(() => {
  if (uploadForm.platform === 'android' || uploadForm.platform === 'android-admin') return '.apk'
  if (uploadForm.platform === 'harmony' || uploadForm.platform === 'harmony-admin') return '.hap,.zip'
  return '.ipa,.zip'
})

function platformLabel(p: string) {
  if (p === 'android') return 'Android'
  if (p === 'android-admin') return 'Android 管理端'
  if (p === 'harmony') return 'HarmonyOS'
  if (p === 'harmony-admin') return 'HarmonyOS 管理端'
  return 'iOS'
}

function platformTag(p: string) {
  if (p === 'android') return 'success'
  if (p === 'android-admin') return 'danger'
  if (p === 'harmony') return 'warning'
  if (p === 'harmony-admin') return 'primary'
  return 'info'
}

function targetLabel(g: string) {
  if (g === 'test') return '测试'
  if (g === 'trial') return '尝鲜'
  if (g === 'formal') return '正式'
  return '全部'
}

function targetTag(g: string) {
  if (g === 'test') return 'info'
  if (g === 'trial') return 'warning'
  if (g === 'formal') return 'success'
  return 'primary'
}

function statusLabel(s: string) {
  if (s === 'draft') return '草稿'
  if (s === 'published') return '已推送'
  return '已下线'
}

function statusTag(s: string) {
  if (s === 'draft') return 'info'
  if (s === 'published') return 'success'
  return 'warning'
}

function formatSize(size: number) {
  if (!size) return '0 B'
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(0)} KB`
  if (size < 1024 * 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  return `${(size / 1024 / 1024 / 1024).toFixed(2)} GB`
}

async function load(targetPage = page.value) {
  loading.value = true
  try {
    const params: Record<string, any> = { page: targetPage, size: size.value }
    if (filters.platform) params.platform = filters.platform
    if (filters.status) params.status = filters.status
    if (filters.q.trim()) params.q = filters.q.trim()
    const res = await adminApi.apps(params)
    apps.value = res.list
    total.value = res.total
    page.value = res.page
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.platform = ''
  filters.status = ''
  filters.q = ''
  load(1)
}

function openUpload() {
  resetUpload()
  uploadVisible.value = true
}

function resetUpload() {
  uploadForm.platform = 'android'
  uploadForm.version = ''
  uploadForm.build = 1
  uploadForm.target_group = 'test'
  uploadForm.target_site = 0
  uploadForm.changelog = ''
  uploadForm.force_update = false
  uploadForm.push_now = true
  selectedFile.value = null
  progress.value = 0
  uploadRef.value?.clearFiles?.()
}

function onFileChange(file: any) {
  selectedFile.value = file.raw || null
  if (!uploadForm.version && file.name) {
    const m = String(file.name).match(/(\d+\.\d+(?:\.\d+)?)/)
    if (m) uploadForm.version = m[1]
  }
}

function onFileRemove() {
  selectedFile.value = null
}

async function submitUpload() {
  if (!uploadForm.version.trim()) {
    ElMessage.warning('请填写版本号')
    return
  }
  if (!selectedFile.value) {
    ElMessage.warning('请选择安装包')
    return
  }
  uploading.value = true
  progress.value = 0
  try {
    const form = new FormData()
    form.append('platform', uploadForm.platform)
    form.append('version', uploadForm.version.trim())
    form.append('build', String(uploadForm.build))
    form.append('target_group', uploadForm.target_group)
    form.append('target_site', String(uploadForm.target_site))
    form.append('changelog', uploadForm.changelog.trim())
    form.append('force_update', uploadForm.force_update ? '1' : '0')
    form.append('file', selectedFile.value)
    const created = await adminApi.uploadApp(form, (p) => {
      progress.value = p
    })
    if (uploadForm.push_now) {
      await adminApi.pushApp(created.id, uploadForm.target_group, uploadForm.target_site)
      ElMessage.success('已上传并推送')
    } else {
      ElMessage.success('已上传，当前为草稿')
    }
    uploadVisible.value = false
    load(1)
  } finally {
    uploading.value = false
  }
}

function openEdit(row: AppRelease) {
  editForm.id = row.id
  editForm.version = row.version
  editForm.build = row.build
  editForm.target_group = row.target_group
  editForm.target_site = row.target_site || 0
  editForm.status = row.status
  editForm.changelog = row.changelog
  editForm.force_update = row.force_update
  editVisible.value = true
}

async function saveEdit() {
  saving.value = true
  try {
    await adminApi.updateApp(editForm.id, {
      version: editForm.version,
      build: editForm.build,
      target_group: editForm.target_group,
      target_site: editForm.target_site,
      status: editForm.status,
      changelog: editForm.changelog,
      force_update: editForm.force_update
    })
    ElMessage.success('已保存')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openPush(row: AppRelease) {
  pushRow.value = row
  pushTarget.value = row.target_group
  pushSite.value = row.target_site || 0
  pushVisible.value = true
}

async function confirmPush() {
  if (!pushRow.value) return
  saving.value = true
  try {
    await adminApi.pushApp(pushRow.value.id, pushTarget.value, pushSite.value)
    ElMessage.success('推送成功')
    pushVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function offline(row: AppRelease) {
  await ElMessageBox.confirm(`确定下线客户端版本 v${row.version}？下线后客户端将不再收到该版本。`, '下线版本', {
    type: 'warning',
    confirmButtonText: '下线',
    cancelButtonText: '取消'
  })
  await adminApi.offlineApp(row.id)
  ElMessage.success('已下线')
  load()
}

function openDownload(row: AppRelease) {
  window.open(`/api/app/download/${row.id}`, '_blank', 'noopener')
}

async function remove(row: AppRelease) {
  await ElMessageBox.confirm(
    `确定删除客户端版本 v${row.version}？安装包文件也会一并删除。`,
    '删除版本',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
  await adminApi.deleteApp(row.id)
  ElMessage.success('已删除')
  load()
}

function siteName(id: number) {
  return appSites.value.find((s) => s.id === id)?.name || `网站 #${id}`
}

async function loadSites() {
  if (!can('sites.view')) return
  const res = await adminApi.sites()
  appSites.value = res.list
}

onMounted(() => {
  load(1)
  loadSites()
})
</script>

<style scoped>
.muted {
  font-size: 12px;
  color: #94a3b8;
}
.table-card {
  background: #fff;
  border-radius: 20px;
  padding: 20px;
  box-shadow: var(--mm-shadow);
}

.table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.filters,
.table-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}

.version-cell,
.package-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.version-cell b,
.package-cell b {
  font-size: 13px;
}

.version-cell span,
.package-cell span {
  font-size: 11px;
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

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 14px;
}

.label {
  display: block;
  margin: 14px 0 7px;
  font-size: 12px;
  font-weight: 650;
  color: #475569;
}

.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 0;
  border-bottom: 1px solid #f1f5f9;
}

.switch-row div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.switch-row b {
  font-size: 12.5px;
}

.switch-row span {
  font-size: 11px;
  color: #94a3b8;
}

.upload-icon {
  font-size: 42px;
  color: #a5b4fc;
  margin-bottom: 6px;
}

.upload-tip {
  font-size: 11px;
  color: #94a3b8;
  margin-top: 4px;
}

.dialog-tip {
  margin: 0 0 6px;
  font-size: 12.5px;
  line-height: 1.65;
  color: #64748b;
}

.time-text {
  font-size: 11.5px;
  color: #94a3b8;
}

.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 768px) {
  .table-card {
    padding: 14px;
  }
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
