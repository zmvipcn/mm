<template>
  <section class="h5-hub">
    <template v-if="view === 'hub'">
      <div class="h5-banner">
        <div class="h5-banner-icon">
          <el-icon><Grid /></el-icon>
        </div>
        <div class="h5-banner-text">
          <h2>H5 小程序总后台</h2>
          <p>这里统一管理所有 H5 小程序：预览前台、进入各自的业务后台、维护基础信息。单个小程序的业务后台都在此之下，不会单独占用菜单。</p>
        </div>
      </div>

      <div class="hub-section">
        <div class="hub-section-head">
          <div>
            <h3>小程序</h3>
            <span>共 {{ programs.length }} 个 · 每个小程序的前台入口与业务后台</span>
          </div>
          <el-button v-if="can('miniapps.view')" size="small" :icon="Setting" @click="view = 'apps'">
            管理小程序
          </el-button>
        </div>

        <div class="program-list">
          <div v-for="item in programs" :key="item.appId" class="program-row">
            <span class="backend-icon">
              <el-icon><component :is="programIcon(item)" /></el-icon>
            </span>
            <div class="program-main">
              <div class="program-title">
                <b>{{ item.name }}</b>
                <span class="program-appid">{{ item.appId }}</span>
                <el-tag v-if="item.version" size="small" effect="plain" round>v{{ item.version }}</el-tag>
                <el-tag
                  v-if="item.enabled !== undefined"
                  size="small"
                  :type="item.enabled ? 'success' : 'info'"
                  effect="plain"
                  round
                >{{ item.enabled ? '已启用' : '已停用' }}</el-tag>
              </div>
              <span class="program-desc">{{ item.description || '暂无描述' }}</span>
              <span v-if="item.entryUrl" class="program-entry">{{ item.entryUrl }}</span>
            </div>
            <div class="program-actions">
              <el-button
                v-if="item.entryUrl"
                size="small"
                :icon="Promotion"
                @click="openPreview(item.entryUrl)"
              >前台预览</el-button>
              <el-button
                v-if="item.module && can(backendPermission(item.module.key))"
                size="small"
                type="primary"
                @click="openBackend(item)"
              >业务后台</el-button>
              <el-button
                v-if="can('miniapps.edit')"
                size="small"
                text
                :icon="Setting"
                @click="view = 'apps'"
              >编辑</el-button>
            </div>
          </div>

          <div v-if="!programs.length" class="hub-empty">当前没有可管理的小程序</div>
        </div>
        <p class="hub-note">新增小程序或调整前台入口，请点右上角「管理小程序」；新增业务后台会作为该小程序的子页面出现。</p>
      </div>
    </template>

    <template v-else>
      <div class="h5-detail-head">
        <el-button :icon="ArrowLeft" @click="view = 'hub'">H5 总后台</el-button>
        <div class="detail-crumb">
          <span>H5 总后台 /</span>
          <b>{{ detailTitle }}</b>
          <span>{{ detailSubtitle }}</span>
        </div>
      </div>
      <AdminMiniPrograms v-if="view === 'apps'" />
      <component :is="currentBackend?.component" v-else-if="currentBackend" />
      <div v-else class="hub-empty">模块不存在</div>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ArrowLeft, Grid, Promotion, Setting } from '@element-plus/icons-vue'
import AdminMiniPrograms from './AdminMiniPrograms.vue'
import { h5BackendModules, type H5BackendModule } from './h5Backends'
import { adminApi } from '../../api'
import type { MiniApp } from '../../api/types'
import { can } from '../../utils/permission'

interface ProgramItem {
  appId: string
  name: string
  description: string
  version: string
  enabled?: boolean
  entryUrl: string
  module?: H5BackendModule
}

const apps = ref<MiniApp[]>([])
const view = ref('hub')

