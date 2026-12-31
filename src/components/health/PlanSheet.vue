<script setup>
import { computed, defineAsyncComponent, nextTick, reactive, ref, shallowRef } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import HelpTip from '../shared/HelpTip.vue'
import DateField from '../shared/pickers/DateField.vue'
import PlanTaskFields from './PlanTaskFields.vue'
import sportIcon from '../../assets/sport.svg'
import foodIcon from '../../assets/food.svg'
import recordIcon from '../../assets/record.svg'
import { formatNumber, isRunOrWalkPlan, newId, planDates, planPeriods, planTarget, planTypes, planWeekStart, useHealthLog } from '../../data/healthLog.js'

const emit = defineEmits(['saved', 'notice'])
const log = useHealthLog()
const sheet = ref(null)
const PlanSurvey = defineAsyncComponent(() => import('../../pages/home/components/PlanSurvey.vue'))
const survey = shallowRef(null)
const questionnaire = ref(null)
const inlineSurvey = computed(() => survey.value && !survey.value.anchor)
let listOffset = 0
let detailOffset = 0
let surveyOffset = 0

function openSurvey(anchor = null) {
  if (!anchor) surveyOffset = sheet.value.scrollTop()
  survey.value = { anchor }
}
const mode = ref('list')
const tab = ref('day')
const selectedId = ref(null)
const editing = ref(null)
const cameFromList = ref(false)
const removing = ref(false)
const kind = ref('week')
const formError = ref('')
const saving = ref(false)
const weekOptions = ref([])
const weekdayLabels = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const periodOptions = [
  { value: 'week', label: '周计划' },
  { value: 'stage', label: '阶段目标' },
]
const creationLabels = { day: '增加今日任务', week: '创建周计划', stage: '创建阶段目标' }
const statusLabels = { upcoming: '未开始', active: '进行中', past: '已结束' }
let fieldNumber = 0
let createId
const chatEditor = shallowRef(null)

function taskDraft(task, unlocked = false) {
  return {
    key: 'plan-task-' + ++fieldNumber,
    id: task?.id ?? newId(),
    locked: !unlocked && isRunOrWalkPlan(task?.type),
    title: task?.title ?? '',
    type: task?.type ?? 'exercise',
    total: task?.total ?? planTypes.exercise.defaultTarget,
    metric: task?.metric ?? 'minutes',
    weekdays: [...(task?.weekdays ?? [])],
    mealWindows: task?.mealWindows?.length
      ? task.mealWindows.map(window => ({ ...window }))
      : [{ start: '12:00', end: '13:00' }],
  }
}

const week = reactive({ title: '', weekStart: '', tasks: [] })
const single = ref(taskDraft())
const stage = reactive({ startDate: '', endDate: '' })
const selected = computed(() => [...log.plans.value, ...log.todayPlans.value].find(plan => plan.id === selectedId.value))
const visiblePlans = computed(() => {
  const saved = log.plans.value.filter(plan => plan.period === tab.value).sort((a, b) =>
    (a.status === 'past') - (b.status === 'past') || planDates(b).startDate.localeCompare(planDates(a).startDate))
  return tab.value === 'day' ? [...log.todayPlans.value.filter(plan => plan.weekPlanId), ...saved] : saved
})
const formOpen = computed(() => ['today', 'large', 'edit'].includes(mode.value))
// 草稿只保留在当前账号的界面会话中，避免把任务内容存到共享设备。
const drafts = new Map()
const draftKey = ref('')
const restored = ref(false)
const baseline = ref('')
function snapshot() {
  return JSON.stringify({ kind: kind.value, week, single: single.value, stage })
}

const confirmExit = computed(() => {
  if (inlineSurvey.value || !formOpen.value || snapshot() === baseline.value) return null
  const canKeep = Boolean(draftKey.value)
  return {
    title: canKeep ? '要保留这份草稿吗？' : '放弃未保存的修改？',
    message: canKeep ? '下次从这里打开时可以接着写。刷新页面或退出账号后，草稿会清除。' :
      chatEditor.value ? '返回后聊天中的原计划保持不变。' : '已填写的内容将丢失。',
    keep: canKeep ? '保留草稿' : '',
  }
})

function keepDraft() {
  drafts.set(draftKey.value, { content: snapshot(), createId })
}

