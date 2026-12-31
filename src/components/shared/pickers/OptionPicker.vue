<script setup>
import { computed, nextTick, onBeforeUnmount, ref, useId } from 'vue'

const props = defineProps({
  label: { type: String, required: true },
  groups: Array,
  options: Array,
  layout: { type: String, default: 'stack' },
  disabled: Boolean,
})
const choice = defineModel({ type: [String, Number, Boolean], required: true })
const id = useId()
const trigger = ref(null)
const menu = ref(null)
const expanded = ref(false)
const above = ref(false)
const position = ref({})
const groups = computed(() => props.groups ?? [{ options: props.options }])
const options = computed(() => groups.value.flatMap(group => group.options))
const selectedLabel = computed(() => options.value.find(option => option.value === choice.value)?.label)

function placeMenu() {
  const bounds = trigger.value.getBoundingClientRect()
  const height = document.documentElement.clientHeight
  const spaceBelow = height - bounds.bottom - 14
  const spaceAbove = bounds.top - 14
  const idealHeight = props.layout === 'reminder' ? 210 : Math.min(300, options.value.length * 48 + groups.value.length * 30 + 12)
  const viewport = document.documentElement.clientWidth
  const edge = Math.max(12, (viewport - 440) / 2 + 12)
  const width = Math.min(viewport - 2 * edge, Math.max(160, bounds.width))
  above.value = spaceBelow < idealHeight && spaceAbove > spaceBelow
  position.value = {
    '--picker-left': Math.max(edge, Math.min(bounds.left, viewport - edge - width)) + 'px',
    '--picker-width': width + 'px',
    '--picker-offset': (above.value ? height - bounds.top + 6 : bounds.bottom + 6) + 'px',
    '--picker-height': Math.max(0, Math.min(320, above.value ? spaceAbove : spaceBelow)) + 'px',
  }
}

function stopTracking() {
  window.removeEventListener('resize', placeMenu)
  window.removeEventListener('scroll', placeMenu, true)
}

function optionButtons() {
  return [...menu.value.querySelectorAll('[role="option"]')]
}

async function onToggle(event) {
  expanded.value = event.newState === 'open'
  if (!expanded.value) {
    stopTracking()
    return
  }
  window.addEventListener('resize', placeMenu)
  window.addEventListener('scroll', placeMenu, true)
  await nextTick()
  if (!menu.value?.matches(':popover-open')) return
  const buttons = optionButtons()
  const selected = buttons[options.value.findIndex(option => option.value === choice.value)]
  const initial = selected ?? buttons[0]
  initial?.focus({ preventScroll: true })
  selected?.scrollIntoView({ block: 'nearest' })
}

function moveFocus(event) {
  const buttons = optionButtons()
  const index = buttons.indexOf(event.target)
  const next = {
    ArrowDown: Math.min(index + 1, buttons.length - 1),
    ArrowUp: Math.max(index - 1, 0),
    Home: 0,
    End: buttons.length - 1,
  }[event.key]
  if (next === undefined) return
  event.preventDefault()
  buttons[next]?.focus()
}

function closeOnFocusOut(event) {
  if (!event.relatedTarget || menu.value.contains(event.relatedTarget) || event.relatedTarget === trigger.value) return
  menu.value.hidePopover()
}

function select(value) {
  if (choice.value !== value) choice.value = value
  menu.value.hidePopover()
  trigger.value.focus({ preventScroll: true })
}

onBeforeUnmount(stopTracking)
</script>

<template>
  <div class="action-picker" :class="layout">
    <span v-if="layout !== 'reminder'" :id="id + '-label'" class="picker-label"><span :id="id + '-name'">{{ label }}</span><slot /></span>
    <button
      ref="trigger"
      type="button"
      role="combobox"
      class="picker-trigger"
      :disabled="disabled"
      :class="{ 'is-placeholder': !selectedLabel }"
      :popovertarget="id"
      :aria-labelledby="id + (layout === 'reminder' ? '-label ' : '-name ') + id + '-value'"
      :aria-controls="id"
      :aria-expanded="expanded"
      aria-haspopup="listbox"
      aria-required="true"
      @keydown.down.prevent="!expanded && menu.showPopover()"
      @keydown.up.prevent="!expanded && menu.showPopover()"
    >
      <span v-if="layout === 'reminder'" :id="id + '-label'" class="reminder-label">{{ label }}</span>
      <span :id="id + '-value'" class="selected-value">{{ disabled && layout === 'reminder' ? '设置中…' : selectedLabel ?? '选择动作' }}</span>
      <span class="picker-chevron" aria-hidden="true"></span>
    </button>
    <div
      :id="id"
      ref="menu"
      popover="auto"
      role="listbox"
      class="picker-menu"
      :class="{ 'opens-above': above }"
      :style="position"
      :aria-labelledby="id + '-label'"
      @beforetoggle="$event.newState === 'open' && placeMenu()"
      @toggle="onToggle"
      @keydown="moveFocus"
      @keydown.esc.stop.prevent="menu.hidePopover(); trigger.focus({ preventScroll: true })"
      @focusout="closeOnFocusOut"
    >
      <div v-for="(group, index) in groups" :key="group.label" class="picker-group" role="group" :aria-labelledby="group.label ? id + '-group-' + index : undefined">
        <div v-if="group.label" :id="id + '-group-' + index" class="group-label">{{ group.label }}</div>
        <button
          v-for="option in group.options"
          :key="option.value"
          type="button"
          role="option"
          class="picker-option"
          tabindex="-1"
          :aria-selected="choice === option.value"
          @click="select(option.value)"
        >
          <span>{{ option.label }}<small v-if="option.note">{{ option.note }}</small></span>
          <span v-if="choice === option.value" class="picker-check" aria-hidden="true"></span>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.action-picker { display: grid; min-width: 0; gap: 6px; }
