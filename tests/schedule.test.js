import assert from 'node:assert/strict'
import { beforeEach, test } from 'node:test'
import { createSSRApp, ref } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { createSchedule, scheduleAppearance } from '../src/data/schedule.js'
import { dueReminder } from '../src/data/scheduleReminders.js'

const walk = { start: '08:00', end: '10:00', action: 'walk' }
const run = { ...walk, action: 'run', repeat: true }
const meal = { start: '12:00', end: '12:30', action: 'meal' }
const rest = { start: '13:00', end: '14:00', action: 'rest' }
const manual = schedule => schedule.timeline.value.filter(item => !item.automatic)
function complete(schedule) {
  schedule.save(meal)
  schedule.save(rest)
}
let log

beforeEach(() => {
  const storage = new Map()
  globalThis.localStorage = {
    getItem: key => storage.get(key),
    setItem: (key, value) => storage.set(key, value),
  }
  log = {
    today: ref('2026-12-16'), now: ref(new Date(2026, 11, 16, 9)),
    todayPlans: ref([]), mealWindowsToday: ref([]),
  }
})

async function open(userId = 'a') {
  let schedule
  await renderToString(createSSRApp({
    setup() {
      schedule = createSchedule(userId, log)
      return () => null
    },
  }))
  return schedule
}

test('只能手动安排饮食、休息和运动，普通任务不能绕过限制', async () => {
  log.todayPlans.value = [
    { type: 'general', id: 'study' }, { type: 'meal', id: 'lunch' }, { type: 'exercise', id: 'sport' },
  ]
  const schedule = await open()
  assert.deepEqual(schedule.taskOptions.value.map(task => task.id), ['lunch', 'sport'])
  for (const action of ['study', 'work', 'play', 'other']) {
    assert.throws(() => schedule.save({ ...walk, action }), /只能选择/)
  }
  assert.throws(() => schedule.save({ start: '08:00', end: '10:00', taskId: 'study' }), /只能选择/)
  schedule.save({ start: '12:00', end: '12:30', taskId: 'lunch' })
  assert.deepEqual(schedule.missing.value, ['休息'])
  schedule.save(rest)
  assert.equal(schedule.drafting.value, false)
})

test('饮食和休息缺一不可，未补齐的新表不替换原表，必选项不能删掉或改成运动', async () => {
  const schedule = await open()
  schedule.save(walk)
  assert.deepEqual(schedule.missing.value, ['饮食', '休息'])
  assert.equal(schedule.current.value, undefined)
  assert.throws(() => schedule.saveTemplate('未完成'), /饮食.*休息/)
  complete(schedule)
  schedule.save(rest, true)
  assert.deepEqual(schedule.missing.value, ['饮食'])
  assert.equal(schedule.current.value.action, 'walk')
  assert.equal((await open()).current.value.action, 'walk')
  schedule.discardDraft()
  assert.equal(manual(schedule).length, 3)
  schedule.save(meal, true)
  assert.throws(() => schedule.saveTemplate('未完成'), /休息/)
  schedule.save(rest)
  assert.equal(schedule.workouts.value.active, undefined)
  const [lunch, nap] = manual(schedule)
  assert.throws(() => schedule.remove(lunch.id), /饮食/)
  assert.throws(() => schedule.save({ ...run, id: nap.id }), /休息/)
  assert.equal(manual(schedule).length, 2)
})

test('空档只切换宠物动作，不显示、不提醒、不保存、不阻挡新增时段', async () => {
  const schedule = await open()
  assert.equal(schedule.petAppearance.value, null)
  complete(schedule)
  assert.deepEqual(schedule.timeline.value.map(item => item.action), ['meal', 'rest'])
  assert.equal(schedule.current.value, undefined)
  assert.equal(dueReminder(schedule.current.value, schedule.minutesNow.value), null)
  const pose = schedule.petAppearance.value.pose
  assert.ok(['studying', 'working', 'playing'].includes(pose))
  log.now.value = new Date(2026, 11, 16, 9, 29)
  assert.equal((await open()).petAppearance.value.pose, pose)
  log.now.value = new Date(2026, 11, 16, 9, 30)
  assert.notEqual(schedule.petAppearance.value.pose, pose)
  assert.equal(schedule.workouts.value.next, undefined)
  schedule.saveTemplate('休息日')
  assert.deepEqual(schedule.templates.value[0].slots.map(item => item.action), ['meal', 'rest'])
  schedule.save(walk)
  assert.equal(schedule.current.value.action, 'walk')
  assert.equal(schedule.petAppearance.value.pose, 'walking')
  log.now.value = new Date(2026, 11, 16, 12)
  assert.equal(schedule.petAppearance.value.pose, 'dining')
  assert.equal(dueReminder(schedule.current.value, 720).title, '饮食')
  log.now.value = new Date(2026, 11, 16, 12, 30)
  assert.ok(['studying', 'working', 'playing'].includes(schedule.petAppearance.value.pose))
  log.now.value = new Date(2026, 11, 16, 13)
  assert.equal(schedule.petAppearance.value.pose, 'resting')
})

