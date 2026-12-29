<script setup>
import { computed, defineAsyncComponent, inject, onMounted, onUnmounted, ref, watchEffect } from 'vue'
import RecordClassActivity from './RecordClassActivity.vue'
import PetImage from '../../../components/shared/PetImage.vue'
import foodIcon from '../../../assets/food.svg'
import { petAppearanceKey } from '../../../data/pets.js'
import { stepCounterKey } from '../../../data/steps.js'
import { formatNumber, useHealthLog } from '../../../data/healthLog.js'
import { weeklyGain } from '../../../data/recordTrends.js'

const RecordTrend = defineAsyncComponent(() => import('./RecordTrend.vue'))
const props = defineProps({ autoplay: Boolean, diary: Object, growthError: Boolean })
const emit = defineEmits(['campus', 'steps', 'meals', 'growth', 'retry-growth'])
const log = useHealthLog()
const pet = inject(petAppearanceKey)
const steps = inject(stepCounterKey)
const countToday = computed(() => steps.history.value.at(-1).count)
const latestMeal = computed(() => log.mealsToday.value.at(-1))
const mealTime = new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const slides = ['运动统计', '今日步数与饮食', '宠物成长']
const page = ref(0)
const periods = { week: '周', month: '月', year: '年' }
const period = ref('week')
const topics = ['workout', 'meal', 'growth']
const topic = ref('workout')
const cursor = ref('')
const date = computed(() => (cursor.value || log.today.value).slice(0, period.value === 'year' ? 4 : 7))
const content = ref(null)
let sizes

function switchPeriod(next, month) {
  if (period.value === next) return
  if (period.value === 'week') topic.value = topics[page.value]
  if (next === 'week') goTo(topics.indexOf(topic.value))
  cursor.value = month ?? (next === 'year' ? cursor.value.slice(0, 4) : '')
  period.value = next
}

const direction = ref('forward')
const panel = ref(null)
const visible = ref(false)
const interacting = ref(false)
let observer
let pointer

function goTo(index) {
  direction.value = index < page.value ? 'backward' : 'forward'
  page.value = (index + slides.length) % slides.length
}

function startSwipe(event) {
  if (!event.isPrimary || event.button !== 0) return
  pointer = { x: event.clientX, y: event.clientY }
  interacting.value = true
}

function moveSwipe(event) {
  if (!pointer || !event.isPrimary) return
  const dx = Math.abs(event.clientX - pointer.x)
  if (dx > 8 && dx > Math.abs(event.clientY - pointer.y)) {
    event.currentTarget.setPointerCapture(event.pointerId)
  }
}

function endSwipe(event) {
  if (!pointer || !event.isPrimary) return
  const dx = event.clientX - pointer.x
  if (event.type === 'pointerup' && Math.abs(dx) > 35 && Math.abs(dx) > Math.abs(event.clientY - pointer.y)) {
    goTo(page.value + (dx < 0 ? 1 : -1))
  }
  pointer = null
  interacting.value = false
}

onMounted(() => {
  observer = new IntersectionObserver(([entry]) => { visible.value = entry.intersectionRatio >= 0.5 }, { threshold: 0.5 })
  observer.observe(panel.value)
  let last = 0
  sizes = new ResizeObserver(([entry]) => {
    const height = entry.contentRect.height
    if (height && last && last !== height && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
      const frame = content.value.parentElement
      frame.getAnimations().forEach(animation => animation.cancel())
      frame.animate([{ height: last + 'px' }, { height: height + 'px' }], { duration: 260, easing: 'ease-out' })
    }
    last = height
  })
  sizes.observe(content.value)
})
onUnmounted(() => { observer?.disconnect(); sizes?.disconnect() })

watchEffect(cleanup => {
  if (period.value !== 'week' || !visible.value || !props.autoplay || interacting.value) return
  const next = page.value + 1
  const timer = setInterval(() => {
    if (document.hidden || document.querySelector('dialog[open]') || panel.value.matches(':focus-visible, :has(:focus-visible)')) return
    goTo(next)
  }, 6000)
  cleanup(() => clearInterval(timer))
})

const goal = log.weeklyGoal
const metrics = computed(() => {
  const { distance, count, streak } = log.statistics('week')
  return [
    { label: '运动里程', value: distance === null ? '未记录' : formatNumber(distance), unit: distance === null ? '' : '公里', empty: distance === null },
    { label: '运动次数', value: count, unit: '次' },
    { label: '连续打卡', value: streak, unit: '天' },
  ]
})
</script>

