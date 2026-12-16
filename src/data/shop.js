import { computed, ref } from 'vue'

const formatCny = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' })
const shortDate = new Intl.DateTimeFormat('zh-CN', {
  month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
})

export const shopMoney = cents => formatCny.format(cents / 100)
export const shopDate = value => shortDate.format(new Date(value))

export const orderLabels = {
  PENDING_PAYMENT: '待支付',
  PENDING_SHIPMENT: '待发货',
  SHIPPED: '待收货',
  COMPLETED: '已完成',
  CANCELED: '已取消',
}

export function createShopState(api) {
  const state = ref(null)
  const loading = ref(false)
  const updating = ref(false)
  const error = ref('')
  const products = computed(() => state.value?.products ?? [])
  const cart = computed(() => state.value?.cart ?? [])
  const wallet = computed(() => state.value?.wallet ?? { available: 0, frozen: 0 })
  const cartCount = computed(() => cart.value.reduce((count, line) => count + line.quantity, 0))
  let refreshRequest
  let quantityRequest

  function refresh() {
    if (refreshRequest) return refreshRequest
    if (quantityRequest) return quantityRequest.then(refresh, refresh)
    loading.value = true
    error.value = ''
    refreshRequest = api.state().then(data => {
      state.value = data
      return true
    }).catch(failure => {
      error.value = failure.message
      return false
    }).finally(() => {
      loading.value = false
      refreshRequest = null
    })
    return refreshRequest
  }

  async function setQuantity(productId, quantity) {
    if (quantityRequest) return
    updating.value = true
    const previousRefresh = refreshRequest
    quantityRequest = (async () => {
      if (previousRefresh) await previousRefresh
      state.value = await api.setQuantity(productId, quantity)
      error.value = ''
    })().finally(() => {
      updating.value = false
      quantityRequest = null
    })
    return quantityRequest
  }

  return { api, products, cart, wallet, cartCount, loading, updating, error, refresh, setQuantity }
}
