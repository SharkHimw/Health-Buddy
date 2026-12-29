<script setup>
import { computed, inject, reactive, ref, watch } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import { formatNumber, useHealthLog } from '../../../data/healthLog.js'
import { growthProgress } from '../../../data/growth.js'
import { petAppearanceKey } from '../../../data/pets.js'
import { petHealthKey } from '../../../data/petHealth.js'
import { growthTrend, mealTrend, shiftPeriod, workoutTrend } from '../../../data/recordTrends.js'
import TrendChart from './TrendChart.vue'

const props = defineProps({ date: { type: String, required: true }, diary: Object, growthError: Boolean })
const emit = defineEmits(['navigate', 'month', 'details', 'retry'])
const topic = defineModel('topic', { type: String, required: true })
const growth = computed(() => topic.value === 'growth')
const meals = computed(() => topic.value === 'meal')
const subject = computed(() => meals.value ? '饮食' : '运动')
const log = useHealthLog()
const pet = inject(petAppearanceKey)
const care = inject(petHealthKey, null)
const history = ref([])
const historyError = ref(false)
const retryHistory = ref(0)
watch([growth, () => care?.report.value?.status, () => props.diary, retryHistory], async ([show], _, cleanup) => {
  if (!care || !show) return
  let cancelled = false
  cleanup(() => { cancelled = true })
  historyError.value = false
  try {
    const rows = await care.history()
    if (!Array.isArray(rows)) throw new Error()
    if (!cancelled) history.value = rows
  } catch {
    if (!cancelled) historyError.value = true
  }
}, { immediate: true })

const workoutMetrics = {
  minutes: { label: '运动时长', unit: '分钟' },
  distance: { label: '运动里程', unit: '公里' },
  count: { label: '运动次数', unit: '次' },
}
const mealMetrics = {
  count: { label: '饮食记录', unit: '次' },
  calories: { label: '估算热量', unit: '千卡' },
  shared: { label: '分享给宠物', unit: '次' },
}
const metrics = computed(() => meals.value ? mealMetrics : workoutMetrics)
const activeMetrics = reactive({ workout: 'minutes', meal: 'count' })
const metric = computed(() => growth.value ? 'total' : activeMetrics[topic.value])
const year = computed(() => props.date.length === 4)
const periodLabel = computed(() => year.value ? props.date + '年'
  : props.date.slice(0, 4) + '年' + Number(props.date.slice(-2)) + '月')
const title = computed(() => growth.value ? '累计成长值 · 点'
  : (year.value ? '每月' : '每日') + metrics.value[metric.value].label + ' · ' + metrics.value[metric.value].unit)
const failed = computed(() => growth.value ? props.growthError : !!log.loadError.value)
const loading = computed(() => growth.value ? !props.diary : log.loading.value)
const trend = computed(() => {
  if (meals.value) return mealTrend(props.date, log.today.value, log.entries.value)
  if (!growth.value) return workoutTrend(props.date, log.today.value, log.entries.value)
  return props.diary ? growthTrend(props.date, props.diary, history.value) : null
})
const index = ref(null)
watch([() => props.date, topic], () => { index.value = null })
const selected = computed({
  get() {
    const points = trend.value?.points ?? []
    if (index.value != null && points[index.value] && !points[index.value].future
      && (!growth.value || points[index.value].total != null)) return index.value
    return points.findLastIndex(p => growth.value ? p.total != null : p.count > 0)
  },
  set(value) { index.value = value },
})
const point = computed(() => trend.value?.points[selected.value])
const age = computed(() => growthProgress(point.value?.total))
const empty = computed(() => {
  if (growth.value && !point.value) return '这段时间还没有成长记录'
  if (!growth.value && !trend.value.count) return '这段时间还没有' + subject.value + '记录'
  if (!growth.value && trend.value[metric.value] == null) return meals.value ? '这些餐次还没有填写热量' : '这段时间的运动没有记录里程'
  return ''
})
const detailDate = computed(() => year.value ? point.value.label : Number(props.date.slice(-2)) + '月' + point.value.label)
function valueText(value, unit) {
  return value == null ? '未记录' : formatNumber(value) + ' ' + unit
}
function summaryValue(value) {
  if (value == null) return '—'
  return value >= 100000 ? formatNumber(value / 10000) + '万' : formatNumber(value)
}
const mealCalories = computed(() => point.value?.calories == null
  ? '热量未填' : '约 ' + valueText(point.value.calories, '千卡'))
function together(date) {
  return 1 + (Date.parse(date) - Date.parse(props.diary.adopted)) / 86400000
}
</script>

