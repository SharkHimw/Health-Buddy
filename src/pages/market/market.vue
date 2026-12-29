<script setup>
import MarketHeader from './components/MarketHeader.vue'
import CampusCampaign from './components/CampusCampaign.vue'
import VirtualGoods from './components/VirtualGoods.vue'
import PhysicalGoods from './components/PhysicalGoods.vue'

defineProps({
  coins: { type: Number, required: true },
  shop: { type: Object, required: true },
})
const emit = defineEmits(['inventory', 'campus', 'orders', 'cart'])
</script>

<template>
  <div class="market-page">
    <MarketHeader :coins="coins" @campus="emit('campus')" @orders="emit('orders')" />
    <div class="market-content">
      <CampusCampaign @open="emit('campus', 'house')" />
      <VirtualGoods :coins="coins" @inventory="emit('inventory', $event)" />
      <PhysicalGoods :shop="shop" @cart="emit('cart')" />
    </div>
  </div>
</template>

<style scoped>
.market-page {
  --market-card: #fcfcfa;
  --market-tint: var(--theme-tint, #e8efdf);
  --market-mark: var(--theme-soft, #dae7c9);
  --market-green: var(--theme-text, #416629);
  --market-shadow: 0 4px 10px #29352616;
  display: flex;
  flex: 1;
  flex-direction: column;
}

.market-content {
  display: grid;
  gap: 12px;
  padding: 0 var(--page-inset) 4px;
}

.market-page :deep(.market-section-heading) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 6px;
  border-radius: 12px 12px 9px 6px;
  background: linear-gradient(90deg, var(--theme-tint, #e9efdd), var(--theme-wash, #eff3e9) 60%, var(--theme-surface, #f4f6f0));
  box-shadow: inset 0 1px 0 #fff, 0 -2px 6px #ffffffdb;
}

.market-page :deep(.market-section-heading h2) {
  margin: 0;
  padding: 3px 13px 3px 9px;
  border-radius: 12px 9px 14px 6px;
  color: var(--ink);
  background: linear-gradient(100deg, var(--market-mark), var(--theme-tint, #e9efdd) 84%, var(--theme-wash, #eef2e7));
  font: inherit;
  font-size: 19px;
  font-weight: 900;
}

.market-page :deep(.market-section-link) {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  min-height: 36px;
  padding: 2px 6px;
  color: var(--muted);
  background: transparent;
  font-size: 13px;
  font-weight: 750;
}

.market-page :deep(.market-section-arrow) {
  color: var(--market-green);
  font-size: 14px;
  line-height: 1;
}

.market-page :deep(.market-outline) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-height: 34px;
  padding: 3px 10px;
  border: 1px solid currentColor;
  border-radius: 999px;
  color: var(--ink);
  background: #fcfcfa;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}
</style>
