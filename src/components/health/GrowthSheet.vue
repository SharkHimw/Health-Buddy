<script setup>
import { computed, ref } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import HelpTip from '../shared/HelpTip.vue'
import PetImage from '../shared/PetImage.vue'
import GrowthChallenges from './GrowthChallenges.vue'
import { stages } from '../../data/growth.js'

const props = defineProps({ pet: Object, diary: Object, failed: Boolean, previewing: Boolean })
defineEmits(['retry'])
const sheet = ref(null)
const view = ref('progress')
const art = ref('baby')
const pose = ref('walking')
const limit = ref(14)
const dev = import.meta.env.DEV
const goose = computed(() => props.pet.species === 'GOOSE')
const views = computed(() => goose.value ? { progress: '进度', diary: '日记', gallery: '图鉴' } : { progress: '进度', diary: '日记' })
const days = computed(() => props.diary?.days.slice().reverse() ?? [])
const today = computed(() => days.value.find(d => d.date === props.diary?.today))
const together = computed(() => props.diary?.adopted
  ? Math.max(1, 1 + Math.round((Date.parse(props.diary.today) - Date.parse(props.diary.adopted)) / 86400000)) : 0)
const poses = {
  walking: '散步', running: '跑步', 'workout-paused': '喘气', looking: '张望', resting: '小憩',
  sleeping: '打盹', playing: '玩球', dining: '吃饭', studying: '学习', working: '工作',
  awake: '醒着', gripping: '探头', avatar: '头像', runinschool: '接力', scarf: '围巾',
  sick: '生病', tummy: '肚子疼', recovering: '恢复中',
}
const unlocked = computed(() => stages.filter(s => dev || s.start <= props.pet.total))
const shown = computed(() => unlocked.value.find(s => s.id === art.value) ?? unlocked.value[0])
const dates = computed(() => [props.diary?.adopted, props.diary?.youthAt, props.diary?.adultAt])

function open(initial) {
  view.value = initial
  art.value = props.pet.stage
  pose.value = 'walking'
  limit.value = 14
  sheet.value.show()
}
defineExpose({ open })
</script>

<template>
  <HealthSheet ref="sheet" :title="view === 'progress' ? '成长进度' : view === 'diary' ? '成长记录' : '形象图鉴'"
    :help="view === 'progress' ? 'growth' : ''" class="growth" dismissible>
    <div class="sheet-segments" role="group" aria-label="查看成长">
      <button v-for="(label, key) in views" :key="key" type="button" :aria-pressed="view === key" @click="view = key">{{ label }}</button>
    </div>

    <p v-if="previewing" class="sheet-hint">正在预览临时成长点数和里程碑，加油站与运动明细仍按实际记录统计。</p>
    <p v-if="failed" class="sync-error" role="alert">成长数据暂未同步。<button type="button" @click="$emit('retry')">重新加载</button></p>
    <p v-else-if="!diary" role="status">正在读取成长记录…</p>
    <template v-if="view === 'progress'">
      <p v-if="pet.healthStatus === 'sick'" class="tip">小鹅正在养病，今天暂停成长。运动照常记录，恢复后从新运动开始累计。</p>
      <section class="summary">
        <div class="dial" :style="{ '--angle': pet.growth + '%' }">
          <PetImage pose="awake" alt="" />
          <b>{{ pet.growth }}%</b>
        </div>
        <div>
          <h3>{{ pet.name }} · {{ pet.stageLabel }}</h3>
          <p>Lv.{{ pet.level }}　累计 {{ pet.total }} 点</p>
          <strong>距离{{ pet.nextLabel }}还差 {{ pet.remaining }} 点</strong>
          <p>{{ pet.stage === 'adult' ? '本级' : '本阶段' }} {{ pet.earned }} / {{ pet.required }} 点</p>
        </div>
      </section>
      <section v-if="diary && !failed" class="daily">
        <h3>今日获得 <strong>{{ (today?.activity ?? 0) + (today?.bonus ?? 0) }} / 30 点</strong></h3>
        <p>运动陪伴 <b>+{{ today?.activity ?? 0 }}</b></p>
        <p>每日陪伴奖励 <b>+{{ today?.bonus ?? 0 }}</b></p>
      </section>
      <GrowthChallenges v-if="diary && !failed" :diary="diary" :total="pet.total" />
    </template>

    <template v-else-if="view === 'diary' && diary && !failed">
      <h3>{{ together ? '和' + pet.name + '相伴的第 ' + together + ' 天' : pet.name + '的成长历程' }}</h3>
      <p class="tip">Lv.{{ pet.level }} · 累计 {{ pet.total }} 点</p>
      <div class="journey">
        <div v-for="(s, i) in stages" :key="s.id" :class="{ locked: pet.total < s.start }">
          <PetImage :stage="s.id" pose="awake" alt="" />
          <b>{{ s.label }}</b><small>{{ dates[i] || (s.start + ' 点解锁') }}</small>
        </div>
      </div>
      <h3>每日明细<HelpTip label="每日明细" topic="diary" /></h3>
      <div v-for="day in days.slice(0, limit)" :key="day.date" class="entry">
        <div>{{ day.date }}<small>运动 +{{ day.activity }}　陪伴奖励 +{{ day.bonus }}</small></div>
        <strong>+{{ day.activity + day.bonus }} 点</strong>
      </div>
      <button v-if="days.length > limit" type="button" class="sheet-button more" @click="limit += 14">查看更多</button>
      <p v-if="!days.length" class="tip">保存第一条运动记录后，就能在这里回顾啦。</p>
    </template>

    <template v-else-if="view === 'gallery'">
      <div class="ages" role="group" aria-label="预览成长阶段">
        <button v-for="s in stages" :key="s.id" type="button" :disabled="!dev && pet.total < s.start"
          :aria-pressed="shown.id === s.id" @click="art = s.id">{{ s.label }}</button>
      </div>
      <div class="pose-preview" :class="pose">
        <PetImage :stage="shown.id" :pose="pose" :alt="shown.label + pet.name + poses[pose]" />
      </div>
      <p v-if="dev && shown.start > pet.total" class="tip">开发预览 · 不改变实际等级</p>
      <div class="poses" role="group" aria-label="选择动作">
        <button v-for="(label, key) in poses" :key="key" type="button" :aria-pressed="pose === key" @click="pose = key">{{ label }}</button>
      </div>
    </template>
  </HealthSheet>
