<script setup>
import background from '../../../assets/images/backgroundformarket.png'
import coinIcon from '../../../assets/coin.svg'
import orderIcon from '../../../assets/record.svg'
import partyIcon from '../../../assets/party.svg'

defineProps({
  coins: { type: Number, required: true },
})
const emit = defineEmits(['campus', 'orders'])
</script>

<template>
  <header class="masthead page-title-bar" :style="{ '--market-stalls': `url(${background})` }">
    <h1>集市</h1>
    <button type="button" class="market-outline" @click="emit('orders')">
      <img :src="orderIcon" alt="" />
      我的订单
    </button>
  </header>
  <div class="market-header">
    <div class="ticket-shadow">
      <div class="coin-ticket">
        <div class="balance">
          <img :src="coinIcon" alt="" />
          <span>健康币</span>
          <strong>{{ coins }}</strong>
        </div>
        <button type="button" class="campus-link" @click="emit('campus')">
          <img :src="partyIcon" alt="" />
          伙伴圈
          <span class="chevron" aria-hidden="true"></span>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.market-header {
  --market-seam: polygon(
    0 0, 100% 0, 100% calc(100% - 7px), 98% calc(100% - 6px),
    94% calc(100% - 8px), 89% calc(100% - 8px), 82% calc(100% - 6px),
    76% calc(100% - 5px), 69% calc(100% - 7px), 63% calc(100% - 9px),
    55% calc(100% - 7px), 48% calc(100% - 6px), 40% calc(100% - 4px),
    33% calc(100% - 6px), 27% calc(100% - 5px), 20% calc(100% - 7px),
    12% calc(100% - 6px), 6% calc(100% - 4px), 0 calc(100% - 5px)
  );
  position: relative;
  isolation: isolate;
  padding-bottom: 17px;
}

.market-header::before,
.market-header::after {
  position: absolute;
  z-index: -1;
  inset: 0;
  clip-path: var(--market-seam);
  pointer-events: none;
  content: '';
}

.market-header::before {
  background: #fff;
  transform: translateY(3px);
}

.market-header::after {
  background: var(--sage);
}

.masthead {
  --bar-edge: var(--sage);
  background: var(--market-stalls) center top / 100% auto no-repeat, var(--sage);
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  /* The stalls end 266px down in the 914px-wide background. */
  aspect-ratio: 914 / 266;
  padding: 13px calc(var(--page-inset) + 6px) 0;
}

.masthead h1 {
  margin: 0;
  color: var(--ink);
  font: 900 clamp(29px, 8cqi, 37px)/1.2 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

.masthead button { min-height: 48px; background: #fcfcfaed; }
.masthead img { width: 16px; height: 16px; object-fit: contain; }

.ticket-shadow {
  margin-inline: var(--page-inset);
  filter: drop-shadow(0 3px 5px #29352620);
}
.coin-ticket {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  align-items: center;
  padding: 6px clamp(9px, 3.3cqi, 15px);
  border: 1px solid #fff;
  border-radius: 13px;
  background: var(--market-tint);
  mask:
    radial-gradient(circle at left center, transparent 6px, #000 6.5px),
    radial-gradient(circle at right center, transparent 6px, #000 6.5px);
  mask-composite: intersect;
}

.balance, .campus-link {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: clamp(4px, 1.6cqi, 8px);
  font-size: clamp(12px, 3.6cqi, 16px);
  font-weight: 800;
  white-space: nowrap;
}

.balance img { width: clamp(21px, 7cqi, 30px); height: auto; }
.balance strong { color: var(--market-green); font-size: clamp(23px, 7cqi, 32px); line-height: 1; }
.campus-link {
  min-height: 48px;
  padding: 0 3px 0 6px;
  border-left: 1px solid var(--theme-outline, #c4d1b7);
  background: transparent;
}
.campus-link img {
  display: block;
  flex: none;
  width: clamp(20px, 6cqi, 26px);
  height: auto;
}
.chevron {
  flex: none;
  width: 6px;
  height: 6px;
  border-right: 1.5px solid currentColor;
  border-top: 1.5px solid currentColor;
  transform: rotate(45deg);
}
</style>