test('旧表过滤工作、学习、玩耍和普通任务，可补齐后使用，原模板保留', async () => {
  const key = 'health-buddy.schedule-templates.v1.user.a'
  const slots = [walk, rest, ...['study', 'work', 'play'].map(action => ({ ...meal, action })),
    { start: '15:00', end: '16:00', taskId: 'old', taskType: 'general' }]
  localStorage.setItem(key, JSON.stringify([{ name: '旧版', id: 'a', slots }]))
  const schedule = await open()
  assert.deepEqual(schedule.templates.value[0].slots, [walk, rest])
  assert.deepEqual(schedule.missingForTemplate(slots), ['饮食'])
  assert.throws(() => schedule.applyTemplate('a'), /饮食/)
  schedule.applyTemplate('a', { asDraft: true })
  assert.equal(schedule.drafting.value, true)
  schedule.save(meal)
  assert.equal(schedule.current.value.action, 'walk')
  assert.equal(JSON.parse(localStorage.getItem(key))[0].slots.length, slots.length)
})

test('多份时间表按账号隔离，另一天使用后可以独立编辑', async () => {
  const first = await open()
  first.save(walk)
  complete(first)
  first.saveTemplate(' 上课日 ')
  first.save(run, true)
  complete(first)
  first.saveTemplate('实习日')
  assert.equal((await open('b')).templates.value.length, 0)
  log.today.value = '2026-12-17'
  const schedule = await open()
  assert.deepEqual(schedule.templates.value.map(item => item.name), ['实习日', '上课日'])
  const id = schedule.templates.value[1].id
  assert.equal(schedule.current.value.action, 'run')
  schedule.applyTemplate(id)
  assert.equal(manual(schedule).length, 3)
  assert.equal(schedule.current.value.day, log.today.value)
  assert.equal(scheduleAppearance(schedule.current.value).pose, 'walking')
  const appliedId = schedule.current.value.id
  schedule.save({ ...run, id: appliedId })
  assert.equal(schedule.templates.value[1].slots[0].action, 'walk')
  schedule.deleteTemplate(id)
  assert.equal(schedule.current.value.action, 'run')
  assert.throws(() => schedule.applyTemplate(id), /已移除/)
  assert.equal((await open()).templates.value.length, 1)
})

test('空表、空名称不能保存，同名更新须指定要覆盖的时间表', async () => {
  const schedule = await open()
  assert.throws(() => schedule.saveTemplate('上课日'), /添加一个时段/)
  schedule.save(walk)
  complete(schedule)
  assert.throws(() => schedule.saveTemplate('   '), /名称/)
  schedule.saveTemplate('上课日')
  const id = schedule.templates.value[0].id
  schedule.save(run, true)
  complete(schedule)
  assert.throws(() => schedule.saveTemplate('上课日'), /确认/)
  assert.equal(schedule.templates.value[0].slots[0].action, 'walk')
  schedule.saveTemplate('上课日', id)
  assert.equal(schedule.templates.value.length, 1)
  assert.equal(schedule.templates.value[0].slots[0].action, 'run')
})

test('跨天重复时段只保存一次，使用后仍显示昨晚延续和今晚开始的两段', async () => {
  const schedule = await open()
  schedule.save({ ...meal, repeat: true })
  schedule.save({ start: '23:00', end: '07:00', action: 'rest', repeat: true })
  log.today.value = '2026-12-17'
  schedule.saveTemplate('早睡')
  const template = schedule.templates.value[0]
  assert.equal(template.slots.length, 2)
  schedule.save(run, true)
  complete(schedule)
  log.today.value = '2026-12-18'
  schedule.applyTemplate(template.id)
  assert.deepEqual(manual(schedule).map(item => item.range.offset), [1, 0, 0])
  assert.equal(manual(schedule)[0].id, manual(schedule)[2].id)
  assert.throws(() => schedule.save({ ...walk, start: '06:00' }), /重叠/)
})

test('睡眠属于休息，保存、套用和跨日后仍区分睡眠与普通休息', async () => {
  const schedule = await open()
  schedule.save({ ...meal, repeat: true })
  schedule.save({ start: '23:00', end: '07:00', action: 'rest', sleep: true, repeat: true })
  schedule.saveTemplate('晚安')
  schedule.applyTemplate(schedule.templates.value[0].id)
  log.today.value = '2026-12-17'
  log.now.value = new Date(2026, 11, 17, 6)
  assert.equal(schedule.petAppearance.value.pose, 'sleeping')
  assert.deepEqual(schedule.missing.value, [])
  assert.equal(schedule.activeTimeline.value[0].sleep, true)
  schedule.save(rest)
  log.now.value = new Date(2026, 11, 17, 13)
  assert.equal(schedule.petAppearance.value.pose, 'resting')
})

