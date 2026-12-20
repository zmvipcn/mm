<template>
  <section class="mini-page">
    <template v-if="!managing">
      <div class="page-head">
        <div class="page-title">
          <h2>小程序前台</h2>
          <p>所有小程序的前台入口，点击卡片直接打开对应小程序。</p>
        </div>
        <div class="page-actions">
          <el-button :icon="Document" @click="docsVisible = true">接入文档</el-button>
          <el-button :icon="Refresh" @click="load">刷新</el-button>
          <el-button v-if="can('miniapps.view')" type="primary" :icon="Setting" @click="managing = true">
            管理小程序
          </el-button>
        </div>
      </div>

      <div v-if="loading" class="page-state">加载中…</div>
      <div v-else-if="!apps.length" class="page-state">暂无小程序</div>
      <div v-else class="front-grid">
        <button v-for="app in apps" :key="app.id" class="front-card" @click="open(app.entry_url)">
          <span class="front-icon">
            <img v-if="app.icon" :src="app.icon" alt="" />
            <template v-else>{{ initial(app.name) }}</template>
          </span>
          <span class="front-body">
            <span class="front-title">
              <b>{{ app.name }}</b>
              <el-tag size="small" :type="app.enabled ? 'success' : 'info'" effect="plain" round>
                {{ app.enabled ? '已启用' : '已停用' }}
              </el-tag>
            </span>
            <span class="front-desc">{{ app.description || '暂无描述' }}</span>
            <span class="front-meta">{{ app.app_id }} · v{{ app.version }}</span>
          </span>
          <span class="front-open">打开<el-icon><ArrowRight /></el-icon></span>
        </button>
      </div>
    </template>

    <template v-else>
      <div class="page-head">
        <div class="page-title">
          <h2>小程序管理</h2>
          <p>新增、编辑小程序的前台入口、版本与分组。</p>
        </div>
        <el-button :icon="ArrowLeft" @click="managing = false">返回小程序前台</el-button>
      </div>
      <AdminMiniPrograms />
    </template>

    <el-drawer v-model="docsVisible" title="小程序接入与部署文档" :size="docsSize">
      <AdminMiniDocs />
    </el-drawer>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, Document, Refresh, Setting } from '@element-plus/icons-vue'
import AdminMiniPrograms from './AdminMiniPrograms.vue'
import AdminMiniDocs from './AdminMiniDocs.vue'
import { adminApi } from '../../api'
import type { MiniApp } from '../../api/types'
import { can } from '../../utils/permission'

const apps = ref<MiniApp[]>([])
const loading = ref(false)
const managing = ref(false)
const docsVisible = ref(false)
const docsSize = window.innerWidth < 768 ? '100%' : '72%'

function initial(name: string) {
  return (name || '小').slice(0, 1)
}

function open(url: string) {
  if (!url) return
  window.open(url, '_blank', 'noopener')
}

async function load() {
  if (!can('miniapps.view')) return
  loading.value = true
  try {
    const result = await adminApi.miniApps()
    apps.value = result.list || []
  } catch {
    apps.value = []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.mini-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  background: #fff;
  border-radius: 16px;
  box-shadow: var(--mm-shadow);
}

.page-title h2 {
  margin: 0;
  font-size: 16px;
}

.page-title p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #94a3b8;
}

.page-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.page-state {
  padding: 44px 10px;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
  background: #fff;
  border-radius: 16px;
  box-shadow: var(--mm-shadow);
}

.front-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 12px;
}

.front-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid #eef2f7;
  border-radius: 16px;
  background: #fff;
  text-align: left;
  cursor: pointer;
  box-shadow: var(--mm-shadow);
  transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}

.front-card:hover {
  border-color: #c7d2fe;
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.14);
  transform: translateY(-1px);
}

.front-icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 13px;
  overflow: hidden;
  font-size: 18px;
  font-weight: 700;
  color: #4f46e5;
  background: #eef2ff;
  flex-shrink: 0;
}

.front-icon img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.front-body {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
  min-width: 0;
}

.front-title {
  display: flex;
  align-items: center;
  gap: 6px;
}

.front-title b {
  font-size: 14px;
  color: #0f172a;
}

.front-desc {
  font-size: 11.5px;
  color: #64748b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.front-meta {
  font-size: 10.5px;
  color: #94a3b8;
}

.front-open {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 600;
  color: #4f46e5;
  flex-shrink: 0;
}

@media (max-width: 640px) {
  .page-head {
    flex-direction: column;
  }
  .front-grid {
    grid-template-columns: 1fr;
  }
}
</style>
