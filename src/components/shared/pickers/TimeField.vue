<script setup>
import { inject } from 'vue'
import { timePickerKey } from './timePickerKey.js'

const props = defineProps({ label: { type: String, required: true }, max: String, clearable: Boolean, disabled: Boolean })
const value = defineModel({ type: String, required: true })
const openTime = inject(timePickerKey)

function open(event) {
  openTime(event.currentTarget, {
    title: props.label, initial: 'start', range: { start: value.value },
    single: true, max: props.max, clearable: props.clearable,
  }, ({ start }) => { value.value = start })
}
</script>

<template>
  <button type="button" class="clock-field" :aria-label="label + ' ' + (value || '当前时间')" :disabled="disabled" @click="open">
    {{ value || '当前时间' }}
  </button>
</template>

<style scoped>
.clock-field {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: 46px;
  padding: 6px 12px;
  border: 1px solid var(--sheet-line);
  border-radius: 11px;
  background: white;
  color: var(--sheet-ink);
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.clock-field::after {
  content: '';
  width: 18px;
  height: 18px;
  background: var(--sheet-action);
  mask: url('../../../assets/schedule-clock.svg') center / contain no-repeat;
}
.clock-field:disabled { opacity: .6; }
</style>
