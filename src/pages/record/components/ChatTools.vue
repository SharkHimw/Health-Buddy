<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  mode: { type: String, required: true },
  busy: Boolean,
})
const emit = defineEmits(['analyze', 'generate'])
const dayLabels = ['一', '二', '三', '四', '五', '六', '日']
const days = ref(14)
const period = ref('week')
const weekOffset = ref(1)
const weekdays = ref([])
const maxSessionMinutes = ref(15)
const shareWorkouts = ref(false)

function dateKey(date) {
  return [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
}

const startDate = ref(dateKey(new Date()))
const twoWeeks = new Date()
twoWeeks.setDate(twoWeeks.getDate() + 13)
const endDate = ref(dateKey(twoWeeks))
const durationDays = computed(() => (
  Date.parse(endDate.value + 'T00:00:00Z') - Date.parse(startDate.value + 'T00:00:00Z')
) / 86400000 + 1)
const validStage = computed(() => durationDays.value >= 1 && durationDays.value <= 84)

function submit() {
  if (props.busy) return
  if (props.mode === 'analysis') {
    emit('analyze', days.value)
    return
  }
  if (!Number.isInteger(maxSessionMinutes.value) || maxSessionMinutes.value < 5 || maxSessionMinutes.value > 45) return
  const options = { period: period.value, maxSessionMinutes: maxSessionMinutes.value, shareWorkouts: shareWorkouts.value }
  if (period.value === 'week' && weekdays.value.length) {
    emit('generate', { ...options, weekdays: [...weekdays.value] }, { weekOffset: weekOffset.value })
  }
  if (period.value === 'stage' && validStage.value) {
    emit('generate', { ...options, durationDays: durationDays.value }, { startDate: startDate.value, endDate: endDate.value })
  }
}
</script>

<template>
  <form class="tool-options" :aria-label="mode === 'analysis' ? '分析运动记录' : '生成大计划'" @submit.prevent="submit">
    <fieldset :disabled="busy">
      <legend>{{ mode === 'analysis' ? '分析运动记录' : '生成大计划' }}</legend>

      <template v-if="mode === 'analysis'">
        <label class="tool-field">
          统计范围
          <select v-model.number="days">
            <option v-for="value in [7, 14, 30]" :key="value" :value="value">最近 {{ value }} 天</option>
          </select>
        </label>
        <p class="tool-note">同意后，DeepSeek 将收到这段时间的运动次数、时长和已记录里程摘要。</p>
        <button type="submit" class="sheet-button primary">同意并分析 · 8%</button>
      </template>

      <template v-else>
        <div class="tool-fields">
          <label class="tool-field">
            计划类型
            <select v-model="period">
              <option value="week">周计划</option>
              <option value="stage">阶段目标</option>
            </select>
          </label>
          <label class="tool-field">
            单次最多（分钟）
            <input v-model.number="maxSessionMinutes" type="number" min="5" max="45" step="1" required />
          </label>
        </div>
        <template v-if="period === 'week'">
          <label class="tool-field">
            计划周
            <select v-model.number="weekOffset">
              <option :value="0">本周</option>
              <option :value="1">下周</option>
            </select>
          </label>
          <fieldset class="tool-days">
            <legend>方便活动的日子</legend>
            <div class="tool-day-grid">
              <label v-for="(day, index) in dayLabels" :key="day">
                <input v-model="weekdays" type="checkbox" :value="index + 1" :aria-label="'周' + day" />
                <span aria-hidden="true">{{ day }}</span>
              </label>
            </div>
          </fieldset>
        </template>
        <template v-else>
          <div class="tool-fields">
            <label class="tool-field">开始日期<input v-model="startDate" type="date" required /></label>
            <label class="tool-field">结束日期<input v-model="endDate" type="date" :min="startDate" required /></label>
          </div>
          <p v-if="!validStage" class="tool-note">请选择 1–84 天的计划周期。</p>
        </template>
        <label class="tool-share">
          <input v-model="shareWorkouts" type="checkbox" />
          参考最近 14 天运动记录
        </label>
        <p v-if="shareWorkouts" class="tool-note">同意生成后，运动统计摘要将发送给 DeepSeek。</p>
        <button
          type="submit"
          class="sheet-button primary"
          :disabled="period === 'week' ? !weekdays.length : !validStage"
        >{{ shareWorkouts ? '同意并生成草稿' : '生成计划草稿' }} · 12%</button>
      </template>
    </fieldset>
  </form>
</template>

<style scoped>
.tool-options {
  padding: 12px;
  border: 1px solid white;
  border-radius: 17px;
  background: var(--record-card);
  box-shadow: var(--record-shadow);
}
.tool-options fieldset { display: grid; min-width: 0; gap: 9px; margin: 0; padding: 0; border: 0; }
.tool-options legend { padding: 0 0 8px; color: var(--ink); font-size: 14px; font-weight: 800; }
.tool-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.tool-field { display: grid; min-width: 0; gap: 4px; color: var(--muted); font-size: 12px; font-weight: 700; }
.tool-field :is(input, select) {
  width: 100%;
  min-width: 0;
  min-height: 40px;
  padding: 4px 6px;
  border: 1px solid var(--record-border);
  border-radius: 8px;
  background: #fff;
  color: var(--ink);
  font: inherit;
  font-size: 16px;
}
.tool-field input[type='date'] { padding-inline: 3px; font-size: 16px; }
.tool-days legend { padding-bottom: 4px; font-size: 12px; }
.tool-day-grid { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 4px; }
.tool-day-grid label { position: relative; }
.tool-day-grid input { position: absolute; inset: 0; width: 100%; height: 100%; margin: 0; opacity: 0; cursor: pointer; }
.tool-day-grid span {
  display: grid;
  min-height: 38px;
  place-items: center;
  border: 1px solid var(--record-border);
  border-radius: 8px;
  background: #fff;
  color: var(--ink);
  font-size: 13px;
  font-weight: 750;
}
.tool-day-grid input:checked + span { border-color: var(--record-green); background: var(--record-green); color: #fff; }
.tool-day-grid input:focus-visible + span { outline: 2px solid var(--ink); outline-offset: 1px; }
.tool-share { display: flex; align-items: center; gap: 7px; color: var(--ink); font-size: 13px; font-weight: 750; }
.tool-share input { width: 17px; height: 17px; margin: 0; accent-color: var(--record-green); }
.tool-note { color: var(--muted); font-size: 12px; line-height: 1.5; }
.tool-options button { justify-self: start; }
</style>
