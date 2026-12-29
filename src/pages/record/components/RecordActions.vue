<script setup>
import manageIcon from '../../../assets/manage.svg'
import PetImage from '../../../components/shared/PetImage.vue'
import setupIcon from '../../../assets/setup.svg'

defineProps({
  petName: { type: String, required: true },
})
const emit = defineEmits(['action'])
</script>

<template>
  <section class="record-actions" aria-label="记录和计划操作">
    <div class="plan-actions">
      <button type="button" class="create" @click="emit('action', 'create-plan', '创建大计划')">
        <img :src="setupIcon" alt="" /> 创建大计划
      </button>
      <button type="button" class="manage" @click="emit('action', 'manage-plans', '管理计划')">
        <img :src="manageIcon" alt="" /> 管理计划
      </button>
    </div>

    <article class="companion">
      <div class="companion-avatar">
        <slot name="pet-avatar"><PetImage class="pet-avatar-image" pose="avatar" alt="" /></slot>
      </div>
      <div class="companion-copy">
        <h2>{{ petName }}</h2>
        <p>今天过得怎么样呀？</p>
      </div>
      <button type="button" class="chat" aria-haspopup="dialog" :aria-label="'和' + petName + '聊一聊'" @click="emit('action', 'pet-chat', '聊天')">聊一聊</button>
    </article>
  </section>
</template>

<style scoped>
.record-actions { display: grid; gap: 12px; }

.plan-actions { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.plan-actions button {
  --button-edge: var(--theme-track, #d5ddce);
  --button-shadow: #344b2726;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: clamp(5px, 2cqi, 10px);
  min-height: 58px;
  padding: 8px 5px;
  border-radius: 16px;
  box-shadow: inset 0 1px 0 #ffffff50, 0 4px 0 var(--button-edge), 0 6px 10px var(--button-shadow);
  font-size: clamp(13px, 4cqi, 18px);
  font-weight: 800;
  white-space: nowrap;
  transition: transform 140ms ease-out, box-shadow 140ms ease-out;
}
.plan-actions button:active {
  transform: translateY(2px);
  box-shadow: inset 0 1px 0 #ffffff40, 0 2px 0 var(--button-edge), 0 3px 5px var(--button-shadow);
  transition-duration: 65ms;
}
.plan-actions img { flex: none; width: clamp(22px, 8cqi, 34px); height: clamp(22px, 8cqi, 34px); }
.plan-actions .create {
  --button-edge: var(--theme-edge, #42662d);
  --button-shadow: #344b2738;
  background: linear-gradient(120deg, var(--theme-start, #689447), var(--theme-end, #578238));
  color: white;
}
.create img { filter: brightness(0) invert(1); }
.plan-actions .manage { border: 1px solid white; background: var(--record-tint); }

.companion { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 9px; min-height: 68px; padding: 8px 10px; border: 1px solid white; border-radius: 17px; background: var(--record-card); box-shadow: var(--record-shadow); }
.companion-avatar { display: grid; place-items: center; width: clamp(36px, 12cqi, 54px); aspect-ratio: 1; overflow: hidden; border-radius: 50%; background: var(--record-tint); }
.pet-avatar-image { display: block; width: 100%; height: 100%; object-fit: contain; }
.companion-avatar :slotted(svg) { width: 100%; height: 100%; }
.companion-copy h2 { margin: 0 0 2px; color: var(--ink); font-family: inherit; font-size: 16px; font-weight: 850; line-height: 1.2; overflow-wrap: anywhere; }
.companion-copy p { color: var(--muted); font-size: 12px; }
.chat { min-height: 42px; padding: 4px 14px; border-radius: 99px; color: var(--record-green); background: var(--record-tint); font-size: 14px; font-weight: 750; white-space: nowrap; }

@media (prefers-reduced-motion: reduce) {
  .plan-actions button { transition: none; }
  .plan-actions button:active { transform: none; }
}
</style>