<template>
  <section class="record-stats" aria-labelledby="record-stats-title">
    <header class="section-heading">
      <h2 id="record-stats-title">统计</h2>
      <div class="period" role="group" aria-label="统计时段">
        <button v-for="(label, key) in periods" :key="key" type="button"
          :aria-pressed="period === key" @click="switchPeriod(key)">{{ label }}</button>
      </div>
    </header>

    <div class="frame">
      <div ref="content">
        <div v-show="period === 'week'" ref="panel" class="stats-card carousel" role="group" aria-roledescription="轮播" :aria-label="slides[page]"
          tabindex="0" @keydown.left.prevent="goTo(page - 1)" @keydown.right.prevent="goTo(page + 1)"
          @pointerdown="startSwipe" @pointermove="moveSwipe" @pointerup="endSwipe" @pointercancel="endSwipe"
          @pointerleave="endSwipe" @dragstart.prevent>
          <Transition :name="direction">
            <div :key="page" class="slide">
              <template v-if="page === 0">
                <dl class="metrics">
                  <div v-for="metric in metrics" :key="metric.label" class="metric">
                    <dt>{{ metric.label }}</dt>
                    <dd><strong :class="{ 'missing-metric': metric.empty }">{{ metric.value }}</strong> <span v-if="metric.unit">{{ metric.unit }}</span></dd>
                  </div>
                </dl>
                <div>
                  <div class="goal-label">
                    <span id="weekly-goal-label">{{ goal.label ?? '本周运动目标' }}</span>
                    <span><strong>{{ formatNumber(goal.completed) }} / {{ formatNumber(goal.target) }}</strong> <span class="goal-unit">{{ goal.unit }}</span></span>
                  </div>
                  <progress :value="Math.min(goal.completed, goal.target)" :max="goal.target" aria-labelledby="weekly-goal-label" />
                </div>
              </template>
              <div v-else-if="page === 1" class="daily-stats">
                <button type="button" aria-haspopup="dialog" @click="emit('steps')">
                  <span class="daily-title">
                    <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                      <path d="M4 13c-1-3-1-6 1-7 3-2 6 3 5 7l-.4 2-5 .8ZM5 18l4.6-.7.2 1.4c.4 3.6-4.1 4.2-4.6 1.1Zm9-9c-1-4 2-9 5-7 2 1 2 4 1 7l-.6 2.8-5-.8Zm.4 4.3 4.6.7-.2 1.8c-.5 3.1-5 2.5-4.6-1.1Z" />
                    </svg>
                    今日步数
                  </span>
                  <span class="daily-value">{{ countToday == null ? '—' : formatNumber(countToday) }} <small>步</small></span>
                  <span class="daily-note">{{ steps.enabled.value ? '近 7 天' : '自动计步已关闭' }} <span aria-hidden="true">›</span></span>
                </button>
                <button type="button" aria-haspopup="dialog" @click="emit('meals')">
                  <span class="daily-title"><img :src="foodIcon" alt="" />今日饮食</span>
                  <span class="daily-value">{{ log.mealsToday.value.length }} <small>次</small></span>
                  <span class="daily-note">{{ latestMeal ? '最近 ' + mealTime.format(new Date(latestMeal.at)) : '饮食记录' }} <span aria-hidden="true">›</span></span>
                </button>
              </div>
              <button v-else type="button" class="pet-growth" aria-haspopup="dialog" @click="emit('growth')">
                <span class="pet-heading">
                  <PetImage pose="avatar" alt="" />
                  <strong>{{ pet.name }}</strong>
                  <span>Lv.{{ pet.level }} · {{ pet.stageLabel }}</span>
                  <span aria-hidden="true">›</span>
                </span>
                <span class="goal-label">
                  <span v-if="diary && !growthError">本周 +{{ weeklyGain(diary) }} 点</span>
                  <span v-else>成长 {{ formatNumber(pet.total) }} 点</span>
                  <span class="goal-unit">距{{ pet.nextLabel }}还差 {{ pet.remaining }} 点</span>
                </span>
                <progress :value="pet.earned" :max="pet.required" aria-label="宠物成长进度" />
              </button>
            </div>
          </Transition>
        </div>

        <div v-if="period === 'week'" class="slide-controls" role="group" aria-label="统计卡片">
          <button v-for="(label, index) in slides" :key="label" type="button" :aria-label="label"
            :aria-pressed="page === index" @click="goTo(index)"><span /></button>
        </div>
        <div v-else class="stats-card trend" :class="period">
          <RecordTrend v-model:topic="topic" :date="date" :diary="diary" :growth-error="growthError"
            @navigate="cursor = $event" @month="switchPeriod('month', $event)"
            @retry="emit('retry-growth')" @details="emit('growth')" />
        </div>
      </div>
    </div>
    <RecordClassActivity class="stats-card" @enter="emit('campus')" />
  </section>
</template>

