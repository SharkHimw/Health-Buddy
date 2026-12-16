<script setup>
import { computed, nextTick, onUnmounted, ref } from 'vue'
import finishIcon from '../../../assets/finish.svg'
import startIcon from '../../../assets/start.svg'
import stopIcon from '../../../assets/stop.svg'

const emit = defineEmits(['state-change', 'finish'])
const activities = [
  { id: 'walk', label: '步行' },
  { id: 'run', label: '跑步' },
]
const dialog = ref(null)
const cardTitle = ref(null)
const phase = ref('idle')
const activity = ref(activities[0])
const countdown = ref(3)
const elapsedSeconds = ref(0)
const distanceKm = ref(null)
const estimatedCalories = ref(null)

let timer
let countdownEnd = 0
let activeSince = 0
let accumulatedMs = 0
let startedAt = ''

const duration = computed(() => {
  const hours = Math.floor(elapsedSeconds.value / 3600)
  const minutes = Math.floor(elapsedSeconds.value / 60) % 60
  const seconds = elapsedSeconds.value % 60
  const clock = `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
  return hours ? `${hours}:${clock}` : clock
})

const pace = computed(() => {
  if (!distanceKm.value || !elapsedSeconds.value) return '—'
  const secondsPerKm = Math.round(elapsedSeconds.value / distanceKm.value)
  const minutes = Math.floor(secondsPerKm / 60)
  const seconds = String(secondsPerKm % 60).padStart(2, '0')
  return `${minutes}′${seconds}″`
})

function setPhase(nextPhase) {
  phase.value = nextPhase
  emit('state-change', { phase: nextPhase, type: activity.value.id })
}

function stopTimer() {
  clearInterval(timer)
  timer = undefined
}

async function open(type = 'walk') {
  if (phase.value !== 'idle') return
  const selected = activities.find(option => option.id === type)
  if (!selected) return
  activity.value = selected
  countdown.value = 3
  setPhase('countdown')
  await nextTick()
  if (!dialog.value) return
  dialog.value.showModal()
  countdownEnd = performance.now() + 3000
  timer = setInterval(tick, 100)
}

function cancelSetup() {
  stopTimer()
  setPhase('idle')
  dialog.value.close()
}

function tick() {
  const now = performance.now()
  if (phase.value === 'countdown') {
    countdown.value = Math.max(1, Math.ceil((countdownEnd - now) / 1000))
    if (now >= countdownEnd) {
      startedAt = new Date().toISOString()
      activeSince = now
      accumulatedMs = 0
      elapsedSeconds.value = 0
      distanceKm.value = null
      estimatedCalories.value = null
      dialog.value.close()
      setPhase('active')
      nextTick(() => cardTitle.value?.focus({ preventScroll: true }))
    }
  } else if (phase.value === 'active') {
    elapsedSeconds.value = Math.floor((accumulatedMs + now - activeSince) / 1000)
  }
}

function togglePause() {
  if (phase.value === 'active') {
    accumulatedMs += performance.now() - activeSince
    elapsedSeconds.value = Math.floor(accumulatedMs / 1000)
    stopTimer()
    setPhase('paused')
  } else if (phase.value === 'paused') {
    activeSince = performance.now()
    setPhase('active')
    timer = setInterval(tick, 100)
  }
}

// 定位接入后，传入本次运动累计公里数和可选的热量估算。
function updateMetrics(metrics) {
  if (phase.value !== 'active') return
  if (Number.isFinite(metrics.distanceKm) && metrics.distanceKm >= 0) {
    distanceKm.value = metrics.distanceKm
  }
  if (Number.isFinite(metrics.estimatedCalories) && metrics.estimatedCalories >= 0) {
    estimatedCalories.value = Math.round(metrics.estimatedCalories)
  }
}

function finish() {
  if (phase.value === 'active') tick()
  stopTimer()
  emit('finish', {
    type: activity.value.id,
    label: activity.value.label,
    startedAt,
    elapsedSeconds: elapsedSeconds.value,
    distanceKm: distanceKm.value,
    estimatedCalories: estimatedCalories.value,
  })
  setPhase('idle')
}

onUnmounted(stopTimer)
defineExpose({ open, updateMetrics })
</script>

<template>
  <Transition name="workout">
    <section v-if="phase === 'active' || phase === 'paused'" class="workout-card" aria-labelledby="workout-status">
      <div class="workout-heading">
        <h2 id="workout-status" ref="cardTitle" tabindex="-1" class="workout-status" :class="{ paused: phase === 'paused' }">
          {{ activity.label }}{{ phase === 'paused' ? '已暂停' : '中' }}
        </h2>
        <dl class="workout-duration">
          <dt>本次时长</dt>
          <dd>{{ duration }}</dd>
        </dl>
      </div>

      <div class="workout-distance">
        <p>总距离</p>
        <div><strong>{{ distanceKm === null ? '—' : distanceKm.toFixed(2) }}</strong> <span>公里</span></div>
      </div>

      <dl class="workout-metrics">
        <div><dt>预计消耗</dt><dd>{{ estimatedCalories ?? '—' }} <small>千卡</small></dd></div>
        <div><dt>平均配速</dt><dd>{{ pace }} <small>/公里</small></dd></div>
      </dl>

      <div class="workout-buttons">
        <button type="button" class="pause-button" @click="togglePause">
          <img :src="phase === 'paused' ? startIcon : stopIcon" alt="" />
          {{ phase === 'paused' ? '继续' : '暂停' }}
        </button>
        <button type="button" class="finish-button" @click="finish">
          <img :src="finishIcon" alt="" />
          结束
        </button>
      </div>
    </section>
  </Transition>

  <dialog ref="dialog" class="editor workout-dialog" aria-labelledby="workout-dialog-title" @cancel.prevent="cancelSetup">
    <h2 id="workout-dialog-title">准备{{ activity.label }}</h2>
    <div class="countdown" role="status" aria-atomic="true">
      <span v-if="phase === 'countdown'" :key="countdown">{{ countdown }}</span>
    </div>
    <button type="button" class="cancel-workout" @click="cancelSetup">取消</button>
  </dialog>
</template>

<style scoped>
.workout-card {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: 23px;
  margin: 0;
  padding: 16px max(var(--page-inset), 18px) max(20px, env(safe-area-inset-bottom));
  background: var(--paper);
}

.workout-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.workout-duration {
  flex: none;
  min-width: 112px;
  margin: 0;
  padding: 8px 15px;
  border: 1px solid #d7e2ce;
  border-radius: 17px;
  background: #e8efdf;
  text-align: center;
}

.workout-duration dt { color: var(--muted); font-size: 12px; font-weight: 650; }
.workout-duration dd {
  margin: 1px 0 0;
  color: var(--deep-leaf);
  font-size: clamp(22px, 6.5cqi, 28px);
  font-weight: 850;
  font-variant-numeric: tabular-nums;
  line-height: 1.2;
}

.workout-status {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  color: #254324;
  font: inherit;
  font-size: 19px;
  font-weight: 800;
}

.workout-status::before {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #6a9747;
  content: '';
}

.workout-status.paused::before { background: #b88b41; }
.workout-distance { text-align: center; }
.workout-distance p { color: var(--muted); font-size: 16px; font-weight: 700; }
.workout-distance div { color: var(--deep-leaf); }
.workout-distance strong {
  font-size: clamp(42px, 16cqi, 76px);
  font-weight: 900;
  font-variant-numeric: tabular-nums;
  line-height: 1.15;
}
.workout-distance span { font-size: 20px; font-weight: 800; }

.workout-metrics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin: 0;
  text-align: center;
}

.workout-metrics > div { min-width: 0; padding-inline: 2px; }
.workout-metrics > div + div { border-inline-start: 1px solid #ced9c4; }
.workout-metrics dt { color: var(--muted); font-size: 12px; font-weight: 650; }
.workout-metrics dd {
  margin: 3px 0 0;
  color: var(--deep-leaf);
  font-size: clamp(14px, 4.4cqi, 23px);
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}
.workout-metrics small { font-size: 10px; white-space: nowrap; }

.workout-buttons {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
}
.workout-buttons button {
  display: flex;
  min-height: 49px;
  align-items: center;
  justify-content: center;
  gap: 9px;
  border-radius: 14px;
  font-size: 17px;
  font-weight: 800;
}
.workout-buttons img { width: 21px; height: 21px; object-fit: contain; }
.workout-buttons .pause-button { background: #537c39; color: white; }
.pause-button img { filter: brightness(0) invert(1); }
.workout-buttons .finish-button { border: 1px solid #63854b; background: transparent; }

.workout-dialog { text-align: center; }
.cancel-workout { min-height: 42px; padding: 4px 13px; border-radius: 9px; background: transparent; color: var(--muted); }
.countdown { display: grid; min-height: 110px; place-items: center; color: var(--deep-leaf); font-size: 65px; font-weight: 900; }
.countdown span { animation: countdown-pop 350ms ease-out; }
.workout-enter-active { transition: opacity 180ms ease, transform 180ms ease; }
.workout-enter-from { opacity: 0; transform: translateY(6px); }

@keyframes countdown-pop {
  from { opacity: 0; transform: scale(.8); }
  to { opacity: 1; transform: scale(1); }
}

@media (prefers-reduced-motion: reduce) {
  .countdown span { animation: none; }
  .workout-enter-active { transition: none; }
}
</style>
