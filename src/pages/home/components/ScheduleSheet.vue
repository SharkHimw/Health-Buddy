<script setup>
import { computed, defineAsyncComponent, ref, useId, watch } from 'vue'
import HealthSheet from '../../../components/shared/HealthSheet.vue'
import calendarIcon from '../../../assets/calendar.svg'
import { scheduleActivities } from '../../../data/schedule.js'
import { useScheduleReminders } from '../../../data/scheduleReminders.js'
import PetImage from '../../../components/shared/PetImage.vue'

const ScheduleActionPicker = defineAsyncComponent(() => import('./ScheduleActionPicker.vue'))
const SmartWorkoutSheet = defineAsyncComponent(() => import('./SmartWorkoutSheet.vue'))
const props = defineProps({
  schedule: { type: Object, required: true },
  request: { type: Function, required: true },
  repeatDaily: Boolean,
  sleepEnabled: Boolean,
})

const sheet = ref(null)
const reminderDialog = ref(null)
const { mode, changeMode, popup, issue, busy } = useScheduleReminders(props.schedule)
watch(popup, value => {
  if (value) reminderDialog.value.showModal()
  else reminderDialog.value.close()
}, { flush: 'post' })

async function selectReminder(event) {
  const select = event.target
  await changeMode(select.value)
  select.value = mode.value
}
const formId = useId()
const view = ref('today')
const previousTab = ref('today')
const name = ref('')
const selectedId = ref(null)
const notice = ref('')
const draft = ref(null)
const originalSlot = ref('')
const confirmingDelete = ref(false)
const error = ref('')
const items = computed(() => props.schedule.timeline.value)
const missing = computed(() => props.schedule.missing.value)
const drafting = computed(() => props.schedule.drafting.value)
const current = computed(() => drafting.value ? null : props.schedule.current.value)
const templates = computed(() => props.schedule.templates.value)
const hasSlots = computed(() => props.schedule.snapshot.value.length > 0)
const selected = computed(() => templates.value.find(item => item.id === selectedId.value))
const templateMissing = computed(() => selected.value ? props.schedule.missingForTemplate(selected.value.slots) : [])
const existing = computed(() => templates.value.find(item => item.name === name.value.trim()))
const preview = computed(() => props.schedule.preview(view.value === 'name'
  ? props.schedule.snapshot.value : selected.value?.slots ?? []))
const mainView = computed(() => view.value === 'today' || view.value === 'saved')
const replacing = computed(() => hasSlots.value && (view.value === 'new' || (view.value === 'preview' && selected.value)))
const title = computed(() => ({
  today: '时间表', saved: '时间表', name: '保存时间表', preview: '使用时间表',
  new: '新建时间表', slot: draft.value?.id ? '编辑时段' : '添加时段',
})[view.value])
const helpTopic = computed(() => {
  if (planning.value) return planner.value?.previewing ? 'method' : 'smart'
  return ['name', 'saved', 'preview'].includes(view.value) ? 'template' : 'slots'
})
const categories = { 运动: ['walk', 'run'], 饮食: ['meal'], 休息: ['rest'] }
const actionGroups = computed(() => {
  const category = draft.value.category
  const activities = categories[category].map(key => ({ value: 'activity:' + key, label: scheduleActivities[key].label }))
  const tasks = props.schedule.taskOptions.value
    .filter(task => category === '饮食' ? task.type === 'meal' : task.type !== 'meal')
    .map(task => ({ value: 'task:' + task.id, label: task.title }))
  return [
    { label: category, options: activities },
    ...(tasks.length ? [{ label: '今日任务', options: tasks }] : []),
  ]
})
function chooseCategory(category) {
  if (category === draft.value.category) return
  draft.value.category = category
  draft.value.choice = 'activity:' + categories[category][0]
  error.value = ''
}
const isActivity = computed(() => draft.value?.choice.startsWith('activity:'))
const dateFormat = new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' })
const dateLabel = computed(() => dateFormat.format(new Date(props.schedule.today.value + 'T12:00:00')))

