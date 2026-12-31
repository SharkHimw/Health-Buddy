<script setup>
import { computed, defineAsyncComponent, inject, onUnmounted, ref, watch } from 'vue'
import { devicePrivacyKey } from '../../data/devicePrivacy.js'
import { petHealthKey } from '../../data/petHealth.js'
import TimeField from '../shared/pickers/TimeField.vue'
import HealthSheet from '../shared/HealthSheet.vue'
import HelpTip from '../shared/HelpTip.vue'
import PetImage from '../shared/PetImage.vue'
import foodIcon from '../../assets/food.svg'
import { useInventory } from '../../data/inventory.js'
import { formatNumber, useHealthLog, newId } from '../../data/healthLog.js'

const MealCamera = defineAsyncComponent(() => import('./MealCamera.vue'))
const props = defineProps({
  petName: { type: String, required: true },
  recognizeMeal: { type: Function, default: null },
})
const emit = defineEmits(['notice', 'inventory'])
const log = useHealthLog()
const care = inject(petHealthKey, null)
const { allowed: deviceAccess } = inject(devicePrivacyKey, { allowed: { camera: true } })
const bag = useInventory()
// 耗尽的餐食保留原位，连续点击不会误喂下一种。
const foods = computed(() => bag.items.value.filter(item => item.category === 'food'))
const sheet = ref(null)
const mode = ref('menu')
const returnToMenu = ref(false)
const photoInput = ref(null)
const cameraInput = ref(null)
const cameraOpen = ref(false)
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
let recognition = null
let draftId = null
let eatenAt = null
const editing = ref(false)
const hasMealInput = computed(() => {
  const meal = result.value
  return mealTime.value || !shareWithPet.value || meal?.estimatedCalories != null ||
    meal?.items.length > 1 || meal?.items.some(item => item.name || item.portion)
})
const confirmExit = computed(() => {
  if (cameraOpen.value || mode.value !== 'review') return null
  return photoUrl.value || hasMealInput.value ? { title: '放弃这一餐？', message: '返回后将清除本次餐食照片和未保存的内容。', discard: '确认放弃' } : null
})
const manual = computed(() => result.value?.source === '手动记录')
const itemized = computed(() => Boolean(result.value?.items.some(item => 'calories' in item)))
const total = computed(() => {
  if (!itemized.value) return result.value?.estimatedCalories ?? null
  let sum = 0
  for (const item of result.value.items) {
    if (!Number.isFinite(item.calories) || item.calories < 0) return null
    sum += item.calories
  }
  return sum
})
const title = computed(() => {
  if (cameraOpen.value) return '拍摄餐食'
  if (mode.value === 'review') return result.value ? '确认这一餐' : '餐食识别'
  return mode.value === 'virtual' ? '虚拟食物' : '食物'
})
function resetReview() {
  recognition?.abort()
  recognition = null
  editing.value = false
  cameraOpen.value = false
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
  saveError.value = ''
  if (photoInput.value) photoInput.value.value = ''
  if (cameraInput.value) cameraInput.value.value = ''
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

function openCamera() {
  if (!deviceAccess.camera) return
  if (!navigator.mediaDevices?.getUserMedia) return cameraInput.value.click()
  cameraOpen.value = true
  sheet.value.focusTitle()
}

function pickImage(input) {
  cameraOpen.value = false
  if (input === cameraInput.value && !deviceAccess.camera) return
  input.click()
}

function choosePhoto(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (event.target === cameraInput.value && !deviceAccess.camera) return
  if (file) reviewPhoto(file)
}

function reviewPhoto(file) {
  if (saving.value || eatenAt) return
  // 每换一张照片都重新预览，不沿用上一张的同意或识别结果。
  const backToMenu = mode.value === 'menu' || returnToMenu.value
  if (hasMealInput.value) {
    cameraOpen.value = false
    sheet.value.ask({
      title: '换一张餐食照片？', message: '换照片会清除刚才填写的餐食信息。', discard: '确认更换',
    }, () => startReview(file, backToMenu))
  } else startReview(file, backToMenu)
}

function startReview(image, backToMenu) {
  resetReview()
  photo = image
  if (photo) photoUrl.value = URL.createObjectURL(photo)
  returnToMenu.value = backToMenu
  mode.value = 'review'
  draftId = 'meal:' + newId()
  if (!photo || !props.recognizeMeal) fillManually()
  sheet.value.show()
}

function identifyAgain() {
  if (!editing.value) return identify()
  sheet.value.ask({
    title: '重新识别这一餐？', message: '重新识别会替换刚才编辑的食物信息。', discard: '重新识别',
  }, identify)
}

async function identify() {
  if (!photo || pending.value || saving.value || eatenAt || !props.recognizeMeal) return
  const task = new AbortController()
  recognition = task
  pending.value = true
  editing.value = false
  error.value = ''
  result.value = null
  try {
    const candidate = await props.recognizeMeal(photo, task.signal)
    if (task.signal.aborted) return
    if (candidate?.status === 'not_food') {
      error.value = '我没看到食物或饮品呀，换张餐食照片试试吧。'
      return
    }
    if (candidate?.status === 'uncertain') {
      error.value = '这张我看不太清。试试把整份食物放进画面，在亮一点的地方重拍。'
      return
    }
    if ((candidate?.status && candidate.status !== 'food') || !Array.isArray(candidate?.items)
        || !candidate.items.length || candidate.items.some(item => typeof item?.name !== 'string' || !item.name.trim())) {
      throw new Error('没有收到完整的餐食信息，请重新识别。')
    }
    const calories = candidate.estimatedCalories
    result.value = {
      items: candidate.items.map(item => ({
        name: item.name.trim(), portion: item.portion ?? '',
        ...('calories' in item ? { calories: item.calories } : {}),
      })),
      estimatedCalories: Number.isFinite(calories) && calories >= 0 ? Math.round(calories) : null,
      source: 'AI 识别',
    }
  } catch (failure) {
    if (!task.signal.aborted) error.value = failure.message || '暂时无法识别，可以重试或手动填写。'
  } finally {
    if (!task.signal.aborted) {
      recognition = null
      pending.value = false
    }
  }
}

function fillManually() {
  error.value = ''
  editing.value = true
  result.value = { items: [{ name: '', portion: '' }], estimatedCalories: null, source: '手动记录' }
}

function addFood() {
  result.value.items.push({ name: '', portion: '', ...(itemized.value ? { calories: null } : {}) })
}

async function confirm() {
  if (!draftId || !result.value || pending.value || saving.value) return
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
    const calories = total.value
    const saved = await log.saveMeal({
      source: result.value.source,
      items: result.value.items.map(({ name, portion }) => ({ name, portion })),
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
  void bag.refresh()
  feedingFeedback.value = ''
  mode.value = 'virtual'
  sheet.value.focusTitle()
}

async function feed(food) {
  feedingFeedback.value = ''
  try {
    await bag.perform('feed', food)
    feedingFeedback.value = props.petName + '吃了一份' + food.name
  } catch (e) {
    feedingFeedback.value = e.message
    void bag.refresh()
  }
}

function goBack() {
  if (cameraOpen.value) {
    cameraOpen.value = false
    sheet.value.focusTitle()
    return
  }
  resetReview()
  mode.value = 'menu'
  sheet.value.focusTitle()
}

watch(() => deviceAccess.camera, enabled => {
  if (!enabled && cameraOpen.value) goBack()
})
onUnmounted(resetReview)
defineExpose({ open, openReview })
</script>

<template>
  <HealthSheet
    ref="sheet"
    :title="title"
    :help="mode === 'virtual' ? 'snack' : mode === 'review' && result ? 'calories' : 'meals'"
    :can-go-back="cameraOpen || mode === 'virtual' || (mode === 'review' && returnToMenu)"
    :fullscreen="cameraOpen || mode === 'review'"
    :dismissible="mode === 'menu'"
    :confirm-exit="confirmExit"
    :busy="saving"
    @back="goBack"
    @closed="resetReview"
  >
    <input ref="photoInput" type="file" accept="image/*" hidden @change="choosePhoto" />
    <input ref="cameraInput" type="file" accept="image/*" capture="environment" hidden @change="choosePhoto" />

    <MealCamera v-if="cameraOpen && deviceAccess.camera" @photo="reviewPhoto" @album="pickImage(photoInput)" @fallback="pickImage(cameraInput)" />
    <template v-else-if="mode === 'menu'">
      <div class="food-choices">
        <section class="food-choice real-choice">
          <h3>记录真实饮食</h3>
          <button v-if="deviceAccess.camera" type="button" class="sheet-button primary" @click="openCamera">{{ recognizeMeal ? '拍照识别' : '拍照记录' }}</button>
          <button v-else type="button" class="sheet-button primary" @click="photoInput.click()">从相册选</button>
          <div class="food-links">
            <button v-if="deviceAccess.camera" type="button" class="food-link" @click="photoInput.click()">从相册选</button>
            <button type="button" class="food-link" @click="startReview(null, true)">手动记录</button>
            <span v-if="!deviceAccess.camera" class="sheet-hint">可在「我的 → 权限与隐私」开启相机</span>
          </div>
        </section>
        <button class="virtual-choice" type="button" @click="showVirtual">
          <span class="sheet-row-icon"><img :src="foodIcon" alt="" /></span>
          <strong>虚拟食物</strong>
          <span class="food-chevron" aria-hidden="true">›</span>
        </button>
      </div>
    </template>

    <template v-else-if="mode === 'virtual'">
      <p v-if="bag.state.value" role="status" class="sheet-hint">饱食度 {{ bag.fullness.value }}% · {{ bag.feedBlock.value || '优先使用每日补给' }}</p>
      <p v-if="bag.error.value" role="alert">{{ bag.error.value }} <button class="sheet-button" @click="bag.refresh">重试</button></p>
      <ul class="sheet-list">
        <li v-for="food in foods" :key="food.code" class="virtual-food-row">
          <span class="sheet-row-icon"><img :src="food.image" alt="" /></span>
          <div class="sheet-row-copy">
            <strong>{{ food.name }}</strong>
            <small>剩 {{ food.quantity }} 份 · 饱食度 +{{ food.gain }}%</small>
          </div>
          <button
            type="button"
            class="sheet-button"
            :aria-label="'喂食' + food.name"
            :disabled="!food.quantity || bag.loading.value || !!bag.error.value || !!bag.feedBlock.value || bag.busy.value || care?.busy.value"
            @click="feed(food)"
          >{{ food.quantity ? '喂一份' : '暂无' }}</button>
        </li>
      </ul>
      <button class="sheet-button" type="button" @click="sheet.close(); emit('inventory')">去背包查看食物</button>
      <p v-if="feedingFeedback" class="feeding-feedback" role="status">{{ feedingFeedback }}</p>
    </template>

    <template v-else>
      <img v-if="photoUrl" class="meal-photo" :src="photoUrl" alt="本次选取的餐食照片" />
      <div v-if="!pending && !eatenAt" class="food-links">
        <button v-if="deviceAccess.camera" type="button" class="food-link" :disabled="saving" @click="openCamera">{{ photoUrl ? '重新拍照' : '拍照' }}</button>
        <button type="button" class="food-link" :disabled="saving" @click="photoInput.click()">从相册选</button>
        <button v-if="!result" type="button" class="food-link" @click="fillManually">手动填写</button>
        <button v-if="result && !editing" type="button" class="food-link" @click="editing = true">修改结果</button>
      </div>
      <div v-if="!result" class="recognition-note" role="status">
        <PetImage :pose="pending ? 'looking' : 'awake'" alt="" />
        <div>
          <strong>{{ petName }}</strong>
          <p>{{ pending ? '我正在看照片，帮你估算这一餐的热量…' : error || '拍好啦！要我帮你看看这餐吃了什么吗？' }}</p>
          <p v-if="!pending" class="sheet-hint">同意后会将压缩照片发给 DeepSeek，请避开人脸和个人信息。保存记录时不保存照片。</p>
        </div>
      </div>
      <template v-else>
        <template v-if="!manual">
          <div class="meal-energy">
            <span>本餐估算热量</span>
            <strong v-if="total !== null">约 {{ formatNumber(total) }} <small>千卡</small></strong>
            <strong v-else>待补充</strong>
          </div>
          <p v-if="total === null" class="sheet-hint">部分热量待补充</p>
        </template>
        <form v-if="editing" id="meal-fields" class="meal-fields" @submit.prevent="confirm">
          <fieldset :disabled="saving || !!eatenAt">
            <div v-for="(item, index) in result.items" :key="index" class="meal-input-row" :class="{ itemized }">
              <label>食物 {{ index + 1 }}<input v-model.trim="item.name" maxlength="160" placeholder="例：糙米饭" required @input="itemized && (item.calories = null)" /></label>
              <label>份量<input v-model.trim="item.portion" maxlength="160" placeholder="例：一碗" @input="itemized && (item.calories = null)" /></label>
              <label v-if="itemized">千卡<input v-model.number="item.calories" type="number" min="0" step="1" placeholder="选填" /></label>
              <button v-if="result.items.length > 1" type="button" class="health-icon-button" :aria-label="'移除食物 ' + (index + 1)" @click="result.items.splice(index, 1)">
                <span class="close-mark" aria-hidden="true"></span>
              </button>
            </div>
            <button v-if="result.items.length < 100" type="button" class="sheet-button" @click="addFood">添加食物</button>
            <label v-if="!itemized">估算热量（千卡）<input v-model.number="result.estimatedCalories" type="number" min="0" step="any" /></label>
          </fieldset>
        </form>
        <ul v-else class="sheet-list meal-review-items" aria-label="候选食物" aria-live="polite">
          <li v-for="(item, index) in result.items" :key="index">
            <div><strong>{{ item.name }}</strong><span>{{ item.portion }}</span></div>
            <span v-if="itemized">{{ item.calories == null ? '未估出' : '约 ' + formatNumber(item.calories) + ' 千卡' }}</span>
          </li>
        </ul>
        <div v-if="care" class="meal-clock">
          <span>今天的用餐时间<HelpTip label="用餐时间" topic="meal-time" /></span>
          <TimeField v-model="mealTime" label="今天的用餐时间" clearable :max="currentTime" :disabled="saving || !!eatenAt" />
        </div>
        <label class="meal-share">
          <PetImage pose="awake" alt="" />
          <span>给{{ petName }}一份同款虚拟餐</span>
          <input v-model="shareWithPet" type="checkbox" :disabled="saving" />
        </label>
        <p v-if="care && shareWithPet && care.state.value.fullness >= 80" class="sheet-hint">小鹅已经吃饱了，可以取消分享，照常记录自己的一餐。</p>
      </template>
      <p v-if="saveError" class="sheet-hint" role="alert">{{ saveError }}</p>
    </template>

    <template v-if="mode === 'review' && !cameraOpen" #footer>
      <button v-if="!result" type="button" class="sheet-button primary" :disabled="pending" @click="identify">
        {{ pending ? '正在识别…' : error ? '同意并重试' : '同意并识别' }}
      </button>
      <template v-else>
        <button v-if="!manual && !eatenAt" type="button" class="sheet-button" :disabled="saving" @click="identifyAgain">重新识别</button>
        <button v-if="editing" type="submit" form="meal-fields" class="sheet-button primary" :disabled="saving">{{ saving ? '正在保存…' : '确认记录' }}</button>
        <button v-else type="button" class="sheet-button primary" :disabled="saving" @click="confirm">{{ saving ? '正在保存…' : '确认记录' }}</button>
      </template>
    </template>
  </HealthSheet>
</template>

<style scoped>
.meal-clock { display: grid; grid-template-columns: 1fr auto; align-items: center; gap: 2px 8px; margin-top: 10px; font-size: 14px; font-weight: 700; }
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
.food-choice .sheet-button { padding-inline: 10px; white-space: nowrap; }
.food-links { grid-column: 1 / -1; display: flex; flex-wrap: wrap; align-items: center; gap: 0 16px; }
.food-link { min-height: 44px; padding: 3px 2px; color: var(--sheet-action); background: transparent; font-size: 14px; font-weight: 750; }
.virtual-choice, .virtual-food-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 10px; }
.virtual-choice { min-height: 65px; padding: 8px 10px; border: 1px solid var(--sheet-line); border-radius: 13px; background: transparent; text-align: start; }
.food-chevron { color: var(--sheet-action); font-size: 22px; }
.virtual-food-row { padding-block: 8px; }
.virtual-food-row .sheet-button { padding-inline: 11px; }
.feeding-feedback { margin-top: 10px; padding: 8px 10px; border-radius: 11px; color: var(--sheet-action); background: var(--sheet-wash); font-size: 13px; }
.meal-photo { display: block; width: 100%; max-height: 30dvh; border-radius: 13px; background: var(--sheet-wash); object-fit: contain; }
.food-links + .sheet-hint { margin: 0 0 10px; }
.recognition-note { display: grid; grid-template-columns: 58px 1fr; gap: 8px; align-items: center; padding: 12px; border-radius: 16px; background: var(--sheet-wash); font-size: 14px; }
.recognition-note img { width: 100%; }
.recognition-note strong { color: var(--sheet-action); overflow-wrap: anywhere; }
.meal-fields { margin-top: 10px; }
.meal-fields fieldset { min-width: 0;  display: grid; gap: 10px; margin: 0; padding: 0; border: 0; }
.meal-fields label { display: grid; gap: 4px; min-width: 0; color: var(--sheet-subtle); font-size: 12px; }
.meal-fields input { width: 100%; min-height: 42px; min-width: 0; padding: 6px 9px; border: 1px solid var(--sheet-line); border-radius: 9px; background: white; color: var(--sheet-ink); font: inherit; font-size: 14px; }
.meal-input-row { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, .75fr) auto; align-items: end; gap: 6px; }
.meal-input-row.itemized { grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr) minmax(60px, .8fr) auto; }
.meal-energy { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 6px; margin-top: 4px; padding: 10px 12px; border-radius: 15px 15px 15px 5px; background: var(--sheet-wash); }
.meal-energy span { color: var(--sheet-subtle); font-size: 13px; }
.meal-energy strong { color: var(--sheet-action); font-size: 22px; font-variant-numeric: tabular-nums; }
.meal-energy small { font-size: 12px; }
.meal-review-items { margin-top: 8px; }
.meal-review-items li { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 4px 10px; min-height: 42px; padding: 6px 2px; font-size: 14px; }
.meal-review-items li div { display: grid; flex: 1; min-width: 0; overflow-wrap: anywhere; }
.meal-review-items li span { color: var(--sheet-subtle); font-size: 13px; }
.meal-share { display: grid; grid-template-columns: 40px minmax(0, 1fr) auto; align-items: center; gap: 8px; margin-top: 8px; padding: 7px 9px; border: 1px solid var(--sheet-line); border-radius: 12px; font-size: 13px; }
.meal-share img { width: 40px; border-radius: 50%; background: var(--sheet-wash); }
.meal-share input { width: 19px; height: 19px; accent-color: var(--sheet-action); }
</style>
