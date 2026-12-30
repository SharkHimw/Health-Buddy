<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import WorkoutWindows from './WorkoutWindows.vue'
import { formatNumber, isWorkoutPlan, useHealthLog } from '../../../data/healthLog.js'
import { clock, levels, minutes, plannerPreferences, recommendationReason, requestWindows, sameSessions } from '../../../data/workoutPlanner.js'

const props = defineProps({
  schedule: { type: Object, required: true },
  request: { type: Function, required: true },
  formId: { type: String, required: true },
})
const emit = defineEmits(['saved', 'focus-title'])
const log = useHealthLog()
const schedule = props.schedule
const day = schedule.today.value
const storage = 'health-buddy.planner.v1.user.' + schedule.userId
let saved
try { saved = JSON.parse(localStorage.getItem(storage)) } catch { /* 本次使用默认偏好。 */ }
const { restored, ...initial } = plannerPreferences(saved, schedule.minutesNow.value)
const prefs = ref(initial)
const tasks = computed(() => log.todayPlans.value.filter(t => isWorkoutPlan(t.type) && !t.done && t.metric !== 'distance'))
const taskId = ref(tasks.value[0]?.id ?? '')
const snapshot = () => JSON.stringify([prefs.value, taskId.value])
const initialPrefs = snapshot()
const dirty = computed(() => snapshot() !== initialPrefs)
const task = computed(() => tasks.value.find(t => t.id === taskId.value))
const reserved = computed(() => {
  if (!task.value) return 0
  return schedule.timeline.value.reduce((sum, item) => {
    if (item.unavailable || item.done || !isWorkoutPlan(item.type)
      || (task.value.type !== 'exercise' && item.type !== task.value.type)) return sum
    return sum + Math.max(0, item.range.end - Math.max(item.range.start, schedule.minutesNow.value))
  }, 0)
})
const remaining = computed(() => task.value
  ? Math.max(0, Math.round((task.value.total - task.value.completed - reserved.value) * 10) / 10)
  : Number(prefs.value.custom) || 0)
const busy = ref(false)
const error = ref('')
watch([prefs, taskId], () => { error.value = '' }, { deep: true })
const preview = ref(null)
const method = ref('optimal')
const previewing = computed(() => !!preview.value)
const selected = computed(() => preview.value?.plans[method.value])
const sessions = computed(() => selected.value?.sessions.map(s => ({
  start: clock(s.start), end: clock(s.end), duration: s.end - s.start, workout: s.workout,
  preference: preview.value.windows.find(w => s.start >= w.start && s.end <= w.end)?.preference,
})) ?? [])
const missing = computed(() => schedule.missing.value.join('、'))
const other = computed(() => method.value === 'optimal' ? 'greedy' : 'optimal')
const alternative = computed(() => preview.value?.plans[other.value])
const shortfall = computed(() => preview.value ? preview.value.target - selected.value.minutes : 0)
const primary = computed(() => {
  if (busy.value) return preview.value ? '正在检查…' : '正在安排…'
  if (!preview.value) return '帮我安排'
  if (!sessions.value.length) return ''
  if (missing.value) return '加入草稿'
  return shortfall.value > 0 ? '先加入这 ' + selected.value.minutes + ' 分钟' : '加入时间表'
})
function back() {
  error.value = ''
  preview.value = null
  emit('focus-title')
}

function switchPlan() {
  method.value = other.value
  error.value = ''
  emit('focus-title')
}

function now() {
  const date = new Date()
  const localDay = [date.getFullYear(), date.getMonth() + 1, date.getDate()].map(n => String(n).padStart(2, '0')).join('-')
  if (localDay !== day || day !== schedule.today.value) throw new Error('日期变了，请重新打开智能安排。')
  return date.getHours() * 60 + date.getMinutes()
}

