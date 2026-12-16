<script setup>
import { computed, inject, ref } from 'vue'
import PetImage from '../shared/PetImage.vue'
import { petAppearanceKey } from '../../data/pets.js'
import { growthProgress } from '../../data/growth.js'
import HealthSheet from '../shared/HealthSheet.vue'
import sportIcon from '../../assets/sport.svg'
import foodIcon from '../../assets/food.svg'
import { formatDateTime, formatDuration, formatNumber, useHealthLog } from '../../data/healthLog.js'

const emit = defineEmits(['notice', 'settled'])
const pet = inject(petAppearanceKey)
const award = ref(null)
const progress = computed(() => growthProgress(award.value?.total))
const evolved = computed(() => award.value && award.value.stage !== award.value.previousStage)
const log = useHealthLog()
const sheet = ref(null)
const mode = ref('history')
const filter = ref('all')
const selection = ref(null)
const pending = ref(null)
const deleting = ref(false)
const busy = ref(false)
const error = ref('')
const filters = { all: '全部', workout: '运动', meal: '饮食' }
const filtered = computed(() => log.entries.value.filter(entry => filter.value === 'all' || entry.kind === filter.value))
const selected = computed(() => log.entries.value.find(entry =>
  entry.kind === selection.value?.kind && entry.id === selection.value.id))
const workout = computed(() => mode.value === 'summary'
  ? pending.value
  : selected.value?.kind === 'workout' ? selected.value : null)
const title = computed(() => {
  if (award.value) return evolved.value ? '成长纪念' : '运动已保存'
  if (mode.value === 'summary') return '运动结算'
  if (!selected.value) return '历史记录'
  return selected.value.kind === 'workout' ? '运动详情' : '饮食详情'
})

function openHistory(initialFilter = 'all') {
  error.value = ''
  mode.value = 'history'
  filter.value = initialFilter
  selection.value = null
  deleting.value = false
  sheet.value.show()
  log.refresh()
}

function openSummary(summary) {
  error.value = ''
  mode.value = 'summary'
  selection.value = null
  deleting.value = false
  pending.value = summary
  sheet.value.show()
}

function selectEntry(entry) {
  error.value = ''
  selection.value = { id: entry.id, kind: entry.kind }
  deleting.value = false
  sheet.value.focusTitle()
}

function backToHistory() {
  error.value = ''
  selection.value = null
  deleting.value = false
  sheet.value.focusTitle()
}

async function saveWorkout() {
  if (!pending.value?.elapsedSeconds || busy.value) return
  busy.value = true
  error.value = ''
  try {
    const saved = await log.saveWorkout(pending.value)
    award.value = saved?.growth ?? null
    emit('settled', award.value)
    if (award.value) sheet.value.focusTitle()
    else {
      sheet.value.close()
      emit('notice', '运动记录已保存')
    }
  } catch (failure) {
    error.value = '保存未确认，重试不会重复添加。' + failure.message
  } finally {
    busy.value = false
  }
}

async function removeEntry() {
  if (!selected.value || busy.value) return
  busy.value = true
  error.value = ''
  try {
    const { id, kind } = selected.value
    await log.deleteEntry(id, kind)
    if (kind === 'workout') emit('settled')
    backToHistory()
  } catch (failure) {
    error.value = failure.message
  } finally {
    busy.value = false
  }
}

defineExpose({ openHistory, openSummary })
</script>

