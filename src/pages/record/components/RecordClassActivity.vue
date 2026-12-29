<script setup>
import partyIcon from '../../../assets/party.svg'
import { useCircles } from '../../../data/campusCircle.js'

const emit = defineEmits(['enter'])
const { current, goal, unread, error, state } = useCircles()
</script>

<template>
  <section class="class-activity" aria-labelledby="class-activity-title">
    <header class="class-header">
      <span class="class-avatar">
        <img :src="partyIcon" alt="" />
      </span>
      <div class="class-identity">
        <h3 id="class-activity-title">伙伴运动</h3>
        <p>{{ current?.settings.name || (error ? '点此重新连接' : state ? '还没有加入圈子' : '正在同步…') }}</p>
      </div>
      <button type="button" class="campus-link" @click="emit('enter')">
        {{ unread ? '圈内有新消息' : '进入伙伴圈' }}
        <span aria-hidden="true"></span>
      </button>
    </header>

    <template v-if="goal">
      <div class="class-progress-label">
        <span id="class-goal-label">本周运动接力</span>
        <span><strong>{{ goal.value }}</strong> / {{ goal.goal }} {{ goal.unit }}</span>
      </div>
      <progress :value="Math.min(goal.value, goal.goal)" :max="goal.goal" aria-labelledby="class-goal-label" />
      <p class="class-contribution">我已贡献 {{ goal.mine }} {{ goal.unit === '人次' ? '次' : '公里' }} · {{ current.today ? '今天已打卡' : '每天满 5 分钟记 1 次' }}</p>
    </template>
    <p v-else-if="state && !error" class="class-contribution">和家人、同学或好友一起完成每周挑战</p>
  </section>
</template>

<style scoped>
.class-header {
  display: flex;
  align-items: center;
  gap: clamp(7px, 3cqi, 13px);
  margin-bottom: 9px;
}

.class-avatar {
  display: grid;
  flex: none;
  width: clamp(34px, 10.5cqi, 46px);
  aspect-ratio: 1;
  place-items: center;
  border-radius: 50%;
  background: var(--theme-soft, #dbe7d3);
}

.class-avatar img { width: 61%; height: auto; }
.class-identity { min-width: 0; }
.class-identity h3 { margin: 0; color: var(--ink); font-size: 17px; font-weight: 850; line-height: 1.25; }
.class-identity p { overflow:hidden; text-overflow:ellipsis; white-space:nowrap; margin-top: 2px; color: var(--muted); font-size: 13px; }

.campus-link {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 6px;
  min-height: 48px;
  margin-inline-start: auto;
  padding: 4px 3px;
  border-radius: 5px;
  background: transparent;
  color: var(--record-green);
  font-size: 13px;
  font-weight: 750;
  white-space: nowrap;
}

.campus-link span {
  width: 6px;
  height: 6px;
  border-block-start: 1.5px solid currentColor;
  border-inline-end: 1.5px solid currentColor;
  transform: rotate(45deg);
}

.class-progress-label {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 2px 8px;
  margin-bottom: 5px;
  color: var(--ink);
  font-size: 13px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.class-progress-label > :last-child { color: var(--muted); font-weight: 500; }
.class-progress-label strong { color: var(--ink); font-size: 16px; font-weight: 800; }

progress {
  display: block;
  width: 100%;
  height: 9px;
  appearance: none;
  overflow: hidden;
  border: 0;
  border-radius: 99px;
  background: var(--theme-track, #d5ded0);
}

progress::-webkit-progress-bar { background: var(--theme-track, #d5ded0); }
progress::-webkit-progress-value { border-radius: 99px; background: var(--record-green); }
progress::-moz-progress-bar { border-radius: 99px; background: var(--record-green); }

.class-contribution { margin-top: 5px; color: var(--record-green); font-size: 12px; }
</style>
