<script setup>
import { defineAsyncComponent, nextTick, provide, ref, shallowRef } from 'vue'
import HelpTip from './HelpTip.vue'
import { timePickerKey } from './pickers/timePickerKey.js'

const TimePicker = defineAsyncComponent(() => import('./pickers/TimePicker.vue'))

const props = defineProps({
  dismissible: Boolean,
  fullscreen: Boolean,
  confirmExit: Object,
  detail: Boolean,
  title: { type: String, required: true },
  help: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  canGoBack: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  resizable: { type: Boolean, default: false },
})

const emit = defineEmits(['back', 'closed', 'keep'])
const dialog = ref(null)
const heading = ref(null)
const body = ref(null)
const timeEdit = shallowRef(null)

// 在当前面板内选择时间，保留原表单和滚动位置。
provide(timePickerKey, (trigger, options, apply) => {
  timeEdit.value = { trigger, options, apply, offset: scrollTop() }
})

function finishTime(times) {
  const edit = timeEdit.value
  if (!edit) return
  if (times) edit.apply(times)
  timeEdit.value = null
  nextTick(() => {
    body.value?.scrollTo(0, edit.offset)
    edit.trigger.focus({ preventScroll: true })
  })
}

const confirmation = ref(null)
const promptTitle = ref(null)
let returnFocus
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
  timeEdit.value = null
  confirmation.value = null
  returnFocus = null
  dialog.value.close()
}

function scrollTop() {
  return body.value?.scrollTop ?? 0
}

function focusTitle(offset = 0, selector = '') {
  nextTick(() => {
    body.value?.scrollTo(0, offset)
    const target = (selector && body.value?.querySelector(selector)) || heading.value
    target?.focus({ preventScroll: true })
  })
}

function resume() {
  confirmation.value = null
  nextTick(() => (returnFocus?.isConnected ? returnFocus : heading.value)?.focus({ preventScroll: true }))
}

function leave(keep = false) {
  if (props.busy) return
  if (keep) emit('keep')
  confirmation.value = null
  returnFocus = null
  if (props.canGoBack) emit('back')
  else close()
}

function requestBack() {
  if (timeEdit.value) return finishTime()
  if (props.busy) return
  if (confirmation.value) return resume()
  if (!props.confirmExit) return leave()
  ask(props.confirmExit, leave)
}

function ask(options, accept) {
  returnFocus = document.activeElement
  confirmation.value = { ...options, accept }
  nextTick(() => promptTitle.value?.focus())
}

function confirmAction() {
  const { accept } = confirmation.value
  confirmation.value = null
  accept()
}

function dismiss() {
  if (props.dismissible && !props.fullscreen && !props.confirmExit && !confirmation.value) requestBack()
}

function startDrag(event) {
  if (props.busy || !event.isPrimary || event.button !== 0) return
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
  if (!expanded.value && delta < -56 && event.type === 'pointerup') dismiss()
  else if (event.type === 'pointerup' && Math.abs(delta) >= 34) expanded.value = delta > 0
  dragStart = null
  dragHeight.value = null
}

function toggleHeight(event) {
  if (event.detail === 0 || !dragged) expanded.value = !expanded.value
}

defineExpose({ show, close, ask, requestBack, focusTitle, scrollTop })
</script>

<template>
  <dialog
    ref="dialog"
    class="health-sheet"
    :class="{ 'health-sheet--full': fullscreen && !timeEdit, 'health-sheet--resizable': resizable && !fullscreen && !timeEdit, 'is-expanded': expanded, 'is-dragging': dragHeight !== null }"
    :style="dragHeight === null ? null : { '--sheet-drag-height': `${dragHeight}px` }"
    :aria-label="timeEdit?.options.title || confirmation?.title || title"
    :aria-busy="busy"
    @click.self="dismiss"
    @cancel.prevent="requestBack"
    @close="emit('closed')"
  >
    <section v-if="confirmation" class="sheet-confirm" role="alertdialog" :aria-label="confirmation.title">
      <h2 ref="promptTitle" tabindex="-1">{{ confirmation.title }}</h2>
      <p><strong v-if="confirmation.summary">{{ confirmation.summary }}</strong>{{ confirmation.message }}</p>
      <div>
        <button type="button" class="sheet-button danger" @click="confirmAction">{{ confirmation.discard || '放弃修改' }}</button>
        <button v-if="confirmation.keep" type="button" class="sheet-button" @click="leave(true)">{{ confirmation.keep }}</button>
        <button type="button" class="sheet-button primary" @click="resume">{{ confirmation.resume || '继续编辑' }}</button>
      </div>
    </section>
    <TimePicker v-if="timeEdit" v-bind="timeEdit.options" @cancel="finishTime()" @apply="finishTime" />
    <slot v-else name="page" />
    <div v-show="!timeEdit && !confirmation && !$slots.page" class="health-sheet-frame">
      <button
        v-if="resizable && !fullscreen"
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
        <button v-if="canGoBack || fullscreen" type="button" class="health-icon-button" aria-label="返回" :disabled="busy" @click="requestBack">
          <span class="back-mark" aria-hidden="true"></span>
        </button>
        <div class="health-heading-copy">
          <div class="health-title">
            <h2 ref="heading" tabindex="-1">{{ title }}</h2>
            <HelpTip v-if="help" :label="title" :topic="help" />
          </div>
          <p v-if="subtitle">{{ subtitle }}</p>
        </div>
        <slot name="header-action" />
        <button v-if="!canGoBack && !fullscreen" class="health-icon-button" type="button" aria-label="关闭弹窗" :disabled="busy" @click="requestBack">
          <span class="close-mark" aria-hidden="true"></span>
        </button>
      </header>
      <div ref="body" class="health-sheet-body" :class="{ 'sheet-detail': detail }">
        <slot />
      </div>
      <footer v-if="$slots.footer" class="health-sheet-footer">
        <slot name="footer" />
      </footer>
    </div>
  </dialog>
</template>

<style src="./health-sheet.css"></style>
