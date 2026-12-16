import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { shiftDay } from './healthLog.js'

export const stepCounterKey = Symbol('stepCounter')

// 用加速度模长消除手机朝向的影响，连续三个有间隔的波峰才计入步数。
export function createStepDetector() {
  let baseline
  let lastSample
  let lastPeak
  let streak = 0
  let armed = true
  return (magnitude, time) => {
    if (!Number.isFinite(magnitude) || !Number.isFinite(time)) return 0
    const gap = time - lastSample
    lastSample = time
    if (baseline === undefined || gap > 1000 || gap < 0) {
      baseline = magnitude
      lastPeak = undefined
      streak = 0
      armed = true
      return 0
    }
    const delta = magnitude - baseline
    // 采样不均匀时，避免一次延迟的冲击把整个基线拉高。
    baseline += delta * (1 - Math.exp(-Math.min(gap, 80) / 650))
    if (delta < 0.25) armed = true
    if (!armed || delta < 1.15) return 0
    armed = false
    const interval = time - lastPeak
    if (interval < 275) return 0
    lastPeak = time
    streak = interval <= 1200 ? streak + 1 : 1
    return streak === 3 ? 3 : streak > 3 ? 1 : 0
  }
}

export function useStepCounter(userId, today) {
  const key = `health-buddy.steps.v1.user.${userId}`
  const state = ref('off')
  const issue = ref('')
  const storageError = ref(false)
  const dates = computed(() => Array.from({ length: 7 }, (_, i) => shiftDay(today.value, i - 6)))
  const counts = ref({})
  const history = computed(() => dates.value.map(day => ({ day, count: counts.value[day] })))
  const enabled = computed(() => state.value === 'listening' || state.value === 'waiting')
  let detector = createStepDetector()
  let timeout
  let disposed = false

  function read() {
    try {
      const saved = JSON.parse(localStorage.getItem(key) || '{}')
      counts.value = Object.fromEntries(dates.value
        .filter(day => Number.isSafeInteger(saved?.counts?.[day]) && saved.counts[day] >= 0)
        .map(day => [day, saved.counts[day]]))
      return saved?.enabled === true
    } catch {
      storageError.value = true
      return false
    }
  }

  function persist() {
    try {
      localStorage.setItem(key, JSON.stringify({ enabled: enabled.value, counts: counts.value }))
      storageError.value = false
    } catch {
      storageError.value = true
    }
  }

  function handleMotion(event) {
    if (document.hidden) return
    const vector = [event.accelerationIncludingGravity, event.acceleration].find(sample =>
      sample && [sample.x, sample.y, sample.z].every(Number.isFinite))
    if (!vector) return
    const steps = detector(Math.hypot(vector.x, vector.y, vector.z), event.timeStamp)
    if (state.value !== 'listening' || steps) {
      clearTimeout(timeout)
      state.value = 'listening'
      counts.value[today.value] = (counts.value[today.value] ?? 0) + steps
      persist()
    }
  }

  function detach() {
    clearTimeout(timeout)
    window.removeEventListener('devicemotion', handleMotion)
    detector = createStepDetector()
  }

  function listen() {
    detach()
    state.value = 'waiting'
    if (document.hidden) return
    window.addEventListener('devicemotion', handleMotion)
    timeout = setTimeout(() => {
      stop()
      issue.value = '未收到运动数据，请在支持运动传感器的手机上允许访问后重试。'
    }, 6000)
  }

  async function start() {
    issue.value = ''
    if (!window.isSecureContext || !window.DeviceMotionEvent) {
      issue.value = '请用支持运动传感器的手机浏览器，通过 HTTPS 打开。'
      return
    }
    state.value = 'requesting'
    try {
      const motion = window.DeviceMotionEvent
      if (motion.requestPermission && await motion.requestPermission() !== 'granted') throw new Error()
      if (!disposed) listen()
    } catch {
      state.value = 'off'
      issue.value = '未获得运动权限，请允许浏览器访问运动传感器后重试。'
    }
  }

  function stop() {
    detach()
    state.value = 'off'
    persist()
  }

  function visibilityChanged() {
    if (enabled.value) listen()
  }

  function sync(event) {
    if (event.key !== key && event.key !== null) return
    const resume = read()
    if (!resume) {
      detach()
      state.value = 'off'
    } else if (!enabled.value) listen()
  }

  watch(today, () => {
    detector = createStepDetector()
    for (const day of Object.keys(counts.value)) {
      if (!dates.value.includes(day)) delete counts.value[day]
    }
    if (state.value === 'listening') counts.value[today.value] ??= 0
    persist()
  })
  onMounted(() => {
    if (read()) listen()
    document.addEventListener('visibilitychange', visibilityChanged)
    window.addEventListener('storage', sync)
  })
  onUnmounted(() => {
    disposed = true
    detach()
    document.removeEventListener('visibilitychange', visibilityChanged)
    window.removeEventListener('storage', sync)
  })
  return { history, state, enabled, issue, storageError, start, stop }
}
