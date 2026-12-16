import assert from 'node:assert/strict'
import { beforeEach, test } from 'node:test'
import { createSSRApp } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { createHealthLog } from '../src/data/healthLog.js'

const storageKey = 'health-buddy.health-log.v1'
const date = (day, hour = 12) => new Date(2026, 10, day, hour)
const seed = (plans = [], entries = []) => localStorage.setItem(storageKey, JSON.stringify({ plans, entries }))
const task = (title, weekdays, options = {}) => ({ title, weekdays, type: 'general', total: 1, ...options })
let clock

beforeEach((t) => {
  const storage = new Map()
  globalThis.localStorage = { getItem: key => storage.get(key), setItem: (key, value) => storage.set(key, value) }
  t.mock.timers.enable({ apis: ['Date'], now: date(16) })
  clock = day => t.mock.timers.setTime(+date(day))
  seed()
})

async function openLog() {
  let log
  await renderToString(createSSRApp({
    setup() {
      log = createHealthLog()
      return () => null
    },
  }))
  return log
}

test('今日运动时长仅累计当天已保存的运动记录', async () => {
  seed([], [
    { kind: 'workout', at: date(15), elapsedSeconds: 300 },
    { kind: 'workout', at: date(16, 8), elapsedSeconds: 600 },
    { kind: 'workout', at: date(16, 10), elapsedSeconds: 90 },
    { kind: 'meal', at: date(16, 11) },
  ])
  const log = await openLog()
  assert.equal(log.workoutMinutesToday.value, 11.5)
  clock(17)
  assert.equal((await openLog()).workoutMinutesToday.value, 0)
})

test('下一周按星期显示不同任务，每天独立完成', async () => {
  let log = await openLog()
  const id = log.savePlan({
    period: 'week', weekStart: '2026-11-23', title: '下周安排',
    tasks: [task('拉伸', [1, 3, 5]), task('跳绳', [2, 4, 6])],
  })
  assert.ok(id)
  assert.deepEqual(log.todayPlans.value, [])
  assert.equal(log.plans.value[0].status, 'upcoming')

  clock(23)
  log = await openLog()
  assert.deepEqual(log.todayPlans.value.map(plan => plan.title), ['拉伸'])
  const monday = log.todayPlans.value[0].id
  log.checkIn(monday)
  assert.equal(log.todayPlans.value[0].done, true)

  clock(24)
  log = await openLog()
  assert.deepEqual(log.todayPlans.value.map(plan => plan.title), ['跳绳'])
  log.checkIn(monday)
  assert.equal(log.todayPlans.value[0].done, false)

  clock(25)
  log = await openLog()
  assert.equal(log.todayPlans.value[0].title, '拉伸')
  assert.equal(log.todayPlans.value[0].done, false)
  assert.equal(log.plans.value[0].completed, 1)
  assert.equal(log.plans.value[0].total, 6)

  clock(29)
  log = await openLog()
  assert.deepEqual(log.todayPlans.value, [])
})

test('周计划运动和用餐只累计同一天的合适记录', async () => {
  clock(23)
  const log = await openLog()
  log.savePlan({
    period: 'week', weekStart: '2026-11-23', title: '运动和用餐',
    tasks: [
      task('跑步', [1, 3], { type: 'run', metric: 'distance', total: 2 }),
      task('记录午餐', [1], { type: 'meal', mealWindows: [{ start: '12:00', end: '13:00' }] }),
    ],
  })
  log.saveWorkout({ type: 'run', startedAt: date(22).toISOString(), elapsedSeconds: 1800, distanceKm: 4 })
  log.saveWorkout({ type: 'walk', startedAt: date(23).toISOString(), elapsedSeconds: 1800, distanceKm: 4 })
  log.saveWorkout({ type: 'run', startedAt: date(23).toISOString(), elapsedSeconds: 600, distanceKm: 2 })
  clock(23)
  log.saveMeal({ id: 'lunch' })
  assert.deepEqual(log.todayPlans.value.map(plan => plan.completed), [2, 1])
  assert.equal(log.mealWindowsToday.value[0].title, '记录午餐')
  assert.deepEqual(log.weeklyGoal.value, { completed: 1, target: 2, unit: '项', label: '本周运动安排' })

  clock(24)
  const tuesday = await openLog()
  assert.deepEqual(tuesday.todayPlans.value, [])
  assert.deepEqual(tuesday.mealWindowsToday.value, [])
})

