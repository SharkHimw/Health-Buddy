<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Capacitor } from '@capacitor/core'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import PetImage from '../../../components/shared/PetImage.vue'

const props = defineProps({
  route: { type: Array, required: true },
  pose: String,
  review: Boolean,
  online: Boolean,
  expanded: Boolean,
  tracking: Boolean,
})
defineEmits(['expand'])

const surface = ref(null)
const markerContent = document.createElement('div')
const mode = ref('overview')

const bounds = L.latLngBounds([])
let map, resize, marker, start
let outline, line, arrows
let rendered = 0
let adjusting = false

function updateView() {
  const current = props.route.at(-1)
  if (!current || mode.value === 'manual') return
  adjusting = true
  if (mode.value === 'follow') {
    map.setView(current, 18, { animate: false })
  } else {
    const top = Math.min(149, map.getSize().y * 0.43)
    map.fitBounds(bounds, {
      paddingTopLeft: props.review ? [32, 28] : [49, top],
      paddingBottomRight: props.review ? [60, 42] : [70, 69],
      maxZoom: 18, animate: false,
    })
  }
  adjusting = false
}

function locate() {
  mode.value = props.review || mode.value === 'follow' ? 'overview' : 'follow'
  updateView()
}

function syncRoute() {
  if (!map || !props.route.length) return
  // 回看和解锁后可能一次收到数千个点，整段绘制避免逐点重画。
  const options = { interactive: false, smoothFactor: 1 }
  if (props.review || props.route.length - rendered > 1) {
    const segments = []
    for (const point of props.route) {
      bounds.extend(point)
      if (point.newSegment) segments.push([])
      segments.at(-1).push(point)
    }
    outline ??= L.polyline([], { ...options, color: 'white', weight: props.review ? 10 : 12 }).addTo(map)
    line ??= L.polyline([], { ...options, color: '#05ab39', weight: props.review ? 6 : 8 }).addTo(map)
    outline.setLatLngs(segments)
    line.setLatLngs(segments)
    rendered = props.route.length
    updateView()
    marker.setLatLng(props.route.at(-1))
    updateDecorations()
    return
  }
  while (rendered < props.route.length) {
    const point = props.route[rendered++]
    bounds.extend(point)
    outline ??= L.polyline([], { ...options, color: 'white', weight: 12 }).addTo(map)
    line ??= L.polyline([], { ...options, color: '#05ab39', weight: 8 }).addTo(map)
    for (const layer of [outline, line]) {
      const segments = layer.getLatLngs()
      if (point.newSegment) segments.push([])
      layer.addLatLng(point, segments.at(-1))
    }
  }
  updateView()
  marker.setLatLng(props.route.at(-1))
  updateDecorations()
}

function updateDecorations() {
  const current = props.route.at(-1)
  if (!current) return
  const origin = map.latLngToLayerPoint(props.route[0])
  const close = origin.distanceTo(map.latLngToLayerPoint(current)) <= 30
  start.setOpacity(close ? 0 : 1)
  if (props.review) markerContent.textContent = close ? '起终' : '终'

  // 按屏幕间距画方向箭头，避免密集的 GPS 采样点挤成一团。
  const shapes = []
  let previous = origin
  let last = origin
  for (const point of props.route) {
    const end = map.latLngToLayerPoint(point)
    if (point.newSegment) last = end
    if (end.distanceTo(last) >= 86) {
      const unit = end.subtract(previous).divideBy(end.distanceTo(previous))
      const side = L.point(-unit.y, unit.x).multiplyBy(2.6)
      const base = end.subtract(unit.multiplyBy(3))
      shapes.push([base.add(side), end, base.subtract(side)].map(p => map.layerPointToLatLng(p)))
      last = end
    }
    previous = end
  }
  arrows.setLatLngs(shapes).bringToFront()
}

const source = ref('OpenFreeMap')
const loadFailed = ref(false)
let background, timeout, generation = 0

