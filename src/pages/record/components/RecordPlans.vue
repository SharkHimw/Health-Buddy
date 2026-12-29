<script setup>
import { computed } from 'vue'
import coinIcon from '../../../assets/coin.svg'
import foodIcon from '../../../assets/food.svg'
import sportIcon from '../../../assets/sport.svg'
import recordIcon from '../../../assets/record.svg'
import { formatNumber, planTarget, useHealthLog } from '../../../data/healthLog.js'

const log = useHealthLog()
const plans = log.todayPlans
const icons = { meal: foodIcon, general: recordIcon }
const additionalMealPlans = computed(() => log.currentPlans.value.filter(plan =>
  plan.period !== 'day' && plan.type === 'meal' && plan.mealWindows?.length,
))
</script>

<template>
  <section aria-labelledby="record-plans-title">
    <header class="daily-heading">
      <h2 id="record-plans-title">我的计划</h2>
      <p v-if="plans.length" class="plan-reward">
        <img :src="coinIcon" alt="" />
        <span>全部完成可获 <strong>{{ plans.length }} 枚健康币</strong></span>
      </p>
    </header>

    <div class="daily-card">
      <ul v-if="plans.length" class="task-list" aria-label="今日任务">
        <li v-for="(plan, index) in plans" :key="plan.id" class="task-row" :class="{ 'meal-row': plan.type === 'meal' }">
          <span class="task-icon"><img :src="icons[plan.type] ?? sportIcon" alt="" /></span>
          <div class="task-name">
            <small>任务 {{ index + 1 }}</small>
            <strong>{{ plan.title }}</strong>
          </div>
          <div class="task-details">
            <span class="task-goal">{{ formatNumber(plan.total) }} {{ planTarget(plan.type, plan.metric).unit }}</span>
            <ul v-if="plan.type === 'meal' && plan.mealWindows?.length" class="meal-times" aria-label="用餐时段">
              <li v-for="window in plan.mealWindows" :key="window.start">
                <time :datetime="window.start">{{ window.start }}</time>–<time :datetime="window.end">{{ window.end }}</time>
              </li>
            </ul>
          </div>
          <span class="task-state" :class="{ done: plan.done }" role="img" :aria-label="plan.done ? '已完成' : '未完成'">
            <span v-if="plan.done" aria-hidden="true">✓</span>
          </span>
        </li>
      </ul>
      <p v-else-if="!log.loadError.value" class="task-note" role="status">
        {{ log.loading.value ? '正在读取今日任务…' : '今天还没有任务' }}
      </p>
      <ul v-if="additionalMealPlans.length" class="task-list additional-meals" aria-label="其他用餐时段">
        <li v-for="plan in additionalMealPlans" :key="plan.id" class="task-row meal-row">
          <span class="task-icon"><img :src="foodIcon" alt="" /></span>
          <div class="task-name"><strong>{{ plan.title }}</strong></div>
          <div class="task-details">
            <ul class="meal-times" aria-label="用餐时段">
              <li v-for="window in plan.mealWindows" :key="window.start">
                <time :datetime="window.start">{{ window.start }}</time>–<time :datetime="window.end">{{ window.end }}</time>
              </li>
            </ul>
          </div>
        </li>
      </ul>
      <p v-if="log.loadError.value" class="task-note" role="alert">
        {{ log.loadError.value }} <button type="button" class="retry-plan" @click="log.refresh()">重试</button>
      </p>
    </div>
  </section>
</template>

<style scoped>
.daily-heading {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 8px;
  margin: 0 3px 8px;
}

.daily-heading h2 {
  margin: 0;
  color: var(--ink);
  font: inherit;
  font-size: clamp(17px, 5cqi, 21px);
  font-weight: 850;
  line-height: 1.25;
}

.daily-card {
  container: daily-plans / inline-size;
  border: 1px solid var(--record-border);
  border-radius: 16px;
  background: var(--record-card);
}

.task-list { margin: 0; padding: 0 12px; list-style: none; }
.task-row {
  display: grid;
  grid-template-areas: 'icon name details state';
  grid-template-columns: 32px minmax(0, 4fr) minmax(0, 5fr) 16px;
  align-items: center;
  gap: 9px;
  padding: 9px 0;
}
.task-row + .task-row, .additional-meals { border-top: 1px solid var(--record-border); }
.task-icon {
  grid-area: icon;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--theme-wash, #e8f0e3);
}
.task-icon img { display: block; width: 18px; height: 18px; opacity: .82; }
.meal-row .task-icon { background: #f2ebdb; }
.task-name { grid-area: name; display: flex; flex-wrap: wrap; align-items: baseline; gap: 1px 7px; }
.task-name small { color: var(--muted); font-size: 10px; white-space: nowrap; }
.task-name strong {
  min-width: 0;
  color: var(--ink);
  font-size: 14px;
  font-weight: 750;
  line-height: 1.4;
  overflow-wrap: anywhere;
  text-wrap: balance;
}
.task-details { grid-area: details; display: flex; flex-wrap: wrap; align-items: center; gap: 4px 8px; min-width: 0; }
.task-goal { color: var(--record-green); font-size: 12px; font-weight: 750; font-variant-numeric: tabular-nums; white-space: nowrap; }
.meal-row .task-goal { color: #69542e; }
.task-state { grid-area: state; display: grid; place-items: center; width: 15px; height: 15px; border: 1.5px solid var(--theme-muted, #86957f); border-radius: 50%; }
.task-state.done { border-color: var(--record-green); background: var(--record-green); color: white; font-size: 11px; font-weight: 900; line-height: 1; }

.meal-times {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

@container daily-plans (max-width: 300px) {
  .task-row {
    grid-template-areas: 'icon name state' 'icon details state';
    grid-template-columns: 32px minmax(0, 1fr) 16px;
    row-gap: 3px;
  }
}
.meal-times li {
  padding: 2px 6px;
  border-radius: 5px;
  background: #f2ebdb;
  color: #69542e;
  font-size: 11px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.plan-reward {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin: 0;
  color: var(--muted);
  font-size: 11px;
}
.plan-reward img { flex: none; width: 14px; height: 14px; }
.plan-reward strong { color: var(--record-green); white-space: nowrap; }
.task-note { margin: 0; padding: 12px; color: var(--muted); font-size: 12px; }
.retry-plan { min-height: 32px; margin-inline-start: 4px; color: var(--record-green); }
.retry-plan:focus-visible { outline: 2px solid var(--record-green); outline-offset: 2px; }
</style>