.action-picker.row { grid-template-columns: auto minmax(0, 1fr); align-items: center; justify-content: space-between; }
.row .picker-trigger { width: fit-content; max-width: 100%; min-width: 0; justify-self: end; }
.row .selected-value { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.compact .picker-label { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
.compact .picker-trigger { font-size: 14px; gap: 7px; padding-inline: 8px; white-space: nowrap; }
.field .picker-trigger { min-height: 44px; padding: 6px 8px; gap: 5px; font-size: 14px; font-weight: 700; }
.action-picker.field { gap: 5px; align-content: start; }
.field .picker-label { font-size: 12px; color: var(--sheet-subtle); }
.picker-label { font-size: 14px; font-weight: 700; }
.picker-trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
  min-height: 48px;
  padding: 8px 12px;
  border: 1px solid var(--sheet-line);
  border-radius: 11px;
  background: white;
  color: var(--sheet-ink);
  font-size: 16px;
  text-align: start;
  overflow-wrap: anywhere;
}
.picker-trigger:disabled { opacity: .58; cursor: default; }
.picker-trigger.is-placeholder { color: var(--sheet-subtle); }
.picker-trigger[aria-expanded='true'] { border-color: var(--sheet-action); }
.picker-chevron {
  flex: none;
  width: 8px;
  height: 8px;
  margin: -3px 2px 0;
  border-right: 2px solid currentColor;
  border-bottom: 2px solid currentColor;
  color: var(--sheet-action);
  transform: rotate(45deg);
}
.picker-trigger[aria-expanded='true'] .picker-chevron { margin-top: 3px; transform: rotate(225deg); }
.picker-menu {
  position: fixed;
  inset: var(--picker-offset) auto auto var(--picker-left);
  width: var(--picker-width);
  max-height: var(--picker-height);
  margin: 0;
  padding: 6px;
  overflow: auto;
  overscroll-behavior: contain;
  border: 1px solid var(--sheet-line);
  border-radius: 14px;
  background: var(--sheet-surface);
  color: var(--sheet-ink);
  box-shadow: 0 9px 26px #25352d24;
}
.picker-menu.opens-above { inset-block: auto var(--picker-offset); }
.picker-group + .picker-group { margin-top: 5px; border-top: 1px solid var(--sheet-line); }
.group-label { padding: 6px 10px 4px; color: var(--sheet-subtle); font-size: 12px; font-weight: 700; }
.picker-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  min-height: 48px;
  padding: 7px 10px;
  border-radius: 9px;
  background: transparent;
  color: var(--sheet-ink);
  font-size: 16px;
  text-align: start;
  overflow-wrap: anywhere;
}
.picker-option[aria-selected='true'] { color: var(--sheet-action); background: var(--sheet-wash); font-weight: 750; }
.picker-check { flex: none; width: 20px; height: 20px; border-radius: 50%; background: var(--sheet-action); display: grid; place-items: center; }
.picker-check::before { content: ''; width: 9px; height: 5px; margin-bottom: 2px; border: solid white; border-width: 0 0 2px 2px; transform: rotate(-45deg); }
.reminder .picker-trigger {
  min-height: 50px;
  padding-inline: 9px;
  gap: 8px;
  border: 0;
  border-radius: 0;
  border-bottom: 1px solid var(--sheet-line);
  background: transparent;
  font-size: 14px;
  font-weight: 700;
  color: var(--sheet-action);
}
.reminder-label { display: flex; align-items: center; gap: 7px; margin-right: auto; color: var(--sheet-ink); }
.reminder-label::before { content: ''; width: 18px; height: 18px; background: var(--sheet-action); mask: url('../../../assets/schedule-bell.svg') center / contain no-repeat; }
.reminder .picker-option { min-height: 64px; padding-inline: 13px; font-weight: 750; }
.picker-option small { display: block; font-size: 12px; font-weight: 500; color: var(--sheet-subtle); margin-top: 3px; }
@media (max-width: 345px) {
  .reminder .picker-trigger { padding-inline: 3px; font-size: 13px; }
}
.picker-trigger:focus-visible, .picker-option:focus-visible { outline: 2px solid var(--sheet-action); outline-offset: -2px; }
@media (hover: hover) {
  .picker-option:hover { background: var(--sheet-wash); }
}
</style>