async function loadBackground(name, fallback = false) {
  const token = ++generation
  clearTimeout(timeout)
  background?.remove()
  background = null
  source.value = name
  loadFailed.value = false
  const ready = () => {
    if (token !== generation) return
    clearTimeout(timeout)
    loadFailed.value = false
  }
  const fail = () => {
    if (token !== generation) return
    clearTimeout(timeout)
    if (fallback) loadBackground('OpenStreetMap')
    else loadFailed.value = true
  }
  timeout = setTimeout(fail, 12000)
  if (name === 'OpenStreetMap') {
    const tiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      referrerPolicy: Capacitor.isNativePlatform() ? 'no-referrer' : 'strict-origin-when-cross-origin',
      updateWhenIdle: true, keepBuffer: 1,
    })
    let errors = 0
    tiles.on('loading', () => { errors = 0 })
    tiles.on('tileerror', () => { errors++ })
    tiles.on('load', () => errors ? fail() : ready())
    background = tiles.addTo(map)
    return
  }
  try {
    if (!document.createElement('canvas').getContext('webgl2')) return fail()
    await import('@maplibre/maplibre-gl-leaflet')
    if (generation !== token) return
    const layer = L.maplibreGL({
      style: 'https://tiles.openfreemap.org/styles/liberty',
      interactive: false, attributionControl: false, renderWorldCopies: false,
      localIdeographFontFamily: 'sans-serif',
    })
    background = layer
    layer.addTo(map)
    const gl = layer.getMaplibreMap()
    let loaded = false
    gl.on('sourcedata', event => {
      if (event.sourceDataType === 'content' && event.tile && event.source?.type === 'vector') {
        loaded = true
        ready()
      }
    })
    gl.on('error', event => {
      if (!loaded && !event.tile) queueMicrotask(fail)
      else if (loaded && event.tile && generation === token) loadFailed.value = true
    })
    gl.on('webglcontextlost', () => queueMicrotask(fail))
  } catch {
    fail()
  }
}

function switchBackground() {
  loadBackground(source.value === 'OpenFreeMap' ? 'OpenStreetMap' : 'OpenFreeMap')
}

function retryTiles() {
  loadBackground(source.value, source.value === 'OpenFreeMap')
}

onMounted(() => {
  map = L.map(surface.value, {
    zoomControl: false, attributionControl: false, minZoom: 2, maxZoom: 19,
    zoomSnap: 0.25, zoomAnimation: false, markerZoomAnimation: false, trackResize: false,
  })
  for (const point of props.route) bounds.extend(point)
  updateView()
  if (props.online) {
    loadBackground('OpenFreeMap', true)
    window.addEventListener('online', retryTiles)
  }
  const options = { interactive: false, keyboard: false }
  start = L.marker(props.route[0], {
    ...options, icon: L.divIcon({ className: 'route-origin', html: '起', iconSize: [29, 29] }),
  }).addTo(map)
  marker = L.marker(props.route[0], {
    ...options, zIndexOffset: 1000,
    icon: L.divIcon({ className: props.review ? 'route-end' : 'route-position',
      html: markerContent, iconSize: props.review ? [32, 32] : [0, 0] }),
  }).addTo(map)
  arrows = L.polyline([], { interactive: false, color: 'white', weight: 1.8, smoothFactor: 0 }).addTo(map)
  map.on('movestart', () => { if (!adjusting) mode.value = 'manual' })
  map.on('zoomend', updateDecorations)
  syncRoute()
  resize = new ResizeObserver(() => {
    map.invalidateSize({ animate: false })
    updateView()
  })
  resize.observe(surface.value)
})

watch(() => props.route.length, syncRoute)
onBeforeUnmount(() => {
  generation++
  clearTimeout(timeout)
  resize?.disconnect()
  window.removeEventListener('online', retryTiles)
  map?.remove()
})
</script>

<template>
  <div ref="surface" class="surface" :class="{ review }" aria-label="运动轨迹地图"></div>
  <Teleport v-if="!review" :to="markerContent">
    <div class="position" :class="{ inactive: !tracking }" aria-hidden="true">
      <PetImage class="buddy-pin" :pose="pose" layer="body" alt="" />
      <span v-if="tracking" class="cheer">{{ pose === 'running' ? '一起加油！' : '一起走吧！' }}</span>
    </div>
  </Teleport>
  <div class="tools">
    <button type="button" :aria-label="expanded ? '收起地图' : '展开地图'" @click="$emit('expand')">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path v-if="expanded" d="M3 8h5V3m8 0v5h5M3 16h5v5m8 0v-5h5" />
        <path v-else d="M3 8V3h5m8 0h5v5M3 16v5h5m8 0h5v-5M3 3l6 6m6 0 6-6M3 21l6-6m6 0 6 6" />
      </svg>
    </button>
    <button type="button" :aria-label="review || mode === 'follow' ? '查看全程' : '回到当前位置'" :class="{ following: mode === 'follow' }" @click="locate">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <circle cx="12" cy="12" r="8" /><circle cx="12" cy="12" r="3" fill="currentColor" />
        <path d="M12 1v3m0 16v3M1 12h3m16 0h3" />
      </svg>
    </button>
  </div>
  <button v-if="online" class="switch-layer" type="button" aria-label="切换地图来源" @click="switchBackground">
    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m2 8 10-5 10 5-10 5zM2 12l10 5 10-5M2 16l10 5 10-5" /></svg>
  </button>
  <button v-if="loadFailed" class="retry" type="button" @click="retryTiles">底图加载失败，点此重试</button>
  <span v-if="online && source === 'OpenFreeMap'" class="credit">
    <a href="https://openfreemap.org/" target="_blank" rel="noopener">OpenFreeMap</a>
    © <a href="https://openmaptiles.org/" target="_blank" rel="noopener">OpenMapTiles</a>
    © <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a>
  </span>
  <a v-else-if="online" class="credit" href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">© OpenStreetMap contributors</a>
  <span v-else class="credit">仅显示轨迹 · 北向上</span>
