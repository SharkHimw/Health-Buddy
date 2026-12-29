<script setup>
import { inject } from 'vue'
import { helpKey } from '../../data/helpKey.js'

defineProps({ label: String, topic: { type: String, required: true } })
const openHelp = inject(helpKey, null)
</script>

<template>
  <button v-if="openHelp" type="button" class="help-trigger" aria-haspopup="dialog" :aria-label="label + '说明'" @click="openHelp(topic)">
    <span aria-hidden="true">?</span>
  </button>
</template>

<style scoped>
.help-trigger {
  position: relative;
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 44px;
  height: 44px;
  margin: -5px 0 -5px -6px;
  padding: 0;
  vertical-align: middle;
  background: transparent;
  color: var(--sheet-action, var(--theme-text, #355f42));
  border-radius: 50%;
  touch-action: manipulation;
}
.help-trigger span {
  display: grid;
  place-items: center;
  width: 18px;
  height: 18px;
  border: 1.5px solid currentColor;
  border-radius: 50%;
  font: 700 13px/1 Arial, sans-serif;
}
.help-trigger:active span {
  background: var(--sheet-action, var(--theme-text, #355f42));
  border-color: var(--sheet-action, var(--theme-text, #355f42));
  color: white;
}
</style>
