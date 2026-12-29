<script setup>
import doneIcon from '../../../assets/done.svg'
import transportIcon from '../../../assets/transport.svg'
import waitPayIcon from '../../../assets/waitpay.svg'
import waitShipmentIcon from '../../../assets/waitshipment.svg'

const emit = defineEmits(['action'])

const statuses = [
  { action: 'orders-pending-payment', label: '待支付', icon: waitPayIcon },
  { action: 'orders-pending-shipment', label: '待发货', icon: waitShipmentIcon },
  { action: 'orders-pending-receipt', label: '待收货', icon: transportIcon },
  { action: 'orders-completed', label: '已完成', icon: doneIcon },
]
</script>

<template>
  <section class="my-card orders" aria-labelledby="orders-title">
    <div class="order-heading">
      <div class="order-title">
        <h2 id="orders-title">我的订单</h2>
        <span>教学模拟</span>
      </div>
      <button type="button" class="all-orders" @click="emit('action', 'orders', '全部订单')">
        全部订单 <span class="chevron" aria-hidden="true"></span>
      </button>
    </div>
    <ul class="statuses">
      <li v-for="status in statuses" :key="status.action">
        <button type="button" @click="emit('action', status.action, status.label + '订单')">
          <img :src="status.icon" alt="" />
          {{ status.label }}
        </button>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.orders { padding: 8px 12px 12px; }
.order-heading,
.order-title { display: flex; align-items: baseline; gap: 7px; }
.order-heading { justify-content: space-between; }
.order-title { flex-wrap: wrap; row-gap: 0; }
.order-title h2 { margin: 0; color: var(--ink); font: inherit; font-size: 19px; font-weight: 850; }
.order-title span { color: var(--muted); font-size: 12px; white-space: nowrap; }
.all-orders {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 48px;
  padding: 2px 3px;
  color: var(--deep-leaf);
  background: transparent;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}

.statuses {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin: 6px 0 0;
  padding: 0;
  list-style: none;
}

.statuses li + li { border-left: 1px solid var(--theme-line, #dce3d6); }
.statuses button {
  display: grid;
  place-items: center;
  align-content: center;
  gap: 4px;
  width: 100%;
  min-height: 48px;
  padding: 1px;
  background: transparent;
  font-size: 12px;
  white-space: nowrap;
}
.statuses img { display: block; width: 23px; height: 23px; object-fit: contain; }
</style>
