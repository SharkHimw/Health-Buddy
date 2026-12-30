<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { orderLabels, shopDate, shopMoney } from '../../data/shop.js'
import ProductThumb from './components/ProductThumb.vue'
import ShopLineItems from './components/ShopLineItems.vue'
import ShopTotals from './components/ShopTotals.vue'

const props = defineProps({
  shop: { type: Object, required: true },
  entry: { type: Object, required: true },
})
const emit = defineEmits(['exit', 'browse'])

const screen = ref(props.entry.screen)
const heading = ref(null)
const viewport = ref(null)
const orders = ref([])
const filter = ref(props.entry.filter ?? 'all')
const order = ref(null)
const ordersFromCart = ref(false)
const quote = ref(null)
const useCoins = ref(false)
const confirmingCancel = ref(false)
const loading = ref(true)
const busy = ref(false)
const error = ref('')
const feedback = ref('')
let readVersion = 0
let requestKey = ''

const titles = { cart: '购物车', checkout: '确认订单', orders: '我的订单', detail: '订单详情' }
const filters = [['all', '全部'], ...Object.entries(orderLabels)]
const actions = {
  PENDING_PAYMENT: { action: 'pay', label: '模拟支付' },
  PENDING_SHIPMENT: { action: 'ship', label: '模拟发货' },
  SHIPPED: { action: 'receive', label: '确认收货' },
}
const visibleOrders = computed(() => filter.value === 'all' ? orders.value : orders.value.filter(item => item.status === filter.value))
const cartTotal = computed(() => props.shop.cart.value.reduce((sum, line) => sum + line.product.priceCents * line.quantity, 0))
const cartCanCheckout = computed(() => props.shop.cart.value.length > 0 && props.shop.cart.value.every(line => line.quantity <= line.product.stock))
const orderAction = computed(() => actions[order.value?.status])
const timeline = computed(() => {
  if (!order.value) return []
  const entry = order.value
  return [
    { at: entry.createdAt, label: '创建订单' },
    { at: entry.paidAt, label: '模拟支付成功' },
    { at: entry.shippedAt, label: '已模拟发货' },
    { at: entry.completedAt, label: '已确认收货' },
    { at: entry.canceledAt, label: '订单已取消' },
  ].filter(event => event.at)
})

function newCheckoutKey() {
  return globalThis.crypto?.randomUUID?.() ?? 'checkout-' + Date.now() + '-' + Math.random().toString(36).slice(2)
}

async function focusHeading() {
  await nextTick()
  if (viewport.value) viewport.value.scrollTop = 0
  heading.value?.focus({ preventScroll: true })
}

async function load() {
  const version = ++readVersion
  const destination = screen.value
  loading.value = true
  error.value = ''
  try {
    if (destination === 'cart') {
      const ok = await props.shop.refresh()
      if (!ok && version === readVersion) error.value = props.shop.error.value
    } else if (destination === 'checkout') {
      const latest = await props.shop.api.quote(useCoins.value)
      if (version === readVersion) quote.value = latest
    } else if (destination === 'orders') {
      const latest = await props.shop.api.orders()
      if (version === readVersion) orders.value = latest
      void props.shop.refresh()
    }
  } catch (failure) {
    if (version === readVersion) error.value = failure.message
  } finally {
    if (version === readVersion) loading.value = false
  }
}

function showScreen(destination) {
  screen.value = destination
  error.value = ''
  feedback.value = ''
  confirmingCancel.value = false
  void focusHeading()
}

defineExpose({ back })
function back() {
  if (busy.value) return
  if (confirmingCancel.value) {
    confirmingCancel.value = false
    return
  }
  if (screen.value === 'checkout' || (screen.value === 'orders' && ordersFromCart.value)) {
    ordersFromCart.value = false
    showScreen('cart')
    void load()
  } else if (screen.value === 'detail') {
    showScreen('orders')
    void load()
  } else {
    emit('exit')
  }
}

function openOrdersFromCart() {
  ordersFromCart.value = true
  showScreen('orders')
  void load()
}

async function setQuantity(line, quantity) {
  if (props.shop.updating.value) return
  error.value = ''
  try {
    await props.shop.setQuantity(line.product.id, quantity)
  } catch (failure) {
    error.value = failure.message
    if (failure.status === 409) void props.shop.refresh()
  }
}

function checkout() {
  quote.value = null
  useCoins.value = false
  requestKey = newCheckoutKey()
  showScreen('checkout')
  void load()
}

function toggleCoins(event) {
  useCoins.value = event.target.checked
  requestKey = newCheckoutKey()
  quote.value = null
  void load()
}

