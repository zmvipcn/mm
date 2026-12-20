<template>
  <section class="mini-page">
    <template v-if="!activeModule">
      <div class="page-head">
        <div class="page-title">
          <h2>小程序后台</h2>
          <p>只有带后台的小程序会出现在这里；每个小程序后台相互独立，进入后只管理该小程序自己。</p>
        </div>
        <el-button :icon="Document" @click="docsVisible = true">接入文档</el-button>
      </div>

      <div v-if="!modules.length" class="page-state">暂无带后台的小程序</div>
      <div v-else class="back-grid">
        <button v-for="item in modules" :key="item.key" class="back-card" @click="active = item.key">
          <span class="back-icon">
            <el-icon><component :is="iconFor(item)" /></el-icon>
          </span>
          <span class="back-body">
            <b>{{ item.name }}后台</b>
            <span>{{ item.description }}</span>
            <em v-if="meta(item.appId)">
              v{{ meta(item.appId)?.version }} · {{ meta(item.appId)?.enabled ? '已启用' : '已停用' }}
            </em>
          </span>
          <span class="back-enter">进入后台<el-icon><ArrowRight /></el-icon></span>
        </button>
      </div>
    </template>

    <template v-else>
      <div class="page-head">
        <div class="page-title">
          <span class="crumb">小程序后台 /</span>
          <h2>{{ activeModule.name }}后台</h2>
          <p>{{ activeModule.description }}</p>
        </div>
        <el-button :icon="ArrowLeft" @click="active = ''">返回小程序后台</el-button>
      </div>
      <component :is="activeModule.component" />
    </template>

    <el-drawer v-model="docsVisible" title="小程序接入与部署文档" :size="docsSize">
      <AdminMiniDocs />
    </el-drawer>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, Document, Promotion, Setting } from '@element-plus/icons-vue'
import AdminMiniDocs from './AdminMiniDocs.vue'
import { h5BackendModules, type H5BackendModule } from './h5Backends'
import { adminApi } from '../../api'
import type { MiniApp } from '../../api/types'
import { can } from '../../utils/permission'

const apps = ref<MiniApp[]>([])
const active = ref('')
const docsVisible = ref(false)
const docsSize = window.innerWidth < 768 ? '100%' : '72%'

const modules = computed(() =>
  h5BackendModules.filter(
    (item) => item.key === 'signup' ? can('miniapps.signup.view') : can('miniapps.view')
  )
)

const activeModule = computed<H5BackendModule | undefined>(() =>
  modules.value.find((item) => item.key === active.value)
)

function iconFor(item: H5BackendModule) {
  return item.key === 'signup' ? Promotion : Setting
}

function meta(appId: string) {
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

.crumb {
  display: block;
  margin-bottom: 2px;
  font-size: 11px;
  color: #94a3b8;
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

.back-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 12px;
}

.back-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  border: 1px solid #eef2f7;
  border-radius: 16px;
  background: #fff;
  text-align: left;
  cursor: pointer;
  box-shadow: var(--mm-shadow);
  transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}

.back-card:hover {
  border-color: #c7d2fe;
  box-shadow: 0 10px 24px rgba(99, 102, 241, 0.14);
  transform: translateY(-1px);
}

.back-icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 13px;
  font-size: 21px;
  color: #4f46e5;
  background: #eef2ff;
  flex-shrink: 0;
}

.back-body {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
  min-width: 0;
}

.back-body b {
  font-size: 14px;
  color: #0f172a;
}

.back-body span {
  font-size: 11.5px;
  color: #64748b;
}

.back-body em {
  font-style: normal;
  font-size: 10.5px;
  color: #94a3b8;
}

.back-enter {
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
  .back-grid {
    grid-template-columns: 1fr;
  }
}
</style>
