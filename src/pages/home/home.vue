<script setup>
import { ref } from 'vue'
import PetPanel from './components/PetPanel.vue'
import PlanPanel from './components/PlanPanel.vue'
import QuickActions from './components/QuickActions.vue'
import WorkoutSession from './components/WorkoutSession.vue'

defineProps({
  pet: { type: Object, required: true },
  userName: { type: String, required: true },
  avatarUrl: { type: String, default: null },
  coins: { type: Number, required: true },
  petAnimationState: { type: String, default: 'idle' },
  scheduledExercise: { type: Object, default: null },
  workouts: { type: Object, required: true },
  nextMealWindow: Object,
  showWorkout: Boolean,
})

const emit = defineEmits(['action', 'edit', 'interact', 'workout-state-change', 'workout-finished'])
const plans = ref(null)
const workout = ref(null)

function forwardAction(action, label, payload) {
  emit('action', action, label, payload)
}

defineExpose({
  backFromWorkout: () => workout.value.goBack(),
  openWorkout: type => workout.value.open(type),
  selectPlan: id => plans.value.selectPlan(id),
})
</script>

<template>
  <div class="home-page">
    <PetPanel
      v-if="!showWorkout"
      :pet="pet"
      :user-name="userName"
      :avatar-url="avatarUrl"
      :coins="coins"
      :pet-animation-state="petAnimationState"
      :scheduled-exercise="scheduledExercise"
      @edit="emit('edit')"
      @growth="emit('action', 'growth', '成长进度')"
      @care="action => emit('action', action)"
      @survey="anchor => emit('action', 'plan-survey', '计划问卷', anchor)"
      @account="emit('action', 'account', '账号与安全')"
      @privacy="emit('action', 'privacy', '计步与轮播', 'settings')"
      @outfit="emit('action', 'outfit', '装扮')"
      @chat="emit('action', 'pet-chat', '聊天')"
      @exercise="type => emit('action', 'exercise', '运动', type)"
    >
      <template v-if="$slots.pet" #pet="slotProps">
        <slot name="pet" v-bind="slotProps" />
      </template>
    </PetPanel>

    <div v-show="!showWorkout" class="home-default">
      <PlanPanel ref="plans" :workouts="workouts" :next-meal-window="nextMealWindow" @interact="emit('interact')" @action="forwardAction" />

      <div class="home-actions">
        <QuickActions :pet-name="pet.name" @action="forwardAction" />
      </div>
    </div>

    <WorkoutSession
      ref="workout"
      @state-change="emit('workout-state-change', $event)"
      @finish="emit('workout-finished', $event)"
    />
  </div>
</template>

<style scoped>
.home-page,
.home-default {
  display: flex;
  flex: 1;
  flex-direction: column;
}

.home-actions {
  --button-clearance: 24px;
  margin-top: auto;
  padding: clamp(14px, calc(12dvh - 84px), 26px) var(--page-inset) var(--button-clearance);
}
</style>
