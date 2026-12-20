<template>
  <section class="h5-hub">
    <template v-if="view === 'hub'">
      <div class="h5-banner">
        <div class="h5-banner-icon">
          <el-icon><Grid /></el-icon>
        </div>
        <div class="h5-banner-text">
          <h2>H5后台 · 小程序总管理</h2>
          <p>统一进入各 H5 小程序的管理后台，并维护小程序前台的基础信息。</p>
        </div>
      </div>

      <div class="hub-section">
        <div class="hub-section-head">
          <div>
            <h3>应用后台</h3>
            <span>每个 H5 小程序独立后台，总入口统一在这里</span>
          </div>
          <el-tag size="small" effect="plain" round>{{ backends.length }} 个</el-tag>
        </div>

        <div class="backend-grid">
          <button
            v-for="item in backends"
            :key="item.key"
            class="backend-card"
            @click="view = item.key"
          >
            <span class="backend-icon">
              <el-icon><component :is="backendIcon(item)" /></el-icon>
            </span>
            <span class="backend-main">
              <b>{{ item.name }}</b>
              <span>{{ item.description }}</span>
              <em v-if="appMeta(item.appId)">
                v{{ appMeta(item.appId)?.version }} · {{ appMeta(item.appId)?.app_id }} ·
                {{ appMeta(item.appId)?.enabled ? '已启用' : '已停用' }}
              </em>
            </span>
            <span class="backend-enter">
              进入后台
              <el-icon><ArrowRight /></el-icon>
            </span>
          </button>

          <div v-if="!backends.length" class="hub-empty">当前账号没有可管理的应用后台</div>
        </div>
        <p class="hub-note">更多 H5 小程序后台将陆续接入，统一从本页进入。</p>
      </div>

      <div v-if="can('miniapps.view')" class="hub-section">
        <div class="hub-section-head">
          <div>
            <h3>小程序管理</h3>
            <span>维护小程序前台：注册、入口地址、版本、分组与桥权限</span>
          </div>
        </div>
        <button class="manage-card" @click="view = 'apps'">
          <span class="backend-icon">
            <el-icon><Grid /></el-icon>
          </span>
          <span class="backend-main">
            <b>小程序前台管理</b>
            <span>共 {{ apps.length }} 个小程序 · 新增或调整前端入口</span>
          </span>
          <span class="backend-enter">
            管理
            <el-icon><ArrowRight /></el-icon>
          </span>
        </button>
      </div>
    </template>

    <template v-else>
      <div class="h5-detail-head">
        <el-button :icon="ArrowLeft" @click="view = 'hub'">返回 H5后台</el-button>
        <div>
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
import { useRoute } from 'vue-router'
import { ArrowLeft, ArrowRight, Grid, Promotion, Setting } from '@element-plus/icons-vue'
import AdminMiniPrograms from './AdminMiniPrograms.vue'
import { h5BackendModules } from './h5Backends'
import { adminApi } from '../../api'
import type { MiniApp } from '../../api/types'
import { can } from '../../utils/permission'

const route = useRoute()
const apps = ref<MiniApp[]>([])

const backends = computed(() =>
  h5BackendModules.filter((item) => can(backendPermission(item.key)))
)

const initialBackend = typeof route.query.backend === 'string' ? route.query.backend : ''
const initialModule = h5BackendModules.find(
  (item) =>
    (item.key === initialBackend || item.appId === initialBackend) &&
    can(backendPermission(item.key))
)
const view = ref(initialModule?.key || 'hub')
const currentBackend = computed(() => h5BackendModules.find((item) => item.key === view.value))

const detailTitle = computed(() =>
  view.value === 'apps' ? '小程序前台管理' : currentBackend.value?.name || 'H5后台'
)
const detailSubtitle = computed(() =>
  view.value === 'apps' ? '注册与管理 H5 小程序入口' : currentBackend.value?.description || ''
)

function backendPermission(key: string): string {
  return key === 'signup' ? 'miniapps.signup.view' : 'miniapps.view'
}

function backendIcon(item: { key: string }) {
  return item.key === 'signup' ? Promotion : Setting
}

function appMeta(appId: string) {
  return apps.value.find((item) => item.app_id === appId)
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

.backend-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
}

.backend-card,
.manage-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid #eef2f7;
  border-radius: 14px;
  background: #fbfcff;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}

.backend-card:hover,
.manage-card:hover {
  border-color: #c7d2fe;
  box-shadow: 0 8px 20px rgba(99, 102, 241, 0.12);
  transform: translateY(-1px);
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

.backend-main {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
  min-width: 0;
}

.backend-main b {
  font-size: 13.5px;
  color: #0f172a;
}

.backend-main span {
  font-size: 11.5px;
  color: #64748b;
}

.backend-main em {
  font-style: normal;
  font-size: 10.5px;
  color: #94a3b8;
}

.backend-enter {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 600;
  color: #4f46e5;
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

.h5-detail-head b {
  display: block;
  font-size: 14px;
}

.h5-detail-head span {
  display: block;
  margin-top: 2px;
  font-size: 11.5px;
  color: #94a3b8;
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
  .backend-grid {
    grid-template-columns: 1fr;
  }
}
</style>