<template>
  <div class="trend-body">
    <header>
      <div class="tabs" role="group" aria-label="统计内容">
        <button type="button" :aria-pressed="topic === 'workout'" @click="topic = 'workout'">运动趋势</button>
        <button type="button" :aria-pressed="meals" @click="topic = 'meal'">饮食趋势</button>
        <button type="button" :aria-pressed="growth" @click="topic = 'growth'">宠物成长</button>
      </div>
      <div class="date-nav">
        <button type="button" :aria-label="year ? '上一年' : '上个月'" @click="emit('navigate', shiftPeriod(date, -1))">‹</button>
        <span aria-live="polite">{{ periodLabel }}</span>
        <button type="button" :aria-label="year ? '下一年' : '下个月'" :disabled="date >= log.today.value.slice(0, date.length)"
          @click="emit('navigate', shiftPeriod(date, 1))">›</button>
      </div>
    </header>
    <div v-if="failed" class="placeholder" role="alert">
      {{ growth ? '成长' : subject }}记录暂时无法同步
      <button type="button" @click="growth ? emit('retry') : log.refresh()">重新加载</button>
    </div>
    <div v-else-if="loading" class="placeholder" role="status">正在读取记录…</div>
    <template v-else>
      <div v-if="!growth" class="summary" role="group" :aria-label="subject + '指标'">
        <button v-for="(item, key) in metrics" :key="key" type="button" :aria-pressed="metric === key" @click="activeMetrics[topic] = key">
          <span><b :class="{ compact: summaryValue(trend[key]).length > 4 }">{{ summaryValue(trend[key]) }}</b> {{ key === 'minutes' ? '分' : item.unit }}</span>
          {{ item.label }}
        </button>
      </div>
      <button v-else-if="point" class="pet" type="button" aria-haspopup="dialog" @click="emit('details')">
        <PetImage pose="avatar" :stage="age.stage" alt="" />
        <span><strong>{{ pet.name }}</strong>{{ point.label }} · Lv.{{ age.level }} · {{ age.stageLabel }}</span>
        <span><strong>+{{ formatNumber(trend.gained) }} <small>点</small></strong>本期新增</span>
      </button>
      <div v-if="empty" class="placeholder" role="status">
        <PetImage pose="awake" alt="" />{{ empty }}
      </div>
      <template v-else>
        <div class="chart-heading">
          <span>{{ title }}</span>
          <button v-if="year" type="button" @click="emit('month', point.date)">查看该月 ›</button>
        </div>
        <TrendChart v-model="selected" :title="title" :metric="metric" :points="trend.points" />
        <div class="readout" aria-live="polite">
          <div class="values">
            <b>{{ detailDate }}</b>
            <template v-if="growth">
              <b>累计 {{ formatNumber(point.total) }} 点</b>
              <span>新增 {{ point.activity + point.bonus }} 点</span>
            </template>
            <template v-else-if="meals">
              <b v-if="!point.count">暂无饮食记录</b>
              <template v-else>
                <b v-if="metric === 'calories'">{{ mealCalories }}</b>
                <b v-else>{{ metric === 'shared' ? '分享' : '记录' }} {{ point[metric] }} 次</b>
                <span v-if="metric === 'count'">{{ mealCalories }}</span>
                <span v-else>记录 {{ point.count }} 次</span>
              </template>
            </template>
            <template v-else>
              <b>{{ valueText(point[metric], metrics[metric].unit) }}</b>
              <span>{{ metric === 'minutes' ? valueText(point.distance, '公里') : valueText(point.minutes, '分钟') }}</span>
            </template>
          </div>
          <div v-if="meals && point.count && (year || metric !== 'shared' || point.missing)" class="notes">
            <span v-if="year">共记录 {{ point.days }} 天</span>
            <span v-if="metric !== 'shared'">分享给宠物 {{ point.shared }} 次</span>
            <span v-if="point.missing">{{ point.missing }} 次未填热量</span>
          </div>
          <div v-if="growth" class="notes">
            <span v-if="point.sick && (year || !point.events.length)">{{ year ? point.sick + ' 天养病，暂停成长' : '当天养病，暂停成长' }}</span>
            <span v-if="!point.sick || year">运动 +{{ point.activity }} · 奖励 +{{ point.bonus }}</span>
          </div>
          <template v-if="growth">
            <div v-for="event in point.events" :key="event.date + event.type" class="event">
              <PetImage v-if="['heart', 'star'].includes(event.type)" :stage="growthProgress(event.total).stage" pose="awake" alt="" />
              <i v-else :class="event.type" />
              <div>
                <b>{{ event.date.slice(5).replace('-', '/') }} · {{ event.label }}</b>
                <div v-if="['heart', 'star'].includes(event.type)">
                  <span v-if="diary.adopted && event.date >= diary.adopted">相伴第 {{ together(event.date) }} 天 · </span>累计 {{ event.total }} 点
                </div>
              </div>
            </div>
          </template>
        </div>
        <div v-if="metric === 'distance' && trend.missing" class="hint">{{ trend.missing }} 次运动未记录里程，合计仅含已记录部分</div>
        <div v-if="metric === 'calories' && (trend.missing || trend.calories >= 100000)" class="hint">
          {{ trend.count - trend.missing }} 次有热量估算，合计约 {{ formatNumber(trend.calories) }} 千卡
        </div>
        <button v-if="growth && historyError" class="hint" type="button" @click="retryHistory++">健康标记加载失败，点击重试</button>
      </template>
    </template>
  </div>