test('使用时匹配当天的周任务，失效任务保留名称并等待重新选择', async () => {
  const schedule = await open()
  const task = { id: 'wed', title: '操场运动', weekPlanId: 'week', weekTaskId: 'sports', type: 'exercise' }
  log.todayPlans.value = [task]
  schedule.save({ start: '08:00', end: '10:00', taskId: 'wed' })
  complete(schedule)
  schedule.saveTemplate('复习日')
  const template = schedule.templates.value[0]
  log.today.value = '2026-12-17'
  log.todayPlans.value = [{ ...task, id: 'thu' }]
  schedule.applyTemplate(template.id)
  assert.equal(schedule.current.value.taskId, 'thu')
  log.todayPlans.value = []
  assert.match(schedule.preview(template.slots)[0].note, /重新选择/)
  schedule.applyTemplate(template.id)
  assert.equal(schedule.current.value, undefined)
  assert.ok(schedule.petAppearance.value)
  assert.equal(manual(schedule)[0].title, '操场运动')
  assert.equal(manual(schedule)[0].unavailable, true)
})

test('自动用餐不随时间表保存，使用时保留当日饮食计划并优先显示', async () => {
  const schedule = await open()
  const meal = { id: 'meal', planId: 'm', title: '午餐', start: '12:00', end: '13:00' }
  log.mealWindowsToday.value = [meal]
  schedule.save(walk)
  schedule.save(rest)
  schedule.saveTemplate('周末')
  const template = schedule.templates.value[0]
  assert.equal(template.slots.length, 2)
  log.mealWindowsToday.value = [{ ...meal, start: '08:30', end: '09:30', title: '早餐' }]
  assert.match(schedule.preview(template.slots)[0].note, /优先显示用餐/)
  schedule.applyTemplate(template.id)
  assert.equal(manual(schedule).length, 2)
  assert.equal(schedule.current.value.title, '早餐')
  log.mealWindowsToday.value = [{ ...meal, start: rest.start, end: rest.end }]
  assert.throws(() => schedule.applyTemplate(template.id), /休息/)
  log.mealWindowsToday.value = []
  assert.throws(() => schedule.applyTemplate(template.id), /饮食/)
})

test('自动用餐可补齐草稿，首页优先显示最近的手动或计划用餐', async () => {
  const schedule = await open()
  schedule.save(rest)
  log.mealWindowsToday.value = [{ id: 'dinner', planId: 'm', start: '18:00', end: '19:00' }]
  schedule.finishDraft()
  assert.equal(schedule.drafting.value, false)
  assert.equal(schedule.nextMealWindow.value.start, '18:00')
  schedule.save({ ...meal, repeat: true })
  assert.equal(schedule.nextMealWindow.value.start, '12:00')
  log.now.value = new Date(2026, 11, 16, 12, 15)
  assert.equal(scheduleAppearance(schedule.current.value).pose, 'dining')
  assert.equal(schedule.nextMealWindow.value.start, '18:00')
  log.now.value = new Date(2026, 11, 16, 20)
  assert.equal(schedule.nextMealWindow.value.date, '2026-12-17')
})

test('新建时段冲突或存储失败时，不清空当前安排和已保存的时间表', async () => {
  const schedule = await open()
  schedule.save(walk)
  complete(schedule)
  schedule.saveTemplate('上课日')
  log.mealWindowsToday.value = [{ start: '12:00', end: '13:00', planId: 'meal', id: 'lunch' }]
  assert.throws(() => schedule.save({ ...run, end: '12:30' }, true), /用餐时间/)
  localStorage.setItem = () => { throw new Error('quota') }
  assert.throws(() => schedule.save(rest, true), /存储空间/)
  assert.throws(() => schedule.saveTemplate('周末'), /存储空间/)
  assert.equal(schedule.current.value.action, 'walk')
  assert.equal(schedule.templates.value.length, 1)
})

test('首页按时间区分当前和下一次运动，保存的每日跑步可推算到明天', async () => {
  const schedule = await open()
  schedule.save(walk)
  complete(schedule)
  schedule.save({ start: '15:00', end: '16:00', action: 'run', repeat: true })
  schedule.saveTemplate('活动日')
  schedule.applyTemplate(schedule.templates.value[0].id)
  assert.equal(schedule.workouts.value.active.type, 'walk')
  assert.equal(scheduleAppearance(schedule.current.value).workout, 'walk')
  assert.equal(schedule.workouts.value.next.start, '15:00')
  assert.equal(schedule.workouts.value.tomorrow, false)
  log.now.value = new Date(2026, 11, 16, 16)
  assert.equal(schedule.workouts.value.active, undefined)
  assert.equal(schedule.workouts.value.next.type, 'run')
  assert.equal(schedule.workouts.value.tomorrow, true)
})

