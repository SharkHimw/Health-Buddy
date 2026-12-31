<script setup>
import { computed, nextTick, ref, useId } from 'vue'
import { periodKey, shiftDay } from '../../../data/healthLog.js'

const props = defineProps({ label: { type: String, required: true }, min: String, max: String, currentDay: String, disabled: Boolean })
const value = defineModel({ type: String, required: true })
const id = useId()
const panel = ref(null)
const today = ref('')
const cursor = ref('')
const visible = ref(false)
const weekdays = ['一', '二', '三', '四', '五', '六', '日']
const month = computed(() => cursor.value.slice(0, 7))
const first = computed(() => month.value + '-01')
const last = computed(() => periodKey(new Date(Number(month.value.slice(0, 4)), Number(month.value.slice(5)), 0), 'day'))
const days = computed(() => {
  const start = periodKey(first.value + 'T12:00:00', 'week')
  return Array.from({ length: 42 }, (_, i) => shiftDay(start, i))
})
const allowed = day => (!props.min || day >= props.min) && (!props.max || day <= props.max)

function focusDay(day) {
  cursor.value = day
  nextTick(() => panel.value?.querySelector('[tabindex="0"]')?.focus({ preventScroll: true }))
}

function open() {
  today.value = props.currentDay || periodKey(new Date(), 'day')
  const day = value.value || props.min || today.value
  visible.value = true
  focusDay(allowed(day) ? day : props.min && day < props.min ? props.min : props.max)
  panel.value.showModal()
}

function turn(offset) {
  const day = shiftDay(offset > 0 ? last.value : first.value, offset)
  if (allowed(day)) focusDay(day)
}

function move(event) {
  if (event.key === 'PageUp' || event.key === 'PageDown') {
    event.preventDefault()
    return turn(event.key === 'PageUp' ? -1 : 1)
  }
  const offset = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }[event.key]
  if (!offset) return
  event.preventDefault()
  const day = shiftDay(cursor.value, offset)
  if (allowed(day)) focusDay(day)
}

function choose(day) {
  value.value = day
  panel.value.close()
}
</script>

<template>
  <div class="date-field">
    <span :id="id + '-label'">{{ label }}</span>
    <button type="button" class="date-button" :disabled="disabled" @click="open"
      aria-haspopup="dialog" :aria-expanded="visible" :aria-label="label + ' ' + (value || '选择日期')">
      {{ value ? value.replaceAll('-', '/') : '选择日期' }}
    </button>
    <dialog ref="panel" class="date-calendar" :aria-labelledby="id + '-label'"
      @close="visible = false" @click.self="panel.close()">
      <div v-if="visible" class="calendar-content">
        <div class="month-bar">
          <button type="button" aria-label="上个月" :disabled="!!min && first <= min" @click="turn(-1)"></button>
          <strong aria-live="polite">{{ month.slice(0, 4) }} 年 {{ Number(month.slice(5)) }} 月</strong>
          <button type="button" aria-label="下个月" :disabled="!!max && last >= max" @click="turn(1)"></button>
        </div>
        <div class="days" @keydown="move">
          <span v-for="weekday in weekdays" :key="weekday" aria-hidden="true">{{ weekday }}</span>
          <button v-for="day in days" :key="day" type="button" :aria-label="day" :disabled="!allowed(day)"
            :aria-pressed="day === value" :aria-current="day === today ? 'date' : undefined"
            :class="{ nearby: !day.startsWith(month) }" :tabindex="day === cursor ? 0 : -1" @click="choose(day)">
            {{ Number(day.slice(-2)) }}
          </button>
        </div>
        <button type="button" class="today" :disabled="!allowed(today)" @click="choose(today)">今天</button>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.date-field { display: grid; min-width: 0; gap: 5px; color: var(--sheet-subtle); font-size: 12px; font-weight: 700; }
.date-field .date-button {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  min-height: 44px;
  padding: 6px 8px;
  border: 1px solid var(--sheet-line);
  border-radius: 11px;
  background: white;
  color: var(--sheet-ink);
  font-size: 14px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}
.date-button::after { content: ''; width: 16px; height: 16px; background: var(--sheet-action); mask: url('../../../assets/calendar.svg') center / contain no-repeat; }
.date-button[aria-expanded=true] { border-color: var(--sheet-action); }
.date-calendar {
  position: fixed;
  inset: 0;
  margin: auto;
  width: min(348px, 100% - 28px);
  max-height: calc(100dvh - 32px);
  max-width: none;
  padding: 0;
  border: 1px solid var(--sheet-line);
  border-radius: 22px;
  color: var(--sheet-ink);
  background: var(--sheet-surface);
  box-shadow: 0 10px 40px #172b232b;
  font-variant-numeric: tabular-nums;
  overscroll-behavior: contain;
}
.date-calendar::backdrop { background: #25352d47; }
.calendar-content { padding: 12px; }
.month-bar { display: flex; align-items: center; justify-content: space-between; font-size: 17px; }
.date-calendar button { display: grid; place-items: center; padding: 0; min-height: 0; min-width: 0; border-radius: 50%; height: 42px; color: var(--sheet-ink); background: transparent; font-size: 15px; font-weight: 650; }
.month-bar button { width: 42px; background: var(--sheet-wash); color: var(--sheet-action); }
.month-bar button::before { content: ''; width: 8px; height: 8px; border: solid currentColor; border-width: 0 0 2px 2px; transform: translateX(2px) rotate(45deg); }
.month-bar button:last-child::before { transform: translateX(-2px) rotate(225deg); }
.days { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); text-align: center; }
.days span { color: var(--sheet-subtle); padding-block: 12px 5px; font-size: 13px; }
.days .nearby { color: var(--sheet-subtle); font-weight: 450; }
.days [aria-current=date] { color: var(--sheet-action); background: var(--sheet-wash); }
.days [aria-pressed=true] { background: var(--sheet-action); color: white; }
.date-calendar .today { width: 100%; margin-top: 8px; border-radius: 12px; background: var(--sheet-wash); color: var(--sheet-action); }
.date-field .date-calendar button:disabled { opacity: .32; cursor: default; }
@media (max-height: 470px) {
  .calendar-content { padding-block: 6px; }
  .days button { height: 34px; border-radius: 12px; }
  .days span { padding-block: 5px; }
}
</style>
