import { computed, inject, onMounted, onUnmounted, ref } from 'vue'

const healthLogKey = Symbol('healthLog')
const baseStorageKey = 'health-buddy.health-log.v1'

export const planPeriods = { day: '今天', week: '周计划', stage: '阶段目标' }
export const planTypes = {
  exercise: { label: '运动', unit: '分钟', targetLabel: '目标分钟数', defaultTarget: 30 },
  walk: { label: '步行', unit: '分钟', targetLabel: '目标分钟数', defaultTarget: 15 },
  run: { label: '跑步', unit: '分钟', targetLabel: '目标分钟数', defaultTarget: 10 },
  meal: { label: '饮食记录', unit: '餐', targetLabel: '目标餐数', defaultTarget: 1 },
  general: { label: '普通任务', unit: '项', targetLabel: '目标次数', defaultTarget: 1 },
}

export function isRunOrWalkPlan(type) {
  return type === 'run' || type === 'walk'
}

export function isWorkoutPlan(type) {
  return ['exercise', 'walk', 'run'].includes(type)
}

export function planTarget(type, metric) {
  return isWorkoutPlan(type) && metric === 'distance'
    ? { ...planTypes[type], unit: '公里', targetLabel: '目标公里数', defaultTarget: 3, step: 0.01 }
    : { ...planTypes[type], step: 1 }
}

export const virtualFoods = [
  { id: 'oats', name: '燕麦团', fullness: 6, stock: 3 },
  { id: 'berries', name: '蓝莓粒', fullness: 4, stock: 3 },
  { id: 'pumpkin', name: '南瓜小饼', fullness: 8, stock: 2 },
]

function localTime(value) {
  const date = new Date(value)
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${hours}:${minutes}`
}

export const formatNumber = new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 2 }).format
export const formatDateTime = new Intl.DateTimeFormat('zh-CN', {
  month: 'long', day: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
}).format

export function formatDuration(seconds) {
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor(seconds / 60) % 60
  const remainder = seconds % 60
  return hours ? `${hours} 小时 ${minutes} 分 ${remainder} 秒` : `${minutes} 分 ${remainder} 秒`
}

export function periodKey(value, period) {
  const date = new Date(value)
  if (period === 'week') date.setDate(date.getDate() - (date.getDay() + 6) % 7)
  if (period === 'month') date.setDate(1)
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

function dateFromKey(key) {
  return new Date(key + 'T12:00:00')
}

export function shiftDay(key, offset) {
  const date = dateFromKey(key)
  date.setDate(date.getDate() + offset)
  return periodKey(date, 'day')
}

function validDateKey(key) {
  return typeof key === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(key) && periodKey(dateFromKey(key), 'day') === key
}

export function planWeekStart(offset = 0, date = new Date()) {
  return shiftDay(periodKey(date, 'week'), offset * 7)
}

export function planDates(plan) {
  if (plan.period === 'stage') return { startDate: plan.startDate, endDate: plan.endDate }
  return { startDate: plan.periodKey, endDate: plan.period === 'week' ? shiftDay(plan.periodKey, 6) : plan.periodKey }
}

function planStatus({ startDate, endDate }, day) {
  return day < startDate ? 'upcoming' : day > endDate ? 'past' : 'active'
}

function normalizePlan(plan) {
  if (plan.period !== 'month') return plan
  const last = dateFromKey(plan.periodKey)
  last.setMonth(last.getMonth() + 1, 0)
  return { ...plan, period: 'stage', startDate: plan.periodKey, endDate: periodKey(last, 'day') }
}

function scheduledTasks(plan) {
  return plan.tasks.flatMap(task => task.weekdays.map(day => {
    const date = shiftDay(plan.periodKey, day - 1)
    return {
      ...task,
      id: [plan.id, task.id, date].join(':'),
      weekPlanId: plan.id,
      weekTaskId: task.id,
      period: 'day',
      periodKey: date,
      checkIns: task.checkIns?.[date] ?? 0,
    }
  }))
}

function withProgress(raw, entries, today) {
  const plan = normalizePlan(raw)
  const status = planStatus(planDates(plan), today)
  if (!plan.tasks) return { ...planProgress(plan, entries), status }

  const occurrences = scheduledTasks(plan).map(task => ({
    ...planProgress(task, entries),
    status: planStatus(planDates(task), today),
  })).sort((left, right) => left.periodKey.localeCompare(right.periodKey))
  const completed = occurrences.filter(task => task.done).length
  return { ...plan, occurrences, status, completed, total: occurrences.length, done: completed === occurrences.length }
}

function canEditTask(previous, next) {
  return !isRunOrWalkPlan(previous?.type) || (isRunOrWalkPlan(next.type) &&
    previous.total === next.total && (previous.metric ?? 'minutes') === next.metric)
}

function taskFields(task) {
  const title = task.title?.trim()
  if (!title || !Object.hasOwn(planTypes, task.type) || !Number.isFinite(task.total) || task.total <= 0) return null
  const mealWindows = task.type === 'meal'
    ? [...(task.mealWindows ?? [])].sort((a, b) => a.start.localeCompare(b.start))
    : []
  const time = /^(?:[01]\d|2[0-3]):[0-5]\d$/
  if (mealWindows.some(({ start, end }, index) => !time.test(start) || !time.test(end) ||
    end <= start || (index > 0 && mealWindows[index - 1].end > start))) return null
  return {
    title,
    type: task.type,
    total: task.total,
    metric: isWorkoutPlan(task.type) && task.metric === 'distance' ? 'distance' : 'minutes',
    mealWindows,
  }
}

export function newId() {
  return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`
}

