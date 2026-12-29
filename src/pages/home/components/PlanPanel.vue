<script setup>
import { computed, nextTick, ref } from 'vue'
import editIcon from '../../../assets/edit.svg'
import sportIcon from '../../../assets/sport.svg'
import foodIcon from '../../../assets/food.svg'
import { formatDateTime, formatNumber, planPeriods, planTarget, useHealthLog } from '../../../data/healthLog.js'

const props = defineProps({ workouts: { type: Object, required: true }, nextMealWindow: Object })
const emit = defineEmits(['interact', 'action'])
const log = useHealthLog()
const plans = log.todayPlans
const activePlanId = ref('')
const planTabs = ref(null)
const checkingIn = ref(false)
const checkInError = ref('')
const { caloriesToday, workoutMinutesToday } = log
let drag = null

function scrollToCard(track, index) {
  track.scrollTo({ left: index * (track.scrollWidth - track.clientWidth) })
}

// 触屏和触控板使用原生滚动，鼠标拖动超过阈值后再接管指针。
function startDrag(event) {
  if (event.pointerType !== 'mouse' || event.button !== 0) return
  drag = { x: event.clientX, left: event.currentTarget.scrollLeft }
}

function moveDrag(event) {
  if (!drag || event.pointerType !== 'mouse' || !(event.buttons & 1)) return
  const track = event.currentTarget
  const delta = event.clientX - drag.x
  if (!track.hasPointerCapture(event.pointerId)) {
    if (Math.abs(delta) < 6) return
    track.setPointerCapture(event.pointerId)
    track.classList.add('dragging')
  }
  track.scrollLeft = drag.left - delta
}

function endDrag(event) {
  const track = event.currentTarget
  if (!drag || event.pointerType !== 'mouse') return
  const start = drag
  drag = null
  if (!track.classList.contains('dragging')) return
  const delta = start.x - event.clientX
  track.classList.remove('dragging')
  scrollToCard(track, Math.abs(delta) > 35 ? Number(delta > 0) : Number(start.left > track.clientWidth / 2))
}
const formatMealDate = new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric' }).format
const nextMealDate = computed(() => {
  const date = props.nextMealWindow?.date
  return date ? formatMealDate(new Date(date + 'T12:00:00')) : ''
})

const activePlan = computed(() => plans.value.find(plan => plan.id === activePlanId.value) ?? plans.value[0])
const activeType = computed(() => planTarget(activePlan.value?.type, activePlan.value?.metric))
const isWorkout = computed(() => ['exercise', 'walk', 'run'].includes(activePlan.value?.type))
const remaining = computed(() => Math.max(0, activePlan.value.total - activePlan.value.completed))

function selectPlan(id) {
  const plan = plans.value.find(plan => plan.id === id || plan.weekPlanId === id)
  if (!plan) return
  checkInError.value = ''
  activePlanId.value = plan.id
  nextTick(revealSelectedTab)
  emit('interact')
}

function revealSelectedTab() {
  const tabs = planTabs.value
  const selected = tabs?.querySelector('.selected')
  if (!selected) return
  const viewport = tabs.getBoundingClientRect()
  const button = selected.getBoundingClientRect()
  if (button.left < viewport.left) tabs.scrollLeft += button.left - viewport.left
  if (button.right > viewport.right) tabs.scrollLeft += button.right - viewport.right
}

function finishTabSlide(event) {
  if (event.propertyName === 'flex-basis' && event.target.classList.contains('selected')) revealSelectedTab()
}

async function completeTask(id) {
  if (checkingIn.value) return
  checkingIn.value = true
  checkInError.value = ''
  try {
    await log.checkIn(id)
  } catch (failure) {
    if (activePlan.value?.id === id) checkInError.value = failure.message
  } finally {
    checkingIn.value = false
  }
}

defineExpose({ selectPlan })
</script>