<template>
  <HealthSheet
    ref="sheet"
    :title="title"
    :dismissible="Boolean(award)"
    :subtitle="!award && mode === 'summary' ? '确认本次运动后保存到历史记录' : ''"
    :can-go-back="Boolean(selected)"
    :busy="busy"
    @back="backToHistory"
    @closed="award = null; pending = null; error = ''"
  >
    <section v-if="award && workout" class="receipt" role="status">
      <div v-if="evolved" class="evolution">
        <PetImage class="before" :stage="award.previousStage" pose="awake" alt="" />
        <PetImage class="after" :stage="award.stage" :pose="pet.species === 'GOOSE' ? 'runinschool' : 'awake'" alt="" />
        <span aria-hidden="true">✦</span><span aria-hidden="true">✦</span>
      </div>
      <h3 v-if="evolved">{{ pet.name }}长大啦！已进入{{ progress.stageLabel }}</h3>
      <p v-if="evolved && pet.species === 'GOOSE'">新动作已经收进成长图鉴。</p>
      <p>{{ workout.label }} · {{ formatDuration(workout.elapsedSeconds) }} · 已保存</p>
      <strong v-if="award.paused">小鹅正在养病，本次运动不计成长值</strong>
      <template v-else>
        <strong>+{{ award.activity + award.bonus }} 成长值</strong>
        <p>运动陪伴 +{{ award.activity }}　每日奖励 +{{ award.bonus }}</p>
        <p v-if="award.dayPoints >= 30">当天成长值已满，运动记录照常保存。</p>
        <p v-else-if="!award.activity && !award.bonus">按当天累计时长结算，不足一分钟的部分会保留。</p>
      </template>
      <p>Lv.{{ award.level }} · {{ progress.stageLabel }} · 累计 {{ award.total }} 点</p>
    </section>
    <template v-else-if="workout">
      <section class="workout-ticket">
        <div class="workout-ticket-copy">
          <p>{{ mode === 'summary' ? '本次' + workout.label : workout.label }}</p>
          <strong>{{ formatDuration(workout.elapsedSeconds) }}</strong>
        </div>
        <img :src="sportIcon" alt="" />
      </section>
      <dl class="record-facts">
        <div>
          <dt>开始时间</dt>
          <dd>{{ formatDateTime(new Date(workout.startedAt)) }}</dd>
        </div>
        <div>
          <dt>来源</dt>
          <dd>浏览器计时</dd>
        </div>
        <div>
          <dt>运动里程</dt>
          <dd>{{ workout.distanceKm == null ? '未记录' : formatNumber(workout.distanceKm) + ' 公里' }}</dd>
        </div>
      </dl>
      <p v-if="mode === 'summary' && !workout.elapsedSeconds" class="sheet-hint">运动时长不足 1 秒。</p>
    </template>

    <template v-else-if="selected?.kind === 'meal'">
      <dl class="record-facts">
        <div><dt>确认时间</dt><dd>{{ formatDateTime(new Date(selected.at)) }}</dd></div>
        <div><dt>来源</dt><dd>{{ selected.source }}</dd></div>
        <div><dt>本餐估算热量</dt><dd>{{ selected.estimatedCalories == null ? '未提供' : '约 ' + formatNumber(selected.estimatedCalories) + ' 千卡' }}</dd></div>
        <div v-if="selected.sharedWithPet"><dt>同款虚拟餐</dt><dd>已分享</dd></div>
      </dl>
      <ul class="sheet-list meal-history-items">
        <li v-for="(item, index) in selected.items" :key="index"><strong>{{ item.name }}</strong><span>{{ item.portion }}</span></li>
      </ul>
    </template>

    <template v-else>
      <div class="sheet-segments" role="group" aria-label="记录类型">
        <button v-for="(label, value) in filters" :key="value" type="button" :aria-pressed="filter === value" @click="filter = value">{{ label }}</button>
      </div>
      <ul v-if="filtered.length" class="sheet-list">
        <li v-for="entry in filtered" :key="`${entry.kind}:${entry.id}`">
          <button type="button" class="sheet-row history-row" @click="selectEntry(entry)">
            <span class="sheet-row-icon"><img :src="entry.kind === 'workout' ? sportIcon : foodIcon" alt="" /></span>
            <span class="sheet-row-copy">
              <strong>{{ entry.kind === 'workout' ? entry.label : entry.source === '演示识别' ? '旧演示餐' : '饮食确认' }}</strong>
              <small>{{ formatDateTime(new Date(entry.at)) }}</small>
            </span>
            <span class="sheet-row-end">{{ entry.kind === 'workout' ? formatDuration(entry.elapsedSeconds) : entry.items.length + ' 种食物' }}</span>
          </button>
        </li>
      </ul>
      <p v-if="log.loadError.value" class="sheet-hint" role="alert">{{ log.loadError.value }} <button type="button" class="sheet-button" @click="log.refresh()">重试</button></p>
      <p v-else-if="log.loading.value" class="sheet-hint" role="status">正在读取记录…</p>
      <div v-else-if="!filtered.length" class="sheet-empty">
        <strong>{{ filter === 'all' ? '还没有记录' : '还没有' + filters[filter] + '记录' }}</strong>
        <p>{{ filter === 'workout' ? '完成一次运动后保存，记录会出现在这里。' : '运动或饮食确认后，记录会出现在这里。' }}</p>
      </div>
    </template>

    <p v-if="deleting" class="delete-note" role="status">删除后，相关统计和计划进度会更新。{{ selected?.kind === 'workout' ? '成长值和阶段也将重新计算。' : '' }}</p>
    <p v-if="error" class="delete-note" role="alert">{{ error }}</p>

    <template v-if="mode === 'summary' || selected" #footer>
      <button v-if="award" type="button" class="sheet-button primary finish" @click="sheet.close()">完成</button>
      <template v-else-if="mode === 'summary'">
        <button type="button" class="sheet-button" :disabled="busy" @click="sheet.close()">放弃本次</button>
        <button type="button" class="sheet-button primary" :disabled="busy || !pending?.elapsedSeconds" @click="saveWorkout">{{ busy ? '正在保存…' : '保存记录' }}</button>
      </template>
      <template v-else-if="deleting">
        <button type="button" class="sheet-button" :disabled="busy" @click="deleting = false; error = ''">取消</button>
        <button type="button" class="sheet-button danger" :disabled="busy" @click="removeEntry">{{ busy ? '正在删除…' : '确认删除' }}</button>
      </template>
      <template v-else>
        <button type="button" class="sheet-button danger" @click="deleting = true">删除记录</button>
      </template>
    </template>
  </HealthSheet>
