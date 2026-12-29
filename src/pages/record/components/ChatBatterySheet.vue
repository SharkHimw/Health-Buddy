<script setup>
import { computed, inject, ref } from 'vue'
import { helpKey } from '../../../data/helpKey.js'
import HealthSheet from '../../../components/shared/HealthSheet.vue'

const props = defineProps({ petName: String, battery: Object, countdown: String, failure: String, busy: Boolean })
const emit = defineEmits(['refresh', 'recharge'])
const sheet = ref(null)
const amount = computed(() => props.battery ? Math.min(100 - props.battery.level, props.battery.reserve) : 0)
const openHelp = inject(helpKey, null)
function show() {
  sheet.value.show()
  emit('refresh')
}
defineExpose({ show })
</script>

<template>
  <HealthSheet ref="sheet" :title="petName + '的手机'" dismissible :busy="busy">
    <section class="phone">
      <p v-if="failure" role="alert">{{ failure }} <button type="button" @click="emit('refresh')">重试</button></p>
      <template v-if="battery">
        <div class="charge" :class="{ low: battery.level < 20 }">
          <div>
            <strong>{{ battery.level }}<small>%</small></strong>
            <div class="meter"><i :style="{ width: battery.level + '%' }"></i></div>
            <p>{{ countdown }} 后充满</p>
          </div>
          <svg class="handset" viewBox="0 0 108 100" aria-hidden="true">
            <ellipse cx="56" cy="91" rx="29" ry="4" fill="#344c2e" opacity=".11" />
            <g transform="rotate(11 55 49)" stroke="#354233" stroke-width="2" stroke-linejoin="round">
              <rect x="30" y="8" width="49" height="82" rx="11" fill="currentColor" />
              <rect x="27" y="6" width="49" height="82" rx="11" fill="#fffdf4" />
              <rect x="31" y="10" width="41" height="74" rx="7" fill="var(--screen)" stroke-width="1.4" />
              <path d="M39 11 32 32v19l14-40Z" fill="#fff" opacity=".42" stroke="none" />
              <path d="M45 14h13M45 80h13M26 25v5m0 5v8m52-11v10" stroke-linecap="round" />
              <rect x="38" y="38" width="25" height="16" rx="3.5" fill="#fffdf4" />
              <path d="M64 43h2v6h-2" fill="#354233" />
              <rect x="40.5" y="40.5" :width="battery.level / 5" height="11" rx="1.4" fill="currentColor" stroke="none" />
              <path v-if="battery.level < 4" d="M51 42v4m0 3v.2" stroke="currentColor" stroke-linecap="round" />
            </g>
            <path d="M16 21v12m-6-6h12m66 29v8m-4-4h8" stroke="currentColor" stroke-linecap="round" stroke-width="2.4" />
            <path d="M88 12q0 9 8 9-8 0-8 9 0-9-8-9 8 0 8-9" fill="#efb141" />
          </svg>
        </div>
        <div class="reserve">
          <div>
            <h3>备用电量 {{ battery.reserve }}%</h3>
            <p>今日已获得 {{ battery.earned }}% / 20%</p>
          </div>
          <button type="button" :disabled="!amount || busy" @click="emit('recharge')">
            {{ busy ? '充电中…' : amount ? '充入 ' + amount + '%' : battery.level === 100 ? '电量已满' : '暂无备用电量' }}
          </button>
        </div>
        <div class="weekly">
          <h3>本周运动达标 {{ battery.qualifyingDays }} 天</h3>
          <button v-if="openHelp" type="button" class="rules" aria-haspopup="dialog" @click="openHelp('cost')">电量规则 <span aria-hidden="true">›</span></button>
        </div>
        <div class="track" aria-hidden="true">
          <span v-for="n in 5" :key="n" :class="{ done: battery.qualifyingDays >= n }">
            {{ n === 5 ? '+15%' : battery.qualifyingDays >= n ? '✓' : n }}
          </span>
        </div>
      </template>
      <p v-else-if="!failure">正在同步电量…</p>
    </section>
  </HealthSheet>
</template>

<style scoped>
.phone { font-size: 14px; line-height: 1.6; color: var(--ink); padding-bottom: 12px; }
.phone p { margin: 0; color: var(--muted); }
.phone h3 { font-size: 16px; margin: 0; }
.charge { display: flex; justify-content: space-between; align-items: center; padding: 13px 18px; background: var(--record-tint); color: var(--record-green); border-radius: 20px; }
.charge.low { color: #9a4b25; background: #fff0d9; }
.charge > div { flex: 1; }
.charge strong { font-size: 42px; font-variant-numeric: tabular-nums; line-height: 1; letter-spacing: -1px; }
.charge small { font-size: 21px; }
.handset { --screen: var(--theme-soft, #d1e7bc); flex: none; width: 31%; max-width: 100px; margin: -6px 0 -6px 14px; }
.low .handset { --screen: #ffe0ae; }
.meter { height: 9px; margin: 9px 0; border-radius: 5px; background: #ffffffbf; overflow: hidden; }
.meter i { display: block; height: 100%; background: currentColor; border-radius: inherit; }
.charge p { color: inherit; font-variant-numeric: tabular-nums; }
.reserve { display: flex; margin: 16px 0 5px; align-items: center; justify-content: space-between; gap: 5px; }
.phone button { color: white; background: var(--record-green); padding: 8px 13px; min-height: 42px; font-size: 14px; border: 0; font-weight: 700; border-radius: 22px; }
.phone button:disabled { color: var(--muted); background: var(--record-tint); }
.track { display: flex; align-items: center; margin: 10px 0; }
.track span { text-align: center; border-radius: 20px; line-height: 30px; min-width: 30px; background: var(--record-tint); color: var(--record-green); font-weight: bold; }
.track span:last-child { padding-inline: 10px; background: #fff0d9; color: #894219; }
.track span.done { background: var(--record-green); color: white; }
.track { justify-content: space-between; background: linear-gradient(var(--record-border),var(--record-border)) center / 95% 2px no-repeat; }
.reserve p { font-size: 13px; }
.weekly { display: flex; justify-content: space-between; align-items: center; border-top: 1px solid var(--record-border); padding-top: 5px; }
.weekly .rules { color: var(--record-green); background: transparent; padding: 0 3px 0 8px; font-size: 13px; }
.rules span { font-size: 18px; vertical-align: -1px; }
.weekly + .track { margin: 3px 0 0; }
</style>
