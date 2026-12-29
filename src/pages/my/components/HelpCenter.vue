<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { guides } from '../../../data/help.js'
import HelpQuestions from './HelpQuestions.vue'

const props = defineProps({ topic: { type: String, required: true } })
const emit = defineEmits(['closed'])
const examples = import.meta.glob('../../../assets/help/*.png', { eager: true, import: 'default' })
const dialog = ref(null)
const backButton = ref(null)
const visible = ref(false)
const questions = ref(props.topic !== 'guides')
const topic = ref(props.topic)
const guide = ref(null)
let launcher

onMounted(() => {
  dialog.value.showModal()
  visible.value = true
  nextTick(() => backButton.value.focus())
})

function readGuide(item, button) {
  launcher = button
  guide.value = item
  nextTick(() => backButton.value.focus())
}

function back() {
  if (guide.value) {
    guide.value = null
    nextTick(() => launcher.focus({ preventScroll: true }))
  } else {
    visible.value = false
  }
}

function related() {
  topic.value = guide.value.id
  guide.value = null
  questions.value = true
  nextTick(() => backButton.value.focus())
}

function close() {
  dialog.value.close()
  emit('closed')
}
</script>

<template>
  <dialog ref="dialog" class="help-center" aria-labelledby="help-title" @cancel.prevent="back">
    <Transition name="help-slide" @after-leave="close">
      <section v-show="visible" class="help-page">
        <header>
          <button ref="backButton" type="button" :aria-label="guide ? '返回图解帮助' : '关闭帮助答疑'" @click="back">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 4-8 8 8 8" /></svg>
          </button>
          <h2 id="help-title">{{ guide?.title || '帮助答疑' }}</h2>
        </header>

        <div v-show="!guide" class="switch" role="group" aria-label="帮助方式">
          <button type="button" :aria-pressed="!questions" @click="questions = false">图解帮助</button>
          <button type="button" :aria-pressed="questions" @click="questions = true">常见答疑</button>
        </div>

        <div v-show="!questions && !guide" class="scroll">
          <div class="topics">
            <button v-for="item in guides" :key="item.id" type="button" @click="readGuide(item, $event.currentTarget)">
              <span class="picture" aria-hidden="true">
                <template v-if="item.id === 'chat'">
                  <img class="goose" src="../../../assets/petawake.svg" alt="" />
                  <i>•••</i>
                </template>
                <img v-else-if="item.id === 'exercise'" class="goose" src="../../../assets/petwalking.svg" alt="" />
                <img v-else-if="item.id === 'pet'" src="../../../assets/growth-gift.svg" alt="" />
                <img v-else-if="item.id === 'plan'" src="../../../assets/plan-survey/calendar-3.svg" alt="" />
                <img v-else-if="item.id === 'schedule'" src="../../../assets/plan-survey/timer-30.svg" alt="" />
                <svg v-else viewBox="0 0 48 48" stroke="#43493a" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="#fffdf7">
                  <g v-if="item.id === 'food'">
                    <path d="M9 24Q10 8 24 11T39 24" />
                    <path d="M7 24Q3 14 12 15Q13 9 19 15L24 24" fill="#b4d78c" />
                    <circle cx="28" cy="19" r="7" fill="#ffac79" />
                    <path d="M6 22H42Q40 37 30 38V41H18V38Q8 37 6 22Z" fill="#ffe2a0" />
                    <path d="M8 28H40" />
                  </g>
                  <g v-else-if="item.id === 'records'">
                    <rect x="6" y="25" width="9" height="15" rx="3" fill="#ffd892" />
                    <rect x="20" y="19" width="9" height="21" rx="3" fill="#b5d893" />
                    <rect x="34" y="10" width="9" height="30" rx="3" fill="#afd8ed" />
                    <path d="M6 17 14 10 18 13 27 5M21 5H27V11" fill="none" />
                  </g>
                  <g v-else>
                    <path d="M10 16H38L41 37Q42 41 37 41H11Q6 41 7 37Z" fill="#f6bb91" />
                    <path d="M17 20V13A7 7 0 0 1 31 13V20" fill="none" />
                    <path d="M19 29Q24 35 29 29" />
                  </g>
                </svg>
              </span>
              <span>{{ item.title }}<b aria-hidden="true"></b></span>
            </button>
          </div>
        </div>

        <div v-if="guide" class="scroll">
          <figure v-for="([image, instruction], index) in guide.steps" :key="image">
            <figcaption><span>{{ index + 1 }}</span>{{ instruction }}</figcaption>
            <img :src="examples['../../../assets/help/' + image + '.png']" alt="" />
          </figure>
          <button class="related" type="button" @click="related">相关答疑<b aria-hidden="true"></b></button>
        </div>
        <HelpQuestions v-else-if="questions" :topic="topic" class="scroll" />
      </section>
    </Transition>
  </dialog>