async function generate(automatic = false) {
  if (busy.value) return
  error.value = ''
  try {
    const minute = now()
    const target = remaining.value
    if (taskId.value && !task.value) throw new Error('这项任务已完成或已更改，请重新选择。')
    if (!task.value && (target < 5 || target > 1440 || target % 5)) throw new Error('自定时长请填写 5 到 1440 之间的 5 的倍数。')
    if (!target) throw new Error('已有时段足够完成目标，无需再安排。')
    if (target < 5) throw new Error('剩余不足 5 分钟，可返回时间表手动添加。')
    const { minimum, maximum } = prefs.value
    if (minimum > maximum) throw new Error('单次下限不能超过上限，请调整更多安排偏好。')
    if (minute >= 1438) throw new Error('今天没有足够时间了，明天再安排吧。')
    const windows = requestWindows(prefs.value.windows, minute + 1)
    const { stamp, occupied } = schedule.planningSnapshot()
    busy.value = true
    const plans = await props.request('/api/plans/recommendation', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ minimum, maximum, now: minute + 1, windows, occupied, target: Math.floor(target) }),
    })
    if (!Array.isArray(plans?.optimal?.sessions) || !Array.isArray(plans?.greedy?.sessions)) throw new Error('未收到有效方案，请重试。')
    const label = task.value?.title ?? (prefs.value.action === 'walk' ? '步行' : '跑步')
    for (const plan of [plans.optimal, plans.greedy]) {
      for (const s of plan.sessions) s.workout = prefs.value.action
    }
    const distinct = !sameSessions(plans.optimal.sessions, plans.greedy.sessions)
    preview.value = { plans, stamp, target, label, windows, distinct, automatic, mixed: task.value?.type === 'exercise' }
    method.value = 'optimal'
    emit('focus-title')
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}

