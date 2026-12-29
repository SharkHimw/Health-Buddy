<script setup>
import PetImage from '../../../components/shared/PetImage.vue'
import timer10 from '../../../assets/plan-survey/timer-10.svg'
import timer20 from '../../../assets/plan-survey/timer-20.svg'
import timer30 from '../../../assets/plan-survey/timer-30.svg'
import calendar2 from '../../../assets/plan-survey/calendar-2.svg'
import calendar3 from '../../../assets/plan-survey/calendar-3.svg'
import calendar4 from '../../../assets/plan-survey/calendar-4.svg'
import spread from '../../../assets/plan-survey/days-spread.svg'
import weekdays from '../../../assets/plan-survey/days-weekdays.svg'
import weekend from '../../../assets/plan-survey/days-weekend.svg'
import breakfast from '../../../assets/plan-survey/breakfast.svg'
import lunch from '../../../assets/plan-survey/lunch.svg'
import dinner from '../../../assets/plan-survey/dinner.svg'

defineProps({ question: String, value: [String, Number] })
const poses = { walk: 'walking', run: 'running', mix: 'playing' }
const icons = {
  minutes: { 10: timer10, 20: timer20, 30: timer30 },
  count: { 2: calendar2, 3: calendar3, 4: calendar4 },
  preference: { spread, weekdays, weekend },
  meals: { 早餐: breakfast, 午餐: lunch, 晚餐: dinner },
}
</script>

<template>
  <PetImage v-if="question === 'activity'" class="choice-pet" :pose="poses[value]" alt="" />
  <img v-else :src="icons[question][value]" alt="" />
</template>
