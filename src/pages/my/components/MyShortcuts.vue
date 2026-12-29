<script setup>
import { useInventory } from '../../../data/inventory.js'
import clothIcon from '../../../assets/cloth.svg'
import recordIcon from '../../../assets/record.svg'

const emit = defineEmits(['action'])

const { fresh } = useInventory()
const shortcuts = [
  { action: 'inventory', label: '我的背包', icon: clothIcon },
  { action: 'growth-diary', label: '成长记录', icon: recordIcon },
]
</script>

<template>
  <section class="shortcuts" aria-label="宠物养成入口">
    <button
      v-for="item in shortcuts"
      :key="item.action"
      :class="['shortcut-card', item.action]"
      type="button"
      @click="emit('action', item.action, item.label)"
    >
      <span class="shortcut-icon"><img :src="item.icon" alt="" /></span>
      <span class="shortcut-label">{{ item.label }}<i v-if="fresh && item.action === 'inventory'" aria-label="有新物品"></i></span>
      <span class="shortcut-arrow" aria-hidden="true"></span>
    </button>
  </section>
</template>

<style scoped>
.shortcut-label i { display:inline-block; margin:0 0 8px 4px; width:7px; height:7px; border-radius:50%; background:#bc492f }
.shortcuts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.shortcut-card {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  min-height: 64px;
  padding: 12px;
  text-align: left;
  font-size: clamp(13px, 3.6cqi, 15px);
  font-weight: 800;
  white-space: nowrap;
}

.inventory {
  border: 1px solid var(--theme-accent, #6f9455);
  border-radius: 18px 18px 9px 18px;
  color: #fffdf9;
  background: linear-gradient(125deg, var(--theme-start, #658c48), var(--deep-leaf));
  box-shadow: inset 0 1px 0 #ffffff30, 0 3px 0 var(--theme-edge, #3e602c), 0 5px 9px #344b2718;
}

.growth-diary {
  border: 1px solid #fff;
  border-radius: 18px 18px 18px 9px;
  color: var(--theme-text, #344e2b);
  background: linear-gradient(125deg, var(--theme-wash, #f0f5e9), var(--theme-tint, #e1ebd7));
  box-shadow: inset 0 1px 0 #fff, 0 3px 0 var(--theme-outline, #c7d5b9), 0 5px 9px #344b2710;
}

.shortcut-icon { display: grid; flex: none; place-items: center; width: 27px; height: 30px; }
.shortcut-icon img { display: block; width: 26px; height: 26px; object-fit: contain; }
.inventory .shortcut-icon { transform: rotate(-9deg); }
.inventory .shortcut-icon img { filter: brightness(0) invert(1); }
.growth-diary .shortcut-icon { transform: rotate(6deg); }
.shortcut-label { flex: 1; text-align: center; }
.shortcut-arrow { flex: none; width: 6px; height: 6px; border-top: 1.5px solid currentColor; border-right: 1.5px solid currentColor; transform: rotate(45deg); opacity: .65; }
.shortcut-card:active { transform: translateY(2px); }
@container buddy (max-width: 350px) {
  .shortcut-card { gap: 7px; padding-inline: 10px; }
}
</style>
