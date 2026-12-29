<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { categories, slots, useInventory } from '../../data/inventory.js'
import PetImage from '../../components/shared/PetImage.vue'
import CampusBack from '../party/components/CampusBack.vue'
import shop from '../../assets/shop.svg'
import room from '../../assets/inventory/room.svg'

const props = defineProps({ initial: String, focusCode: String, pet: Object })
const emit = defineEmits(['back','market'])
const { items, equipped, fullness, state, feedBlock, error, busy, loading, refresh, perform } = useInventory()
const tab = ref(props.initial)
const grid = ref(null)
const title = ref(null)
const selected = ref(props.focusCode || '')
const feedback = ref('')
const dining = ref(false)
let timer, start
const owned = computed(() => items.value.filter(item =>
  (item.quantity || (item.category === 'food' && item.code === selected.value)) && (tab.value === 'all' || item.category === tab.value)))
const choice = computed(() => owned.value.find(item => item.code === selected.value) || owned.value[0])
const food = computed(() => choice.value?.category === 'food')
const depleted = computed(() => food.value && !choice.value.quantity)
const preview = computed(() => {
  const item = choice.value
  if (!item?.slot) return equipped.value
  return { ...equipped.value, [item.slot]:item.code }
})
const pose = computed(() => {
  if (dining.value) return 'dining'
  if (props.pet.species === 'GOOSE' && preview.value.neck === 'scarf' && !preview.value.head && !preview.value.scene
      && (props.pet.stage !== 'adult' || props.pet.featherColor.toLowerCase() === '#fffdf9')) return 'scarf'
  return 'awake'
})
const action = computed(() => {
  if (depleted.value) return '去兑换'
  if (food.value) return '喂一份'
  if (choice.value?.category === 'other') return choice.value.worn ? '取下贴纸' : '贴上贴纸'
  return choice.value?.worn ? '卸下装扮' : '确认穿戴'
})
const detail = computed(() => {
  const item = choice.value
  if (!item) return ''
  if (depleted.value) return '已经吃完啦'
  if (food.value) return '饱食度 +' + item.gain + '% · 剩 ' + item.quantity + ' 份'
  const label = item.worn ? item.category === 'other' ? '使用中' : '已穿戴' : item.category === 'other' ? '预览中' : '试穿中'
  return slots[item.slot] + ' · ' + label
})
function say(text) {
  clearTimeout(timer)
  feedback.value = text
  timer = setTimeout(() => { feedback.value = '' }, 2700)
}
function changeTab(key) {
  if (busy.value || dining.value) return
  tab.value = key
  selected.value = ''
  feedback.value = ''
  grid.value?.scrollTo(0,0)
}
function choose(item) {
  selected.value = item.code
  feedback.value = ''
  if (item.fresh && !busy.value) void perform('seen',item).catch(e => say(e.message))
}
function swipe(e) {
  if (!start) return
  const dx = e.clientX - start.x
  const dy = e.clientY - start.y
  start = null
  if (Math.abs(dx) < 50 || Math.abs(dx) < Math.abs(dy) * 1.5) return
  const keys = Object.keys(categories)
  const next = keys[keys.indexOf(tab.value) + (dx < 0 ? 1 : -1)]
  if (next) changeTab(next)
}
async function apply() {
  const item = choice.value
  if (!item || busy.value || dining.value || loading.value) return
  if (depleted.value) return emit('market')
  selected.value = item.code
  const kind = food.value ? 'feed' : item.worn ? 'remove' : 'wear'
  try {
    await perform(kind, item)
    if (kind === 'feed') {
      dining.value = true
      say(props.pet.name + '吃了一份' + item.name)
      await new Promise(resolve => setTimeout(resolve, 950))
      dining.value = false
    } else {
      say((kind === 'remove' ? '已取下' : item.category === 'other' ? '已贴上' : '已穿戴') + item.name)
    }
  } catch (e) {
    say(e.message)
    void refresh()
  }
}
function escape(e) {
  if (e.key === 'Escape' && !busy.value) emit('back')
}
watch(tab, () => nextTick(() => grid.value?.scrollTo(0,0)))
onMounted(() => {
  if (props.focusCode && choice.value?.code === props.focusCode) {
    choose(choice.value)
    grid.value?.querySelector('[aria-pressed="true"]')?.scrollIntoView({ block:'nearest' })
  }
  title.value.focus({preventScroll:true})
  window.addEventListener('keydown',escape)
})
onUnmounted(() => {
  window.removeEventListener('keydown',escape)
  clearTimeout(timer)
})
</script>

