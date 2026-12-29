<script setup>
import { ref } from 'vue'
import { shopMoney } from '../../../data/shop.js'
import ProductThumb from './ProductThumb.vue'

const props = defineProps({ shop: { type: Object, required: true } })
const emit = defineEmits(['cart'])
const feedback = ref('')
const failed = ref(false)

function cartQuantity(productId) {
  return props.shop.cart.value.find(line => line.product.id === productId)?.quantity ?? 0
}

async function add(product) {
  if (props.shop.updating.value) return
  feedback.value = ''
  failed.value = false
  try {
    await props.shop.setQuantity(product.id, cartQuantity(product.id) + 1)
    feedback.value = product.name + '已加入购物车'
  } catch (failure) {
    failed.value = true
    feedback.value = failure.message
    if (failure.status === 409) void props.shop.refresh()
  }
}
</script>

<template>
  <section aria-labelledby="physical-goods-title">
    <div class="market-section-heading">
      <h2 id="physical-goods-title" tabindex="-1">实物商品</h2>
      <button type="button" class="cart-link" @click="emit('cart')">
        购物车<span v-if="shop.cartCount.value" class="cart-count">{{ shop.cartCount.value }}</span>
        <span aria-hidden="true">›</span>
      </button>
    </div>
    <p class="shop-mode">模拟</p>
    <p v-if="shop.loading.value && !shop.products.value.length" class="catalog-feedback" role="status">正在加载商品…</p>
    <p v-else-if="shop.error.value" class="catalog-feedback" role="alert">
      {{ shop.error.value }} <button type="button" class="retry" @click="shop.refresh()">重试</button>
    </p>
    <p v-else-if="!shop.products.value.length" class="catalog-feedback">暂时没有在售商品。</p>
    <ul v-if="shop.products.value.length" class="physical-list">
      <li v-for="product in shop.products.value" :key="product.id" class="physical-card">
        <ProductThumb :name="product.name" />
        <div class="physical-copy">
          <h3>{{ product.name }}</h3>
          <p v-if="product.description">{{ product.description }}</p>
          <strong>{{ shopMoney(product.priceCents) }}</strong>
        </div>
        <button class="add-product" type="button"
          :disabled="shop.updating.value || cartQuantity(product.id) >= Math.min(product.stock, 99)" @click="add(product)">
          {{ product.stock ? '加入购物车' : '已售罄' }}
        </button>
      </li>
    </ul>
    <p v-if="feedback" class="catalog-feedback" :role="failed ? 'alert' : 'status'">{{ feedback }}</p>
  </section>
</template>

<style scoped>
.shop-mode { margin: 0 2px 7px; color: var(--muted); font-size: 12px; }
.cart-link, .retry {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 48px;
  padding: 0 10px;
  background: transparent;
  color: var(--theme-text, #355d43);
  font-size: 13px;
  font-weight: 750;
  white-space: nowrap;
}
.cart-count { padding: 1px 6px; border-radius: 12px; background: var(--theme-soft, #dce9d4); }
.physical-list { display: grid; gap: 8px; margin: 0; padding: 0; list-style: none; }
.physical-card {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 9px;
  padding: 10px;
  border: 1px solid var(--theme-line, #e1e8dd);
  border-radius: 14px;
  background: var(--market-card);
}
.physical-copy h3 { margin: 0; font-size: 15px; font-weight: 800; }
.physical-copy p, .catalog-feedback { margin: 3px 0; color: var(--muted); font-size: 12px; overflow-wrap: anywhere; }
.physical-copy strong { color: var(--theme-text, #355d43); font-size: 16px; font-variant-numeric: tabular-nums; }
.add-product {
  min-height: 48px;
  padding: 0 9px;
  border-radius: 10px;
  color: var(--theme-text, #355d43);
  background: var(--theme-tint, #e5eedf);
  font-size: 12px;
  font-weight: 750;
  white-space: nowrap;
}
.add-product:disabled { opacity: .56; cursor: default; }
.add-product:active:not(:disabled) { background: var(--theme-soft, #d5e5cb); }
</style>
