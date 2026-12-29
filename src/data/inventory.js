import { computed, inject, ref } from 'vue'
import { newId } from './healthLog.js'

export const inventoryKey = Symbol('inventory')
export const useInventory = () => inject(inventoryKey)
export const categories = { all: '全部', outfit: '宠物装扮', food: '宠物食物', other: '其他道具' }
export const slots = { neck: '颈饰', head: '头饰', scene: '场景装饰' }
export const stageOf = level => level >= 13 ? 'adult' : level >= 4 ? 'youth' : 'baby'

export function createInventory(request, shop, care, icons = {}) {
  const state = ref(null)
  const error = ref('')
  const busy = ref(false)
  const loading = ref(false)
  const equipped = computed(() => state.value?.equipped || {})
  const fullness = computed(() => care?.report.value?.fullness ?? state.value?.fullness ?? 0)
  const feedBlock = computed(() => care?.preview.value ? '请先退出宠物健康预览'
    : fullness.value >= 90 ? '已经吃撑啦，等一会儿再吃吧' : '')
  const items = computed(() => (state.value?.items ?? []).map(item => ({
    ...item, image: icons[item.code] || icons.fallback, quantity: item.stored + item.daily,
    worn: !!item.slot && equipped.value[item.slot] === item.code,
  })))
  const fresh = computed(() => items.value.some(item => item.fresh && item.quantity))
  let revision = 0
  const attempts = new Map()

  function accept(data) {
    if (!Array.isArray(data?.items) || !data.equipped) throw new Error('未能读取背包，请更新后端后重试')
    state.value = data
    error.value = ''
  }

  async function refresh() {
    if (busy.value) return
    const version = ++revision
    loading.value = true
    try {
      const data = await request('/api/inventory')
      if (version === revision) accept(data)
    } catch (e) {
      if (version === revision) error.value = e.message
    } finally {
      if (version === revision) loading.value = false
    }
  }

  async function perform(action, item) {
    if (busy.value) throw new Error('正在处理上一项操作')
    if (action === 'feed' && feedBlock.value) throw new Error(feedBlock.value)
    const signature = action + '/' + item.code + '/' + item.price
    const key = attempts.get(signature) || newId()
    attempts.set(signature, key)
    busy.value = true
    ++revision
    loading.value = false
    try {
      const data = await request('/api/inventory', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action, item: item.code, price: item.price, key }),
      })
      accept(data)
      attempts.delete(signature)
      if (action === 'redeem') {
        await shop.refresh()
        if (shop.wallet.value.available !== data.available) await shop.refresh()
      }
      if (action === 'feed' && care) {
        if (care.report.value) care.report.value = { ...care.report.value, fullness: data.fullness }
        await care.refresh()
      }
    } catch (failure) {
      if (failure.status >= 400 && failure.status < 500) attempts.delete(signature)
      throw failure
    } finally { busy.value = false }
  }
  return { state, error, busy, loading, equipped, items, fullness, feedBlock, fresh, refresh, perform }
}
