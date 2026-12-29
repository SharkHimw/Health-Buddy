<script setup>
import coinIcon from '../../../assets/coin.svg'

defineProps({
  available: { type: Number, required: true },
  frozen: { type: Number, required: true },
})

const emit = defineEmits(['action'])
</script>

<template>
  <section class="wallet" aria-labelledby="wallet-title">
    <div class="wallet-ticket">
      <img class="coin" :src="coinIcon" alt="" />
      <div class="wallet-copy">
        <h2 id="wallet-title">健康币</h2>
        <p class="balances">
          <span>可用 <strong>{{ available }}</strong></span>
          <span>冻结 {{ frozen }}</span>
        </p>
      </div>
      <button type="button" class="details" @click="emit('action', 'coin-history', '收支明细')">
        收支明细 <span class="chevron" aria-hidden="true"></span>
      </button>
    </div>
  </section>
</template>

<style scoped>
.wallet { filter: drop-shadow(0 4px 5px #29352629); }

.wallet-ticket {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: clamp(8px, 2.5cqi, 13px);
  padding: 10px clamp(14px, 5cqi, 21px);
  border: 1px solid #fff;
  border-radius: 14px;
  background: var(--theme-tint, #e8efdf);
  mask:
    radial-gradient(circle at left center, transparent 8px, #000 8.5px),
    radial-gradient(circle at right center, transparent 8px, #000 8.5px);
  mask-composite: intersect;
}

.coin { width: clamp(25px, 8cqi, 33px); height: auto; }
.wallet h2 { margin: 0; color: var(--ink); font: inherit; font-size: 19px; font-weight: 850; }
.balances {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 1px 10px;
  color: var(--muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.balances span { white-space: nowrap; }
.balances strong { color: var(--deep-leaf); font-size: 22px; line-height: 1.2; }
.details {
  display: flex;
  align-items: center;
  gap: 7px;
  min-height: 44px;
  padding: 3px 3px 3px clamp(8px, 3cqi, 15px);
  border-left: 1px dashed var(--theme-outline, #aebbab);
  background: transparent;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}
</style>
