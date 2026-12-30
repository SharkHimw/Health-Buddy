<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import backIcon from '../../../assets/plan-survey/back.svg'
import closeIcon from '../../../assets/plan-survey/close.svg'
import SurveyTab from './SurveyTab.vue'
import SurveyChoiceArt from './SurveyChoiceArt.vue'
import { planWeekStart, useHealthLog } from '../../../data/healthLog.js'
import { mealChoices, suggestWeek } from '../../../data/planSurvey.js'

const props = defineProps({ anchor: Object })
const emit = defineEmits(['closed', 'review'])
const log = useHealthLog()
const drawer = ref(null)
const frame = ref(null)
const body = ref(null)
const heading = ref(null)
const shown = ref(false)
const back = ref(false)
const step = ref(0)
const answers = reactive({ activity: '', minutes: 0, count: 0, preference: '', meals: [] })
const questions = [
  {
    key: 'activity', title: '你喜欢哪种运动？', hint: '告诉我你的喜好，一起安排下周吧！', pose: 'awake',
    options: [
      ['walk', '轻松走一走', '步行', '慢慢走，一起看看路上的风景。'],
      ['run', '跑起来', '跑步', '我也准备好出发啦！'],
      ['mix', '走走也跑跑', '步行日和跑步日交替', '好呀，先一起散步吧！'],
    ],
  },
  {
    key: 'minutes', title: '每次能留出多久？', hint: '想想平时的一天，选个容易做到的时长。', pose: 'looking',
    options: [[10, '10 分钟', '忙里偷个闲'], [20, '20 分钟', '留一段时间给自己'], [30, '30 分钟', '完整的半小时']],
  },
  {
    key: 'count', title: '下周想运动几天？', hint: '选一个能融入日常的节奏。', pose: 'walking',
    options: [[2, '2 天', '轻松起步'], [3, '3 天', '保持节奏'], [4, '4 天', '多动几次']],
  },
  {
    key: 'preference', title: '哪几天更方便？', hint: '我会优先避开已经安排了运动的日子。', pose: 'studying',
    options: [
      ['spread', '都可以', '尽量把运动日隔开'],
      ['weekdays', '周一到周五', '尽量把周末空出来'],
      ['weekend', '周末更有空', '优先安排周六、周日'],
    ],
  },
  {
    key: 'meals', title: '想顺手记录哪几餐？', hint: '可以多选，也可以只安排运动。', pose: 'dining',
    options: mealChoices.map(meal => [meal.label, meal.label, meal.start + ' – ' + meal.end]),
  },
]
const question = computed(() => questions[step.value])
const reviewing = computed(() => step.value === questions.length)
const multiple = computed(() => question.value?.key === 'meals')
const answered = computed(() => multiple.value ? answers.meals.length > 0 : !!answers[question.value?.key])
const completed = computed(() => step.value + Number(answered.value))
const reply = computed(() => {
  const q = question.value
  if (!answered.value) return q.hint
  if (multiple.value) return '每天记 ' + answers.meals.length + ' 餐，时间还可以调整。'
  if (q.key === 'count') return '这样一周就是 ' + answers.minutes * answers.count + ' 分钟啦！'
  if (q.key === 'minutes') return '记住啦，每次 ' + answers.minutes + ' 分钟。'
  if (q.key === 'preference') return '记下啦！最后再聊聊吃饭吧。'
  return q.options.find(([value]) => value === answers.activity)[3]
})
const weekdays = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const shortDate = date => date.slice(5).replace('-', '/')
const week = computed(() => suggestWeek(answers, planWeekStart(1, log.now.value), log.plans.value))
const note = computed(() => {
  if (week.value.agenda.some(day => day.busy && day.label)) return '有几天已有运动任务，可以在编辑时调整。'
  if (week.value.agenda.some(day => day.busy)) return '已经避开原有的运动日啦。'
  return answers.activity === 'mix' ? '从步行开始，和跑步交替安排。' : '看看这样安排合不合适？'
})

