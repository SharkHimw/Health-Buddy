import { computed, onUnmounted, ref, watch } from 'vue'

export const petHealthKey = Symbol('petHealth')
export const healthNames = { healthy: '健康', sick: '生病', recovering: '恢复中' }
export const sleepNames = { good: '精神很好', fair: '一般般', poor: '没睡好' }

export function describeHealth(report) {
  const { status, fullness, mood } = report
  const aching = fullness >= 90
  const pose = aching ? 'tummy' : status === 'healthy' ? 'awake' : status
  const phrase = aching ? '肚子有点撑，让我揉一揉～'
    : status === 'sick' ? '有点没精神，想靠着你歇一会儿。'
    : status === 'recovering' ? '今天好多啦，慢慢来吧～'
    : fullness < 20 ? '我的肚子咕咕叫啦～' : ''
  return {
    ...report, phrase, pose, label: healthNames[status],
    moodLabel: mood >= 85 ? '非常开心' : mood >= 65 ? '开心' : mood >= 45 ? '平静' : mood >= 25 ? '低落' : '难过',
    satiety: aching ? '吃撑了' : fullness >= 80 ? '吃饱了' : fullness >= 40 ? '很舒服' : fullness >= 20 ? '有点饿' : '非常饿',
    foodColor: aching || fullness < 20 ? '#bd5747' : fullness < 40 ? '#b47a27' : '#538043',
    color: { healthy: '#538043', sick: '#bd5747', recovering: '#bc822c' }[status],
  }
}

export function careSchedule(items) {
  const active = items.filter(item => !item.automatic && !item.unavailable)
  const times = list => list.map(({ range }) => ({ start: range.start, end: range.end }))
  return {
    meals: times(active.filter(item => item.type === 'meal')),
    sleepWindows: times(active.filter(item => item.action === 'rest' && item.sleep)),
  }
}

export function createPetHealth(request, log, schedule, pet) {
  const report = ref(null)
  const preview = ref(null)
  const error = ref('')
  const busy = ref(false)
  const state = computed(() => describeHealth({
    status: 'healthy', health: 85, mood: pet.mood ?? 68, fullness: Math.min(79, pet.fullness ?? 64),
    sleep: '', windows: [], stock: {}, workoutMinutes: 0, change: 0, ...report.value, ...preview.value,
  }))
  let queue = Promise.resolve()
  let disposed = false
  let sentSchedule = ''
  onUnmounted(() => { disposed = true })

  // 一次只提交一项照料操作，避免较早的读取覆盖刚保存的状态。
  function sync(action) {
    queue = queue.then(async () => {
      if (disposed) return false
      try {
        const next = await request('/api/pet-health', action ? {
          method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(action),
        } : {})
        if (!next || !Object.hasOwn(healthNames, next.status) || !Array.isArray(next.windows))
          throw new Error('暂时无法读取小鹅的健康状态')
        if (action?.kind === 'schedule') sentSchedule = JSON.stringify(action)
        report.value = next
        error.value = ''
        return true
      } catch (failure) {
        error.value = failure.message
        return false
      }
    })
    return queue
  }

  function refresh() {
    if (log.loading.value || document.hidden) return
    if (log.loadError.value) return sync()
    const action = { kind: 'schedule', ...careSchedule(schedule.activeTimeline.value) }
    const key = JSON.stringify(action)
    const needsSync = key !== sentSchedule && (sentSchedule || action.meals.length || action.sleepWindows.length)
    return sync(needsSync ? action : null)
  }

  watch(log.today, () => { sentSchedule = '' })
  watch([log.loading, log.entries, log.plans, schedule.activeTimeline, schedule.minutesNow, log.today], refresh, { immediate: true })
  document.addEventListener('visibilitychange', refresh)
  onUnmounted(() => document.removeEventListener('visibilitychange', refresh))

  async function act(kind, value, id) {
    if (busy.value || preview.value) return false
    busy.value = true
    try { return await sync({ kind, value, id }) }
    finally { busy.value = false }
  }
  const history = () => request('/api/pet-health/history')
  return { state, error, busy, preview, report, act, refresh, history }
}
