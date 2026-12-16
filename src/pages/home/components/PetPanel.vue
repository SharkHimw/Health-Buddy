<script setup>
import { computed } from 'vue'
import { petPhrase } from '../../../data/growth.js'
import AnchorMenu from '../../../components/shared/AnchorMenu.vue'
import coinIcon from '../../../assets/coin.svg'
import clothIcon from '../../../assets/cloth.svg'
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
const emit = defineEmits(['edit', 'account', 'outfit', 'exercise', 'growth', 'privacy', 'care'])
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
  <section class="pet-scene" aria-labelledby="pet-name">
    <header class="profile-bar">
      <div class="profile">
        <UserAvatar class="avatar profile-avatar" :src="avatarUrl" :name="userName" />
        <div class="profile-copy">
          <p class="profile-name">{{ userName }}</p>
          <p class="greeting">{{ pet.greeting }}</p>
        </div>
      </div>
      <AnchorMenu label="设置" :icon="settingIcon" :items="settings" icon-only @select="action => emit(action)" />
    </header>

    <div class="pet-layout">
      <div class="pet-column">
        <div class="speech">
          <p aria-live="polite">{{ greeting }}</p>
          <button v-if="scheduledExercise?.workout" type="button" class="scheduled-workout" @click="emit('exercise', scheduledExercise.workout)">开始{{ scheduledExercise.label }}</button>
        </div>
        <div class="pet-identity">
          <div class="pet-name-row">
            <h1 id="pet-name">{{ pet.name }}</h1>
            <button type="button" class="outfit-button" aria-label="装扮" @click="emit('outfit')"><img :src="clothIcon" alt="" /></button>
          </div>
          <span class="level">Lv.{{ pet.level }} · {{ pet.stageLabel }}</span>
        </div>
        <component :is="pet.health ? 'button' : 'div'" class="pet-stage" :data-animation-state="props.petAnimationState"
          v-bind="pet.health ? { type: 'button', 'aria-label': '摸摸' + pet.name, onClick: () => emit('care', 'pet-pat') } : {}">
          <slot name="pet" :state="props.petAnimationState" :pet="pet">
            <PetImage
              class="pet-image"
              :pose="petAnimationState"
              :color="pet.featherColor"
              :alt="pet.name"
            />
          </slot>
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
  </section>

</template>

<style scoped>
.pet-scene {
  position: relative;
  isolation: isolate;
  min-height: clamp(330px, 101cqi, 435px);
  padding: max(20px, env(safe-area-inset-top)) 20px 44px;
}

.pet-scene::before, .pet-scene::after {
  position: absolute;
  z-index: -1;
  inset: 0;
  content: '';
  clip-path: polygon(0 0, 100% 0, 100% 82%, 96% 83%, 92% 85%, 88% 85.5%, 83% 87%, 78% 87.5%, 73% 89.5%, 69% 90%, 63% 91.4%, 58% 92%, 54% 93.3%, 49% 93.5%, 44% 95%, 39% 95.2%, 34% 96.5%, 29% 96.4%, 24% 98%, 19% 97.6%, 14% 98.7%, 8% 98.5%, 3% 99.5%, 0 100%);
}

.pet-scene::before { background: white; transform: translateY(3px); }
.pet-scene::after { background: radial-gradient(ellipse at 26% 50%, #f1f4ed, var(--sage) 76%); }
.profile-bar, .profile { display: flex; align-items: center; }
.profile-bar { justify-content: space-between; gap: 12px; }
.profile { min-width: 0; gap: 12px; }
.profile-copy { min-width: 0; }
.avatar { display: grid; place-items: center; width: 39px; height: 39px; flex: none; border-radius: 50%; background: #dce1d8; }
.avatar img { display: block; width: 25px; height: 25px; opacity: .65; }
.profile-name { overflow-wrap: anywhere; font-size: 20px; font-weight: 800; line-height: 1.2; }
.greeting { margin-top: 2px; color: var(--muted); font-size: 13px; }

.pet-layout { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 12px; margin-top: 10px; }
.pet-column { position: relative; display: flex; flex-direction: column; min-width: 0; }
.speech {
  position: relative;
  z-index: 1;
  align-self: flex-end;
  max-width: 100%;
  margin: 0 3px 6px 0;
  padding: 7px 12px;
  border-radius: 999px;
  background: #fff;
  box-shadow: 0 4px 9px #28332616;
  font-size: 13px;
  font-weight: 700;
}
.speech::after { position: absolute; top: calc(100% - 2px); left: 18px; width: 11px; height: 9px; background: white; clip-path: polygon(0 0, 100% 0, 0 100%); content: ''; }
.speech:has(.scheduled-workout) { display: flex; align-items: center; flex-wrap: wrap; gap: 0 5px; padding-block: 0; border-radius: 18px; }
.speech:has(.scheduled-workout) p { padding-block: 6px; }
.scheduled-workout { min-height: 48px; padding: 0 4px; border-radius: 9px; color: var(--deep-leaf); background: transparent; font-size: 13px; text-decoration: underline; text-underline-offset: 3px; }
.pet-identity { position: relative; z-index: 1; padding-left: 8px; pointer-events: none; }
.pet-name-row { display: flex; align-items: center; gap: 4px; }
.pet-identity h1 { margin: 0; min-width: 0; color: var(--ink); font: 800 clamp(26px, 7cqi, 34px)/1.2 'PingFang SC', 'Microsoft YaHei', sans-serif; overflow-wrap: anywhere; }
.outfit-button { display: grid; flex: none; width: 48px; height: 48px; place-items: center; padding: 0; border-radius: 50%; background: transparent; pointer-events: auto; }
.outfit-button img { width: 21px; height: 21px; }
.outfit-button:active { background: #d4e3c6; }
.level { display: inline-block; padding: 2px 11px; border-radius: 999px; background: #d4e3c6; font-size: 14px; font-weight: 800; }
.pet-stage {
  background: transparent;
  padding: 0;
  border: 0;
  position: absolute;
  inset: 38px 0 0;
  display: grid;
  place-items: end center;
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
.stat-ring { position: relative; display: grid; place-items: center; width: clamp(44px, 12.6cqi, 56px); aspect-ratio: 1; border-radius: 50%; background: #f5f6f1; }
button.stat-ring { padding: 0; border: 0; touch-action: manipulation; }
button.stat-ring:active { transform: scale(.95); background: #e1edda; }
button.stat-ring:focus-visible { outline: 3px solid var(--deep-leaf); outline-offset: 3px; }
@media (prefers-reduced-motion: no-preference) { .ring-value { transition: stroke-dasharray .38s ease-out; } }
.ring-track { position: absolute; inset: 0; width: 100%; height: 100%; fill: none; stroke: #d6ded1; stroke-width: 4.5; }
.ring-value { stroke: var(--ring-ink, var(--leaf)); stroke-linecap: round; transform: rotate(-90deg); transform-origin: center; }
.stat-icon { display: block; width: 51%; height: 51%; object-fit: contain; }
.balance { display: flex; align-items: center; gap: 6px; padding-top: 9px; border-top: 1px solid #d9dfd3; font-size: 17px; font-variant-numeric: tabular-nums; }
.coin { display: block; width: 22px; height: 22px; flex: none; }

@container buddy (max-width: 350px) {
  .pet-scene { padding-inline: 14px; }
}
</style>
