<script setup>
import { nextTick, ref } from 'vue'
import HelpTip from './HelpTip.vue'

const props = defineProps({
  dismissible: Boolean,
  title: { type: String, required: true },
  help: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  canGoBack: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  resizable: { type: Boolean, default: false },
})

const emit = defineEmits(['back', 'closed'])
const dialog = ref(null)
const heading = ref(null)
const expanded = ref(false)
const dragHeight = ref(null)
let dragStart = null
let dragged = false

function show() {
  expanded.value = false
  if (!dialog.value.open) dialog.value.showModal()
  focusTitle()
}

function close() {
  dialog.value.close()
}

function focusTitle() {
  nextTick(() => {
    dialog.value?.querySelector('.health-sheet-body')?.scrollTo(0, 0)
    heading.value?.focus({ preventScroll: true })
  })
}

function startDrag(event) {
  if (!event.isPrimary || event.button !== 0) return
  dragged = false
  dragStart = { y: event.clientY, height: dialog.value.getBoundingClientRect().height }
  event.currentTarget.setPointerCapture(event.pointerId)
}

function moveDrag(event) {
  if (!event.isPrimary || !dragStart) return
  const delta = dragStart.y - event.clientY
  if (Math.abs(delta) > 5) dragged = true
  if (dragged) dragHeight.value = dragStart.height + delta
}

function endDrag(event) {
  if (!event.isPrimary || !dragStart) return
  const delta = dragStart.y - event.clientY
  if (props.dismissible && !props.busy && !expanded.value && delta < -56 && event.type === 'pointerup') close()
  else if (event.type === 'pointerup' && Math.abs(delta) >= 34) expanded.value = delta > 0
  dragStart = null
  dragHeight.value = null
}

function toggleHeight(event) {
  if (event.detail === 0 || !dragged) expanded.value = !expanded.value
}

defineExpose({ show, close, focusTitle })
</script>

<template>
  <dialog
    ref="dialog"
    class="health-sheet"
    :class="{ 'health-sheet--resizable': resizable, 'is-expanded': expanded, 'is-dragging': dragHeight !== null }"
    :style="dragHeight === null ? null : { '--sheet-drag-height': `${dragHeight}px` }"
    :aria-label="title"
    :aria-busy="busy"
    @click.self="dismissible && !busy && close()"
    @cancel="busy && $event.preventDefault()"
    @close="emit('closed')"
  >
    <div class="health-sheet-frame">
      <button
        v-if="resizable"
        type="button"
        class="health-sheet-grip"
        :aria-label="expanded ? '收起面板' : '展开面板'"
        :aria-expanded="expanded"
        @click="toggleHeight"
        @pointerdown="startDrag"
        @pointermove="moveDrag"
        @pointerup="endDrag"
        @pointercancel="endDrag"
        @lostpointercapture="endDrag"
      ><span aria-hidden="true"></span></button>
      <header class="health-sheet-heading">
        <button v-if="canGoBack" type="button" class="health-icon-button" aria-label="返回" :disabled="busy" @click="emit('back')">
          <span aria-hidden="true">‹</span>
        </button>
        <div class="health-heading-copy">
          <div class="health-title">
            <h2 ref="heading" tabindex="-1">{{ title }}</h2>
            <HelpTip v-if="help" :label="title" :topic="help" />
          </div>
          <p v-if="subtitle">{{ subtitle }}</p>
        </div>
        <button class="health-icon-button" type="button" aria-label="关闭弹窗" :disabled="busy" @click="close">
          <span class="close-mark" aria-hidden="true"></span>
        </button>
      </header>
      <div class="health-sheet-body">
        <slot />
      </div>
      <footer v-if="$slots.footer" class="health-sheet-footer">
        <slot name="footer" />
      </footer>
    </div>
  </dialog>
</template>

<style src="./health-sheet.css"></style>
