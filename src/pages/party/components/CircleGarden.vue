<script setup>
import { computed } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import cottage from '../../../assets/images/dogandhouse.png'

const props = defineProps({ circle: { type: Object, required: true } })
const guests = computed(() => props.circle.members.filter(m => m.pet).slice(0, 3))
</script>

<template>
  <div class="pc-garden" aria-hidden="true">
    <svg viewBox="0 0 320 138" fill="none">
      <circle cx="262" cy="34" r="20" fill="#ffe9a5"/>
      <path d="M-8 83Q70 44 186 76T340 54V150H-8" fill="#cddfb4"/>
      <path d="M-8 105Q65 67 152 97Q224 65 332 89V144H-8" fill="#b9d59e"/>
      <path v-if="circle.total>=100" d="M99 145C257 132 358 114 257 97S87 123 -7 116" stroke="#fff5cf" stroke-width="15"/>
      <g stroke="#617644" stroke-linecap="round" stroke-width="3">
        <path d="m23 94-3-5m4 4 3-7M271 120l-2-5m2 5 5-7M100 121l-3-5m3 5 3-8" />
        <g v-if="circle.total>=20">
          <g v-for="(x,i) in [13,32,52,74,143,260,289,306]" :key="x" :transform="'translate('+x+' '+(118 + i%3*5)+')'">
            <path d="M0 1V-13M0-4l-5-4"/>
            <path d="M-5-12a4 4 0 1 1 1-7 4 4 0 1 1 8 0 4 4 0 1 1 0 7 4 4 0 1 1-8 0Z" :fill="i%2?'#fff8e6':'#ffbea1'" stroke="none"/>
            <circle cy="-15" r="2.6" fill="#e6a243" stroke="none"/>
          </g>
        </g>
      </g>
      <g v-if="circle.total>=50" stroke="#765537" stroke-width="4" stroke-linecap="round" stroke-linejoin="round">
        <path d="m217 90 12-57h57l14 58m-14-58-9 55M221 33h75"/>
        <path d="M246 34v39m24-39v39" stroke-width="2"/>
        <path d="M239 72h36v5h-36Z" fill="#f4b04c"/>
      </g>
    </svg>
    <img v-if="circle.total>=5" class="pc-dog" :src="cottage" alt="" />
    <PetImage v-for="(m,i) in guests" :key="m.id" class="pc-guest"
      :style="{ left: (35 + 15*i) + '%', bottom: (i%2 ? 4 : 10) + '%' }"
      :species="m.species" pose="awake" :outfit="m.outfit" color="#fffdf9"
      :stage="m.level >= 13 ? 'adult' : m.level >= 4 ? 'youth' : 'baby'" alt="" />
  </div>
</template>

<style scoped>
.pc-garden { position:relative; margin-bottom:12px; border-radius:20px; overflow:hidden; background:linear-gradient(#ddebeb,#f8faed) }
.pc-garden svg { display:block; width:100% }
.pc-garden img { position:absolute; object-fit:contain }
.pc-dog { left:2%; bottom:11%; width:39%; height:82% }
.pc-guest { width:19%; height:53%; object-position:bottom }
</style>
