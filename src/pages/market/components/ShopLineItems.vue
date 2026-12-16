<script setup>
import { shopMoney } from '../../../data/shop.js'
import ProductThumb from './ProductThumb.vue'

defineProps({ items: { type: Array, required: true } })
</script>

<template>
  <ul class="shop-line-items" aria-label="商品明细">
    <li v-for="item in items" :key="item.productId">
      <ProductThumb :name="item.productName" />
      <div>
        <strong>{{ item.productName }}</strong>
        <small>{{ shopMoney(item.unitPriceCents) }} × {{ item.quantity }}</small>
      </div>
      <span>{{ shopMoney(item.unitPriceCents * item.quantity) }}</span>
    </li>
  </ul>
</template>

<style scoped>
.shop-line-items { margin: 0; padding: 0; list-style: none; }
.shop-line-items li { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 10px; padding: 9px 0; }
.shop-line-items li + li { border-top: 1px solid var(--shop-line); }
.shop-line-items strong, .shop-line-items small { display: block; overflow-wrap: anywhere; }
.shop-line-items strong { font-size: 14px; }
.shop-line-items small { margin-top: 2px; color: var(--shop-muted); font-size: 12px; }
.shop-line-items li > span:last-child { font-weight: 750; font-variant-numeric: tabular-nums; }
</style>
