<script setup>
defineProps({ step: { type: Number, required: true } })
</script>

<template>
  <ol class="guide-progress" :aria-label="`第 ${step + 1} 步，共 4 步`">
    <li v-for="index in 4" :key="index" :class="{ current: index === step + 1, passed: index <= step }" :aria-current="index === step + 1 ? 'step' : undefined"><span class="sr-only">{{ ['一起运动', '日常照顾', '创建账号', '领养伙伴'][index - 1] }}</span></li>
  </ol>
</template>

<style scoped>
.guide-progress { display: flex; justify-content: center; gap: 7px; padding: 0; margin: 0 0 24px; list-style: none; }
.guide-progress li { width: 20px; height: 4px; border-radius: 5px; background: #ced8c8; transition: width .2s ease, background .2s ease; }
.guide-progress .current { width: 38px; background: #4d7436; }
.guide-progress .passed { background: #94ad7e; }
.sr-only { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
@media (prefers-reduced-motion: reduce) { .guide-progress li { transition: none; } }
</style>
