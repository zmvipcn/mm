<template>
  <section class="subscription-page">
    <div class="table-card">
      <div class="table-head">
        <div>
          <h3>订阅号</h3>
          <p>系统订阅号由「系统消息」自动接入且不可删除；新建订阅号属于普通订阅号</p>
        </div>
        <div class="table-actions">
          <el-button :icon="Refresh" @click="load">刷新</el-button>
          <el-button v-if="can('subscriptions.create')" type="primary" :icon="Plus" @click="openCreate">新建普通订阅号</el-button>
        </div>
      </div>

      <div class="type-filter">
        <el-radio-group v-model="typeFilter" size="small">
          <el-radio-button value="all">全部 {{ list.length }}</el-radio-button>
          <el-radio-button value="system">系统订阅号 {{ systemCount }}</el-radio-button>
          <el-radio-button value="custom">普通订阅号 {{ customCount }}</el-radio-button>
        </el-radio-group>
      </div>

      <el-table :data="filteredList" v-loading="loading" row-key="id">
        <el-table-column label="订阅号" min-width="220">
          <template #default="{ row }">
            <div class="sub-cell">
              <AppAvatar :src="row.avatar" :text="row.avatar_text" :name="row.name" :uid="row.id" :size="42" :radius="14" />
              <div>
                <b>{{ row.name }}</b>
                <span>{{ row.description || '暂无简介' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="row.type === 'system' ? 'warning' : 'primary'" effect="light" round>
              {{ row.type === 'system' ? '系统订阅号' : '普通订阅号' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="模块" width="90">
          <template #default="{ row }">
            <span class="muted">{{ row.module_count }} 个</span>
          </template>
        </el-table-column>
        <el-table-column label="覆盖用户" width="100">
          <template #default="{ row }">
            <span class="muted">{{ row.user_count }} 人</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              :disabled="!can('subscriptions.edit')"
              @change="(v: boolean) => toggleStatus(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="165">
          <template #default="{ row }">
            <span class="time-text">{{ formatFullTime(row.updated_at) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button
                v-if="can(['subscriptions.edit', 'subscriptions.modules'])"
                size="small"
                text
                type="primary"
                :icon="Setting"
                @click="openManage(row)"
              >
                管理
              </el-button>
              <el-button v-if="can('subscriptions.edit')" size="small" text :icon="Edit" @click="openEdit(row)">编辑</el-button>
              <el-button
                v-if="can('subscriptions.delete')"
                size="small"
                text
                type="danger"
                :icon="Delete"
                :disabled="row.type === 'system'"
                :title="row.type === 'system' ? '系统订阅号不可删除' : ''"
                @click="remove(row)"
              >
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div class="total-text">共 {{ filteredList.length }} 个订阅号</div>
    </div>

    <el-dialog v-model="createVisible" title="新建普通订阅号" width="min(520px, 94vw)" @closed="resetCreate">
      <p class="dialog-hint">新建订阅号类型为普通订阅号，可随时删除。</p>
      <label class="label">名称</label>
      <el-input v-model="createForm.name" maxlength="64" show-word-limit placeholder="例如：产品更新" />
      <label class="label">简介</label>
      <el-input
        v-model="createForm.description"
        type="textarea"
        :rows="3"
        maxlength="512"
        show-word-limit
        placeholder="展示在订阅号资料页和聊天窗口"
      />
      <label class="label">头像</label>
      <div class="avatar-row">
        <AppAvatar :src="createForm.avatar" :text="createForm.avatar_text" :name="createForm.name" :uid="0" :size="44" :radius="14" />
        <el-input v-model="createForm.avatar" placeholder="图片地址，可上传" />
        <el-upload action="#" :show-file-list="false" :http-request="uploadCreateAvatar">
          <el-button :icon="Upload">上传</el-button>
        </el-upload>
      </div>
      <label class="label">文字头像（可选，无图片时显示）</label>
      <el-input
        v-model="createForm.avatar_text"
        maxlength="9"
        show-word-limit
        placeholder="最多 9 个字符，如：产品更新"
      />
      <p class="hint">3 字以内一排，4-6 字两排，7-9 字三排；每排自动均分并缩放。</p>
      <div class="status-row">
        <div>
          <b>启用订阅号</b>
          <span>启用后自动出现在全部用户的聊天列表</span>
        </div>
        <el-switch v-model="createForm.enabled" />
      </div>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="create">创建</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="manageVisible" size="min(720px, 96vw)" :title="current?.name || '订阅号管理'">
      <div v-if="current" class="manage-body" v-loading="detailLoading">
        <div class="manage-head">
          <AppAvatar
            :src="editForm.avatar"
            :text="editForm.avatar_text"
            :name="editForm.name"
            :uid="current.id"
            :size="58"
            :radius="18"
          />
          <div class="manage-meta">
            <b>{{ editForm.name }}</b>
            <span>ID {{ current.id }} · {{ current.type === 'system' ? '系统订阅号（不可删除）' : '普通订阅号' }}</span>
          </div>
          <el-button v-if="can('subscriptions.push')" type="primary" :icon="Promotion" @click="pushVisible = true">推送消息</el-button>
        </div>

        <div v-if="current.type === 'system' && can('system_messages.view')" class="manage-section">
          <AdminSystemMessages :account-id="current.id" />
        </div>

        <div class="manage-section">
          <div class="section-title">基础信息</div>
          <label class="label">名称</label>
          <el-input v-model="editForm.name" maxlength="64" show-word-limit />
          <label class="label">简介</label>
          <el-input v-model="editForm.description" type="textarea" :rows="2" maxlength="512" show-word-limit />
          <label class="label">头像</label>
          <div class="avatar-row">
            <el-input v-model="editForm.avatar" placeholder="图片地址，可上传" />
            <el-upload action="#" :show-file-list="false" :http-request="uploadEditAvatar">
              <el-button :icon="Upload">上传</el-button>
            </el-upload>
          </div>
          <label class="label">文字头像（可选，无图片时显示）</label>
          <el-input
            v-model="editForm.avatar_text"
            maxlength="9"
            show-word-limit
            placeholder="最多 9 个字符，如：产品更新"
          />
          <p class="hint">3 字以内一排，4-6 字两排，7-9 字三排；每排自动均分并缩放。</p>
          <div class="status-row">
            <div>
              <b>启用订阅号</b>
              <span>关闭后不再出现在用户聊天列表</span>
            </div>
            <el-switch v-model="editForm.enabled" />
          </div>
          <div class="section-actions">
            <el-button v-if="can('subscriptions.edit')" type="primary" :loading="saving" @click="saveMeta">保存基础信息</el-button>
          </div>
        </div>

        <div class="manage-section">
          <div class="section-title">
            <span>聊天窗口模块</span>
            <el-button v-if="can('subscriptions.modules')" size="small" type="primary" plain :icon="Plus" @click="addModule">
              添加模块
            </el-button>
          </div>
          <p class="hint">模块按顺序展示在 APP 订阅号聊天窗口顶部，可自由增删、排序和停用。</p>
          <el-empty v-if="!modules.length" :image-size="48" description="还没有模块" />
          <div v-for="(m, index) in modules" :key="m.key" class="module-card">
            <div class="module-head">
              <el-select v-model="m.type" style="width: 132px">
                <el-option v-for="t in moduleTypes" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
              <el-input v-model="m.title" placeholder="模块标题" maxlength="128" class="module-title" />
              <el-switch v-model="m.enabledBool" />
              <el-button text :icon="ArrowUp" :disabled="index === 0" @click="moveModule(index, -1)" />
              <el-button
                text
                :icon="ArrowDown"
                :disabled="index === modules.length - 1"
                @click="moveModule(index, 1)"
              />
              <el-button text type="danger" :icon="Delete" @click="modules.splice(index, 1)" />
            </div>
            <el-input
              v-if="m.type === 'banner'"
              v-model="m.image"
              placeholder="封面图片地址"
              class="module-field"
            />
            <el-input
              v-if="m.type === 'banner' || m.type === 'button'"
              v-model="m.link"
              placeholder="点击跳转链接，可留空"
              class="module-field"
            />
            <el-input
              v-model="m.content"
              type="textarea"
              :rows="m.type === 'notice' || m.type === 'rich_text' ? 4 : 2"
              :placeholder="m.type === 'button' ? '按钮下方说明，可留空' : '显示内容'"
              class="module-field"
            />
            <template v-if="m.type === 'links'">
              <div class="links-editor">
                <div v-for="(item, i) in m.items" :key="i" class="link-row">
                  <el-input v-model="item.title" placeholder="标题" />
                  <el-input v-model="item.url" placeholder="链接" />
                  <el-input v-model="item.desc" placeholder="说明（可选）" />
                  <el-button text type="danger" :icon="Delete" @click="m.items.splice(i, 1)" />
                </div>
                <el-button size="small" plain :icon="Plus" @click="m.items.push({ title: '', url: '', desc: '' })">
                  添加链接
                </el-button>
              </div>
            </template>
          </div>
          <div class="section-actions">
            <el-button v-if="can('subscriptions.modules')" type="primary" :loading="saving" @click="saveModules">保存聊天窗口</el-button>
          </div>
        </div>

        <div class="manage-section">
          <div class="section-title">
            <span>底部自定义菜单</span>
            <el-button
              size="small"
              type="primary"
              plain
              :icon="Plus"
              :disabled="menus.length >= 3"
              @click="addMenu"
            >
              添加主菜单
            </el-button>
          </div>
          <p class="hint">
            显示在订阅号聊天窗口底部，最多 3 个主菜单；每个主菜单最多 5 个子菜单。有子菜单时点击展开，无子菜单时点击执行动作。
          </p>
          <el-empty v-if="!menus.length" :image-size="48" description="还没有底部菜单" />
          <div v-for="(menu, mi) in menus" :key="menu.key" class="menu-card">
            <div class="menu-head">
              <el-input
                v-model="menu.title"
                placeholder="主菜单名称"
                maxlength="32"
                show-word-limit
                class="menu-title"
              />
              <el-button text :icon="ArrowUp" :disabled="mi === 0" @click="moveMenu(mi, -1)" />
              <el-button
                text
                :icon="ArrowDown"
                :disabled="mi === menus.length - 1"
                @click="moveMenu(mi, 1)"
              />
              <el-button text type="danger" :icon="Delete" @click="menus.splice(mi, 1)" />
            </div>

            <template v-if="menu.children.length === 0">
              <div class="menu-action-row">
                <el-select v-model="menu.type" style="width: 120px">
                  <el-option label="打开链接" value="link" />
                  <el-option label="展示文本" value="text" />
                </el-select>
                <el-input
                  v-if="menu.type === 'link'"
                  v-model="menu.value"
                  placeholder="点击后跳转的链接"
                />
                <el-input
                  v-else
                  v-model="menu.value"
                  type="textarea"
                  :rows="2"
                  placeholder="点击后展示的文本内容"
                />
              </div>
              <div class="menu-child-add">
                <el-button size="small" plain :icon="Plus" @click="addChild(menu)">
                  添加子菜单（设为二级菜单）
                </el-button>
              </div>
            </template>

            <template v-else>
              <div v-for="(child, ci) in menu.children" :key="ci" class="menu-child">
                <div class="menu-child-head">
                  <el-input v-model="child.title" placeholder="子菜单名称" maxlength="32" />
                  <el-button text :icon="ArrowUp" :disabled="ci === 0" @click="moveChild(menu, ci, -1)" />
                  <el-button
                    text
                    :icon="ArrowDown"
                    :disabled="ci === menu.children.length - 1"
                    @click="moveChild(menu, ci, 1)"
                  />
                  <el-button text type="danger" :icon="Delete" @click="menu.children.splice(ci, 1)" />
                </div>
                <div class="menu-action-row">
                  <el-select v-model="child.type" style="width: 120px">
                    <el-option label="打开链接" value="link" />
                    <el-option label="展示文本" value="text" />
                  </el-select>
                  <el-input
                    v-if="child.type === 'link'"
                    v-model="child.value"
                    placeholder="点击后跳转的链接"
                  />
                  <el-input
                    v-else
                    v-model="child.value"
                    type="textarea"
                    :rows="2"
                    placeholder="点击后展示的文本内容"
                  />
                </div>
              </div>
              <div class="menu-child-add">
                <el-button
                  size="small"
                  plain
                  :icon="Plus"
                  :disabled="menu.children.length >= 5"
                  @click="addChild(menu)"
                >
                  添加子菜单（{{ menu.children.length }}/5）
                </el-button>
              </div>
            </template>
          </div>
          <div class="section-actions">
            <el-button v-if="can('subscriptions.modules')" type="primary" :loading="saving" @click="saveMenus">保存底部菜单</el-button>
          </div>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="pushVisible" title="推送订阅号消息" width="min(520px, 94vw)" @closed="resetPush">
      <label class="label">标题（可选）</label>
      <el-input v-model="pushForm.title" maxlength="120" show-word-limit placeholder="例如：本周更新" />
      <label class="label">内容</label>
      <el-input
        v-model="pushForm.content"
        type="textarea"
        :rows="5"
        maxlength="4000"
        show-word-limit
        placeholder="推送到所有用户的该订阅号会话"
      />
      <template #footer>
        <el-button @click="pushVisible = false">取消</el-button>
        <el-button type="primary" :loading="pushing" @click="push">立即推送</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
  ArrowUp,
  Delete,
  Edit,
  Plus,
  Promotion,
  Refresh,
  Setting,
  Upload
} from '@element-plus/icons-vue'
import { adminApi, uploadApi } from '../../api'
import type { SubscriptionAccount, SubscriptionMenuItem, SubscriptionModule } from '../../api/types'
import { formatFullTime } from '../../utils/format'
import { can } from '../../utils/permission'
import AppAvatar from '../../components/AppAvatar.vue'
import AdminSystemMessages from './AdminSystemMessages.vue'

interface ModuleDraft extends SubscriptionModule {
  key: string
  enabledBool: boolean
  items: Array<{ title: string; url: string; desc: string }>
}

interface MenuChildDraft {
  title: string
  type: 'link' | 'text'
  value: string
}

interface MenuDraft {
  key: string
  title: string
  type: 'link' | 'text'
  value: string
  children: MenuChildDraft[]
}

const list = ref<SubscriptionAccount[]>([])
const typeFilter = ref<'all' | 'system' | 'custom'>('all')
const loading = ref(false)
const saving = ref(false)
const pushing = ref(false)
const detailLoading = ref(false)
const createVisible = ref(false)
const manageVisible = ref(false)
const pushVisible = ref(false)
const current = ref<SubscriptionAccount | null>(null)

const moduleTypes = [
  { label: '图文横幅', value: 'banner' },
  { label: '公告文本', value: 'notice' },
  { label: '富文本', value: 'rich_text' },
  { label: '链接列表', value: 'links' },
  { label: '按钮', value: 'button' }
]

const createForm = reactive({
  name: '',
  description: '',
  avatar: '',
  avatar_text: '',
  enabled: true
})

const editForm = reactive({
  name: '',
  description: '',
  avatar: '',
  avatar_text: '',
  enabled: true
})

const modules = ref<ModuleDraft[]>([])
const menus = ref<MenuDraft[]>([])
const pushForm = reactive({ title: '', content: '' })

const systemCount = computed(() => list.value.filter((item) => item.type === 'system').length)
const customCount = computed(() => list.value.filter((item) => item.type !== 'system').length)
const filteredList = computed(() => {
  if (typeFilter.value === 'system') return list.value.filter((item) => item.type === 'system')
  if (typeFilter.value === 'custom') return list.value.filter((item) => item.type !== 'system')
  return list.value
})

function parseItems(raw: any): Array<{ title: string; url: string; desc: string }> {
  if (Array.isArray(raw)) {
    return raw.map((item) => ({
      title: String(item?.title || ''),
      url: String(item?.url || item?.link || ''),
      desc: String(item?.desc || '')
    }))
  }
  return []
}

function toDraft(m: SubscriptionModule): ModuleDraft {
  return {
    ...m,
    key: `${m.id || 0}-${Math.random().toString(36).slice(2)}`,
    enabledBool: m.enabled !== 0,
    items: parseItems(m.items)
  }
}

async function load() {
  loading.value = true
  try {
    const res = await adminApi.subscriptions()
    list.value = res.list
  } finally {
    loading.value = false
  }
}

function openCreate() {
  createForm.name = ''
  createForm.description = ''
  createForm.avatar = ''
  createForm.avatar_text = ''
  createForm.enabled = true
  createVisible.value = true
}

function resetCreate() {
  createForm.name = ''
  createForm.description = ''
  createForm.avatar = ''
  createForm.avatar_text = ''
}

async function uploadCreateAvatar(options: any) {
  const res = await uploadApi.upload(options.file)
  createForm.avatar = res.url
  ElMessage.success('头像已上传')
}

async function uploadEditAvatar(options: any) {
  const res = await uploadApi.upload(options.file)
  editForm.avatar = res.url
  ElMessage.success('头像已上传')
}

async function create() {
  if (!createForm.name.trim()) {
    ElMessage.warning('请输入订阅号名称')
    return
  }
  saving.value = true
  try {
    await adminApi.createSubscription({
      name: createForm.name.trim(),
      description: createForm.description.trim(),
      avatar: createForm.avatar,
      avatar_text: createForm.avatar_text.trim(),
      status: createForm.enabled ? 1 : 0
    })
    ElMessage.success('订阅号已创建')
    createVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function applyForm(row: SubscriptionAccount) {
  editForm.name = row.name
  editForm.description = row.description
  editForm.avatar = row.avatar
  editForm.avatar_text = row.avatar_text || ''
  editForm.enabled = row.status === 1
}

function openEdit(row: SubscriptionAccount) {
  openManage(row)
}

async function openManage(row: SubscriptionAccount) {
  current.value = row
  manageVisible.value = true
  detailLoading.value = true
  try {
    const detail = await adminApi.subscription(row.id)
    current.value = detail
    applyForm(detail)
    modules.value = (detail.modules || []).map(toDraft)
    menus.value = (detail.menus || []).map(toMenuDraft)
  } finally {
    detailLoading.value = false
  }
}

function toMenuDraft(menu: SubscriptionMenuItem): MenuDraft {
  return {
    key: `menu-${Math.random().toString(36).slice(2)}`,
    title: menu.title || '',
    type: menu.type === 'text' ? 'text' : 'link',
    value: menu.value || '',
    children: (menu.children || []).map((child) => ({
      title: child.title || '',
      type: child.type === 'text' ? 'text' : 'link',
      value: child.value || ''
    }))
  }
}

function menuPayload(): SubscriptionMenuItem[] {
  return menus.value.map((menu) => {
    const children = menu.children.map((child) => ({
      title: child.title.trim(),
      type: child.type,
      value: child.value.trim()
    }))
    if (children.length > 0) {
      return { title: menu.title.trim(), children }
    }
    return {
      title: menu.title.trim(),
      type: menu.type,
      value: menu.value.trim(),
      children: []
    }
  })
}

function validateMenus(): boolean {
  if (menus.value.length > 3) {
    ElMessage.warning('最多 3 个主菜单')
    return false
  }
  for (const menu of menus.value) {
    if (!menu.title.trim()) {
      ElMessage.warning('请填写主菜单名称')
      return false
    }
    if (menu.children.length > 5) {
      ElMessage.warning('每个主菜单最多 5 个子菜单')
      return false
    }
    if (menu.children.length === 0) {
      if (menu.type === 'link' && !menu.value.trim()) {
        ElMessage.warning(`主菜单「${menu.title}」缺少跳转链接`)
        return false
      }
    } else {
      for (const child of menu.children) {
        if (!child.title.trim()) {
          ElMessage.warning('请填写子菜单名称')
          return false
        }
        if (child.type === 'link' && !child.value.trim()) {
          ElMessage.warning(`子菜单「${child.title}」缺少跳转链接`)
          return false
        }
      }
    }
  }
  return true
}

function metaPayload() {
  return {
    name: editForm.name.trim(),
    description: editForm.description.trim(),
    avatar: editForm.avatar,
    avatar_text: editForm.avatar_text.trim(),
    status: editForm.enabled ? 1 : 0,
    menus: menuPayload()
  }
}

async function saveMeta() {
  if (!current.value) return
  if (!editForm.name.trim()) {
    ElMessage.warning('请输入订阅号名称')
    return
  }
  if (!validateMenus()) return
  saving.value = true
  try {
    const updated = await adminApi.updateSubscription(current.value.id, metaPayload())
    current.value = { ...current.value, ...updated }
    ElMessage.success('已保存')
    load()
  } finally {
    saving.value = false
  }
}

async function saveMenus() {
  if (!current.value) return
  if (!editForm.name.trim()) {
    ElMessage.warning('请输入订阅号名称')
    return
  }
  if (!validateMenus()) return
  saving.value = true
  try {
    const updated = await adminApi.updateSubscription(current.value.id, metaPayload())
    current.value = { ...current.value, ...updated }
    menus.value = (updated.menus || []).map(toMenuDraft)
    ElMessage.success('底部菜单已保存')
    load()
  } finally {
    saving.value = false
  }
}

function addMenu() {
  if (menus.value.length >= 3) {
    ElMessage.warning('最多 3 个主菜单')
    return
  }
  menus.value.push({
    key: `menu-${Math.random().toString(36).slice(2)}`,
    title: '',
    type: 'link',
    value: '',
    children: []
  })
}

function moveMenu(index: number, delta: number) {
  const next = index + delta
  if (next < 0 || next >= menus.value.length) return
  const copy = [...menus.value]
  const [item] = copy.splice(index, 1)
  copy.splice(next, 0, item)
  menus.value = copy
}

function addChild(menu: MenuDraft) {
  if (menu.children.length >= 5) {
    ElMessage.warning('每个主菜单最多 5 个子菜单')
    return
  }
  menu.children.push({ title: '', type: 'link', value: '' })
}

function moveChild(menu: MenuDraft, index: number, delta: number) {
  const next = index + delta
  if (next < 0 || next >= menu.children.length) return
  const [item] = menu.children.splice(index, 1)
  menu.children.splice(next, 0, item)
}

async function toggleStatus(row: SubscriptionAccount, value: boolean) {
  await adminApi.updateSubscription(row.id, {
    name: row.name,
    description: row.description,
    avatar: row.avatar,
    status: value ? 1 : 0
  })
  row.status = value ? 1 : 0
  ElMessage.success(value ? '已启用' : '已停用')
}

async function remove(row: SubscriptionAccount) {
  try {
    await ElMessageBox.confirm(`确定删除订阅号「${row.name}」及其聊天记录吗？`, '删除订阅号', {
      type: 'warning'
    })
  } catch {
    return
  }
  await adminApi.deleteSubscription(row.id)
  ElMessage.success('已删除')
  load()
}

function addModule() {
  modules.value.push({
    key: `new-${Math.random().toString(36).slice(2)}`,
    id: 0,
    account_id: current.value?.id || 0,
    type: 'notice',
    title: '',
    content: '',
    image: '',
    link: '',
    items: [],
    sort: modules.value.length,
    enabled: 1,
    enabledBool: true
  })
}

function moveModule(index: number, delta: number) {
  const next = index + delta
  if (next < 0 || next >= modules.value.length) return
  const copy = [...modules.value]
  const [item] = copy.splice(index, 1)
  copy.splice(next, 0, item)
  modules.value = copy
}

async function saveModules() {
  if (!current.value) return
  saving.value = true
  try {
    const payload = modules.value.map((m, index) => ({
      type: m.type,
      title: m.title.trim(),
      content: m.content.trim(),
      image: m.image.trim(),
      link: m.link.trim(),
      items: m.type === 'links' ? m.items.filter((i) => i.title.trim() || i.url.trim()) : undefined,
      sort: index,
      enabled: m.enabledBool ? 1 : 0
    }))
    const updated = await adminApi.saveSubscriptionModules(current.value.id, payload)
    current.value = { ...current.value, ...updated }
    modules.value = (updated.modules || []).map(toDraft)
    ElMessage.success('聊天窗口已保存')
    load()
  } finally {
    saving.value = false
  }
}

function resetPush() {
  pushForm.title = ''
  pushForm.content = ''
}

async function push() {
  if (!current.value) return
  if (!pushForm.content.trim()) {
    ElMessage.warning('请输入推送内容')
    return
  }
  pushing.value = true
  try {
    const res = await adminApi.pushSubscription(current.value.id, {
      title: pushForm.title.trim(),
      content: pushForm.content.trim()
    })
    ElMessage.success(`已推送给 ${res.sent} 位用户`)
    pushVisible.value = false
    load()
  } finally {
    pushing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.subscription-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.table-card {
  background: #fff;
  border-radius: 18px;
  padding: 18px 20px;
  box-shadow: var(--mm-shadow);
}
.table-head {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.table-head h3 {
  margin: 0 0 4px;
  font-size: 18px;
}
.table-head p {
  margin: 0;
  font-size: 12.5px;
  color: #94a3b8;
}
.table-actions {
  display: flex;
  gap: 8px;
}
.type-filter {
  margin-bottom: 12px;
}
.dialog-hint {
  margin: 0 0 4px;
  font-size: 12px;
  color: #94a3b8;
}
.sub-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.sub-cell b {
  display: block;
  font-size: 13.5px;
}
.sub-cell span {
  display: block;
  max-width: 320px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #94a3b8;
}
.muted,
.time-text {
  font-size: 12.5px;
  color: #94a3b8;
}
.total-text {
  margin-top: 12px;
  font-size: 12.5px;
  color: #94a3b8;
}
.row-actions {
  display: flex;
  gap: 2px;
  flex-wrap: wrap;
}
.label {
  display: block;
  margin: 14px 0 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: #475569;
}
.avatar-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.avatar-row .el-input {
  flex: 1;
}
.status-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #f8fafc;
}
.status-row b {
  display: block;
  font-size: 13px;
}
.status-row span {
  font-size: 12px;
  color: #94a3b8;
}
.manage-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding-bottom: 24px;
}
.manage-head {
  display: flex;
  align-items: center;
  gap: 12px;
}
.manage-meta {
  flex: 1;
}
.manage-meta b {
  display: block;
  font-size: 16px;
}
.manage-meta span {
  font-size: 12.5px;
  color: #94a3b8;
}
.manage-section {
  padding: 16px;
  border: 1px solid #eef2f7;
  border-radius: 14px;
  background: #fff;
}
.section-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  font-weight: 700;
  margin-bottom: 6px;
}
.hint {
  margin: 0 0 10px;
  font-size: 12px;
  color: #94a3b8;
}
.section-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
.module-card {
  border: 1px solid #eef2f7;
  border-radius: 12px;
  padding: 12px;
  margin-top: 10px;
  background: #fbfdff;
}
.module-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.module-title {
  flex: 1;
  min-width: 150px;
}
.module-field {
  margin-top: 8px;
}
.menu-card {
  border: 1px solid #eef2f7;
  border-radius: 12px;
  padding: 12px;
  margin-top: 10px;
  background: #fbfdff;
}
.menu-head,
.menu-child-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.menu-title {
  flex: 1;
  min-width: 120px;
}
.menu-action-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 8px;
}
.menu-action-row .el-input,
.menu-action-row .el-textarea {
  flex: 1;
}
.menu-child {
  border-top: 1px dashed #e2e8f0;
  margin-top: 10px;
  padding-top: 10px;
}
.menu-child-add {
  margin-top: 8px;
}
.links-editor {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.link-row {
  display: flex;
  gap: 8px;
  align-items: center;
}
.link-row .el-input {
  flex: 1;
}
</style>