function show(next, message = '') {
  if (mainView.value) previousTab.value = view.value
  view.value = next
  draft.value = null
  confirmingDelete.value = false
  error.value = ''
  notice.value = message
  sheet.value.focusTitle()
}

function templateSummary(slots) {
  if (!slots.length) return '旧版时间表，需补充必选时段'
  const labels = slots.slice(0, 3).map(slot => scheduleActivities[slot.action]?.label ?? slot.taskTitle ?? '任务')
  return `${slots.length} 个时段 · ${labels.join('、')}${slots.length > 3 ? '…' : ''}`
}

const planner = ref(null)
const planning = computed(() => view.value === 'planner')
const confirmExit = computed(() => {
  if (confirmingDelete.value || (planning.value && planner.value?.previewing)) return null
  const changed = draft.value ? originalSlot.value !== JSON.stringify(draft.value)
    : planning.value ? planner.value?.dirty : view.value === 'name' && name.value.trim()
  return changed ? { title: '放弃这次编辑？', message: '刚才填写的内容不会保存，原时间表保持不变。' } : null
})
function open(smart = false) {
  show(smart === true ? 'planner' : 'today')
  sheet.value.show()
}

function planned(count) {
  show('today', drafting.value ? `已将 ${count} 次运动加入草稿。` : `已将 ${count} 次运动加入今日安排。`)
}

function back() {
  if (confirmingDelete.value) confirmingDelete.value = false
  else if (planning.value && planner.value?.previewing) planner.value.back()
  else show(planning.value ? 'today' : previousTab.value)
}

function edit(item, startNew = false) {
  show(startNew ? 'new' : 'slot')
  const firstRequired = startNew ? (items.value.some(entry => entry.automatic) ? '休息' : '饮食') : missing.value[0]
  const category = item ? (item.action === 'rest' ? '休息' : (item.type ?? item.taskType) === 'meal' ? '饮食' : '运动')
    : firstRequired ?? '运动'
  draft.value = {
    id: item?.id,
    day: props.schedule.today.value,
    carried: item?.range.offset === 1,
    workout: item?.workout,
    sleep: !!item?.sleep,
    start: item?.start ?? '',
    end: item?.end ?? '',
    category,
    choice: item?.taskId && !item.unavailable ? 'task:' + item.taskId : 'activity:' + (item?.action ?? categories[category][0]),
    repeat: item ? item.repeat === true : props.repeatDaily,
    wasRepeating: item?.repeat === true,
  }
  originalSlot.value = JSON.stringify(draft.value)
}

function save() {
  const { id, day, start, end, choice, repeat, carried } = draft.value
  if (day !== props.schedule.today.value) {
    error.value = '日期已更新，请返回后重新安排今天的时段。'
    return
  }
  try {
    const starting = drafting.value || view.value === 'new'
    props.schedule.save({
      id, start, end, carried, sleep: draft.value.sleep, workout: draft.value.workout,
      action: isActivity.value ? choice.slice('activity:'.length) : undefined,
      taskId: choice.startsWith('task:') ? choice.slice('task:'.length) : undefined,
      repeat,
    }, view.value === 'new')
    show('today', starting && !drafting.value ? '时间表已生效。' : '')
  } catch (failure) {
    error.value = failure.message
  }
}

function finishDraft() {
  try {
    props.schedule.finishDraft()
    show('today', '时间表已生效。')
  } catch (failure) {
    error.value = failure.message
  }
}

function saveTemplate() {
  try {
    props.schedule.saveTemplate(name.value, existing.value?.id)
    show('saved', `已保存「${name.value.trim()}」`)
  } catch (failure) {
    error.value = failure.message
  }
}

function applyTemplate() {
  try {
    props.schedule.applyTemplate(selectedId.value, { asDraft: templateMissing.value.length > 0 })
    show('today', drafting.value ? '' : `已使用「${selected.value.name}」`)
  } catch (failure) {
    error.value = failure.message
  }
}

function remove() {
  try {
    if (view.value === 'preview') {
      props.schedule.deleteTemplate(selectedId.value)
      show('saved', '已删除，今天的安排保持不变。')
    } else {
      props.schedule.remove(draft.value.id)
      show('today')
    }
  } catch (failure) {
    confirmingDelete.value = false
    error.value = failure.message
  }
}