</template>

<style scoped>
.help-center {
  --line: var(--theme-line, #dce3d6);
  position: fixed;
  inset: 0;
  width: min(100%, 440px);
  height: 100vh;
  height: 100dvh;
  max-width: none;
  max-height: none;
  margin: 0 auto;
  overflow: hidden;
  border: 0;
  padding: 0;
  color: var(--ink);
  background: transparent;
  font: inherit;
}
.help-center::backdrop { background: transparent; }
.help-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding-top: env(safe-area-inset-top);
  background: var(--paper);
}
.help-slide-enter-active, .help-slide-leave-active { transition: transform .28s cubic-bezier(.22, .8, .3, 1); }
.help-slide-enter-from, .help-slide-leave-to { transform: translateX(-100%); }
@media (prefers-reduced-motion: reduce) {
  .help-slide-enter-active, .help-slide-leave-active { transition: none; }
}
header { display: grid; grid-template-columns: 44px 1fr 44px; align-items: center; padding: 6px 6px 8px; }
header button { display: grid; place-items: center; height: 44px; background: transparent; border-radius: 50%; }
header svg { width: 22px; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
h2 { text-align: center; margin: 0; font-size: 20px; font-weight: 800; }
.switch { display: flex; gap: 4px; margin-inline: var(--page-inset); padding: 4px; border-radius: 16px; background: var(--sage); }
.switch button { flex: 1; min-height: 39px; font-weight: 700; border-radius: 12px; color: var(--muted); background: transparent; }
.switch [aria-pressed="true"] { color: var(--deep-leaf); background: white; box-shadow: 0 2px 5px #25391d14; }
.scroll { flex: 1; min-height: 0; overflow-y: auto; overscroll-behavior: contain; padding: 15px var(--page-inset) calc(20px + env(safe-area-inset-bottom)); }
.topics { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.topics button, figure {
  border: 1px solid var(--line);
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 3px 9px #2639220a;
}
.topics button { padding: 10px; }
.topics button:active, .related:active, header button:active { background: var(--sage); }
.picture { position: relative; display: grid; place-items: center; height: clamp(62px, 10vh, 90px); border-radius: 11px; background: var(--sage); }
.picture img, .picture svg { position: absolute; height: 68%; width: auto; }
.picture img.goose { height: 92%; }
.picture i {
  position: absolute;
  bottom: 58%;
  right: 53%;
  border-radius: 14px;
  padding: 0 7px;
  font: bold 11px/18px sans-serif;
  letter-spacing: 1px;
  color: var(--deep-leaf);
  background: white;
}
.picture i::after { content: ''; position: absolute; right: 7px; bottom: -4px; border: 4px solid transparent; border-right-color: white; }
.picture + span, .related { display: flex; justify-content: space-between; align-items: center; font-weight: 700; }
.picture + span { padding: 10px 6px 2px 4px; }
b { width: 8px; height: 8px; transform: rotate(45deg); border: solid var(--muted); border-width: 1.5px 1.5px 0 0; }
figure { margin: 0 0 16px; overflow: hidden; }
figcaption { display: flex; align-items: center; gap: 8px; font-weight: 700; font-size: 14px; padding: 12px; }
figcaption span { flex: none; text-align: center; width: 24px; line-height: 24px; border-radius: 50%; background: var(--deep-leaf); color: white; }
figure img { display: block; width: 100%; }
.related { width: 100%; min-height: 48px; border-radius: 15px; padding: 0 18px 0 14px; background: var(--sage); color: var(--deep-leaf); }
</style>
