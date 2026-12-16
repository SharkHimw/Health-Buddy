export const stages = [
  { id: 'baby', label: '幼年期', start: 0 },
  { id: 'youth', label: '青年期', start: 150 },
  { id: 'adult', label: '成年期', start: 600 },
]

export function growthProgress(value) {
  const total = Math.max(0, Math.trunc(Number(value) || 0))
  const index = stages.findLastIndex(stage => total >= stage.start)
  const current = stages[index]
  const next = stages[index + 1]
  const level = Math.floor(total / 50) + 1
  const goal = next?.start ?? level * 50
  const start = next ? current.start : goal - 50
  return {
    total, level, stage: current.id, stageLabel: current.label,
    nextLabel: next?.label ?? ('Lv.' + (level + 1)),
    earned: total - start, required: goal - start, remaining: goal - total,
    growth: Math.floor(100 * (total - start) / (goal - start)),
  }
}

const phrases = {
  morning: ['早呀，我睡醒啦！', '新的一天开始啦！', '早安，今天也慢慢来吧。'],
  awake: ['想出去看看小蝴蝶！', '今天想去哪儿逛逛？', '我在这儿陪你。'],
  night: ['困困了，想钻进被窝。', '今天过得好快呀。', '辛苦了一天，好好休息吧。'],
  walking: ['等等我，小脚脚来啦！', '出发，去看看新风景！', '一起走走，吹吹风吧。'],
  running: ['扑棱扑棱，跟上啦！', '跟着自己的节奏跑吧！', '放松肩膀，慢慢来。'],
  'workout-paused': ['呼，让我坐一会儿～', '坐下来看看风景吧。', '歇一会儿，不着急。'],
}
export function petPhrase(stage, pose) {
  return phrases[pose]?.[stages.findIndex(s => s.id === stage)]
}
