<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import PetImage from '../../../components/shared/PetImage.vue'
import GuideProgress from './GuideProgress.vue'
import { petChoices } from '../../../data/pets.js'

defineProps({ busy: Boolean, error: { type: String, default: '' } })
const emit = defineEmits(['adopt'])
const opened = ref(false)
const selected = ref('GOOSE')
const name = ref('团团')
const choice = computed(() => petChoices.find(item => item.code === selected.value))
const title = ref(null)
onMounted(() => nextTick(() => title.value?.focus({ preventScroll: true })))
watch(choice, (next, previous) => {
  if (!name.value || name.value === previous.name) name.value = next.name
})
function adopt() {
  if (!opened.value || !name.value.trim()) return
  emit('adopt', { species: selected.value, name: name.value.trim() })
}
</script>

<template>
  <section class="adoption-page">
    <div class="guide-copy adoption-copy"><h1 ref="title" tabindex="-1">{{ opened ? '就是它了，' : '有人在等你，' }}<br />{{ opened ? '你的新伙伴。' : '打开看看？' }}</h1><p>{{ opened ? '选一位伙伴，给它取个名字吧。' : '一份小小的陪伴，正在纸箱里等你。' }}</p></div>
    <button type="button" class="parcel" :class="{ opened }" :disabled="opened || busy" :aria-expanded="opened" aria-controls="pet-selection" :aria-label="opened ? '纸箱已打开' : '点击打开纸箱，选择你的宠物'" @click="opened = true">
      <span class="parcel-scene">
      <span class="parcel-ground"></span>
      <span class="parcel-spark spark-one" aria-hidden="true">✳</span><span class="parcel-spark spark-two" aria-hidden="true">✧</span>
      <span class="box-back"></span>
      <PetImage class="parcel-pet" pose="awake" :species="selected" :color="choice.color" alt="" />
      <span class="box-left-flap"></span><span class="box-right-flap"></span>
      <span class="box-front"><span class="box-tape"></span><span class="box-stamp" aria-hidden="true">给未来的<br />好朋友</span><svg viewBox="0 0 55 22" aria-hidden="true"><path d="M8 9v-7m0 0L4 6m4-4 4 4m10 3v-7m0 0-4 4m4-4 4 4M3 15h25m13-9v10m-4-8 4-3 4 3" /></svg></span>
      <span v-if="!opened" class="tap-label">轻轻点开 <span aria-hidden="true">↗</span></span>
      </span>
    </button>
    <form id="adopt-companion" @submit.prevent="adopt">
      <div id="pet-selection" class="pet-selection" :class="{ revealed: opened }" :inert="!opened">
        <fieldset class="pet-options" :disabled="busy"><legend class="sr-only">选择宠物</legend>
          <label v-for="pet in petChoices" :key="pet.code" :class="{ selected: selected === pet.code }">
            <input v-model="selected" type="radio" name="pet-species" :value="pet.code" />
            <PetImage pose="awake" :species="pet.code" :color="pet.color" alt="" /><span>{{ pet.label }}</span><span class="choice-tick" aria-hidden="true">✓</span>
          </label>
        </fieldset>
        <p class="pet-description">{{ choice.description }}</p>
        <label class="pet-name-field" for="companion-name"><span>它的名字</span><input id="companion-name" v-model.trim="name" :disabled="busy" placeholder="给伙伴取个名字" maxlength="20" required autocomplete="off" /></label>
      </div>
    </form>
    <p v-if="error" class="guide-error" role="alert">{{ error }}</p>
    <footer class="adoption-footer"><GuideProgress :step="3" /><button form="adopt-companion" type="submit" class="guide-primary" :disabled="!opened || !name.trim() || busy">{{ busy ? '正在准备它的新家…' : '带它回家' }}</button><p class="quiet-caption">以后的每一天，都有它陪着你。</p></footer>
  </section>
</template>

