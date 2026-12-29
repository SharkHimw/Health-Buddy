<script setup>
import { computed, ref, watch } from 'vue'
import { apiUrl } from '../../api/endpoint.js'
const props = defineProps({ src: { type: String, default: '' }, name: { type: String, default: '' } })
const broken = ref(false)
watch(() => props.src, () => { broken.value = false })
const initial = computed(() => [...props.name.trim()][0] || '你')
</script>

<template>
  <span class="user-avatar" role="img" :aria-label="name + '的头像'">
    <img v-if="src && !broken" :src="apiUrl(src)" alt="" @error="broken = true" />
    <span v-else aria-hidden="true">{{ initial }}</span>
  </span>
</template>

<style scoped>
.user-avatar { display: inline-grid; place-items: center; overflow: hidden; flex: none; width: 48px; aspect-ratio: 1; border-radius: 50%; color: var(--theme-text, #526747); background: var(--theme-tint, #e1e9d9); font-size: 22px; font-weight: 700; }
.user-avatar img { display: block; width: 100%; height: 100%; object-fit: cover; }
</style>
