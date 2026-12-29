<script setup>
import calendarIcon from '../../assets/calendar.svg'
import foodIcon from '../../assets/food.svg'
import sportIcon from '../../assets/sport.svg'
import AnchorMenu from '../../components/shared/AnchorMenu.vue'
import RecordStats from './components/RecordStats.vue'
import RecordPlans from './components/RecordPlans.vue'
import RecordActions from './components/RecordActions.vue'

defineProps({
  autoplay: Boolean,
  diary: Object,
  growthError: Boolean,
  petName: { type: String, required: true },
})
const emit = defineEmits(['action', 'retry-growth'])

const historyOptions = [
  { value: 'all', label: '全部记录', icon: calendarIcon },
  { value: 'workout', label: '运动记录', icon: sportIcon },
  { value: 'meal', label: '饮食记录', icon: foodIcon },
]
</script>

<template>
  <div class="record-page">
    <header class="record-header page-title-bar plain-title">
      <h1>记录</h1>
      <AnchorMenu label="历史记录" :icon="calendarIcon" :items="historyOptions" @select="filter => emit('action', 'history', '历史记录', filter)" />
    </header>

    <div class="stats-paper">
      <RecordStats
        :autoplay="autoplay"
        :diary="diary"
        :growth-error="growthError"
        @retry-growth="emit('retry-growth')"
        @campus="emit('action', 'campus-circle', '伙伴圈')"
        @steps="emit('action', 'step-history', '步数记录')"
        @meals="emit('action', 'history', '饮食记录', 'meal')"
        @growth="emit('action', 'growth', '成长进度')"
      />
    </div>
    <RecordPlans />
    <RecordActions :pet-name="petName" @action="(action, label) => emit('action', action, label)">
      <template v-if="$slots['pet-avatar']" #pet-avatar>
        <slot name="pet-avatar" />
      </template>
    </RecordActions>
  </div>
</template>

<style scoped>
.record-page {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: space-between;
  gap: 21px;
  padding: 0 var(--page-inset) 4px;
}

.stats-paper {
  /* 同一组撕边折点沿上下边缘镜像排列。 */
  --paper-outline: polygon(
    0 0, 8% 2px, 14% 2px, 19% 4px, 24% 4px, 29% 7px,
    34% 7px, 44% 10px, 49% 10px, 58% 13px, 63% 13px,
    73% 16px, 78% 16px, 88% 20px, 92% 20px, 100% 24px,
    100% calc(100% - 24px), 92% calc(100% - 20px), 88% calc(100% - 20px),
    78% calc(100% - 16px), 73% calc(100% - 16px), 63% calc(100% - 13px),
    58% calc(100% - 13px), 49% calc(100% - 10px), 44% calc(100% - 10px),
    34% calc(100% - 7px), 29% calc(100% - 7px), 24% calc(100% - 4px),
    19% calc(100% - 4px), 14% calc(100% - 2px), 8% calc(100% - 2px), 0 100%
  );
  position: relative;
  isolation: isolate;
  margin: -10px calc(0px - var(--page-inset));
  padding: 34px var(--page-inset);
}

.stats-paper::before,
.stats-paper::after {
  position: absolute;
  z-index: -1;
  inset: 0;
  clip-path: var(--paper-outline);
  content: '';
}

.stats-paper::before { background: white; }
.stats-paper::after {
  inset-block: 3px;
  background: radial-gradient(ellipse at 26% 50%, var(--theme-wash, #f1f4ed), var(--sage) 76%);
}

.record-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin: 0 calc(-1 * var(--page-inset)) -5px;
}

.record-header h1 {
  margin: 0;
  color: var(--ink);
  font: 900 clamp(29px, 8cqi, 37px)/1.2 'PingFang SC', 'Microsoft YaHei', sans-serif;
}

</style>
