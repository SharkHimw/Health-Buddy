<script setup>
import { computed, inject, ref } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import { formatNumber, useHealthLog } from '../../data/healthLog.js'
import { stepCounterKey } from '../../data/steps.js'

const props = defineProps({ autoplay: Boolean, setAutoplay: { type: Function, required: true } })
const autoplayError = ref(false)
const { today } = useHealthLog()
const { history, state, enabled, issue, storageError, start, stop } = inject(stepCounterKey)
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
  <HealthSheet ref="sheet" :title="settings ? '计步与轮播' : '最近 7 天的步数'" dismissible>
    <template v-if="settings">
      <button type="button" class="step-switch" role="switch" :aria-checked="enabled" :disabled="state === 'requesting'"
        @click="enabled ? stop() : start()">
        自动计步
        <span aria-hidden="true" />
      </button>
      <p class="step-info">页面可见时通过手机运动传感器估算步数，锁屏或切到后台会暂停。步数仅供参考，不计入运动任务或宠物成长。</p>
      <p v-if="state === 'requesting'" class="step-info" role="status">等待运动权限…</p>
      <p v-if="state === 'waiting'" class="step-info" role="status">正在连接运动传感器…</p>
      <p v-if="issue" class="step-issue" role="alert">{{ issue }}</p>
      <button type="button" class="step-switch" role="switch" :aria-checked="autoplay"
        @click="autoplayError = !props.setAutoplay(!autoplay)">
        统计卡片自动轮播
        <span aria-hidden="true" />
      </button>
      <p class="step-info">开启后，「记录」页的统计卡片每 6 秒切换一次。关闭后仍可左右滑动。</p>
      <p v-if="autoplayError" class="step-issue" role="alert">浏览器无法保存偏好，轮播设置仅本次生效。</p>
    </template>
    <ol v-else class="step-days">
      <li v-for="{ day, count: value } in history" :key="day" :class="{ today: day === today }">
        <time :datetime="day">{{ day === today ? '今天' : day.slice(5).replace('-', '/') }}</time>
        <span class="track"><span :style="{ width: (value ?? 0) / peak * 100 + '%' }"></span></span>
        <span>{{ value == null ? '未记录' : formatNumber(value) + ' 步' }}</span>
      </li>
    </ol>
    <p v-if="!settings && !enabled" class="step-info">可在首页的「设置」中开启自动计步。</p>
    <p v-if="!settings" class="step-info">步数仅供日常参考，不计入运动任务或宠物成长。最近 7 天的数据保存在当前浏览器。</p>
    <p v-if="storageError" class="step-issue" role="alert">无法保存步数，请检查浏览器存储权限。</p>
  </HealthSheet>
</template>

<style scoped>
.step-switch { display: flex; align-items: center; justify-content: space-between; width: 100%; padding: 0; min-height: 48px; font-weight: 750; background: transparent; }
.step-switch ~ .step-switch { margin-top: 16px; padding-top: 10px; border-top: 1px solid var(--sheet-line); }
.step-switch span { display: grid; width: 48px; height: 28px; border: 1px solid #7c907d; padding: 3px; border-radius: 20px; background: var(--sheet-wash); }
.step-switch span::before { width: 20px; height: 20px; border: 1px solid #7c907d; border-radius: 50%; background: white; content: ''; }
.step-switch[aria-checked=true] span { justify-items: end; background: var(--sheet-action); }
.step-days { margin: 0 0 12px; padding: 0; list-style: none; font-size: 14px; font-variant-numeric: tabular-nums; }
.step-days li { display: grid; grid-template-columns: 46px 1fr 84px; align-items: center; gap: 10px; min-height: 35px; }
.step-days li > span:last-child { text-align: end; }
.today { color: var(--sheet-action); font-weight: 800; }
.track, .track span { display: block; height: 9px; border-radius: 10px; background: var(--sheet-wash); }
.track span { background: #9dba85; }
.today .track span { background: var(--deep-leaf); }
.step-info, .step-issue { margin-top: 6px; color: var(--sheet-subtle); font-size: 13px; line-height: 1.6; }
.step-issue { color: #93382f; }
</style>
