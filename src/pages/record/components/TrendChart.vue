<script setup>
import { computed } from 'vue'
import { formatNumber } from '../../../data/healthLog.js'

const props = defineProps({
  points: { type: Array, required: true },
  metric: { type: String, required: true },
  title: String,
})
const selected = defineModel({ type: Number, required: true })
const year = computed(() => props.points.length === 12)
const bars = computed(() => !year.value && props.metric !== 'total')
const bottom = computed(() => year.value ? 162 : 128)
const left = 39
const right = 308
const spacing = computed(() => (right - left) / (props.points.length - 1))
const first = computed(() => props.points.findIndex(p => !p.future && (props.metric !== 'total' || p.total != null)))
const last = computed(() => props.points.findLastIndex(p => !p.future))
const axis = computed(() => {
  const values = props.points.map(p => p[props.metric]).filter(Number.isFinite)
  const max = Math.max(0, ...values)
  const min = props.metric === 'total' ? Math.min(max, ...values) : 0
  const minStep = { minutes: 0.1, distance: 0.01 }[props.metric] ?? 1
  const target = Math.max(minStep, (max - min) / 3)
  const unit = 10 ** Math.floor(Math.log10(target))
  for (const factor of [1, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10, 15, 20]) {
    const step = factor * unit
    if (step < target || (minStep === 1 && !Number.isInteger(step))) continue
    const start = min === max ? Math.max(0, min - step) : Math.floor(min / step) * step
    if (start + step * 3 >= max) return { start, step }
  }
})
const y = value => bottom.value - (value - axis.value.start) / (3 * axis.value.step) * (bottom.value - 14)
const dots = computed(() => props.points.map((p, i) => {
  const value = p[props.metric]
  const event = p.events.find(e => e.type === 'star') ?? p.events.find(e => e.type === 'heart') ?? p.events[0]
  return { x: left + i * spacing.value, y: y(value ?? 0), value, event, label: p.label }
}))
// 未测里程和缺失热量都留空，不把缺失值连到零。
const segments = computed(() => {
  const paths = []
  let segment
  for (const dot of dots.value) {
    if (dot.value == null) {
      segment = null
      continue
    }
    if (!segment) {
      segment = { start: dot.x, line: '' }
      paths.push(segment)
    }
    segment.line += (segment.line ? ' L' : 'M') + dot.x + ',' + dot.y
  }
  return paths
})
const current = computed(() => dots.value[selected.value])
function axisLabel(value) {
  return value >= 10000 ? formatNumber(value / 10000) + '万' : formatNumber(value)
}
const ticks = computed(() => {
  const end = props.points.length - 1
  const step = year.value ? 2 : 5
  const indices = []
  for (let i = 0; i <= end - step; i += step) indices.push(i)
  return [...indices, end]
})
function select(index) {
  selected.value = Math.max(first.value, Math.min(last.value, index))
}
function track(event) {
  if (!event.isPrimary) return
  const svg = event.currentTarget
  if (event.type === 'pointerdown' && event.button === 0) svg.setPointerCapture(event.pointerId)
  if (!svg.hasPointerCapture(event.pointerId)) return
  const rect = svg.getBoundingClientRect()
  const x = (event.clientX - rect.left) * 320 / rect.width
  select(Math.round((x - left) / spacing.value))
}
</script>

<template>
  <svg class="chart" :viewBox="'0 0 320 ' + (bottom + 24)" role="slider" tabindex="0"
    :aria-label="title" :aria-valuemin="first + 1" :aria-valuemax="last + 1" :aria-valuenow="selected + 1"
    :aria-valuetext="current.label + ' ' + (current.value == null ? '未记录' : formatNumber(current.value))"
    @pointerdown="track" @pointermove="track" @keydown.left.prevent="select(selected - 1)"
    @keydown.right.prevent="select(selected + 1)" @keydown.home.prevent="select(first)" @keydown.end.prevent="select(last)">
    <g v-for="n in [0, 1, 2, 3]" :key="n">
      <text x="30" :y="y(axis.start + n * axis.step) + 4" text-anchor="end">{{ axisLabel(axis.start + n * axis.step) }}</text>
      <line x1="35" x2="313" :y1="y(axis.start + n * axis.step)" :y2="y(axis.start + n * axis.step)" stroke="var(--theme-line, #c9d8c2)" stroke-dasharray="3 3" />
    </g>
    <text v-for="i in ticks" :key="i" :x="dots[i].x" :y="bottom + 19" text-anchor="middle"
      :opacity="points[i].future ? 0.55 : 1">{{ dots[i].label }}</text>
    <g v-if="!bars">
      <g v-for="path in segments" :key="path.start">
        <path :d="path.line + ' V' + bottom + ' H' + path.start + ' Z'" fill="var(--theme-accent, #76a356)" opacity=".12" />
        <path :d="path.line" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linejoin="round" />
      </g>
    </g>
    <line :x1="current.x" :x2="current.x" y1="5" :y2="bottom" stroke="currentColor" stroke-dasharray="3 3" />
    <g v-for="(dot, i) in dots" :key="i">
      <rect v-if="bars && dot.value > 0" :x="dot.x - 3" :y="dot.y" width="6" :height="bottom - dot.y"
        rx="3" :fill="i === selected ? 'currentColor' : 'var(--theme-accent, #80aa59)'" />
      <g v-if="dot.event" :transform="'translate(' + dot.x + ' ' + dot.y + ')'" :class="dot.event.type">
        <circle v-if="i === selected" r="8" fill="white" stroke="currentColor" stroke-width="1.5" />
        <path v-if="dot.event.type === 'star'" d="M0 -7 2 -2 7 -2 3 1 4 6 0 3 -4 6 -3 1 -7 -2 -2 -2Z" />
        <path v-else-if="dot.event.type === 'heart'" d="M0 6 Q-10 -1 -5 -5 Q-2 -7 0 -4 Q2 -7 5 -5 Q10 -1 0 6" />
        <circle v-else r="5" stroke="white" />
        <text v-if="dot.event.type === 'star'" class="milestone" text-anchor="middle"
          :x="Math.min(0, 294 - dot.x)" :y="dot.y < 24 ? 20 : -12">{{ dot.event.label.slice(2) }}</text>
      </g>
      <circle v-else-if="dot.value != null && (!bars || i === selected)" :cx="dot.x" :cy="dot.y"
        :r="i === selected ? 5.4 : year ? 3.4 : 2.6" fill="currentColor" stroke="white" :stroke-width="i === selected ? 2 : 1" />
      <path v-else-if="points[i].count && dot.value == null"
        :d="'M' + (dot.x - 2) + ' ' + (bottom - 3) + 'h4'" stroke="var(--theme-muted, #798772)" stroke-width="2" />
    </g>
  </svg>
</template>

<style scoped>
.chart { display: block; width: 100%; color: var(--theme-text, #396d4b); touch-action: pan-y pinch-zoom; cursor: crosshair; user-select: none; overflow: visible; }
.chart:focus-visible { outline: 2px solid var(--record-green); border-radius: 8px; }
.chart:focus:not(:focus-visible) { outline: none; }
text { fill: var(--muted); font-size: 11px; font-variant-numeric: tabular-nums; }
.star { fill: #e8a026; }
.milestone { fill: #92621c; font-size: 10px; font-weight: 700; paint-order: stroke; stroke: var(--record-tint); stroke-width: 3px; }
.heart { fill: #cf6471; }
.sick { fill: #de783d; }
.recovering { fill: #b29437; }
.healthy { fill: #80b45c; }
</style>
