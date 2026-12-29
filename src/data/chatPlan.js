import { shallowRef } from 'vue'
import { newId, periodKey, planTypes, planWeekStart, shiftDay, isWorkoutPlan } from './healthLog.js'

export const chatPlanKey = Symbol('chatPlan')
const days = '一二三四五六日'
const dateValid = date => typeof date === 'string' && /^\d{4}-\d\d-\d\d$/.test(date)
  && date.slice(0, 4) <= '9998' && periodKey(date + 'T12:00:00', 'day') === date
const check = (ok, message) => { if (!ok) throw new Error(message) }

function title(value) {
  const text = typeof value === 'string' && value.trim()
  check(text && [...text].length <= 32, '请填写 1 至 32 个字的名称。')
  return text
}

// 编辑器和模型只提供可编辑字段。过滤主键、打卡、版本号等正式计划数据。
export function cleanDraft(raw) {
  const period = raw?.period
  check(period === 'week' || period === 'stage', '请选择周计划或阶段目标。')
  function task(item) {
    const { type, total } = item
    const metric = isWorkoutPlan(type) && item.metric === 'distance' ? 'distance' : 'minutes'
    check(Object.hasOwn(planTypes, type) && Number.isFinite(total) && total >= 0.01 && total <= 9999
      && (metric === 'distance' ? Math.abs(total * 100 - Math.round(total * 100)) < 1e-7 : Number.isInteger(total)), '请检查各项安排的目标。')
    const result = { title: title(item.title), type, total, metric }
    if (period === 'week') {
      const weekdays = item.weekdays
      check(Array.isArray(weekdays) && weekdays.length && new Set(weekdays).size === weekdays.length
        && weekdays.every(d => Number.isInteger(d) && d >= 1 && d <= 7), '请为每项安排选择有效的星期。')
      result.weekdays = [...weekdays].sort((a, b) => a - b)
      if (type === 'meal') {
        check(Array.isArray(item.mealWindows) && total <= 24 && item.mealWindows.length === total, '请为每餐填写一个用餐时段。')
        const time = /^(?:[01]\d|2[0-3]):[0-5]\d$/
        result.mealWindows = item.mealWindows.map(({ start, end }) => ({ start, end })).sort((a, b) => a.start.localeCompare(b.start))
        check(result.mealWindows.every(({ start, end }, i, slots) => time.test(start) && time.test(end)
          && start < end && (!i || slots[i - 1].end <= start)), '用餐时段需要先后有序，不能重叠。')
      }
    }
    return result
  }
  if (period === 'stage') {
    const { startDate, endDate } = raw
    check(dateValid(startDate) && dateValid(endDate) && endDate >= startDate, '请检查阶段日期。')
    return { period, ...task(raw), startDate, endDate }
  }
  check(dateValid(raw.weekStart) && planWeekStart(0, raw.weekStart + 'T12:00:00') === raw.weekStart, '周计划需要从周一开始。')
  check(Array.isArray(raw.tasks) && raw.tasks.length >= 1 && raw.tasks.length <= 50, '周计划需要 1 至 50 项安排。')
  return { period, title: title(raw.title), weekStart: raw.weekStart, tasks: raw.tasks.map(task) }
}

export function planRange(draft) {
  return draft.period === 'week' ? [draft.weekStart, shiftDay(draft.weekStart, 6)] : [draft.startDate, draft.endDate]
}

export function describeTask(task) {
  const when = !task.weekdays ? '累计' : task.weekdays.length === 7 ? '每天' : '周' + task.weekdays.map(d => days[d - 1]).join('、')
  const unit = task.metric === 'distance' ? '公里' : task.type === 'general' ? '次' : planTypes[task.type].unit
  return when + ' · ' + task.total + ' ' + unit
}

export function draftCommand(text) {
  const value = text.trim().replace(/[\s，,。！!~～]/g, '')
  if (/^(?:请)?(?:确认|确定|就这样[吧]?|可以)创建(?:这份|这个)?(?:大?计划|周计划|阶段目标)?(?:吧|了)?$/.test(value)) return 'save'
  if (/^(?:好[的呀啊]?|行|可以|就这样[吧了]?|没问题|确认|那就|ok)?(?:请)?(?:直接)?(?:帮我|给我)?(?:确认|确定|就这样)?(?:保存|存下|存起来|提交)(?:这份|这个|刚才的|当前)?(?:大?计划|草稿|周计划|阶段目标)?(?:吧|啦|就行|好啦)?$/i.test(value)) return 'save'
  if (/^(?:请|帮我)?(?:撤销|撤回|恢复上一版|回到上一版)(?:刚才的?|上一次|上次)?(?:修改|改动|调整)?$/.test(value)) return 'undo'
  if (/^(?:取消|放弃|丢弃)(?:这份|当前|刚才的)?(?:草稿|计划草稿|创建|创建计划|制定计划)?$|^(?:不想制定了|算了不做了|算了不想制定了)$/.test(value)) return 'cancel'
  if (/^(?:再|重新)?(?:看一下|看下|看看|查看|继续|接着)(?:之前的|刚才的|刚才那个|我的|这份|当前的)?(?:大?计划|草稿)(?:吧)?$/.test(value)) return 'review'
  if (/^(?:打开|进入)(?:完整)?编辑器$/.test(value)) return 'editor'
}

