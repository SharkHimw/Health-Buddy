import { optionalTotal, periodKey, shiftDay, workoutMinutes } from './healthLog.js'

// 周期采用 YYYY-MM 或 YYYY，运动按与周目标相同的本地日历分组。
export function shiftPeriod(key, offset) {
  const [year, month] = key.split('-').map(Number)
  if (!month) return String(year + offset)
  return periodKey(new Date(year, month - 1 + offset, 1), 'day').slice(0, 7)
}

function calendar(key, today) {
  const year = key.length === 4
  const start = key + (year ? '-01-01' : '-01')
  const end = shiftDay(shiftPeriod(key, 1) + (year ? '-01-01' : '-01'), -1)
  const points = Array.from({ length: year ? 12 : Number(end.slice(-2)) }, (_, i) => {
    const date = key + '-' + String(i + 1).padStart(2, '0')
    return { date, label: (i + 1) + (year ? '月' : '日'), future: date > today, events: [] }
  })
  return { start, end, points, bucket: date => points[Number(date.slice(key.length + 1, key.length + 3)) - 1] }
}

function workoutTotals(records) {
  const count = records.length
  return {
    minutes: workoutMinutes(records), count,
    distance: count ? optionalTotal(records, 'distanceKm') : 0,
    missing: records.filter(r => !Number.isFinite(r.distanceKm)).length,
  }
}

function mealTotals(records) {
  return {
    count: records.length,
    calories: optionalTotal(records, 'estimatedCalories'),
    missing: records.filter(r => !Number.isFinite(r.estimatedCalories)).length,
    shared: records.filter(r => r.sharedWithPet).length,
    days: new Set(records.map(r => periodKey(r.at, 'day'))).size,
  }
}

function entryTrend(key, today, entries, kind, totals) {
  const { points, bucket } = calendar(key, today)
  const groups = new Map(points.map(point => [point, []]))
  const records = []
  for (const entry of entries) {
    if (entry.kind !== kind || entry.source === '演示识别') continue
    const date = periodKey(entry.at, 'day')
    if (date > today || !date.startsWith(key)) continue
    groups.get(bucket(date)).push(entry)
    records.push(entry)
  }
  for (const point of points) {
    if (!point.future) Object.assign(point, totals(groups.get(point)))
  }
  return { points, ...totals(records) }
}

export function workoutTrend(key, today, entries) {
  return entryTrend(key, today, entries, 'workout', workoutTotals)
}

export function mealTrend(key, today, entries) {
  return entryTrend(key, today, entries, 'meal', mealTotals)
}

export function weeklyGain(diary) {
  const monday = periodKey(diary.today + 'T12:00:00', 'week')
  return diary.days.reduce((sum, day) => day.date >= monday && day.date <= diary.today
    ? sum + day.activity + day.bonus : sum, 0)
}

export function growthTrend(key, diary, history = []) {
  const { start, end, points, bucket } = calendar(key, diary.today)
  const days = new Map(diary.days.map(day => [day.date, day]))
  const statuses = new Map(history.map(day => [day.date, day.status]))
  // 领养前导入的历史积分计入起始余额，领养前的日期留白。
  const first = diary.adopted > start ? diary.adopted : start
  let total = diary.days.reduce((sum, day) => day.date < first ? sum + day.activity + day.bonus : sum, 0)
  let gained = 0
  let previous = history.filter(day => day.date < first).at(-1)?.status
  for (let date = first; date <= end && date <= diary.today; date = shiftDay(date, 1)) {
    const point = bucket(date)
    const { activity = 0, bonus = 0 } = days.get(date) ?? {}
    const status = statuses.get(date)
    total += activity + bonus
    gained += activity + bonus
    point.total = total
    point.bonus = (point.bonus ?? 0) + bonus
    point.activity = (point.activity ?? 0) + activity
    point.sick = (point.sick ?? 0) + Number(status === 'sick')
    const mark = (type, label) => point.events.push({ type, label, date, total })
    if (date === diary.adopted) mark('heart', '初次相遇')
    else if (diary.adopted && date.slice(4) === diary.adopted.slice(4)) {
      mark('heart', '相伴 ' + (Number(date.slice(0, 4)) - Number(diary.adopted.slice(0, 4))) + ' 周年')
    }
    if (date === diary.youthAt) mark('star', '进入青年期')
    if (date === diary.adultAt) mark('star', '进入成年期')
    if (status && status !== previous) {
      if (status === 'sick') mark('sick', '生病了，暂停成长')
      if (status === 'recovering') mark('recovering', '恢复中')
      if (status === 'healthy' && previous) mark('healthy', '恢复健康')
      previous = status
    }
  }
  return { points, gained }
}