<template>
  <section class="plans" aria-label="今日任务">
    <div class="plan-toolbar">
      <div ref="planTabs" class="plan-tabs" role="group" aria-label="切换今日任务" @transitionend="finishTabSlide">
        <button
          v-for="(plan, index) in plans"
          :key="plan.id"
          type="button"
          :class="{ selected: activePlan?.id === plan.id }"
          :style="{ zIndex: activePlan?.id === plan.id ? plans.length + 1 : plans.length - index }"
          :aria-label="`任务 ${index + 1}，${plan.title}`"
          :aria-pressed="activePlan?.id === plan.id"
          @click="selectPlan(plan.id)"
        >
          <span class="plan-tab-label" aria-hidden="true"><span class="plan-tab-prefix">任务</span>{{ index + 1 }}</span>
          <svg class="plan-tab-shoulder" viewBox="0 0 28 44" preserveAspectRatio="none" aria-hidden="true">
            <path class="shoulder-fill" d="M0 .5C12 .5 14 7 18 19S23 41.5 28 41.5V44H0Z" />
            <path class="shoulder-edge" d="M0 .5C12 .5 14 7 18 19S23 41.5 28 41.5" />
          </svg>
        </button>
      </div>
      <button type="button" class="add-plan" @click="emit('action', 'add-today-plan', '增加今日任务')"><span aria-hidden="true">＋</span> 增加任务</button>
    </div>

    <article v-if="activePlan" class="plan-card folder-card">
      <div class="plan-heading">
        <div class="plan-heading-main">
          <h2>{{ activePlan.title }}</h2>
          <button type="button" class="icon-button edit-plan" aria-label="编辑当前任务" @click="emit('action', 'edit-plan', '编辑任务', activePlan)">
            <img :src="editIcon" alt="" />
          </button>
          <span v-if="isWorkout && activePlan.estimatedCalories !== null" class="exercise-estimate">
            已消耗 <b>{{ formatNumber(activePlan.estimatedCalories) }} 千卡</b>
          </span>
        </div>
        <strong>{{ formatNumber(activePlan.completed) }}/{{ formatNumber(activePlan.total) }} {{ activeType.unit }}</strong>
      </div>
      <progress :value="Math.min(activePlan.completed, activePlan.total)" :max="activePlan.total" :aria-label="activePlan.title" />
      <p>{{ activePlan.weekPlanId ? '来自周计划' : planPeriods[activePlan.period] }} · {{ activePlan.done ? '目标已完成' : '距目标还差 ' + formatNumber(remaining) + ' ' + activeType.unit }}</p>
      <p v-if="isWorkout" class="exercise-details">
        <span v-if="activePlan.startedAt"><strong>开始于</strong><time :datetime="activePlan.startedAt">{{ formatDateTime(new Date(activePlan.startedAt)) }}</time></span>
        <span>里程 {{ activePlan.distanceKm === null ? '未记录' : formatNumber(activePlan.distanceKm) + ' 公里' }}</span>
      </p>
      <button v-if="activePlan.type === 'general' && !activePlan.done" type="button" class="diet-record" :disabled="checkingIn" @click="completeTask(activePlan.id)">完成一项</button>
      <p v-if="checkInError" role="alert">{{ checkInError }}</p>
    </article>
    <article v-else-if="!log.loadError.value" class="plan-card"><p>{{ log.loading.value ? '正在读取今日任务…' : '今天还没有任务。' }}</p></article>
    <p v-if="log.loadError.value" class="plan-load-error" role="alert">{{ log.loadError.value }} <button type="button" class="diet-record" @click="log.refresh()">重试</button></p>

    <section
      class="summary-track" aria-label="今日概览，左右滑动查看饮食和运动" tabindex="0"
      @keydown.left.prevent="scrollToCard($event.currentTarget, 0)"
      @keydown.right.prevent="scrollToCard($event.currentTarget, 1)"
      @pointerdown="startDrag" @pointermove="moveDrag" @pointerup="endDrag"
      @pointercancel="endDrag" @lostpointercapture="endDrag"
    >
      <article class="plan-card summary-card" aria-label="今日饮食，第 1 张，共 2 张">
        <h2><img :src="foodIcon" alt="" draggable="false" />今日饮食</h2>
        <div class="diet-summary">
          <dl class="diet-item">
            <dt>今日估算热量</dt>
            <dd v-if="caloriesToday !== null">约 {{ formatNumber(caloriesToday) }} <span class="diet-unit">千卡</span></dd>
            <dd v-else class="diet-secondary">未记录</dd>
          </dl>
          <dl class="diet-item next-meal">
            <dt>下一次用餐时间<span v-if="nextMealDate" class="meal-date">{{ nextMealDate }}</span></dt>
            <dd v-if="nextMealWindow" class="meal-window-time">
              <time :datetime="nextMealWindow.start">{{ nextMealWindow.start }}</time>–<time :datetime="nextMealWindow.end">{{ nextMealWindow.end }}</time>
            </dd>
            <dd v-else class="diet-secondary">未安排</dd>
          </dl>
        </div>
      </article>
      <article class="plan-card summary-card" aria-label="今日运动，第 2 张，共 2 张">
        <h2><img :src="sportIcon" alt="" draggable="false" />今日运动
          
        </h2>
        <div class="diet-summary">
          <dl class="diet-item">
            <dt>已记录时长</dt>
            <dd>{{ formatNumber(workoutMinutesToday) }} <span class="diet-unit">分钟</span></dd>
          </dl>
          <button type="button" class="next-meal workout-window" aria-haspopup="dialog" @click="emit('action', 'schedule', '时间表')">
            <template v-if="workouts.next">
              <span>下一次{{ planTarget(workouts.next.type).label }}{{ workouts.tomorrow ? ' · 明天' : '' }}</span>
              <strong>{{ workouts.next.start }}–{{ workouts.next.end }}</strong>
            </template>
            <template v-else>
              <span>下一次运动</span>
              <strong>去安排 ›</strong>
            </template>
          </button>
          <p v-if="workouts.active" class="active-workout">
            当前时段 · {{ workouts.active.title }} {{ workouts.active.start }}–{{ workouts.active.end }}
          </p>
        </div>
      </article>
    </section>
  </section>

