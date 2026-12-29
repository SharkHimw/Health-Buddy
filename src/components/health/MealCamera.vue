<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

const emit = defineEmits(['photo', 'album', 'fallback'])
const video = ref(null)
const ready = ref(false)
const shooting = ref(false)
const issue = ref('')
let stream
let generation = 0

function release() {
  generation++
  ready.value = false
  shooting.value = false
  stream?.getTracks().forEach(track => track.stop())
  stream = null
  if (video.value) video.value.srcObject = null
}

async function start() {
  release()
  const id = generation
  issue.value = ''
  try {
    const camera = await navigator.mediaDevices.getUserMedia({
      audio: false,
      video: { facingMode: { ideal: 'environment' }, width: { ideal: 1600 }, height: { ideal: 1200 } },
    })
    if (id !== generation) {
      camera.getTracks().forEach(track => track.stop())
      return
    }
    stream = camera
    const track = camera.getVideoTracks()[0]
    track.onended = () => {
      if (id !== generation) return
      release()
      issue.value = '相机连接已中断，请重新打开。'
    }
    video.value.srcObject = camera
    await video.value.play()
    if (id === generation) ready.value = true
  } catch (error) {
    if (id !== generation) return
    release()
    issue.value = error.name === 'NotAllowedError'
      ? '请在系统设置中允许相机权限，也可以从相册选择照片。'
      : '相机暂时无法打开，请检查是否被其他应用占用。'
  }
}

async function capture() {
  if (!ready.value || shooting.value) return
  const id = generation
  shooting.value = true
  try {
    const canvas = document.createElement('canvas')
    canvas.width = video.value.videoWidth
    canvas.height = video.value.videoHeight
    canvas.getContext('2d').drawImage(video.value, 0, 0)
    const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/jpeg', 0.88))
    if (id !== generation) return
    if (!blob) throw new Error()
    release()
    emit('photo', new File([blob], 'meal.jpg', { type: 'image/jpeg' }))
  } catch {
    if (id !== generation) return
    release()
    issue.value = '照片生成失败，请重新拍摄。'
  }
}

function visibilityChanged() {
  if (!document.hidden) return
  release()
  issue.value = '已暂停取景，点击重新打开相机。'
}

onMounted(() => {
  document.addEventListener('visibilitychange', visibilityChanged)
  start()
})
onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', visibilityChanged)
  release()
})
</script>

<template>
  <div class="meal-camera">
    <video ref="video" :class="{ 'is-loading': !ready }" muted playsinline aria-label="餐食取景画面"></video>
    <p v-if="!ready" class="sheet-empty" role="status">{{ issue || '正在打开相机…' }}</p>
    <div class="camera-controls">
      <button type="button" class="sheet-button" :disabled="shooting" @click="release(); emit('album')">从相册选</button>
      <button v-if="issue" type="button" class="sheet-button" @click="emit('fallback')">系统相机</button>
      <button v-if="issue" type="button" class="sheet-button primary" @click="start">重新打开</button>
      <button v-else type="button" class="sheet-button primary" :disabled="!ready || shooting" @click="capture">拍照</button>
    </div>
  </div>
</template>

<style scoped>
.meal-camera video { display: block; width: 100%; max-height: 55dvh; object-fit: contain; background: #1c261e; border-radius: 16px; }
.meal-camera video.is-loading { height: 1px; opacity: 0; }
.camera-controls { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.camera-controls .sheet-button { flex: 1; min-height: 48px; padding-inline: 10px; white-space: nowrap; }
</style>
