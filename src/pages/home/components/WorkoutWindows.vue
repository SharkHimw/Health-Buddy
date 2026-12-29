<script setup>
import { computed, nextTick, ref } from 'vue'
import { lengths, levels, minutes, presets, timeName } from '../../../data/workoutPlanner.js'

const props = defineProps({ prefs: { type: Object, required: true }, minute: { type: Number, required: true } })
const windows = props.prefs.windows
const editing = ref(null)
const advanced = ref(false)
const showPast = ref(false)
const editor = ref(null)
const details = ref(null)
const past = w => !!w.end && minutes(w.end) <= props.minute + 1
const pastCount = computed(() => windows.filter(past).length)
const active = computed(() => windows.filter(w => w.enabled && !past(w)))
const preset = computed(() => presets.find(p => p.minimum === props.prefs.minimum && p.maximum === props.prefs.maximum))
const customLimits = ref(!preset.value)

function edit(w) {
  editing.value = editing.value === w ? null : w
  nextTick(() => editor.value?.[0]?.scrollIntoView({ block: 'nearest' }))
}

function add() {
  windows.push({ start: '', end: '', enabled: true, preference: 3 })
  edit(windows.at(-1))
}

function choose(p) {
  customLimits.value = !p
  if (p) {
    props.prefs.minimum = p.minimum
    props.prefs.maximum = p.maximum
  }
}

function expand() {
  advanced.value = !advanced.value
  nextTick(() => details.value?.scrollIntoView({ block: 'nearest' }))
}
</script>

<template>
  <div class="availability">
    <div class="heading">
      <strong>什么时候有空？</strong>
      <button type="button" @click="add" :disabled="windows.length >= 24">＋ 自定义时段</button>
    </div>
    <div class="ranges">
      <template v-for="(w,i) in windows" :key="i">
        <div v-if="!past(w) || showPast || editing === w" class="range" :class="{ muted: past(w) }">
          <button type="button" class="toggle" :aria-pressed="w.enabled" :disabled="past(w)"
            :aria-label="timeName(w.start) + ' ' + w.start + ' 至 ' + w.end" @click="w.enabled = !w.enabled">
            <span class="check" aria-hidden="true"></span>
            {{ timeName(w.start) }}
          </button>
          <button type="button" class="hours" :aria-expanded="editing === w" @click="edit(w)"
            :aria-label="'编辑时段 ' + (w.start || '开始') + ' 至 ' + (w.end || '结束')">
            <small v-if="past(w)">已过</small>
            <small v-else-if="w.enabled && w.preference >= 4">{{ levels[w.preference - 1] }}</small>
            {{ w.start || '--:--' }} – {{ w.end || '--:--' }}
            <svg viewBox="0 0 20 20" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" aria-hidden="true">
              <path d="m3 13 10-10q1-1 2 0l2 2q1 1 0 2L7 17l-5 1Z M11 5l4 4"/>
            </svg>
          </button>
          <div v-if="editing === w" ref="editor" class="time-fields">
            <label>开始时间<input v-model="w.start" type="time" @input="w.enabled = true" /></label>
            <label>结束时间<input v-model="w.end" type="time" @input="w.enabled = true" /></label>
            <button type="button" class="remove" @click="windows.splice(i, 1); editing = null">移除时段</button>
            <button type="button" class="done" :disabled="!w.start || !w.end || w.start >= w.end" @click="edit(w)">完成</button>
          </div>
        </div>
      </template>
    </div>
    <button v-if="pastCount" class="past" type="button" :aria-expanded="showPast" @click="showPast = !showPast">
      {{ showPast ? '收起已过时段' : '查看已过时段（' + pastCount + '）' }}
    </button>
    <button class="more" type="button" :aria-expanded="advanced" @click="expand">
      更多安排偏好
      <span>每次 {{ prefs.minimum }}–{{ prefs.maximum }} 分钟</span>
      <svg width="16" height="16" viewBox="0 0 16 16" aria-hidden="true">
        <path d="m3 6 5 5 5-5" stroke="currentColor" fill="none" stroke-width="2" stroke-linecap="round"/>
      </svg>
    </button>
    <div v-if="advanced" ref="details" class="details">
      <div class="sheet-segments" role="group" aria-label="单次运动时长">
        <button v-for="p in presets" :key="p.name" type="button" :aria-pressed="!customLimits && preset === p" @click="choose(p)">
          {{ p.name }}<small>{{ p.minimum }}–{{ p.maximum }} 分</small>
        </button>
        <button type="button" :aria-pressed="customLimits" @click="choose(null)">自定义</button>
      </div>
      <div v-if="customLimits" class="limits">
        <label>最短<select v-model="prefs.minimum"><option v-for="n in lengths" :key="n" :value="n">{{ n }} 分钟</option></select></label>
        <label>最长<select v-model="prefs.maximum"><option v-for="n in lengths" :key="n" :value="n">{{ n }} 分钟</option></select></label>
      </div>
      <strong v-if="active.length">更喜欢什么时候运动？</strong>
      <label v-for="(w,i) in active" :key="i" class="preference">
        {{ w.start || '--:--' }} – {{ w.end || '--:--' }}
        <select v-model="w.preference">
          <option v-for="(name,j) in levels" :key="name" :value="j+1">{{ name }}</option>
        </select>
      </label>
    </div>
  </div>
