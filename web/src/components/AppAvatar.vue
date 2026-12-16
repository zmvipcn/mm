<template>
  <span
    class="avatar"
    :style="{
      width: size + 'px',
      height: size + 'px',
      fontSize: Math.max(11, Math.round(size * 0.34)) + 'px',
      borderRadius: radius + 'px',
      background: src ? '#e2e8f0' : avatarColor(seed)
    }"
  >
    <img v-if="src" :src="src" :alt="name" />
    <span v-else-if="rows.length" class="text-avatar" :style="textStyle">
      <span v-for="(row, index) in rows" :key="index">{{ row }}</span>
    </span>
    <template v-else>{{ initials(name) }}</template>
    <i v-if="online !== undefined" class="online-dot" :class="{ on: online }" />
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { avatarColor, avatarTextRows, initials } from '../utils/format'

const props = withDefaults(
  defineProps<{
    src?: string
    text?: string
    name?: string
    uid?: number
    size?: number
    radius?: number
    online?: boolean
  }>(),
  { size: 44, radius: 14 }
)

const seed = computed(() => props.uid ?? props.name ?? 'mm')
const rows = computed(() => avatarTextRows(props.text))
const textStyle = computed(() => {
  const count = rows.value.length
  const perRow = Math.max(...rows.value.map((row) => Array.from(row).length), 1)
  const size = props.size
  const font = Math.min((size * 0.76) / perRow, (size * 0.72) / count, size * 0.46)
  return {
    fontSize: Math.max(8, Math.round(font * 10) / 10) + 'px',
    lineHeight: Math.max(9, Math.round(font * 1.08 * 10) / 10) + 'px'
  }
})
</script>

<style scoped>
.avatar {
  position: relative;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.2);
}

.text-avatar {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  white-space: nowrap;
  letter-spacing: 0;
  text-align: center;
}

.online-dot {
  position: absolute;
  right: -1px;
  bottom: -1px;
  width: 11px;
  height: 11px;
  border-radius: 50%;
  border: 2px solid #fff;
  background: #cbd5e1;
}

.online-dot.on {
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.18);
}
</style>