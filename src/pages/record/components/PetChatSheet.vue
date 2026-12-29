<script setup>
import { computed, inject, nextTick, onUnmounted, ref, watch } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import { petAppearanceKey } from '../../../data/pets.js'
import calendarIcon from '../../../assets/calendar.svg'
import sportIcon from '../../../assets/sport.svg'
import ChatBatterySheet from './ChatBatterySheet.vue'
import { useChatBattery } from '../../../data/chatBattery.js'
import ChatTools from './ChatTools.vue'
import ChatResult from './ChatResult.vue'
import PlanDraftCard from './PlanDraftCard.vue'
import { chatPlanKey, cleanDraft, draftCommand, planRange } from '../../../data/chatPlan.js'
import { planWeekStart } from '../../../data/healthLog.js'

const props = defineProps({
  petName: { type: String, required: true },
  backLabel: { type: String, default: '返回' },
  chatApi: { type: Object, required: true },
})
const emit = defineEmits(['review-plan'])
const appearance = inject(petAppearanceKey, null)
const voices = {
  GOOSE: { hello: '嘎，翅膀挥起来啦！', pats: ['嘎嘎，再摸一下嘛！', '翅膀借你抱一下！', '头顶的呆毛又翘起来啦！'] },
  CAT: { hello: '喵，伸个懒腰来啦！', pats: ['呼噜呼噜……就是这里。', '喵，蹭蹭你的手心！', '小爪子也和你碰一下。'] },
  RABBIT: { hello: '蹦蹦！耳朵竖好啦。', pats: ['耳朵轻轻抖了两下！', '把毛茸茸的脑袋凑过来啦。', '蹦一下，接住你的摸摸！'] },
}
const voice = computed(() => voices[appearance?.species] ?? voices.GOOSE)
const suggestions = [
  { text: '帮我看看最近一周的运动记录', icon: 'M4 19h16M6 15v-4m6 4V5m6 10V8' },
  { text: '帮我安排下周的散步、三餐和早睡', icon: 'M4 5h16v15H4zM4 10h16M8 3v4m8-4v4m-8 8 3 2 5-5' },
  { text: '今天下雨，在家能做什么？', icon: 'M3 12a9 9 0 0 1 18 0q-3-3-6 0-3-3-6 0-3-3-6 0Zm9-9V2m0 9v7a2.5 2.5 0 0 0 5 0' },
  { text: '今天有点累，想歇一歇', icon: 'M20 14A9 9 0 0 1 10 4a8.5 8.5 0 1 0 10 10ZM17 3v5m-2.5-2.5h5' },
]
const tools = [
  { mode: 'analysis', label: '分析运动', icon: sportIcon },
  { mode: 'plan', label: '大计划', icon: calendarIcon },
]
const MAX_INPUT_LENGTH = 1500
const MAX_HISTORY = 12
const dialog = ref(null)
const visible = ref(false)
const phone = ref(null)
const { battery, charging, countdown, offline, failure, refresh, requirePower } = useChatBattery(props.chatApi, visible)
async function recharge() {
  if (pending.value || charging.value) return
  await refresh(true)
  if (!failure.value) error.value = ''
}
const thread = ref(null)
const options = ref(null)
const input = ref(null)
const back = ref(null)
const entries = ref([])
const history = []
const draft = ref('')
const pending = ref('')
const pendingQuestion = ref('')
const toolMode = ref('')
const error = ref('')
const openedAt = ref(null)
let patCount = 0
let nextPlan

const session = inject(chatPlanKey, null)
const plan = computed(() => session?.state.value)
const activeCard = ref(null)
const activeAsk = ref(null)
const resuming = ref(false)
const shareNext = ref(false)
const today = ref('')
const showPlan = computed(() => !!plan.value?.draft)
const planExpired = computed(() => showPlan.value && planRange(plan.value.draft)[1] < today.value)