</template>

<style scoped>
.availability { margin-top: 7px; font-variant-numeric: tabular-nums; }
.heading, .range, .more, .preference { display: flex; align-items: center; justify-content: space-between; }
.availability button { min-height: 48px; padding: 0; background: transparent; color: var(--sheet-action); font-weight: 700; font-size: 14px; }
.availability button:disabled { opacity: .58; cursor: default; }
.ranges { padding-inline: 12px; background: white; border: 1px solid var(--sheet-line); border-radius: 16px; }
.ranges:empty { display: none; }
.range { flex-wrap: wrap; }
.range + .range, .more { border-top: 1px solid var(--sheet-line); }
.toggle, .hours { display: flex; align-items: center; gap: 9px; }
.availability .toggle { flex: 1; min-width: 70px; color: var(--sheet-ink); font-size: 15px; }
.check { display: grid; place-items: center; width: 22px; height: 22px; border-radius: 7px; box-shadow: inset 0 0 0 1.5px var(--theme-muted, #879c87); }
.toggle[aria-pressed=true] .check { background: var(--sheet-action); box-shadow: none; }
.toggle[aria-pressed=true] .check::after { content: ''; width: 9px; height: 5px; margin-top: -3px; border: solid white; border-width: 0 0 2px 2px; transform: rotate(-45deg); }
.availability .hours { color: var(--sheet-ink); font-weight: 650; }
.hours svg, .muted .hours, .availability .past { color: var(--sheet-subtle); }
.hours small { font-size: 12px; font-weight: 500; color: var(--sheet-action); }
.availability .past { font-size: 13px; font-weight: 500; }
.time-fields, .limits { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; flex-basis: 100%; padding: 6px 0 12px; }
label { font-size: 14px; color: var(--sheet-subtle); }
input, select { display: block; margin-top: 4px; width: 100%; min-width: 0; min-height: 48px; padding: 4px 7px; border-radius: 10px; border: 1px solid var(--sheet-line); color: var(--sheet-ink); background: white; font: inherit; font-size: 16px; }
.time-fields .remove { color: #923924; }
.time-fields .done { border-radius: 11px; background: var(--sheet-wash); }
.availability .more { width: 100%; margin-top: 8px; color: var(--sheet-ink); font-size: 15px; }
.more span { margin-left: auto; padding-right: 8px; color: var(--sheet-subtle); font-size: 13px; font-weight: 500; }
.more[aria-expanded=true] svg { transform: rotate(180deg); }
.details .sheet-segments button { padding: 6px 2px; min-height: 54px; }
.details .sheet-segments small { font-size: 11px; font-weight: 500; white-space: nowrap; }
.preference { margin-top: 6px; }
.preference select { width: 40%; margin: 0; }
@media (max-width: 365px) {
  .ranges { padding-inline: 8px; }
  .hours, .toggle { gap: 5px; }
}
</style>