export function workoutMinutes(records) {
  const seconds = records.reduce((total, record) => total + record.elapsedSeconds, 0)
  return Math.floor(seconds / 6) / 10
}

export function optionalTotal(records, key) {
  const values = records.map(record => record[key]).filter(Number.isFinite)
  return values.length ? values.reduce((total, value) => total + value, 0) : null
}

function planProgress(plan, entries) {
  const dates = planDates(plan)
  const matching = entries.filter(entry => {
    if (planStatus(dates, periodKey(entry.at, 'day')) !== 'active') return false
    if (plan.type === 'meal') {
      if (entry.kind !== 'meal' || entry.source === '演示识别') return false
      const time = localTime(entry.at)
      return !plan.mealWindows?.length || plan.mealWindows.some(window => window.start <= time && time < window.end)
    }
    return entry.kind === 'workout' && (plan.type === 'exercise' || plan.type === entry.type)
  })
  const isWorkout = isWorkoutPlan(plan.type)
  const distanceKm = isWorkout ? optionalTotal(matching, 'distanceKm') : null
  let completed = plan.checkIns ?? 0
  if (plan.type === 'meal') completed = completedMeals(matching, plan.mealWindows)
  if (isWorkout) completed = plan.metric === 'distance' ? Math.round((distanceKm ?? 0) * 1e6) / 1e6 : workoutMinutes(matching)

  return {
    ...plan,
    completed,
    done: completed >= plan.total,
    startedAt: isWorkout ? matching.at(-1)?.at : null,
    distanceKm,
    estimatedCalories: isWorkout ? optionalTotal(matching, 'estimatedCalories') : null,
  }
}

function completedMeals(entries, windows) {
  if (!windows?.length) return entries.length
  const filledSlots = new Set()
  for (const entry of entries) {
    const time = localTime(entry.at)
    const slot = windows.find(window => window.start <= time && time < window.end)
    if (slot) filledSlots.add(`${periodKey(entry.at, 'day')}:${slot.start}`)
  }
  return filledSlots.size
}