function addPlanCard(current, before) {
  if (!current?.draft) return
  const rows = current.draft.tasks ?? [current.draft]
  const prior = before?.tasks ?? (before ? [before] : [])
  const changed = []
  if (prior.length) rows.forEach((row, i) => {
    if (!prior.some(old => JSON.stringify(old) === JSON.stringify(row))) changed.push(i)
  })
  const removed = prior.length > rows.length ? prior.filter(old => !rows.some(row => row.title === old.title)).map(row => row.title) : []
  today.value = session.today()
  append({ card: { draft: current.draft, version: current.version, edition: current.edition || 1, id: current.id, changed, removed, seen: today.value } })
  activeCard.value = entries.value.at(-1).card
  activeAsk.value = null
  resuming.value = false
  scrollToLatest('result')
}

function resumePlan() {
  error.value = ''
  resuming.value = false
  const current = plan.value
  toolMode.value = ''
  if (!current) return
  if (current.draft) addPlanCard(current)
  if (current.question) askOptions(current.question)
}

function askOptions(content) {
  append({ role: 'assistant', content, options: true })
  activeAsk.value = entries.value.at(-1)
  scrollToLatest('result')
}

function errorMessage(failure) {
  error.value = failure.message || '暂时没能完成，请再试一次。'
  if (plan.value && (activeCard.value?.version !== plan.value.version || activeCard.value?.id !== plan.value.id)) {
    resuming.value = true
    activeCard.value = null
  }
}

function requireCurrent(card) {
  if (!card || card !== activeCard.value || card.id !== plan.value?.id || card.version !== plan.value.version)
    throw new Error('请先查看最新版本的草稿。')
  session.guard(card.version)
}

async function saveCard(card) {
  requireCurrent(card)
  const day = session.today()
  if (card.seen !== day || plan.value.day !== day && !card.dateConfirmed) {
    today.value = day
    card.seen = day
    card.dateConfirmed = true
    throw new Error('日期有变化，已保留原计划日期。请核对后再确认创建。')
  }
  pending.value = '正在保存计划'
  try {
    const saved = await session.save(card.version)
    activeCard.value = null
    activeAsk.value = null
    resuming.value = !!plan.value
    history.length = 0
    append({ role: 'assistant', content: saved.previous ? '这份计划之前已创建，以下是已保存的内容。新改动可在「管理计划」里编辑。' : '已经保存到「我的计划」啦。' },
      { card: { ...saved, savedId: saved.id } })
    scrollToLatest('result')
  } finally { pending.value = '' }
}

function openEditor(card) {
  let current = card
  function apply(raw) {
    requireCurrent(current)
    const edited = cleanDraft(raw)
    if (JSON.stringify(edited) === JSON.stringify(current.draft)) return
    const updated = session.change(edited, null, current.version)
    addPlanCard(updated, current.draft)
    current = activeCard.value
  }
  emit('review-plan', { draft: card.draft, bridge: {
    apply,
    async save(raw) {
      apply(raw)
      await saveCard(current)
    },
    failed(message) { errorMessage(new Error(message + ' 已保留上一版草稿。')) },
  } })
}

async function planAction(action, card = activeCard.value, text = '') {
  if (pending.value || !session) return
  error.value = ''
  try {
    if (action === 'view') return emit('review-plan', { savedId: card.savedId })
    if (action === 'manage') return emit('review-plan', { manage: card.draft.period })
    if (text) {
      draft.value = ''
      append({ role: 'user', content: text })
    }
    if (action === 'cancel') {
      session.discard(plan.value.version)
      activeCard.value = null
      activeAsk.value = null
      resuming.value = false
      shareNext.value = false
      history.length = 0
      append({ role: 'assistant', content: '这份草稿已取消，没有改动已保存的计划。' })
      return scrollToLatest()
    }
    if (action === 'review') return resumePlan()
    requireCurrent(card)
    if (action === 'regenerate') {
      requirePower(12)
      return send('保留我的要求，重新生成整份草稿。')
    }
    if (action === 'editor') return openEditor(card)
    if (action === 'undo') {
      const previous = session.undo(card.version)
      append({ role: 'assistant', content: '已撤销上一次修改。' })
      return addPlanCard(previous, card.draft)
    }
    if (action === 'save') return await saveCard(card)
  } catch (failure) { errorMessage(failure) }
}