const programs = computed<ProgramItem[]>(() => {
  const list: ProgramItem[] = []
  for (const app of apps.value) {
    const module = h5BackendModules.find((item) => item.appId === app.app_id)
    list.push({
      appId: app.app_id,
      name: app.name || module?.name || app.app_id,
      description: app.description || module?.description || '',
      version: app.version || '',
      enabled: app.enabled,
      entryUrl: app.entry_url || '',
      module
    })
  }
  for (const module of h5BackendModules) {
    if (!list.some((item) => item.appId === module.appId)) {
      list.push({
        appId: module.appId,
        name: module.name,
        description: module.description,
        version: '',
        enabled: undefined,
        entryUrl: '',
        module
      })
    }
  }
  return list
})

const currentBackend = computed(() => h5BackendModules.find((item) => item.key === view.value))

const detailTitle = computed(() =>
  view.value === 'apps' ? '小程序基础信息' : `${currentBackend.value?.name || ''} · 业务后台`
)
const detailSubtitle = computed(() =>
  view.value === 'apps'
    ? '新增、编辑小程序的前台入口与版本'
    : currentBackend.value?.description || ''
)

function backendPermission(key: string): string {
  return key === 'signup' ? 'miniapps.signup.view' : 'miniapps.view'
}

function programIcon(item: ProgramItem) {
  return item.module?.key === 'signup' ? Promotion : Grid
}

function openPreview(url: string) {
  window.open(url, '_blank', 'noopener')
}

function openBackend(item: ProgramItem) {
  if (item.module) {
    view.value = item.module.key
  }
}

async function loadApps() {
  if (!can('miniapps.view')) return
  try {
    const result = await adminApi.miniApps()
    apps.value = result.list || []
  } catch {
    apps.value = []
  }
}

onMounted(loadApps)
</script>

<style scoped>
.h5-hub {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.h5-banner {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  border-radius: 18px;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 12px 28px rgba(99, 102, 241, 0.28);
}

.h5-banner-icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 14px;
  font-size: 24px;
  background: rgba(255, 255, 255, 0.22);
  flex-shrink: 0;
}

.h5-banner-text h2 {
  margin: 0;
  font-size: 17px;
}

.h5-banner-text p {
  margin: 3px 0 0;
  font-size: 12px;
  line-height: 1.5;
  opacity: 0.88;
}

.hub-section {
  background: #fff;
  border-radius: 16px;
  padding: 16px;
  box-shadow: var(--mm-shadow);
}

.hub-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.hub-section-head h3 {
  margin: 0;
  font-size: 14px;
}

.hub-section-head span {
  display: block;
  margin-top: 3px;
  font-size: 11.5px;
  color: #94a3b8;
}

.program-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.program-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid #eef2f7;
  border-radius: 14px;
  background: #fbfcff;
}

.backend-icon {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  font-size: 20px;
  color: #4f46e5;
  background: #eef2ff;
  flex-shrink: 0;
}

.program-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.program-title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.program-title b {
  font-size: 13.5px;
  color: #0f172a;
}

.program-appid {
  font-size: 11px;
  color: #94a3b8;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.program-desc {
  font-size: 11.5px;
  color: #64748b;
}

.program-entry {
  font-size: 10.5px;
  color: #94a3b8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.program-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.hub-note {
  margin: 12px 2px 0;
  font-size: 11px;
  color: #94a3b8;
}

.hub-empty {
  padding: 24px 10px;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
}

.h5-detail-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  background: #fff;
  border-radius: 14px;
  box-shadow: var(--mm-shadow);
}

.detail-crumb {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.detail-crumb span {
  font-size: 11px;
  color: #94a3b8;
}

.detail-crumb b {
  font-size: 14px;
  color: #0f172a;
}

@media (max-width: 640px) {
  .h5-banner {
    padding: 14px;
  }
  .h5-banner-text h2 {
    font-size: 15px;
  }
  .h5-banner-text p {
    font-size: 11px;
  }
  .program-row {
    flex-wrap: wrap;
  }
  .program-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
