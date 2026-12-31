<script setup>
import { computed, onMounted, ref } from 'vue'
import { clock, minutes } from '../../../data/workoutPlanner.js'
import TimeRangeFields from './TimeRangeFields.vue'
import TimeWheel from './TimeWheel.vue'

const props = defineProps({
  range: { type: Object, required: true },
  initial: { type: String, required: true },
  overnight: Boolean,
  single: Boolean,
  title: String,
  max: String,
  clearable: { type: Boolean, default: true },
})
const emit = defineEmits(['cancel', 'apply'])
const heading = ref(null)
const active = ref(props.initial)
const now = new Date()
const start = ref(props.range.start ? minutes(props.range.start) : now.getHours() * 60 + now.getMinutes())
const end = ref(props.range.end ? minutes(props.range.end) : null)
const length = ref(30)
const finish = computed(() => end.value ?? (start.value + length.value) % 1440)
const times = computed(() => ({ start: clock(start.value), end: clock(finish.value) }))
const duration = computed(() => (finish.value - start.value + 1440) % 1440)
const durationText = computed(() => {
  const h = Math.floor(duration.value / 60)
  const m = duration.value % 60
  return [h && h + ' 小时', m && m + ' 分钟'].filter(Boolean).join(' ')
})
const nextDay = computed(() => finish.value < start.value)
const error = computed(() => {
  if (props.single) return props.max && times.value.start > props.max ? '请选择今天已经过去的用餐时间。' : ''
  if (!duration.value) return '开始和结束时间不能相同'
  if (nextDay.value && !props.overnight) return '结束时间须晚于开始时间'
  return ''
})
const selected = computed({
  get: () => active.value === 'start' ? start.value : finish.value,
  set: n => {
    if (active.value === 'start') start.value = n
    else end.value = n
  },
})
const hour = computed({
  get: () => Math.floor(selected.value / 60),
  set: h => { selected.value = h * 60 + selected.value % 60 },
})
const minute = computed({
  get: () => selected.value % 60,
  set: m => { selected.value = Math.floor(selected.value / 60) * 60 + m },
})

function setLength(n) {
  length.value = n
  end.value = null
}

onMounted(() => heading.value.focus({ preventScroll: true }))
</script>

<template>
  <div class="health-sheet-frame time-editor" :class="{ single }">
    <header class="health-sheet-heading">
      <button type="button" class="health-icon-button" aria-label="返回" @click="emit('cancel')">
        <span class="back-mark" aria-hidden="true"></span>
      </button>
      <div class="health-heading-copy"><h2 ref="heading" tabindex="-1">{{ title }}</h2></div>
      <button v-if="clearable" class="clear" type="button" :disabled="!range.start && !range.end" @click="emit('apply', { start: '', end: '' })">清空时间</button>
    </header>
    <div class="health-sheet-body">
      <TimeRangeFields v-if="!single" :range="times" :active="active" :next-day="overnight && nextDay" @pick="active = $event" />
      <div class="columns" aria-hidden="true"><span>时</span><span>分</span></div>
      <div :key="active" class="dials" role="group" :aria-label="active === 'start' ? '开始时间' : '结束时间'">
        <TimeWheel v-model="hour" label="小时" :count="24" />
        <span class="separator" aria-hidden="true">:</span>
        <TimeWheel v-model="minute" label="分钟" :count="60" />
      </div>
      <div v-if="!single" class="lengths" role="group" aria-label="快捷时长">
        <span>时长</span>
        <button v-for="n in [15, 30, 60]" :key="n" type="button" :aria-pressed="duration === n"
          :disabled="!overnight && start + n >= 1440" @click="setLength(n)">{{ n === 60 ? '1 小时' : n + ' 分钟' }}</button>
      </div>
    </div>
    <footer class="health-sheet-footer">
      <p v-if="error" role="status">{{ error }}</p>
      <button type="button" class="sheet-button primary" :disabled="!!error" @click="emit('apply', times)">
        确认时间<template v-if="!single && !error"> · 共 {{ durationText }}</template>
      </button>
    </footer>
  </div>
</template>

<style scoped>
.time-editor { --row: 44px; font-variant-numeric: tabular-nums; }
.single .columns { margin-top: 0; }
.clear { min-height: 44px; padding: 0 3px; background: transparent; font-size: 14px; font-weight: 700; color: var(--sheet-action); }
.clear:disabled, .lengths button:disabled { opacity: .45; }
.time-editor .health-sheet-heading { align-items: center; }
.columns, .dials { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; text-align: center; }
.columns { margin-top: 16px; font-size: 13px; font-weight: 700; color: var(--sheet-subtle); }
.dials { position: relative; align-items: center; }
.dials::before {
  content: '';
  position: absolute;
  inset-inline: 0;
  height: var(--row);
  border-radius: 14px;
  background: var(--sheet-wash);
  pointer-events: none;
}
.separator { position: absolute; justify-self: center; font-size: 24px; font-weight: 800; line-height: 1; color: var(--sheet-action); }
.lengths { display: flex; gap: 7px; align-items: center; margin-top: 8px; font-size: 14px; font-weight: 700; }
.lengths span { margin-right: 6px; }
.lengths button { flex: 1; min-height: 44px; padding: 4px; border: 1px solid var(--sheet-line); border-radius: 12px; color: var(--sheet-subtle); background: white; font: inherit; }
.lengths button[aria-pressed=true] { background: var(--sheet-wash); border-color: var(--sheet-action); color: var(--sheet-action); }
.time-editor footer p { width: 100%; color: #93382f; font-size: 14px; }
.time-editor .sheet-button { width: 100%; font-size: 16px; }
@media (max-height: 470px) {
  .time-editor .health-sheet-heading { padding-block: 3px; }
  .time-editor:not(.single) .health-sheet-body {
    display: grid;
    grid-template-columns: minmax(110px, 2fr) 3fr;
    gap: 0 14px;
    padding-bottom: 8px;
  }
  .time-editor .time-pair { grid-row: 1 / 3; grid-template-columns: 1fr; gap: 5px; }
  .columns { margin: 0; align-self: center; }
  .lengths { grid-column: 1 / -1; }
  .time-editor .health-sheet-footer { padding-block: 5px max(5px, env(safe-area-inset-bottom)); }
}
</style>