test('已完成或已移除的运动任务不再展示为下一次，也不弹提醒', async () => {
  const schedule = await open()
  log.todayPlans.value = [{ id: 'run', title: '操场跑步', type: 'run', done: false }]
  complete(schedule)
  schedule.save({ start: '10:00', end: '11:00', taskId: 'run' })
  assert.equal(schedule.workouts.value.next.title, '操场跑步')
  log.todayPlans.value[0].done = true
  assert.equal(schedule.workouts.value.next, undefined)
  assert.equal(dueReminder(manual(schedule)[0], 600), null)
  log.todayPlans.value = []
  assert.equal(schedule.workouts.value.next, undefined)
  assert.equal(dueReminder(manual(schedule)[0], 600), null)
})

test('提醒仅在开始分钟触发，跨午夜延续时段不会再次提醒，用餐时段仍有提醒', async () => {
  const schedule = await open()
  schedule.save(meal)
  schedule.save({ start: '23:00', end: '07:00', action: 'rest', repeat: true })
  const night = manual(schedule)[1]
  assert.equal(dueReminder(night, 1380).title, '休息')
  assert.equal(dueReminder(night, 1381), null)
  log.today.value = '2026-12-17'
  log.now.value = new Date(2026, 11, 17, 0)
  assert.equal(schedule.current.value.action, 'rest')
  assert.equal(dueReminder(schedule.timeline.value[0], 0), null)
  log.now.value = new Date(2026, 11, 17, 9)
  log.mealWindowsToday.value = [{ id: 'breakfast', planId: 'm', title: '早餐', start: '09:00', end: '09:30' }]
  assert.equal(dueReminder(schedule.current.value, schedule.minutesNow.value).title, '早餐')
})

test('智能安排整批校验，冲突不写入，确认后保留重复时段和原模板，旧预览失效', async () => {
  const s = await open()
  complete(s)
  s.save({ start: '22:00', end: '07:00', action: 'rest', sleep: true, repeat: true })
  s.saveTemplate('日常')
  const before = s.snapshot.value
  const draft = { ...s.planningSnapshot(), action: 'run', sessions: [
    { start: '10:00', end: '10:25' }, { start: '12:15', end: '12:35' },
  ] }
  assert.throws(() => s.addWorkouts(draft), /重叠/)
  assert.deepEqual(s.snapshot.value, before)
  draft.sessions[1] = { start: '14:00', end: '14:20' }
  s.addWorkouts(draft)
  assert.equal(s.timeline.value.filter(t => t.type === 'run').length, 2)
  assert.ok(s.snapshot.value.some(t => t.sleep && t.repeat))
  assert.deepEqual(s.templates.value[0].slots, before)
  assert.throws(() => s.addWorkouts(draft), /重新生成/)
})

test('智能安排可以关联当天任务，缺少必选项时只进草稿，任务进度变化后拒绝旧方案', async () => {
  const s = await open()
  log.todayPlans.value = [{ id: 'p', title: '跑步目标', type: 'run', total: 30, completed: 0 }]
  const draft = { ...s.planningSnapshot(), taskId: 'p', sessions: [{ start: '17:00', end: '17:30' }] }
  log.todayPlans.value[0].completed = 15
  assert.throws(() => s.addWorkouts(draft), /重新生成/)
  s.addWorkouts({ ...draft, ...s.planningSnapshot(), sessions: [{ start: '17:00', end: '17:15' }] })
  assert.equal(s.drafting.value, true)
  assert.equal(s.activeTimeline.value.length, 0)
  complete(s)
  assert.equal(s.workouts.value.next.taskId, 'p')
  assert.equal(log.todayPlans.value[0].completed, 15)
})

test('通用运动目标按时段选择步行和跑步，套用模板后保留运动方式', async () => {
  const s = await open()
  complete(s)
  log.todayPlans.value = [{ id: 'mixed', title: '每日运动', type: 'exercise', total: 45, completed: 0 }]
  s.addWorkouts({ ...s.planningSnapshot(), taskId: 'mixed', sessions: [
    { start: '17:00', end: '17:25', workout: 'run' }, { start: '19:00', end: '19:20', workout: 'walk' },
  ] })
  s.saveTemplate('两段运动')
  s.applyTemplate(s.templates.value[0].id)
  const items = s.timeline.value.filter(t => t.taskId === 'mixed')
  assert.deepEqual(items.map(t => scheduleAppearance(t).workout), ['run', 'walk'])
  assert.equal(items[0].title, '每日运动 · 跑步')
})
