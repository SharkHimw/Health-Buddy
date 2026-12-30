<script setup>
import { computed, onUnmounted, ref } from 'vue'
import SurveyTab from './SurveyTab.vue'
import { useHealthLog } from '../../../data/healthLog.js'
import { petPhrase } from '../../../data/growth.js'
import { createGoosePatReply } from '../../../data/pets.js'
import AnchorMenu from '../../../components/shared/AnchorMenu.vue'
import coinIcon from '../../../assets/coin.svg'
import clothIcon from '../../../assets/cloth.svg'
import phoneIcon from '../../../assets/phone.svg'
import editIcon from '../../../assets/edit.svg'
import foodIcon from '../../../assets/food.svg'
import happyIcon from '../../../assets/happy.svg'
import healthyIcon from '../../../assets/pet-health/healthy.svg'
import sickIcon from '../../../assets/pet-health/sick.svg'
import recoveringIcon from '../../../assets/pet-health/recovering.svg'
import juniorIcon from '../../../assets/junior.svg'
import sportIcon from '../../../assets/sport.svg'
import PetImage from '../../../components/shared/PetImage.vue'
import settingIcon from '../../../assets/setting.svg'
import userIcon from '../../../assets/user.svg'
import UserAvatar from '../../../components/shared/UserAvatar.vue'

const props = defineProps({
  pet: { type: Object, required: true },
  userName: { type: String, required: true },
  avatarUrl: { type: String, default: '' },
  coins: { type: Number, required: true },
  petAnimationState: { type: String, default: 'idle' },
  scheduledExercise: { type: Object, default: null },
})
const emit = defineEmits(['edit', 'account', 'outfit', 'chat', 'exercise', 'growth', 'privacy', 'care', 'survey'])
const log = useHealthLog()
const showSurvey = computed(() => !log.loading.value && !log.loadError.value && !log.hasWorkoutTasks.value)
const settings = [
  { value: 'edit', label: '个人与宠物设置', icon: editIcon },
  { value: 'privacy', label: '计步与轮播', icon: sportIcon },
  { value: 'account', label: '账号与安全', icon: userIcon },
]
const workoutAppearances = {
  walking: { message: '一起走吧' },
  running: { message: '一起跑吧' },
  'workout-paused': { message: '休息一下吧' },
}
const greeting = computed(() => (props.pet.species === 'GOOSE' && workoutAppearances[props.petAnimationState]
  ? petPhrase(props.pet.stage, props.petAnimationState) : null) ?? workoutAppearances[props.petAnimationState]?.message ?? props.pet.message)

const nextReply = createGoosePatReply()
const reply = ref('')
const petMotion = ref(null)
const speech = ref(null)
let replyTimer
let jump
let lift

function patPet() {
  reply.value = nextReply()
  clearTimeout(replyTimer)
  replyTimer = setTimeout(() => { reply.value = '' }, 2200)
  emit('care', 'pet-pat')

  jump?.cancel()
  lift?.cancel()
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  lift = speech.value.animate([
    { transform: 'none', offset: .16, easing: 'ease-out' },
    { transform: 'translateY(clamp(-26px, 100% - var(--speech-bottom), 0px))', offset: .5, easing: 'ease-in' },
    { transform: 'none', offset: .82 },
  ], 500)
  jump = petMotion.value.animate([
    { transform: 'none', easing: 'ease-in' },
    { transform: 'scale(1.06, .92)', offset: .16, easing: 'ease-out' },
    { transform: 'translateY(var(--jump-height, -13%)) rotate(-3deg)', offset: .5, easing: 'ease-in' },
    { transform: 'scale(1.05, .94)', offset: .82, easing: 'ease-out' },
    { transform: 'none' },
  ], 500)
}
onUnmounted(() => {
  clearTimeout(replyTimer)
  jump?.cancel()
  lift?.cancel()
})

