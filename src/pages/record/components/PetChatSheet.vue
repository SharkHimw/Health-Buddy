<script setup>
import { nextTick, ref } from 'vue'
import HealthSheet from '../../../components/shared/HealthSheet.vue'
import PetImage from '../../../components/shared/PetImage.vue'
import calendarIcon from '../../../assets/calendar.svg'
import sportIcon from '../../../assets/sport.svg'
import ChatTools from './ChatTools.vue'
import ChatResult from './ChatResult.vue'

const props = defineProps({
  chatApi: { type: Object, required: true },
})
const emit = defineEmits(['review-plan'])

const MAX_INPUT_LENGTH = 1500
const MAX_HISTORY = 12
const sheet = ref(null)
const thread = ref(null)
const options = ref(null)
const input = ref(null)
const entries = ref([])
const history = []
const draft = ref('')
const pending = ref('')
const pendingQuestion = ref('')
const toolMode = ref('')
const error = ref('')
let open = false

function scrollToLatest(target) {
  nextTick(() => {
    if (!open) return
    const body = thread.value?.closest('.health-sheet-body')
    if (!body) return
    const item = target === 'options' ? options.value : target === 'result' ? thread.value.lastElementChild : null
    if (item) {
      body.scrollTop += item.getBoundingClientRect().top - body.getBoundingClientRect().top - 14
    } else {
      body.scrollTop = body.scrollHeight
    }
  })
}

function show() {
  open = true
  sheet.value.show()
  scrollToLatest()
}

async function send() {
  const question = draft.value.trim()
  if (!question || pending.value || question.length > MAX_INPUT_LENGTH) return

  const message = { role: 'user', content: question }
  const context = [...history.slice(-MAX_HISTORY), message]
  draft.value = ''
  toolMode.value = ''
  pending.value = '正在回复…'
  pendingQuestion.value = question
  error.value = ''
  scrollToLatest()

  try {
    const reply = { role: 'assistant', content: await props.chatApi.send(context) }
    history.push(message, reply)
    if (history.length > MAX_HISTORY) history.splice(0, history.length - MAX_HISTORY)
    entries.value.push(message, reply)
  } catch (failure) {
    error.value = failure.message || '消息发送失败，请重试。'
    draft.value = question
  } finally {
    pending.value = ''
    pendingQuestion.value = ''
    scrollToLatest()
    await nextTick()
    if (open) input.value?.focus({ preventScroll: true })
  }
}

function toggleTool(mode) {
  if (pending.value) return
  error.value = ''
  toolMode.value = toolMode.value === mode ? '' : mode
  if (toolMode.value) {
    scrollToLatest('options')
    nextTick(() => options.value?.querySelector('select')?.focus({ preventScroll: true }))
  }
}

async function runTool(label, request) {
  if (pending.value) return
  pending.value = label
  error.value = ''
  try {
    entries.value.push({ result: await request() })
    toolMode.value = ''
    scrollToLatest('result')
  } catch (failure) {
    error.value = failure.message || '暂时没能完成，请重试。'
  } finally {
    pending.value = ''
  }
}

function analyze(days) {
  return runTool('正在分析运动记录…', () => props.chatApi.analyzeWorkouts(days))
}

function generate(request, dates) {
  return runTool('正在起草大计划…', async () => {
    const result = await props.chatApi.generatePlan(request)
    return { ...result, draft: { ...result.draft, ...dates } }
  })
}

function reviewPlan(draftPlan) {
  if (pending.value) return
  sheet.value.close()
  emit('review-plan', draftPlan)
}

function handleEnter(event) {
  if (event.shiftKey || event.isComposing) return
  event.preventDefault()
  send()
}

defineExpose({ show })
</script>

