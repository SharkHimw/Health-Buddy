import { growthProgress, stages } from './growth.js'
import { periodKey } from './healthLog.js'

// 日记日期已经按北京时间结算。以固定的周一为起点，跨年也按顺序轮换。
const firstMonday = Date.parse('2026-01-05')
const weekMs = 7 * 86400000
const rotations = [
  [['points', '收集成长点', 60, '点'], ['bonusDays', '陪伴满 5 分钟', 3, '天']],
  [['levels', '一起升两级', 2, '级'], ['activeDays', '有成长就打卡', 4, '天']],
  [['points', '成长点大丰收', 90, '点'], ['fullDays', '单日攒满 30 点', 2, '天']],
  [['bonus', '收集陪伴奖励', 40, '点'], ['activity', '攒下运动陪伴点', 45, '点']],
]

export function growthChallenges(diary) {
  const monday = periodKey(diary.today + 'T12:00:00', 'week')
  const week = (Date.parse(monday) - firstMonday) / weekMs
  const tasks = rotations[((week % rotations.length) + rotations.length) % rotations.length]
  const month = diary.today.slice(0, 7)
  const stats = { points: 0, activity: 0, activeDays: 0, bonus: 0, bonusDays: 0, fullDays: 0 }
  let monthPoints = 0
  for (const day of diary.days) {
    if (day.date > diary.today) continue
    const points = day.activity + day.bonus
    if (day.date.startsWith(month)) monthPoints += points
    if (day.date < monday) continue
    stats.points += points
    stats.activity += day.activity
    stats.bonus += day.bonus
    if (points > 0) stats.activeDays++
    if (day.bonus > 0) stats.bonusDays++
    if (points === 30) stats.fullDays++
  }
  // 比较期初和当前等级，保留期初未满一级的点数。
  const gainedLevels = points => growthProgress(diary.total).level - growthProgress(diary.total - points).level
  stats.levels = gainedLevels(stats.points)
  return [
    ...tasks.map(([key, title, target, unit]) => ({ key, title, target, unit, value: stats[key], period: '本周' })),
    { key: 'monthLevels', title: '升级小火箭', target: 4, unit: '级', value: gainedLevels(monthPoints), period: '本月' },
  ]
}

export function growthMilestones(total) {
  return stages.slice(1).map(stage => ({
    ...stage, remaining: Math.max(0, stage.start - total),
  }))
}
