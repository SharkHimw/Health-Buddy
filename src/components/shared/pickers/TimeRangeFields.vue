<script setup>
import { inject } from 'vue'
import { timePickerKey } from './timePickerKey.js'

const props = defineProps({
  overnight: Boolean,
  meal: Number,
  range: { type: Object, required: true },
  active: String,
  nextDay: Boolean,
})
const emit = defineEmits(['pick', 'change'])
const openTime = inject(timePickerKey)

function pick(key, trigger) {
  if (props.active) return emit('pick', key)
  openTime(trigger, {
    range: props.range, initial: key, overnight: props.overnight,
    title: props.meal ? '第 ' + props.meal + ' 餐用餐时段' : '设置时段',
  }, times => {
    Object.assign(props.range, times)
    emit('change')
  })
}
</script>

<template>
  <div class="time-pair" :class="{ meal }">
    <button v-for="(label, key) in { start: '开始时间', end: '结束时间' }" :key="key"
      type="button" class="time-field" :aria-pressed="active ? active === key : undefined"
      @click="pick(key, $event.currentTarget)">
      <span class="field-label">{{ meal && key === 'start' ? '第 ' + meal + ' 餐开始' : label }}<small v-if="nextDay && key === 'end'">次日</small></span>
      <strong :class="{ unset: !range[key] }">{{ range[key] || '--:--' }}</strong>
    </button>
  </div>
</template>

<style scoped>
.time-pair { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.time-pair .time-field {
  display: grid;
  gap: 3px;
  padding: 10px 13px;
  border-radius: 15px;
  background: white;
  color: var(--sheet-ink);
  box-shadow: inset 0 0 0 1px var(--sheet-line);
  text-align: start;
}
.time-field[aria-pressed="true"] {
  background: var(--sheet-wash);
  color: var(--sheet-action);
  box-shadow: inset 0 0 0 2px var(--sheet-action);
}
.field-label { display: flex; align-items: center; gap: 5px; font-size: 13px; font-weight: 650; }
.field-label::after {
  content: '';
  width: 17px;
  height: 17px;
  margin-left: auto;
  background: var(--sheet-action);
  mask: url('../../../assets/schedule-clock.svg') center / contain no-repeat;
}
.field-label small { color: var(--sheet-action); font-size: 11px; }
.time-field strong { font-size: 23px; font-weight: 780; line-height: 1.2; font-variant-numeric: tabular-nums; }
.time-field .unset { color: var(--sheet-subtle); letter-spacing: 2px; }
.time-pair.meal { gap: 7px; }
.meal .time-field { padding: 8px 10px; border-radius: 11px; }
.meal .field-label { font-size: 12px; }
.meal .time-field strong { font-size: 18px; }
@media (max-width: 360px) {
  .time-pair .time-field { padding-inline: 9px; }
}
</style>