function handleCommand(question) {
  if (!session) return false
  const command = draftCommand(question)
  if (!command) return false
  if (!plan.value) {
    if (command !== 'save') return false
    draft.value = ''
    append({ role: 'user', content: question }, { role: 'assistant', content: '当前没有待保存的草稿。想安排一周，还是定个阶段目标？' })
    scrollToLatest()
  } else if (command === 'save' && !showPlan.value) {
    draft.value = ''
    append({ role: 'user', content: question }, { role: 'assistant', content: '草稿还没生成，先把下面的要求补充一下吧。' })
    resumePlan()
  } else if (command === 'save' && (!activeCard.value || entries.value.at(-1)?.card !== activeCard.value)) {
    draft.value = ''
    append({ role: 'user', content: question }, { role: 'assistant', content: '先核对一下最新版，再点「确认创建」就能保存。' })
    resumePlan()
  } else if (command === 'cancel' || command === 'review' || showPlan.value) {
    void planAction(command, activeCard.value, question)
  } else return false
  return true
}

function acceptAnswer(answer, version, shared) {
  const before = plan.value?.draft
  if (answer.draft) {
    const changed = session.change(answer.draft, shared ? null : answer.brief, version)
    append({ role: 'assistant', content: answer.reply })
    addPlanCard(changed, before)
  } else if (answer.topic === 'ask') {
    session.change(null, shared ? null : answer.brief, version, shared ? '还需要补充计划要求，请告诉我你想怎么安排。' : answer.reply)
    activeCard.value = null
    askOptions(answer.reply)
    resuming.value = false
  } else {
    append({ role: 'assistant', content: answer.reply })
    if (answer.topic === 'review' && before) addPlanCard(plan.value)
  }
}

function timeLabel(date) {
  const time = date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  return (date.toDateString() === new Date().toDateString() ? '今天' : (date.getMonth() + 1) + '月' + date.getDate() + '日') + ' ' + time
}

function append(...items) {
  const now = new Date()
  const last = entries.value.at(-1)?.at ?? openedAt.value
  if (last && now - last >= 300000) items[0].showTime = true
  for (const entry of items) entries.value.push({ ...entry, at: now })
}

function scrollToLatest(target) {
  nextTick(() => {
    const body = thread.value
    if (!visible.value || !body) return
    const item = target === 'options' ? options.value : target === 'result' ? body.lastElementChild : null
    if (item) body.scrollTop += item.getBoundingClientRect().top - body.getBoundingClientRect().top - 12
    else body.scrollTop = body.scrollHeight
  })
}

// 软键盘可能只改变可视视口，不改变布局视口。
function sizeChat() {
  const viewport = window.visualViewport
  if (!dialog.value || !viewport || viewport.scale !== 1) return
  dialog.value.style.height = viewport.height + 'px'
  dialog.value.style.top = viewport.offsetTop + 'px'
  if (document.activeElement === input.value) scrollToLatest()
}

function detachViewport() {
  window.visualViewport?.removeEventListener('resize', sizeChat)
  window.visualViewport?.removeEventListener('scroll', sizeChat)
}
onUnmounted(detachViewport)

function show() {
  if (session && !pending.value) {
    session.read()
    today.value = session.today()
    resuming.value = !!plan.value
    activeCard.value = null
    activeAsk.value = null
    shareNext.value = false
  }
  if (!openedAt.value) openedAt.value = new Date()
  if (!dialog.value.open) dialog.value.showModal()
  visible.value = true
  sizeChat()
  window.visualViewport?.addEventListener('resize', sizeChat)
  window.visualViewport?.addEventListener('scroll', sizeChat)
  nextTick(() => {
    resizeInput()
    back.value?.focus({ preventScroll: true })
  })
  scrollToLatest(toolMode.value ? 'options' : '')
}

