<script setup>
import { onMounted, provide } from 'vue'
import BuddyApp from './layouts/BuddyApp.vue'
import AuthPage from './pages/auth/auth.vue'
import { authKey, createAuth } from './data/auth.js'

defineProps({
  petAnimationState: { type: String, default: 'idle' },
  recognizeMeal: { type: Function, default: null },
})
const emit = defineEmits(['action', 'workout-finished'])
const auth = createAuth()
provide(authKey, auth)
onMounted(auth.restore)
</script>

<template>
  <main v-if="auth.restoring.value" class="session-loading" lang="zh-CN" aria-busy="true">
    <span class="loading-dot" aria-hidden="true"></span>
    <p role="status">正在找回你的健康伙伴…</p>
  </main>
  <BuddyApp v-else-if="auth.user.value?.pet" :key="auth.user.value.id" :user="auth.user.value"
    :pet-animation-state="petAnimationState" :recognize-meal="recognizeMeal"
    @action="action => emit('action', action)" @workout-finished="summary => emit('workout-finished', summary)">
    <template v-for="(_, name) in $slots" #[name]="slotProps"><slot :name="name" v-bind="slotProps || {}" /></template>
  </BuddyApp>
  <AuthPage v-else />
</template>

<style>
:root { color-scheme: light; background: #e7ebe4; }
#app { display: block; width: 100%; border: 0; text-align: left; }
.session-loading { display: grid; place-content: center; justify-items: center; gap: 18px; width: min(100%, 440px); min-height: 100dvh; margin: auto; background: #f7f7f3; color: #4d7436; font: 15px/1.5 'Microsoft YaHei', sans-serif; }
.loading-dot { width: 16px; height: 16px; border: 3px solid #d4dfca; border-top-color: #4d7436; border-radius: 50%; animation: session-spin 1s linear infinite; }
@keyframes session-spin { to { transform: rotate(360deg); } }
@media (prefers-reduced-motion: reduce) { .loading-dot { animation: none; } }
</style>
