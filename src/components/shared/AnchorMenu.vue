<script setup>
import { onBeforeUnmount, ref, useId } from 'vue'

defineProps({
  label: { type: String, required: true },
  icon: { type: String, required: true },
  items: { type: Array, required: true },
  iconOnly: Boolean,
})
const emit = defineEmits(['select'])
const id = useId()
const trigger = ref(null)
const menu = ref(null)
const expanded = ref(false)

function positionMenu() {
  const bounds = trigger.value.getBoundingClientRect()
  menu.value.style.setProperty('--menu-top', `${bounds.bottom + 7}px`)
  menu.value.style.right = `${document.documentElement.clientWidth - bounds.right}px`
}

function stopTracking() {
  window.removeEventListener('resize', positionMenu)
  document.removeEventListener('scroll', positionMenu, true)
}

function onToggle(event) {
  expanded.value = event.newState === 'open'
  if (expanded.value) {
    window.addEventListener('resize', positionMenu)
    document.addEventListener('scroll', positionMenu, true)
  } else {
    stopTracking()
  }
}

function select(value) {
  menu.value.hidePopover()
  trigger.value.focus({ preventScroll: true })
  emit('select', value)
}

onBeforeUnmount(stopTracking)
</script>

<template>
  <button
    ref="trigger"
    type="button"
    class="anchor-trigger"
    :class="{ 'icon-only': iconOnly }"
    :aria-label="label"
    :aria-expanded="expanded"
    :popovertarget="id"
  >
    <img :src="icon" alt="" />
    <template v-if="!iconOnly">{{ label }}</template>
  </button>
  <div
    :id="id"
    ref="menu"
    class="anchor-menu"
    popover="auto"
    role="group"
    :aria-label="label"
    @beforetoggle="$event.newState === 'open' && positionMenu()"
    @toggle="onToggle"
  >
    <button v-for="(item, index) in items" :key="item.value" type="button" :autofocus="index === 0" @click="select(item.value)">
      <img :src="item.icon" alt="" />
      {{ item.label }}
    </button>
  </div>
</template>

<style scoped>
.anchor-trigger {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  gap: 7px;
  min-height: 36px;
  padding: 4px 11px;
  border: 1.4px solid currentColor;
  border-radius: 12px;
  background: transparent;
  font-size: 13px;
  font-weight: 750;
  white-space: nowrap;
}
.anchor-trigger img { display: block; width: 18px; height: 18px; }
.anchor-trigger.icon-only { width: 44px; height: 44px; padding: 0; border: 0; }
.anchor-trigger.icon-only img { width: 26px; height: 26px; }
.anchor-trigger[aria-expanded='true'] { background: var(--theme-tint, #e8efe3); color: var(--theme-text, #355f42); }
.anchor-trigger.icon-only[aria-expanded='true'] { background: #fcfcfa; }

.anchor-menu {
  position: fixed;
  inset: var(--menu-top) 0 auto auto;
  width: min(220px, calc(100vw - 28px));
  max-height: max(44px, calc(100dvh - var(--menu-top) - 12px));
  margin: 0;
  padding: 5px;
  overflow: auto;
  border: 1px solid var(--theme-line, #d4dfd2);
  border-radius: 16px 7px 16px 16px;
  background: #fcfcfa;
  color: var(--theme-ink, #26362a);
  box-shadow: 0 8px 22px #22391e24;
  transform-origin: top right;
}
.anchor-menu:popover-open { animation: menu-in 160ms ease-out; }
.anchor-menu button {
  display: flex;
  width: 100%;
  min-height: 44px;
  align-items: center;
  gap: 9px;
  padding: 6px 9px;
  border-radius: 10px;
  background: transparent;
  font-size: 14px;
  font-weight: 730;
  text-align: start;
}
.anchor-menu button img { width: 20px; height: 20px; flex: none; }
.anchor-menu button:hover, .anchor-menu button:focus-visible { background: var(--theme-tint, #e8efe3); }
.anchor-menu button:focus-visible { outline-offset: -2px; }

@keyframes menu-in { from { opacity: 0; transform: translateY(-4px) scale(.98); } }
@media (prefers-reduced-motion: reduce) { .anchor-menu:popover-open { animation: none; } }
</style>
