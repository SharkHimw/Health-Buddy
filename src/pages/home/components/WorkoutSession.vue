<script setup>
import { computed, defineAsyncComponent, inject, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import { devicePrivacyKey } from '../../../data/devicePrivacy.js'
import { androidWorkout, prepareWorkout } from '../../../data/phoneSensors.js'
import { locationHints, useWorkoutSensors } from '../../../data/workoutSensors.js'
import HoldToFinish from './HoldToFinish.vue'
import startIcon from '../../../assets/start.svg'

const WorkoutMap = defineAsyncComponent(() => import('./WorkoutMap.vue'))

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
const { allowed: deviceAccess, userId } = inject(devicePrivacyKey)
const sensors = useWorkoutSensors()
const { distanceKm, route, steps, status, motionMissing } = sensors
const expanded = ref(false)
const online = ref(true)
const leaveDialog = ref(null)
const leaveButton = ref(null)
const finishButton = ref(null)
const serviceNotice = ref('')
const changing = ref(false)
let nativeActive = false
let reading = false
let lastRead = 0
let disposed = false
const paused = computed(() => phase.value === 'paused')
const tracking = computed(() => !paused.value && status.value === 'tracking')
const pose = computed(() => paused.value ? 'workout-paused' : activity.value.id === 'run' ? 'running' : 'walking')
const gps = computed(() => paused.value ? '已暂停' : ({
  waiting: '定位中', tracking: 'GPS 良好', weak: '信号弱', denied: '未授权', disabled: '定位关闭', off: '定位已关',
})[status.value] ?? '无定位')
const hint = computed(() => paused.value
  ? '已暂停记录'
  : tracking.value ? '' : locationHints[status.value])
const estimatedCalories = ref(null)
const distance = computed(() => distanceKm.value?.toFixed(2) ?? (route.length ? '0.00' : '—'))

let timer
let setupId = 0
let motionAllowed = false
let countdownEnd = 0
let activeSince = 0
let accumulatedMs = 0
let startedAt = ''

const duration = computed(() => {
  const hours = Math.floor(elapsedSeconds.value / 3600)
  const minutes = Math.floor(elapsedSeconds.value / 60) % 60
  const seconds = elapsedSeconds.value % 60
  const clock = `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
  return `${String(hours).padStart(2, '0')}:${clock}`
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
  const id = ++setupId
  setPhase('preparing')
  const permission = prepareWorkout(deviceAccess.location).catch(() => false)
  await nextTick()
  if (!dialog.value || id !== setupId) return
  dialog.value.showModal()
  const allowed = await permission
  if (id !== setupId) return
  if (document.hidden) return cancelSetup()
  motionAllowed = allowed
  setPhase('countdown')
  countdownEnd = performance.now() + 3000
  timer = setInterval(tick, 100)
}

function cancelSetup() {
  setupId++
  stopTimer()
  setPhase('idle')
  dialog.value.close()
}

// 串行读取增量，防止定时刷新与结束操作重复追加坐标。
let queue = Promise.resolve()
function command(action) {
  const run = queue.then(async () => {
    const data = await androidWorkout.workout({
      action, owner: userId, startedAt, type: activity.value.id,
      locationEnabled: deviceAccess.location, online: online.value, offset: route.length,
    })
    if (disposed || data.missing) return false
    if (action === 'restore') {
      if (phase.value !== 'idle') return false
      activity.value = activities.find(item => item.id === data.type)
      startedAt = data.startedAt
      online.value = data.online
      nativeActive = true
      setPhase(data.paused ? 'paused' : 'active')
      if (!data.paused) timer = setInterval(tick, 250)
    }
    if (data.offset === route.length) {
      for (const point of data.points) route.push(point)
    }
    status.value = data.status
    distanceKm.value = data.distanceKm ?? null
    steps.value = data.steps ?? null
    motionMissing.value = steps.value == null
    accumulatedMs = data.elapsedMs
    activeSince = Date.now()
    elapsedSeconds.value = Math.floor(data.elapsedMs / 1000)
    serviceNotice.value = data.notification ? '' : '通知已关闭，可在系统设置中开启运动通知'
    return true
  })
  queue = run.catch(() => {})
  return run
}

async function startRecording() {
  if (!androidWorkout) {
    sensors.start(motionAllowed, deviceAccess.location)
    return
  }
  changing.value = true
  try {
    nativeActive = await command('start')
  } catch {
    if (!disposed) {
      serviceNotice.value = '后台服务未启动，锁屏后可能只记录时长。请检查定位或身体活动权限'
      sensors.start(motionAllowed, deviceAccess.location)
    }
  } finally {
    changing.value = false
  }
}

async function refreshWorkout() {
  if (!nativeActive || reading || changing.value || document.hidden) return
  reading = true
  lastRead = Date.now()
  try {
    if (!await command('read')) {
      nativeActive = false
      serviceNotice.value = '系统已停止后台服务，当前仅计时'
    }
  } catch {
    serviceNotice.value = '正在重新读取运动数据…'
  } finally {
    reading = false
  }
}

function tick() {
  const now = performance.now()
  if (phase.value === 'countdown') {
    countdown.value = Math.max(1, Math.ceil((countdownEnd - now) / 1000))
    if (now >= countdownEnd) {
      startedAt = new Date().toISOString()
      activeSince = Date.now()
      accumulatedMs = 0
      elapsedSeconds.value = 0
      expanded.value = false
      sensors.reset()
      serviceNotice.value = ''
      estimatedCalories.value = null
      dialog.value.close()
      setPhase('active')
      startRecording()
      nextTick(() => cardTitle.value?.focus({ preventScroll: true }))
    }
  } else if (phase.value === 'active') {
    if (nativeActive && Date.now() - lastRead >= 1000) refreshWorkout()
    elapsedSeconds.value = Math.floor((accumulatedMs + Math.max(0, Date.now() - activeSince)) / 1000)
  }
}

async function togglePause() {
  if (changing.value) return
  finishButton.value?.cancel()
  const pausing = phase.value === 'active'
  changing.value = true
  try {
    if (nativeActive) {
      if (!await command(pausing ? 'pause' : 'resume')) throw new Error()
    } else if (pausing) {
      accumulatedMs += Math.max(0, Date.now() - activeSince)
      elapsedSeconds.value = Math.floor(accumulatedMs / 1000)
      sensors.stop()
    } else {
      activeSince = Date.now()
      sensors.start(motionAllowed, deviceAccess.location)
    }
    stopTimer()
    setPhase(pausing ? 'paused' : 'active')
    if (!pausing) timer = setInterval(tick, 250)
  } catch {
    serviceNotice.value = '运动状态切换失败，请重试'
  } finally {
    changing.value = false
  }
}

function visibilityChanged() {
  if (document.hidden) {
    if (phase.value === 'countdown') cancelSetup()
    return
  }
  if (phase.value === 'active') {
    tick()
    refreshWorkout()
  }
}

function updateMetrics(metrics) {
  if (phase.value !== 'active') return
  if (Number.isFinite(metrics.distanceKm) && metrics.distanceKm >= 0) {
    distanceKm.value = metrics.distanceKm
  }
  if (Number.isFinite(metrics.estimatedCalories) && metrics.estimatedCalories >= 0) {
    estimatedCalories.value = Math.round(metrics.estimatedCalories)
  }
}

async function finish() {
  if (changing.value || (phase.value !== 'active' && !paused.value)) return
  leaveDialog.value?.close()
  if (nativeActive) {
    changing.value = true
    try {
      await command('finish')
      nativeActive = false
    } catch {
      serviceNotice.value = '无法结束运动，请重试'
      return
    } finally {
      changing.value = false
    }
  } else if (phase.value === 'active') tick()
  stopTimer()
  sensors.stop()
  emit('finish', {
    type: activity.value.id,
    label: activity.value.label,
    startedAt,
    elapsedSeconds: elapsedSeconds.value,
    steps: steps.value,
    distanceKm: distanceKm.value,
    estimatedCalories: estimatedCalories.value,
    route: route.length ? { online: online.value, points: route.slice() } : null,
  })
  setPhase('idle')
  sensors.reset()
}

function goBack() {
  if (expanded.value) {
    expanded.value = false
    return
  }
  finishButton.value?.cancel()
  leaveDialog.value.showModal()
}

watch(() => deviceAccess.location, enabled => {
  if (enabled) return
  if (nativeActive) command('read').catch(() => {})
  else if (phase.value === 'active') sensors.start(motionAllowed, false)
})

onMounted(() => {
  document.addEventListener('visibilitychange', visibilityChanged)
  if (androidWorkout) command('restore').catch(() => {})
})
onUnmounted(() => {
  disposed = true
  if (androidWorkout && startedAt && (nativeActive || changing.value)) command('finish').catch(() => {})
  setupId++
  document.removeEventListener('visibilitychange', visibilityChanged)
  stopTimer()
  sensors.stop()
})
defineExpose({ open, updateMetrics, goBack })
</script>

<template>
  <Transition name="workout">
    <section v-if="phase === 'active' || paused" class="workout-card" aria-labelledby="workout-status">
      <div class="map-area">
        <WorkoutMap v-if="route.length" :route="route" :pose="pose" :tracking="tracking"
          :online="online" :expanded="expanded" @expand="expanded = !expanded" />
        <div v-else class="waiting">
          <PetImage pose="workout-paused" alt="" />
          <p role="status">{{ hint }}</p>
        </div>
        <div class="workout-heading">
          <button type="button" class="back" :aria-label="expanded ? '返回运动数据' : '返回'" @click="goBack">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
          </button>
          <h2 id="workout-status" ref="cardTitle" tabindex="-1">户外{{ activity.label }}</h2>
          <span class="signal" :class="{ tracking }" role="status">
            <svg viewBox="0 0 20 18" aria-hidden="true"><path d="M3 15v-3m7 3V8m7 7V3" /></svg>
            {{ gps }}
          </span>
        </div>
        <span v-if="serviceNotice" class="map-hint" role="status">{{ serviceNotice }}</span>
        <span v-else-if="route.length && hint" class="map-hint" role="status">{{ hint }}</span>
      </div>

      <div class="dashboard">
        <button v-if="expanded" type="button" class="compact" @click="expanded = false">
          {{ distance }} 公里　{{ duration }}　{{ paused ? '已暂停' : '运动中' }} ︿
        </button>
        <template v-else>
          <div class="handle"></div>
          <div class="workout-distance">
            <strong>{{ distance }}</strong>
            <span>公里</span>
          </div>
          <dl class="workout-metrics">
            <div><dt>运动时长</dt><dd>{{ duration }}</dd></div>
            <div><dt>平均配速</dt><dd>{{ pace }}</dd></div>
            <div v-if="estimatedCalories != null"><dt>千卡</dt><dd>{{ estimatedCalories }}</dd></div>
            <div v-else><dt>{{ motionMissing && !paused ? '暂无步数' : '本次步数' }}</dt><dd>{{ steps ?? '—' }}</dd></div>
          </dl>
          <svg class="meadow" viewBox="0 0 400 80" preserveAspectRatio="none" aria-hidden="true">
            <circle cx="306" cy="23" r="16" fill="#ffe297"/>
            <path fill="white" d="M39 33q2-7 9-6 7-15 18-3 10-2 12 9Z M173 24q3-9 11-7 8-17 21-3 10-2 14 10Z M326 38q3-7 10-5 7-14 18-3 10-2 12 8Z"/>
            <path fill="#d6ecc1" d="M0 52Q43 40 102 60Q191 25 294 53Q369 31 400 45V80H0Z"/>
            <path fill="#bddd9f" d="M0 53Q52 39 144 63T298 50L400 65V80H0Z"/>
            <path fill="#a8d584" d="M0 65Q73 79 154 61T306 57Q350 59 400 44V80H0Z"/>
            <path fill="#fff0b7" d="M148 80Q165 61 234 60T299 48Q298 59 247 64T193 80Z"/>
            <path d="M58 72l-3-7m6 7 2-10m1 10 3-4M138 60l-3-5m6 5 1-7M219 74l-3-5m6 5 1-8M343 65l-4-8m7 8 1-10m2 10 4-6" fill="none" stroke="#57875b" stroke-width="2.4" stroke-linecap="round"/>
          </svg>
          <div class="workout-buttons">
            <button type="button" class="pause-button" @click="togglePause">
              <img v-if="paused" :src="startIcon" alt="" />
              <span v-else aria-hidden="true" class="pause-icon"></span>
              {{ paused ? '继续' : '暂停' }}
            </button>
            <HoldToFinish ref="finishButton" @finish="finish" />
          </div>
        </template>
      </div>
    </section>
  </Transition>

  <dialog ref="leaveDialog" class="editor workout-dialog" aria-labelledby="leave-title" @close="leaveButton?.cancel()">
    <h2 id="leave-title">结束本次{{ activity.label }}？</h2>
    <div class="workout-buttons">
      <button type="button" class="pause-button" @click="leaveDialog.close()">返回运动</button>
      <HoldToFinish ref="leaveButton" @finish="finish" />
    </div>
  </dialog>

  <dialog ref="dialog" class="editor workout-dialog" aria-labelledby="workout-dialog-title" @cancel.prevent="cancelSetup">
    <h2 id="workout-dialog-title">准备{{ activity.label }}</h2>
    <template v-if="deviceAccess.location">
      <p class="sensor-hint">定位用于记录里程和轨迹，运动传感器用于计步。</p>
      <label class="network"><input v-model="online" type="checkbox" />联网加载地图</label>
      <p class="sensor-hint">{{ online ? '联网底图由 OpenFreeMap 或 OpenStreetMap 提供。' : '仅在本机网格上显示运动轨迹。' }}</p>
    </template>
    <p v-else class="sensor-hint">运动定位已关闭，本次仅计时和计步。</p>
    <p class="sensor-hint">{{ androidWorkout ? '锁屏后继续记录。允许通知后，可在锁屏查看运动数据。' : '切到后台仍会计时，浏览器可能限制定位和计步。' }}</p>
    <p v-if="phase === 'preparing'" role="status">正在检查权限…</p>
    <div v-else class="countdown" role="status" aria-atomic="true">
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
  color: var(--theme-ink, #13361c);
  background: var(--theme-tint, #e5f0db);
  font-variant-numeric: tabular-nums;
}
.map-area { position: relative; isolation: isolate; flex: 1 0 290px; overflow: hidden; }
.waiting {
  position: absolute;
  inset: 0;
  display: grid;
  justify-items: center;
  align-content: center;
  padding: 30px 24px 0;
  text-align: center;
  font-weight: 700;
  background: radial-gradient(ellipse at center, var(--theme-wash, #f8fbec) 5%, var(--theme-soft, #deedd6) 78%);
}
.waiting img { width: min(40cqi, 19dvh); margin-bottom: 9px; }
.workout-heading {
  position: absolute;
  inset: 0 0 auto;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  padding: 15px 14px 21px;
  background: linear-gradient(#f8fbf0bf, transparent);
  pointer-events: none;
}
.workout-heading h2 {
  margin: 0;
  color: inherit;
  font-family: inherit;
  font-size: clamp(20px, 6cqi, 26px);
  font-weight: 900;
  text-shadow: 0 1px 6px white, 0 0 12px white;
  outline: none;
}
.back, .signal, .map-hint {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--theme-text, #335934);
  border-radius: 30px;
  background: #fffef8f5;
  box-shadow: 0 3px 12px #29442626;
}
.back { width: 44px; height: 44px; pointer-events: auto; }
.back svg, .signal svg { width: 22px; fill: none; stroke: currentColor; stroke-width: 3; stroke-linecap: round; stroke-linejoin: round; }
.signal { justify-self: end; gap: 5px; padding: 7px 9px; font-size: clamp(12px, 3.4cqi, 14px); font-weight: 800; }
.signal svg { width: 16px; stroke-width: 5; color: #aa7539; }
.tracking svg { color: #28953a; }
.map-hint { position: absolute; top: 65px; left: 50%; transform: translateX(-50%); padding: 6px 12px; width: max-content; max-width: 92%; font-size: 13px; }
.dashboard {
  position: relative;
  margin-top: -24px;
  border-radius: 30px 30px 0 0;
  padding-bottom: max(12px, env(safe-area-inset-bottom));
  background: var(--theme-surface, #fbfbf4);
  box-shadow: 0 -4px 18px #1e451019;
  text-align: center;
}
.handle { width: 44px; height: 5px; border-radius: 8px; margin: 12px auto 0; background: var(--theme-outline, #92aa85); }
.compact { width: 100%; padding: 16px 0 4px; font-weight: 800; background: transparent; }
.workout-distance { display: flex; align-items: baseline; justify-content: center; gap: 9px; margin: clamp(5px, 1.4dvh, 16px) 0; }
.workout-distance strong {
  font: 900 clamp(50px, min(20cqi, 10.5dvh), 88px)/1.13 'Arial Black', system-ui, sans-serif;
  letter-spacing: -.05em;
}
.workout-distance span { font-size: 20px; font-weight: 900; }
.workout-metrics { display: grid; grid-template-columns: repeat(3, 1fr); margin: 0 8px; }
.workout-metrics > div { display: flex; flex-direction: column-reverse; justify-content: flex-end; min-width: 0; }
.workout-metrics > div + div { border-left: 1px solid var(--theme-line, #d6e3cc); }
.workout-metrics dt { color: var(--theme-muted, #557350); font-size: clamp(12px, 3.6cqi, 16px); font-weight: 700; margin-top: 2px; }
.workout-metrics dd { margin: 0; font: 850 clamp(15px, 5.3cqi, 24px)/1.25 system-ui, sans-serif; letter-spacing: -.03em; }
.meadow { width: 100%; height: clamp(40px, 9.5dvh, 91px); display: block; }
.workout-buttons { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin: 13px 15px 0; }
.workout-buttons button {
  display: flex;
  min-height: 50px;
  align-items: center;
  justify-content: center;
  gap: 9px;
  border-radius: 15px;
  font-size: 18px;
  font-weight: 800;
}
.workout-buttons img { width: 20px; height: 20px; }
.pause-button { background: var(--theme-text, #2e5836); color: white; }
.pause-icon { width: 13px; height: 17px; border-inline: 5px solid; border-radius: 2px; }
.pause-button img { filter: brightness(0) invert(1); }
.sensor-hint { margin: 9px auto; max-width: 22em; color: var(--muted); font-size: 13px; line-height: 1.5; }
.network { display: inline-flex; gap: 5px; align-items: center; font-weight: 700; }
.network input { width: 17px; height: 17px; accent-color: var(--theme-text, #345c35); }

.workout-dialog { text-align: center; }
.workout-dialog .workout-buttons { margin-inline: 0; gap: 8px; }
.workout-dialog .workout-buttons button { font-size: 15px; gap: 5px; padding-inline: 3px; }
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
