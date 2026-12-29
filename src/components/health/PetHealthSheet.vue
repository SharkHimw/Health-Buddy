<script setup>
import { computed, inject, onMounted, ref } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import HelpTip from '../shared/HelpTip.vue'
import PetImage from '../shared/PetImage.vue'
import { petHealthKey, sleepNames } from '../../data/petHealth.js'

const props = defineProps({ pet: Object, schedule: Object, initial: String })
const emit = defineEmits(['meal', 'closed'])
const { state: info, preview, report, error, busy, act, refresh } = inject(petHealthKey)
const sheet = ref(null)
const tab = ref(props.initial)
const dev = import.meta.env.DEV
const presets = {
  健康: { status: 'healthy', health: 85, mood: 90, fullness: 64 },
  生病: { status: 'sick', health: 52, mood: 36, fullness: 53 },
  肚子疼: { status: 'sick', health: 55, mood: 31, fullness: 98 },
  恢复中: { status: 'recovering', health: 72, mood: 60, fullness: 56 },
}
const demo = ref({})
const food = computed(() => tab.value === 'fullness')
const title = computed(() => tab.value === 'preview' ? '预览小鹅健康状态' : food.value ? '饱食度' : '宠物健康')
const completed = computed(() => info.value.windows.filter(w => w.eaten).length)
const limited = computed(() => busy.value || !!preview.value || !report.value)
const advice = computed(() => {
  const v = info.value
  if (!food.value && v.status === 'sick') return v.fullness >= 90
    ? '小鹅吃撑了，先让它歇一会儿。生病期间暂停成长，运动照常记录。'
    : '今天暂停成长，运动仍会保存。健康回升到 65 分后，次日进入恢复期。'
  if (v.fullness >= 90) return '小鹅吃撑了，先让它歇一会儿。你可以照常记录饮食，暂时不分享。'
  if (v.fullness < 20) return '小鹅肚子饿了，可以给它一份虚拟小食。'
  if (food.value) return v.fullness >= 80 ? '小鹅吃饱了，先把小食留到下一次吧。' : '饱食度随两餐之间的时间慢慢下降，睡眠时消耗更慢。'
  if (v.status === 'recovering') return '已恢复成长。连续两天健康值稳定在 80 分以上，就能恢复健康。'
  if (v.health < 60) return '连续两天结算低于 60 分，小鹅会进入生病状态。'
  if (v.overfull) return '今天小鹅有一段时间吃得太撑，下一次分享前可以先看看饱食度。'
  return '健康状态每天更新。未记录的餐次和睡眠不会扣分。'
})
const time = minute => minute === 1440 ? '次日 00:00' : [Math.floor(minute / 60), minute % 60].map(n => String(n).padStart(2,'0')).join(':')
const points = value => value > 0 ? '+' + value : String(value || 0)
const now = computed(() => props.schedule.minutesNow.value)
const nextMeal = computed(() => props.schedule.nextMealWindow.value)
onMounted(() => {
  if (tab.value === 'preview') {
    const { status, mood, health, fullness } = info.value
    demo.value = { status, mood, health, fullness }
  }
  sheet.value.show()
  void refresh()
})
function openMeal(mode) {
  sheet.value.close()
  emit('meal', mode)
}
function showPreview(value) {
  preview.value = value ? { ...value } : null
  sheet.value.close()
}
</script>

