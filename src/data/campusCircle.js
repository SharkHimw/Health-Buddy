import { computed, inject, ref } from 'vue'

export const circleKey = Symbol('partnerCircles')
export const useCircles = () => inject(circleKey)
export const kinds = ['好友', '家庭', '校园', '职场', '兴趣', '公益']
export const stages = [
  { name: '青草地', at: 0 }, { name: '宠物小窝', at: 5 },
  { name: '小花园', at: 20 }, { name: '秋千乐园', at: 50 }, { name: '运动场', at: 100 },
]

export function progress(circle) {
  if (!circle) return null
  const distance = circle.settings.metric === 'km'
  const value = distance ? circle.km : circle.weekly
  const goal = circle.settings.goal
  return {
    value, goal, unit: distance ? '公里' : '人次', mine: distance ? circle.myKm : circle.mine,
    remaining: Math.max(0, Math.round((goal - value) * 100) / 100),
    percent: Math.min(100, 100 * value / goal),
  }
}

export function house(total) {
  const current = stages.findLastIndex(stage => total >= stage.at)
  return { current: stages[current], next: stages[current + 1] }
}

// 在 BuddyApp 内按账号创建，两个入口共用同一份数据。写操作期间丢弃较早发出的查询。
export function createCircles(request) {
  const state = ref(null)
  const current = computed(() => state.value?.current)
  const goal = computed(() => progress(current.value))
  const unread = computed(() => state.value?.groups.some(g => g.unread))
  const busy = ref(false)
  const loading = ref(false)
  const error = ref('')
  let version = 0
  async function load() {
    const token = ++version
    loading.value = true
    try {
      const result = await request('/api/circles')
      if (token !== version) return
      if (!Array.isArray(result?.groups) || !result.today) throw new Error('无法读取伙伴圈，请刷新重试')
      state.value = result
      error.value = ''
    } catch (e) {
      if (token === version) {
        if ([401, 403].includes(e.status)) state.value = null
        error.value = e.message
      }
    } finally {
      if (token === version) loading.value = false
    }
  }
  function refresh() {
    if (!busy.value) return load()
  }
  async function change(path, method = 'PUT', body) {
    if (busy.value) throw new Error('正在保存，请稍等')
    busy.value = true
    ++version
    loading.value = false
    try {
      const result = await request('/api/circles' + path, {
        method, ...(body === undefined ? {} : { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }),
      })
      await load()
      return result
    } catch (e) {
      if ([403, 404].includes(e.status)) await load()
      throw e
    } finally {
      busy.value = false
    }
  }
  const discover = q => request('/api/circles/discover?' + new URLSearchParams({ q }))
  return { state, current, goal, unread, busy, loading, error, refresh, change, discover }
}