async function confirm() {
  if (busy.value || !sessions.value.length) return
  busy.value = true
  error.value = ''
  try {
    await log.refresh()
    if (log.loadError.value) throw new Error(log.loadError.value)
    if (minutes(sessions.value[0].start) <= now() || preview.value.target !== remaining.value) {
      throw new Error('时间或运动进度有变化，请返回重新生成。')
    }
    schedule.addWorkouts({ stamp: preview.value.stamp, sessions: sessions.value, taskId: taskId.value, action: prefs.value.action })
    try {
      const windows = prefs.value.windows.filter(w => w.start && w.end && w.start < w.end)
      localStorage.setItem(storage, JSON.stringify({ ...prefs.value, windows }))
    } catch { /* 时段已保存，偏好可重新选择。 */ }
    emit('saved', sessions.value.length)
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
onMounted(() => {
  if (restored && remaining.value >= 5 && prefs.value.windows.some(w => w.enabled && minutes(w.end) > schedule.minutesNow.value + 1)) {
    generate(true)
  }
})
defineExpose({ back, dirty, busy, error, previewing, primary })
</script>

<template>
  <form :id="formId" class="planner" @submit.prevent="preview ? confirm() : generate()">
    <div class="meadow">
      <svg viewBox="0 0 400 116" preserveAspectRatio="none" aria-hidden="true">
        <circle cx="350" cy="30" r="19" fill="#ffda82"/>
        <path fill="#fffef8" d="M214 37q4-11 15-8 8-21 26-4 13-1 16 12Z M363 48q3-12 14-9 9-10 17 0l6 2v7Z"/>
        <path fill="#c9e3b6" d="M0 103Q62 79 160 96T303 81Q369 46 400 61V116H0Z"/>
        <path fill="#abd499" d="M0 116Q50 92 157 104Q246 61 340 95L400 74V116Z"/>
        <path fill="#fff1bf" d="M160 116Q164 97 287 98T400 86V93Q385 104 295 104T218 116Z"/>
        <path d="M368 91l-4-6m5 5 3-9m-1 10 5-4M232 96l-3-6m5 6 2-7" stroke="#56855b" stroke-width="2.5" stroke-linecap="round"/>
      </svg>
      <PetImage pose="running" alt="" class="runner" />
      <div class="summary">
        <span>{{ preview ? (sessions.length ? '为你安排了 ' + sessions.length + ' 次运动' : '今天可安排') : task ? '今天还需安排' : '今天想运动' }}</span>
        <strong>{{ formatNumber(preview ? selected.minutes : remaining) }} <small>分钟</small></strong>
        <span v-if="preview">{{ shortfall > 0 ? '还差 ' + formatNumber(shortfall) + ' 分钟' : '可以完成这次目标' }}</span>
        <template v-else-if="task">
          <span>已完成 {{ formatNumber(task.completed) }} / {{ formatNumber(task.total) }} 分钟</span>
          <progress class="sheet-progress" :value="task.completed" :max="task.total" aria-label="今日运动进度"></progress>
        </template>
        <span v-else>一起找个合适的时间吧</span>
      </div>
    </div>
    <fieldset v-if="!preview" key="settings" class="step" :disabled="busy">
      <label v-if="tasks.length" class="goal">
        <strong>运动目标</strong>
        <select v-model="taskId">
          <option v-for="t in tasks" :key="t.id" :value="t.id">{{ t.title }} · {{ t.total }} 分钟</option>
          <option value="">自定时长</option>
        </select>
      </label>
      <p v-if="reserved" class="hint">已扣除今天接下来安排的 {{ reserved }} 分钟。</p>
      <div v-if="!task || task.type === 'exercise'" class="custom">
        <div class="sheet-segments" role="group" aria-label="运动方式">
          <button v-for="(label,key) in { walk: '步行', run: '跑步' }" :key="key" type="button"
            :aria-pressed="prefs.action === key" @click="prefs.action = key">{{ label }}</button>
        </div>
        <label v-if="!task"><input v-model.number="prefs.custom" type="number" min="5" max="1440" step="5" required aria-label="自定运动分钟数" /> 分钟</label>
        <span v-else class="hint">每次可单独选</span>
      </div>
      <WorkoutWindows :prefs="prefs" :minute="schedule.minutesNow.value" />
    </fieldset>
    <fieldset v-else key="preview" class="step" :disabled="busy">
      <p v-if="preview.automatic" class="hint">已沿用上次的时间偏好，可随时重新调整。</p>
      <template v-if="sessions.length">
        <h3>{{ method === 'optimal' ? '为你推荐' : '优先利用长空档' }}</h3>
        <p v-if="method === 'optimal'" class="hint">{{ recommendationReason(preview.plans) }}</p>
        <ol class="route">
          <li v-for="(s, i) in sessions" :key="s.start">
            <div>
              <strong>{{ s.start }} – {{ s.end }}</strong>
              <span>{{ preview.label }}<template v-if="s.preference >= 4"> · {{ levels[s.preference - 1] }}时段</template></span>
            </div>
            <select v-if="preview.mixed" v-model="selected.sessions[i].workout" :aria-label="s.start + ' 运动方式'">
              <option value="walk">步行</option>
              <option value="run">跑步</option>
            </select>
            <b>{{ s.duration }} 分钟</b>
          </li>
        </ol>
      </template>
      <p v-if="shortfall > 0" class="warning">
        {{ sessions.length ? '可先加入这 ' + selected.minutes + ' 分钟。' : '没有能放下单次运动的空档。' }}
        试试增加可用时段，或在「更多安排偏好」里缩短单次时长。
      </p>
      <button v-if="preview.distinct" type="button" class="alternative" @click="switchPlan">
        <span>{{ method === 'optimal' ? '换个时间安排' : '换回智能推荐' }}</span>
        <b>{{ alternative.minutes }} 分钟 · {{ alternative.sessions.length }} 次</b>
        <small>{{ alternative.sessions.map(s => clock(s.start) + '–' + clock(s.end)).join('、') }}</small>
      </button>
    </fieldset>
  </form>
</template>
<style scoped>
.planner { font-variant-numeric: tabular-nums; padding-top: 4px; }
.meadow { position: relative; isolation: isolate; overflow: hidden; background: linear-gradient(110deg,#edf6db,#daf2ec); border-radius: 19px; }
.meadow svg { position: absolute; width: 100%; height: 100%; inset: 0; z-index: -1; }
.runner { position: absolute; width: 35%; height: 86%; object-fit: contain; bottom: 2%; right: 5%; }
.summary { display: grid; width: 65%; gap: 1px; color: var(--theme-text, #385c43); padding: 13px 14px 22px; font-size: 12px; font-weight: 600; }
.summary strong { color: var(--theme-text, #224d37); font-size: 34px; line-height: 1.12; letter-spacing: -1px; }
.summary small { font-size: 15px; letter-spacing: 0; }
.summary progress { margin-top: 5px; height: 6px; background: #fff9; }
.step { border: 0; margin: 0; padding: 12px 0 0; min-width: 0; }
.goal, .custom { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.goal select { max-width: 69%; text-overflow: ellipsis; }
.goal select, .custom input, .route select { font: inherit; font-size: 16px; color: var(--sheet-ink); background: white; border: 1px solid var(--sheet-line); border-radius: 11px; min-height: 48px; padding: 0 7px; min-width: 0; }
.goal ~ .custom { margin-top: 10px; }
.custom .sheet-segments { flex: 1; margin: 0; }
.custom .sheet-segments button { min-height: 48px; font-size: 14px; }
.custom label { font-size: 14px; color: var(--sheet-subtle); }
.custom input { width: 78px; text-align: center; }
.hint, .warning { font-size: 13px; line-height: 1.6; color: var(--sheet-subtle); }
.warning { background: #f8efd9; color: #714d14; border-radius: 12px; padding: 10px 12px; margin-top: 10px; }
.step h3 { margin: 5px 0 3px; font-size: 17px; }
.route { padding: 0 0 0 10px; list-style: none; margin: 16px 0; }
.route li { display: flex; position: relative; align-items: center; padding: 6px 3px 10px 23px; justify-content: space-between; gap: 10px; }
.route li:not(:last-child)::after { position: absolute; content: ''; top: 22px; bottom: -12px; left: 0; border-left: 2px dashed var(--theme-outline, #aac5a2); }
.route li::before { content: ''; position: absolute; border: 3px solid var(--theme-end, #4e8050); width: 12px; height: 12px; border-radius: 50%; top: 11px; left: -5px; background: #ffda82; }
.route div { flex: 1; min-width: 0; }
.route select { flex: none; }
.route strong { font-size: clamp(15px,4.6vw,19px); font-variant-numeric: tabular-nums; }
.route span { display: block; margin-top: 3px; font-size: 13px; overflow-wrap: anywhere; color: var(--sheet-subtle); }
.route b { font-size: 14px; flex: none; color: var(--sheet-action); }
.alternative { display: grid; grid-template-columns: 1fr auto; align-items: center; width: 100%; text-align: left; gap: 5px; padding: 13px 14px; margin-top: 12px; color: var(--sheet-action); background: var(--sheet-wash); font-size: 14px; font-weight: 700; border-radius: 14px; }
.alternative small { grid-column: 1 / -1; font-size: 13px; font-weight: 500; color: var(--sheet-subtle); }
.planner :deep(select:focus-visible) { outline: 2px solid var(--sheet-action); outline-offset: 1px; }
@media (max-width: 365px) {
  .route li { gap: 5px; padding-left: 14px; }
  .route select { padding-inline: 3px; font-size: 14px; }
  .route b { font-size: 13px; }
  .summary { width: 70%; }
}
@media (prefers-reduced-motion: no-preference) {
  .step { animation: enter-step 190ms ease-out; }
  @keyframes enter-step { from { transform: translateX(14px); opacity: .35; } }
}
</style>