function showOrder(item) {
  ++readVersion
  loading.value = false
  order.value = item
  showScreen('detail')
}

async function placeOrder() {
  if (busy.value || loading.value || !quote.value) return
  busy.value = true
  error.value = ''
  try {
    const created = await props.shop.api.createOrder({ requestKey, useCoins: useCoins.value, quoteKey: quote.value.quoteKey })
    filter.value = 'all'
    showOrder(created)
    feedback.value = '模拟订单已创建'
    void props.shop.refresh()
  } catch (failure) {
    if (failure.status === 409) {
      quote.value = null
      requestKey = newCheckoutKey()
    }
    error.value = failure.message
  } finally {
    busy.value = false
  }
}

async function advance(action) {
  if (busy.value || !order.value) return
  busy.value = true
  error.value = ''
  feedback.value = ''
  try {
    order.value = await props.shop.api.transition(order.value.orderNo, action)
    confirmingCancel.value = false
    feedback.value = '订单状态已更新为' + orderLabels[order.value.status]
    void props.shop.refresh()
  } catch (failure) {
    error.value = failure.message
    if (failure.status === 409) {
      try {
        const latest = await props.shop.api.orders()
        order.value = latest.find(item => item.orderNo === order.value.orderNo) ?? order.value
        confirmingCancel.value = false
      } catch {
        // 保留原始错误，用户可以返回列表重新加载。
      }
      void props.shop.refresh()
    }
  } finally {
    busy.value = false
  }
}

function chooseFilter(status) {
  filter.value = status
}

onMounted(() => {
  void focusHeading()
  void load()
})
onUnmounted(() => { ++readVersion })
</script>

