<script setup lang="ts">
import { computed } from 'vue'

type ChartPoint = { label: string; value: number }
type ChartSeriesInput = {
  name?: string
  points: ChartPoint[]
  color?: string
  axis?: 'left' | 'right'
  fill?: boolean
  valueFormatter?: (value: number) => string
}

const props = withDefaults(
  defineProps<{
    points?: ChartPoint[]
    series?: ChartSeriesInput[]
    color?: string
    height?: number
    valueFormatter?: (value: number) => string
    showLegend?: boolean
  }>(),
  { color: '#38ef7d', height: 260, showLegend: true },
)

const palette = ['#38ef7d', '#ff69b4', '#4dabf7', '#ffd43b']
const gradientId = `chartFill${Math.random().toString(36).slice(2, 8)}`

const series = computed<ChartSeriesInput[]>(() => {
  if (props.series && props.series.length) return props.series
  return [{ name: '', points: props.points || [], color: props.color, fill: true }]
})

const visible = computed(() => series.value.filter((item) => item.points.length > 1))
const labels = computed(() => {
  const base = series.value.find((item) => item.points.length)?.points || []
  const step = Math.max(1, Math.ceil(base.length / 7))
  return base.filter((_, index) => index % step === 0 || index === base.length - 1)
})

const hasRight = computed(() => visible.value.some((item) => item.axis === 'right'))

type Bounds = { min: number; max: number }

function axisBounds(axis: 'left' | 'right'): Bounds {
  const values = visible.value
    .filter((item) => (item.axis || 'left') === axis)
    .flatMap((item) => item.points.map((point) => Number(point.value)))
    .filter((value) => Number.isFinite(value))
  if (!values.length) return { min: 0, max: 1 }
  const min = Math.min(...values)
  const max = Math.max(...values)
  const mid = (min + max) / 2
  const floor = Math.max(Math.abs(mid) * 0.02, 0.02)
  const span = Math.max(max - min, floor)
  return { min: mid - span / 2 - span * 0.08, max: mid + span / 2 + span * 0.08 }
}

const leftBounds = computed(() => axisBounds('left'))
const rightBounds = computed(() => axisBounds('right'))

function ratio(value: number, bounds: Bounds) {
  const span = bounds.max - bounds.min || 1
  return (value - bounds.min) / span
}

const shapes = computed(() =>
  visible.value.map((item, index) => {
    const bounds = (item.axis || 'left') === 'right' ? rightBounds.value : leftBounds.value
    const count = item.points.length
    const dots = item.points.map((point, i) => ({
      x: count <= 1 ? 0 : (i / (count - 1)) * 1000,
      y: (1 - ratio(Number(point.value), bounds)) * 100,
    }))
    const color = item.color || palette[index % palette.length]
    const line = dots.map((dot, i) => `${i === 0 ? 'M' : 'L'}${dot.x.toFixed(2)} ${dot.y.toFixed(2)}`).join(' ')
    const area = `${line} L${dots[dots.length - 1].x.toFixed(2)} 100 L${dots[0].x.toFixed(2)} 100 Z`
    return { line, area, color, fill: item.fill ?? index === 0, dots }
  }),
)

function ticks(bounds: Bounds, count = 5) {
  return Array.from({ length: count }, (_, index) => bounds.max - ((bounds.max - bounds.min) * index) / (count - 1))
}

const leftTicks = computed(() => ticks(leftBounds.value))
const rightTicks = computed(() => ticks(rightBounds.value))
const leftFormatter = computed(() => series.value.find((item) => (item.axis || 'left') === 'left')?.valueFormatter || props.valueFormatter)
const rightFormatter = computed(
  () => series.value.find((item) => item.axis === 'right')?.valueFormatter || props.valueFormatter,
)

function fmt(value: number, formatter?: (value: number) => string) {
  if (formatter) return formatter(value)
  return value.toFixed(4)
}
</script>

<template>
  <div class="chart" :style="{ height: `${height}px` }">
    <div v-if="showLegend && visible.length > 1" class="chart-legend">
      <span v-for="(item, index) in visible" :key="index">
        <i :style="{ background: item.color || palette[index % palette.length] }" />
        {{ item.name || `系列${index + 1}` }}
      </span>
    </div>
    <div class="chart-body">
      <div class="chart-yaxis left">
        <span v-for="(value, index) in leftTicks" :key="index" :style="{ top: `${(index / (leftTicks.length - 1)) * 100}%` }">
          {{ fmt(value, leftFormatter) }}
        </span>
      </div>
      <div class="chart-plot">
        <svg v-if="visible.length" viewBox="0 0 1000 100" preserveAspectRatio="none" role="img">
          <defs>
            <linearGradient v-for="(item, index) in shapes" :key="index" :id="`${gradientId}-${index}`" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" :stop-color="item.color" stop-opacity="0.26" />
              <stop offset="100%" :stop-color="item.color" stop-opacity="0" />
            </linearGradient>
          </defs>
          <line v-for="index in 4" :key="`grid-${index}`" x1="0" :y1="(index / 5) * 100" x2="1000" :y2="(index / 5) * 100" class="chart-grid" />
          <template v-for="(item, index) in shapes" :key="index">
            <path v-if="item.fill" :d="item.area" :fill="`url(#${gradientId}-${index})`" />
            <path :d="item.line" fill="none" :stroke="item.color" stroke-width="2.4" stroke-linejoin="round" stroke-linecap="round" vector-effect="non-scaling-stroke" />
          </template>
        </svg>
        <div v-else class="chart-empty">暂无数据</div>
      </div>
      <div v-if="hasRight" class="chart-yaxis right">
        <span v-for="(value, index) in rightTicks" :key="index" :style="{ top: `${(index / (rightTicks.length - 1)) * 100}%` }">
          {{ fmt(value, rightFormatter) }}
        </span>
      </div>
    </div>
    <div v-if="visible.length" class="chart-axis">
      <span v-for="item in labels" :key="item.label">{{ item.label }}</span>
    </div>
  </div>
</template>
