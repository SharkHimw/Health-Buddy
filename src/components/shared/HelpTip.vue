<script setup>
import { computed, inject, nextTick, onBeforeUnmount, ref, useId } from 'vue'
import { helpKey } from '../../data/helpKey.js'

const props = defineProps({ label: String, topic: { type: String, required: true } })
const openHelp = inject(helpKey, null)
const id = useId()
const trigger = ref(null)
const panel = ref(null)
const item = ref(null)
const expanded = ref(false)
const bottom = computed(() => ['growth', 'health', 'gift', 'smart', 'method', 'slots', 'template', 'meals'].includes(props.topic))

function position() {
  const box = panel.value
  if (!box || !expanded.value || bottom.value) return
  const rect = trigger.value.getBoundingClientRect()
  const width = document.documentElement.clientWidth
  const height = document.documentElement.clientHeight
  const margin = Math.max(0, (width - 440) / 2) + 12
  const left = Math.max(margin, Math.min(rect.left - 20, width - margin - box.offsetWidth))
  const above = rect.bottom + box.offsetHeight + 14 > height
  const top = above ? rect.top - box.offsetHeight - 4 : rect.bottom + 4
  box.style.left = left + 'px'
  box.style.top = Math.min(height - box.offsetHeight - 8, Math.max(8, top)) + 'px'
}

function stopTracking() {
  expanded.value = false
  window.removeEventListener('resize', position)
  window.removeEventListener('scroll', position, true)
}
onBeforeUnmount(stopTracking)

function hide() {
  if (bottom.value) panel.value.close()
  else panel.value.hidePopover()
  stopTracking()
  trigger.value.focus({ preventScroll: true })
}

async function show() {
  if (expanded.value) return hide()
  const { findHelpGroup } = await import('../../data/help.js')
  if (!trigger.value?.getClientRects().length) return
  item.value = findHelpGroup(props.topic)?.items.find(entry => entry.id === props.topic)
  if (!item.value || (!bottom.value && !HTMLElement.prototype.showPopover)) return openHelp(props.topic)
  await nextTick()
  if (!panel.value) return
  expanded.value = true
  if (bottom.value) panel.value.showModal()
  else {
    panel.value.showPopover()
    position()
    window.addEventListener('resize', position)
    window.addEventListener('scroll', position, true)
  }
}
</script>

<template>
  <button v-if="openHelp" ref="trigger" type="button" class="help-trigger" aria-haspopup="dialog"
    :aria-expanded="expanded" :popovertarget="bottom ? null : id" :aria-label="label + '说明'" @click.prevent="show">
    <span aria-hidden="true">?</span>
  </button>
  <component :is="bottom ? 'dialog' : 'span'" v-if="item" :id="id" ref="panel" class="help-note" role="dialog"
    :aria-label="item.question" :popover="bottom ? null : 'auto'" :class="{ bottom }"
    @close="stopTracking" @toggle="$event.newState === 'closed' && stopTracking()" @click.self="hide">
    <span class="help-copy">
      <strong>{{ item.question }}</strong>
      <span>{{ item.answer }}</span>
      <span class="help-actions">
        <button type="button" @click="hide(); openHelp(topic)">查看完整帮助</button>
        <button type="button" @click="hide">知道了</button>
      </span>
    </span>
  </component>
</template>

<style scoped>
.help-trigger {
  position: relative;
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 44px;
  height: 44px;
  margin: -5px 0 -5px -6px;
  padding: 0;
  vertical-align: middle;
  background: transparent;
  color: var(--sheet-action, var(--theme-text, #355f42));
  border-radius: 50%;
  touch-action: manipulation;
}
.help-trigger span {
  display: grid;
  place-items: center;
  width: 18px;
  height: 18px;
  border: 1.5px solid currentColor;
  border-radius: 50%;
  font: 700 13px/1 Arial, sans-serif;
}
.help-trigger:active span {
  background: var(--sheet-action, var(--theme-text, #355f42));
  border-color: var(--sheet-action, var(--theme-text, #355f42));
  color: white;
}
.help-note {
  position: fixed;
  inset: auto;
  width: min(296px, 100% - 24px);
  max-width: none;
  max-height: 80dvh;
  margin: 0;
  padding: 0;
  border: 1px solid var(--sheet-line);
  border-radius: 18px;
  background: var(--sheet-surface);
  color: var(--sheet-ink);
  box-shadow: 0 6px 26px #23392229;
  font-family: inherit;
  font-size: 14px;
  font-weight: 400;
  line-height: 1.6;
  text-align: left;
  white-space: normal;
  overscroll-behavior: contain;
}
.help-note.bottom { inset: auto 0 0; width: min(440px, 100%); margin-inline: auto; border-radius: 24px 24px 0 0; }
.help-note::backdrop { background: #25352d52; }
.help-note[popover]::backdrop { background: transparent; }
.help-copy { display: grid; gap: 7px; padding: 16px 16px 10px; }
.help-copy strong { font-size: 16px; }
.bottom .help-copy { gap: 12px; padding: 22px 20px max(16px, env(safe-area-inset-bottom)); font-size: 15px; }
.bottom .help-copy strong { font-size: 20px; }
.help-actions { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.help-actions button { min-height: 44px; padding: 0; color: var(--sheet-action); background: transparent; font: inherit; font-size: 14px; font-weight: 700; }
.help-actions button:last-child { padding-inline: 16px; border-radius: 14px; background: var(--sheet-wash); }
@media (prefers-reduced-motion: no-preference) {
  .bottom[open] { animation: health-sheet-in 220ms ease-out; }
}
</style>