const faces = { healthy: healthyIcon, sick: sickIcon, recovering: recoveringIcon }
const petStats = computed(() => {
  const { health, fullness, mood, growth } = props.pet
  return [
    { icon: foodIcon, label: '饱食度', value: fullness, detail: health?.satiety, color: health?.foodColor, action: health && 'pet-fullness' },
    health
      ? { icon: faces[health.status], label: '宠物健康', value: health.health, detail: health.label, color: health.color, action: 'pet-health' }
      : { icon: happyIcon, label: '心情', value: mood },
    { icon: juniorIcon, label: '成长进度', value: growth, action: 'growth' },
  ]
})

</script>

<template>
  <header class="profile-bar page-title-bar">
    <div class="profile">
      <UserAvatar class="avatar profile-avatar" :src="avatarUrl" :name="userName" />
      <div class="profile-copy">
        <p class="profile-name">{{ userName }}</p>
        <p class="greeting">{{ pet.greeting }}</p>
      </div>
    </div>
    <AnchorMenu label="设置" :icon="settingIcon" :items="settings" icon-only @select="action => emit(action)" />
  </header>

  <section class="pet-scene" aria-labelledby="pet-name">
    <div class="pet-layout">
      <div class="pet-column" :class="{ 'with-hat': pet.outfit?.head === 'hat' }" :data-species="pet.species">
        <div ref="speech" class="speech">
          <p aria-live="polite">{{ reply || greeting }}</p>
          <button v-if="scheduledExercise?.workout" type="button" class="scheduled-workout" @click="emit('exercise', scheduledExercise.workout)">开始{{ scheduledExercise.label }}</button>
        </div>
        <div class="pet-identity">
          <div class="pet-name-row">
            <h1 id="pet-name" :title="pet.name">{{ pet.name }}</h1>
            <button type="button" aria-label="装扮" @click="emit('outfit')"><img :src="clothIcon" alt="" /></button>
            <button type="button" aria-haspopup="dialog" :aria-label="'和' + pet.name + '聊一聊'" @click="emit('chat')">
              <img :src="phoneIcon" alt="" />
            </button>
          </div>
          <span class="level">Lv.{{ pet.level }} · {{ pet.stageLabel }}</span>
        </div>
        <component :is="pet.health ? 'button' : 'div'" class="pet-stage" :data-animation-state="props.petAnimationState"
          v-bind="pet.health ? { type: 'button', 'aria-label': '摸摸' + pet.name, onClick: patPet } : {}">
          <PetImage v-if="pet.health && !$slots.pet" class="pet-image pet-shadow" layer="shadow"
            :pose="petAnimationState" alt="" aria-hidden="true" />
          <span ref="petMotion" class="pet-motion">
            <slot name="pet" :state="petAnimationState" :pet="pet">
              <PetImage
                class="pet-image"
                :layer="pet.health ? 'body' : 'full'"
                :pose="petAnimationState"
                :color="pet.featherColor"
                :outfit="pet.outfit"
                :alt="pet.name"
              />
            </slot>
          </span>
        </component>
      </div>

      <aside class="pet-stats" aria-label="宠物状态">
        <component
          :is="stat.action ? 'button' : 'div'"
          v-for="stat in petStats"
          :key="stat.label"
          class="stat-ring"
          :style="{ '--ring-ink': stat.color }"
          v-bind="stat.action
            ? { type: 'button', 'aria-haspopup': 'dialog', 'aria-label': stat.label + ' ' + stat.value + '% ' + (stat.detail || '') + '，查看详情', onClick: () => stat.action === 'growth' ? emit('growth') : emit('care', stat.action) }
            : { role: 'meter', 'aria-label': stat.label, 'aria-valuenow': stat.value, 'aria-valuemin': 0, 'aria-valuemax': 100 }"
          :title="[stat.label, stat.value + '%', stat.detail].filter(Boolean).join(' · ')"
        >
          <svg class="ring-track" viewBox="0 0 56 56" aria-hidden="true">
            <circle cx="28" cy="28" r="24" />
            <circle class="ring-value" cx="28" cy="28" r="24" pathLength="100" :stroke-dasharray="`${stat.value} 100`" />
          </svg>
          <img class="stat-icon" :src="stat.icon" alt="" />
        </component>
        <div class="balance" :aria-label="`健康币 ${coins}`">
          <img class="coin" :src="coinIcon" alt="" />
          <strong>{{ coins }}</strong>
        </div>
      </aside>
    </div>
    <SurveyTab v-if="showSurvey" @click="emit('survey', $event.currentTarget)" />
  </section>

