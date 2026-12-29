import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { isWorkoutPlan, newId, shiftDay } from './healthLog.js'

export const scheduleActivities = {
  rest: { label: '休息', pose: 'resting', message: '一起休息一会儿吧' },
  meal: { label: '饮食', pose: 'dining', message: '到用餐时间啦' },
  walk: { label: '步行', pose: 'walking', message: '到步行时间啦', workout: 'walk' },
  run: { label: '跑步', pose: 'running', message: '到跑步时间啦', workout: 'run' },
}

const freeActivities = {
  study: { label: '学习', pose: 'studying', message: '我也在看书呢' },
  work: { label: '工作', pose: 'working', message: '我在忙自己的小任务呢' },
  play: { label: '玩耍', pose: 'playing', message: '一起玩一会儿吧' },
}

const minutesPerDay = 1440
const timePattern = /^(?:[01]\d|2[0-3]):[0-5]\d$/
const validTime = time => typeof time === 'string' && timePattern.test(time)
const minutes = time => Number(time.slice(0, 2)) * 60 + Number(time.slice(3))
const activityFor = key => Object.hasOwn(scheduleActivities, key) ? scheduleActivities[key] : undefined
const allowedTask = task => task?.type === 'meal' || isWorkoutPlan(task?.type)
const validSlot = slot => slot && validTime(slot.start) && validTime(slot.end) && slot.start !== slot.end
  && (activityFor(slot.action) || Object.hasOwn(freeActivities, slot.action) || typeof slot.taskId === 'string')

function missingRequired(items) {
  const available = items.filter(item => !item.unavailable)
  const meals = available.filter(item => item.type === 'meal')
  // 套用旧表时，今天的用餐计划可能完全覆盖原来的休息时间。
  const hasRest = available.some(item => {
    if (item.action !== 'rest') return false
    let start = item.range.start
    for (const meal of meals) {
      if (meal.range.start > start) break
      start = Math.max(start, meal.range.end)
    }
    return start < item.range.end
  })
  const missing = []
  if (!meals.length) missing.push('饮食')
  if (!hasRest) missing.push('休息')
  return missing
}

// 空闲动作只供宠物显示。同一账号当天刷新后保持一致，连续两次不重复。
const freeActivityMinutes = 30
function dailyPetActivities(userId, day) {
  const choices = Object.values(freeActivities)
  let seed = 2166136261
  for (const char of `${userId}:${day}`) seed = Math.imul(seed ^ char.charCodeAt(0), 16777619)
  const poses = []
  for (let minute = 0; minute < minutesPerDay; minute += freeActivityMinutes) {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0
    const options = choices.filter(choice => choice !== poses.at(-1))
    poses.push(options[Math.floor(seed / 2 ** 32 * options.length)])
  }
  return poses
}

function ranges(slot) {
  const start = minutes(slot.start)
  const end = minutes(slot.end)
  if (start < end) return [{ offset: 0, start, end }]
  return [
    { offset: 0, start, end: minutesPerDay },
    ...(end > 0 ? [{ offset: 1, start: 0, end }] : []),
  ]
}

function intersects(left, right) {
  return left.start < right.end && right.start < left.end
}

function overlaps(left, right, fromDay) {
  return ranges(left).some(a => ranges(right).some(b => {
    if (!intersects(a, b)) return false
    const leftDay = shiftDay(left.day, a.offset)
    const rightDay = shiftDay(right.day, b.offset)
    if (left.repeat && right.repeat) return true
    if (left.repeat) return rightDay >= leftDay && rightDay >= fromDay
    if (right.repeat) return leftDay >= rightDay && leftDay >= fromDay
    return leftDay === rightDay && leftDay >= fromDay
  }))
}

function occurrencesOn(slot, day) {
  return ranges(slot).filter(range => {
    const originDay = range.offset ? shiftDay(day, -1) : day
    return originDay === slot.day || (slot.repeat && originDay > slot.day)
  })
}