</template>

<style scoped>
.receipt { text-align: center; line-height: 1.65; }
.receipt p { margin: 6px 0; font-size: 14px; color: var(--sheet-subtle); }
.receipt h3 { font-size: 20px; overflow-wrap: anywhere; }
.receipt strong { display: block; font-size: 26px; color: var(--sheet-action); }
.finish { width: 100%; }
.evolution { position: relative; display: grid; place-items: center; height: min(26dvh, 185px); background: radial-gradient(ellipse closest-side, #fff1bb, transparent); }
.evolution img { position: absolute; width: 100%; height: 95%; object-fit: contain; }
.before { opacity: 0; }
.evolution span { position: absolute; top: 15%; left: 19%; color: #d4972e; font-size: 26px; }
.evolution span:last-child { top: 52%; left: 77%; font-size: 18px; }
@media (prefers-reduced-motion: no-preference) {
  .before { animation: lift .9s both; }
  .after { animation: greet .68s .72s both; }
  .evolution span { animation: sparkle .85s .45s both; }
}
@keyframes lift { 0%, 50% { opacity: 1; transform: translateY(0); } 75% { opacity: 1; transform: translateY(-12px); } 100% { opacity: 0; } }
@keyframes greet { from { opacity: 0; transform: scale(.75); } 62% { transform: scale(1.04); } to { opacity: 1; transform: scale(1); } }
@keyframes sparkle { from { opacity: 0; transform: scale(.35); } 70% { transform: scale(1.35) rotate(25deg); } to { opacity: 1; } }
.workout-ticket {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  border: 1px solid #d9e5d6;
  border-radius: 16px 16px 16px 5px;
  background: #e5eedf;
}
.workout-ticket p { color: var(--sheet-action); font-size: 13px; font-weight: 700; }
.workout-ticket strong { display: block; margin-top: 4px; color: var(--sheet-ink); font-size: clamp(23px, 7vw, 30px); letter-spacing: -.025em; font-variant-numeric: tabular-nums; }
.workout-ticket img { width: 40px; padding: 6px; border-radius: 12px; background: #f8faf5; }
.record-facts { margin: 8px 0 0; }
.record-facts > div, .meal-history-items > li { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 3px 8px; padding: 9px 1px; font-size: 13px; }
.record-facts > div + div { border-top: 1px solid var(--sheet-line); }
.record-facts dt, .meal-history-items span { color: var(--sheet-subtle); }
.record-facts dd { margin: 0; font-weight: 700; }
.meal-history-items { margin-top: 9px; border-top: 1px solid var(--sheet-line); }
.delete-note { margin-top: 11px; padding: 8px 10px; border-radius: 10px; color: #87382e; background: #fae9e5; font-size: 12px; }
</style>
