<script setup>
import { computed, watch } from 'vue'
import OptionPicker from '../shared/pickers/OptionPicker.vue'
import TimeRangeFields from '../shared/pickers/TimeRangeFields.vue'
import HelpTip from '../shared/HelpTip.vue'
import { formatNumber, isRunOrWalkPlan, isWorkoutPlan, planTarget, planTypes } from '../../data/healthLog.js'

const props = defineProps({
  task: { type: Object, required: true },
  fieldKey: { type: String, required: true },
  measureLabel: { type: String, default: '目标' },
  mealSchedule: { type: Boolean, default: false },
  matchMealCount: { type: Boolean, default: true },
  busy: { type: Boolean, default: false },
  draft: { type: Boolean, default: false },
  locked: { type: Boolean, default: false },
})
const workout = computed(() => isWorkoutPlan(props.task.type))
const target = computed(() => planTarget(props.task.type, props.task.metric))
const typeOptions = computed(() => Object.entries(planTypes).filter(([type]) => !props.locked || isRunOrWalkPlan(type))
  .map(([value, type]) => ({ value, label: type.label })))
const typeLabel = computed(() => props.locked ? '运动类型' : props.draft ? '安排类型' : '任务类型')
const measuredMeals = computed(() => props.task.type === 'meal' && props.mealSchedule && props.matchMealCount)

watch([measuredMeals, () => props.task.total], ([scheduled, total]) => {
  if (!scheduled || !Number.isInteger(total) || total < 1 || total > 24) return
  const windows = props.task.mealWindows
  if (windows.length > total) windows.splice(total)
  while (windows.length < total) windows.push({ start: '', end: '' })
}, { immediate: true })

const emit = defineEmits(['change'])
function selectType(value) {
  props.task.type = value
  resetTarget()
  emit('change')
}

function resetTarget() {
  if (!props.locked) props.task.total = target.value.defaultTarget
}
</script>

<template>
  <div class="task-fields">
    <OptionPicker layout="field" :model-value="task.type" :options="typeOptions" :label="typeLabel"
      :disabled="busy" @update:model-value="selectType">
      <HelpTip v-if="locked" :label="typeLabel" topic="edit" />
    </OptionPicker>
    <div class="measure-field">
      <span v-if="locked">{{ measureLabel }}</span>
      <label v-else :for="fieldKey + '-total'">{{ measureLabel }}</label>
      <p v-if="locked" class="measure locked-target">{{ formatNumber(task.total) }} {{ target.unit }}</p>
      <div v-else class="measure">
        <input :id="fieldKey + '-total'" v-model.number="task.total" type="number" :min="target.step" :max="measuredMeals ? 24 : 9999" :step="target.step" :disabled="busy" required />
        <fieldset v-if="workout" class="unit-choice" :disabled="busy" aria-label="目标单位">
          <label>
            <input v-model="task.metric" :name="fieldKey + '-unit'" type="radio" value="minutes" @change="resetTarget" />
            <span>分钟</span>
          </label>
          <label>
            <input v-model="task.metric" :name="fieldKey + '-unit'" type="radio" value="distance" @change="resetTarget" />
            <span>公里</span>
          </label>
        </fieldset>
        <span v-else class="static-unit">{{ target.unit }}</span>
      </div>
    </div>
  </div>

  <fieldset v-if="task.type === 'meal' && mealSchedule" class="meal-windows" :disabled="busy">
    <legend>用餐时段<HelpTip label="用餐时段" topic="meal-time" /></legend>
    <div v-for="(window, index) in task.mealWindows" :key="index" class="meal-window-row">
      <TimeRangeFields :range="window" :meal="index + 1" @change="emit('change')" />
      <button v-if="!matchMealCount && task.mealWindows.length > 1" type="button" class="health-icon-button" :aria-label="'删除时段 ' + (index + 1)" @click="task.mealWindows.splice(index, 1)">
        <span class="close-mark" aria-hidden="true"></span>
      </button>
    </div>
    <button v-if="!matchMealCount" type="button" class="sheet-button add-window" @click="task.mealWindows.push({ start: '', end: '' })">增加用餐时段</button>
  </fieldset>
</template>

<style scoped>
.task-fields { display: grid; grid-template-columns: minmax(0, .85fr) minmax(0, 1.15fr); gap: 9px; }
.measure-field { display: grid; align-content: start; gap: 5px; min-width: 0; color: var(--sheet-subtle); font-size: 12px; font-weight: 700; }
.measure {
  width: 100%;
  min-width: 0;
  min-height: 44px;
  border: 1px solid var(--sheet-line);
  border-radius: 10px;
  background: #fff;
  color: var(--sheet-ink);
  font: inherit;
  font-size: 14px;
}
.measure { display: flex; align-items: stretch; gap: 2px; padding-inline-end: 4px; }
.locked-target { align-items: center; gap: 4px; padding-inline: 8px; background: var(--sheet-wash); }
.task-fields:has(.locked-target) .measure-field > span { display: flex; align-items: center; min-height: 34px; }
.measure > input {
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  padding: 0 0 0 8px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: inherit;
  font: inherit;
  font-variant-numeric: tabular-nums;
  appearance: textfield;
}
.measure > input::-webkit-inner-spin-button,
.measure > input::-webkit-outer-spin-button { appearance: none; margin: 0; }
.unit-choice {
  display: flex;
  align-items: center;
  flex: none;
  min-width: 0;
  margin: 4px 0;
  padding: 0 0 0 3px;
  border: 0;
  border-inline-start: 1px solid var(--sheet-line);
}
.unit-choice label { position: relative; cursor: pointer; }
.unit-choice span {
  display: grid;
  place-items: center;
  min-height: 34px;
  padding: 0 6px;
  border-radius: 6px;
  color: var(--sheet-subtle);
  font-size: 12px;
  font-weight: 750;
  white-space: nowrap;
}
.unit-choice input { position: absolute; inset: 0; width: 100%; height: 100%; margin: 0; opacity: 0; cursor: pointer; }
.unit-choice input:checked + span { background: var(--sheet-action); color: #fff; }
.unit-choice input:focus-visible + span,
.measure > input:focus-visible { outline: 2px solid var(--sheet-action); outline-offset: 2px; }
.static-unit { align-self: center; padding-inline: 5px; color: var(--sheet-subtle); font-size: 12px; white-space: nowrap; }
.meal-windows { display: grid; gap: 8px; min-width: 0; margin: 0; padding: 0; border: 0; }
.meal-windows legend { margin: 0 0 3px; padding: 0; color: var(--sheet-subtle); font-size: 12px; font-weight: 700; }
.meal-window-row { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; }
.meal-window-row .health-icon-button { width: 34px; height: 44px; margin-left: 6px; border-radius: 9px; background: var(--sheet-wash); }
.meal-windows .add-window { justify-self: start; }
</style>

