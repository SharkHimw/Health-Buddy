<script setup>
import { shopMoney } from '../../../data/shop.js'

defineProps({ summary: { type: Object, required: true } })
</script>

<template>
  <dl class="shop-totals">
    <div><dt>商品小计</dt><dd>{{ shopMoney(summary.subtotalCents) }}</dd></div>
    <div v-if="summary.coinsUsed">
      <dt>健康币抵扣 <small>{{ summary.coinsUsed }} 枚</small></dt>
      <dd>−{{ shopMoney(summary.discountCents) }}</dd>
    </div>
    <div class="total"><dt>模拟应付</dt><dd>{{ shopMoney(summary.totalCents) }}</dd></div>
  </dl>
</template>

<style scoped>
.shop-totals { margin: 9px 0 0; font-size: 13px; }
.shop-totals > div { display: flex; justify-content: space-between; gap: 8px; padding-block: 4px; }
.shop-totals dt { color: var(--shop-muted); }
.shop-totals small { margin-inline-start: 4px; }
.shop-totals dd { margin: 0; font-variant-numeric: tabular-nums; }
.shop-totals .total { margin-top: 6px; padding-top: 8px; border-top: 1px dashed var(--theme-outline, #a9b6a5); font-size: 16px; font-weight: 800; }
.shop-totals .total dt, .shop-totals .total dd { color: var(--shop-green); }
</style>
