<script setup>
import { onMounted, onBeforeUnmount, ref } from 'vue'
import finishIcon from '../../../assets/finish.svg'

const emit = defineEmits(['finish'])
const holdMs = 1500
const holding = ref(false)
const hint = ref(false)
let source
let timer
let reminder

function cancel() {
  clearTimeout(timer)
  holding.value = false
  source = null
}

function begin(input) {
  if (holding.value || document.hidden) return
  hint.value = false
  holding.value = true
  source = input
  timer = setTimeout(() => {
    cancel()
    if (!document.hidden) emit('finish')
  }, holdMs)
}

function release(input) {
  if (input !== source) return
  cancel()
  hint.value = true
  clearTimeout(reminder)
  reminder = setTimeout(() => { hint.value = false }, 1400)
}

function press(event) {
  if (!event.isPrimary || event.button !== 0 || holding.value) return
  event.currentTarget.setPointerCapture(event.pointerId)
  begin(event.pointerId)
}

function move(event) {
  if (event.pointerId !== source) return
  const box = event.currentTarget.getBoundingClientRect()
  if (event.clientX < box.left || event.clientX > box.right ||
      event.clientY < box.top || event.clientY > box.bottom) cancel()
}

function keyDown(event) {
  if (event.key === 'Escape') cancel()
  if (event.key !== ' ' && event.key !== 'Enter') return
  event.preventDefault()
  if (!event.repeat) begin(event.key)
}

onMounted(() => {
  document.addEventListener('visibilitychange', cancel)
  window.addEventListener('blur', cancel)
})
onBeforeUnmount(() => {
  cancel()
  clearTimeout(reminder)
  document.removeEventListener('visibilitychange', cancel)
  window.removeEventListener('blur', cancel)
})
defineExpose({ cancel })
</script>

<template>
  <button type="button" class="finish-button" aria-label="长按结束" aria-description="按住 1.5 秒结束运动，松开取消"
    :style="{ '--hold-ms': holdMs + 'ms' }" :class="{ holding }"
    @pointerdown="press" @pointermove="move" @pointerup="release($event.pointerId)"
    @pointercancel="cancel" @lostpointercapture="cancel" @contextmenu.prevent @click.prevent
    @keydown="keyDown" @keyup="release($event.key)" @blur="cancel">
    <img :src="finishIcon" alt="" draggable="false" />
    <span>{{ holding ? '松开取消' : hint ? '按住 1.5 秒' : '长按结束' }}</span>
  </button>
</template>

<style scoped>
.finish-button {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  background: var(--theme-soft, #dcebd2);
  color: var(--theme-text, #24462a);
  touch-action: none;
  user-select: none;
  -webkit-touch-callout: none;
  white-space: nowrap;
}
.finish-button img { width: 19px; height: 19px; pointer-events: none; }
.finish-button span { font-size: clamp(14px, 4cqi, 18px); }
.finish-button.holding { opacity: 1; }
.holding::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: -1;
  background: var(--theme-outline, #9dcd93);
  transform-origin: left;
  animation: fill-progress var(--hold-ms) linear both;
}
@keyframes fill-progress { from { transform: scaleX(0); } to { transform: scaleX(1); } }
@media (prefers-reduced-motion: reduce) {
  .holding::before { animation: none; }
}
</style>