</template>

<style scoped>
.growth { height: min(90dvh, 808px); }
.growth :deep(.health-sheet-frame) { height: 100%; }
.growth .sheet-segments { position: sticky; top: -14px; z-index: 1; box-shadow: 0 -14px var(--sheet-surface); }
.growth .sheet-segments button, .growth .poses button { min-height: 44px; touch-action: manipulation; }
.growth h3 { margin: 0; font-weight: 750; font-size: 17px; line-height: 1.4; overflow-wrap: anywhere; }
.growth p { margin: 0; color: var(--sheet-subtle); font-size: 14px; }
.growth strong { color: var(--sheet-action); }
.summary { display: flex; align-items: center; gap: clamp(12px, 4vw, 22px); padding-block: 6px 16px; }
.summary strong { display: block; margin: 9px 0 2px; font-size: 15px; }
.dial { width: clamp(95px, 29vw, 126px); aspect-ratio: 1; border-radius: 50%; position: relative; flex: none;
  background: conic-gradient(var(--leaf) var(--angle), var(--theme-track, #dfe9d8) 0); }
.dial::before { content: ''; position: absolute; inset: 7px; background: #fffef9; border-radius: 50%; }
.dial img { position: absolute; top: 1%; width: 90%; left: 5%; }
.dial b { position: absolute; bottom: 11%; width: 100%; text-align: center; font-size: 16px; color: var(--sheet-action); }
.daily { padding: 14px 16px; background: var(--sheet-wash); border-radius: 18px; }
.daily h3, .daily p, .entry { display: flex; justify-content: space-between; align-items: center; }
.daily p { margin-top: 7px; }
@media (max-height: 889px) {
  .growth .sheet-segments { margin-bottom: 8px; }
  .summary { padding-block: 4px 10px; }
  .daily { padding-block: 10px; }
  .daily p { margin-top: 4px; }
}
.growth .tip { margin: 10px 0 0; font-size: 13px; line-height: 1.65; }
.journey, .ages, .poses { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 6px; text-align: center; }
.journey { margin: 4px 0 22px; }
.journey img { width: 100%; display: block; }
.locked img { filter: grayscale(1); opacity: .45; }
.growth small { display: block; color: var(--sheet-subtle); font-size: 12px; }
.entry { padding-block: 10px; border-bottom: 1px solid var(--sheet-line); font-variant-numeric: tabular-nums; }
.more { margin-top: 12px; width: 100%; }
.poses { grid-template-columns: repeat(5, minmax(0, 1fr)); margin-top: 10px; }
.poses button, .ages button, .sync-error button { background: var(--sheet-wash); color: var(--sheet-action); border-radius: 12px; font-size: 14px; min-height: 44px; }
.poses [aria-pressed=true], .ages [aria-pressed=true] { background: var(--sheet-action); color: white; }
.ages button:disabled { opacity: .55; }
.pose-preview { position: relative; height: clamp(125px, 21dvh, 176px); display: grid; place-items: center; }
.pose-preview img { position: absolute; width: 100%; height: 100%; object-fit: contain; }
.avatar img { height: 65%; }
.growth :deep(.health-sheet-body) { scrollbar-width: none; }
.poses button { padding: 0 2px; }
.gripping::before { position: absolute; content: ''; inset: 80% 10% 0; background: var(--theme-accent, #779759); border-radius: 14px; }
</style>
