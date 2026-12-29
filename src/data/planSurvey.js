import { isWorkoutPlan, shiftDay } from './healthLog.js'

export const mealChoices = [
  { label: '早餐', start: '07:00', end: '09:00' },
  { label: '午餐', start: '11:30', end: '13:30' },
  { label: '晚餐', start: '17:30', end: '19:30' },
]

const weekdays = [1, 2, 3, 4, 5, 6, 7]
const patterns = { 2: [1, 4], 3: [1, 3, 5], 4: [1, 3, 5, 7] }

// 先避开已有运动，再满足日期偏好，最后尽量把运动日分开。
function chooseDays(count, busy, preference) {
  if (!busy.size && preference === 'spread') return patterns[count]
  const candidates = []
  function collect(days, start) {
    if (days.length === count) {
      candidates.push(days)
      return
    }
    for (let day = start; day <= 7; day++) collect([...days, day], day + 1)
  }
  collect([], 1)
  function cost(days) {
    const overlap = days.filter(day => busy.has(day)).length
    const outside = days.filter(day => preference === 'weekdays' ? day > 5 : preference === 'weekend' && day <= 5).length
    const active = new Set([...days, ...busy])
    const adjacent = weekdays.filter(day => active.has(day) && active.has(day + 1)).length
    const distance = days.reduce((sum, day, i) => sum + Math.abs(day - patterns[count][i]), 0)
    return overlap * 10000 + outside * 1000 + adjacent * 100 + distance
  }
  return candidates.map(days => ({ days, cost: cost(days) })).sort((a, b) => a.cost - b.cost)[0].days
}

export function suggestWeek({ activity, minutes, count, meals, preference = 'spread' }, weekStart, plans = []) {
  if (!['walk', 'run', 'mix'].includes(activity) || ![10, 20, 30].includes(minutes)
    || ![2, 3, 4].includes(count)) return null

  const dates = weekdays.map(day => shiftDay(weekStart, day - 1))
  const busy = new Set()
  for (const plan of plans) {
    for (const task of plan.occurrences ?? [plan]) {
      const index = dates.indexOf(task.periodKey)
      if (task.period === 'day' && isWorkoutPlan(task.type) && index >= 0) busy.add(index + 1)
    }
  }
  const days = chooseDays(count, busy, preference)
  const tasks = []
  const agenda = weekdays.map(day => {
    const index = days.indexOf(day)
    const type = activity === 'mix' ? (index % 2 ? 'run' : 'walk') : activity
    const label = type === 'walk' ? '步行' : '跑步'
    if (index >= 0) {
      let task = tasks.find(task => task.type === type)
      if (!task) {
        task = { type, title: label, metric: 'minutes', total: minutes, weekdays: [] }
        tasks.push(task)
      }
      task.weekdays.push(day)
    }
    return { day, date: dates[day - 1], label: index >= 0 ? label : '', busy: busy.has(day) }
  })
  const selected = mealChoices.filter(item => meals.includes(item.label))
  if (selected.length) {
    tasks.push({
      title: '每日饮食记录', type: 'meal', total: selected.length, weekdays: [...weekdays],
      mealWindows: selected.map(({ start, end }) => ({ start, end })),
    })
  }
  return {
    agenda, selected, total: minutes * count,
    draft: { period: 'week', weekOffset: 1, title: selected.length ? '一周运动与饮食' : '一周运动计划', tasks },
  }
}