defineExpose({ open })
</script>

<template>
  <HealthSheet
    ref="sheet"
    class="schedule-sheet"
    :class="{ 'schedule-planning': planning }"
    :title="planning ? (planner?.previewing ? '今日运动安排' : '智能安排运动') : title"
    :subtitle="planning ? '' : dateLabel"
    :help="helpTopic"
    :busy="planning && planner?.busy"
    :can-go-back="!mainView"
    :fullscreen="planning"
    :confirm-exit="confirmExit"
    :dismissible="mainView"
    :resizable="mainView"
    @closed="planning && show('today')"
    @back="back"
  >
    <SmartWorkoutSheet v-if="planning" ref="planner" :schedule="schedule" :request="request"
      :form-id="formId" @focus-title="sheet.focusTitle()" @saved="planned" />
    <div v-if="mainView" class="sheet-segments schedule-tabs" role="group" aria-label="查看时间表">
      <button type="button" :aria-pressed="view === 'today'" @click="show('today')">今日安排</button>
      <button type="button" :aria-pressed="view === 'saved'" @click="show('saved')">已保存<span v-if="templates.length">{{ templates.length }}</span></button>
    </div>
    <p v-if="notice" class="schedule-notice" role="status">{{ notice }}</p>
    <template v-if="view === 'today'">
      <label class="reminder-setting">
        <span>时段开始时提醒</span>
        <select :value="mode" :disabled="busy" @change="selectReminder">
          <option value="off">关闭</option>
          <option value="app">应用内</option>
          <option value="system">应用内和系统</option>
        </select>
      </label>
      <p v-if="issue" class="slot-error" role="status">{{ issue }}</p>
      <p v-else-if="mode === 'system'" class="slot-hint">请保持页面打开。后台通知会显示时段名称，可能延迟。</p>
      <div v-if="drafting || (items.length && missing.length)" class="schedule-guide">
        <span v-if="missing.length" role="status">还需安排{{ missing.join('、') }}，补齐后生效。</span>
        <span v-else>必选时段已齐，可以使用这份安排。</span>
        <button v-if="drafting" type="button" @click="schedule.discardDraft(); show('today')">放弃草稿</button>
      </div>
      <table v-if="items.length" class="timeline">
        <colgroup><col class="time-column" /><col /></colgroup>
        <thead><tr><th scope="col">时间</th><th scope="col">
          <div class="action-heading">动作<button v-if="hasSlots && !drafting" type="button" @click="edit(null, true)"><span aria-hidden="true">＋ </span>新建时间表</button></div>
        </th></tr></thead>
        <tbody>
          <tr v-for="item in items" :key="item.key" :class="{ 'is-current': current?.key === item.key }">
            <td class="time-range">
              <span v-if="item.range.offset" class="day-marker">昨晚</span>
              <time :datetime="item.start">{{ item.start }}</time>
              <span class="time-dash" aria-label="到">–</span>
              <span v-if="item.end < item.start && !item.range.offset" class="day-marker">次日</span>
              <time :datetime="item.end">{{ item.end }}</time>
            </td>
            <td>
              <div v-if="item.automatic" class="timeline-action">
                <strong>{{ item.title }}</strong>
                <span class="timeline-meta"><span v-if="current?.key === item.key" class="now-label">现在</span>饮食计划自动带入</span>
              </div>
              <button v-else type="button" class="timeline-action timeline-edit" :aria-label="`编辑时段 ${item.start} 到 ${item.end}，${item.title}`" @click="edit(item)">
                <span class="timeline-copy">
                  <strong>{{ item.title }}</strong>
                  <span v-if="current?.key === item.key || item.repeat || item.done || item.note" class="timeline-meta">
                    <span v-if="current?.key === item.key" class="now-label">现在</span>
                    <span v-if="item.repeat">每天</span>
                    <span v-if="item.done">已完成</span>
                    <span v-if="item.note">{{ item.note }}</span>
                  </span>
                </span>
                <span class="edit-chevron" aria-hidden="true">›</span>
              </button>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-else class="timeline-empty">
        <img :src="calendarIcon" alt="" />
        <p><strong>今天还没有安排</strong></p>
      </div>
    </template>

    <template v-else-if="view === 'saved'">
      <ul v-if="templates.length" class="sheet-list">
        <li v-for="item in templates" :key="item.id">
          <button type="button" class="sheet-row" @click="selectedId = item.id; show('preview')">
            <span class="sheet-row-icon"><img :src="calendarIcon" alt="" width="22" /></span>
            <span class="sheet-row-copy">
              <strong>{{ item.name }}</strong>
              <small>{{ templateSummary(item.slots) }}</small>
            </span>
            <span class="edit-chevron" aria-hidden="true">›</span>
          </button>
        </li>
      </ul>
      <div v-else class="timeline-empty">
        <img :src="calendarIcon" alt="" />
        <strong>还没有保存的时间表</strong>
      </div>
    </template>

    <template v-else-if="view === 'name' || view === 'preview'">
      <form v-if="view === 'name'" :id="formId" class="slot-form" @submit.prevent="saveTemplate">
        <label>时间表名称
          <input v-model="name" type="text" maxlength="30" required placeholder="例如，上课日、周末" @input="error = ''" />
        </label>
        <p v-if="existing" class="slot-error" role="status">已有同名时间表，继续将覆盖原来的内容。</p>
      </form>
      <h3 v-else-if="selected" class="template-name">{{ selected.name }}</h3>
      <p v-else role="alert">这份时间表已删除，请返回重新选择。</p>
      <p v-if="view === 'preview' && templateMissing.length" class="slot-hint">还需安排{{ templateMissing.join('、') }}。可先载入草稿，补齐后生效。</p>
      <ul class="sheet-list">
        <li v-for="({ slot, title: label, note }, index) in preview" :key="index" class="preview-slot">
          <span>{{ slot.start }}–{{ slot.end }}<small v-if="slot.end < slot.start">{{ slot.day < schedule.today.value && !slot.repeat ? '昨晚开始' : '跨天' }}</small></span>
          <span><strong>{{ label }}</strong><small v-if="slot.repeat">每天重复</small><small v-if="note">{{ note }}</small></span>
        </li>
      </ul>
    </template>

    <form v-else-if="draft" :id="formId" class="slot-form" @submit.prevent="save">
      <div class="slot-times">
        <label>开始时间<input v-model="draft.start" type="time" required /></label>
        <label>结束时间<input v-model="draft.end" type="time" required /></label>
      </div>
      <p v-if="isActivity && draft.start && draft.end && draft.end < draft.start" class="slot-hint">这个时段会持续到次日 {{ draft.end }}。</p>

      <fieldset class="repeat-field">
        <legend>动作</legend>
        <div class="sheet-segments">
          <button v-for="(_, category) in categories" :key="category" type="button"
            :aria-pressed="draft.category === category" @click="chooseCategory(category)">{{ category }}</button>
        </div>
      </fieldset>
      <ScheduleActionPicker
        v-if="draft.category === '运动' || (draft.category === '饮食' && actionGroups.length > 1)"
        v-model="draft.choice" :groups="actionGroups" :label="draft.category === '运动' ? '运动方式' : '饮食安排'"
        @update:model-value="error = ''"
      />

      <fieldset v-if="draft.workout && schedule.taskOptions.value.some(t => t.type === 'exercise' && draft.choice === 'task:' + t.id)" class="repeat-field">
        <legend>本次运动</legend>
        <div class="sheet-segments">
          <label><input v-model="draft.workout" type="radio" value="walk" />步行</label>
          <label><input v-model="draft.workout" type="radio" value="run" />跑步</label>
        </div>
      </fieldset>
      <fieldset v-if="sleepEnabled && draft.category === '休息'" class="repeat-field">
        <legend>休息方式</legend>
        <div class="sheet-segments">
          <label><input v-model="draft.sleep" type="radio" :name="formId + '-sleep'" :value="false" />普通休息</label>
          <label><input v-model="draft.sleep" type="radio" :name="formId + '-sleep'" :value="true" />睡眠</label>
        </div>
      </fieldset>
      <fieldset v-if="isActivity" class="repeat-field">
        <legend>重复</legend>
        <div class="sheet-segments">
          <label><input v-model="draft.repeat" type="radio" :name="formId + '-repeat'" :value="false" />仅当天</label>
          <label><input v-model="draft.repeat" type="radio" :name="formId + '-repeat'" :value="true" />每天重复</label>
        </div>
      </fieldset>
    </form>

    <template #footer>
      <p v-if="error" class="slot-error" role="alert">{{ error }}</p>
      <p v-if="replacing && !confirmingDelete" class="replace-note">生效后将替换今天的手动时段及其每日重复设置，保留饮食计划。</p>
      <template v-if="planning">
        <p v-if="planner?.error" class="slot-error" role="alert">{{ planner.error }}</p>
        <button v-if="planner?.previewing" type="button" class="sheet-button" :class="{ 'timeline-button': !planner.primary }"
          :disabled="planner.busy" @click="back">重新调整</button>
        <button v-if="planner?.primary" class="sheet-button primary timeline-button" type="submit"
          :form="formId" :disabled="planner.busy">{{ planner.primary }}</button>
      </template>
      <template v-else-if="confirmingDelete">
        <p v-if="view === 'preview'" class="delete-question" role="status">删除这份已保存的时间表？今天的安排会保留。</p>
        <p v-else class="delete-question" role="status">{{ draft.wasRepeating ? '删除这个时段及其每天的安排？' : '删除这个时段？' }}</p>
        <button type="button" class="sheet-button" @click="confirmingDelete = false">取消删除</button>
        <button type="button" class="sheet-button danger" @click="remove">确认删除</button>
      </template>
      <template v-else-if="view === 'name'">
        <button type="submit" class="sheet-button primary" :form="formId" :disabled="!name.trim()">{{ existing ? '确认覆盖' : '保存' }}</button>
      </template>
      <template v-else-if="view === 'preview' && selected">
        <button type="button" class="delete-link" @click="confirmingDelete = true">删除时间表</button>
        <button type="button" class="sheet-button primary" @click="applyTemplate">{{ templateMissing.length ? '载入并补齐' : replacing ? '替换并使用' : '使用时间表' }}</button>
      </template>
      <template v-else-if="draft">
        <button v-if="draft.id" type="button" class="delete-link" @click="confirmingDelete = true">删除时段</button>
        <button type="submit" class="sheet-button primary" :form="formId">保存时段</button>
      </template>
      <div v-else-if="view === 'today'" class="today-actions" :class="{ compact: (hasSlots || drafting) && !(drafting && missing.length) }">
        <button class="sheet-button planner-entry" type="button" @click="show('planner')">
        智能安排运动
        </button>
        <button v-if="!hasSlots && !drafting" type="button" class="sheet-button primary" @click="edit(null, true)"><span aria-hidden="true">＋ </span>新建时间表</button>
        <button v-else-if="drafting && missing.length" type="button" class="sheet-button primary" @click="edit()">继续补齐{{ missing[0] }}时段</button>
        <template v-else>
          <button v-if="drafting" type="button" class="sheet-button" @click="finishDraft">使用时间表</button>
          <button v-else type="button" class="sheet-button" :disabled="!!missing.length" @click="name = ''; show('name')">保存时间表</button>
          <button type="button" class="sheet-button primary" @click="edit()"><span aria-hidden="true">＋ </span>添加时段</button>
        </template>
      </div>
      <button v-else-if="mainView" type="button" class="sheet-button primary" @click="edit(null, true)"><span aria-hidden="true">＋ </span>新建时间表</button>
      <button v-else type="button" class="sheet-button" @click="show('saved')">返回已保存</button>
    </template>
  </HealthSheet>
  <dialog ref="reminderDialog" class="editor reminder-dialog" aria-labelledby="reminder-heading" @close="popup = null">
    <template v-if="popup">
      <PetImage class="reminder-pet" pose="awake" alt="" />
      <p>时间表提醒 · {{ popup.start }}–{{ popup.end }}</p>
      <h2 id="reminder-heading">到「{{ popup.title }}」的时间了</h2>
      <button type="button" autofocus @click="popup = null">知道了</button>
    </template>
  </dialog>
