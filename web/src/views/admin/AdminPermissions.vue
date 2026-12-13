<template>
  <div class="perm-page">
    <div class="perm-head">
      <div>
        <h2>管理员权限</h2>
        <p>为每位管理员单独分配后台操作权限，保存后立即生效。超级管理员拥有全部权限，不可修改。</p>
      </div>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="perm-layout">
      <aside class="admin-list">
        <button
          v-for="a in admins"
          :key="a.uid"
          :class="['admin-item', { active: a.uid === selectedUid }]"
          @click="selectAdmin(a)"
        >
          <span class="admin-avatar">{{ (a.nickname || a.username).slice(0, 1) }}</span>
          <span class="admin-meta">
            <b>{{ a.nickname || a.username }}</b>
            <small>UID {{ a.uid }} · {{ a.username }}</small>
          </span>
          <el-tag size="small" :type="a.is_super ? 'danger' : 'warning'" effect="light" round>
            {{ a.is_super ? '超级管理员' : '管理员' }}
          </el-tag>
        </button>
        <el-empty v-if="!admins.length && !loading" description="暂无管理员" :image-size="56" />
      </aside>

      <section v-if="current" class="perm-panel">
        <div class="panel-head">
          <div>
            <h3>{{ current.nickname || current.username }}</h3>
            <p>
              <span>UID {{ current.uid }}</span>
              <span>已选 {{ selected.length }} / {{ shownTotal }} 项</span>
            </p>
          </div>
          <div class="panel-actions">
            <el-button size="small" :disabled="isSuperTarget" @click="selectAll">全选</el-button>
            <el-button size="small" :disabled="isSuperTarget" @click="clearAll">清空</el-button>
            <el-button
              type="primary"
              size="small"
              :icon="Check"
              :loading="saving"
              :disabled="isSuperTarget"
              @click="save"
            >
              保存权限
            </el-button>
          </div>
        </div>

        <el-alert
          v-if="isSuperTarget"
          title="超级管理员自动拥有全部权限，无需单独配置。"
          type="warning"
          :closable="false"
          show-icon
        />

        <div class="perm-groups">
          <div v-for="group in groups" :key="group.key" class="perm-group">
            <div class="group-head">
              <b>{{ group.label }}</b>
              <el-button
                text
                type="primary"
                size="small"
                :disabled="isSuperTarget"
                @click="toggleGroup(group)"
              >
                {{ groupAllSelected(group) ? '取消全选' : '全选本组' }}
              </el-button>
            </div>
            <div class="perm-items">
              <label
                v-for="p in group.permissions"
                :key="p.key"
                :class="['perm-item', { checked: selected.includes(p.key), disabled: p.super_only }]"
              >
                <el-checkbox
                  :model-value="selected.includes(p.key)"
                  :disabled="isSuperTarget || !!p.super_only"
                  @change="toggle(p.key)"
                />
                <span class="perm-text">
                  <b>{{ p.label }}</b>
                  <small>{{ p.description }}</small>
                </span>
                <el-tag v-if="p.super_only" size="small" type="danger" effect="plain" round>
                  超管专属
                </el-tag>
              </label>
            </div>
          </div>
        </div>
      </section>
      <section v-else class="perm-panel empty">
        <el-empty description="选择左侧管理员以配置权限" :image-size="72" />
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Check, Refresh } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { AdminPermissionUser, PermissionGroup } from '../../api/types'

const loading = ref(false)
const saving = ref(false)
const groups = ref<PermissionGroup[]>([])
const admins = ref<AdminPermissionUser[]>([])
const selectedUid = ref(0)
const selected = ref<string[]>([])

const current = computed(() => admins.value.find((a) => a.uid === selectedUid.value) || null)
const isSuperTarget = computed(() => current.value?.is_super === true)
const totalCount = computed(() =>
  groups.value.reduce((sum, group) => sum + group.permissions.length, 0)
)
const assignableCount = computed(() =>
  groups.value.reduce(
    (sum, group) => sum + group.permissions.filter((p) => !p.super_only).length,
    0
  )
)
const shownTotal = computed(() => (isSuperTarget.value ? totalCount.value : assignableCount.value))

function selectAdmin(a: AdminPermissionUser) {
  selectedUid.value = a.uid
  selected.value = [...a.permissions]
}

function toggle(key: string) {
  if (isSuperTarget.value) return
  const index = selected.value.indexOf(key)
  if (index >= 0) selected.value.splice(index, 1)
  else selected.value.push(key)
}

function assignableKeys(group: PermissionGroup) {
  return group.permissions.filter((p) => !p.super_only).map((p) => p.key)
}