<style scoped>
.adoption-page { display: flex; flex: 1; flex-direction: column; }
.adoption-copy { padding-top: 22px; }
.parcel { position: relative; display: block; flex: none; align-self: center; width: min(100%,320px); height: 275px; margin: 14px 0 0; border: 0; background: transparent; perspective: 900px; transition: height .55s ease; }
.parcel.opened { height: 210px; }
.parcel-scene { position: absolute; top: 0; left: 50%; width: 320px; height: 275px; transform: translateX(-50%); transform-origin: center top; transition: transform .55s ease; }
.opened .parcel-scene { transform: translateX(-50%) scale(.78); }
.adoption-copy h1:focus { outline: none; }
.parcel:disabled { opacity: 1; cursor: default; }
.parcel-ground { position: absolute; left: 32px; right: 32px; bottom: 20px; height: 22px; border-radius: 50%; background: #b5c4a230; }
.box-back { position: absolute; z-index: 0; left: 58px; right: 58px; top: 116px; height: 107px; border-radius: 3px; background: #a67f50; }
.box-front { position: absolute; z-index: 3; left: 54px; right: 54px; top: 154px; height: 97px; border: 1.5px solid #a88252; border-radius: 2px 2px 8px 8px; background: #c9a272; transform: perspective(500px) rotateX(-4deg); box-shadow: 0 8px 14px #7e68441a; }
.box-front::after { position: absolute; inset: 0 0 auto; height: 4px; background: #a27b48; opacity: .55; content: ''; }
.box-tape { position: absolute; inset: 0 auto 0 46%; width: 27px; background: #ddc39a; opacity: .85; border-inline: 1px solid #ba945c38; }
.box-stamp { position: absolute; left: 17px; top: 29px; padding: 5px 8px; background: #eee5d0; color: #80694d; font-size: 11px; line-height: 1.4; text-align: left; transform: rotate(-9deg); }
.box-front svg { position: absolute; right: 9px; bottom: 10px; width: 46px; fill: none; stroke: #8e7049; stroke-width: 1.5; stroke-linecap: round; stroke-linejoin: round; }
.box-left-flap, .box-right-flap { position: absolute; z-index: 4; top: 119px; width: 106px; height: 39px; background: #d9b887; border: 1.5px solid #af8b59; transform-origin: center bottom; transition: transform .6s cubic-bezier(.2,.7,.2,1); }
.box-left-flap { left: 53px; transform: rotateY(8deg) rotateX(14deg) skewY(-5deg); }
.box-right-flap { right: 53px; background: #d0ad7b; transform: rotateY(-8deg) rotateX(14deg) skewY(5deg); }
.opened .box-left-flap { transform: translate(-51px,-9px) rotate(-43deg) rotateX(135deg); }
.opened .box-right-flap { transform: translate(51px,-9px) rotate(43deg) rotateX(135deg); }
.parcel-pet { position: absolute; z-index: 2; left: 67px; top: 86px; width: 186px; height: 160px; object-fit: contain; opacity: 0; transform: translateY(33px) scale(.68); transition: opacity .2s .12s, transform .7s cubic-bezier(.22,1.2,.4,1); }
.opened .parcel-pet { opacity: 1; transform: translateY(-63px) scale(1); transition-delay: .15s; }
.parcel-spark { position: absolute; color: #91a573; font-size: 24px; opacity: 0; transform: scale(.2); transition: opacity .3s .35s, transform .5s .25s; }
.spark-one { left: 48px; top: 63px; }.spark-two { right: 45px; top: 40px; font-size: 32px; }
.opened .parcel-spark { opacity: 1; transform: scale(1); }
.tap-label { position: absolute; right: 5px; top: 76px; padding: 7px 11px; border: 1px solid #ccd6c2; border-radius: 20px 20px 20px 3px; background: #edf2e6; color: #667b54; font-size: 12px; transform: rotate(8deg); }.tap-label span { margin-left: 4px; }
.pet-selection { max-height: 0; opacity: 0; overflow: hidden; visibility: hidden; transition: max-height .55s ease, opacity .4s .2s; }
.pet-selection.revealed { max-height: 260px; opacity: 1; overflow: visible; visibility: visible; }
.pet-options { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 9px; padding: 0; margin: 0; border: 0; }
.pet-options label { position: relative; display: grid; justify-items: center; padding: 5px 4px 10px; border: 1.5px solid #dee5d8; border-radius: 16px; background: #f9faf6; cursor: pointer; font-size: 12px; }
.pet-options input { position: absolute; width: 1px; height: 1px; opacity: 0; }
.pet-options label:has(input:focus-visible) { outline: 2px solid #4d7436; outline-offset: 3px; }
.pet-options label.selected { background: #e8efdf; border-color: #829f69; }
.pet-options img { display: block; width: 100%; height: 70px; object-fit: contain; }
.choice-tick { position: absolute; right: 6px; top: 5px; color: #4d7436; font-size: 11px; opacity: 0; }.selected .choice-tick { opacity: 1; }
.pet-description { margin: 11px 0 18px; text-align: center; color: #7b876f; font-size: 11px; }
.pet-name-field { display: flex; align-items: center; gap: 18px; padding: 7px 0; border-bottom: 1px solid #cdd8c4; font-size: 13px; }
.pet-name-field > span { flex: none; color: #718066; }
.pet-name-field input { width: 100%; min-width: 0; padding: 7px 0; border: 0; color: #36432f; background: transparent; font-size: 16px; font-weight: 600; }
.adoption-footer { margin-top: auto; padding-top: 28px; }
.sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
@media (max-height: 740px) { .parcel { height: 245px; margin-top: 0; } .parcel-scene { transform: translateX(-50%) scale(.9); } .parcel.opened { height: 195px; } .opened .parcel-scene { transform: translateX(-50%) scale(.72); } .adoption-footer { padding-top: 20px; } .adoption-copy { padding-top: 12px; } }
@media (prefers-reduced-motion: reduce) { .parcel, .parcel-scene, .box-left-flap, .box-right-flap, .parcel-pet, .parcel-spark, .pet-selection { transition: none; } }
</style>
