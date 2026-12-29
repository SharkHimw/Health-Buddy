<script setup>
import { computed, inject, shallowRef, watch } from 'vue'
import { dressed } from '../../data/outfit.js'
import cat from '../../assets/petcat.svg?raw'
import rabbit from '../../assets/petrabbit.svg?raw'
import { petAppearanceKey } from '../../data/pets.js'
import adultScarf from '../../assets/images/petscarf.png'

// 按年龄和动作选图，仍保留原始 SVG，方便替换羽毛色。
const assets = import.meta.glob(['../../assets/pet*.svg', '../../assets/tuantuan-growth/*/pet*.svg'],
  { query: '?raw', import: 'default', eager: true })
function artwork(stage, pose) {
  const folder = stage === 'baby' || stage === 'youth' ? 'tuantuan-growth/' + stage + '/' : ''
  const name = { 'workout-paused': 'waiting', idle: 'sleeping' }[pose] ?? pose
  return assets['../../assets/' + folder + 'pet' + name + '.svg']
    ?? assets['../../assets/' + folder + 'petsleeping.svg']
}

const props = defineProps({
  outfit: Object,
  stage: { type: String, default: '' },
  pose: { type: String, default: 'sleeping' },
  color: { type: String, default: '' },
  species: { type: String, default: '' },
  layer: { type: String, default: 'full' },
})
const appearance = inject(petAppearanceKey, null)
const species = computed(() => props.species || appearance?.species || 'GOOSE')
const stage = computed(() => props.stage || appearance?.stage || 'baby')
const animations = import.meta.glob('../../assets/pet-health/*-*.svg', { query: '?raw', import: 'default' })
const animation = shallowRef(null)
watch(() => species.value === 'GOOSE' && animations['../../assets/pet-health/' + stage.value + '-' + props.pose + '.svg'],
  async (load, _, onCleanup) => {
    animation.value = null
    if (!load) return
    let current = true
    onCleanup(() => { current = false })
    const svg = await load().catch(() => null)
    if (current) animation.value = svg
  }, { immediate: true })
const source = computed(() => {
  if (props.pose === 'scarf' && stage.value === 'adult') return props.layer === 'shadow' ? null : adultScarf
  let art = species.value === 'CAT' ? cat : species.value === 'RABBIT' ? rabbit : animation.value ?? artwork(stage.value, props.pose)
  // 首页跳跃时沿用原图的坐标系，只分离脚下的浅绿色椭圆，保留眼睛和腮红。
  if (props.layer !== 'full' && species.value === 'GOOSE') {
    const shadow = art.match(/<ellipse\b[^>]*\bfill="#dee8d2"[^>]*\/>/i)?.[0]
    if (props.layer === 'shadow') {
      if (!shadow) return null
      const svg = art.match(/<svg\b[^>]*>/)[0] + shadow + '</svg>'
      return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
    }
    if (shadow) art = art.replace(shadow, '')
  }
  art = dressed(art, props.outfit, species.value, stage.value, props.pose)
  const requestedColor = props.color || appearance?.featherColor
  const color = /^#[0-9a-f]{6}$/i.test(requestedColor ?? '') ? requestedColor : '#fffdf9'
  const shade = color.toLowerCase() === '#fffdf9'
    ? '#f2f0e9'
    : '#' + color.slice(1).match(/../g).map(channel =>
      Math.round(parseInt(channel, 16) * 0.94).toString(16).padStart(2, '0')
    ).join('')
  // 这些素材中，乳白是羽毛填色，浅灰是翅膀阴影。仅替换这两种填色。
  if (species.value !== 'GOOSE' && ['idle', 'sleeping', 'resting'].includes(props.pose)) {
    art = art.replace(/<g id="pet-eyes">.*?<\/g>/s, '<g stroke="#48503f" stroke-width="3" stroke-linecap="round"><path d="M104 130q6 6 12 0m49 0q6 6 12 0"/></g>')
  }
  const svg = art
    .replace(/fill="#(fffdf9|f2f0e9)"/gi, (_, original) =>
      'fill="' + (original.toLowerCase() === 'fffdf9' ? color : shade) + '"'
    )
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
})
</script>

<template>
  <img v-if="source" :src="source" :data-pet-stage="species === 'GOOSE' && layer !== 'shadow' ? stage : undefined" :class="{ 'companion-moving': species !== 'GOOSE' && ['walking', 'running'].includes(pose) }" />
</template>

<style scoped>
.companion-moving { animation: companion-hop .65s ease-in-out infinite alternate; transform-origin: center bottom; }
@keyframes companion-hop { from { transform: translateY(0) rotate(-2deg); } to { transform: translateY(-6px) rotate(2deg); } }
@media (prefers-reduced-motion: reduce) { .companion-moving { animation: none; } }
</style>