function groupAllSelected(group: PermissionGroup) {
  const keys = assignableKeys(group)
  return keys.length > 0 && keys.every((key) => selected.value.includes(key))
}

function toggleGroup(group: PermissionGroup) {
  if (isSuperTarget.value) return
  const keys = assignableKeys(group)
  if (groupAllSelected(group)) {
    selected.value = selected.value.filter((key) => !keys.includes(key))
  } else {
    const set = new Set(selected.value)
    keys.forEach((key) => set.add(key))
    selected.value = [...set]
  }
}

function selectAll() {
  if (isSuperTarget.value) return
  const keys: string[] = []
  groups.value.forEach((group) => {
    group.permissions.forEach((p) => {
      if (!p.super_only) keys.push(p.key)
    })
  })
  selected.value = keys
}

function clearAll() {
  if (isSuperTarget.value) return
  selected.value = []
}

async function load() {
  loading.value = true
  try {
    const res = await adminApi.permissions()
    groups.value = res.groups
    admins.value = res.admins
    if (!admins.value.some((a) => a.uid === selectedUid.value)) {
      const first = admins.value.find((a) => !a.is_super) || admins.value[0]
      if (first) selectAdmin(first)
      else {
        selectedUid.value = 0
        selected.value = []
      }
    } else {
      const target = admins.value.find((a) => a.uid === selectedUid.value)
      if (target) selected.value = [...target.permissions]
    }
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!current.value || isSuperTarget.value) return
  saving.value = true
  try {
    const res = await adminApi.savePermissions(current.value.uid, selected.value)
    const target = admins.value.find((a) => a.uid === current.value?.uid)
    if (target) target.permissions = [...res.permissions]
    selected.value = [...res.permissions]
    ElMessage.success('权限已保存，立即生效')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.perm-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.perm-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  background: #fff;
  border: 1px solid #edf0f5;
  border-radius: 18px;
  padding: 18px 20px;
  box-shadow: var(--mm-shadow);
}
.perm-head h2 {
  margin: 0;
  font-size: 17px;
  color: #0f172a;
}
.perm-head p {
  margin: 6px 0 0;
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.6;
}
.perm-layout {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 14px;
  align-items: start;
}
.admin-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  background: #fff;
  border: 1px solid #edf0f5;
  border-radius: 18px;
  padding: 10px;
  box-shadow: var(--mm-shadow);
}
.admin-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  border: 1px solid transparent;
  background: transparent;
  padding: 10px;
  border-radius: 12px;
  cursor: pointer;
  text-align: left;
}
.admin-item:hover {
  background: #f8fafc;
}
.admin-item.active {
  background: #eef2ff;
  border-color: #c7d2fe;
}
.admin-avatar {
  width: 34px;
  height: 34px;
  border-radius: 11px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-weight: 700;
  flex-shrink: 0;
}
.admin-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
}
.admin-meta b {
  font-size: 13px;
  color: #0f172a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.admin-meta small {
  font-size: 10.5px;
  color: #94a3b8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.perm-panel {
  background: #fff;
  border: 1px solid #edf0f5;
  border-radius: 18px;
  padding: 18px 20px;
  box-shadow: var(--mm-shadow);
  min-height: 420px;
}
.perm-panel.empty {
  display: grid;
  place-items: center;
}
.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f1f5f9;
}
.panel-head h3 {
  margin: 0;
  font-size: 16px;
  color: #0f172a;
}
.panel-head p {
  display: flex;
  gap: 14px;
  margin: 6px 0 0;
  color: #94a3b8;
  font-size: 11.5px;
}
.panel-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.perm-groups {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-top: 16px;
}
.perm-group {
  border: 1px solid #f1f5f9;
  border-radius: 14px;
  padding: 12px 14px;
}
.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.group-head b {
  font-size: 13px;
  color: #334155;
}
.perm-items {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  gap: 8px;
  margin-top: 8px;
}
.perm-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 9px 10px;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
  cursor: pointer;
  background: #fff;
}
.perm-item.checked {
  background: #f5f7ff;
  border-color: #c7d2fe;
}
.perm-item.disabled {
  opacity: 0.65;
  cursor: not-allowed;
}
.perm-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
}
.perm-text b {
  font-size: 12px;
  color: #1e293b;
}
.perm-text small {
  font-size: 10.5px;
  color: #94a3b8;
  line-height: 1.45;
}
@media (max-width: 900px) {
  .perm-layout {
    grid-template-columns: 1fr;
  }
  .perm-head,
  .panel-head {
    flex-direction: column;
  }
}
</style>
