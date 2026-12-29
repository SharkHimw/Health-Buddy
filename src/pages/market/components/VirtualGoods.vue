<script setup>
import { computed, ref } from 'vue'
import coinIcon from '../../../assets/coin.svg'
import HealthSheet from '../../../components/shared/HealthSheet.vue'
import { useInventory, categories, slots } from '../../../data/inventory.js'

const emit = defineEmits(['inventory'])
defineProps({ coins: Number })
const { items, perform, fresh, error, busy, refresh } = useInventory()
const expanded = ref(false)
const goods = computed(() => expanded.value ? items.value : items.value.filter(item => ['scarf','meal'].includes(item.code)))
const sheet = ref(null)
const selected = ref(null)
const done = ref(false)
const failure = ref('')
function show(item) {
  selected.value = item
  done.value = false
  failure.value = ''
  sheet.value.show()
}
function openBag() {
  sheet.value.close()
  emit('inventory', selected.value.code)
}
async function exchange() {
  if (done.value || busy.value) return
  failure.value = ''
  try {
    await perform('redeem',selected.value)
    done.value = true
  } catch (e) {
    failure.value = e.message
    void refresh()
  }
}
</script>
<template>
  <section aria-labelledby="virtual-goods-title">
    <div class="market-section-heading">
      <h2 id="virtual-goods-title" tabindex="-1">虚拟物品</h2>
      <button type="button" class="market-section-link" @click="emit('inventory')">
        我的背包<i v-if="fresh" aria-label="有新物品"></i><span class="market-section-arrow" aria-hidden="true">》</span>
      </button>
    </div>
    <p v-if="error" role="alert">{{ error }} <button class="market-outline" @click="refresh">重试</button></p>
    <ul class="virtual-grid">
      <li v-for="item in goods" :key="item.code" class="virtual-card">
        <div class="virtual-art">
          <img :src="item.image" alt="" />
          <span class="category">{{ categories[item.category] }}</span>
        </div>
        <h3>{{ item.name }}</h3>
        <div class="virtual-footer">
          <p class="coin-price"><img :src="coinIcon" alt="健康币" /><strong>{{ item.price }}</strong></p>
          <button v-if="item.slot && item.stored" type="button" class="market-outline" @click="emit('inventory', item.code)">已拥有</button>
          <button v-else type="button" class="market-outline" :aria-label="'兑换' + item.name" @click="show(item)">兑换</button>
        </div>
      </li>
    </ul>
    <button type="button" class="expand" v-if="items.length > 2" :aria-expanded="expanded" @click="expanded = !expanded">
      {{ expanded ? '收起虚拟物品' : '查看全部虚拟物品' }} <span aria-hidden="true">{{ expanded ? '⌃' : '⌄' }}</span>
    </button>
    <HealthSheet ref="sheet" dismissible :busy="busy" :title="done ? '已放入背包' : '确认兑换'">
      <div v-if="selected" class="product">
        <img :src="selected.image" alt="" />
        <div><b>{{ selected.name }}</b>
          <p>{{ selected.slot ? slots[selected.slot] + ' · 可重复使用' : '1 份 · 饱食度 +' + selected.gain + '% · 不过期' }}</p>
          <p v-if="!done">{{ selected.price }} 健康币 · 当前余额 {{ coins }}</p>
          <p v-else>剩余 {{ coins }} 健康币</p>
        </div>
      </div>
      <p v-if="failure" role="alert">{{ failure }}</p>
      <template #footer>
        <button v-if="done" type="button" class="sheet-button primary" @click="openBag">打开背包</button>
        <button v-else type="button" class="sheet-button primary" :disabled="busy || coins < selected?.price" @click="exchange">
          {{ busy ? '兑换中…' : coins < selected?.price ? '健康币不足' : '确认兑换' }}
        </button>
      </template>
    </HealthSheet>
  </section>
</template>

<style scoped>
.market-section-link i { background:#bc492f; width:7px; height:7px; border-radius:50% }
.expand { display:block; margin:0 auto; min-height:48px; padding:0 16px; background:transparent; color:var(--market-green); font-weight:750 }
.virtual-footer .market-outline { min-height:44px; min-width:60px }
.product { display:flex; gap:16px; align-items:center }
.product img { width:28%; max-height:105px; object-fit:contain }
.product b { font-size:19px }
.product p { font-size:14px; color:var(--muted); margin-top:4px }
.sheet-button.primary { flex:1; min-height:48px }
[role=alert] { margin:9px; color:#993627 }

.virtual-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.virtual-card {
  padding: 7px 9px 9px;
  border: 1px solid white;
  border-radius: 14px;
  background: var(--market-card);
  box-shadow: var(--market-shadow);
}

.virtual-art {
  position: relative;
  height: clamp(86px, 24cqi, 106px);
  overflow: hidden;
}
.virtual-art img {
  position: absolute;
  top: 48%;
  left: 50%;
  width: 74%; height: 88%; object-fit: contain;
  transform: translate(-50%, -50%);
}

.category {
  position: absolute;
  top: 1px;
  left: 0;
  padding: 1px 7px;
  border-radius: 999px;
  color: var(--theme-text, #314326);
  background: var(--market-mark);
  font-size: 11px;
  font-weight: 800;
}

.virtual-card h3 { margin: 1px 0 2px; font-size: 16px; font-weight: 850; line-height: 1.3; }
.virtual-footer { display: flex; align-items: center; justify-content: space-between; gap: 4px; }
.coin-price {
  display: flex;
  align-items: center;
  gap: 4px;
  color: var(--market-green);
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}
.coin-price strong { font-size: 18px; }
.coin-price img { width: 16px; height: auto; }
</style>