export function createHealthLog({ userId, api } = {}) {
  const storageKey = userId ? `${baseStorageKey}.user.${userId}` : baseStorageKey
  const importKey = storageKey + '.mysql-import'
  const now = ref(new Date())
  const storageAvailable = ref(true)
  const loading = ref(Boolean(api))
  const loadError = ref('')
  const importNotice = ref('')
  const emptyLog = {
    entries: [],
    plans: [
      ['walk', '今日步行', 15],
      ['meal', '记录一餐', 1],
      ['run', '今日跑步', 10],
    ].map(([type, title, total]) => ({
      id: newId(), type, title, total, period: 'day', periodKey: periodKey(now.value, 'day'), checkIns: 0,
    })),
  }

  function readStoredLog() {
    if (!storageAvailable.value) return null
    try {
      const raw = localStorage.getItem(storageKey)
      if (!raw) return null
      const next = JSON.parse(raw)
      return Array.isArray(next?.entries) && Array.isArray(next?.plans) ? next : null
    } catch {
      storageAvailable.value = false
      return null
    }
  }

  const stored = readStoredLog()
  const state = ref(api ? { ...stored, entries: [], plans: [] } : (stored ?? emptyLog))
  let queue = Promise.resolve()
  let refreshRequest
  let disposed = false
  let imported = false

  function enqueue(action) {
    const request = queue.then(() => {
      if (disposed) throw new Error('页面已关闭，请重新打开')
      return action()
    })
    queue = request.catch(() => {})
    return request
  }

  async function importLegacy() {
    if (imported) return
    let alreadyImported = null
    if (storageAvailable.value) {
      try { alreadyImported = localStorage.getItem(importKey) } catch { storageAvailable.value = false }
    }
    if (alreadyImported !== null) {
      imported = true
      if (Number(alreadyImported) > 0) importNotice.value = `${alreadyImported} 条旧数据格式不兼容，仍保留在原浏览器中。`
      return
    }
    const legacy = readStoredLog()
    let skipped = 0
    async function importItem(save) {
      if (disposed) throw new Error('页面已关闭，请重新打开')
      try { await save() } catch (failure) {
        if (failure.status === 410) return
        if (failure.status !== 400) throw failure
        skipped++
      }
    }
    for (const plan of legacy?.plans ?? []) {
      if (!plan || typeof plan !== 'object') { skipped++; continue }
      await importItem(() => api.savePlan(normalizePlan(plan), { create: true, importing: true }))
    }
    for (const entry of legacy?.entries ?? []) {
      if (!entry || (entry.kind !== 'workout' && entry.kind !== 'meal')) { skipped++; continue }
      await importItem(() => api.saveEntry(entry, { importing: true }))
    }
    imported = true
    if (skipped) importNotice.value = `${skipped} 条旧数据格式不兼容，仍保留在原浏览器中。`
    if (storageAvailable.value) {
      try { localStorage.setItem(importKey, String(skipped)) } catch { storageAvailable.value = false }
    }
  }

  function refresh() {
    if (!api || disposed) return
    if (refreshRequest) return refreshRequest
    loading.value = true
    loadError.value = ''
    refreshRequest = enqueue(async () => {
      await importLegacy()
      const saved = await api.read()
      if (!disposed) state.value = { ...state.value, ...saved }
    }).catch(failure => {
      if (!disposed) loadError.value = failure.message
    }).finally(() => {
      loading.value = false
      refreshRequest = null
    })
    return refreshRequest
  }

  function commit(update) {
    const disk = readStoredLog()
    const current = api && disk
      ? { ...state.value, virtualStock: disk.virtualStock, petFeeding: disk.petFeeding }
      : (disk ?? state.value)
    const next = update(current)
    state.value = next
    if (!storageAvailable.value) return
    try {
      // 旧数据留在原位置作为备份，新计划和新记录以服务端为准。
      const saved = api ? { ...(disk ?? { entries: [], plans: [] }), virtualStock: next.virtualStock, petFeeding: next.petFeeding } : next
      localStorage.setItem(storageKey, JSON.stringify(saved))
    } catch {
      storageAvailable.value = false
    }
  }

  let clockTimer
  let mounted = false
  function refreshClock() {
    now.value = new Date()
    if (!mounted) return
    clearTimeout(clockTimer)
    clockTimer = setTimeout(refreshClock, 60000 - now.value.getTime() % 60000)
  }

  function refreshVisibleClock() {
    if (!document.hidden) refreshClock()
  }

  function refreshFromStorage(event) {
    if (event.key !== storageKey) return
    const next = readStoredLog()
    if (!next) return
    state.value = api ? { ...state.value, virtualStock: next.virtualStock, petFeeding: next.petFeeding } : next
  }

  onMounted(() => {
    mounted = true
    refreshClock()
    document.addEventListener('visibilitychange', refreshVisibleClock)
    window.addEventListener('focus', refreshClock)
    window.addEventListener('storage', refreshFromStorage)
    if (api) {
      refresh()
      window.addEventListener('online', refresh)
      window.addEventListener('focus', refresh)
    }
  })
  onUnmounted(() => {
    mounted = false
    disposed = true
    clearTimeout(clockTimer)
    document.removeEventListener('visibilitychange', refreshVisibleClock)
    window.removeEventListener('focus', refreshClock)
    window.removeEventListener('storage', refreshFromStorage)
    window.removeEventListener('online', refresh)
    window.removeEventListener('focus', refresh)
  })

  const entries = computed(() => [...state.value.entries].sort((left, right) => Date.parse(right.at) - Date.parse(left.at)))
  const today = computed(() => periodKey(now.value, 'day'))
  const workoutMinutesToday = computed(() => workoutMinutes(entries.value.filter(entry =>
    entry.kind === 'workout' && periodKey(entry.at, 'day') === today.value)))
  const plans = computed(() => state.value.plans.map(plan => withProgress(plan, entries.value, today.value)))
  const currentPlans = computed(() => plans.value.filter(plan => plan.status === 'active'))
  const hasWorkoutTasks = computed(() => plans.value.some(plan =>
    (plan.occurrences ?? [plan]).some(task =>
      isWorkoutPlan(task.type) && task.status !== 'past' && !task.done)))
  const todayPlans = computed(() => [
    ...currentPlans.value.flatMap(plan => plan.occurrences?.filter(task => task.periodKey === today.value) ?? []),
    ...currentPlans.value.filter(plan => plan.period === 'day'),
  ])
  const mealsToday = computed(() => entries.value.filter(entry =>
    entry.kind === 'meal' && entry.source !== '演示识别' && periodKey(entry.at, 'day') === today.value,
  ))
  const caloriesToday = computed(() => optionalTotal(mealsToday.value, 'estimatedCalories'))

  const mealPlans = computed(() => plans.value
    .flatMap(plan => plan.occurrences ?? [plan])
    .filter(plan => plan.type === 'meal' && plan.mealWindows?.length))

  function mealWindowsFor(day) {
    return mealPlans.value.flatMap(plan => {
      if (planStatus(planDates(plan), day) !== 'active') return []
      return plan.mealWindows.map((window, index) => ({
        ...window, id: plan.id + ':' + index, planId: plan.id, title: plan.title,
      }))
    }).sort((left, right) => left.start.localeCompare(right.start))
  }

  const mealWindowsToday = computed(() => mealWindowsFor(today.value))
  const nextMealWindow = computed(() => {
    const time = localTime(now.value)
    const windowToday = mealWindowsToday.value.find(window => window.start >= time)
    if (windowToday) return windowToday

    const tomorrow = shiftDay(today.value, 1)
    let nextDate = null
    for (const plan of mealPlans.value) {
      const { startDate, endDate } = planDates(plan)
      const firstDate = startDate > tomorrow ? startDate : tomorrow
      if (firstDate <= endDate && (nextDate === null || firstDate < nextDate)) nextDate = firstDate
    }
    return nextDate ? { ...mealWindowsFor(nextDate)[0], date: nextDate } : null
  })

  const virtualStock = computed(() => state.value.virtualStock ?? {})
  const feedingToday = computed(() => {
    const feeding = state.value.petFeeding
    return feeding?.day === periodKey(now.value, 'day') ? feeding : null
  })
  const weeklyGoal = computed(() => {
    const schedule = currentPlans.value.flatMap(plan => plan.occurrences ?? []).filter(task => isWorkoutPlan(task.type))
    if (schedule.length) return { completed: schedule.filter(task => task.done).length, target: schedule.length, unit: '项', label: '本周运动安排' }
    const plan = currentPlans.value.findLast(plan => plan.period === 'week' && isWorkoutPlan(plan.type))
    if (plan) return { completed: plan.completed, target: plan.total, unit: planTarget(plan.type, plan.metric).unit }
    const workouts = entries.value.filter(entry =>
      entry.kind === 'workout' && periodKey(entry.at, 'week') === periodKey(now.value, 'week'),
    )
    return { completed: workoutMinutes(workouts), target: 150, unit: '分钟' }
  })

  function statistics(period) {
    const actual = entries.value.filter(entry => entry.source !== '演示识别')
    const scoped = actual.filter(entry => entry.kind === 'workout' && periodKey(entry.at, period) === periodKey(now.value, period))
    const distance = optionalTotal(scoped, 'distanceKm')
    const days = new Set(actual.map(entry => periodKey(entry.at, 'day')))
    const cursor = new Date(now.value)
    if (!days.has(periodKey(cursor, 'day'))) cursor.setDate(cursor.getDate() - 1)
    let streak = 0
    while (days.has(periodKey(cursor, 'day'))) {
      streak += 1
      cursor.setDate(cursor.getDate() - 1)
    }
    return { count: scoped.length, distance, streak }
  }

  function addFeeding(current, kind, fullness, foodName = '') {
    const day = periodKey(now.value, 'day')
    const previous = current.petFeeding?.day === day ? current.petFeeding.fullness : 0
    return { day, kind, fullness: Math.min(100, previous + fullness), foodName }
  }

  function addEntry(entry) {
    refreshClock()
    if (api) return enqueue(async () => {
      const saved = await api.saveEntry(entry)
      if (!disposed) rememberEntry(saved)
      return saved
    })
    rememberEntry(entry)
    return entry
  }

  function rememberEntry(entry) {
    commit(current => {
      if (current.entries.some(item => item.id === entry.id && item.kind === entry.kind)) return current
      const next = { ...current, entries: [...current.entries, entry] }
      if (entry.kind === 'meal' && entry.sharedWithPet) next.petFeeding = addFeeding(current, 'meal', 8)
      return next
    })
  }

  function feedVirtualFood(id) {
    const food = virtualFoods.find(item => item.id === id)
    if (!food) return false
    refreshClock()
    let fed = false
    commit(current => {
      const stock = current.virtualStock?.[id] ?? food.stock
      if (stock <= 0) return current
      fed = true
      return {
        ...current,
        virtualStock: { ...current.virtualStock, [id]: stock - 1 },
        petFeeding: addFeeding(current, 'virtual', food.fullness, food.name),
      }
    })
    return fed
  }

  function saveWorkout(summary) {
    const entry = {
      ...summary,
      id: `workout:${summary.startedAt}:${summary.type}`,
      at: summary.startedAt,
      kind: 'workout',
      source: '浏览器计时',
    }
    return addEntry(entry)
  }

  function saveMeal(result) {
    return addEntry({ ...result, at: result.at ?? new Date().toISOString(), kind: 'meal' })
  }

  function deleteEntry(id, kind) {
    const matches = item => item.id === id && (kind == null || item.kind === kind)
    if (api) return enqueue(async () => {
      const entry = state.value.entries.find(matches)
      if (!entry) return
      await api.removeEntry(entry)
      state.value = { ...state.value, entries: state.value.entries.filter(item => !matches(item)) }
    })
    commit(current => ({ ...current, entries: current.entries.filter(entry => !matches(entry)) }))
  }

  function savePlan(draft, createId) {
    refreshClock()
    const { id, period } = draft
    const title = draft.title?.trim()
    if (!title || !['day', 'week', 'stage'].includes(period)) return null
    const savedId = id ?? createId ?? newId()
    let saved = false

    function change(current) {
      const raw = current.plans.find(plan => plan.id === savedId)
      const previous = raw && normalizePlan(raw)
      if (id && (previous?.period !== period || !!previous.tasks !== Array.isArray(draft.tasks))) return current
      let plan

      if (period === 'week' && Array.isArray(draft.tasks)) {
        const weekStart = previous?.periodKey ?? draft.weekStart
        if (!validDateKey(weekStart) || dateFromKey(weekStart).getDay() !== 1 || !draft.tasks.length) return current
        const tasks = []
        for (const task of draft.tasks) {
          const fields = taskFields(task)
          const weekdays = [...new Set(task.weekdays ?? [])].sort((a, b) => a - b)
          if (!fields || !weekdays.length || weekdays.some(day => !Number.isInteger(day) || day < 1 || day > 7)) return current
          const oldTask = previous?.tasks?.find(item => item.id === task.id)
          if (!canEditTask(oldTask, fields)) return current
          if (isRunOrWalkPlan(oldTask?.type) && (oldTask.weekdays.length !== weekdays.length ||
            weekdays.some(day => !oldTask.weekdays.includes(day)))) return current
          const checkIns = oldTask?.type === fields.type
            ? Object.fromEntries(weekdays.flatMap(day => {
              const date = shiftDay(weekStart, day - 1)
              return oldTask.checkIns?.[date] ? [[date, Math.min(fields.total, oldTask.checkIns[date])]] : []
            }))
            : {}
          tasks.push({ ...fields, weekdays, id: oldTask?.id ?? task.id ?? newId(), checkIns })
        }
        plan = { id: savedId, period, title, periodKey: weekStart, tasks }
      } else {
        const fields = taskFields(draft)
        if (!fields || !canEditTask(previous, fields) || (period === 'week' && !previous)) return current
        const dates = period === 'stage'
          ? { startDate: draft.startDate, endDate: draft.endDate }
          : { periodKey: previous?.periodKey ?? periodKey(now.value, period) }
        if (period === 'stage' && (!validDateKey(dates.startDate) || !validDateKey(dates.endDate) ||
          dates.endDate < dates.startDate)) return current
        if (period === 'stage' && isRunOrWalkPlan(previous?.type) &&
          (dates.startDate !== previous.startDate || dates.endDate !== previous.endDate)) return current
        plan = {
          id: savedId, period, ...fields, ...dates,
          checkIns: previous?.type === fields.type ? Math.min(fields.total, previous.checkIns ?? 0) : 0,
        }
      }

      plan.revision = previous?.revision
      saved = true
      const nextPlans = previous
        ? current.plans.map(item => item.id === savedId ? plan : item)
        : [...current.plans, plan]
      return { ...current, plans: nextPlans }
    }
    if (api) return persistPlan(savedId, change, { create: !id, revision: draft.revision })
    commit(change)
    return saved ? savedId : null
  }

  async function persistPlan(id, change, { create = false, revision } = {}) {
    try {
      return await enqueue(async () => {
        const current = state.value
        const original = current.plans.find(plan => plan.id === id)
        if (!create && revision != null && original?.revision !== revision) {
          throw new Error('这项计划已更改，请重新打开后再编辑')
        }
        const next = change(current)
        if (next === current) return null
        const saved = await api.savePlan(next.plans.find(plan => plan.id === id), { create })
        state.value = {
          ...state.value,
          plans: original ? state.value.plans.map(plan => plan.id === id ? saved : plan) : [...state.value.plans, saved],
        }
        return id
      })
    } catch (failure) {
      if (failure.status === 409 || failure.status === 410) refresh()
      throw failure
    }
  }

  function deletePlan(id) {
    if (api) return enqueue(async () => {
      await api.removePlan(id)
      state.value = { ...state.value, plans: state.value.plans.filter(plan => plan.id !== id) }
    })
    commit(current => ({ ...current, plans: current.plans.filter(plan => plan.id !== id) }))
  }

  function checkIn(id) {
    refreshClock()
    const date = today.value
    const task = todayPlans.value.find(plan => plan.id === id)
    const rootId = task?.weekPlanId ?? id
    function change(current) {
      const raw = current.plans.find(item => item.id === rootId)
      if (!raw) return current
      const plan = normalizePlan(raw)
      if (planStatus(planDates(plan), date) !== 'active') return current
      let updated
      if (plan.tasks) {
        const occurrence = scheduledTasks(plan).find(task => task.id === id && task.periodKey === date && task.type === 'general')
        if (!occurrence) return current
        const count = Math.min(occurrence.total, occurrence.checkIns + 1)
        updated = {
          ...plan,
          tasks: plan.tasks.map(task => task.id === occurrence.weekTaskId
            ? { ...task, checkIns: { ...task.checkIns, [date]: count } }
            : task),
        }
      } else if (plan.type === 'general') {
        updated = { ...plan, checkIns: Math.min(plan.total, (plan.checkIns ?? 0) + 1) }
      } else return current
      return {
        ...current,
        plans: current.plans.map(item => item.id === rootId ? updated : item),
      }
    }
    if (api) return persistPlan(rootId, change)
    commit(change)
  }

  return {
    now, today, entries, plans, currentPlans, hasWorkoutTasks, todayPlans, mealsToday, caloriesToday, mealWindowsToday, nextMealWindow,
    virtualStock, feedingToday, feedVirtualFood, weeklyGoal, workoutMinutesToday, storageAvailable, statistics,
    saveWorkout, workoutRoute: api?.workoutRoute, saveMeal, deleteEntry, savePlan, deletePlan, checkIn, refresh, loading, loadError, importNotice,
  }
}

export { healthLogKey }

export function useHealthLog() {
  return inject(healthLogKey)
}
