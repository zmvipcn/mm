<template>
  <div
    class="tabbed-page"
    @touchstart.passive="onTouchStart"
    @touchend.passive="onTouchEnd"
  >
    <div class="sub-tabs">
      <button v-if="can('apps.view')" :class="{ active: tab === 'apps' }" @click="tab = 'apps'">客户端版本</button>
      <button v-if="can('files.view')" :class="{ active: tab === 'files' }" @click="tab = 'files'">文件管理</button>
    </div>
    <AdminApps v-if="tab === 'apps'" />
    <AdminFiles v-else-if="can('files.view')" />
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AdminApps from './AdminApps.vue'
import AdminFiles from './AdminFiles.vue'
import { can } from '../../utils/permission'

const props = defineProps<{ tab?: string }>()
const canApps = computed(() => can('apps.view'))
const canFiles = computed(() => can('files.view'))
const tab = ref(
  props.tab === 'files' ? (canFiles.value ? 'files' : 'apps') : canApps.value ? 'apps' : 'files'
)

watch(
  () => props.tab,
  (v) => {
    if (!v) return
    if (v === 'apps' && canApps.value) tab.value = 'apps'
    if (v === 'files' && canFiles.value) tab.value = 'files'
  }
)

let touchX = 0
let touchY = 0

function onTouchStart(e: TouchEvent) {
  const t = e.changedTouches[0]
  touchX = t.clientX
  touchY = t.clientY
}

function onTouchEnd(e: TouchEvent) {
  const t = e.changedTouches[0]
  const dx = t.clientX - touchX
  const dy = t.clientY - touchY
  if (Math.abs(dx) < 60 || Math.abs(dx) < Math.abs(dy) * 1.5) return
  if (dx < 0) tab.value = 'files'
  else tab.value = 'apps'
}
</script>

<style scoped>
.tabbed-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.sub-tabs {
  display: flex;
  gap: 8px;
  background: #fff;
  padding: 6px;
  border-radius: 999px;
  width: fit-content;
  box-shadow: var(--mm-shadow);
}
.sub-tabs button {
  border: 0;
  background: transparent;
  padding: 8px 22px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 600;
  color: #64748b;
  cursor: pointer;
}
.sub-tabs button.active {
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
}
</style>