onMounted(() => {
  const anchor = props.anchor
  if (anchor) {
    const rect = anchor.getBoundingClientRect()
    frame.value.style.setProperty('--tab-y', (rect.top + rect.height / 2) + 'px')
    frame.value.style.setProperty('--closed-width', rect.width + 'px')
    anchor.setAttribute('data-pulled', '')
  }
  if (anchor) drawer.value.showModal()
  else nextTick(() => heading.value?.focus({ preventScroll: true }))
  // 先将面板停在手机左边界，标签与原按钮重合，再一同滑入。
  frame.value.getBoundingClientRect()
  shown.value = true
})
onUnmounted(() => props.anchor?.removeAttribute('data-pulled'))

async function go(next) {
  if (next < 0 || next > questions.length || !shown.value) return
  back.value = next < step.value
  step.value = next
  await nextTick()
  body.value.scrollTop = 0
  heading.value.focus({ preventScroll: true })
}

async function close(review = false) {
  if (!shown.value) return
  const draft = review ? week.value.draft : null
  shown.value = false
  await nextTick()
  await Promise.allSettled(frame.value.getAnimations().map(animation => animation.finished))
  props.anchor?.removeAttribute('data-pulled')
  if (props.anchor) drawer.value?.close()
  emit('closed')
  if (draft) emit('review', draft)
}

function previous() {
  if (step.value) go(step.value - 1)
  else close()
}

defineExpose({ previous })
</script>

<template>
  <component :is="anchor ? 'dialog' : 'section'" ref="drawer" class="survey" :class="{ shown, inline: !anchor }" aria-label="计划问卷"
    @cancel.prevent="previous" @click.self="close()">
    <div ref="frame" class="frame">
      <SurveyTab v-if="anchor" pulled :class="{ open: shown }" @click="close()" />
      <header>
        <button type="button" :aria-label="step ? '上一题' : '返回'" :disabled="!!anchor && !step" @click="previous">
          <img :src="backIcon" alt="" />
        </button>
        <div class="meter">
          <div><b>{{ reviewing ? '一周参考计划' : '计划问卷' }}</b><span>{{ reviewing ? '已完成' : (step + 1) + ' / ' + questions.length }}</span></div>
          <progress aria-label="问卷完成进度" :value="completed" :max="questions.length" />
        </div>
        <button v-if="anchor || step" type="button" aria-label="关闭问卷" @click="close()">
          <img :src="closeIcon" alt="" />
        </button>
      </header>
      <div ref="body" class="content">
        <div :key="step" class="page" :class="{ back, reviewing }">
          <div class="guide">
            <PetImage :pose="reviewing ? 'walking' : question.pose" alt="" />
            <p aria-live="polite">{{ reviewing ? note : reply }}</p>
          </div>
          <h2 id="survey-title" ref="heading" tabindex="-1" autofocus>{{ reviewing ? '下周这样安排' : question.title }}</h2>
          <fieldset v-if="!reviewing" aria-labelledby="survey-title">
            <label v-for="[value, label, description] in question.options" :key="value">
              <input v-if="multiple" v-model="answers.meals" type="checkbox" :value="value" />
              <input v-else v-model="answers[question.key]" type="radio" :name="question.key" :value="value" />
              <span class="option">
                <SurveyChoiceArt :question="question.key" :value="value" />
                <span><b>{{ label }}</b><small>{{ description }}</small></span>
                <i aria-hidden="true" />
              </span>
            </label>
          </fieldset>
          <template v-else>
            <p class="range">{{ shortDate(week.agenda[0].date) }} – {{ shortDate(week.agenda[6].date) }} · 运动 {{ answers.count }} 天，共 {{ week.total }} 分钟</p>
            <ol aria-label="下周每日安排">
              <li v-for="day in week.agenda" :key="day.date" :class="{ active: day.label }">
                <b>{{ weekdays[day.day - 1] }}</b>
                <time :datetime="day.date">{{ shortDate(day.date) }}</time>
                <span>{{ day.label || (day.busy ? '已有运动' : '自由安排') }}{{ day.busy && day.label ? ' · 同日' : '' }}</span>
                <strong v-if="day.label">{{ answers.minutes }} 分钟</strong>
              </li>
            </ol>
            <section v-if="week.selected.length" class="meals">
              <h3>每日饮食记录</h3>
              <div v-for="item in week.selected" :key="item.label">{{ item.label }}<span>{{ item.start }}–{{ item.end }}</span></div>
            </section>
          </template>
        </div>
      </div>
      <footer>
        <template v-if="reviewing">
          <p>{{ anchor ? '还未保存，下一步可以调整时间和任务。' : '使用后会替换当前表单，已保存的计划不变。' }}</p>
          <div class="actions">
            <button type="button" class="change" @click="go(0)">修改回答</button>
            <button type="button" class="primary" @click="close(true)">查看并编辑计划</button>
          </div>
        </template>
        <button v-else type="button" class="primary" :disabled="!multiple && !answered" @click="go(step + 1)">
          {{ multiple ? (answered ? '生成一周计划' : '只安排运动') : '继续' }}
        </button>
      </footer>
    </div>
  </component>