</template>

<style scoped>
.plans {
  --folder-surface: var(--theme-wash, #f2f5ed);
  --folder-border: var(--theme-line, #dbe4d6);
  --tab-overlap: 18px;
  --tab-seam: 3px;
  padding: 4px var(--page-inset) 0;
}

.plan-toolbar {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-end;
  gap: 8px;
  margin-bottom: calc(-1 * var(--tab-seam));
}

.plan-tabs {
  display: flex;
  flex: 1;
  align-items: flex-end;
  min-width: 0;
  height: 44px;
  overflow-x: auto;
  scrollbar-width: none;
}

.plan-toolbar button {
  min-height: 34px;
  padding: 5px 9px;
  color: var(--theme-text, #45583e);
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}

.plan-tabs button {
  --tab-surface: var(--theme-tint, #e1e9dd);
  --tab-shoulder: 18px;
  position: relative;
  isolation: isolate;
  flex: 0 0 60px;
  min-width: 0;
  margin-bottom: var(--tab-seam);
  padding-inline: var(--tab-overlap) var(--tab-shoulder);
  background: transparent;
  transition: flex-basis 240ms ease-out, min-height 240ms ease-out, margin-bottom 240ms ease-out;
}

.plan-tabs button::before {
  position: absolute;
  z-index: -1;
  inset: 0 calc(var(--tab-shoulder) - 1px) 0 0;
  border: 1px solid var(--folder-border);
  border-inline-end: 0;
  border-bottom: 0;
  border-radius: 15px 0 0 0;
  background: var(--tab-surface);
  content: '';
}

.plan-tab-shoulder {
  position: absolute;
  z-index: -1;
  inset: 0 0 0 auto;
  width: var(--tab-shoulder);
  height: 100%;
  pointer-events: none;
}

.shoulder-fill { fill: var(--tab-surface); }
.shoulder-edge {
  fill: none;
  stroke: var(--folder-border);
  vector-effect: non-scaling-stroke;
}

.plan-tabs button + button { margin-inline-start: calc(-1 * var(--tab-overlap)); }
.plan-tabs button.selected {
  --tab-surface: var(--folder-surface);
  --tab-shoulder: 27px;
  flex-basis: 108px;
  min-height: 44px;
  margin-bottom: 0;
  color: var(--ink);
}

.plan-tab-label { display: inline-flex; align-items: baseline; }
.plan-tab-prefix {
  max-inline-size: 0;
  overflow: hidden;
  opacity: 0;
  transition: max-inline-size 240ms ease-out, opacity 180ms ease-out;
}
.selected .plan-tab-prefix {
  max-inline-size: 2em;
  opacity: 1;
}

.plan-tabs button:focus-visible { outline: none; }
.plan-tabs button:focus-visible .plan-tab-label {
  border-radius: 2px;
  outline: 2px solid var(--deep-leaf);
  outline-offset: 3px;
}

.plan-toolbar .add-plan {
  flex: 0 0 auto;
  min-height: 31px;
  margin-bottom: calc(var(--tab-seam) + 6px);
  border: 1px solid var(--folder-border);
  border-radius: 999px;
  background: var(--theme-wash, #eaf1e4);
}
.plan-card { padding: 8px 16px 11px; border: 1px solid var(--folder-border); border-radius: 15px; background: linear-gradient(110deg, var(--folder-surface), var(--theme-tint, #eaf0e5)); box-shadow: 0 5px 12px #27382412; }
.folder-card {
  border-start-start-radius: 0;
  background: linear-gradient(180deg, var(--folder-surface) 3px, var(--theme-tint, #eaf0e5));
}

@media (prefers-reduced-motion: reduce) {
  .plan-tabs button,
  .plan-tab-prefix { transition: none; }
}
.plan-heading { display: flex; flex-wrap: wrap; align-items: center; gap: 2px 6px; }
.plan-heading-main { display: flex; align-items: center; gap: 2px; min-width: 0; }
.plan-heading h2 { min-width: 0; margin: 0; color: var(--ink); font: inherit; font-size: 17px; font-weight: 800; overflow-wrap: anywhere; }
.plan-heading .edit-plan { width: 36px; height: 36px; color: var(--muted); }
.edit-plan img { display: block; width: 15px; height: 15px; }
.plan-heading strong { flex: none; margin-left: auto; color: var(--deep-leaf); font-variant-numeric: tabular-nums; }
.plan-card progress { display: block; appearance: none; width: 100%; height: 7px; margin: 0 0 6px; overflow: hidden; border: 0; border-radius: 99px; background: var(--theme-track, #d7e0d2); }
.plan-card progress::-webkit-progress-bar { background: var(--theme-track, #d7e0d2); }
.plan-card progress::-webkit-progress-value { border-radius: 99px; background: var(--leaf); }
.plan-card progress::-moz-progress-bar { border-radius: 99px; background: var(--leaf); }
.plan-card p { color: var(--muted); font-size: 12px; }
.exercise-estimate {
  flex: none;
  padding: 3px 7px;
  border-radius: 8px;
  background: var(--theme-soft, #e1ebd9);
  color: var(--deep-leaf);
  font-size: 11px;
  white-space: nowrap;
}
.exercise-estimate b { font-size: 13px; font-variant-numeric: tabular-nums; }
.plan-card .exercise-details { display: flex; flex-wrap: wrap; gap: 2px 12px; margin-top: 5px; }
.exercise-details strong { margin-inline-end: 4px; color: var(--ink); }

.summary-track {
  display: flex;
  gap: calc(var(--page-inset) + 2px);
  margin: 0 calc(0px - var(--page-inset)) -14px;
  padding: 10px var(--page-inset) 14px;
  overflow-x: auto;
  overscroll-behavior-x: contain;
  scroll-snap-type: x mandatory;
  scroll-padding-inline: var(--page-inset);
  scrollbar-width: none;
  cursor: grab;
  user-select: none;
}
.summary-track::-webkit-scrollbar { display: none; }
.summary-track:focus-visible { outline: 2px solid var(--deep-leaf); outline-offset: -4px; }
@media (prefers-reduced-motion: no-preference) {
  .summary-track { scroll-behavior: smooth; }
}
.summary-track.dragging { scroll-snap-type: none; scroll-behavior: auto; cursor: grabbing; }
.summary-card { flex: 0 0 100%; min-width: 0; scroll-snap-align: start; padding-block: 10px 12px; }
.summary-card h2 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--theme-line, #d5e0ce);
  color: var(--ink);
  font: inherit;
  font-size: 16px;
  font-weight: 800;
}
.summary-card img { width: 20px; height: 20px; }
.summary-card h2::after {
  content: '';
  width: 7px;
  height: 7px;
  margin: 0 13px 0 auto;
  border-radius: 50%;
  background: var(--deep-leaf);
  box-shadow: 13px 0 var(--theme-outline, #b6c8ae);
}
.summary-card:last-child h2::after { margin-right: 0; box-shadow: -13px 0 var(--theme-outline, #b6c8ae); }
.smart-link { background: transparent; color: var(--deep-leaf); font-size: 13px; font-weight: 750; margin: -10px 0; min-height: 40px; padding: 0 8px; text-decoration: underline; text-underline-offset: 3px; }
.workout-window { display: grid; align-content: start; gap: 3px; padding: 0; text-align: start; background: transparent; color: var(--muted); font-size: 12px; }
.workout-window strong { color: var(--deep-leaf); font-size: clamp(14px, 4.5cqi, 19px); line-height: 1.15; font-variant-numeric: tabular-nums; }
.diet-summary .active-workout { grid-column: 1 / -1; margin-top: 7px; color: var(--deep-leaf); font-weight: 700; overflow-wrap: anywhere; }
.diet-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  margin: 6px 0 0;
}

.diet-item { margin: 0; }
.next-meal {
  border-inline-start: 1px solid var(--theme-line, #cddbc5);
  padding-inline-start: 12px;
}
.plan-load-error { margin: 10px 0; color: var(--muted); font-size: 12px; }

.diet-item dt { color: var(--muted); font-size: 12px; }
.diet-item dd {
  margin: 2px 0 0;
  color: var(--deep-leaf);
  font-size: 22px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  line-height: 1.15;
}

.diet-unit { color: var(--muted); font-size: 12px; font-weight: 600; }

.meal-date { display: inline-block; margin-inline-start: 5px; }
.diet-item .meal-window-time { font-size: clamp(14px, 4.5cqi, 19px); white-space: nowrap; }
.diet-item .diet-secondary { font-size: 16px; }
.diet-record {
  flex: none;
  min-height: 38px;
  padding: 4px 11px;
  border-radius: 10px;
  color: var(--deep-leaf);
  background: var(--theme-soft, #dce8d5);
  font-size: 12px;
  font-weight: 750;
}
</style>
