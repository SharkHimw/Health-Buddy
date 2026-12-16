<script setup>
import { formatDuration, formatNumber, planTypes } from '../../../data/healthLog.js'

defineProps({
  result: { type: Object, required: true },
  busy: Boolean,
})
const emit = defineEmits(['review'])
const weekdayNames = ['一', '二', '三', '四', '五', '六', '日']
</script>

<template>
  <article class="chat-result">
    <template v-if="result.summary">
      <h3>最近 {{ result.summary.days }} 天运动</h3>
      <dl class="workout-summary">
        <div><dt>次数</dt><dd>{{ result.summary.sessions }} 次</dd></div>
        <div><dt>总时长</dt><dd>{{ formatDuration(result.summary.elapsedSeconds) }}</dd></div>
        <div>
          <dt>已记录里程</dt>
          <dd>{{ result.summary.distanceKm == null ? '未记录' : formatNumber(result.summary.distanceKm) + ' 公里' }}</dd>
        </div>
      </dl>
      <p v-if="result.summary.distanceSessions && result.summary.distanceSessions < result.summary.sessions" class="result-note">
        里程来自 {{ result.summary.distanceSessions }} 条有距离的记录。
      </p>
    </template>
    <template v-else>
      <p class="result-period">
        {{ result.draft.period === 'week' ? (result.draft.weekOffset === 0 ? '本周计划' : '下周计划') : '阶段目标' }}
      </p>
      <h3>{{ result.draft.title }}</h3>
      <ul v-if="result.draft.period === 'week'" class="draft-tasks">
        <li v-for="(task, index) in result.draft.tasks" :key="index">
          <strong>{{ task.title }} · {{ task.total }} 分钟</strong>
          <span>{{ task.weekdays.map(day => '周' + weekdayNames[day - 1]).join('、') }} · {{ planTypes[task.type].label }}</span>
        </li>
      </ul>
      <div v-else class="stage-preview">
        <p>{{ result.draft.startDate }} 至 {{ result.draft.endDate }}</p>
        <strong>{{ planTypes[result.draft.type].label }}累计 {{ result.draft.total }} 分钟</strong>
      </div>
    </template>

    <p class="result-reply">{{ result.reply }}</p>
    <button v-if="result.draft" type="button" class="sheet-button primary review-draft" :disabled="busy" @click="emit('review', result.draft)">
      到大计划里编辑
    </button>
  </article>
</template>

<style scoped>
.chat-result {
  padding: 12px;
  border: 1px solid #d2e1ca;
  border-left: 3px solid #63885a;
  border-radius: 5px 16px 16px 5px;
  background: #f3f7ed;
  color: #28372c;
}
.chat-result h3 { margin: 0; color: #315139; font-size: 16px; font-weight: 850; overflow-wrap: anywhere; }
.workout-summary {
  display: grid;
  grid-template-columns: .65fr 1.15fr 1fr;
  gap: 5px;
  margin: 8px 0;
  padding-block: 6px;
  border-block: 1px solid #d2e1ca;
}
.workout-summary dt, .result-note, .result-period { color: #526353; font-size: 12px; }
.workout-summary dd { margin: 2px 0 0; font-size: 13px; font-weight: 800; overflow-wrap: anywhere; }
.result-period { margin: 0 0 2px; font-weight: 750; }
.draft-tasks { margin: 8px 0; padding: 0; list-style: none; }
.draft-tasks li { display: grid; gap: 2px; padding: 5px 0; border-top: 1px solid #d2e1ca; }
.draft-tasks span, .stage-preview { color: #526353; font-size: 12px; }
.draft-tasks strong, .stage-preview strong { color: #315139; font-size: 13px; overflow-wrap: anywhere; }
.stage-preview { margin-block: 6px; }
.result-reply { margin-top: 6px; font-size: 13px; line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere; }
.chat-result .review-draft { min-height: 38px; margin-top: 9px; padding-inline: 11px; }
</style>
