import assert from 'node:assert/strict'
import test from 'node:test'
import { growthTrend, mealTrend, shiftPeriod, weeklyGain, workoutTrend } from '../src/data/recordTrends.js'

const workout = (date, seconds, distanceKm) => ({
  kind: 'workout', at: date + 'T12:00:00', elapsedSeconds: seconds, distanceKm,
})

test('切换自然月和年，覆盖闰日和跨年', () => {
  assert.equal(shiftPeriod('2024-01', -1), '2023-12')
  assert.equal(shiftPeriod('2024-12', 1), '2025-01')
  assert.equal(shiftPeriod('2024', -1), '2023')
  assert.equal(workoutTrend('2024-02', '2024-03-01', []).points.length, 29)
  assert.equal(workoutTrend('2025-02', '2025-03-01', []).points.length, 28)
})

test('日、月汇总只包含运动，区分零、未测和未来，无跨期数据', () => {
  const entries = [
    workout('2023-12-31', 1800, 2), workout('2024-02-01', 59, null),
    workout('2024-02-01', 61, 0), workout('2024-02-02', 90, null),
    workout('2024-02-03', 1500, 2.51), workout('2024-02-12', 60, 1),
    { kind: 'meal', at: '2024-02-03T12:00:00' }, { kind: 'steps', at: '2024-02-02T12:00:00' },
  ]
  const month = workoutTrend('2024-02', '2024-02-10', entries)
  assert.equal(month.count, 4)
  assert.equal(month.minutes, 28.5)
  assert.equal(month.distance, 2.51)
  assert.equal(month.missing, 2)
  assert.equal(month.points[0].distance, 0)
  assert.equal(month.points[0].minutes, 2)
  assert.equal(month.points[1].distance, null)
  assert.equal(month.points[3].distance, 0)
  assert.equal(month.points[11].count, undefined)
  const year = workoutTrend('2024', '2024-02-10', entries)
  assert.equal(year.points[1].minutes, month.minutes)
  assert.equal(year.points[2].future, true)
  assert.equal(year.count, month.count)
})

test('月和年按确认时间汇总真实餐次，统计记录天数、估算热量和分享次数', () => {
  const meal = (date, estimatedCalories, sharedWithPet = false) => ({
    kind: 'meal', at: date + 'T12:00:00', estimatedCalories, sharedWithPet,
  })
  const entries = [
    meal('2023-12-31', 99), meal('2024-01-31', 200), meal('2024-02-01', 300, true),
    meal('2024-02-01', null), meal('2024-02-02', 0), meal('2024-02-03', null, true),
    { ...meal('2024-02-04', 500), source: '演示识别' },
    { ...workout('2024-02-05', 900, 1), estimatedCalories: 80 }, meal('2024-02-11', 100),
  ]
  const month = mealTrend('2024-02', '2024-02-10', entries)
  assert.equal(month.count, 4)
  assert.equal(month.days, 3)
  assert.equal(month.shared, 2)
  assert.equal(month.calories, 300)
  assert.equal(month.missing, 2)
  assert.equal(month.points[0].count, 2)
  assert.equal(month.points[0].missing, 1)
  assert.equal(month.points[1].calories, 0)
  assert.equal(month.points[2].calories, null)
  assert.equal(month.points[3].count, 0)
  assert.equal(month.points[3].calories, null)
  assert.equal(month.points[10].count, undefined)
  const year = mealTrend('2024', '2024-02-10', entries)
  assert.equal(year.count, 5)
  assert.equal(year.days, 4)
  assert.equal(year.calories, 500)
  for (const key of ['count', 'days', 'shared', 'calories', 'missing']) assert.equal(year.points[1][key], month[key])
  assert.equal(year.points[2].future, true)
})

test('无热量信息时仍可以查看饮食记录和分享次数', () => {
  const result = mealTrend('2024-02', '2024-03-01', [{ kind: 'meal', at: '2024-02-29T08:00:00', sharedWithPet: true }])
  assert.equal(result.calories, null)
  assert.equal(result.points[28].shared, 1)
  assert.equal(result.count, 1)
  assert.equal(result.missing, 1)
})

test('成长曲线使用日记里的真实积分，领养前留白，养病保持平坦并标注状态变化', () => {
  const diary = {
    adopted: '2024-12-27', today: '2025-01-05', youthAt: '2025-01-03',
    days: [
      ...[27, 28, 29, 30].map(d => ({ date: '2024-12-' + d, activity: 20, bonus: 10 })),
      { date: '2025-01-03', activity: 20, bonus: 10 },
    ],
  }
  const history = ['sick', 'sick', 'recovering', 'healthy'].map((status, i) => ({ date: '2025-01-0' + (i + 1), status }))
  const december = growthTrend('2024-12', diary)
  assert.equal(december.points[25].total, undefined)
  assert.equal(december.points[26].events[0].type, 'heart')
  assert.equal(december.gained, 120)
  assert.equal(weeklyGain(diary), 60)
  const january = growthTrend('2025-01', diary, history)
  assert.deepEqual(january.points.slice(0, 6).map(p => p.total), [120, 120, 150, 150, 150, undefined])
  assert.equal(january.gained, 30)
  const year = growthTrend('2025', diary, history)
  assert.equal(year.points[0].total, 150)
  assert.equal(year.points[0].sick, 2)
  assert.deepEqual(year.points[0].events.map(e => e.type), ['sick', 'star', 'recovering', 'healthy'])
  assert.equal(growthTrend('2025', { ...diary, today: '2025-12-31' }).points[11].events[0].label, '相伴 1 周年')
})
