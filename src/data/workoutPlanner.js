export const lengths = [5, 10, 15, 20, 25, 30, 40, 45, 60, 90, 120]
export const levels = ['备选', '较低', '一般', '喜欢', '首选']
export const presets = [
  { name: '轻松', minimum: 10, maximum: 20 },
  { name: '适中', minimum: 15, maximum: 30 },
  { name: '集中', minimum: 30, maximum: 60 },
]
const defaults = [
  { start: '07:00', end: '08:00', preference: 3 },
  { start: '12:30', end: '13:30', preference: 2 },
  { start: '17:00', end: '18:00', preference: 5 },
  { start: '19:00', end: '21:00', preference: 4 },
]
const validTime = value => typeof value === 'string' && /^(?:[01]\d|2[0-3]):[0-5]\d$/.test(value)
export const minutes = time => Number(time.slice(0, 2)) * 60 + Number(time.slice(3))
export const clock = m => String(Math.floor(m / 60)).padStart(2, '0') + ':' + String(m % 60).padStart(2, '0')

export function timeName(start) {
  if (!validTime(start)) return '自定义'
  return start < '11:00' ? '早晨' : start < '14:00' ? '中午' : start < '17:00' ? '下午'
    : start < '19:00' ? '傍晚' : '晚上'
}

function validWindow(w) {
  return validTime(w?.start) && validTime(w.end) && w.start < w.end
    && Number.isInteger(w.preference) && w.preference >= 1 && w.preference <= 5
}

// 旧版只保存选中的时段。保留原来的选择，同时允许用户重新勾选缺失的快捷时段。
export function plannerPreferences(saved, minute) {
  const restored = lengths.includes(saved?.minimum) && lengths.includes(saved.maximum)
    && saved.minimum <= saved.maximum && Array.isArray(saved.windows) && saved.windows.length > 0
    && saved.windows.length <= 24 && saved.windows.every(validWindow)
  const windows = (restored ? saved.windows : defaults).map(w => ({
    start: w.start, end: w.end, preference: w.preference, enabled: w.enabled !== false,
  }))
  if (restored && saved.windows.every(w => w.enabled === undefined)) {
    for (const w of defaults) {
      if (windows.length < 24 && !windows.some(v => w.start < v.end && v.start < w.end)) {
        windows.push({ ...w, enabled: false })
      }
    }
    windows.sort((a, b) => a.start.localeCompare(b.start))
  }
  if (!restored && minute >= 21 * 60) {
    windows.push({ start: '21:00', end: '23:59', preference: 3, enabled: true })
  }
  return {
    restored, windows, minimum: restored ? saved.minimum : 15, maximum: restored ? saved.maximum : 30,
    action: saved?.action === 'run' ? 'run' : 'walk',
    custom: Number.isInteger(saved?.custom) && saved.custom >= 5 && saved.custom <= 1440
      && saved.custom % 5 === 0 ? saved.custom : 30,
  }
}

// 仅传递今天仍可用的时段，保存偏好时保留已过时段供次日使用。
export function requestWindows(windows, now) {
  const result = []
  for (const w of windows) {
    if (!w.enabled) continue
    if (!validWindow(w)) throw new Error('请填好可用时间，结束时间要晚于开始时间。')
    const start = minutes(w.start)
    const end = minutes(w.end)
    if (end <= now) continue
    if (result.some(v => start < v.end && v.start < end)) throw new Error('所选时段有重叠，请修改时间或取消勾选。')
    result.push({ start, end, preference: w.preference })
  }
  if (!result.length) throw new Error('请勾选至少一个还没结束的时段，或添加自定义时间。')
  return result
}

export function sameSessions(a, b) {
  return a.length === b.length && a.every((s, i) => s.start === b[i].start && s.end === b[i].end)
}

export function recommendationReason({ optimal, greedy }) {
  if (optimal.minutes > greedy.minutes) return `比另一种安排多运动 ${optimal.minutes - greedy.minutes} 分钟。`
  if (optimal.sessions.length < greedy.sessions.length) {
    return `同样的运动时长，可以少安排 ${greedy.sessions.length - optimal.sessions.length} 次。`
  }
  if (optimal.score > greedy.score) return '时长和次数相同，这组时间更符合你的偏好。'
  return '已避开今天的其他安排。'
}