<template>
  <section class="shop-flow" aria-labelledby="shop-flow-title">
    <header class="shop-bar">
      <button type="button" class="shop-back" :disabled="busy" @click="back" aria-label="返回上一页">
        <span aria-hidden="true"></span>
      </button>
      <h1 id="shop-flow-title" ref="heading" tabindex="-1">{{ titles[screen] }}</h1>
      <button v-if="screen === 'cart'" type="button" class="shop-text" @click="openOrdersFromCart">我的订单</button>
    </header>

    <div ref="viewport" class="shop-content">
      <p v-if="loading" class="shop-message" role="status">正在读取{{ titles[screen] }}…</p>
      <div v-if="error" class="shop-error" role="alert">
        <p>{{ error }}</p>
        <button v-if="screen !== 'detail' && !busy && !loading" class="shop-text" type="button" @click="load">
          {{ screen === 'checkout' ? '重新核对订单' : '重新加载' }}
        </button>
        <button v-else-if="screen === 'detail' && !busy" class="shop-text" type="button" @click="back">返回订单列表</button>
      </div>
      <p v-if="feedback" class="shop-message good" role="status">{{ feedback }}</p>

      <template v-if="screen === 'cart'">
        <div v-if="!shop.cart.value.length && !loading && !error" class="shop-empty">
          <h2>购物车还是空的</h2>
          <p>回到集市挑选商品，就能体验模拟下单。</p>
          <button class="shop-primary" type="button" @click="emit('browse')">去集市</button>
        </div>
        <ul v-else-if="shop.cart.value.length" class="cart-list">
          <li v-for="line in shop.cart.value" :key="line.product.id" class="cart-row">
            <ProductThumb :name="line.product.name" />
            <div class="cart-product">
              <h2>{{ line.product.name }}</h2>
              <p>{{ shopMoney(line.product.priceCents) }}</p>
              <small v-if="line.quantity > line.product.stock">库存不足，请调整数量</small>
            </div>
            <button type="button" class="shop-text remove" :disabled="shop.updating.value" @click="setQuantity(line, 0)"
              :aria-label="'移除' + line.product.name">移除</button>
            <div class="stepper" :aria-label="line.product.name + '数量'" role="group">
              <button type="button" :disabled="shop.updating.value || line.quantity <= 1" @click="setQuantity(line, line.quantity - 1)"
                :aria-label="'减少' + line.product.name + '的数量'">−</button>
              <output aria-live="polite">{{ line.quantity }}</output>
              <button type="button" :disabled="shop.updating.value || line.quantity >= Math.min(99, line.product.stock)"
                @click="setQuantity(line, line.quantity + 1)" :aria-label="'增加' + line.product.name + '的数量'">+</button>
            </div>
          </li>
        </ul>
      </template>

      <template v-else-if="screen === 'checkout'">
        <p class="simulation-note">模拟 · 无需实际付款或填写收货信息</p>
        <label class="coin-option">
          <span><strong>使用健康币抵扣</strong><small>可用 {{ shop.wallet.value.available }} 枚</small></span>
          <input type="checkbox" :checked="useCoins" :disabled="busy || loading" @change="toggleCoins" />
        </label>
        <template v-if="quote">
          <p v-if="useCoins && !quote.coinsUsed" class="shop-message">当前订单暂无可用抵扣。</p>
          <article class="receipt">
            <h2>订单清单</h2>
            <ShopLineItems :items="quote.items" />
            <ShopTotals :summary="quote" />
          </article>
          <div class="pickup"><span>演示取货点</span><strong>{{ quote.deliveryLabel }}</strong></div>
        </template>
      </template>

      <template v-else-if="screen === 'orders'">
        <p class="simulation-note">模拟 · 无需实际付款</p>
        <div class="shop-filters" role="group" aria-label="按状态筛选订单">
          <button v-for="[status, label] in filters" :key="status" type="button" :aria-pressed="filter === status"
            @click="chooseFilter(status)">{{ label }}</button>
        </div>
        <ul v-if="visibleOrders.length" class="order-list">
          <li v-for="item in visibleOrders" :key="item.orderNo">
            <button type="button" class="order-card" @click="showOrder(item)">
              <span class="order-meta">
                <time :datetime="item.createdAt">{{ shopDate(item.createdAt) }}</time>
                <strong class="order-status" :data-status="item.status">{{ orderLabels[item.status] }}</strong>
              </span>
              <span class="order-preview">
                <ProductThumb :name="item.items[0].productName" />
                <span class="order-product"><strong>{{ item.items[0].productName }}</strong>
                  <small>共 {{ item.items.reduce((total, line) => total + line.quantity, 0) }} 件</small></span>
                <strong class="order-amount">{{ shopMoney(item.totalCents) }} <span aria-hidden="true">›</span></strong>
              </span>
            </button>
          </li>
        </ul>
        <div v-else-if="!loading && !error" class="shop-empty">
          <h2>{{ filter === 'all' ? '还没有订单' : '暂无' + orderLabels[filter] + '订单' }}</h2>
          <button v-if="filter === 'all'" class="shop-primary" type="button" @click="emit('browse')">去集市</button>
          <button v-else class="shop-text" type="button" @click="chooseFilter('all')">查看全部订单</button>
        </div>
      </template>

      <template v-else-if="order">
        <div class="detail-status">
          <h2>{{ orderLabels[order.status] }}</h2>
          <p v-if="order.status === 'PENDING_PAYMENT'">请在 {{ shopDate(order.expiresAt) }} 前完成模拟支付。</p>
          <p v-else-if="order.status === 'PENDING_SHIPMENT'">模拟支付已完成，可以体验发货流程。</p>
          <p v-else-if="order.status === 'SHIPPED'">已模拟发货，可以确认收货。</p>
        </div>
        <article class="receipt">
          <h2>订单清单</h2>
          <ShopLineItems :items="order.items" />
          <ShopTotals :summary="order" />
        </article>
        <div class="pickup"><span>演示取货点</span><strong>{{ order.deliveryLabel }}</strong></div>
        <section class="order-history">
          <h2>订单进度</h2>
          <ol>
            <li v-for="event in timeline" :key="event.label">
              <span>{{ event.label }}</span><time :datetime="event.at">{{ shopDate(event.at) }}</time>
            </li>
          </ol>
          <p>订单号 <span>{{ order.orderNo }}</span></p>
        </section>
      </template>
    </div>

    <footer v-if="screen === 'cart' && shop.cart.value.length" class="shop-footer">
      <div class="footer-total"><span>商品小计</span><strong>{{ shopMoney(cartTotal) }}</strong></div>
      <button class="shop-primary" type="button" :disabled="loading || shop.updating.value || !cartCanCheckout" @click="checkout">去结算</button>
    </footer>
    <footer v-else-if="screen === 'checkout' && quote" class="shop-footer">
      <div class="footer-total"><span>模拟应付</span><strong>{{ shopMoney(quote.totalCents) }}</strong></div>
      <button class="shop-primary" type="button" :disabled="busy || loading" @click="placeOrder">
        {{ busy ? '正在下单…' : '提交模拟订单' }}
      </button>
    </footer>
    <footer v-else-if="screen === 'detail' && orderAction" class="shop-footer">
      <template v-if="confirmingCancel">
        <p class="confirm-note">取消后会退回本单冻结的健康币，并释放库存。</p>
        <button class="shop-text" type="button" :disabled="busy" @click="confirmingCancel = false">保留订单</button>
        <button class="shop-primary danger" type="button" :disabled="busy" @click="advance('cancel')">确认取消</button>
      </template>
      <template v-else>
        <button v-if="order.status === 'PENDING_PAYMENT'" class="shop-text" type="button" :disabled="busy"
          @click="confirmingCancel = true">取消订单</button>
        <button class="shop-primary" type="button" :disabled="busy" @click="advance(orderAction.action)">
          {{ busy ? '正在处理…' : orderAction.label }}
        </button>
      </template>
    </footer>
  </section>