</template>

<style scoped>
.trend-body { font-size: 12px; color: var(--muted); font-variant-numeric: tabular-nums; }
button { padding: 0; background: transparent; color: inherit; font: inherit; }
header, .tabs, .date-nav, .chart-heading, .values, .pet, .notes, .event { display: flex; align-items: center; justify-content: space-between; }
header { border-bottom: 1px solid var(--theme-line, #d3dfca); margin-top: -6px; }
.tabs { gap: clamp(8px, 2.6cqi, 12px); }
.tabs button { font-weight: 750; font-size: clamp(12px, 3.35cqi, 14px); height: 40px; border-radius: 0; border-bottom: 3px solid transparent; white-space: nowrap; }
.tabs [aria-pressed=true] { color: var(--record-green); border-color: currentColor; }
.date-nav { font-size: clamp(11px, 3.2cqi, 13px); white-space: nowrap; }
.date-nav button { width: clamp(24px, 7cqi, 32px); height: 38px; font-size: 22px; color: var(--record-green); }
.date-nav button:disabled { opacity: .28; }
.summary { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); margin: 13px 0 8px; }
.summary button { display: flex; flex-direction: column; align-items: center; justify-content: flex-end; gap: 4px; padding: 3px 0; font-weight: 650; border-radius: 0; }
.summary button + button { border-left: 1px solid var(--theme-line, #d3dfca); }
.summary span { color: var(--ink); font-size: 11px; }
.summary b { font-size: clamp(18px, 5.9cqi, 26px); line-height: 1.2; letter-spacing: -.04em; }
.summary b.compact { font-size: clamp(14px, 4cqi, 18px); }
.summary [aria-pressed=true], .summary [aria-pressed=true] span { color: var(--record-green); }
.pet { width: 100%; gap: 10px; margin: 14px 0 8px; text-align: left; }
.pet img { width: 48px; height: 48px; object-fit: contain; background: var(--theme-soft, #dbe7cd); border-radius: 50%; }
.pet span:nth-child(2) { flex: 1; min-width: 0; }
.pet strong { display: block; margin-bottom: 3px; font-size: 17px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: var(--ink); }
.pet span:last-child { text-align: right; }
.pet span:last-child strong { color: var(--record-green); font-size: 24px; }
small { font-size: 12px; }
.chart-heading { min-height: 31px; }
.chart-heading button, .placeholder button { color: var(--record-green); font-weight: 750; min-height: 32px; }
.readout { margin-top: 9px; padding: 10px; background: #ffffffad; border-radius: 11px; }
.values { gap: 5px; flex-wrap: wrap; color: var(--ink); font-size: 13px; }
.values span { font-size: 12px; color: var(--muted); }
.notes { flex-wrap: wrap; margin-top: 4px; }
.event { justify-content: flex-start; gap: 8px; border-top: 1px solid var(--record-border); padding-top: 7px; margin-top: 7px; }
.event img { width: 44px; height: 42px; object-fit: contain; }
.event b { color: var(--ink); }
.event i { width: 9px; height: 9px; border-radius: 50%; background: #80b45c; }
.event .sick { background: #de783d; }
.event .recovering { background: #b29437; }
.hint { display: block; margin: 6px auto 0; text-align: center; }
.placeholder { display: grid; min-height: 195px; place-content: center; justify-items: center; gap: 12px; font-size: 14px; }
.placeholder img { width: 90px; height: 80px; object-fit: contain; }
@container (max-width: 370px) {
  header { flex-wrap: wrap; }
  .tabs { width: 100%; justify-content: space-around; }
  .date-nav { width: 100%; justify-content: center; gap: 10px; font-size: 13px; }
  .summary b { font-size: 17px; }
  .pet { gap: 6px; font-size: 11px; }
  .pet img { width: 40px; height: 40px; }
  .pet span:last-child strong { font-size: 20px; }
  .values, .values span { font-size: 11px; }
}
</style>
