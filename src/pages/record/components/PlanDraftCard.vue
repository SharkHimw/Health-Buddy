<script setup>
import { computed } from 'vue'
import { describeTask, planRange } from '../../../data/chatPlan.js'
import { planTypes } from '../../../data/healthLog.js'
import calendarIcon from '../../../assets/calendar.svg'
import sportIcon from '../../../assets/sport.svg'
import foodIcon from '../../../assets/food.svg'
import recordIcon from '../../../assets/record.svg'

const props = defineProps({
  card: { type: Object, required: true },
  active: Boolean,
  busy: Boolean,
  canUndo: Boolean,
  outdated: Boolean,
})
const emit = defineEmits(['action'])
const plan = computed(() => props.card.draft)
const tasks = computed(() => plan.value.tasks ?? [plan.value])
const range = computed(() => planRange(plan.value).map((day, i, list) => {
  const [y, m, d] = day.split('-')
  return (i && y === list[0].slice(0, 4) ? '' : y + '.') + m + '.' + d
}).join(' – '))
const heading = computed(() => props.card.savedId ? '已创建' : props.active ? '草稿 · 未保存' : '历史草稿')
const icon = type => type === 'meal' ? foodIcon : type === 'general' ? recordIcon : sportIcon
</script>

<template>
  <article class="plan-paper" :class="{ archived: !active && !card.savedId }" :aria-label="heading + ' ' + plan.title">
    <header>
      <img :src="calendarIcon" alt="" />
      <span>{{ plan.period === 'week' ? '周计划' : '阶段目标' }} · {{ heading }}</span>
      <small v-if="!card.savedId">第 {{ card.edition }} 版</small>
    </header>
    <details v-if="!active && !card.savedId">
      <summary>{{ plan.title }} · {{ range }}</summary>
      <p v-for="(task, index) in tasks" :key="index">{{ task.title }} · {{ describeTask(task) }}
        <span v-for="slot in task.mealWindows" :key="slot.start"> {{ slot.start }}–{{ slot.end }}</span>
      </p>
    </details>
    <template v-else>
      <h3>{{ plan.title }}</h3>
      <p class="range">{{ range }}</p>
      <ul>
        <li v-for="(task, index) in tasks" :key="index" :class="{ changed: active && card.changed?.includes(index) }">
          <img :src="icon(task.type)" alt="" />
          <div>
            <strong>{{ task.title }}</strong>
            <em v-if="active && card.changed?.includes(index)">已调整</em>
            <p>{{ planTypes[task.type].label }} · {{ describeTask(task) }}</p>
            <p v-if="task.mealWindows?.length" class="slots">
              <span v-for="slot in task.mealWindows" :key="slot.start">{{ slot.start }}–{{ slot.end }}</span>
            </p>
          </div>
        </li>
      </ul>
      <template v-if="active">
        <p v-if="card.removed?.length" class="hint">已移除 {{ card.removed.join('、') }}</p>
        <p v-if="outdated" class="hint">原计划已过期，请调整日期后再创建。</p>
        <div class="buttons">
          <button class="create" :disabled="busy || outdated" @click="emit('action', 'save')">确认创建</button>
          <button :disabled="busy" @click="emit('action', 'editor')">查看并编辑</button>
        </div>
        <div class="links">
          <button :disabled="busy || !canUndo" @click="emit('action', 'undo')">撤销修改</button>
          <button :disabled="busy" @click="emit('action', 'regenerate')">重新生成</button>
          <button :disabled="busy" @click="emit('action', 'cancel')">取消草稿</button>
        </div>
      </template>
      <div v-else class="buttons">
        <button class="create" :disabled="busy" @click="emit('action', 'view')">查看计划</button>
        <button :disabled="busy" @click="emit('action', 'manage')">管理计划</button>
      </div>
    </template>
  </article>
</template>

<style scoped>
.plan-paper {
  margin: 12px 0 0 18px;
  padding: 0 15px 13px;
  border-radius: 6px 19px 19px;
  background: var(--record-card);
  border: 1px solid var(--record-border);
  box-shadow: var(--record-shadow);
  color: var(--ink);
  overflow-wrap: anywhere;
  font-size: 14px;
}
.plan-paper header { margin: 0 -15px; padding: 10px 15px; display: flex; gap: 7px; align-items: center; font-size: 13px; font-weight: 750; border-radius: 6px 19px 0 0; background: var(--record-tint); color: var(--record-green); }
.plan-paper img { width: 20px; height: 20px; flex: none; }
.plan-paper header small { font-size: 12px; margin-left: auto; }
.plan-paper h3 { margin: 13px 0 2px; font-size: 19px; }
.plan-paper p { line-height: 1.55; color: var(--muted); font-size: 13px; margin: 0; font-variant-numeric: tabular-nums; }
.plan-paper ul { padding: 0; margin: 11px 0 14px; list-style: none; border-bottom: 1px solid var(--record-border); }
.plan-paper li { display: flex; align-items: start; gap: 10px; padding: 11px 0; border-top: 1px solid var(--record-border); }
.plan-paper li img { margin-top: 1px; }
.plan-paper li div { min-width: 0; }
.plan-paper strong { font-size: 15px; line-height: 1.5; }
.plan-paper em { font-size: 12px; font-style: normal; margin-left: 7px; color: var(--record-green); }
.plan-paper .slots { display: flex; flex-wrap: wrap; gap: 1px 12px; margin-top: 3px; color: var(--ink); }
.buttons, .links { display: flex; gap: 7px; }
.plan-paper button { min-height: 42px; border: 0; border-radius: 13px; flex: 1; background: var(--record-tint); font-weight: 750; color: var(--record-green); font-size: 14px; }
.plan-paper button.create { background: var(--record-green); color: white; }
.plan-paper .links { margin-bottom: -10px; }
.links button { color: var(--muted); font-size: 13px; background: none; font-weight: 550; }
.plan-paper .hint { margin-bottom: 10px; color: #985024; }
.plan-paper .changed { background: linear-gradient(90deg, transparent, var(--record-tint)); }
.plan-paper summary { margin-top: 9px; cursor: pointer; color: var(--muted); font-size: 13px; }
.plan-paper.archived { box-shadow: none; }
.archived header { background: transparent; padding-bottom: 0; }
@container pet-chat (max-width: 360px) {
  .plan-paper { margin-left: 0; padding-inline: 10px; }
  .plan-paper header { margin-inline: -10px; }
  .plan-paper li { padding-block: 7px; }
  .plan-paper .slots { column-gap: 6px; font-size: 12px; }
  .plan-paper ul { margin-block: 8px 10px; }
}
</style>