test('阶段目标跨月累计，包含起止日，排除范围之外的记录', async () => {
  const log = await openLog()
  const id = log.savePlan({
    period: 'stage', startDate: '2026-11-28', endDate: '2026-12-02',
    title: '累计步行', type: 'walk', metric: 'minutes', total: 40,
  })
  for (const day of [date(27), date(28), new Date(2026, 11, 2, 23, 59), new Date(2026, 11, 3)]) {
    log.saveWorkout({ startedAt: day.toISOString(), elapsedSeconds: 1200, type: 'walk' })
  }
  const goal = log.plans.value.find(plan => plan.id === id)
  assert.equal(goal.completed, 40)
  assert.equal(goal.status, 'upcoming')
  assert.equal(goal.done, true)
  assert.equal(log.currentPlans.value.length, 0)
})

test('已保存的月计划和旧版周累计计划保留原有进度', async () => {
  seed([
    { id: 'month', period: 'month', periodKey: '2026-11-01', type: 'meal', total: 4, title: '午餐记录',
      mealWindows: [{ start: '12:00', end: '13:00' }] },
    { id: 'week', period: 'week', periodKey: '2026-11-16', type: 'general', checkIns: 2, total: 5, title: '整理' },
  ], [
    { kind: 'meal', at: date(30).toISOString() },
    { kind: 'meal', at: date(16, 13).toISOString() },
    { kind: 'meal', at: new Date(2026, 11, 1, 12).toISOString() },
  ])
  const log = await openLog()
  const [stage, week] = log.plans.value
  assert.deepEqual([stage.period, stage.startDate, stage.endDate, stage.completed], ['stage', '2026-11-01', '2026-11-30', 1])
  assert.equal(week.completed, 2)
  log.savePlan({ ...stage, title: '学校午餐' })
  assert.equal(log.plans.value[0].completed, 1)
  assert.equal(log.mealWindowsToday.value[0].title, '学校午餐')
})

test('拒绝空星期和倒序日期，不写入无效计划', async () => {
  const log = await openLog()
  assert.equal(log.savePlan({ title: '没有安排', period: 'week', weekStart: '2026-11-23', tasks: [task('拉伸', [])] }), null)
  assert.equal(log.savePlan({ title: '倒序目标', period: 'stage', startDate: '2026-12-02', endDate: '2026-11-28',
    type: 'general', total: 1 }), null)
  assert.equal(log.plans.value.length, 0)
})


test('编辑已有步行计划只能改名称或切换为跑步', async () => {
  const log = await openLog()
  const initial = { title: '晚饭后步行', period: 'day', type: 'walk', metric: 'distance', total: 2.5 }
  const id = log.savePlan(initial)
  const draft = { ...initial, id }
  assert.equal(log.savePlan({ ...draft, total: 3 }), null)
  assert.equal(log.savePlan({ ...draft, metric: 'minutes' }), null)
  assert.equal(log.savePlan({ ...draft, type: 'exercise' }), null)
  assert.equal(log.savePlan({ ...draft, title: '晚饭后跑步', type: 'run' }), id)
  const updated = log.todayPlans.value.find(plan => plan.id === id)
  assert.deepEqual([updated.title, updated.type, updated.total, updated.metric], ['晚饭后跑步', 'run', 2.5, 'distance'])
  assert.equal(log.savePlan({ ...draft, title: '恢复步行' }), id)
  log.deletePlan(id)
  assert.equal(log.todayPlans.value.length, 0)
})

test('已保存的跑步安排和阶段目标不能改日期', async () => {
  const log = await openLog()
  const week = log.savePlan({
    period: 'week', weekStart: '2026-11-16', title: '运动周',
    tasks: [task('跑步', [1, 3], { type: 'run', total: 15 })],
  })
  const weekPlan = log.plans.value.find(plan => plan.id === week)
  const run = weekPlan.tasks[0]
  assert.equal(log.savePlan({ ...weekPlan, tasks: [{ ...run, weekdays: [2] }] }), null)
  assert.equal(log.savePlan({ ...weekPlan, tasks: [{ ...run, type: 'walk', title: '步行' }] }), week)
  assert.equal(log.todayPlans.value[0].type, 'walk')

  const stage = { period: 'stage', title: '跑步阶段目标', startDate: '2026-11-16', endDate: '2026-12-16', type: 'run', total: 120 }
  const id = log.savePlan(stage)
  assert.equal(log.savePlan({ ...stage, id, endDate: '2026-12-20' }), null)
  assert.equal(log.savePlan({ ...stage, id, type: 'walk' }), id)
})

