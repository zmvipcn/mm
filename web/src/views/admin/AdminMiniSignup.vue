<template>
  <section>
    <div class="table-card">
      <div class="table-head">
        <div class="filters">
          <el-input
            v-model="keyword"
            placeholder="搜索活动标题 / 地点"
            :prefix-icon="Search"
            clearable
            style="width: 240px"
            @keyup.enter="load"
          />
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </div>
        <div class="table-actions">
          <el-button v-if="can('miniapps.signup.edit')" type="primary" :icon="Plus" @click="openCreate">
            新建活动
          </el-button>
        </div>
      </div>

      <el-table :data="events" v-loading="loading" row-key="id">
        <el-table-column label="活动" min-width="220">
          <template #default="{ row }">
            <div class="event-cell">
              <b>{{ row.title }}</b>
              <span class="muted">{{ row.location || '地点待定' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="时间" min-width="200">
          <template #default="{ row }">
            <span class="time-text">{{ fmtRange(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="报名人数" width="120">
          <template #default="{ row }">
            <b>{{ row.registered }}</b>
            <span class="muted"> / {{ row.capacity > 0 ? row.capacity : '不限' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" effect="light" round>
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="165">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.updated_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button v-if="can('miniapps.signup.edit')" size="small" text type="primary" :icon="Edit" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button v-if="can('miniapps.signup.view')" size="small" text type="success" :icon="User" @click="openRegistrations(row)">
                名单
              </el-button>
              <el-button v-if="can('miniapps.signup.delete')" size="small" text type="danger" :icon="Delete" @click="removeEvent(row)">
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑活动' : '新建活动'" width="560px">
      <div class="form-grid">
        <label class="form-item full">
          <span>活动标题</span>
          <el-input v-model="form.title" maxlength="120" placeholder="例如：产品交流会" />
        </label>
        <label class="form-item">
          <span>开始时间</span>
          <el-date-picker
            v-model="form.start_at"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ssZ"
            placeholder="选择开始时间"
            style="width: 100%"
          />
        </label>
        <label class="form-item">
          <span>结束时间</span>
          <el-date-picker
            v-model="form.end_at"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ssZ"
            placeholder="选择结束时间"
            style="width: 100%"
          />
        </label>
        <label class="form-item">
          <span>地点</span>
          <el-input v-model="form.location" maxlength="200" placeholder="线上会议室 / 具体地址" />
        </label>
        <label class="form-item">
          <span>人数上限（0 表示不限）</span>
          <el-input-number v-model="form.capacity" :min="0" :max="100000" style="width: 100%" />
        </label>
        <label class="form-item">
          <span>状态</span>
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="报名中" value="published" />
            <el-option label="草稿" value="draft" />
            <el-option label="已结束" value="closed" />
          </el-select>
        </label>
        <label class="form-item full">
          <span>活动说明</span>
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="2000" placeholder="活动介绍、注意事项等" />
        </label>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="regVisible" :title="`报名名单 · ${current?.title || ''}`" width="760px">
      <div class="reg-summary">
        共 <b>{{ registrations.length }}</b> 人报名
        <span v-if="current && current.capacity > 0" class="muted">（上限 {{ current.capacity }}）</span>
      </div>
      <el-table :data="registrations" v-loading="regLoading" row-key="id">
        <el-table-column prop="name" label="姓名" width="110" />
        <el-table-column prop="phone" label="手机号" width="140" />
        <el-table-column label="账号" width="150">
          <template #default="{ row }">
            <span>{{ row.nickname || row.username || '-' }}</span>
            <div class="muted">UID {{ row.uid }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="150" />
        <el-table-column label="报名时间" width="165">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.created_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button
              v-if="can('miniapps.signup.edit')"
              size="small"
              text
              type="danger"
              @click="removeRegistration(row)"
            >
              移除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="regVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Refresh, Search, User } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { MiniSignupEvent, MiniSignupRegistration } from '../../api/types'
import { can } from '../../utils/permission'
import { formatFullTime } from '../../utils/format'

const events = ref<MiniSignupEvent[]>([])
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const dialogVisible = ref(false)
const editing = ref(false)
const editingId = ref(0)

const regVisible = ref(false)
const regLoading = ref(false)
const registrations = ref<MiniSignupRegistration[]>([])
const current = ref<MiniSignupEvent | null>(null)

const emptyForm = () => ({
  title: '',
  description: '',
  location: '',
  start_at: '',
  end_at: '',
  capacity: 0,
  status: 'published' as 'published' | 'draft' | 'closed'
})

const form = reactive(emptyForm())

function statusLabel(status: string) {
  return status === 'published' ? '报名中' : status === 'draft' ? '草稿' : '已结束'
}

function statusTag(status: string) {
  return status === 'published' ? 'success' : status === 'draft' ? 'info' : 'warning'
}

function toPicker(value: string | null) {
  if (!value) return ''
  return value.replace(/\.\d+/, '')
}

function fmtTime(value: string | null) {
  if (!value) return '待定'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '待定'
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  const hh = String(date.getHours()).padStart(2, '0')
  const mi = String(date.getMinutes()).padStart(2, '0')
  return `${mm}-${dd} ${hh}:${mi}`
}

function fmtRange(row: MiniSignupEvent) {
  if (!row.start_at && !row.end_at) return '时间待定'
  return `${fmtTime(row.start_at)} ~ ${fmtTime(row.end_at)}`
}

async function load() {
  loading.value = true
  try {
    const result = await adminApi.signupEvents({ keyword: keyword.value })
    events.value = result.list || []
  } catch (e: any) {
    ElMessage.error(e?.message || '加载活动失败')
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

function openEdit(row: MiniSignupEvent) {
  editing.value = true
  editingId.value = row.id
  Object.assign(form, {
    title: row.title,
    description: row.description,
    location: row.location,
    start_at: toPicker(row.start_at),
    end_at: toPicker(row.end_at),
    capacity: row.capacity,
    status: row.status
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写活动标题')
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await adminApi.updateSignupEvent(editingId.value, { ...form })
      ElMessage.success('已更新')
    } else {
      await adminApi.createSignupEvent({ ...form })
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

async function removeEvent(row: MiniSignupEvent) {
  try {
    await ElMessageBox.confirm(`确定删除活动「${row.title}」及其报名记录？`, '删除确认', { type: 'warning' })
    await adminApi.deleteSignupEvent(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e: any) {
    if (e !== 'cancel') ElMessage.error(e?.message || '删除失败')
  }
}

async function openRegistrations(row: MiniSignupEvent) {
  current.value = row
  regVisible.value = true
  regLoading.value = true
  try {
    const result = await adminApi.signupRegistrations(row.id)
    registrations.value = result.list || []
  } catch (e: any) {
    ElMessage.error(e?.message || '加载名单失败')
  } finally {
    regLoading.value = false
  }
}

async function removeRegistration(row: MiniSignupRegistration) {
  try {
    await ElMessageBox.confirm(`确定移除「${row.name}」的报名？`, '移除确认', { type: 'warning' })
    await adminApi.deleteSignupRegistration(row.id)
    registrations.value = registrations.value.filter((item) => item.id !== row.id)
    ElMessage.success('已移除')
    load()
  } catch (e: any) {
    if (e !== 'cancel') ElMessage.error(e?.message || '操作失败')
  }
}

onMounted(load)
</script>

<style scoped>
.event-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.event-cell b {
  font-size: 13px;
}

.event-cell .muted {
  font-size: 11px;
}

.reg-summary {
  font-size: 12px;
  margin-bottom: 10px;
  color: #4b5563;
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
</style>