const scheduleForm = computed(() => kind.value === 'week' && (mode.value === 'large' || !!editing.value?.tasks))
const stageForm = computed(() => kind.value === 'stage')
const singleHasWindows = computed(() => !stageForm.value || !!editing.value?.mealWindows?.length)
const titles = { list: '管理计划', detail: '计划详情', today: '增加今日任务', large: '创建大计划', edit: '编辑计划' }
const weekAgenda = computed(() => {
  const days = new Map()
  for (const task of selected.value?.occurrences ?? []) {
    if (!days.has(task.periodKey)) days.set(task.periodKey, [])
    days.get(task.periodKey).push(task)
  }
  return [...days]
})

function shortDate(key) {
  const [, month, day] = key.split('-')
  return Number(month) + '月' + Number(day) + '日'
}

function rangeText({ startDate, endDate }) {
  const spansYears = startDate.slice(0, 4) !== endDate.slice(0, 4)
  const display = date => (spansYears ? date.slice(0, 4) + '年' : '') + shortDate(date)
  return startDate === endDate ? display(startDate) : display(startDate) + '—' + display(endDate)
}

function openSaved(id) {
  const plan = log.plans.value.find(item => item.id === id)
  if (!plan) return openManager()
  tab.value = plan.period
  mode.value = 'list'
  sheet.value.show()
  selectPlan(plan, 0)
}

function openManager(period = 'day') {
  chatEditor.value = null
  mode.value = 'list'
  selectedId.value = null
  tab.value = period
  sheet.value.show()
  log.refresh()
}

function openForm(nextMode, plan = null, fromList = false, draft = null) {
  if (plan?.weekPlanId) plan = log.plans.value.find(item => item.id === plan.weekPlanId)
  if (nextMode === 'edit' && !plan) return
  chatEditor.value = null
  if (fromList) {
    if (nextMode === 'edit') detailOffset = sheet.value.scrollTop()
    else listOffset = sheet.value.scrollTop()
  }
  mode.value = nextMode
  editing.value = plan
  cameFromList.value = fromList
  const initial = draft ?? plan
  kind.value = initial?.period ?? (nextMode === 'large' ? (fromList ? tab.value : 'week') : 'day')
  formError.value = ''
  createId = newId()
  const now = new Date()
  weekOptions.value = ['本周', '下周'].map((label, index) => {
    const start = planWeekStart(index, now)
    return { label, start, dates: planDates({ period: 'week', periodKey: start }) }
  })
  if (draft?.weekStart && !weekOptions.value.some(option => option.start === draft.weekStart)) {
    weekOptions.value.push({ label: '原计划', start: draft.weekStart, dates: planDates({ period: 'week', periodKey: draft.weekStart }) })
  }
  Object.assign(week, {
    title: initial?.title ?? '',
    weekStart: plan?.periodKey ?? draft?.weekStart ?? weekOptions.value[draft?.weekOffset === 0 ? 0 : 1].start,
    tasks: initial?.tasks?.map(task => taskDraft(task, Boolean(draft))) ?? [taskDraft()],
  })
  single.value = taskDraft(initial, Boolean(draft))
  Object.assign(stage, { startDate: initial?.startDate ?? localDay(now), endDate: initial?.endDate ?? '' })
  // 已保存的计划有新版本时，不用旧草稿覆盖它。
  if (plan && kind.value !== 'day') draftKey.value = `edit:${plan.id}:${plan.revision}`
  else draftKey.value = nextMode === 'large' ? (fromList ? tab.value : 'large') : ''
  const saved = !draft && drafts.get(draftKey.value)
  restored.value = Boolean(saved)
  if (saved) {
    const data = JSON.parse(saved.content)
    kind.value = data.kind
    single.value = data.single
    Object.assign(week, data.week)
    Object.assign(stage, data.stage)
    createId = saved.createId
    drafts.delete(draftKey.value)
  }
  baseline.value = draft || saved ? '' : snapshot()
  sheet.value.show()
}

function openDraft(draft, bridge = null) {
  openForm('large', null, false, draft)
  chatEditor.value = bridge
  if (bridge) {
    draftKey.value = ''
    baseline.value = snapshot()
  }
}

function editorPayload() {
  return scheduleForm.value ? { ...week, period: 'week' } : { ...single.value, ...stage, period: 'stage' }
}