function close() {
  if (pending.value === '正在保存计划' || charging.value) return
  visible.value = false
  input.value?.blur()
}

function finishClose() {
  detachViewport()
  dialog.value.close()
  if (nextPlan) {
    emit('review-plan', nextPlan)
    nextPlan = null
  }
}

function resizeInput() {
  if (!input.value) return
  input.value.style.height = 'auto'
  input.value.style.height = input.value.scrollHeight + 2 + 'px'
}
watch(draft, resizeInput, { flush: 'post' })

async function send(text = draft.value) {
  const question = text.trim()
  if (!question || pending.value || question.length > MAX_INPUT_LENGTH) return
  if (handleCommand(question)) {
    shareNext.value = false
    return
  }
  const current = plan.value
  const shared = shareNext.value
  shareNext.value = false
  const message = { role: 'user', content: question }
  const context = [...history.slice(-MAX_HISTORY), message]
  const wasFocused = input.value?.matches(':focus')
  draft.value = ''
  toolMode.value = ''
  pending.value = current && /计划|草稿|安排|改成|换到|调整/.test(question) ? '正在整理草稿' : '正在输入'
  pendingQuestion.value = question
  error.value = ''
  scrollToLatest()

  try {
    const turn = session ? {
      today: session.today(), draft: current?.draft, brief: current?.brief || current?.question?.slice(0, 240), shareWorkouts: shared,
    } : undefined
    const answer = await props.chatApi.send(context, entries.value.at(-1), turn, () => requirePower(4))
    // 统计卡片只在界面展示，避免把运动记录混入下一轮普通聊天。
    if (answer.summary) {
      append(message, { result: answer, local: true, question: answer.fromInvitation ? undefined : question })
      return
    }
    const reply = { role: 'assistant', content: typeof answer === 'string' ? answer : answer.reply }
    if (session && typeof answer === 'object') {
      session.guard(current?.version)
      append(message)
      try { acceptAnswer(answer, current?.version, shared) }
      catch (failure) { entries.value.pop(); throw failure }
    } else append(message, reply)
    if (!shared) {
      history.push(message, reply)
      if (history.length > MAX_HISTORY) history.splice(0, history.length - MAX_HISTORY)
    }
  } catch (failure) {
    errorMessage(failure)
    draft.value = question
  } finally {
    pending.value = ''
    refresh()
    pendingQuestion.value = ''
    scrollToLatest(entries.value.at(-1)?.card ? 'result' : '')
    await nextTick()
    if (wasFocused && visible.value) input.value?.focus({ preventScroll: true })
  }
}

function pat() {
  if (pending.value) return
  toolMode.value = ''
  const pats = voice.value.pats
  append({ pat: true, content: pats[patCount++ % pats.length] })
  scrollToLatest()
}

function toggleTool(mode) {
  if (pending.value) return
  shareNext.value = false
  error.value = ''
  toolMode.value = toolMode.value === mode ? '' : mode
  if (toolMode.value) scrollToLatest('options')
}

async function runTool(label, cost, request) {
  if (pending.value) return
  shareNext.value = false
  pending.value = label
  error.value = ''
  scrollToLatest()
  try {
    requirePower(cost)
    const version = plan.value?.version
    const answer = await request()
    if (session && answer.draft) {
      const raw = { ...answer.draft }
      if (raw.period === 'week') raw.weekStart = planWeekStart(raw.weekOffset)
      acceptAnswer({ ...answer, draft: raw, brief: '' }, version, false)
    } else append({ result: answer })
    toolMode.value = ''
    scrollToLatest('result')
  } catch (failure) {
    error.value = failure.message || '暂时没能完成，请重试。'
  } finally {
    refresh()
    pending.value = ''
  }
}

function analyze(days, question) {
  return runTool('正在翻运动记录', 8, () => props.chatApi.analyzeWorkouts(days, question))
}

function generate(request, dates) {
  return runTool('正在写大计划', 12, async () => {
    const result = await props.chatApi.generatePlan(request)
    return { ...result, draft: { ...result.draft, ...dates } }
  })
}