</template>

<style scoped>
.survey {
  --tab-width: 32px;
  --slide: 380ms cubic-bezier(.2,.78,.23,1);
  position: fixed;
  inset: 0;
  margin: auto;
  padding: 0;
  width: min(100%, 440px);
  max-width: none;
  height: 100dvh;
  max-height: none;
  overflow: hidden;
  overscroll-behavior: contain;
  border: 0;
  color: var(--ink);
  background: transparent;
  text-align: left;
}
.survey.inline { position: absolute; --tab-width: 0px; }
.inline .frame { border-radius: 0; }
.survey::backdrop { background: transparent; }
.survey.shown { background: #25352d60; }
.frame {
  --gutter: clamp(16px, 5vw, 23px);
  position: relative;
  display: flex;
  flex-direction: column;
  width: calc(100% - var(--tab-width));
  height: 100%;
  border-radius: 0 26px 26px 0;
  background: var(--paper);
  transform: translateX(-100%);
}
.shown .frame { transform: translateX(0); box-shadow: 6px 0 28px #1c321e20; }
header, footer { flex: none; padding-inline: var(--gutter); }
header { display: flex; align-items: center; gap: 8px; padding-block: max(20px, env(safe-area-inset-top)) 10px; }
header button { display: grid; place-items: center; width: 44px; height: 44px; padding: 0; border-radius: 50%; background: transparent; color: var(--muted); }
header button:first-child { margin-left: -10px; }
header button:last-child { margin-right: -10px; }
header button:disabled { opacity: .3; cursor: default; }
header img { width: 24px; height: 24px; }
.meter { flex: 1; }
.meter div { display: flex; align-items: center; justify-content: space-between; color: var(--muted); font-size: 13px; margin-bottom: 6px; }
progress { display: block; width: 100%; height: 10px; border: 0; border-radius: 9px; appearance: none; background: var(--theme-track, #dfe6d8); overflow: hidden; }
progress::-webkit-progress-bar { background: var(--theme-track, #dfe6d8); }
progress::-webkit-progress-value { background: var(--leaf); border-radius: 9px; }
progress::-moz-progress-bar { background: var(--leaf); border-radius: 9px; }
.content { flex: 1; min-height: 0; overflow: auto; overscroll-behavior: contain; padding: 0 var(--gutter) 12px; scrollbar-width: thin; }
.page { padding-top: clamp(15px, 6dvh, 70px); }
.guide { display: flex; align-items: center; gap: 10px; min-height: 118px; }
.guide img { width: 37%; margin: 0 0 0 -4%; height: 128px; object-fit: contain; }
.guide p { position: relative; flex: 1; padding: 14px; border-radius: 18px; background: var(--theme-tint, #e6eedc); color: var(--theme-text, #405838); font-size: 15px; line-height: 1.55; font-weight: 650; }
.guide p::before { position: absolute; content: ''; left: -9px; top: 48%; border: 6px solid transparent; border-right: 9px solid var(--theme-tint, #e6eedc); border-left: 0; }
h2, h3, p { margin: 0; }
h2 { margin: clamp(15px, 3dvh, 28px) 0 20px; font-family: inherit; font-size: clamp(21px, 6.1vw, 26px); font-weight: 800; letter-spacing: -.02em; line-height: 1.35; outline: none; }
p, small { color: var(--muted); font-size: 13px; line-height: 1.55; font-weight: 500; }
fieldset { display: grid; gap: 13px; margin: 0; padding: 0; min-width: 0; border: 0; }
label { position: relative; cursor: pointer; }
input { position: absolute; inset: 0; width: 100%; height: 100%; margin: 0; opacity: 0; cursor: pointer; }
.option { display: flex; align-items: center; gap: 12px; min-height: clamp(73px, 10.5dvh, 90px); padding: 10px 16px 10px 12px; border-radius: 18px; border: 1.5px solid var(--theme-line, #dce3d5); background: #fff; box-shadow: 0 3px var(--theme-line, #dce3d5); }
.option > img { width: 50px; height: 50px; object-fit: contain; }
.option > .choice-pet { width: 64px; height: 60px; margin: -3px -4px; }
.option b { display: block; font-size: 17px; }
.option small { display: block; margin-top: 2px; }
.option i { margin-left: auto; flex: none; width: 20px; height: 20px; border-radius: 50%; background: white; border: 2px solid var(--theme-outline, #c7d1c0); }
input[type=checkbox] + .option i { border-radius: 6px; }
input:focus-visible + .option { outline: 2px solid var(--deep-leaf); outline-offset: 4px; }
input:checked + .option { border-color: var(--theme-accent, #75a150); background: var(--theme-wash, #edf6e3); color: var(--theme-text, #355927); box-shadow: 0 3px var(--theme-accent, #75a150); }
input:checked + .option i { display: grid; place-items: center; background: var(--deep-leaf); border-color: var(--deep-leaf); }
input:checked + .option i::after { width: 8px; height: 4px; border-left: 2px solid white; border-bottom: 2px solid white; transform: translateY(-1px) rotate(-45deg); content: ''; }
.reviewing { padding-top: 2px; }
.reviewing h2 { margin: 6px 0; }
.reviewing .guide { min-height: 80px; }
.reviewing .guide img { height: 90px; }
.range { margin-bottom: 15px; }
ol { margin: 0; padding: 0; list-style: none; }
li { display: grid; grid-template-columns: 40px 21% 1fr auto; align-items: center; min-height: 43px; padding: 0 6px; border-top: 1px solid var(--theme-line, #dde4d7); font-size: 14px; font-variant-numeric: tabular-nums; }
li time, li:not(.active) { color: var(--muted); font-size: 13px; }
li span { margin-left: 6px; }
.active span, strong { color: var(--theme-text, #40652f); font-weight: 750; }
.meals { margin-top: 12px; padding: 12px 15px; border-radius: 17px; background: var(--sage); }
.meals h3 { font-size: 15px; margin-bottom: 3px; }
.meals div { display: flex; justify-content: space-between; color: var(--theme-text, #455640); font-size: 13px; line-height: 1.9; }
footer { padding-block: 12px max(26px, env(safe-area-inset-bottom)); }
footer p { margin-bottom: 9px; font-size: 12px; text-align: center; }
.actions { display: flex; gap: 8px; }
footer button { min-height: 50px; border-radius: 15px; font-weight: 750; font-size: 16px; }
.primary { width: 100%; background: var(--deep-leaf); color: #fff; box-shadow: 0 4px var(--theme-edge, #345626); }
.primary:disabled { background: var(--theme-line, #e0e6da); color: var(--theme-muted, #64725b); box-shadow: 0 4px var(--theme-track, #d1dacb); cursor: default; }
.primary:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px var(--theme-edge, #345626); }
.change { flex: none; padding-inline: 14px; background: var(--sage); color: var(--deep-leaf); }
@media (max-height: 720px), (max-width: 360px) {
  header { padding-block: max(10px, env(safe-area-inset-top)) 4px; }
  .page { padding-top: 5px; }
  .guide { min-height: 85px; }
  .guide img { height: 95px; }
  .guide p { font-size: 14px; padding: 10px; }
  h2 { margin: 12px 0 15px; }
  .option { min-height: 64px; gap: 9px; padding: 7px 10px; }
  .option > img, .option > .choice-pet { width: 46px; height: 46px; }
  .option b { font-size: 15px; }
  .option small { font-size: 12px; }
  footer { padding-block: 9px max(14px, env(safe-area-inset-bottom)); }
  footer button { font-size: 14px; }
}
@media (prefers-reduced-motion: no-preference) {
  .survey { transition: background-color var(--slide); }
  .frame { transition: transform var(--slide); }
  progress::-webkit-progress-value { transition: width .25s; }
  .page { animation: enter .24s ease-out; }
  .page.back { --offset: -20px; }
}
@keyframes enter { from { opacity: 0; transform: translateX(var(--offset, 20px)); } }
</style>
