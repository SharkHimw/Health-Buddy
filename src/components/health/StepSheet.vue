<script setup>
import { computed, inject, ref, useId } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import HelpTip from '../shared/HelpTip.vue'
import { formatNumber, useHealthLog } from '../../data/healthLog.js'
import { stepCounterKey } from '../../data/steps.js'

const props = defineProps({ autoplay: Boolean, setAutoplay: { type: Function, required: true } })
const autoplayError = ref(false)
const { today } = useHealthLog()
const { history, state, enabled, issue, storageError, start, stop } = inject(stepCounterKey)
const id = useId()
const sheet = ref(null)
const settings = ref(false)
const peak = computed(() => Math.max(1, ...history.value.map(day => day.count ?? 0)))
function open(view) {
  settings.value = view === 'settings'
  sheet.value.show()
}
defineExpose({ open })
</script>

<template>
  <HealthSheet ref="sheet" :title="settings ? '计步与轮播' : '最近 7 天的步数'" dismissible
    :help="settings ? '' : 'step-history'">
    <template v-if="settings">
      <div class="step-setting">
        <label :for="id + '-steps'">自动计步</label>
        <HelpTip label="自动计步" topic="steps" />
        <button :id="id + '-steps'" type="button" class="step-switch" role="switch" :aria-checked="enabled" :disabled="state === 'requesting'"
          @click="enabled ? stop() : start()">
          <span aria-hidden="true" />
        </button>
      </div>
      <p v-if="state === 'requesting'" class="step-info" role="status">等待运动权限…</p>
      <p v-if="state === 'waiting'" class="step-info" role="status">正在连接运动传感器…</p>
      <p v-if="issue" class="step-issue" role="alert">{{ issue }}</p>
      <div class="step-setting">
        <label :for="id + '-cards'">统计卡片自动轮播</label>
        <HelpTip label="统计卡片自动轮播" topic="slides" />
        <button :id="id + '-cards'" type="button" class="step-switch" role="switch" :aria-checked="autoplay"
          @click="autoplayError = !props.setAutoplay(!autoplay)">
          <span aria-hidden="true" />
        </button>
      </div>
      <p v-if="autoplayError" class="step-issue" role="alert">浏览器无法保存偏好，轮播设置仅本次生效。</p>
    </template>
    <ol v-else class="step-days">
      <li v-for="{ day, count: value } in history" :key="day" :class="{ today: day === today }">
        <time :datetime="day">{{ day === today ? '今天' : day.slice(5).replace('-', '/') }}</time>
        <span class="track"><span :style="{ width: (value ?? 0) / peak * 100 + '%' }"></span></span>
        <span>{{ value == null ? '未记录' : formatNumber(value) + ' 步' }}</span>
      </li>
    </ol>
    <p v-if="storageError" class="step-issue" role="alert">无法保存步数，请检查浏览器存储权限。</p>
  </HealthSheet>
</template>

<style scoped>
.step-setting { display: flex; align-items: center; min-height: 48px; }
.step-setting label { font-weight: 750; cursor: pointer; }
.step-setting ~ .step-setting { margin-top: 6px; padding-top: 6px; border-top: 1px solid var(--sheet-line); }
.step-switch { display: flex; align-items: center; justify-content: flex-end; flex: 1; padding: 0; min-height: 48px; background: transparent; }
.step-switch span { display: grid; width: 48px; height: 28px; border: 1px solid var(--theme-muted, #7c907d); padding: 3px; border-radius: 20px; background: var(--sheet-wash); }
.step-switch span::before { width: 20px; height: 20px; border: 1px solid var(--theme-muted, #7c907d); border-radius: 50%; background: white; content: ''; }
.step-switch[aria-checked=true] span { justify-items: end; background: var(--sheet-action); }
.step-days { margin: 0 0 12px; padding: 0; list-style: none; font-size: 14px; font-variant-numeric: tabular-nums; }
.step-days li { display: grid; grid-template-columns: 46px 1fr 84px; align-items: center; gap: 10px; min-height: 35px; }
.step-days li > span:last-child { text-align: end; }
.today { color: var(--sheet-action); font-weight: 800; }
.track, .track span { display: block; height: 9px; border-radius: 10px; background: var(--sheet-wash); }
.track span { background: var(--theme-outline, #9dba85); }
.today .track span { background: var(--deep-leaf); }
.step-info, .step-issue { margin-top: 6px; color: var(--sheet-subtle); font-size: 13px; line-height: 1.6; }
.step-issue { color: #93382f; }
</style>
