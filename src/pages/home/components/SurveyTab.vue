<script setup>
import clipboardIcon from '../../../assets/plan-survey/clipboard.svg'

defineProps({ pulled: Boolean })
</script>

<template>
  <button type="button" class="survey-tab" :class="{ pulled }" :aria-label="pulled ? '收起问卷' : '计划问卷'"
    :aria-haspopup="pulled ? undefined : 'dialog'">
    <span aria-hidden="true">
      <img :src="clipboardIcon" alt="" />
      <b>计划问卷</b>
      <i />
    </span>
  </button>
</template>

<style scoped>
.survey-tab { position: absolute; left: 0; bottom: 7%; display: grid; align-items: center; min-height: 44px; padding: 0; border-radius: 0 24px 24px 0; background: transparent; }
.survey-tab span { display: flex; align-items: center; gap: 6px; padding: 8px 13px 8px max(12px, env(safe-area-inset-left)); border-radius: inherit; background: var(--deep-leaf); color: white; font-size: 13px; line-height: 18px; font-weight: 700; box-shadow: 0 3px 8px #35482420; white-space: nowrap; }
.survey-tab img { width: 17px; height: 17px; }
.survey-tab i { width: 6px; height: 6px; border-top: 1.5px solid; border-right: 1.5px solid; transform: rotate(45deg); }
.survey-tab:active span { background: var(--theme-edge, #365b28); }
.survey-tab[data-pulled] { visibility: hidden; }
@container buddy (max-width: 360px) {
  .survey-tab { bottom: 4.5%; }
  .survey-tab span { gap: 4px; padding-inline: 10px; font-size: 12px; }
}
.survey-tab.pulled { bottom: auto; top: var(--tab-y); left: 100%; width: var(--closed-width); transform: translateY(-50%); overflow: hidden; }
.pulled span { position: absolute; right: 0; }
.pulled.open { width: var(--tab-width); }
.pulled.open i { transform: rotate(225deg); }
.pulled.open :is(img, b) { opacity: 0; }
@media (prefers-reduced-motion: no-preference) {
  .pulled { transition: width var(--slide); }
  .pulled i { transition: transform var(--slide); }
  .pulled :is(img, b) { transition: opacity 140ms 100ms; }
  .pulled.open :is(img, b) { transition-delay: 0ms; }
}
</style>
