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
    <template v-else>{{ initials(name) }}</template>
    <i v-if="online !== undefined" class="online-dot" :class="{ on: online }" />
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { avatarColor, initials } from '../utils/format'

const props = withDefaults(
  defineProps<{
    src?: string
    name?: string
    uid?: number
    size?: number
    radius?: number
    online?: boolean
  }>(),
  { size: 44, radius: 14 }
)

const seed = computed(() => props.uid ?? props.name ?? 'mm')
</script>

<style scoped>
.avatar {
  position: relative;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.2);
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