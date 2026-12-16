<script setup>
import { computed, inject, onUnmounted, ref } from 'vue'
import { petHealthKey } from '../../data/petHealth.js'
import HealthSheet from '../shared/HealthSheet.vue'
import PetImage from '../shared/PetImage.vue'
import foodIcon from '../../assets/food.svg'
import { formatNumber, useHealthLog, virtualFoods, newId } from '../../data/healthLog.js'

const props = defineProps({
  petName: { type: String, required: true },
  recognizeMeal: { type: Function, default: null },
})
const emit = defineEmits(['notice'])
const log = useHealthLog()
const care = inject(petHealthKey, null)
const stock = computed(() => care?.state.value.stock ?? log.virtualStock.value)
const full = computed(() => care?.state.value.fullness >= 100)
let pendingSnack = null
const sheet = ref(null)
const mode = ref('menu')
const returnToMenu = ref(false)
const photoInput = ref(null)
const photoUrl = ref('')
const result = ref(null)
const pending = ref(false)
const error = ref('')
const shareWithPet = ref(true)
const mealTime = ref('')
const currentTime = computed(() => log.now.value.toTimeString().slice(0, 5))
const feedingFeedback = ref('')
const saving = ref(false)
const saveError = ref('')
let photo = null
let demoMode = false
let demoIndex = 0
let draftId = null
let eatenAt = null
let requestId = 0

const examples = [
  { estimatedCalories: 520, items: [{ name: '糙米饭', portion: '约 1 碗' }, { name: '清炒西兰花', portion: '约半碗' }, { name: '香菇鸡胸肉', portion: '约 1 份' }] },
  { estimatedCalories: 480, items: [{ name: '杂粮饭', portion: '约 1 碗' }, { name: '蒸西兰花', portion: '约半碗' }, { name: '香菇鸡肉', portion: '约 1 份' }] },
  { estimatedCalories: 545, items: [{ name: '糙米饭', portion: '约 1 碗' }, { name: '西兰花', portion: '约 1 份' }, { name: '鸡肉和香菇', portion: '约 1 份' }] },
]
const title = computed(() => ({ menu: '食物', review: '确认这一餐', virtual: '虚拟食物' })[mode.value])
const manual = computed(() => result.value?.source === '手动记录')
const demo = computed(() => result.value?.source === '演示识别')
const subtitle = computed(() => {
  if (mode.value === 'menu') return '记录自己的一餐，或给' + props.petName + '挑一份小食。'
  if (mode.value === 'virtual') return '选择一份食物喂给' + props.petName
  if (demo.value) return '以下为识别示例。'
  if (manual.value) return '填写这餐吃了什么，份量和估算热量可选填。'
  return '确认识别结果后，保存本次用餐记录。'
})

function resetReview() {
  requestId += 1
  if (photoUrl.value) URL.revokeObjectURL(photoUrl.value)
  photoUrl.value = ''
  photo = null
  result.value = null
  pending.value = false
  error.value = ''
  shareWithPet.value = true
  mealTime.value = ''
  draftId = null
  eatenAt = null
  demoMode = false
  saveError.value = ''
  demoIndex = 0
  if (photoInput.value) photoInput.value.value = ''
}

function open(initial = 'menu') {
  resetReview()
  if (initial === 'review') return openReview()
  mode.value = initial
  sheet.value.show()
}

function openReview() {
  startReview(null, false)
}

function choosePhoto(event) {
  const file = event.target.files?.[0]
  if (file) startReview(file, true)
}

