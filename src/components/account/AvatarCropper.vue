<script setup>
import { computed, reactive, ref, useId, watchEffect } from 'vue'
import { exportAvatar } from '../../data/avatar.js'

const props = defineProps({
  image: { type: Object, required: true },
  busy: Boolean,
})
const canvas = ref(null)
const hintId = useId()
const pointers = new Map()
const width = props.image.naturalWidth
const height = props.image.naturalHeight
const baseSize = Math.min(width, height)
const center = { x: 0.5, y: 0.5 }
const initial = { x: (width - baseSize) / 2, y: (height - baseSize) / 2, zoom: 1 }
const crop = reactive({ ...initial })
const size = computed(() => baseSize / crop.zoom)
const maxZoom = 5

// 预览和导出使用同一张画布，圆形遮罩只用于预览。
watchEffect(() => {
  const target = canvas.value
  if (!target) return
  const context = target.getContext('2d')
  context.clearRect(0, 0, target.width, target.height)
  context.drawImage(props.image, crop.x, crop.y, size.value, size.value, 0, 0, target.width, target.height)
})

function adjust(zoom, from = center, to = from) {
  if (props.busy) return
  // 缩放时让两指中点下的原图像素跟随手势，边界始终覆盖整个裁剪框。
  const previous = size.value
  crop.zoom = Math.max(1, Math.min(maxZoom, zoom))
  const next = size.value
  crop.x = Math.max(0, Math.min(width - next, crop.x + from.x * previous - to.x * next))
  crop.y = Math.max(0, Math.min(height - next, crop.y + from.y * previous - to.y * next))
}

function position(event) {
  const box = canvas.value.getBoundingClientRect()
  return { x: (event.clientX - box.left) / box.width, y: (event.clientY - box.top) / box.height }
}

function startDrag(event) {
  if (props.busy || event.button !== 0 || pointers.size >= 2) return
  canvas.value.setPointerCapture(event.pointerId)
  pointers.set(event.pointerId, position(event))
}

function gesture() {
  const [a, b] = pointers.values()
  if (!b) return a
  return { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2, span: Math.hypot(b.x - a.x, b.y - a.y) }
}

function move(event) {
  if (!pointers.has(event.pointerId)) return
  const from = gesture()
  pointers.set(event.pointerId, position(event))
  const to = gesture()
  const scale = from.span && to.span ? to.span / from.span : 1
  adjust(crop.zoom * scale, from, to)
}

function nudge(event) {
  const delta = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }[event.key]
  if (!delta) return
  event.preventDefault()
  const step = event.shiftKey ? 0.1 : 0.02
  adjust(crop.zoom, center, { x: center.x + delta[0] * step, y: center.y + delta[1] * step })
}

defineExpose({ toFile: () => exportAvatar(canvas.value) })
</script>

<template>
  <div class="avatar-cropper">
    <div class="crop-frame">
      <canvas
        ref="canvas" width="512" height="512" tabindex="0"
        aria-label="头像裁剪区域，可用方向键移动照片" :aria-describedby="hintId"
        @pointerdown="startDrag" @pointermove="move"
        @pointerup="pointers.delete($event.pointerId)" @pointercancel="pointers.delete($event.pointerId)"
        @lostpointercapture="pointers.delete($event.pointerId)" @keydown="nudge" @contextmenu.prevent
      ></canvas>
    </div>
    <p :id="hintId">拖动照片调整位置，双指捏合或用滑杆缩放</p>
    <div class="zoom-bar">
      <button type="button" aria-label="缩小" :disabled="busy || crop.zoom <= 1" @click="adjust(crop.zoom - 0.25)">−</button>
      <input type="range" min="1" :max="maxZoom" step="0.01" :value="crop.zoom"
        aria-label="头像缩放" :aria-valuetext="Math.round(crop.zoom * 100) + '%'" :disabled="busy"
        @input="adjust($event.target.valueAsNumber)" />
      <button type="button" aria-label="放大" :disabled="busy || crop.zoom >= maxZoom" @click="adjust(crop.zoom + 0.25)">＋</button>
    </div>
    <button type="button" class="reset-crop" :disabled="busy" @click="Object.assign(crop, initial)">重置位置和大小</button>
  </div>
</template>

<style scoped>
.avatar-cropper { display: grid; justify-items: center; gap: 6px; }
.crop-frame {
  position: relative;
  width: min(100%, 345px, max(190px, 47dvh));
  overflow: hidden;
  border-radius: 18px;
  background: var(--theme-tint, #e1e9d9);
}
.crop-frame:focus-within { outline: 2px solid var(--sheet-action); outline-offset: 3px; }
.crop-frame::after {
  position: absolute;
  inset: 0;
  border: 2px solid white;
  border-radius: 50%;
  box-shadow: 0 0 0 100vmax #121a1bd1;
  content: '';
  pointer-events: none;
}
canvas { display: block; width: 100%; height: auto; touch-action: none; user-select: none; cursor: grab; outline: none; }
canvas:active { cursor: grabbing; }
.avatar-cropper p { margin: 8px 0 0; color: var(--sheet-subtle); font-size: 13px; text-align: center; }
.zoom-bar { display: grid; grid-template-columns: 48px minmax(0, 1fr) 48px; gap: 6px; align-items: center; width: min(100%, 350px); }
.zoom-bar input { width: 100%; min-width: 0; height: 44px; margin: 0; accent-color: var(--sheet-action); }
.avatar-cropper button { min-height: 44px; padding: 0 8px; border-radius: 12px; color: var(--sheet-action); background: transparent; font-weight: 700; }
.zoom-bar button { font-size: 22px; background: var(--sheet-wash); }
.avatar-cropper button:disabled { opacity: .45; }
.reset-crop { font-size: 14px; }
</style>
