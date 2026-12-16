<script setup>
import coinIcon from '../../../assets/coin.svg'
import PetImage from '../../../components/shared/PetImage.vue'
import mealImage from '../../../assets/images/petfood.png'

const goods = [
  { name: '爪印围巾', category: '装扮', price: 35, pose: 'scarf' },
  { name: '莓果餐', category: '宠物食物', price: 10, image: mealImage },
]
</script>

<template>
  <section aria-labelledby="virtual-goods-title">
    <div class="market-section-heading">
      <h2 id="virtual-goods-title">虚拟物品</h2>
      <button type="button" class="market-section-link">
        我的背包<span class="market-section-arrow" aria-hidden="true">》</span>
      </button>
    </div>
    <ul class="virtual-grid">
      <li v-for="item in goods" :key="item.name" class="virtual-card">
        <div class="virtual-art">
          <PetImage v-if="item.pose" :pose="item.pose" species="GOOSE" alt="围巾试穿" />
          <img v-else :src="item.image" alt="" />
          <span class="category">{{ item.category }}</span>
        </div>
        <h3>{{ item.name }}</h3>
        <div class="virtual-footer">
          <p class="coin-price">
            <img :src="coinIcon" alt="" />
            <span><strong>{{ item.price }}</strong> 币</span>
          </p>
          <button type="button" class="market-outline" :aria-label="'兑换' + item.name">兑换</button>
        </div>
      </li>
    </ul>
  </section>
</template>

<style scoped>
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
  width: min(100%, clamp(123px, 36cqi, 148px));
  height: auto;
  transform: translate(-50%, -50%);
}

.category {
  position: absolute;
  top: 1px;
  left: 0;
  padding: 1px 7px;
  border-radius: 999px;
  color: #314326;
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
