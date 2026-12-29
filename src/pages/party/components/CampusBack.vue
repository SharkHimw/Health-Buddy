<script setup>
defineProps({
  label: { type: String, required: true },
  showLabel: { type: Boolean, default: false },
})

const emit = defineEmits(['back'])
</script>

<template>
  <button type="button" class="campus-back" :aria-label="`返回${label}`" @click="emit('back')">
    <span class="back-icon" aria-hidden="true"></span>
    <span v-if="showLabel">{{ label }}</span>
  </button>
</template>

<style scoped>
.campus-back {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-height: 48px;
  min-width: 48px;
  padding: 0;
  border-radius: 99px;
  background: transparent;
  color: var(--deep-leaf);
  font-weight: 700;
}

.back-icon {
  display: grid;
  width: 44px;
  aspect-ratio: 1;
  place-items: center;
  border-radius: 50%;
  background: var(--theme-tint, #e6eddc);
  color: var(--ink);
}

.back-icon::before {
  width: 10px;
  height: 10px;
  border-block-end: 2px solid currentColor;
  border-inline-start: 2px solid currentColor;
  transform: translateX(2px) rotate(45deg);
  content: '';
}
</style>