</template>

<style scoped>
.schedule-sheet { text-align: start; }
.schedule-sheet.health-sheet--resizable { --sheet-compact: 69dvh; }
@media (max-width: 365px) {
  .schedule-planning :deep(.health-sheet-heading) { padding-inline: 12px; gap: 6px; }
  .schedule-planning :deep(.health-heading-copy h2) { font-size: 19px; }
  .schedule-planning :deep(.health-sheet-body), .schedule-planning :deep(.health-sheet-footer) { padding-inline: 12px; }
  .schedule-planning :deep(.sheet-button) { padding-inline: 9px; }
}
.schedule-sheet :deep(.health-icon-button) { width: 48px; height: 48px; }
.schedule-sheet :deep(.health-sheet-grip),
.schedule-sheet :deep(.sheet-button) { min-height: 48px; }
.schedule-sheet :deep(.health-sheet-body) { padding-top: 8px; }
.schedule-sheet .schedule-tabs { margin: 2px 0 6px; }
.schedule-sheet .schedule-tabs button { display: flex; align-items: center; justify-content: center; gap: 6px; min-height: 44px; font-size: 14px; }
.schedule-tabs span { padding: 0 6px; border-radius: 10px; color: white; background: var(--sheet-action); font-size: 12px; font-variant-numeric: tabular-nums; }
.reminder-setting { display: flex; align-items: center; justify-content: space-between; padding: 3px 6px 4px 10px; border-bottom: 1px solid var(--sheet-line); color: var(--sheet-ink); font-size: 14px; font-weight: 700; }
.reminder-setting select { padding: 6px; min-height: 42px; border: 0; color: var(--sheet-action); background: transparent; font: inherit; }
.reminder-setting select:focus-visible { outline: 2px solid var(--sheet-action); }
.reminder-dialog { text-align: center; }
.reminder-pet { width: 118px; height: 88px; object-fit: contain; }
.reminder-dialog p { color: var(--muted); margin: 0 0 5px; font-size: 14px; }
.reminder-dialog h2 { overflow-wrap: anywhere; }
.reminder-dialog button { width: 100%; min-height: 46px; margin-top: 18px; border-radius: 13px; background: var(--deep-leaf); color: white; font-weight: 750; }
.today-actions { width: 100%; display: grid; grid-template-columns: 1fr 1fr; gap: 7px; }
.today-actions.compact { grid-template-columns: 1.2fr 1fr 1fr; }
.today-actions .sheet-button { padding-inline: 4px; }
.today-actions .planner-entry { display: flex; align-items: center; justify-content: center; gap: 3px; background: var(--theme-tint, #e3efda); }
.planner-entry img { width: 34px; height: 32px; object-fit: contain; }
.compact .planner-entry img { display: none; }
@media (max-width: 365px) {
  .today-actions.compact .sheet-button { font-size: 13px; }
}
.timeline-button { flex: 1; }
.schedule-notice { padding: 8px 4px; color: var(--sheet-action); font-size: 14px; overflow-wrap: anywhere; }
.schedule-guide { display: flex; align-items: center; justify-content: space-between; gap: 6px; padding: 4px 10px; min-height: 40px; font-size: 13px; color: var(--sheet-subtle); }
.schedule-guide button { flex: none; min-height: 44px; padding: 0; color: var(--sheet-action); background: transparent; font-weight: 700; }
.action-heading { display: flex; align-items: center; justify-content: space-between; gap: 4px; }
.action-heading button { min-height: 44px; margin: -8px -6px -8px 0; padding: 0 6px; background: transparent; color: var(--sheet-action); font-size: 13px; font-weight: 750; }
.template-name { margin: 6px 0 10px; font-size: 18px; overflow-wrap: anywhere; }
.preview-slot { display: grid; grid-template-columns: 42% 1fr; gap: 6px; padding: 14px 4px; font-size: 14px; font-variant-numeric: tabular-nums; overflow-wrap: anywhere; }
.preview-slot small { display: block; margin-top: 3px; color: var(--sheet-subtle); font-size: 12px; }
.replace-note { flex-basis: 100%; color: var(--sheet-subtle); font-size: 13px; }
.timeline { width: 100%; table-layout: fixed; border-collapse: separate; border-spacing: 0; }
.time-column { width: 43%; }
.timeline th {
  padding: 8px 10px;
  color: var(--sheet-subtle);
  font-size: 12px;
  font-weight: 680;
  text-align: start;
}
.timeline td { border-top: 1px solid var(--sheet-line); }
.time-range {
  padding: 9px 4px 9px 10px;
  color: var(--sheet-ink);
  font-size: 14px;
  font-variant-numeric: tabular-nums;
  font-weight: 740;
  line-height: 1.45;
}
.day-marker { color: var(--sheet-subtle); font-size: 11px; font-weight: 600; }
.day-marker + time { margin-inline-start: 2px; }
.time-dash { padding-inline: 2px; color: var(--sheet-subtle); }
.timeline-action {
  display: grid;
  align-content: center;
  gap: 3px;
  min-height: 58px;
  padding: 8px 10px;
  color: var(--sheet-ink);
  text-align: start;
  overflow-wrap: anywhere;
}
.timeline-copy { display: grid; min-width: 0; gap: 3px; }
.timeline-action strong { font-size: 15px; }
.timeline-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 8px;
  align-items: baseline;
  color: var(--sheet-subtle);
  font-size: 12px;
}
.now-label { color: var(--sheet-action); font-weight: 800; }
.now-label::before { display: inline-block; width: 6px; height: 6px; margin-inline-end: 4px; border-radius: 50%; background: currentColor; content: ''; }
.timeline-edit { grid-template-columns: minmax(0, 1fr) auto; align-items: center; width: 100%; border-radius: 9px; background: transparent; }
.edit-chevron { color: var(--sheet-subtle); font: 22px/1 system-ui, sans-serif; }
.timeline .is-current td { border-color: transparent; background: var(--sheet-wash); }
.timeline .is-current td:first-child { border-radius: 10px 0 0 10px; }
.timeline .is-current td:last-child { border-radius: 0 10px 10px 0; }
.timeline-empty { display: grid; justify-items: center; gap: 7px; padding: 24px 8px; color: var(--sheet-subtle); text-align: center; font-size: 14px; }
.timeline-empty img { width: 34px; height: 34px; margin-bottom: 5px; }
.timeline-empty strong { color: var(--sheet-ink); font-size: 16px; }
.slot-form { display: grid; gap: 14px; padding-block: 6px; }
.slot-form label { display: grid; min-width: 0; gap: 6px; font-size: 14px; font-weight: 700; }
.slot-times { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.slot-form input:is([type='time'], [type='text']) {
  width: 100%;
  min-width: 0;
  min-height: 48px;
  padding: 8px;
  border: 1px solid var(--sheet-line);
  border-radius: 11px;
  color: var(--sheet-ink);
  background: white;
  font-size: 16px;
}
.slot-hint { color: var(--sheet-subtle); font-size: 13px; }
.repeat-field { min-width: 0; margin: 0; padding: 0; border: 0; }
.repeat-field legend { margin-bottom: 6px; padding: 0; font-size: 14px; font-weight: 700; }
.repeat-field .sheet-segments { margin: 0; }
.repeat-field .sheet-segments label { min-height: 48px; }
.delete-question { flex-basis: 100%; color: var(--sheet-ink); font-size: 14px; }
.delete-link { min-height: 48px; margin-inline-end: auto; padding: 0 8px; border-radius: 8px; color: #93382f; background: transparent; font-size: 14px; font-weight: 720; }
.slot-error { flex-basis: 100%; color: #93382f; font-size: 14px; }
.schedule-sheet :deep(:is(button, input):focus-visible) { outline: 2px solid var(--sheet-action); outline-offset: -2px; }
</style>
