<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    points: { label: string; value: number }[]
    color?: string
    height?: number
    valueFormatter?: (value: number) => string
  }>(),
  { color: '#38ef7d', height: 240 },
)

const width = 720
const padX = 12
const padY = 18

const bounds = computed(() => {
  const values = props.points.map((point) => point.value)
  if (!values.length) return { min: 0, max: 1 }
  const min = Math.min(...values)
  const max = Math.max(...values)
  const mid = (min + max) / 2
  const raw = max - min
  const floor = Math.max(Math.abs(mid) * 0.02, 0.02)
  const span = Math.max(raw, floor)
  return { min: mid - span / 2 - span * 0.08, max: mid + span / 2 + span * 0.08 }
})

const shape = computed(() => {
  const points = props.points
  if (points.length < 2) return { line: '', area: '', dots: [] as { x: number; y: number }[] }
  const { min, max } = bounds.value
  const innerW = width - padX * 2
  const innerH = props.height - padY * 2
  const dots = points.map((point, index) => ({
    x: padX + (index / (points.length - 1)) * innerW,
    y: padY + (1 - (point.value - min) / (max - min)) * innerH,
  }))
  const line = dots.map((dot, index) => `${index === 0 ? 'M' : 'L'}${dot.x.toFixed(2)} ${dot.y.toFixed(2)}`).join(' ')
  const area = `${line} L${dots[dots.length - 1].x.toFixed(2)} ${props.height - padY} L${dots[0].x.toFixed(2)} ${props.height - padY} Z`
  return { line, area, dots }
})

const labels = computed(() => {
  const points = props.points
  if (points.length === 0) return []
  const step = Math.max(1, Math.ceil(points.length / 6))
  return points.filter((_, index) => index % step === 0 || index === points.length - 1)
})

function format(value: number) {
  return props.valueFormatter ? props.valueFormatter(value) : value.toFixed(4)
}
</script>

<template>
  <div class="chart" :style="{ height: `${height}px` }">
    <div class="chart-plot">
    <svg v-if="points.length > 1" :viewBox="`0 0 ${width} ${height}`" preserveAspectRatio="none" role="img">
      <defs>
        <linearGradient id="chartFill" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" :stop-color="color" stop-opacity="0.32" />
          <stop offset="100%" :stop-color="color" stop-opacity="0" />
        </linearGradient>
      </defs>
      <path :d="shape.area" fill="url(#chartFill)" />
      <path :d="shape.line" fill="none" :stroke="color" stroke-width="2.4" stroke-linejoin="round" stroke-linecap="round" />
      <circle
        v-for="(dot, index) in shape.dots"
        :key="index"
        :cx="dot.x"
        :cy="dot.y"
        r="2.4"
        :fill="color"
        class="chart-dot"
      />
    </svg>
    <div v-else class="chart-empty">暂无数据</div>
    </div>
    <div v-if="points.length" class="chart-axis">
      <span v-for="item in labels" :key="item.label">{{ item.label }}</span>
    </div>
    <div v-if="points.length" class="chart-range">
      <span>低 {{ format(bounds.min) }}</span>
      <span>高 {{ format(bounds.max) }}</span>
    </div>
  </div>
</template>
