<script setup>
import { defineAsyncComponent } from 'vue'
import MyIdentity from './components/MyIdentity.vue'
import MyWallet from './components/MyWallet.vue'
import MyShortcuts from './components/MyShortcuts.vue'
import MyOrders from './components/MyOrders.vue'
import MySettings from './components/MySettings.vue'

const GrowthPreview = import.meta.env.DEV
  ? defineAsyncComponent(() => import('./components/GrowthPreview.vue'))
  : null

defineProps({
  userName: { type: String, required: true },
  avatarUrl: { type: String, default: '' },
  pet: { type: Object, required: true },
  wallet: { type: Object, required: true },
  loggingOut: Boolean,
  previewing: Boolean,
})

const emit = defineEmits(['edit', 'action', 'preview-growth'])

function forwardAction(action, label) {
  emit('action', action, label)
}
</script>

<template>
  <div class="my-page">
    <header class="my-header">
      <h1>我的</h1>
    </header>

    <MyIdentity :user-name="userName" :avatar-url="avatarUrl" :pet="pet" @edit="emit('edit')" @action="forwardAction" />

    <div class="my-content">
      <MyWallet :available="wallet.available" :frozen="wallet.frozen" @action="forwardAction" />
      <MyShortcuts @action="forwardAction" />
      <MyOrders @action="forwardAction" />
      <MySettings :busy="loggingOut" @action="forwardAction" />
      <GrowthPreview v-if="GrowthPreview" :total="pet.total" :active="previewing" @change="emit('preview-growth', $event)" />
      <button v-if="GrowthPreview && pet.species === 'GOOSE'" type="button" class="health-preview"
        @click="emit('action', 'pet-preview')">预览小鹅健康状态</button>
    </div>
  </div>
</template>

<style scoped>
.health-preview { min-height: 48px; border-radius: 14px; font-weight: 700; color: var(--deep-leaf); background: #e8efe3; }
.my-page {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  padding-top: 22px;
}

.my-header { margin: 0 calc(var(--page-inset) + 4px) 6px; }
.my-header h1 {
  margin: 0;
  color: var(--ink);
  font: 900 clamp(29px, 8cqi, 37px)/1.2 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

.my-content {
  display: grid;
  gap: 16px;
  padding: 10px var(--page-inset) 0;
}

.my-content :deep(.my-card) {
  border: 1px solid white;
  border-radius: 20px;
  background: #fcfcfa;
  box-shadow: 0 5px 14px #29352613;
}

.my-content :deep(.chevron) {
  width: 7px;
  height: 7px;
  flex: none;
  border-top: 1.8px solid currentColor;
  border-right: 1.8px solid currentColor;
  transform: rotate(45deg);
}
</style>
