<script setup>
import { ref, useId } from 'vue'
import calendarIcon from '../../../assets/calendar.svg'
import foodIcon from '../../../assets/food.svg'
import sportIcon from '../../../assets/sport.svg'
import startIcon from '../../../assets/start.svg'

defineProps({
  petName: { type: String, required: true },
})
const emit = defineEmits(['action'])
const workoutType = ref('walk')
const workoutGroup = useId()
</script>

<template>
  <section class="shortcuts" aria-label="快捷入口">
    <div class="exercise-entry">
      <div class="exercise-modes" :class="{ 'is-running': workoutType === 'run' }" role="radiogroup" aria-label="运动类型">
        <label>
          <input v-model="workoutType" type="radio" :name="workoutGroup" value="walk" />
          <span>步行</span>
        </label>
        <label>
          <input v-model="workoutType" type="radio" :name="workoutGroup" value="run" />
          <span>跑步</span>
        </label>
      </div>
      <button type="button" class="exercise" @click="emit('action', 'exercise', '运动', workoutType)">
        <img class="run-icon" :src="sportIcon" alt="" />
        <strong>去运动</strong>
        <span>和{{ petName }}{{ workoutType === 'run' ? '跑一跑' : '走一走' }}</span>
        <img class="play" :src="startIcon" alt="" />
      </button>
    </div>
    <button type="button" class="shortcut" @click="emit('action', 'food', '食物')">
      <img :src="foodIcon" alt="" /> 食物
    </button>
    <button type="button" class="shortcut" aria-haspopup="dialog" @click="emit('action', 'schedule', '时间表')">
      <img :src="calendarIcon" alt="" /> 时间表
    </button>
  </section>
</template>

<style scoped>
.shortcuts { display: grid; grid-template-columns: 3fr 2fr; grid-template-rows: repeat(2, minmax(57px, 1fr)); gap: 7px; }
.exercise-entry { display: flex; min-width: 0; flex-direction: column; grid-row: span 2; gap: 5px; }
.exercise-modes {
  --mode-inset: 3px;
  position: relative;
  isolation: isolate;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  padding: var(--mode-inset);
  border: 1px solid var(--theme-track, #d5ddce);
  border-radius: 16px;
  background: var(--sage);
}
.exercise-modes::before {
  position: absolute;
  z-index: -1;
  inset: var(--mode-inset) auto var(--mode-inset) var(--mode-inset);
  width: calc(50% - var(--mode-inset));
  border-radius: 12px;
  background: #fcfcfa;
  box-shadow: 0 1px 3px #344b2726;
  content: '';
  transition: transform 220ms cubic-bezier(.22, .8, .25, 1);
}
.exercise-modes.is-running::before { transform: translateX(100%); }
.exercise-modes label {
  position: relative;
  display: grid;
  min-height: 34px;
  color: var(--muted);
  font-size: 13px;
  font-weight: 700;
}
.exercise-modes input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  opacity: 0;
  cursor: pointer;
}
.exercise-modes label span {
  display: grid;
  place-items: center;
  border-radius: 12px;
  transition: color 180ms ease;
}
.exercise-modes input:checked + span { color: var(--deep-leaf); }
.exercise-modes input:focus-visible + span { outline: 2px solid var(--deep-leaf); outline-offset: -2px; }
.shortcuts button {
  --button-edge: var(--theme-track, #d5ddce);
  --button-shadow: #344b2726;
  box-shadow: inset 0 1px 0 #ffffff50, 0 4px 0 var(--button-edge), 0 6px 10px var(--button-shadow);
  transition: transform 140ms ease-out, box-shadow 140ms ease-out;
}
.shortcuts button:active {
  transform: translateY(2px);
  box-shadow: inset 0 1px 0 #ffffff40, 0 2px 0 var(--button-edge), 0 3px 5px var(--button-shadow);
  transition-duration: 65ms;
}
.shortcuts .exercise {
  --button-edge: var(--theme-edge, #42662d);
  --button-shadow: #344b2738;
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
  flex: 1;
  min-width: 0;
  min-height: 86px;
  padding: 7px 44px 8px 18px;
  border-radius: 21px;
  background: linear-gradient(110deg, var(--theme-start, #6a9747), var(--theme-end, #58843b));
  color: white;
  text-align: left;
}
.run-icon { display: block; width: 26px; height: 26px; margin-bottom: 2px; filter: brightness(0) invert(1); }
.exercise strong { font-size: 22px; line-height: 1.15; }
.exercise > span { margin-top: 1px; font-size: 12px; overflow-wrap: anywhere; }
.play { position: absolute; right: 11px; bottom: 10px; display: block; width: 29px; height: 29px; filter: brightness(0) invert(1); }
.shortcuts .shortcut { display: flex; align-items: center; justify-content: center; gap: 8px; padding: 8px 6px; border: 1px solid #fff; border-radius: 19px; background: #fcfcfa; font-size: 16px; font-weight: 750; }
.shortcut img { display: block; width: 28px; height: 28px; object-fit: contain; }

@container buddy (max-width: 350px) {
  .shortcuts .exercise { padding-left: 12px; }
}

@media (prefers-reduced-motion: reduce) {
  .shortcuts button, .exercise-modes::before, .exercise-modes label span { transition: none; }
  .shortcuts button:active { transform: none; }
}
</style>