<template>
  <HealthSheet
    ref="sheet"
    class="pet-chat-sheet"
    :class="{ 'chat-expanded': toolMode || entries.length || pending }"
    title="健康宠物伙伴"
    subtitle="由 DeepSeek 提供 AI 回复"
    @closed="open = false"
  >
    <div ref="thread" class="chat-thread" role="log" aria-label="聊天消息">
      <section class="chat-greeting" aria-label="聊天介绍">
        <div class="greeting-copy">
          <h3>今天想聊什么？</h3>
          <p>聊聊运动、饮食记录或作息，也可以从一份运动分析开始。</p>
        </div>
        <PetImage pose="awake" alt="" />
      </section>
      <template v-for="(entry, index) in entries" :key="index">
        <ChatResult v-if="entry.result" :result="entry.result" :busy="Boolean(pending)" @review="reviewPlan" />
        <div v-else class="chat-line" :class="entry.role">
          <span class="chat-sender">{{ entry.role === 'user' ? '你' : 'AI 伙伴' }}</span>
          <p class="chat-bubble">{{ entry.content }}</p>
        </div>
      </template>
      <template v-if="pendingQuestion">
        <div class="chat-line user">
          <span class="chat-sender">你</span>
          <p class="chat-bubble">{{ pendingQuestion }}</p>
        </div>
      </template>
    </div>
    <div v-if="toolMode" id="chat-tool-options" ref="options" class="chat-options">
      <ChatTools :mode="toolMode" :busy="Boolean(pending)" @analyze="analyze" @generate="generate" />
    </div>
    <p v-if="pending" class="chat-wait" role="status">{{ pending }}</p>

    <template #footer>
      <form class="chat-form" @submit.prevent="send">
        <p v-if="error" class="chat-error" role="alert">{{ error }}</p>
        <div class="chat-tools" role="group" aria-label="健康工具">
          <button
            type="button"
            :aria-expanded="toolMode === 'analysis'"
            :aria-controls="toolMode === 'analysis' ? 'chat-tool-options' : undefined"
            :disabled="Boolean(pending)"
            @click="toggleTool('analysis')"
          ><img :src="sportIcon" alt="" />分析运动</button>
          <button
            type="button"
            :aria-expanded="toolMode === 'plan'"
            :aria-controls="toolMode === 'plan' ? 'chat-tool-options' : undefined"
            :disabled="Boolean(pending)"
            @click="toggleTool('plan')"
          ><img :src="calendarIcon" alt="" />大计划</button>
        </div>
        <div class="chat-entry">
          <textarea
            ref="input"
            v-model="draft"
            rows="1"
            :maxlength="MAX_INPUT_LENGTH"
            :disabled="Boolean(pending)"
            aria-label="聊天输入"
            placeholder="聊聊你的健康日常…"
            @keydown.enter="handleEnter"
          ></textarea>
          <button type="submit" class="sheet-button primary" :disabled="Boolean(pending) || !draft.trim()">发送</button>
        </div>
        <p class="chat-note">请勿在聊天中填写个人信息。</p>
      </form>
    </template>
  </HealthSheet>
</template>

<style scoped>
.pet-chat-sheet {
  --sheet-surface: #f6f8f1;
  --sheet-action: #315a3d;
  --sheet-line: #d2e1ca;
  height: min(360px, 86dvh);
}
.pet-chat-sheet.chat-expanded { height: min(740px, 86dvh); }
.pet-chat-sheet :deep(.health-sheet-frame) { height: 100%; }
.pet-chat-sheet :deep(.health-sheet-body) { padding: 12px 14px 16px; scrollbar-width: none; }
.pet-chat-sheet :deep(.health-sheet-footer) { padding-inline: 14px; background: #fcfcf7; }
.chat-thread {
  display: grid;
  gap: 10px;
}
.chat-greeting {
  display: grid;
  grid-template-columns: minmax(0, 1fr) min(34%, 114px);
  align-items: center;
  gap: 4px;
  padding: 10px 8px 10px 14px;
  border: 1px solid #d2e1ca;
  border-radius: 18px 18px 18px 5px;
  background: #e8f0df;
}
.greeting-copy h3 { margin: 0 0 4px; color: #315139; font-size: 18px; font-weight: 850; }
.greeting-copy p { color: #526353; font-size: 13px; line-height: 1.5; }
.chat-greeting img {
  display: block;
  width: 100%;
  height: 88px;
  object-fit: contain;
}
.chat-bubble {
  max-width: 88%;
  margin: 0;
  padding: 8px 11px;
  border: 1px solid var(--sheet-line);
  border-radius: 5px 13px 13px;
  background: #fff;
  color: var(--sheet-ink);
  font-size: 14px;
  line-height: 1.55;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
.chat-line { display: flex; flex-direction: column; align-items: flex-start; gap: 2px; }
.chat-line.user { align-items: flex-end; }
.chat-line.user .chat-bubble { border-radius: 13px 5px 13px 13px; background: #e5efdb; }
.chat-sender, .chat-wait, .chat-note { color: #526353; font-size: 12px; }
.chat-wait { margin: 8px 0 0; }
.chat-note, .chat-error { margin: 0; }
.chat-options { margin-top: 8px; }
.chat-form { display: grid; gap: 6px; width: 100%; }
.chat-tools { display: flex; flex-wrap: wrap; gap: 6px; }
.chat-tools button {
  display: inline-flex;
  min-height: 35px;
  align-items: center;
  gap: 5px;
  padding: 3px 10px;
  border: 1px solid #cfddc6;
  border-radius: 999px;
  background: #edf3e7;
  color: #315139;
  font-size: 12px;
  font-weight: 800;
}
.chat-tools button[aria-expanded='true'] { border-color: #63885a; background: #dcebd3; }
.chat-tools button:disabled { opacity: .55; }
.chat-tools img { width: 14px; height: 14px; object-fit: contain; }
.chat-entry { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: end; gap: 8px; }
.chat-entry textarea {
  width: 100%;
  min-width: 0;
  padding: 8px 10px;
  resize: vertical;
  min-height: 44px;
  max-height: 106px;
  border: 1px solid var(--sheet-line);
  border-radius: 11px;
  color: var(--sheet-ink);
  background: #fff;
  font: inherit;
  font-size: 16px;
  line-height: 1.4;
}
.chat-entry textarea:focus-visible { outline: 2px solid var(--sheet-action); outline-offset: 2px; }
.chat-error { color: #873d31; font-size: 12px; }
</style>
