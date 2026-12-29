<script setup>
import { inject, onMounted, ref } from 'vue'
import HealthSheet from '../../../components/shared/HealthSheet.vue'
import PetImage from '../../../components/shared/PetImage.vue'
import { themeKey, themes } from '../../../data/theme.js'

const emit = defineEmits(['closed'])
const { current, select, temporary } = inject(themeKey)
const sheet = ref(null)
onMounted(() => sheet.value.show())
</script>

<template>
  <HealthSheet ref="sheet" class="theme-picker" title="主题配色" dismissible @closed="emit('closed')">
    <div class="choices" role="radiogroup" aria-label="主题配色">
      <label v-for="option in themes" :key="option.id" :data-theme="option.id">
        <input type="radio" name="theme" :value="option.id" :checked="current.id === option.id" @change="select(option)" />
        <span class="postcard">
          <span class="landscape" aria-hidden="true">
            <svg viewBox="0 0 180 96" fill="none" preserveAspectRatio="none">
              <template v-if="option.id === 'lilac'">
                <path fill="#fff9dc" d="M140 10a14 14 0 1 0 15 20 15 15 0 0 1-15-20Z" />
                <path fill="white" d="M28 15q1 6 6 7-5 1-6 7-1-6-6-7 5-1 6-7M56 8q1 4 4 5-3 1-4 5-1-4-4-5 3-1 4-5M116 28q1 4 4 5-3 1-4 5-1-4-4-5 3-1 4-5" />
              </template>
              <template v-else>
                <circle :cx="option.id === 'lake' ? 39 : 143" :cy="option.id === 'apricot' ? 45 : 24"
                  :r="option.id === 'apricot' ? 23 : 12" fill="#ffcd71" />
                <path fill="#fff" opacity=".88" d="M13 37q1-6 9-6 6-16 20-5 7-3 11 5 6 0 8 6Z M112 25q3-5 7-4 5-9 13 0 6-1 8 4Z" />
              </template>
              <path fill="var(--leaf)" opacity=".42" d="M0 59Q24 33 61 51T127 53Q153 35 180 44V96H0Z" />
              <path fill="var(--leaf)" d="M0 80Q36 57 90 65T180 51V96H0Z" />
              <path fill="var(--deep-leaf)" d="M0 63Q37 67 64 82Q112 92 180 69V96H0Z" />
              <g stroke="#fff" stroke-width="1.8" stroke-linecap="round" opacity=".85">
                <path v-if="option.id === 'lake'" d="M8 77h17m5 6h16m89-9h12m-3 9h25M11 88h8" />
                <path v-else d="M24 81l-4-6m7 5 2-9m2 10 5-4m115 10-3-5m7 4 3-8m3 8 5-3" />
              </g>
            </svg>
            <PetImage class="pet" :pose="option.id === 'lilac' ? 'sleeping' : 'awake'" layer="body" alt="" />
          </span>
          <span class="caption">{{ option.name }}
            <span class="check" aria-hidden="true"><svg viewBox="0 0 16 16"><path d="m3.5 8 3 3 6-6" /></svg></span>
          </span>
        </span>
      </label>
    </div>
    <p v-if="temporary" class="hint" role="status">本机暂时无法保存，配色仅在本次使用时生效。</p>
  </HealthSheet>
</template>

<style scoped>
.theme-picker { text-align: left; }
.choices { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
label { position: relative; cursor: pointer; }
input { position: absolute; inset: 0; width: 100%; height: 100%; margin: 0; opacity: 0; cursor: inherit; }
.postcard { display: block; overflow: hidden; padding: 4px; border: 2px solid transparent; border-radius: 18px; background: white; box-shadow: 0 3px 9px #30274412; pointer-events: none; }
.landscape { position: relative; display: block; overflow: hidden; border-radius: 12px; aspect-ratio: 180 / 96; background: linear-gradient(var(--sage), var(--paper)); }
label[data-theme="lilac"] .landscape { background: linear-gradient(#b9a5d9, #f4e3f6 80%); }
.landscape svg { width: 100%; height: 100%; }
.pet { position: absolute; inset: 0; margin: auto; width: 66%; height: 90%; object-fit: contain; object-position: center bottom; }
.caption { display: flex; align-items: center; justify-content: space-between; gap: 6px; padding: 9px 7px 5px; color: var(--ink); font-size: 15px; font-weight: 800; }
.check { display: grid; width: 19px; height: 19px; border: 1.5px solid var(--leaf); border-radius: 50%; }
.check svg { visibility: hidden; stroke: #fff; stroke-width: 2.1; fill: none; stroke-linecap: round; stroke-linejoin: round; }
input:checked + .postcard { border-color: var(--deep-leaf); }
input:checked + .postcard .check { background: var(--deep-leaf); border-color: var(--deep-leaf); }
input:checked + .postcard .check svg { visibility: visible; }
input:focus-visible + .postcard { outline: 2px solid var(--deep-leaf); outline-offset: 2px; }
.hint { margin-top: 15px; color: var(--sheet-subtle); font-size: 13px; text-align: center; }
</style>
