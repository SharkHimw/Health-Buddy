<script setup>
import shopIcon from '../../../assets/shop.svg'

defineProps({ name: { type: String, required: true } })
</script>

<template>
  <span class="product-thumb" aria-hidden="true">
    <span v-if="name.includes('水壶') || name.includes('水杯')" class="bottle">
      <span class="bottle-cap"></span>
      <span class="bottle-band"></span>
    </span>
    <img v-else :src="shopIcon" alt="" />
  </span>
</template>

<style scoped>
.product-thumb {
  display: grid;
  place-items: center;
  width: var(--thumb-size, 54px);
  aspect-ratio: 1;
  flex: none;
  border-radius: 13px;
  background: var(--theme-tint, #e9efe0);
}
.product-thumb img { width: 46%; height: auto; opacity: .7; }
.bottle {
  position: relative;
  width: 31%;
  height: 53%;
  margin-top: 9%;
  border-radius: 34% 34% 20% 20%;
  background: linear-gradient(95deg, #527253, #799879 55%, #5c7c5d);
  box-shadow: 2px 2px 3px #374c3d25;
}
.bottle-cap {
  position: absolute;
  top: -18%;
  left: 20%;
  width: 60%;
  height: 24%;
  border-radius: 3px 3px 1px 1px;
  background: #324f3c;
}
.bottle-band { position: absolute; top: 40%; width: 100%; height: 32%; background: #f0efe0; }
</style>
