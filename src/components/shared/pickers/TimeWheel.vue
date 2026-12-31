<script setup>
import { onMounted, ref, watch } from 'vue'

const props = defineProps({
  label: { type: String, required: true },
  count: { type: Number, required: true },
})
const value = defineModel({ type: Number, required: true })
const wheel = ref(null)
const pad = n => String(n).padStart(2, '0')

// 三组数字让 59 与 00 相邻。停止滑动后回到中间一组，避免累积偏移。
function position(n) {
  wheel.value.scrollTop = (props.count + n) * wheel.value.firstElementChild.offsetHeight
}
onMounted(() => position(value.value))

function centered() {
  const el = wheel.value
  return Math.round(Math.max(0, el.scrollTop) / el.firstElementChild.offsetHeight) % props.count
}

// 快捷时长会从外部修改结束时间。手动滑动时保留滚轮惯性。
watch(value, n => {
  if (n !== centered()) position(n)
})

function read() {
  const n = centered()
  if (n !== value.value) value.value = n
  return n
}

function choose(n) {
  value.value = (n + props.count) % props.count
}

function keydown(event) {
  const n = value.value
  const next = { ArrowUp: n + 1, ArrowDown: n - 1, PageUp: n + 5, PageDown: n - 5, Home: 0, End: props.count - 1 }[event.key]
  if (next === undefined) return
  event.preventDefault()
  choose(next)
}
</script>

<template>
  <div ref="wheel" class="wheel" role="spinbutton" tabindex="0" :aria-label="label"
    :aria-valuemin="0" :aria-valuemax="count - 1" :aria-valuenow="value" :aria-valuetext="pad(value) + label"
    @scroll="read" @scrollend="position(read())" @keydown="keydown">
    <span v-for="i in count * 3" :key="i" aria-hidden="true" :class="{ current: (i - 1) % count === value }"
      @click="choose(i - 1)">{{ pad((i - 1) % count) }}</span>
  </div>
</template>

<style scoped>
.wheel {
  height: calc(var(--row) * 5);
  padding-block: calc(var(--row) * 2);
  overflow-y: auto;
  overscroll-behavior: contain;
  scroll-snap-type: y mandatory;
  scrollbar-width: none;
  font-variant-numeric: tabular-nums;
  text-align: center;
  user-select: none;
  mask-image: linear-gradient(transparent, black 34%, black 66%, transparent);
}
.wheel::-webkit-scrollbar { display: none; }
.wheel:focus-visible { outline: 2px solid var(--sheet-action); outline-offset: -2px; }
.wheel span {
  display: block;
  height: var(--row);
  scroll-snap-align: center;
  color: var(--sheet-subtle);
  font-size: 20px;
  line-height: var(--row);
  cursor: pointer;
}
.wheel .current { color: var(--sheet-action); font-size: 29px; font-weight: 800; }
@media (max-height: 550px) {
  .wheel { height: calc(var(--row) * 3); padding-block: var(--row); }
}
</style>