</template>

<style scoped>
.shop-flow {
  --shop-paper: var(--theme-surface, #f4f6f0);
  --shop-receipt: #fffefa;
  --shop-ink: var(--theme-ink, #26382c);
  --shop-green: var(--theme-text, #355d43);
  --shop-line: var(--theme-line, #dce5d8);
  --shop-muted: var(--theme-muted, #59685c);
  position: absolute;
  container: order-screen / inline-size;
  z-index: 4;
  inset: 0;
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: var(--shop-paper);
  color: var(--shop-ink);
}
.shop-bar {
  display: flex;
  flex: none;
  align-items: center;
  gap: 6px;
  padding: max(7px, env(safe-area-inset-top)) 12px 7px;
  border-bottom: 1px solid var(--shop-line);
  background: var(--shop-paper);
}
.shop-bar h1 { flex: 1; margin: 0; font-size: clamp(21px, 6cqi, 26px); font-weight: 850; letter-spacing: -.04em; }
.shop-bar h1:focus { outline: none; }
.shop-back {
  display: grid;
  place-items: center;
  flex: none;
  width: 48px;
  height: 48px;
  border-radius: 999px;
  color: var(--shop-green);
  background: var(--theme-tint, #e4eddf);
}
.shop-back span { width: 11px; height: 11px; margin-left: 5px; border-bottom: 2px solid; border-left: 2px solid; transform: rotate(45deg); }
.shop-content {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  gap: 12px;
  overflow: auto;
  overscroll-behavior: contain;
  padding: 15px clamp(12px, 4cqi, 18px) 20px;
}
.shop-content > * { flex: none; }
.shop-flow button:focus-visible, .shop-flow input:focus-visible { outline: 2px solid var(--shop-green); outline-offset: 2px; }
.shop-flow button:disabled { opacity: .5; cursor: default; }
.shop-text, .shop-primary {
  min-width: 48px;
  min-height: 48px;
  padding: 6px 12px;
  border-radius: 12px;
  font-size: 14px;
  font-weight: 750;
}
.shop-text { color: var(--shop-green); background: transparent; }
.shop-primary { color: white; background: var(--shop-green); }
.shop-primary:active:not(:disabled) { background: var(--theme-edge, #294b34); }
.shop-text:active:not(:disabled), .shop-back:active:not(:disabled) { background: var(--theme-soft, #dce9d6); }
.shop-primary.danger { background: #8b3d34; }
.shop-empty { display: grid; justify-items: center; gap: 9px; padding: 50px 10px; text-align: center; }
.shop-empty h2, .cart-row h2, .receipt h2, .order-history h2, .detail-status h2 { margin: 0; font-weight: 800; }
.shop-empty h2 { font-size: 19px; }
.shop-empty p, .shop-message, .shop-error p { margin: 0; font-size: 13px; color: var(--shop-muted); }
.shop-message.good { color: var(--shop-green); }
.shop-error { padding: 8px 10px 0; border-radius: 10px; background: #f6e9df; }
.shop-error p { color: #763a32; overflow-wrap: anywhere; }
.cart-list, .order-list { display: grid; gap: 10px; margin: 0; padding: 0; list-style: none; }
.cart-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 5px 9px;
  padding: 10px 10px 7px;
  border: 1px solid var(--shop-line);
  border-radius: 16px;
  background: var(--shop-receipt);
}
.cart-product h2 { font-size: 15px; overflow-wrap: anywhere; }
.cart-product p, .cart-product small { margin: 2px 0 0; color: var(--shop-green); font-size: 13px; }
.cart-product small { color: #803c2d; }
.remove { padding-inline: 4px; color: var(--shop-muted); font-size: 12px; }
.stepper { grid-column: 2 / -1; justify-self: end; display: flex; align-items: center; border: 1px solid var(--shop-line); border-radius: 12px; }
.stepper output { min-width: 28px; text-align: center; font-variant-numeric: tabular-nums; }
.stepper button { width: 48px; height: 48px; color: var(--shop-green); background: transparent; font-size: 19px; }
.stepper button:active:not(:disabled) { background: var(--theme-tint, #e4eddf); }
.simulation-note { margin: 0; color: var(--shop-muted); font-size: 13px; }
.coin-option, .pickup { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 10px 12px; }
.coin-option { min-height: 56px; border-radius: 14px; background: var(--theme-tint, #e6eee1); cursor: pointer; }
.coin-option strong, .coin-option small { display: block; }
.coin-option small, .pickup span { color: var(--shop-muted); font-size: 12px; }
.coin-option input { flex: none; width: 23px; height: 23px; margin: 0; accent-color: var(--shop-green); }
.pickup { border-block: 1px solid var(--shop-line); font-size: 14px; }
.pickup strong { text-align: end; overflow-wrap: anywhere; }
.receipt, .order-card {
  position: relative;
  padding: 12px;
  border: 1px solid var(--shop-line);
  border-radius: 13px;
  background: var(--shop-receipt);
  text-align: start;
}
.receipt h2, .order-history h2 { font-size: 16px; }
.shop-filters { display: grid; grid-template-columns: repeat(6, minmax(48px, 1fr)); gap: 4px; }
.shop-filters button { min-width: 48px; min-height: 48px; padding: 4px; border-radius: 11px; background: transparent; color: var(--shop-muted); font-size: 13px; white-space: nowrap; }
.shop-filters button[aria-pressed="true"] { background: var(--theme-soft, #e0ecda); color: var(--shop-green); font-weight: 800; }
.order-card { display: grid; gap: 8px; width: 100%; color: var(--shop-ink); }
.order-card:active { background: var(--theme-tint, #e9efe4); }
.order-meta { display: flex; align-items: center; justify-content: space-between; gap: 5px; padding-bottom: 6px; border-bottom: 1px dashed var(--theme-outline, #bbc7b7); }
.order-meta time, .order-product small { color: var(--shop-muted); font-size: 12px; }
.order-status { padding: 1px 7px; border-radius: 6px; background: var(--theme-tint, #e7eee2); color: var(--shop-green); font-size: 12px; }
.order-status[data-status="PENDING_PAYMENT"] { background: #f3e7d5; color: #784d27; }
.order-status[data-status="CANCELED"] { background: #eceee9; color: var(--theme-muted, #5b665a); }
.order-preview { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 8px; }
.order-product { display: grid; gap: 2px; overflow-wrap: anywhere; }
.order-amount { font-size: 14px; font-variant-numeric: tabular-nums; }
.order-amount span { margin-left: 2px; color: var(--shop-muted); }
.detail-status { padding: 6px 2px 4px; }
.detail-status h2 { color: var(--shop-green); font-size: 28px; }
.detail-status p { margin: 3px 0 0; color: var(--shop-muted); font-size: 13px; }
.order-history { padding: 2px 2px 0; }
.order-history ol { margin: 7px 0; padding: 0; list-style: none; border-left: 1px solid var(--theme-outline, #a9b6a5); }
.order-history li { display: flex; flex-wrap: wrap; justify-content: space-between; position: relative; gap: 2px 8px; padding: 4px 8px 4px 12px; font-size: 13px; }
.order-history li::before { position: absolute; left: -4px; top: 10px; width: 7px; height: 7px; border-radius: 50%; background: var(--shop-green); content: ''; }
.order-history time, .order-history p { color: var(--shop-muted); font-size: 12px; }
.order-history p { margin: 8px 0 0; overflow-wrap: anywhere; }
.order-history p span { margin-inline-start: 6px; font-variant-numeric: tabular-nums; }
.shop-footer {
  flex: none;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
  padding: 9px 14px max(9px, env(safe-area-inset-bottom));
  border-top: 1px solid var(--shop-line);
  background: var(--shop-receipt);
}
.shop-footer .shop-primary { flex: 1 0 auto; }
.footer-total { display: grid; flex: 1 1 108px; color: var(--shop-muted); font-size: 12px; }
.footer-total strong { color: var(--shop-green); font-size: 19px; font-variant-numeric: tabular-nums; }
.confirm-note { flex: 1 0 100%; margin: 0; color: var(--shop-muted); font-size: 12px; }
@container order-screen (max-width: 342px) {
  .shop-filters { grid-template-columns: repeat(3, minmax(48px, 1fr)); }
  .order-preview, .cart-row { --thumb-size: 44px; }
  .shop-footer .shop-primary { padding-inline: 9px; }
}
</style>