function startReview(image, backToMenu, preview = false) {
  resetReview()
  demoMode = preview
  photo = image
  if (photo) photoUrl.value = URL.createObjectURL(photo)
  returnToMenu.value = backToMenu
  mode.value = 'review'
  draftId = 'meal:' + (globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random()}`)
  sheet.value.show()
  identify()
}

async function identify() {
  const activeRequest = ++requestId
  error.value = ''
  if (demoMode) {
    result.value = { ...examples[demoIndex], source: '演示识别' }
    return
  }
  if (!photo || !props.recognizeMeal) {
    result.value = { items: [{ name: '', portion: '' }], estimatedCalories: null, source: '手动记录' }
    return
  }

  pending.value = true
  result.value = null
  try {
    const candidate = await props.recognizeMeal(photo)
    if (activeRequest !== requestId) return
    const items = Array.isArray(candidate?.items) ? candidate.items.filter(item => typeof item?.name === 'string' && item.name.trim()) : []
    if (!items.length) throw new Error('No foods returned')
    const calories = candidate.estimatedCalories
    result.value = {
      items: items.map(item => ({ name: item.name, portion: typeof item.portion === 'string' ? item.portion : '份量待确认' })),
      estimatedCalories: Number.isFinite(calories) && calories >= 0 ? Math.round(calories) : null,
      source: 'AI 识别',
    }
  } catch {
    if (activeRequest === requestId) error.value = '这次没有识别到餐食，可以再试一次。'
  } finally {
    if (activeRequest === requestId) pending.value = false
  }
}

function retry() {
  if (demoMode) demoIndex = (demoIndex + 1) % examples.length
  identify()
}

async function confirm() {
  if (!draftId || !result.value || demo.value || saving.value) return
  saving.value = true
  saveError.value = ''
  const now = new Date()
  if (mealTime.value) {
    const [hour, minute] = mealTime.value.split(':').map(Number)
    now.setHours(hour, minute, 0, 0)
    if (now.getTime() > Date.now()) {
      saveError.value = '请选择今天已经过去的用餐时间。'
      saving.value = false
      return
    }
  }
  eatenAt ??= now.toISOString()
  try {
    const calories = result.value.estimatedCalories
    const saved = await log.saveMeal({
      ...result.value,
      estimatedCalories: calories === '' ? null : calories,
      id: draftId,
      at: eatenAt,
      sharedWithPet: shareWithPet.value,
    })
    sheet.value.close()
    emit('notice', saved.sharedWithPet ? '饮食已确认，' + props.petName + '收到同款餐' : '饮食已确认')
  } catch (failure) {
    saveError.value = '保存未确认，重试不会重复添加。' + failure.message
  } finally {
    saving.value = false
  }
}

function showVirtual() {
  feedingFeedback.value = ''
  mode.value = 'virtual'
  sheet.value.focusTitle()
}

async function feed(food) {
  if (care) {
    if (pendingSnack?.food !== food.id) pendingSnack = { food: food.id, id: newId() }
    if (!await care.act('feed', food.id, pendingSnack.id)) {
      feedingFeedback.value = care.error.value || '请先退出健康预览'
      return
    }
    pendingSnack = null
  } else if (!log.feedVirtualFood(food.id)) return
  feedingFeedback.value = props.petName + '吃了一份' + food.name
}

function goBack() {
  resetReview()
  mode.value = 'menu'
  sheet.value.focusTitle()
}

onUnmounted(resetReview)
defineExpose({ open, openReview })
</script>

<template>
  <HealthSheet
    ref="sheet"
    :title="title"
    :subtitle="subtitle"
    :can-go-back="mode === 'virtual' || (mode === 'review' && returnToMenu)"
    :busy="saving"
    @back="goBack"
    @closed="resetReview"
  >
    <input ref="photoInput" type="file" accept="image/*" hidden @change="choosePhoto" />

    <template v-if="mode === 'menu'">
      <div class="food-choices">
        <section class="food-choice real-choice">
          <div>
            <h3>记录真实饮食</h3>
            <p>确认食物与估算热量，也可以和{{ petName }}一起吃。</p>
          </div>
          <button type="button" class="sheet-button primary" @click="startReview(null, true)">手动记录</button>
          <div class="food-links">
            <button v-if="recognizeMeal" type="button" class="food-demo" @click="photoInput.click()">拍照或选图</button>
            <button v-else type="button" class="food-demo" @click="startReview(null, true, true)">体验识别演示</button>
          </div>
        </section>
        <button class="virtual-choice" type="button" @click="showVirtual">
          <span class="sheet-row-icon"><img :src="foodIcon" alt="" /></span>
          <span><strong>虚拟食物</strong><small>选一份小食直接喂养</small></span>
          <span class="food-chevron" aria-hidden="true">›</span>
        </button>
      </div>
    </template>

    <template v-else-if="mode === 'virtual'">
      <p v-if="care" role="status" class="sheet-hint">饱食度 {{ care.state.value.fullness }}% · {{ care.state.value.satiety }}。{{ care.state.value.fullness >= 90 ? '肚子有点撑，让我歇一会儿吧。' : '小食每天补充，不计入饮食计划。' }}</p>
      <ul class="sheet-list">
        <li v-for="food in virtualFoods" :key="food.id" class="virtual-food-row">
          <span class="sheet-row-icon"><img :src="foodIcon" alt="" /></span>
          <div class="sheet-row-copy">
            <strong>{{ food.name }}</strong>
            <small>剩 {{ stock[food.id] ?? food.stock }} 份</small>
          </div>
          <button
            type="button"
            class="sheet-button"
            :aria-label="'喂食' + food.name"
            :disabled="(stock[food.id] ?? food.stock) === 0 || full || care?.busy.value || !!care?.preview.value"
            @click="feed(food)"
          >喂一份</button>
        </li>
      </ul>
      <p v-if="feedingFeedback" class="feeding-feedback" role="status">{{ feedingFeedback }}</p>
    </template>

    <template v-else>
      <img v-if="photoUrl" class="meal-photo" :src="photoUrl" alt="本次选取的餐食照片" />
      <div v-if="pending || error" class="sheet-empty" role="status">{{ pending ? '正在识别餐食…' : error }}</div>
      <template v-else-if="result">
        <form v-if="manual" id="manual-meal" class="meal-fields" @submit.prevent="confirm">
          <fieldset :disabled="saving">
            <div v-for="(item, index) in result.items" :key="index" class="meal-input-row">
              <label>食物 {{ index + 1 }}<input v-model.trim="item.name" maxlength="160" placeholder="例：糙米饭" required /></label>
              <label>份量<input v-model.trim="item.portion" maxlength="160" placeholder="例：一碗" /></label>
              <button v-if="result.items.length > 1" type="button" class="health-icon-button" :aria-label="'移除食物 ' + (index + 1)" @click="result.items.splice(index, 1)">×</button>
            </div>
            <button v-if="result.items.length < 100" type="button" class="sheet-button" @click="result.items.push({ name: '', portion: '' })">添加食物</button>
            <label>估算热量（千卡）<input v-model.number="result.estimatedCalories" type="number" min="0" step="any" /></label>
          </fieldset>
        </form>
        <template v-else>
          <div class="meal-energy">
            <span>本餐估算热量</span>
            <strong v-if="result.estimatedCalories !== null">约 {{ formatNumber(result.estimatedCalories) }} <small>千卡</small></strong>
            <strong v-else>未提供</strong>
          </div>
          <ul class="sheet-list meal-review-items" aria-label="候选食物" aria-live="polite">
            <li v-for="(item, index) in result.items" :key="index"><strong>{{ item.name }}</strong><span>{{ item.portion }}</span></li>
          </ul>
        </template>
        <label v-if="care && !demo" class="meal-clock">今天的用餐时间
          <input v-model="mealTime" type="time" :max="currentTime" :disabled="saving || !!eatenAt" />
          <small>留空按当前时间记录</small>
        </label>
        <label v-if="!demo" class="meal-share">
          <PetImage pose="awake" alt="" />
          <span>给{{ petName }}一份同款虚拟餐</span>
          <input v-model="shareWithPet" type="checkbox" :disabled="saving" />
        </label>
        <p v-if="care && !demo && shareWithPet && care.state.value.fullness >= 80" class="sheet-hint">小鹅已经吃饱了，可以取消分享，照常记录自己的一餐。</p>
      </template>
      <p v-if="saveError" class="sheet-hint" role="alert">{{ saveError }}</p>
    </template>

    <template v-if="mode === 'review'" #footer>
      <button v-if="!manual" type="button" class="sheet-button" :disabled="pending || saving" @click="retry">{{ demo ? '下一组示例' : '重新识别' }}</button>
      <button v-if="manual" type="submit" form="manual-meal" class="sheet-button primary" :disabled="saving">{{ saving ? '正在保存…' : '确认记录' }}</button>
      <button v-else-if="!demo" type="button" class="sheet-button primary" :disabled="!result || pending || saving" @click="confirm">{{ saving ? '正在保存…' : '确认记录' }}</button>
    </template>
  </HealthSheet>
</template>

<style scoped>
.meal-clock { display: grid; grid-template-columns: 1fr auto; align-items: center; gap: 2px 8px; margin-top: 10px; font-size: 14px; font-weight: 700; }
.meal-clock input { grid-column: 2; grid-row: 1 / 3; min-height: 44px; padding: 6px; font-size: 16px; border: 1px solid var(--sheet-line); background: white; border-radius: 10px; }
.meal-clock small { font-size: 12px; font-weight: 500; color: var(--sheet-subtle); }
.food-choices { display: grid; gap: 10px; }
.food-choice {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 9px 12px;
  padding: 14px;
  border: 1px solid var(--sheet-line);
  border-radius: 17px 17px 17px 6px;
  background: var(--sheet-wash);
}
.food-choice h3 { margin: 0 0 4px; font-size: 17px; }
.food-choice p, .virtual-choice small { color: var(--sheet-subtle); font-size: 12px; }
.food-choice .sheet-button { padding-inline: 10px; white-space: nowrap; }
.food-links { grid-column: 1 / -1; }
.food-demo { min-height: 36px; padding: 3px 2px; color: var(--sheet-action); background: transparent; font-size: 12px; font-weight: 750; }
.virtual-choice, .virtual-food-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 10px; }
.virtual-choice { min-height: 65px; padding: 8px 10px; border: 1px solid var(--sheet-line); border-radius: 13px; background: transparent; text-align: start; }
.virtual-choice small { display: block; margin-top: 1px; }
.food-chevron { color: var(--sheet-action); font-size: 22px; }
.virtual-food-row { padding-block: 8px; }
.virtual-food-row .sheet-button { padding-inline: 11px; }
.feeding-feedback { margin-top: 10px; padding: 8px 10px; border-radius: 11px; color: var(--sheet-action); background: var(--sheet-wash); font-size: 13px; }
.meal-photo { display: block; width: 100%; max-height: 150px; border-radius: 13px; object-fit: cover; }
.meal-photo + .sheet-hint { margin: 6px 0 9px; }
.meal-fields fieldset { display: grid; gap: 10px; margin: 0; padding: 0; border: 0; }
.meal-fields label { display: grid; gap: 4px; min-width: 0; color: var(--sheet-subtle); font-size: 12px; }
.meal-fields input { width: 100%; min-height: 42px; min-width: 0; padding: 6px 9px; border: 1px solid var(--sheet-line); border-radius: 9px; background: white; color: var(--sheet-ink); font: inherit; font-size: 14px; }
.meal-input-row { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, .75fr) auto; align-items: end; gap: 6px; }
.meal-energy { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 6px; margin-top: 4px; padding: 10px 12px; border-radius: 15px 15px 15px 5px; background: var(--sheet-wash); }
.meal-energy span { color: var(--sheet-subtle); font-size: 13px; }
.meal-energy strong { color: var(--sheet-action); font-size: 22px; font-variant-numeric: tabular-nums; }
.meal-energy small { font-size: 12px; }
.meal-review-items { margin-top: 8px; }
.meal-review-items li { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 4px 10px; min-height: 42px; padding: 6px 2px; font-size: 14px; }
.meal-review-items li span { color: var(--sheet-subtle); font-size: 13px; }
.meal-share { display: grid; grid-template-columns: 40px minmax(0, 1fr) auto; align-items: center; gap: 8px; margin-top: 8px; padding: 7px 9px; border: 1px solid var(--sheet-line); border-radius: 12px; font-size: 13px; }
.meal-share img { width: 40px; border-radius: 50%; background: var(--sheet-wash); }
.meal-share input { width: 19px; height: 19px; accent-color: var(--sheet-action); }
</style>