<template>
  <section class="backpack" aria-labelledby="backpack-title">
    <header>
      <CampusBack label="上一页" @back="emit('back')" />
      <h1 id="backpack-title" ref="title" tabindex="-1">我的背包</h1>
      <button class="store" type="button" @click="emit('market')"><img :src="shop" alt="" />去集市</button>
    </header>
    <div class="room" :class="{ dining }">
      <img class="backdrop" :src="room" alt="" />
      <PetImage class="model" :class="[pet.stage, pet.species, { scarf: pose === 'scarf' }]"
        :pose="pose" :outfit="preview" :layer="pose === 'scarf' && pet.stage === 'adult' ? 'full' : 'body'"
        :alt="pet.name + '的装扮预览'" />
      <img v-if="food && !dining && !depleted" class="snack" :src="choice.image" alt="" />
    </div>
    <nav aria-label="物品分类">
      <button v-for="(label, key) in categories" :key="key" :aria-pressed="tab === key"
        type="button" @click="changeTab(key)">{{ label }}
        <i v-if="key !== 'all' && items.some(i => i.category === key && i.fresh)" class="dot" aria-label="有新物品"></i>
      </button>
    </nav>
    <div ref="grid" class="scroll" @pointerdown="start = {x:$event.clientX, y:$event.clientY}"
      @pointerup="swipe" @pointercancel="start = null">
      <p v-if="error" class="empty" role="alert">{{ error }} <button type="button" @click="refresh">重试</button></p>
      <p v-else-if="!state" class="empty">正在打开背包…</p>
      <div v-else-if="!owned.length" class="empty">
        <b>{{ tab === 'food' ? '今天的小食吃完啦' : '暂时没有' + (tab === 'all' ? '物品' : categories[tab]) }}</b>
        <p>{{ tab === 'food' ? '明天会有新的每日补给，也可以去集市兑换。' : '去集市给' + pet.name + '挑一件喜欢的吧。' }}</p>
      </div>
      <div v-else class="tiles">
        <button v-for="item in owned" :key="item.code" type="button" :class="{ depleted: !item.quantity }"
          :aria-pressed="item.code === choice.code" @click="choose(item)" :disabled="busy || dining"
          :aria-label="item.name + (item.worn ? '，已使用' : item.slot ? '' : '，剩余' + item.quantity + '份')">
          <img :src="item.image" :alt="''" :class="item.code" />
          <strong>{{ item.name }}</strong>
          <span v-if="item.code === choice.code" class="check" aria-hidden="true"></span>
          <span v-else-if="item.worn" class="count">{{ item.category === 'other' ? '使用中' : '已穿戴' }}</span>
          <span v-else-if="!item.slot" class="count">×{{ item.quantity }}</span>
          <i v-if="item.fresh" class="dot" aria-label="新获得"></i>
        </button>
      </div>
    </div>
    <footer>
      <div v-if="feedback" role="status" class="feedback">{{ feedback }}</div>
      <template v-if="choice && !error">
        <div v-if="food && !depleted" class="nutrition">
          <span>{{ feedBlock || ('饱食度 ' + fullness + '% → ' + Math.min(100, fullness + choice.gain) + '%') }}</span>
          <span v-if="!feedBlock">{{ choice.daily ? '每日补给 ' + choice.daily + ' 份 · ' : '' }}库存 {{ choice.stored }} 份</span>
        </div>
        <div class="description"><h2>{{ choice.name }}</h2><p>{{ detail }}</p></div>
        <button type="button" class="primary" :disabled="busy || dining || loading || (food && !depleted && !!feedBlock)" @click="apply">
          {{ dining ? '进食中…' : action }}
        </button>
      </template>
      <button v-else-if="state && !error" type="button" class="primary" @click="emit('market')">去集市逛逛</button>
    </footer>
  </section>
</template>

<style scoped src="./inventory.css"></style>