function reviewPlan(draftPlan) {
  if (pending.value) return
  nextPlan = draftPlan
  close()
}

function handleEnter(event) {
  if (event.shiftKey || event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  send()
}

defineExpose({ show })
</script>

<template>
  <dialog ref="dialog" class="pet-chat" :aria-label="'和' + petName + '聊天'" @cancel.prevent="close" @click.self="close">
    <Transition name="chat-slide" @after-leave="finishClose">
      <section v-show="visible" class="conversation">
        <header class="chat-bar">
          <button ref="back" class="back" type="button" :aria-label="backLabel" @click="close">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 5-7 7 7 7" /></svg>
          </button>
          <span class="avatar"><PetImage pose="avatar" alt="" /></span>
          <div class="identity">
            <h2 :title="petName">{{ petName }}</h2>
            <p>{{ offline ? '手机电量不足' : 'AI 宠物伙伴' }}</p>
          </div>
          <button type="button" class="phone-level" :class="{ low: battery?.level < 20 }"
            :aria-label="'手机电量 ' + (failure || !battery ? '查看详情' : battery.level + '%')" aria-haspopup="dialog"
            @click="phone.show()">
            <span class="cell" aria-hidden="true"><i :style="{ width: (battery?.level ?? 0) + '%' }"></i></span>
            {{ failure || !battery ? '—' : battery.level + '%' }}
            <i v-if="battery?.reserve" class="bonus" aria-label="有备用电量"></i>
          </button>
          <button class="pat" type="button" :disabled="Boolean(pending)" :aria-label="'摸摸' + petName" @click="pat">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M4 16v-6a1.5 1.5 0 0 1 3 0v3-8a1.5 1.5 0 0 1 3 0v6-8a1.5 1.5 0 0 1 3 0v8-6.5a1.5 1.5 0 0 1 3 0V13l2.5-2.7c1.6-1.7 3.6.1 2.4 2L17 19q-2.1 3-6 3-6 0-7-6Z" />
            </svg>摸摸
          </button>
        </header>

        <div ref="thread" class="chat-thread" role="log" aria-label="聊天消息">
          <div class="pet-scene">
            <time v-if="openedAt">{{ timeLabel(openedAt) }}</time>
            <div class="welcome">
              <PetImage class="welcome-pet" pose="awake" :alt="petName" />
              <p class="speech">{{ voice.hello }}<br />今天想跟我聊点什么呀？</p>
            </div>
          </div>
          <div v-if="!offline && !resuming && !entries.length && !pending && !toolMode && !draft" class="suggestions" role="group" aria-label="快捷提问">
            <button v-for="question in suggestions" :key="question.text" type="button" @click="send(question.text)">
              <svg viewBox="0 0 24 24" aria-hidden="true"><path :d="question.icon" /></svg>
              <span>{{ question.text }}</span>
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6" /></svg>
            </button>
          </div>

          <template v-for="(entry, index) in entries" :key="index">
            <time v-if="entry.showTime">{{ timeLabel(entry.at) }}</time>
            <p v-if="entry.pat" class="pat-event">你摸了摸{{ petName }}的头</p>
            <PlanDraftCard v-if="entry.card" :card="entry.card" :active="activeCard === entry.card"
              :can-undo="!!plan?.past.length" :busy="!!pending" :outdated="planExpired"
              @action="action => planAction(action, entry.card)" />
            <div v-else-if="entry.role === 'user'" class="line user">
              <p class="bubble">{{ entry.content }}</p>
            </div>
            <div v-else class="line" :class="{ report: entry.result }">
              <span class="avatar"><PetImage pose="avatar" :alt="petName" /></span>
              <ChatResult
                v-if="entry.result"
                :result="entry.result"
                :local="entry.local"
                :busy="Boolean(pending)"
                @analyze="analyze(entry.result.summary.days, entry.question)"
                @review="reviewPlan"
              />
              <p v-else class="bubble">{{ entry.content }}</p>
            </div>
            <div v-if="entry === activeAsk && !pending" class="plan-choices">
              <button v-for="choice in ['按你推荐的安排', '下周的周计划', '两周阶段目标']" :key="choice" type="button" @click="send(choice)">{{ choice }}</button>
              <button type="button" @click="planAction('cancel')">取消</button>
            </div>
          </template>
          <div v-if="resuming && plan" class="resume-plan">
            <strong>{{ plan.draft?.title || '还有一份计划待补充' }}</strong>
            <p>未保存 · {{ plan.draft ? planRange(plan.draft).join(' 至 ') : plan.question }}</p>
            <div class="plan-choices">
              <button type="button" @click="resumePlan">继续编辑</button>
              <button type="button" @click="planAction('cancel')">放弃草稿</button>
            </div>
          </div>
          <div v-if="pendingQuestion" class="line user"><p class="bubble">{{ pendingQuestion }}</p></div>
          <div v-if="toolMode" id="chat-tool-options" ref="options" class="chat-options">
            <ChatTools :mode="toolMode" :busy="Boolean(pending)" @analyze="analyze" @generate="generate" />
          </div>
          <div v-if="pending" class="line" role="status">
            <span class="avatar"><PetImage pose="avatar" :alt="petName" /></span>
            <p class="bubble typing">{{ pending }}<span aria-hidden="true">•••</span></p>
          </div>
        </div>

        <form class="composer" @submit.prevent="send()">
          <button v-if="battery && battery.level < 20" type="button" class="power-note" @click="phone.show()">
            <span>{{ offline ? '电量不足，AI 暂时离线' : '手机电量偏低' }} · {{ countdown }} 后充满</span>
            <strong>{{ battery.reserve ? '备用 ' + battery.reserve + '%' : '详情' }} ›</strong>
          </button>
          <p v-if="error" class="chat-error" role="alert">{{ error }}</p>
          <p v-if="session?.warning.value" class="chat-error">{{ session.warning.value }}</p>
          <label v-if="session && (shareNext || (!toolMode && (activeAsk || (showPlan && draft) || /计划|安排|目标/.test(draft))))" class="share-turn">
            <input v-model="shareNext" type="checkbox" :disabled="!!pending" />
            仅本次向 DeepSeek 分享近 14 天运动统计摘要
          </label>
          <div class="tools" role="group" aria-label="健康工具">
            <button
              v-for="tool in tools" :key="tool.mode" type="button"
              :aria-expanded="toolMode === tool.mode"
              :aria-controls="toolMode === tool.mode ? 'chat-tool-options' : undefined"
              :disabled="Boolean(pending)" @click="toggleTool(tool.mode)"
            ><img :src="tool.icon" alt="" />{{ tool.label }}</button>
            <button v-if="plan && !resuming && (!activeCard || entries.at(-1)?.card !== activeCard)" type="button" :disabled="!!pending" @click="resumePlan">回到草稿</button>
          </div>
          <div class="chat-entry">
            <textarea
              ref="input" v-model="draft" rows="1" enterkeyhint="send"
              :maxlength="MAX_INPUT_LENGTH" :readonly="Boolean(pending)"
              aria-label="聊天输入" :placeholder="offline ? '仍可查看统计、保存草稿' : '和' + petName + '说点什么…'"
              @keydown.enter="handleEnter" @focus="scrollToLatest()"
            ></textarea>
            <button class="send" type="submit" aria-label="发送" :disabled="Boolean(pending) || !draft.trim()" @mousedown.prevent>
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 20V4m-7 7 7-7 7 7" /></svg>
            </button>
          </div>
          <p class="notice">DeepSeek 会收到对话、宠物状态和当前草稿，请勿填写隐私。</p>
        </form>
      </section>
    </Transition>
    <ChatBatterySheet ref="phone" :pet-name="petName" :battery="battery" :countdown="countdown"
      :failure="failure" :busy="charging" @refresh="refresh()" @recharge="recharge" />
  </dialog>
</template>

<style scoped src="../../../components/shared/pet-scene.css"></style>
<style scoped src="./pet-chat.css"></style>