</template>

<style scoped>
.surface {
  position: absolute;
  inset: 0;
  isolation: isolate;
  background-color: var(--theme-wash, #e9f2e4);
  background-image: linear-gradient(#99b39533 1px, transparent 1px), linear-gradient(90deg, #99b39533 1px, transparent 1px);
  background-size: 32px 32px;
}
.surface :deep(.leaflet-tile-pane) { filter: saturate(.76) brightness(1.03); opacity: .84; }
.surface :deep(.route-origin), .position {
  border: 3px solid white;
  border-radius: 50%;
  background: #05ab39;
  box-shadow: 0 1px 5px #18371f33;
}
.surface :deep(.route-origin) { color: white; text-align: center; font: bold 14px/23px sans-serif; }
.surface :deep(.route-end) {
  display: grid;
  place-items: center;
  border: 3px solid white;
  border-radius: 50%;
  color: white;
  background: #b04925;
  font: bold 12px/1 sans-serif;
  box-shadow: 0 1px 5px #18371f33;
}
.review ~ .tools { right: 8px; bottom: 10px; gap: 6px; }
.review ~ .tools button { width: 38px; height: 38px; }
.review ~ .tools svg { width: 19px; height: 19px; }
.review ~ .credit { bottom: 6px; left: 6px; }
.review ~ .retry { bottom: 30px; left: 6px; }
.position {
  position: absolute;
  inset: -10px;
  box-shadow: 0 0 0 8px #00c44838, 0 0 4px #036d2140;
}
.position.inactive { background: var(--theme-muted, #71836a); box-shadow: 0 0 0 7px #74897036; }
.position .buddy-pin { position: absolute; width: 92px; height: 67px; bottom: 6px; left: -39px; object-fit: contain; filter: drop-shadow(0 2px 1px #193b2430); }
.buddy-pin[data-pet-stage] { clip-path: inset(0 0 13%); }
.cheer {
  position: absolute;
  bottom: 75px;
  left: 50%;
  transform: translateX(-50%);
  padding: 5px 8px 5px 12px;
  white-space: nowrap;
  font: 800 13px/1.3 sans-serif;
  color: var(--theme-ink, #18341d);
  background: #fffffb;
  border: 1.5px solid;
  border-radius: 22px;
}
.cheer::after {
  content: '';
  position: absolute;
  bottom: -5px;
  left: 45%;
  width: 8px;
  height: 8px;
  background: #fffffb;
  border: solid currentColor;
  border-width: 0 1.5px 1.5px 0;
  transform: skewY(-25deg) rotate(45deg);
}
.switch-layer {
  position: absolute; left: 12px; top: 79px; width: 40px; height: 40px;
  display: grid; place-items: center; background: #fffef9f5; color: var(--theme-text, #365f39);
  border-radius: 50%; box-shadow: 0 3px 11px #233e2430;
}
.switch-layer svg { width: 23px; stroke: currentColor; fill: none; stroke-width: 2; stroke-linejoin: round; }
.review ~ .switch-layer { left: 8px; top: 9px; }
.credit a { color: inherit; }
.credit { max-width: calc(100% - 64px); line-height: 1.2; }
.surface :deep(.maplibregl-map) { position: relative; overflow: hidden; }
.surface :deep(.maplibregl-canvas) { position: absolute; left: 0; top: 0; }
.tools { position: absolute; right: 14px; bottom: 43px; display: grid; gap: 10px; }
.tools button {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  color: var(--theme-text, #365f39);
  background: #fffef9f5;
  box-shadow: 0 3px 11px #233e2430;
}
.tools .following { background: var(--theme-text, #315c3a); color: white; }
.tools svg { width: 23px; height: 23px; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
.credit, .retry { position: absolute; left: 12px; bottom: 28px; padding: 2px 6px; border-radius: 5px; font-size: 11px; background: #fffffbea; color: var(--theme-text, #354e35); }
.retry { bottom: 56px; font-size: 12px; font-weight: 700; min-height: 36px; }
</style>
