<template>
  <div
    class="tabbed-page"
    @touchstart.passive="onTouchStart"
    @touchend.passive="onTouchEnd"
  >
    <div class="sub-tabs">
      <button :class="{ active: tab === 'notices' }" @click="tab = 'notices'">
        通知消息
      </button>
      <button :class="{ active: tab === 'feedback' }" @click="tab = 'feedback'">
        用户反馈
      </button>
      <button :class="{ active: tab === 'subscriptions' }" @click="tab = 'subscriptions'">
        订阅号
      </button>
    </div>
    <div class="tab-body">
      <AdminNotices v-if="tab === 'notices'" />
      <AdminHelp v-else-if="tab === 'feedback'" />
      <AdminSubscriptions v-else />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import AdminNotices from './AdminNotices.vue'
import AdminHelp from './AdminHelp.vue'
import AdminSubscriptions from './AdminSubscriptions.vue'

const tabs = ['notices', 'feedback', 'subscriptions'] as const
type MessageTab = (typeof tabs)[number]

const props = defineProps<{ tab?: string }>()
const tab = ref<MessageTab>(tabs.includes(props.tab as MessageTab) ? (props.tab as MessageTab) : 'notices')

watch(
  () => props.tab,
  (v) => {
    if (v && tabs.includes(v as MessageTab)) tab.value = v as MessageTab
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
  const current = tabs.indexOf(tab.value)
  const next = dx < 0 ? current + 1 : current - 1
  if (next >= 0 && next < tabs.length) tab.value = tabs[next]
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