<template>
  <HealthSheet ref="sheet" class="care-sheet" :title="title" dismissible resizable :busy="busy" @closed="emit('closed')">
    <template v-if="dev && tab === 'preview'">
      <p class="hint">仅预览形象与数值，不改变实际成长结算。刷新后自动退出。</p>
      <PetImage class="demo-pet" :pose="demo.fullness >= 90 ? 'tummy' : demo.status === 'healthy' ? 'awake' : demo.status" alt="" />
      <div class="sheet-segments" role="group" aria-label="状态预设">
        <button v-for="(preset, name) in presets" :key="name" type="button"
          :aria-pressed="demo.status === preset.status && (demo.fullness >= 90) === (preset.fullness >= 90)"
          @click="demo = { ...preset }">{{ name }}</button>
      </div>
      <label v-for="(name, key) in { health: '健康', fullness: '饱食度', mood: '心情' }" :key="key" class="adjust">
        {{ name }} <input v-model.number="demo[key]" type="range" min="0" max="100" /> <b>{{ demo[key] }}</b>
      </label>
    </template>
    <template v-else>
      <p v-if="preview" class="hint">正在预览，健康数据和成长结算保持不变。</p>
      <p v-if="error" role="alert" class="problem">{{ error }} <button type="button" @click="refresh">重试</button></p>
      <p v-if="!report && !preview && !error" role="status">正在读取小鹅的状态…</p>
      <template v-if="report || preview">
        <div class="portrait" :style="{ '--accent': food ? info.foodColor : info.color }">
          <PetImage :pose="info.pose" :alt="pet.name + (info.pose === 'tummy' ? '正在揉肚子' : info.label)" />
          <div>
            <h3>{{ food ? info.satiety : info.label }}</h3>
            <strong>{{ food ? info.fullness : info.health }}</strong><span>{{ food ? '%' : ' / 100' }}</span>
            <progress max="100" :value="food ? info.fullness : info.health" :aria-label="title" />
            <p v-if="!food">心情 · {{ info.moodLabel }} {{ info.mood }}</p>
          </div>
        </div>
        <p class="advice">{{ advice }}</p>
        <template v-if="food">
          <div class="line">
            <h3>今日用餐<HelpTip label="今日用餐" topic="share" /></h3>
            <b v-if="info.windows.length">{{ completed }} / {{ info.windows.length }} 餐</b>
          </div>
          <p v-if="!info.windows.length" class="hint">还没有用餐时段。可以在饮食计划或时间表中添加。</p>
          <div v-for="w in info.windows" :key="w.start" class="line meal">
            <b>{{ time(w.start) }}–{{ time(w.end) }}</b>
            <span>{{ w.eaten ? '已记录' : w.skipped ? '已跳过' : now < w.start ? '待用餐' : now < w.end ? '用餐中' : '未记录' }}</span>
            <button v-if="!w.eaten && w.end <= now" type="button" :disabled="limited"
              @click="act(w.skipped ? 'undo' : 'skip', String(w.start))">{{ w.skipped ? '撤销' : '标记跳过' }}</button>
          </div>
          <p v-if="nextMeal" class="hint">下次用餐　{{ nextMeal.date || '' }} {{ nextMeal.start }}–{{ nextMeal.end }}</p>
        </template>
        <template v-else>
          <div class="line">
            <h3>今天的变化<HelpTip label="今天的变化" topic="health" /></h3><b>{{ points(info.change) }} 分</b>
          </div>
          <div class="line factor"><b>昨晚睡眠</b><span>{{ sleepNames[info.sleep] || '还没记录' }}</span><small>{{ points(info.sleepPoints) }}</small></div>
          <div class="sheet-segments" role="group" aria-label="昨晚睡得怎么样">
            <button v-for="(name,key) in sleepNames" :key="key" type="button" :disabled="limited"
              :aria-pressed="info.sleep === key" @click="act('sleep', info.sleep === key ? '' : key)">{{ name }}</button>
          </div>
          <button type="button" class="line factor" @click="tab = 'fullness'">
            <b>饮食 ›</b><span>{{ info.windows.length ? completed + '/' + info.windows.length + ' 餐 · ' : '' }}{{ info.satiety }}</span>
            <small>{{ points(info.foodPoints) }}</small>
          </button>
          <div class="line factor"><b>运动</b><span>{{ info.skippedWorkout ? '已跳过' : info.workoutMinutes + ' 分钟' }}{{ info.metWorkout ? ' · 达标' : '' }}</span><small>{{ points(info.workoutPoints) }}</small></div>
          <button v-if="info.plannedWorkout && !info.workoutMinutes && !info.metWorkout" type="button" class="skip" :disabled="limited"
            @click="act('skipWorkout', info.skippedWorkout ? 'no' : 'yes')">{{ info.skippedWorkout ? '撤销跳过' : '今天跳过运动计划' }}</button>
        </template>
      </template>
    </template>
    <template #footer>
      <template v-if="dev && tab === 'preview'">
        <button v-if="preview" type="button" class="sheet-button" @click="showPreview(null)">退出预览</button>
        <button type="button" class="sheet-button primary" @click="showPreview(demo)">应用预览</button>
      </template>
      <button v-else-if="preview" type="button" class="sheet-button primary" @click="showPreview(null)">退出预览</button>
      <template v-else-if="food">
        <button type="button" class="sheet-button" @click="openMeal('virtual')">喂食小食</button>
        <button type="button" class="sheet-button primary" @click="openMeal('review')">记录饮食</button>
      </template>
      <button v-else type="button" class="sheet-button primary" @click="sheet.close()">知道了</button>
    </template>
  </HealthSheet>
</template>

<style scoped>
.care-sheet { --sheet-compact: min(86dvh, 640px); text-align: left; }
.care-sheet h3, .care-sheet p { margin: 0; }
.care-sheet h3 { font-size: 17px; }
.care-sheet .sheet-button { flex: 1; }
.care-sheet button:focus-visible { outline: 2px solid var(--sheet-action); outline-offset: -2px; }
.portrait { display: grid; grid-template-columns: 53% 1fr; align-items: center; min-height: 140px; background: var(--sheet-wash); border-radius: 22px 22px 22px 6px; padding: 9px 16px 9px 0; }
.portrait img { width: 100%; transform: scale(1.13); }
.portrait h3 { font-size: 16px; }
.portrait strong { color: var(--accent); font-size: 32px; font-weight: 800; }
.portrait span, .portrait p { font-size: 13px; color: var(--sheet-subtle); }
.portrait progress { display: block; margin: 3px 0 8px; width: 100%; height: 8px; border: none; border-radius: 9px; overflow: hidden; background: var(--theme-track, #d1ddc9); accent-color: var(--accent); }
progress::-webkit-progress-bar { background: var(--theme-track, #d1ddc9); }
progress::-webkit-progress-value { background: var(--accent); border-radius: 9px; }
.care-sheet .advice, .care-sheet .hint, .problem { padding: 9px 2px; color: var(--sheet-subtle); font-size: 13px; line-height: 1.6; }
.care-sheet .advice { font-size: 14px; }
.line { display: flex; align-items: center; justify-content: space-between; gap: 8px; width: 100%; min-height: 44px; padding: 0 2px; font-size: 14px; background: transparent; color: var(--sheet-ink); font-variant-numeric: tabular-nums; }
.factor, .meal { border-top: 1px solid var(--sheet-line); }
.factor span { margin-left: auto; color: var(--sheet-subtle); }
.factor small { min-width: 26px; text-align: right; font-size: 14px; font-weight: 750; }
.meal button, .skip, .problem button { background: transparent; color: var(--sheet-action); font-size: 13px; min-height: 44px; font-weight: 700; }
.care-sheet .sheet-segments { margin-bottom: 10px; }
.adjust { display: grid; grid-template-columns: 54px 1fr 32px; align-items: center; gap: 8px; min-height: 50px; font-size: 14px; }
.adjust input { width: 100%; accent-color: var(--sheet-action); }
.demo-pet { width: 100%; height: 160px; }
</style>