function returnToChat() {
  try {
    chatEditor.value.apply(editorPayload())
    chatEditor.value = null
    sheet.value.close()
  } catch (failure) { formError.value = failure.message }
}

function back() {
  if (inlineSurvey.value) return questionnaire.value?.previous()
  if (removing.value) {
    removing.value = false
    formError.value = ''
  } else if (mode.value === 'edit') {
    mode.value = 'detail'
    formError.value = ''
    sheet.value.focusTitle(detailOffset)
  } else backToList()
}

function closeSurvey() {
  survey.value = null
  sheet.value.focusTitle(surveyOffset, '.survey-link')
}

function localDay(date) {
  return [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
}

function selectPlan(plan, offset = sheet.value.scrollTop()) {
  listOffset = offset
  selectedId.value = plan.id
  removing.value = false
  formError.value = ''
  mode.value = 'detail'
  sheet.value.focusTitle()
}

function backToList() {
  mode.value = 'list'
  removing.value = false
  formError.value = ''
  sheet.value.focusTitle(listOffset, '.current-plan')
}

function addTask() {
  const task = taskDraft()
  week.tasks.push(task)
  nextTick(() => document.getElementById(task.key + '-title')?.focus())
}

async function submitPlan() {
  if (saving.value) return
  const period = kind.value
  const payload = scheduleForm.value
    ? { ...week }
    : { ...single.value, ...(stageForm.value ? stage : {}), mealWindows: singleHasWindows.value ? single.value.mealWindows : [] }
  const meals = scheduleForm.value ? week.tasks : singleHasWindows.value ? [single.value] : []
  for (const [i, task] of meals.entries()) {
    if (task.type !== 'meal') continue
    const missingTime = task.mealWindows.findIndex(window => !window.start || !window.end)
    if (missingTime !== -1) {
      formError.value = (scheduleForm.value ? '安排 ' + (i + 1) + '：' : '') + '请设置第 ' + (missingTime + 1) + ' 餐的用餐时段。'
      return
    }
  }
  if (scheduleForm.value) {
    const missing = week.tasks.findIndex(task => !task.weekdays.length)
    if (missing !== -1) {
      formError.value = '请为安排 ' + (missing + 1) + ' 至少选择一天。'
      document.getElementById(week.tasks[missing].key + '-weekday-1')?.focus()
      return
    }
  } else if (stageForm.value && (!stage.endDate || stage.endDate < stage.startDate)) {
    formError.value = !stage.endDate ? '请选择结束日期。' : '结束日期不能早于开始日期。'
    return
  }
  saving.value = true
  formError.value = ''
  try {
    if (chatEditor.value) {
      await chatEditor.value.save(editorPayload())
      chatEditor.value = null
      sheet.value.close()
      return
    }
    const id = await log.savePlan({ ...payload, id: editing.value?.id, revision: editing.value?.revision, period }, createId)
    if (!id) {
      formError.value = '请检查名称、日期和目标。用餐时段须按时间先后填写，且不能重叠。'
      return
    }
    emit('saved', id)
    emit('notice', mode.value === 'edit' ? '计划已更新' : period === 'week' ? '周计划已创建' : period === 'stage' ? '阶段目标已创建' : '今日任务已添加')
    if (cameFromList.value) {
      if (mode.value !== 'edit') tab.value = period
      back()
    } else {
      sheet.value.close()
    }
  } catch (failure) {
    formError.value = failure.message
  } finally {
    saving.value = false
  }
}

async function updateSelected(action) {
  if (!selected.value || saving.value) return
  saving.value = true
  formError.value = ''
  try {
    await action(selected.value.id)
  } catch (failure) {
    formError.value = failure.message
  } finally {
    saving.value = false
  }
}

function removePlan() {
  if (selected.value?.weekPlanId) return
  return updateSelected(async id => {
    await log.deletePlan(id)
    emit('notice', '计划已删除')
    backToList()
  })
}

function planIcon(type) {
  if (type === 'meal') return foodIcon
  return type === 'general' || !type ? recordIcon : sportIcon
}

function progressText(plan) {
  const unit = plan.tasks ? '项' : planTarget(plan.type, plan.metric).unit
  return formatNumber(plan.completed) + ' / ' + formatNumber(plan.total) + ' ' + unit
}

function planLabel(plan) {
  if (plan.weekPlanId) return '周计划任务'
  return rangeText(planDates(plan))
}

defineExpose({ openSaved, openManager, openForm, openDraft, openSurvey })
</script>

<template>
  <HealthSheet
    ref="sheet"
    :title="inlineSurvey ? '计划问卷' : mode === 'large' && cameFromList ? creationLabels[kind] : titles[mode]"
    :can-go-back="!!inlineSurvey || mode === 'detail' || (formOpen && cameFromList)"
    :busy="saving"
    :fullscreen="mode === 'large' || (mode === 'edit' && kind !== 'day')"
    :detail="mode === 'detail'"
    :confirm-exit="confirmExit"
    @keep="keepDraft"
    @back="back"
    @closed="chatEditor = null"
  >
    <template v-if="mode === 'large' && !cameFromList && !chatEditor && log.hasWorkoutTasks.value" #header-action>
      <button type="button" class="survey-link" :disabled="saving" @click="openSurvey()">计划问卷</button>
    </template>
    <template v-if="inlineSurvey" #page>
      <PlanSurvey ref="questionnaire" @closed="closeSurvey" @review="openDraft" />
    </template>
    <template v-if="mode === 'list'">
      <div class="sheet-segments" role="group" aria-label="计划分类">
        <button v-for="(label, period) in planPeriods" :key="period" type="button" :aria-pressed="tab === period" @click="tab = period">{{ period === 'day' ? '单日任务' : label }}</button>
      </div>

      <ul v-if="visiblePlans.length" class="sheet-list">
        <li v-for="plan in visiblePlans" :key="plan.id">
          <button type="button" class="sheet-row" :class="{ 'current-plan': plan.id === selectedId }" @click="selectPlan(plan)">
            <span class="sheet-row-icon"><img :src="planIcon(plan.type)" alt="" /></span>
            <span class="sheet-row-copy">
              <span class="plan-row-title">
                <strong>{{ plan.title }}</strong>
                <span v-if="tab === 'day'" class="task-source" :class="{ 'from-week': plan.weekPlanId }">
                  {{ plan.weekPlanId ? '来自周计划' : '当天新增' }}
                </span>
              </span>
              <small>{{ rangeText(planDates(plan)) }} · {{ progressText(plan) }}</small>
            </span>
            <span class="sheet-row-end">{{ plan.done ? '已完成' : statusLabels[plan.status] }}</span>
          </button>
        </li>
      </ul>
      <p v-if="log.loadError.value" class="sheet-hint" role="alert">{{ log.loadError.value }} <button type="button" class="sheet-button" @click="log.refresh()">重试</button></p>
      <p v-else-if="log.loading.value" class="sheet-hint" role="status">正在读取计划…</p>
      <div v-else-if="!visiblePlans.length" class="sheet-empty">
        <strong>{{ tab === 'day' ? '还没有单日任务' : '还没有' + planPeriods[tab] }}</strong>
        <p>{{ tab === 'day' ? '可以为今天增加一项任务。' : '可以从下方添加。' }}</p>
      </div>
    </template>

    <template v-else-if="mode === 'detail'">
      <div v-if="selected" class="task-detail">
        <p>{{ planLabel(selected) }}<template v-if="selected.type"> · {{ planTypes[selected.type].label }}</template></p>
        <h3>{{ selected.title }}</h3>
        <progress class="sheet-progress" :value="Math.min(selected.completed, selected.total)" :max="selected.total" aria-label="计划进度" />
        <p class="task-detail-progress">
          <span>{{ selected.done ? '已完成' : statusLabels[selected.status] }}</span>
          <strong>{{ progressText(selected) }}</strong>
        </p>
        <ul v-if="selected.mealWindows?.length" class="window-list">
          <li v-for="window in selected.mealWindows" :key="window.start">{{ window.start }}–{{ window.end }}</li>
        </ul>
        <p v-if="selected.metric === 'distance' && selected.distanceKm === null" class="sheet-hint">累计里程未记录。</p>
      </div>
      <p v-else class="sheet-hint">这项计划已移除。</p>

      <section v-for="[date, tasks] in weekAgenda" :key="date" class="agenda-day">
        <h3>{{ shortDate(date) }} <small>{{ weekdayLabels[(new Date(date + 'T12:00:00').getDay() + 6) % 7] }}</small></h3>
        <ul>
          <li v-for="task in tasks" :key="task.id">
            <span>{{ task.title }}<small v-if="task.mealWindows.length">{{ task.mealWindows.map(window => window.start + '–' + window.end).join('、') }}</small></span>
            <span>{{ task.done ? '已完成' : progressText(task) }}</span>
          </li>
        </ul>
      </section>
      <p v-if="removing" class="sheet-hint" role="status">删除计划会移除它的进度，运动与饮食记录仍可查看。</p>
    </template>

    <form v-else id="health-plan-form" class="health-plan-form" @input="formError = ''" @submit.prevent="submitPlan">
      <p v-if="restored" class="sheet-hint" role="status">已恢复上次保留的草稿</p>
      <fieldset v-if="mode === 'large' && !cameFromList" class="plan-group">
        <legend>计划类型<HelpTip label="计划类型" topic="kind" /></legend>
        <div class="choice-grid">
          <label v-for="option in periodOptions" :key="option.value" class="plan-choice">
            <input v-model="kind" name="plan-kind" type="radio" :value="option.value" :disabled="saving" />
            <span class="choice-copy"><strong>{{ option.label }}</strong></span>
          </label>
        </div>
      </fieldset>

      <template v-if="scheduleForm">
        <fieldset v-if="mode === 'large'" class="plan-group">
          <legend>计划周期</legend>
          <div class="choice-grid">
            <label v-for="option in weekOptions" :key="option.start" class="plan-choice week-choice">
              <input v-model="week.weekStart" name="plan-week" type="radio" :value="option.start" :disabled="saving" />
              <span class="choice-copy"><strong>{{ option.label }}</strong>
                <small class="long-date">{{ rangeText(option.dates) }}</small>
                <small class="short-date">{{ option.dates.startDate.slice(5).replace('-', '/') }}–{{ option.dates.endDate.slice(5).replace('-', '/') }}</small>
              </span>
            </label>
          </div>
        </fieldset>
        <p v-else class="period-note">{{ rangeText(planDates(editing)) }}</p>
        <label class="plan-field">
          周计划名称
          <input v-model.trim="week.title" required maxlength="32" placeholder="例：下周运动安排" :disabled="saving" />
        </label>

        <section v-for="(task, index) in week.tasks" :key="task.key" class="schedule-task">
          <header class="schedule-heading">
            <h3>安排 {{ index + 1 }}</h3>
          <button v-if="week.tasks.length > 1" type="button" class="remove-task" :disabled="saving" :aria-label="'移除安排 ' + (index + 1)" @click="week.tasks.splice(index, 1); formError = ''">移除</button>
          </header>
          <fieldset class="plan-group" :disabled="task.locked || saving">
            <legend>星期 <small>{{ task.locked ? '已安排' : '可多选' }}</small></legend>
            <div class="weekday-grid">
              <label v-for="(label, day) in weekdayLabels" :key="label">
                <input :id="task.key + '-weekday-' + (day + 1)" v-model="task.weekdays" type="checkbox" :value="day + 1" />
                <span>{{ label }}</span>
              </label>
            </div>
          </fieldset>
          <label class="plan-field">
            安排名称
            <input :id="task.key + '-title'" v-model.trim="task.title" required maxlength="32" placeholder="例：跑步、记录午餐" :disabled="saving" />
          </label>
          <PlanTaskFields @change="formError = ''" :task="task" :field-key="task.key" measure-label="每日目标" meal-schedule :locked="task.locked" :busy="saving" :draft="mode !== 'edit' || !editing?.tasks?.some(item => item.id === task.id)" />
        </section>
        <button type="button" class="sheet-button add-task" :disabled="saving" @click="addTask"><span aria-hidden="true">＋</span> 添加一项安排</button>
      </template>

      <template v-else>
        <label class="plan-field">
          {{ stageForm ? '目标名称' : mode === 'today' ? '安排名称' : '任务名称' }}
          <input v-model.trim="single.title" required maxlength="32" :placeholder="stageForm ? '例：四周累计跑步 20 公里' : '例：午后走一走'" :disabled="saving" />
        </label>
        <p v-if="stageForm && single.locked" class="period-note">计划周期：{{ rangeText(planDates(editing)) }}</p>
        <fieldset v-else-if="stageForm" class="plan-group" :disabled="saving">
          <legend>计划周期<HelpTip label="计划周期" topic="dates" /></legend>
          <div class="choice-grid date-fields">
            <DateField v-model="stage.startDate" label="开始日期" @update:model-value="formError = ''" />
            <DateField v-model="stage.endDate" label="结束日期" :min="stage.startDate" @update:model-value="formError = ''" />
          </div>
        </fieldset>
        <PlanTaskFields @change="formError = ''" :task="single" :field-key="single.key" :measure-label="stageForm ? '累计目标' : '目标'" :meal-schedule="singleHasWindows" :match-meal-count="!stageForm" :locked="single.locked" :busy="saving" :draft="mode !== 'edit'" />
      </template>
    </form>

    <template #footer>
      <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
      <button v-if="mode === 'list'" type="button" class="sheet-button primary" @click="openForm(tab === 'day' ? 'today' : 'large', null, true)">{{ creationLabels[tab] }}</button>
      <template v-else-if="mode === 'detail'">
        <template v-if="removing">
          <button type="button" class="sheet-button" :disabled="saving" @click="removing = false; formError = ''">取消</button>
          <button type="button" class="sheet-button danger" :disabled="saving" @click="removePlan">确认删除</button>
        </template>
        <template v-else-if="selected">
          <button v-if="!selected.weekPlanId" type="button" class="sheet-button danger" :disabled="saving" @click="removing = true">删除计划</button>
          <button type="button" class="sheet-button" :disabled="saving" @click="openForm('edit', selected, true)">{{ selected.weekPlanId ? '编辑周计划' : '编辑计划' }}</button>
          <button v-if="selected.type === 'general' && selected.status === 'active' && !selected.done" type="button" class="sheet-button primary" :disabled="saving" @click="updateSelected(log.checkIn)">完成一项</button>
        </template>
      </template>
      <template v-else>
        <button v-if="chatEditor" type="button" class="sheet-button" :disabled="saving" @click="returnToChat">带回聊天</button>
        <button type="submit" form="health-plan-form" class="sheet-button primary" :disabled="saving">{{ saving ? '正在保存…' : mode === 'edit' ? '保存计划' : mode === 'today' ? '增加任务' : stageForm ? '创建阶段目标' : '创建周计划' }}</button>
      </template>
    </template>
  </HealthSheet>
  <PlanSurvey v-if="survey?.anchor" :anchor="survey.anchor" @closed="survey = null" @review="openDraft" />
</template>

<style scoped>
.plan-row-title { display: flex; flex-wrap: wrap; align-items: center; gap: 3px 6px; }
.plan-row-title strong { min-width: 0; }
.task-source {
  padding: 1px 5px;
  border-radius: 5px;
  background: var(--theme-wash, #eeeee7);
  color: var(--sheet-subtle);
  font-size: 10px;
  line-height: 1.5;
  white-space: nowrap;
}
.task-source.from-week { background: var(--sheet-wash); color: var(--sheet-action); }
.health-plan-form { display: grid; gap: 15px; }
.survey-link { min-height: 44px; padding: 8px 12px; border-radius: 13px; background: var(--sheet-wash); color: var(--sheet-action); font-size: 14px; font-weight: 750; }
.short-date { display: none; }
@media (max-width: 360px), (max-height: 680px) {
  .week-choice .long-date { display: none; }
  .week-choice .short-date { display: inline; }
  .week-choice .choice-copy { display: flex; align-items: center; gap: 4px; flex-wrap: wrap; justify-content: center; }
  .week-choice .choice-copy strong { font-size: 12px; }
  .health-sheet--full :deep(.health-heading-copy h2) { font-size: 19px; }
  .health-plan-form { gap: 10px; }
  .health-plan-form .plan-choice { position: relative; display: grid; place-items: center; padding: 5px 2px; text-align: center; }
  .health-plan-form .plan-choice input { position: absolute; inset: 0; width: 100%; height: 100%; opacity: 0; margin: 0; }
  .health-plan-form .plan-group legend { margin-bottom: 4px; }
  .health-plan-form .schedule-task { gap: 7px; }
  .health-plan-form .weekday-grid span { min-height: 38px; }
}
.plan-group { min-width: 0; margin: 0; padding: 0; border: 0; }
.plan-group legend { margin-bottom: 6px; padding: 0; color: var(--sheet-subtle); font-size: 12px; font-weight: 750; }
.plan-group legend small { margin-inline-start: 5px; font: inherit; font-weight: 500; }
.choice-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.plan-choice {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  min-height: 44px;
  padding: 9px;
  border: 1px solid var(--sheet-line);
  border-radius: 10px;
  background: #fff;
  cursor: pointer;
}
.plan-choice:has(input:checked) { border-color: var(--sheet-action); background: var(--sheet-wash); }
.plan-choice input { flex: none; width: 14px; height: 14px; margin: 3px 0 0; accent-color: var(--sheet-action); }
.choice-copy { display: grid; gap: 2px; min-width: 0; line-height: 1.35; }
.choice-copy strong { color: var(--sheet-ink); font-size: 14px; }
.choice-copy small, .period-note { color: var(--sheet-subtle); font-size: 12px; }
.week-choice .choice-copy small { font-variant-numeric: tabular-nums; }
.period-note { margin-top: 6px; line-height: 1.5; }
.plan-field { display: grid; gap: 5px; min-width: 0; color: var(--sheet-subtle); font-size: 12px; font-weight: 700; }
.plan-field input { width: 100%; min-width: 0; min-height: 44px; padding: 6px 8px; border: 1px solid var(--sheet-line); border-radius: 10px; background: #fff; color: var(--sheet-ink); font: inherit; font-size: 14px; }
.plan-choice:has(input:focus-visible), .plan-field input:focus-visible { outline: 2px solid var(--sheet-action); outline-offset: 2px; }
.schedule-task { display: grid; gap: 10px; min-width: 0; padding: 11px 9px; border: 1px solid var(--sheet-line); border-radius: 13px; background: var(--theme-wash, #f0f5ed); }
.schedule-heading { display: flex; align-items: center; justify-content: space-between; gap: 6px; }
.schedule-heading h3 { margin: 0; color: var(--sheet-action); font-size: 14px; }
.remove-task { min-height: 30px; padding: 0 7px; border-radius: 6px; background: transparent; color: var(--sheet-subtle); font-size: 12px; }
.remove-task:hover { text-decoration: underline; }
.weekday-grid { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 3px; }
.weekday-grid label { position: relative; cursor: pointer; }
.weekday-grid input { position: absolute; inset: 0; width: 100%; height: 100%; margin: 0; opacity: 0; cursor: pointer; }
.weekday-grid span { display: grid; place-items: center; min-height: 42px; border: 1px solid var(--sheet-line); border-radius: 7px; background: #fff; color: var(--sheet-subtle); font-size: 11px; font-weight: 740; white-space: nowrap; }
.weekday-grid input:checked + span { border-color: var(--sheet-action); background: var(--sheet-action); color: #fff; }
.plan-group:disabled .weekday-grid :is(label, input) { cursor: default; }
.weekday-grid input:focus-visible + span { outline: 2px solid var(--sheet-action); outline-offset: 2px; }
.add-task { justify-self: start; }
.form-error { flex: 1 0 100%; color: #93382f; font-size: 12px; }
.task-detail { padding: 13px; border-radius: 15px; background: var(--sheet-wash); }
.task-detail p { color: var(--sheet-subtle); font-size: 12px; }
.task-detail h3 { margin: 3px 0 12px; font-size: 17px; overflow-wrap: anywhere; }
.task-detail-progress { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 6px; margin-top: 7px; }
.task-detail-progress strong { color: var(--sheet-action); }
.window-list { display: flex; flex-wrap: wrap; gap: 5px 12px; margin: 9px 0 0; padding: 0; color: var(--sheet-action); font-size: 12px; list-style: none; }
.agenda-day { padding: 10px 0; border-bottom: 1px solid var(--sheet-line); }
.agenda-day h3 { margin: 0 0 5px; color: var(--sheet-action); font-size: 13px; }
.agenda-day small { color: var(--sheet-subtle); font-size: 11px; }
.agenda-day ul { display: grid; gap: 5px; margin: 0; padding: 0; list-style: none; }
.agenda-day li { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 10px; font-size: 13px; overflow-wrap: anywhere; }
.agenda-day li small { display: block; }
</style>