// 仅保留未完成的计划和少量撤销记录，普通聊天内容不写入本机。
export function createPlanSession(userId, log, onSaved, disk, now = () => new Date()) {
  const key = 'health-buddy.chat-plan.v1.user.' + userId
  const state = shallowRef(null)
  const warning = shallowRef('')
  let storage = disk
  if (disk === undefined) {
    try { storage = globalThis.localStorage } catch { storage = null }
  }
  let last = null
  let saving = false
  const today = () => periodKey(now(), 'day')
  function read() {
    if (!storage) return
    try {
      last = storage.getItem(key)
      const saved = last && JSON.parse(last)
      if (!saved) { state.value = null; return }
      check(typeof saved.id === 'string' && /^[\w-]{1,80}$/.test(saved.id) && Number.isSafeInteger(saved.version)
        && dateValid(saved.day) && typeof saved.brief === 'string' && typeof saved.question === 'string' && Array.isArray(saved.past), '草稿已失效。')
      state.value = { ...saved, draft: saved.draft && cleanDraft(saved.draft), past: (saved.past ?? []).slice(-8) }
    } catch {
      state.value = null
      warning.value = '无法恢复本机草稿，请重新生成。'
    }
  }
  read()
  function guard(version) {
    if (storage) {
      let different = false
      try { different = storage.getItem(key) !== last } catch { storage = null }
      if (different) {
        read()
        throw new Error('另一页面更新了这份草稿，请先查看最新版本。')
      }
    }
    check(!saving && version === state.value?.version, '草稿已变化，请先查看最新版本。')
  }
  function store(value) {
    state.value = value
    try {
      if (!storage) throw new Error()
      if (value) storage.setItem(key, last = JSON.stringify(value))
      else { storage.removeItem(key); last = null }
      warning.value = ''
    } catch {
      storage = null
      warning.value = '本机无法存储草稿，刷新页面可能丢失更改。'
    }
    return value
  }
  function change(draft, brief, version, question = '') {
    guard(version)
    const current = state.value
    const next = draft ? cleanDraft(draft) : current?.draft ?? null
    const past = [...(current?.past ?? [])]
    const changed = JSON.stringify(current?.draft ?? null) !== JSON.stringify(next)
    if (current?.draft && changed) {
      past.push({ draft: current.draft, brief: current.brief })
    }
    return store({ id: current?.id ?? newId(), version: (current?.version ?? 0) + 1, day: today(),
      edition: (current?.edition ?? 0) + Number(changed),
      brief: brief ?? current?.brief ?? '', question, draft: next, past: past.slice(-8) })
  }
  function undo(version) {
    guard(version)
    const current = state.value
    const prior = current?.past.at(-1)
    check(prior, '没有可以撤销的修改。')
    return store({ ...current, ...prior, draft: cleanDraft(prior.draft), past: current.past.slice(0, -1),
      question: '', edition: (current.edition ?? 0) + 1, version: version + 1, day: today() })
  }
  function discard(version) {
    guard(version)
    store(null)
  }
  async function save(version) {
    guard(version)
    const current = state.value
    check(current?.draft, '请先查看一份完整的草稿。')
    const draft = cleanDraft(current.draft)
    check(planRange(draft)[1] >= today(), '原日期已过，请先调整草稿日期。')
    check(!log.loading.value && !log.loadError.value, '计划还没有加载完成，请稍后再试。')
    saving = true
    try {
      // 保存重试始终使用同一创建编号，绝不向模型开放 PUT / DELETE。
      const existing = log.plans?.value.find(item => item.id === current.id)
      const id = existing?.id ?? await log.savePlan(draft, current.id)
      check(id === current.id, '保存失败，草稿已保留，请检查计划内容。')
      const saved = log.plans?.value.find(item => item.id === id)
      const actual = saved ? cleanDraft({ ...saved, weekStart: saved.periodKey }) : draft
      let newer = false
      try { newer = storage && storage.getItem(key) !== last } catch { storage = null }
      if (!newer) store(null)
      else read()
      onSaved?.(id)
      return { id, draft: actual, previous: JSON.stringify(draft) !== JSON.stringify(actual) }
    } finally {
      saving = false
    }
  }
  return { state, warning, change, undo, discard, save, today, read, guard }
}
