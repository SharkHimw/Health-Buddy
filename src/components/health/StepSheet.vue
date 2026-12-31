<script setup>
import { computed, inject, ref, useId, watch } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import HelpTip from '../shared/HelpTip.vue'
import { formatNumber, useHealthLog } from '../../data/healthLog.js'
import { stepCounterKey } from '../../data/steps.js'
import { devicePrivacyKey } from '../../data/devicePrivacy.js'
import { checkDevicePermissions, hasAndroidSettings, openAppSettings, requestDevicePermission } from '../../data/phoneSensors.js'

const props = defineProps({ autoplay: Boolean, setAutoplay: { type: Function, required: true } })
const autoplayError = ref(false)
const { today } = useHealthLog()
const { history, state, enabled, issue, storageError, start, stop } = inject(stepCounterKey)
const { allowed, setAllowed, temporary } = inject(devicePrivacyKey)
const id = useId()
const sheet = ref(null)
const view = ref('')
const privacy = computed(() => view.value === 'privacy')
const settings = computed(() => privacy.value || view.value === 'settings')
const titles = { privacy: '权限与隐私', settings: '计步与轮播', history: '最近 7 天的步数' }
const permissions = [
  { key: 'location', label: '运动定位（GPS）', purpose: '记录跑步、步行的里程和路线', off: '仅记录时长和步数' },
  { key: 'camera', label: '相机', purpose: '拍摄餐食照片', off: '仍可从相册选图或手动记录' },
]
const system = ref({})
const requesting = ref('')
const permissionIssue = ref('')
let readId = 0
const peak = computed(() => Math.max(1, ...history.value.map(day => day.count ?? 0)))

function open(nextView) {
  view.value = nextView
  permissionIssue.value = ''
  sheet.value.show()
}

async function refreshPermissions() {
  if (document.hidden || requesting.value) return
  const request = ++readId
  const current = await checkDevicePermissions().catch(() => ({}))
  if (request === readId) system.value = current
}

watch(privacy, (visible, _, cleanup) => {
  if (!visible) return
  refreshPermissions()
  window.addEventListener('focus', refreshPermissions)
  document.addEventListener('visibilitychange', refreshPermissions)
  cleanup(() => {
    readId++
    window.removeEventListener('focus', refreshPermissions)
    document.removeEventListener('visibilitychange', refreshPermissions)
  })
})

function systemLabel(key) {
  const state = system.value[key]
  if (state === 'granted') return '已获系统授权'
  if (state === 'denied') return hasAndroidSettings ? '请在系统设置中授权' : '请在浏览器设置中授权'
  return '使用时申请授权'
}

async function authorize(item) {
  if (requesting.value) return
  requesting.value = item.key
  permissionIssue.value = ''
  readId++
  try {
    system.value = await requestDevicePermission(item.key)
    if (system.value[item.key] !== 'granted') {
      permissionIssue.value = item.key === 'location' ? '请在系统设置中允许精确定位。' : '请在系统设置中允许使用相机。'
    }
  } catch {
    permissionIssue.value = '无法申请权限，请前往系统设置查看。'
  } finally {
    requesting.value = ''
  }
}

function toggle(item) {
  const next = !allowed[item.key]
  setAllowed(item.key, next)
  permissionIssue.value = ''
  if (next && hasAndroidSettings && system.value[item.key] !== 'granted') authorize(item)
}

async function managePermissions() {
  permissionIssue.value = ''
  try {
    await openAppSettings()
  } catch {
    permissionIssue.value = '请从手机设置进入健康伙伴的应用权限。'
  }
}

defineExpose({ open })
</script>

<template>
  <HealthSheet ref="sheet" :title="titles[view] || titles.history" dismissible
    :help="settings ? '' : 'step-history'" @closed="view = ''">
    <template v-if="settings">
      <template v-if="privacy">
        <div v-for="item in permissions" :key="item.key" class="step-setting device-setting">
          <div class="device-copy">
            <label :for="id + item.key">{{ item.label }}</label>
            <p :id="id + item.key + '-detail'" class="step-info">{{ allowed[item.key] ? item.purpose : item.off }}</p>
            <template v-if="allowed[item.key]">
              <button v-if="hasAndroidSettings && system[item.key]?.startsWith('prompt')" type="button"
                class="grant-button" :disabled="!!requesting" :aria-label="'申请' + item.label + '权限'" @click="authorize(item)">
                {{ requesting === item.key ? '正在申请…' : '申请系统授权' }}
              </button>
              <p v-else class="permission-state">{{ systemLabel(item.key) }}</p>
            </template>
          </div>
          <button :id="id + item.key" class="step-switch" type="button" role="switch" :aria-checked="allowed[item.key]"
            :aria-describedby="id + item.key + '-detail'" :disabled="!!requesting" @click="toggle(item)">
            <span aria-hidden="true" />
          </button>
        </div>
        <p v-if="temporary" class="step-issue" role="alert">权限偏好仅在本次打开时生效。</p>
        <p v-if="permissionIssue" class="step-issue" role="alert">{{ permissionIssue }}</p>
      </template>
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
      <div v-if="privacy" class="system-access">
        <p class="step-info">开关仅对本机当前账号生效。{{ hasAndroidSettings ? '如需撤销系统授权，请在应用信息中选择「权限」。' : '如需撤销网站授权，请在浏览器设置中操作。' }}</p>
        <button v-if="hasAndroidSettings" type="button" class="sheet-button" :disabled="!!requesting" @click="managePermissions">打开系统设置</button>
      </div>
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
.device-setting { gap: 10px; padding-block: 5px; }
.device-copy { flex: 1; min-width: 0; }
.device-setting .step-switch { flex: none; min-width: 48px; }
.device-setting .step-info, .system-access .step-info { margin: 2px 0 0; }
.permission-state, .grant-button { color: var(--sheet-action); font-size: 13px; line-height: 1.5; }
.grant-button { min-height: 44px; margin: -4px 0 -6px; padding: 0; background: transparent; font-weight: 750; }
.system-access { display: grid; gap: 12px; margin-top: 6px; padding-top: 10px; border-top: 1px solid var(--sheet-line); }
.system-access .sheet-button { min-height: 48px; }
.step-switch:disabled, .grant-button:disabled { opacity: .6; }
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