<style scoped>
.section-heading {
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  margin: 0 4px 10px;
}
.period { display: flex; padding: 3px; border-radius: 99px; background: var(--theme-soft, #dce6d4); }
.period button { width: 44px; height: 32px; padding: 0; border-radius: 99px; background: transparent; font-size: 14px; font-weight: 750; }
.period [aria-pressed=true] { background: white; color: var(--record-green); box-shadow: 0 2px 5px #29352612; }
.slide-controls { display: flex; align-items: center; justify-content: center; }
.slide-controls button { display: grid; place-items: center; width: 26px; height: 36px; padding: 0; background: transparent; border-radius: 8px; }
.slide-controls span { width: 7px; height: 7px; border-radius: 6px; background: var(--theme-outline, #b0c2a6); }
.slide-controls [aria-pressed=true] span { width: 19px; background: var(--record-green); }

.section-heading h2 { margin: 0; color: var(--ink); font-family: inherit; font-size: 21px; font-weight: 850; line-height: 1.25; }
.metric .missing-metric { color: var(--muted); font-size: 15px; }

.stats-card {
  padding: 14px clamp(9px, 3.4cqi, 16px) 15px;
  border: 1px solid white;
  border-radius: 18px;
  background: linear-gradient(125deg, var(--theme-wash, #edf2e7), var(--record-tint));
  box-shadow: var(--record-shadow);
}
.frame { overflow: clip; overflow-clip-margin: 6px; }
.frame > div { display: flow-root; }
.trend { min-height: 350px; margin-bottom: 12px; }
.trend.year { min-height: 396px; }

.stats-card.carousel { display: grid; padding: 0; overflow: hidden; touch-action: pan-y pinch-zoom; user-select: none; }
.carousel:focus-visible { outline: 2px solid var(--record-green); outline-offset: 2px; }
.slide { grid-area: 1 / 1; display: flex; flex-direction: column; justify-content: space-between; min-width: 0; min-height: clamp(130px, 35cqi, 140px); padding: 14px clamp(9px, 3.4cqi, 16px) 15px; }
.slide button { padding: 0; background: transparent; text-align: start; border-radius: 10px; }
.daily-stats { flex: 1; display: grid; grid-template-columns: 1fr 1fr; }
.daily-stats button { display: grid; align-content: space-between; padding-inline-start: 3cqi; }
.daily-stats button + button { border-left: 1px solid var(--theme-line, #d2ddca); border-radius: 0; padding-inline-start: 6cqi; }
.daily-title { display: flex; align-items: center; gap: 6px; color: var(--muted); font-size: 14px; font-weight: 750; }
.daily-title :is(img, svg) { width: 18px; height: 18px; }
.daily-value { font-size: clamp(22px, 6.5cqi, 28px); font-weight: 800; font-variant-numeric: tabular-nums; }
.daily-value small, .daily-note { font-size: 13px; }
.daily-note { color: var(--record-green); font-weight: 600; }
.pet-growth { display: flex; flex: 1; flex-direction: column; }
.pet-heading { display: flex; align-items: center; gap: 9px; min-width: 0; width: 100%; margin-bottom: auto; font-size: 13px; color: var(--muted); }
.pet-heading img { width: 44px; height: 44px; object-fit: contain; }
.pet-heading strong { flex: 1; min-width: 0; overflow: hidden; color: var(--ink); text-overflow: ellipsis; white-space: nowrap; font-size: 17px; }
.pet-heading span:last-child { font-size: 22px; }
.pet-growth .goal-label { width: 100%; }
.forward-leave-active, .backward-leave-active { pointer-events: none; }
@media (prefers-reduced-motion: no-preference) {
  .forward-enter-active, .forward-leave-active, .backward-enter-active, .backward-leave-active { transition: transform 360ms cubic-bezier(.22,.7,.26,1); }
  .forward-enter-from, .backward-leave-to { transform: translateX(100%); }
  .forward-leave-to, .backward-enter-from { transform: translateX(-100%); }
}
.metrics { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); margin: 0; }
.metric { display: flex; flex-direction: column; padding-inline: clamp(4px, 2cqi, 10px); }
.metric + .metric { border-inline-start: 1px solid var(--theme-line, #d2ddca); padding-inline-start: clamp(7px, 4cqi, 20px); }
.metric dt { order: 1; color: var(--muted); font-size: 12px; font-weight: 650; white-space: nowrap; }
.metric dd { margin: 0; font-size: 13px; font-weight: 750; white-space: nowrap; }
.metric strong { font-size: clamp(23px, 7cqi, 31px); line-height: 1.1; font-variant-numeric: tabular-nums; }

.goal-label { display: flex; align-items: baseline; justify-content: space-between; gap: 6px; margin-bottom: 7px; font-size: 13px; font-weight: 750; }
.goal-label strong { font-variant-numeric: tabular-nums; }
.goal-unit { color: var(--muted); font-weight: 600; }
progress { display: block; width: 100%; height: 12px; appearance: none; overflow: hidden; border: 0; border-radius: 99px; background: var(--theme-track, #d5ded0); }
progress::-webkit-progress-bar { background: var(--theme-track, #d5ded0); }
progress::-webkit-progress-value { border-radius: 99px; background: var(--theme-accent, #75a24e); }
progress::-moz-progress-bar { border-radius: 99px; background: var(--theme-accent, #75a24e); }
</style>