export function scheduleAppearance(item) {
  if (!item) return null
  if (item.action === 'rest' && item.sleep) return { pose: 'sleeping', message: '晚安，做个好梦～' }
  if (item.activity) return item.activity
  if (item.type === 'meal') return { pose: 'dining', message: '到用餐时间啦' }
  if (!item.done && isWorkoutPlan(item.type)) {
    const exercise = item.type === 'exercise' ? { label: '运动', workout: null }
      : { label: item.type === 'run' ? '跑步' : '步行', workout: item.type }
    return { pose: 'awake', message: `到${exercise.label}时间啦`, ...exercise }
  }
  return { pose: 'awake', message: item.done ? '这项任务已经完成啦' : `到「${item.title}」的时间啦` }
}

export function workoutWindows(timeline, time) {
  const workouts = timeline.filter(item => !item.unavailable && !item.done && isWorkoutPlan(item.type))
  const active = workouts.find(item => item.range.start <= time && time < item.range.end)
  const upcoming = workouts.find(item => item.range.start > time)
  const tomorrow = workouts.find(item => item.repeat && !item.range.offset)
  return { active, next: upcoming ?? tomorrow, tomorrow: !upcoming && !!tomorrow }
}

export function createSchedule(userId, log) {
  const storageKey = `health-buddy.schedule.v1.user.${userId}`
  const templatesKey = `health-buddy.schedule-templates.v1.user.${userId}`

  function read(key = storageKey) {
    try {
      const saved = JSON.parse(localStorage.getItem(key) ?? '[]')
      if (!Array.isArray(saved)) return []
      if (key === templatesKey) return saved.filter(item => item && typeof item.id === 'string'
        && typeof item.name === 'string' && Array.isArray(item.slots) && item.slots.length && item.slots.every(validSlot))
      return saved.filter(slot => validSlot(slot) && typeof slot.id === 'string'
        && typeof slot.day === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(slot.day))
    } catch {
      return []
    }
  }

  const slots = ref(read())
  const storedTemplates = ref(read(templatesKey))
  const pendingSlots = ref(null)
  const { today, now } = log
  const minutesNow = computed(() => now.value.getHours() * 60 + now.value.getMinutes())
  const automatic = computed(() => log.mealWindowsToday.value.map(window => ({
    ...window, id: 'meal:' + window.id, key: 'meal:' + window.id, day: today.value,
    type: 'meal', automatic: true, range: ranges(window)[0],
  })))
  const automaticTasks = computed(() => new Set(automatic.value.map(slot => slot.planId).filter(Boolean)))
  const tasks = computed(() => new Map(log.todayPlans.value.map(task => [task.id, task])))
  const taskOptions = computed(() => log.todayPlans.value.filter(task => allowedTask(task) && !automaticTasks.value.has(task.id)))
  const isToday = slot => occurrencesOn(slot, today.value).length > 0
  const withoutToday = () => read().filter(slot => !isToday(slot))
  // 旧版手选的学习、工作、玩耍和普通任务不再占用时段。读取时不改写旧模板。
  function supported(slot) {
    if (slot.action) return !!activityFor(slot.action)
    const task = tasks.value.get(slot.taskId)
    return task ? allowedTask(task) : !slot.taskType || allowedTask({ type: slot.taskType })
  }
  const templates = computed(() => storedTemplates.value.map(item => ({
    ...item, slots: item.slots.filter(supported),
  })))
  const editing = computed(() => pendingSlots.value ?? slots.value.filter(slot => isToday(slot) && supported(slot)))
  const drafting = computed(() => pendingSlots.value !== null)
  function discardDraft() { pendingSlots.value = null }
  watch(today, discardDraft, { flush: 'sync' })

  function taskReference(slot, task) {
    return {
      taskId: task?.id ?? slot.taskId,
      taskTitle: task?.title ?? slot.taskTitle,
      taskType: task?.type ?? slot.taskType,
      ...((task?.type ?? slot.taskType) === 'exercise' && ['walk', 'run'].includes(slot.workout)
        ? { workout: slot.workout } : {}),
      weekPlanId: task?.weekPlanId ?? slot.weekPlanId,
      weekTaskId: task?.weekTaskId ?? slot.weekTaskId,
    }
  }

  // 按原始时段保存，避免跨午夜的每天重复活动被时间轴拆成两份。
  const snapshot = computed(() => editing.value.map(slot => {
    const { start, end, action, taskId } = slot
    if (activityFor(action)) return {
      start, end, action, repeat: !!slot.repeat,
      ...(action === 'rest' && slot.sleep ? { sleep: true } : {}),
      carried: slot.day < today.value && end < start && end !== '00:00',
    }
    return { start, end, ...taskReference(slot, tasks.value.get(taskId)) }
  }).sort((a, b) => a.start.localeCompare(b.start)))

  function arranged(entries) {
    const items = [...automatic.value]
    for (const slot of entries) {
      if (!supported(slot)) continue
      const activity = activityFor(slot.action)
      const task = tasks.value.get(slot.taskId)
      const replaced = automaticTasks.value.has(slot.taskId)
      for (const range of occurrencesOn(slot, today.value)) {
        const mealOverlap = automatic.value.some(item => intersects(range, item.range))
        items.push({
          ...slot, key: slot.id + ':' + range.offset, range, activity,
          title: slot.action === 'rest' && slot.sleep ? '休息 · 睡眠' : activity?.label
            ?? (task?.type === 'exercise' && slot.workout ? task.title + ' · ' + activityFor(slot.workout)?.label : task?.title)
            ?? slot.taskTitle ?? '任务已移除',
          type: activity?.workout ?? (task?.type === 'exercise' && slot.workout ? slot.workout : task?.type) ?? slot.action,
          done: task?.done,
          unavailable: replaced || (!activity && !task),
          note: replaced ? '已由饮食计划安排'
            : !activity && !task ? '可重新选择动作'
              : mealOverlap ? '重叠时优先显示用餐' : '',
        })
      }
    }
    return items.sort((a, b) => a.range.start - b.range.start || Number(!!b.automatic) - Number(!!a.automatic))
  }

  const timeline = computed(() => arranged(editing.value))
  const missing = computed(() => missingRequired(timeline.value))
  // 新表未补齐必选项之前，首页、宠物和提醒仍使用原来的安排。
  const activeTimeline = computed(() => {
    if (!drafting.value && !missing.value.length) return timeline.value
    const previous = arranged(slots.value)
    // 跨日后即使当天还需补充时段，已生效的跨夜和每日重复安排仍须继续。
    return missingRequired(previous).length
      ? previous.filter(item => item.automatic || item.day < today.value)
      : previous
  })

  const current = computed(() => {
    const time = minutesNow.value
    const active = activeTimeline.value.filter(item => !item.unavailable && item.range.start <= time && time < item.range.end)
    return active.find(item => item.automatic) ?? active[0]
  })
  const freePoses = computed(() => missingRequired(activeTimeline.value).length
    ? null : dailyPetActivities(userId, today.value))
  const petAppearance = computed(() => scheduleAppearance(current.value)
    ?? freePoses.value?.[Math.floor(minutesNow.value / freeActivityMinutes)] ?? null)
  const workouts = computed(() => workoutWindows(activeTimeline.value, minutesNow.value))
  const nextMealWindow = computed(() => {
    const meals = activeTimeline.value.filter(item => item.type === 'meal' && !item.unavailable && !item.done && !item.range.offset)
    const next = meals.find(item => item.range.start >= minutesNow.value)
    if (next) return next
    const planned = log.nextMealWindow?.value
    const daily = meals.find(item => item.repeat)
    const tomorrow = shiftDay(today.value, 1)
    if (!daily || (planned && (!planned.date || planned.date < tomorrow || (planned.date === tomorrow && planned.start <= daily.start)))) return planned
    return { ...daily, date: tomorrow }
  })

  function write(next, key = storageKey) {
    try {
      localStorage.setItem(key, JSON.stringify(next))
      if (key === templatesKey) storedTemplates.value = next
      else slots.value = next
    } catch {
      throw new Error('浏览器暂时无法保存时间表，请检查存储空间后重试。')
    }
  }

  function requireComplete(missingLabels) {
    if (missingLabels.length) throw new Error(`请至少安排一个${missingLabels.join('和一个')}时段。`)
  }

  function commit(entries, replacing = false) {
    const missingLabels = missingRequired(arranged(entries))
    if (missingLabels.length) {
      if (!replacing && !drafting.value && !missing.value.length) requireComplete(missingLabels)
      pendingSlots.value = entries
      return
    }
    write([...withoutToday(), ...entries])
    discardDraft()
  }

  function finishDraft() {
    if (!drafting.value) return
    requireComplete(missing.value)
    commit(pendingSlots.value)
  }

  function saveTemplate(value, replaceId) {
    const name = value.trim()
    if (!name || name.length > 30) throw new Error('请填写 1 到 30 个字的时间表名称。')
    if (!snapshot.value.length) throw new Error('请先添加一个时段。')
    requireComplete(missing.value)
    const saved = read(templatesKey)
    const existing = saved.find(item => item.name === name)
    if (existing?.id !== replaceId) throw new Error('已保存的时间表有变化，请重新确认名称。')
    const template = { id: replaceId ?? newId(), name, slots: snapshot.value }
    write([template, ...saved.filter(item => item.id !== template.id)], templatesKey)
  }

  function deleteTemplate(id) {
    write(read(templatesKey).filter(item => item.id !== id), templatesKey)
  }

  function preview(entries) {
    return entries.filter(supported).map(entry => {
      const activity = activityFor(entry.action)
      const task = tasks.value.get(entry.taskId) ?? (entry.weekTaskId && log.todayPlans.value.find(item =>
        item.weekPlanId === entry.weekPlanId && item.weekTaskId === entry.weekTaskId))
      const slot = {
        start: entry.start, end: entry.end,
        day: entry.carried ? shiftDay(today.value, -1) : today.value,
        ...(activity ? { action: entry.action, repeat: entry.repeat, sleep: entry.action === 'rest' && !!entry.sleep } : taskReference(entry, task)),
      }
      const mealOverlap = automatic.value.some(item => overlaps(slot, item, today.value))
      return {
        slot, title: slot.sleep ? '休息 · 睡眠' : activity?.label ?? slot.taskTitle ?? '原任务',
        note: !activity && !task ? '今天没有这项任务，使用后请重新选择动作'
          : automaticTasks.value.has(slot.taskId) ? '已由饮食计划安排'
            : mealOverlap ? '重叠时优先显示用餐' : '',
      }
    })
  }

  function missingForTemplate(entries) {
    return missingRequired(arranged(preview(entries).map(item => item.slot)))
  }

  function applyTemplate(id, { asDraft = false } = {}) {
    const template = read(templatesKey).find(item => item.id === id)
    if (!template) throw new Error('时间表已移除，请返回重新选择。')
    const next = preview(template.slots).map(({ slot }) => ({ ...slot, id: newId() }))
    if (!asDraft) requireComplete(missingRequired(arranged(next)))
    commit(next, true)
  }

  const todaySlots = () => pendingSlots.value ?? read().filter(slot => isToday(slot) && supported(slot))

  function save(draft, replaceToday = false) {
    const saved = replaceToday ? [] : todaySlots()
    commit(withSlot(saved, draft), replaceToday)
  }

  function withSlot(saved, draft) {
    const { start, end, action, taskId } = draft
    const activity = activityFor(action)
    if (!validTime(start) || !validTime(end) || start === end) throw new Error('请填写不同的开始和结束时间。')
    if ((action && !activity) || (!activity && !taskOptions.value.some(task => task.id === taskId))) {
      throw new Error('只能选择运动、饮食或休息。')
    }
    if (!activity && end < start) throw new Error('当天任务的结束时间须晚于开始时间。')

    const previous = saved.find(slot => slot.id === draft.id)
    if (draft.id && !previous) throw new Error('这个时段已被移除，请返回后重新添加。')
    const continuesFromYesterday = activity && end < start && end !== '00:00' && previous
      && (draft.carried || (draft.repeat && previous.repeat && previous.day < today.value))
    const slot = {
      id: previous?.id ?? newId(),
      day: continuesFromYesterday ? shiftDay(today.value, -1) : today.value,
      start, end,
      ...(activity ? { action, repeat: draft.repeat === true } : taskReference(draft, tasks.value.get(taskId))),
      ...(action === 'rest' && draft.sleep ? { sleep: true } : {}),
    }
    const otherSlots = saved.filter(item => item.id !== slot.id)
    const scheduled = otherSlots.filter(item => activityFor(item.action)
      || (tasks.value.has(item.taskId) && !automaticTasks.value.has(item.taskId)))
    const meal = automatic.value.find(item => overlaps(slot, item, today.value))
    if (meal) throw new Error(`与用餐时间 ${meal.start}–${meal.end} 重叠。`)
    const conflict = scheduled.find(item => overlaps(slot, item, today.value))
    if (conflict) throw new Error(`与已有时段 ${conflict.start}–${conflict.end} 重叠。`)
    return [...otherSlots, slot]
  }

  function planningSnapshot() {
    const occupied = timeline.value.filter(item => !item.unavailable)
      .map(({ range: { start, end } }) => ({ start, end }))
    const stamp = JSON.stringify([today.value, drafting.value, editing.value, occupied,
      log.todayPlans.value.filter(task => isWorkoutPlan(task.type))])
    return { occupied, stamp }
  }

  // 验证整批时段后仅写入一次，复用手动添加时的日期、用餐和冲突规则。
  function addWorkouts({ stamp, sessions, taskId, action }) {
    const saved = todaySlots()
    const task = tasks.value.get(taskId)
    if (planningSnapshot().stamp !== stamp || JSON.stringify(saved) !== JSON.stringify(editing.value)
        || (taskId ? !task || task.done || !isWorkoutPlan(task.type) : !['walk', 'run'].includes(action))) {
      throw new Error('今天的安排或运动进度已变，请重新生成。')
    }
    let next = saved
    if (!sessions?.length) throw new Error('没有可添加的时段。')
    for (const { start, end, workout } of sessions) {
      if (!validTime(start) || !validTime(end) || start >= end || minutes(start) <= minutesNow.value) {
        throw new Error('推荐时间已过，请重新生成。')
      }
      next = withSlot(next, taskId ? { start, end, taskId, workout } : { start, end, action })
    }
    commit(next)
  }

  function remove(id) {
    commit(editing.value.filter(slot => slot.id !== id))
  }

  function sync(event) {
    if (event.key === storageKey || event.key === null) slots.value = read()
    if (event.key === templatesKey || event.key === null) storedTemplates.value = read(templatesKey)
  }
  onMounted(() => window.addEventListener('storage', sync))
  onUnmounted(() => window.removeEventListener('storage', sync))

  return {
    userId, today, minutesNow, timeline, activeTimeline, current, petAppearance, workouts, nextMealWindow, taskOptions, save, remove,
    templates, snapshot, saveTemplate, deleteTemplate, preview, applyTemplate, missingForTemplate,
    missing, drafting, discardDraft, finishDraft, planningSnapshot, addWorkouts,
  }
}
