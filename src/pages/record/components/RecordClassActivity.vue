<script setup>
import partyIcon from '../../../assets/party.svg'
import { campusCircle } from '../../../data/campusCircle.js'

const emit = defineEmits(['enter'])
const { name: className, weeklyActivities, weeklyTarget, myActivities } = campusCircle
</script>

<template>
  <section class="class-activity" aria-labelledby="class-activity-title">
    <header class="class-header">
      <span class="class-avatar">
        <img :src="partyIcon" alt="" />
      </span>
      <div class="class-identity">
        <h3 id="class-activity-title">班级运动</h3>
        <p>{{ className }}</p>
      </div>
      <button type="button" class="campus-link" @click="emit('enter')">
        进入校园圈
        <span aria-hidden="true"></span>
      </button>
    </header>

    <div class="class-progress-label">
      <span id="class-goal-label">本周有效运动</span>
      <span><strong>{{ weeklyActivities }}</strong> / {{ weeklyTarget }} 人次</span>
    </div>
    <progress :value="weeklyActivities" :max="weeklyTarget" aria-labelledby="class-goal-label" />
    <p class="class-contribution">我已贡献 <strong>{{ myActivities }}</strong> 次</p>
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
  background: #dbe7d3;
}

.class-avatar img { width: 61%; height: auto; }
.class-identity { min-width: 0; }
.class-identity h3 { margin: 0; color: var(--ink); font-size: 17px; font-weight: 850; line-height: 1.25; }
.class-identity p { margin-top: 2px; color: var(--muted); font-size: 13px; }

.campus-link {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 6px;
  min-height: 36px;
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
  background: #d5ded0;
}

progress::-webkit-progress-bar { background: #d5ded0; }
progress::-webkit-progress-value { border-radius: 99px; background: var(--record-green); }
progress::-moz-progress-bar { border-radius: 99px; background: var(--record-green); }

.class-contribution { margin-top: 5px; color: var(--record-green); font-size: 12px; }
</style>