</template>

<style scoped src="../../../components/shared/pet-scene.css"></style>
<style scoped>
.pet-scene {
  min-height: clamp(262px, calc(101cqi - 68px), 367px);
  padding: 0 20px 44px;
}

.profile-bar, .profile { display: flex; align-items: center; }
.profile-bar {
  --bar-edge: var(--sage);
  justify-content: space-between;
  gap: 12px;
  padding: max(8px, calc(20px - env(safe-area-inset-top))) 20px 6px;
  background: var(--sage);
}
.profile { min-width: 0; gap: 12px; }
.profile-copy { min-width: 0; }
.avatar { display: grid; place-items: center; width: 39px; height: 39px; flex: none; border-radius: 50%; background: var(--theme-track, #dce1d8); }
.avatar img { display: block; width: 25px; height: 25px; opacity: .65; }
.profile-name { overflow-wrap: anywhere; font-size: 20px; font-weight: 800; line-height: 1.2; }
.greeting { margin-top: 2px; color: var(--muted); font-size: 13px; }

.pet-layout { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 12px; padding-top: 4px; }
.pet-column {
  --speech-bottom: clamp(62px, 15.5cqi, 68px);
  position: relative;
  display: grid;
  grid-template-columns: fit-content(max(126px, 100% - 104px)) minmax(0, 1fr);
  grid-template-rows: minmax(var(--speech-bottom), max-content) 1fr;
  min-width: 0;
}
/* 不同成长阶段按静止时的身高留白，转头时保持气泡位置不变。 */
.pet-column:has([data-pet-stage="baby"]) { --speech-bottom: 80px; }
.pet-column:has([data-pet-stage="adult"]) { --speech-bottom: 56px; }
.pet-column:not([data-species="GOOSE"]) { --speech-bottom: 40px; }
.pet-column:has(.scheduled-workout) { --speech-bottom: 48px; --jump-height: -3%; }
.speech {
  position: relative;
  z-index: 1;
  grid-area: 1 / 2;
  place-self: end;
  min-width: 0;
  margin-right: 3px;
  padding: 7px 10px;
  border-radius: 17px;
  background: #fff;
  box-shadow: 0 4px 9px #28332616;
  font-size: 13px;
  font-weight: 700;
  text-align: center;
  text-wrap: balance;
  overflow-wrap: anywhere;
}
.speech::after { position: absolute; top: calc(100% - 2px); right: min(20cqi, 100% - 26px); width: 11px; height: 9px; background: white; clip-path: polygon(0 0, 100% 0, 0 100%); content: ''; }
.speech:has(.scheduled-workout) { grid-column: 1 / -1; display: flex; align-items: center; gap: 5px; padding-block: 0; }
.speech:has(.scheduled-workout) p { padding-block: 6px; }
.scheduled-workout { flex: none; min-height: 48px; padding: 0 4px; border-radius: 9px; color: var(--deep-leaf); background: transparent; font-size: 13px; text-decoration: underline; text-underline-offset: 3px; }
.pet-identity { grid-area: 1 / 1 / -1 / 2; align-self: start; z-index: 1; min-width: 0; margin-top: 34px; padding-left: 8px; pointer-events: none; }
.pet-column:not([data-species="GOOSE"]) .pet-identity { margin-top: 18px; }
/* 短屏中回头的喙尖靠近等级标签，提前为整个动作留出空间。 */
@media (max-height: 850px), (max-width: 390px) {
  .pet-column:has([data-pet-stage="youth"], [data-pet-stage="adult"]) .pet-identity { margin-top: 16px; }
}
.pet-column:has(.scheduled-workout) .pet-identity { margin-top: 48px; }
.pet-name-row { display: flex; align-items: center; }
.pet-identity h1 { margin: 0 2px 0 0; min-width: 0; color: var(--ink); font: 800 clamp(24px, 7cqi, 34px)/1.2 'PingFang SC', 'Microsoft YaHei', sans-serif; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.pet-name-row button { display: grid; flex: none; width: clamp(36px, 9.6cqi, 44px); height: 48px; place-items: center; padding: 0; border-radius: 50%; background: transparent; pointer-events: auto; }
.pet-name-row img { width: 21px; height: 21px; }
.pet-name-row button:active { background: var(--theme-soft, #d4e3c6); }
.level { display: inline-block; padding: 2px 11px; border-radius: 999px; background: var(--theme-soft, #d4e3c6); font-size: 14px; font-weight: 800; white-space: nowrap; }
.pet-stage {
  background: transparent;
  padding: 0;
  border: 0;
  position: absolute;
  inset: 38px 0 0;
  display: grid;
  place-items: end center;
}
.pet-column.with-hat:has([data-pet-stage="adult"]) .pet-stage { top: 56px; }
button.pet-stage { touch-action: manipulation; }
.pet-column:not([data-species="GOOSE"]) .pet-stage { top: 54px; left: 24%; }
.pet-stage:focus-visible { outline: 3px solid var(--deep-leaf); outline-offset: 3px; border-radius: 18px; }
.pet-motion { display: contents; }
button.pet-stage .pet-motion {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: end center;
  transform-origin: center bottom;
  pointer-events: none;
}
.pet-stage :slotted(svg) { display: block; width: 100%; height: 100%; }
.pet-image {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: contain;
  object-position: center bottom;
}
.pet-stats { display: grid; justify-items: center; align-content: start; gap: clamp(8px, 2.7cqi, 13px); padding-top: 33px; }
.stat-ring { position: relative; display: grid; place-items: center; width: clamp(44px, 12.6cqi, 56px); aspect-ratio: 1; border-radius: 50%; background: var(--theme-surface, #f5f6f1); }
button.stat-ring { padding: 0; border: 0; touch-action: manipulation; }
button.stat-ring:active { transform: scale(.95); background: var(--theme-soft, #e1edda); }
button.stat-ring:focus-visible { outline: 3px solid var(--deep-leaf); outline-offset: 3px; }
@media (prefers-reduced-motion: no-preference) { .ring-value { transition: stroke-dasharray .38s ease-out; } }
.ring-track { position: absolute; inset: 0; width: 100%; height: 100%; fill: none; stroke: var(--theme-track, #d6ded1); stroke-width: 4.5; }
.ring-value { stroke: var(--ring-ink, var(--leaf)); stroke-linecap: round; transform: rotate(-90deg); transform-origin: center; }
.stat-icon { display: block; width: 51%; height: 51%; object-fit: contain; }
.balance { display: flex; align-items: center; gap: 6px; padding-top: 9px; border-top: 1px solid var(--theme-line, #d9dfd3); font-size: 17px; font-variant-numeric: tabular-nums; }
.coin { display: block; width: 22px; height: 22px; flex: none; }

@container buddy (max-width: 350px) {
  .pet-scene, .profile-bar { padding-inline: 14px; }
  .pet-identity { padding-left: 4px; }
  .speech { padding-inline: 8px; font-size: 12px; }
  .level { padding-inline: 7px; font-size: 12px; }
}

@media (max-height: 850px) {
  .pet-scene { min-height: clamp(220px, 29dvh, 270px); padding-bottom: 32px; }
  .pet-layout { padding-top: 0; }
  .pet-stage { left: 10%; }
  .pet-stats { gap: 8px; padding-top: 16px; }
}
</style>
