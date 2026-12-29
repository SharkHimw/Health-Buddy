<script setup>
import { computed } from 'vue'
import { growthChallenges, growthMilestones } from '../../data/growthChallenges.js'
import gift from '../../assets/growth-gift.svg'
import PetImage from '../shared/PetImage.vue'
import HelpTip from '../shared/HelpTip.vue'

const props = defineProps({
  diary: { type: Object, required: true },
  total: { type: Number, required: true },
})
const tasks = computed(() => growthChallenges(props.diary))
const finished = computed(() => tasks.value.filter(task => task.value >= task.target).length)
const milestones = computed(() => growthMilestones(props.total))
</script>

<template>
  <section class="station" aria-label="加油站">
    <header>
      <h3>加油站<HelpTip label="加油站" topic="gift" /></h3>
      <span>{{ finished === tasks.length ? '全部达成！' : '周一换新 · 已完成 ' + finished + '/' + tasks.length }}</span>
    </header>
    <div v-for="task in tasks" :key="task.key" class="task" :class="{ done: task.value >= task.target }">
      <div class="track">
        <div class="caption">
          <small :class="{ monthly: task.period === '本月' }">{{ task.period }}</small>
          <b>{{ task.title }}</b>
          <strong>{{ Math.min(task.value, task.target) }} / {{ task.target }} {{ task.unit }}</strong>
        </div>
        <progress :aria-label="task.period + task.title" :max="task.target" :value="Math.min(task.value, task.target)" />
      </div>
      <img :src="gift" :alt="task.value >= task.target ? '挑战已达成' : '挑战未达成'" />
    </div>
  </section>
  <section class="milestones" aria-label="里程碑">
    <header>
      <h3>里程碑</h3>
      <span>阶段礼物待定</span>
    </header>
    <div class="stages">
      <div v-for="stage in milestones" :key="stage.id" class="stage" :class="{ done: !stage.remaining }">
        <PetImage :stage="stage.id" pose="avatar" alt="" />
        <div>
          <b>{{ stage.label }}</b>
          <small>累计 {{ stage.start }} 点</small>
        </div>
        <strong>
          <img :src="gift" alt="" />
          {{ stage.remaining ? '还差 ' + stage.remaining + ' 点' : '已达成' }}
        </strong>
      </div>
    </div>
  </section>
</template>

<style scoped>
section { margin-top: 12px; border-radius: 18px; padding: 12px 15px 15px; }
.station { background: #fffefa; border: 1px solid var(--sheet-line); }
header, h3, .task, .caption, .stage strong { display: flex; align-items: center; }
header { justify-content: space-between; gap: 6px; }
header > span, small { font-size: 12px; color: var(--sheet-subtle); }
h3 { margin: 0; font-size: 17px; font-weight: 750; line-height: 1.4; }
.task { gap: 10px; margin-top: 11px; font-size: 14px; }
.task:first-of-type { margin-top: 6px; }
.track { flex: 1; min-width: 0; }
.caption { gap: 6px; }
.caption small { flex: none; padding: 2px 5px; border-radius: 6px; background: var(--sheet-wash); color: var(--sheet-action); font-weight: 700; }
.caption .monthly { background: #faebcb; color: #855a20; }
.caption strong { margin-left: auto; color: var(--sheet-action); font-size: 13px; font-variant-numeric: tabular-nums; white-space: nowrap; }
.task img { width: 26px; }
.task:not(.done) img, .stage:not(.done) strong img { filter: grayscale(1) sepia(.2); opacity: .56; }
progress { display: block; width: 100%; height: 6px; margin-top: 5px; appearance: none; background: var(--theme-tint, #e4ecdf); border: none; border-radius: 9px; overflow: hidden; }
progress::-webkit-progress-bar { background: var(--theme-tint, #e4ecdf); }
progress::-webkit-progress-value { background: var(--theme-accent, #78a358); border-radius: 9px; }
progress::-moz-progress-bar { background: var(--theme-accent, #78a358); border-radius: 9px; }
.milestones { background: var(--sheet-wash); }
.stages { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; margin-top: 9px; }
.stage { display: grid; grid-template-columns: auto auto; align-items: center; justify-content: center; gap: 6px 9px; border-radius: 13px; background: var(--sheet-surface); padding: 10px 4px; font-size: 14px; }
.stage > img { width: 38px; height: 38px; object-fit: contain; background: var(--theme-soft, #e2ebd7); border-radius: 50%; }
.stage small { display: block; margin-top: 2px; }
.stage strong { grid-column: 1 / -1; justify-content: center; gap: 5px; color: var(--sheet-subtle); font-size: 12px; }
.stage strong img { width: 17px; }
.stage.done { background: #fff9e9; }
.stage.done strong { color: #865617; }
@media (max-height: 889px) {
  section { margin-top: 9px; padding-block: 8px 11px; }
  .task { margin-top: 9px; }
  .stages { margin-top: 6px; }
  .stage { padding-block: 8px; }
}
@media (max-width: 360px) {
  section { padding-inline: 10px; }
  .task, .stage { font-size: 13px; gap: 6px; }
  .caption { gap: 4px; }
  .caption strong, small, header > span { font-size: 11px; }
  .stage > img { width: 32px; height: 32px; }
}
</style>
