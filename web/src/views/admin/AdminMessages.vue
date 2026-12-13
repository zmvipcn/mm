<template>
  <div
    class="tabbed-page"
    @touchstart.passive="onTouchStart"
    @touchend.passive="onTouchEnd"
  >
    <div class="sub-tabs">
      <button v-if="can('notices.view')" :class="{ active: tab === 'notices' }" @click="tab = 'notices'">
        通知消息
      </button>
      <button v-if="can('feedback.view')" :class="{ active: tab === 'feedback' }" @click="tab = 'feedback'">
        用户反馈
      </button>
    </div>
    <div class="tab-body">
      <AdminNotices v-if="tab === 'notices'" />
      <AdminHelp v-else-if="can('feedback.view')" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AdminNotices from './AdminNotices.vue'
import AdminHelp from './AdminHelp.vue'
import { can } from '../../utils/permission'

const props = defineProps<{ tab?: string }>()
const canNotices = computed(() => can('notices.view'))
const canFeedback = computed(() => can('feedback.view'))
const tab = ref(
  props.tab === 'feedback' ? (canFeedback.value ? 'feedback' : 'notices') : canNotices.value ? 'notices' : 'feedback'
)

watch(
  () => props.tab,
  (v) => {
    if (!v) return
    if (v === 'notices' && canNotices.value) tab.value = 'notices'
    if (v === 'feedback' && canFeedback.value) tab.value = 'feedback'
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
  if (dx < 0) tab.value = 'feedback'
  else tab.value = 'notices'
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
