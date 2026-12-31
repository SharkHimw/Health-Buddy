<script setup>
import { chatPlanKey, createPlanSession } from '../data/chatPlan.js'
import { computed, defineAsyncComponent, inject, nextTick, onMounted, onUnmounted, provide, reactive, ref, watch, watchEffect } from 'vue'
import GrowthSheet from '../components/health/GrowthSheet.vue'
import { createPetHealth, petHealthKey } from '../data/petHealth.js'
import { growthProgress, petPhrase } from '../data/growth.js'
import NameEditor from '../components/account/NameEditor.vue'
import AccountSheet from '../components/account/AccountSheet.vue'
import RecordHistorySheet from '../components/health/RecordHistorySheet.vue'
import MealReviewSheet from '../components/health/MealReviewSheet.vue'
import PlanSheet from '../components/health/PlanSheet.vue'
import { createHealthLog, healthLogKey } from '../data/healthLog.js'
import { createSchedule } from '../data/schedule.js'
import { stepCounterKey, useStepCounter } from '../data/steps.js'
import { createDevicePrivacy, devicePrivacyKey } from '../data/devicePrivacy.js'
import StepSheet from '../components/health/StepSheet.vue'
import { createHealthApi } from '../api/health.js'
import { createMealRecognizer } from '../api/mealRecognition.js'
import { createChatApi } from '../api/chat.js'
import { createShopApi } from '../api/shop.js'
import { createShopState } from '../data/shop.js'
import { authKey } from '../data/auth.js'
import { createTheme, themeKey } from '../data/theme.js'
import { useSystemBack } from '../components/shared/useSystemBack.js'
import { helpKey } from '../data/helpKey.js'
import { petAppearanceKey, petChoices } from '../data/pets.js'
import HomePage from '../pages/home/home.vue'
import ScheduleSheet from '../pages/home/components/ScheduleSheet.vue'
import RecordView from '../pages/record/record.vue'
import PetChatSheet from '../pages/record/components/PetChatSheet.vue'
import MarketView from '../pages/market/market.vue'
import { itemArt } from '../data/itemArt.js'
import { inventoryKey, createInventory } from '../data/inventory.js'
import { circleKey, createCircles } from '../data/campusCircle.js'
import MyView from '../pages/my/my.vue'
import homeIcon from '../assets/home.svg'
import recordIcon from '../assets/record.svg'
import shopIcon from '../assets/shop.svg'
import userIcon from '../assets/user.svg'

const props = defineProps({
  user: { type: Object, required: true },
  petAnimationState: { type: String, default: 'idle' },
  recognizeMeal: { type: Function, default: null },
})

const emit = defineEmits(['action', 'workout-finished'])
const auth = inject(authKey)
const theme = createTheme(props.user.id)
provide(themeKey, theme)
const ShopFlow = defineAsyncComponent(() => import('../pages/market/ShopFlow.vue'))
const InventoryView = defineAsyncComponent(() => import('../pages/inventory/InventoryView.vue'))
const PartyView = defineAsyncComponent(() => import('../pages/party/party.vue'))
const HelpCenter = defineAsyncComponent(() => import('../pages/my/components/HelpCenter.vue'))
const helpTopic = ref('')
provide(helpKey, topic => { helpTopic.value = topic })
const accountRequest = auth.forUser(props.user.id)
const recognizePhoto = createMealRecognizer(accountRequest)
const log = createHealthLog({ userId: props.user.id, api: createHealthApi(accountRequest) })
const schedule = createSchedule(props.user.id, log)
const circles = createCircles(accountRequest)
provide(circleKey, circles)
const shop = createShopState(createShopApi(accountRequest))
provide(healthLogKey, log)
provide(stepCounterKey, useStepCounter(props.user.id, log.today))
provide(devicePrivacyKey, createDevicePrivacy(props.user.id))

const userName = computed(() => props.user.nickname)
const { wallet } = shop
onMounted(() => { void shop.refresh() })
const petStorageKey = `health-buddy.pet-settings.user.${props.user.id}`
const defaultFeatherColor = () => petChoices.find(item => item.code === props.user.pet.species)?.color || '#fffdf9'
function readPetSettings() {
  try {
    const saved = JSON.parse(localStorage.getItem(petStorageKey) || '{}')
    return {
      featherColor: /^#[0-9a-f]{6}$/i.test(saved?.featherColor ?? '') ? saved.featherColor : defaultFeatherColor(),
      followSchedule: saved?.followSchedule === true,
      repeatDaily: saved?.repeatDaily === true,
    }
  } catch {
    return { featherColor: defaultFeatherColor(), followSchedule: false, repeatDaily: false }
  }
}

const actualGrowth = ref(props.user.pet.growth)
const previewGrowth = ref(null)
const pet = reactive({
  ...readPetSettings(),
  name: props.user.pet.name,
  species: props.user.pet.species,
  fullness: props.user.pet.fullness,
  mood: props.user.pet.mood,
})
// 预览期间继续接收运动结算，恢复时立即显示最新的真实点数。
watchEffect(() => Object.assign(pet, growthProgress(previewGrowth.value ?? actualGrowth.value)))
provide(petAppearanceKey, pet)
const care = pet.species === 'GOOSE' ? createPetHealth(accountRequest, log, schedule, pet) : null
const bag = createInventory(accountRequest, shop, care, itemArt)
provide(inventoryKey, bag)
const inventoryTab = ref('')
const inventoryFocus = ref('')
let bagLauncher
function refreshBag() {
  if (!document.hidden) void bag.refresh()
}
onMounted(() => {
  refreshBag()
  document.addEventListener('visibilitychange', refreshBag)
})
onUnmounted(() => document.removeEventListener('visibilitychange', refreshBag))
watch([log.today, () => log.entries.value.filter(row => row.kind === 'meal').length], refreshBag)
function openBag(tab = 'all', code = '') {
  bagLauncher = document.activeElement
  notice.value = ''
  inventoryFocus.value = code
  inventoryTab.value = tab
  refreshBag()
}
function closeBag() {
  inventoryTab.value = ''
  nextTick(() => bagLauncher?.focus({ preventScroll:true }))
}
function browseVirtual() {
  bagLauncher = null
  closeBag()
  selectTab({ id:'shop' })
  nextTick(() => {
    const heading = document.getElementById('virtual-goods-title')
    heading?.focus({ preventScroll:true })
    heading?.scrollIntoView({ block:'start' })
  })
}
const chatApi = createChatApi(accountRequest, () => care ? 0 : log.feedingToday.value?.fullness)
provide(petHealthKey, care)
const PetHealthSheet = defineAsyncComponent(() => import('../components/health/PetHealthSheet.vue'))
const careTab = ref('')
const health = computed(() => care?.state.value)
watchEffect(() => { pet.healthStatus = health.value?.status })
watch(() => props.user.pet, next => { pet.name = next.name; pet.species = next.species })

watch(log.importNotice, message => { if (message) showHealthNotice(message) })

const growthSheet = ref(null)
const diary = ref(null)
const growthError = ref(false)
let requestId = 0
async function refreshGrowth(award) {
  const id = ++requestId
  if (award) actualGrowth.value = award.total
  growthError.value = false
  try {
    const data = await accountRequest('/api/workouts/growth')
    if (id !== requestId) return
    if (!Array.isArray(data?.days) || !Number.isFinite(data.total)) throw new Error()
    diary.value = data
    actualGrowth.value = data.total
  } catch {
    if (id === requestId) growthError.value = true
  }
}
// 等旧数据导入结束再读成长日记，回到应用后同步其他设备的更改。
watch(log.loading, loading => { if (!loading) void refreshGrowth() }, { immediate: true })
watch(log.today, () => refreshGrowth())
const hour = computed(() => log.now.value.getHours())
const timeOfDay = computed(() => hour.value >= 22 || hour.value < 6 ? 'night' : hour.value < 11 ? 'morning' : 'awake')
const looking = ref(false)
let glanceTimer, returnTimer
onMounted(() => {
  glanceTimer = setInterval(() => {
    if (document.hidden || activePage.value !== 'home' || pet.species !== 'GOOSE'
      || bag.equipped.value.head || bag.equipped.value.neck
      || !['awake', 'idle'].includes(props.petAnimationState) || scheduledPose.value || showWorkout.value) return
    looking.value = true
    returnTimer = setTimeout(() => { looking.value = false }, { baby: 3200, youth: 2800, adult: 4000 }[pet.stage])
  }, 28000)
})
onUnmounted(() => { clearInterval(glanceTimer); clearTimeout(returnTimer); requestId++ })

const homePet = computed(() => {
  const feeding = log.feedingToday.value
  const message = scheduledPose.value?.message ?? (feeding && !care
    ? feeding.kind === 'meal' ? '我收到同款餐啦！' : '谢谢你的' + feeding.foodName + '！'
    : pet.species === 'GOOSE' ? petPhrase(pet.stage, timeOfDay.value) : '陪你一起慢慢来')
  return {
    ...pet,
    greeting: hour.value < 6 ? '夜深了' : hour.value < 12 ? '早上好' : hour.value < 18 ? '下午好' : '晚上好',
    outfit: bag.equipped.value,
    fullness: health.value?.fullness ?? bag.state.value?.fullness ?? Math.min(100, pet.fullness + (feeding?.fullness ?? 0)),
    health: health.value,
    message: showSymptoms.value && health.value.phrase ? health.value.phrase : message,
  }
})

const navigation = [
  { id: 'home', icon: homeIcon, label: '首页' },
  { id: 'records', icon: recordIcon, label: '记录' },
  { id: 'shop', icon: shopIcon, label: '集市' },
  { id: 'profile', icon: userIcon, label: '我的' },
]

const activePage = ref('home')
const campusScreen = ref('')
watch([activePage, campusScreen, log.entries, log.today], () => {
  if (campusScreen.value || ['records', 'shop'].includes(activePage.value)) void circles.refresh()
})
const shopEntry = ref(null)
const shopFlow = ref(null)
const inventoryView = ref(null)

useSystemBack(() => {
  if (helpTopic.value) helpTopic.value = ''
  else if (shopEntry.value) shopFlow.value ? shopFlow.value.back() : closeShop()
  else if (inventoryTab.value) inventoryView.value ? inventoryView.value.back() : closeBag()
  else if (campusScreen.value) closeCampus()
  else if (showWorkout.value) homePage.value.backFromWorkout()
  else if (activePage.value !== 'home') selectTab({ id: 'home' })
  else return false
  return true
})
let shopLauncher = null
let campusLauncher = null
const activeTabIndex = computed(() => navigation.findIndex(item => item.id === activePage.value))
const pageViewport = ref(null)
const notice = ref('')
watch(notice, (message, _, cleanup) => {
  if (!message) return
  const timer = setTimeout(() => { notice.value = '' }, message.length > 25 ? 5500 : 3000)
  cleanup(() => clearTimeout(timer))
})
const nameEditor = ref(null)
const accountSheet = ref(null)
const savingProfile = ref(false)
const profileError = ref('')
const loggingOut = ref(false)
const homePage = ref(null)
const chatSheet = ref(null)
const historySheet = ref(null)
const mealSheet = ref(null)
const planSheet = ref(null)
provide(chatPlanKey, createPlanSession(props.user.id, log, id => homePage.value?.selectPlan(id)))
const scheduleSheet = ref(null)
const stepSheet = ref(null)
const autoplayKey = `health-buddy.record-autoplay.user.${props.user.id}`
const recordAutoplay = ref(!window.matchMedia('(prefers-reduced-motion: reduce)').matches)
try {
  const saved = localStorage.getItem(autoplayKey)
  if (saved === 'true' || saved === 'false') recordAutoplay.value = saved === 'true'
} catch {
  // 存储不可用时沿用系统动效偏好。
}

function setRecordAutoplay(enabled) {
  recordAutoplay.value = enabled
  try {
    localStorage.setItem(autoplayKey, String(enabled))
    return true
  } catch {
    return false
  }
}
const workoutState = ref({ phase: 'idle', type: 'walk' })
const showWorkout = computed(() => ['active', 'paused'].includes(workoutState.value.phase))
const scheduledPose = computed(() => pet.followSchedule && workoutState.value.phase === 'idle'
  ? schedule.petAppearance.value
  : null)
const showSymptoms = computed(() => !!health.value && scheduledPose.value?.pose !== 'sleeping'
  && (health.value.pose === 'tummy' || scheduledPose.value?.pose !== 'dining'))
const petAnimation = computed(() => {
  if (workoutState.value.phase === 'paused') return 'workout-paused'
  if (workoutState.value.phase === 'active') {
    return workoutState.value.type === 'run' ? 'running' : 'walking'
  }
  if (showSymptoms.value && health.value.pose !== 'awake') return health.value.pose
  if (scheduledPose.value) return scheduledPose.value.pose
  if (pet.species !== 'GOOSE') return props.petAnimationState
  if (props.petAnimationState === 'idle' && timeOfDay.value === 'night') return 'sleeping'
  if (looking.value && ['awake', 'idle'].includes(props.petAnimationState)) return 'looking'
  return props.petAnimationState === 'idle' ? 'awake' : props.petAnimationState
})

function resetPageScroll() {
  if (pageViewport.value) pageViewport.value.scrollTop = 0
}

function updateWorkoutState(state) {
  const wasShowingWorkout = showWorkout.value
  workoutState.value = state
  if (wasShowingWorkout !== showWorkout.value) nextTick(resetPageScroll)
}

function finishWorkout({ route, ...summary }) {
  emit('workout-finished', summary)
  notice.value = ''
  nextTick(() => historySheet.value.openSummary({ ...summary, route }))
}

function editNames() {
  notice.value = ''
  profileError.value = ''
  nameEditor.value.open({
    userName: userName.value, petName: pet.name, featherColor: pet.featherColor, species: pet.species,
    avatarUrl: props.user.avatarUrl, followSchedule: pet.followSchedule, repeatDaily: pet.repeatDaily,
  })
}

async function saveNames(names) {
  if (savingProfile.value) return
  savingProfile.value = true
  profileError.value = ''
  try {
    const profileChanged = names.userName !== userName.value || names.petName !== pet.name
      || names.avatarUrl !== props.user.avatarUrl || names.avatarFile
    if (profileChanged) {
      await auth.updateProfile({ nickname: names.userName, petName: names.petName, avatarUrl: names.avatarUrl, avatarFile: names.avatarFile })
    }
    pet.name = names.petName
    pet.featherColor = names.featherColor
    pet.followSchedule = names.followSchedule
    pet.repeatDaily = names.repeatDaily
    nameEditor.value?.close()
    try {
      localStorage.setItem(petStorageKey, JSON.stringify({
        name: pet.name, featherColor: pet.featherColor, followSchedule: pet.followSchedule, repeatDaily: pet.repeatDaily,
      }))
      notice.value = '资料已保存，宠物设置已更新'
    } catch {
      notice.value = '资料已保存，浏览器未能记住本次宠物偏好'
    }
  } catch (failure) {
    profileError.value = failure.message
  } finally {
    savingProfile.value = false
  }
}

async function logout() {
  if (loggingOut.value) return
  loggingOut.value = true
  notice.value = ''
  try {
    await auth.logout()
  } catch (failure) {
    notice.value = failure.message
  } finally {
    loggingOut.value = false
  }
}

function selectTab(item) {
  notice.value = ''
  if (item.id === 'shop') refreshBag()
  if (item.id === 'shop' || item.id === 'profile') void shop.refresh()
  if (activePage.value !== item.id) {
    activePage.value = item.id
    nextTick(resetPageScroll)
  }
}

function openShop(screen, filter) {
  notice.value = ''
  shopLauncher = document.activeElement
  shopEntry.value = { screen, filter }
}

function closeShop() {
  const launcher = shopLauncher
  shopLauncher = null
  shopEntry.value = null
  nextTick(() => launcher?.focus({ preventScroll: true }))
}

function browseShop() {
  shopLauncher = null
  shopEntry.value = null
  selectTab({ id: 'shop' })
  nextTick(() => {
    const heading = document.getElementById('physical-goods-title')
    heading?.focus({ preventScroll: true })
    heading?.scrollIntoView({ block: 'start' })
  })
}

function showCampusScreen(screen) {
  notice.value = ''
  campusScreen.value = screen
}

function startCircleWorkout(type) {
  campusLauncher = null
  closeCampus()
  selectTab({ id: 'home' })
  homePage.value.openWorkout(type)
}

function closeCampus() {
  campusScreen.value = ''
  notice.value = ''
  nextTick(() => {
    campusLauncher?.focus({ preventScroll: true })
    campusLauncher = null
  })
}

function showHealthNotice(message) {
  notice.value = message
}

function openGrowth(view) {
  growthSheet.value.open(view)
  void refreshGrowth()
}
const healthActions = {
  inventory: () => openBag(),
  outfit: () => openBag('outfit'),
  'pet-health': () => { careTab.value = 'health' },
  'pet-fullness': () => { careTab.value = 'fullness' },
  'pet-preview': () => { careTab.value = 'preview' },
  'pet-pat': () => care?.act('pat'),
  privacy: view => stepSheet.value.open(view ?? 'privacy'),
  'step-history': () => stepSheet.value.open('history'),
  growth: () => openGrowth('progress'),
  'growth-diary': () => openGrowth('diary'),
  history: filter => historySheet.value.openHistory(filter),
  'manage-records': () => historySheet.value.openHistory(),
  food: () => mealSheet.value.open(),
  'review-meal': () => mealSheet.value.openReview(),
  'create-plan': () => planSheet.value.openForm('large'),
  'plan-survey': anchor => planSheet.value.openSurvey(anchor),
  'review-ai-plan': request => {
    if (request.savedId) planSheet.value.openSaved(request.savedId)
    else if (request.manage) planSheet.value.openManager(request.manage)
    else if (request.bridge) planSheet.value.openDraft(request.draft, request.bridge)
    else planSheet.value.openDraft(request)
  },
  'manage-plans': () => planSheet.value.openManager(),
  'add-today-plan': () => planSheet.value.openForm('today'),
  'edit-plan': plan => planSheet.value.openForm('edit', plan),
  'pet-chat': () => chatSheet.value.show(),
}

const orderFilters = {
  orders: 'all',
  'orders-pending-payment': 'PENDING_PAYMENT',
  'orders-pending-shipment': 'PENDING_SHIPMENT',
  'orders-pending-receipt': 'SHIPPED',
  'orders-completed': 'COMPLETED',
}

function openAction(action, label, payload) {
  emit('action', action)
  if (action === 'logout') {
    logout()
    return
  }
  if (action === 'account') {
    accountSheet.value.open()
    return
  }
  if (action === 'schedule' || action === 'smart-schedule') {
    notice.value = ''
    scheduleSheet.value.open(action === 'smart-schedule')
    return
  }
  if (Object.hasOwn(orderFilters, action)) {
    openShop('orders', orderFilters[action])
    return
  }
  if (action === 'campus-circle') {
    campusLauncher = document.activeElement
    showCampusScreen(payload === 'house' ? 'house' : 'overview')
    return
  }
  if (action === 'exercise') {
    notice.value = ''
    homePage.value.openWorkout(payload)
    return
  }
  if (healthActions[action]) {
    notice.value = ''
    healthActions[action](payload)
    return
  }
  notice.value = `${label}暂未开放`
}
</script>

<template>
  <main class="buddy" :data-page="activePage" :data-theme="theme.current.value.id"
    :class="{ 'full-page': campusScreen || showWorkout, 'campus-overview-open': campusScreen === 'overview' }" lang="zh-CN">
    <div ref="pageViewport" class="page-viewport" role="region" aria-label="页面内容" tabindex="0" :inert="Boolean(campusScreen || shopEntry || inventoryTab)">
      <HomePage
        v-show="activePage === 'home'"
        ref="homePage"
        :pet="homePet"
        :user-name="userName"
        :avatar-url="user.avatarUrl"
        :coins="wallet.available"
        :pet-animation-state="petAnimation"
        :scheduled-exercise="scheduledPose?.workout ? scheduledPose : null"
        :workouts="schedule.workouts.value"
        :next-meal-window="schedule.nextMealWindow.value"
        :show-workout="showWorkout"
        @edit="editNames"
        @interact="notice = ''"
        @action="openAction"
        @workout-state-change="updateWorkoutState"
        @workout-finished="finishWorkout"
      >
        <template v-if="$slots.pet" #pet="slotProps">
          <slot name="pet" v-bind="slotProps" />
        </template>
      </HomePage>

      <RecordView
        v-show="activePage === 'records'"
        :autoplay="recordAutoplay"
        :diary="diary"
        :growth-error="growthError"
        @retry-growth="refreshGrowth()"
        :pet-name="pet.name"
        @action="openAction"
      >
        <template v-if="$slots['record-pet-avatar']" #pet-avatar>
          <slot name="record-pet-avatar" />
        </template>
      </RecordView>

      <MarketView
        v-show="activePage === 'shop'"
        :coins="wallet.available"
        :shop="shop"
        @inventory="openBag('all', $event)"
        @campus="target => openAction('campus-circle', '伙伴圈', target)"
        @orders="openAction('orders', '我的订单')"
        @cart="openShop('cart')"
      />

      <MyView
        v-show="activePage === 'profile'"
        :user-name="userName"
        :avatar-url="user.avatarUrl"
        :pet="pet"
        :wallet="wallet"
        :logging-out="loggingOut"
        :previewing="previewGrowth !== null"
        @preview-growth="previewGrowth = $event"
        @edit="editNames"
        @action="openAction"
      />
    </div>

    <nav
      v-if="!showWorkout"
      class="bottom-nav"
      :inert="Boolean(campusScreen || shopEntry || inventoryTab)"
      aria-label="主导航"
      :style="{ '--nav-index': activeTabIndex, '--nav-count': navigation.length }"
    >
      <button
        v-for="item in navigation"
        :key="item.id"
        type="button"
        :aria-current="item.id === activePage ? 'page' : undefined"
        @click="selectTab(item)"
      >
        <img :src="item.icon" alt="" />
        {{ item.label }}
      </button>
    </nav>

    <Transition name="campus-overlay" @before-leave="element => { element.inert = true }">
      <div v-if="campusScreen" class="campus-overlay">
        <PartyView :schedule="schedule" :initial="campusScreen" @back="closeCampus" @workout="startCircleWorkout" />
      </div>
    </Transition>

    <Transition name="campus-overlay" @before-leave="element => { element.inert = true }">
      <div v-if="inventoryTab" class="campus-overlay">
        <InventoryView ref="inventoryView" :focus-code="inventoryFocus" :initial="inventoryTab" :pet="pet" @back="closeBag" @market="browseVirtual" />
      </div>
    </Transition>
    <ShopFlow v-if="shopEntry" ref="shopFlow" :entry="shopEntry" :shop="shop" @exit="closeShop" @browse="browseShop" />
    <NameEditor ref="nameEditor" :busy="savingProfile" :error="profileError" @save="saveNames" />
    <AccountSheet ref="accountSheet" :user="user" :busy="loggingOut" @edit="editNames" @logout="logout" />
    <GrowthSheet ref="growthSheet" :pet="pet" :diary="diary" :failed="growthError" :previewing="previewGrowth !== null" @retry="refreshGrowth()" />
    <RecordHistorySheet ref="historySheet" @settled="refreshGrowth" @notice="showHealthNotice" />
    <PetChatSheet
      ref="chatSheet"
      :pet-name="pet.name"
      :chat-api="chatApi"
      :back-label="activePage === 'home' ? '返回首页' : '返回记录页'"
      @review-plan="draft => openAction('review-ai-plan', '查看计划草稿', draft)"
    />
    <MealReviewSheet ref="mealSheet" @inventory="openBag('food')" :pet-name="pet.name" :recognize-meal="props.recognizeMeal ?? recognizePhoto" @notice="showHealthNotice" />
    <PlanSheet ref="planSheet" @saved="id => homePage.selectPlan(id)" @notice="showHealthNotice" />
    <PetHealthSheet v-if="care && careTab" :initial="careTab" :pet="pet" :schedule="schedule"
      @closed="careTab = ''" @meal="mode => mealSheet.open(mode)" />
    <ScheduleSheet ref="scheduleSheet" :request="accountRequest" :schedule="schedule" :repeat-daily="pet.repeatDaily" :sleep-enabled="!!care" />
    <StepSheet ref="stepSheet" :autoplay="recordAutoplay" :set-autoplay="setRecordAutoplay" />
    <HelpCenter v-if="helpTopic" :topic="helpTopic" @closed="helpTopic = ''" />

    <div class="notice-area" role="status">
      <Transition name="toast"><button v-if="notice" type="button" class="notice" @click="notice = ''">{{ notice }} <span aria-label="关闭">×</span></button></Transition>
    </div>
  </main>
</template>

<style src="./themes.css"></style>
<style scoped>
:global(:root) {
  color-scheme: light;
  background: #e7ebe4;
}

:global(#app) {
  display: block;
  width: 100%;
  border: 0;
  text-align: left;
}

.buddy {
  --page-inset: 15px;
  position: relative;
  isolation: isolate;
  display: flex;
  flex-direction: column;
  width: min(100%, 440px);
  overflow: clip;
  height: 100vh;
  height: 100dvh;
  margin-inline: auto;
  container: buddy / inline-size;
  background: var(--paper);
  color: var(--ink);
  font: 15px/1.45 'PingFang SC', 'Microsoft YaHei', 'Noto Sans CJK SC', sans-serif;
  letter-spacing: normal;
  box-shadow: 0 0 44px #26392216;
}

.record-page, .pet-chat {
  --record-card: #fcfcfa;
  --record-tint: var(--theme-tint, #e8efdf);
  --record-green: var(--deep-leaf);
  --record-border: var(--theme-line, #dce3d6);
  --record-shadow: 0 4px 12px #29352613;
}

.buddy[data-page="home"]::before,
.buddy[data-page="shop"]::before {
  position: absolute;
  inset: 0 0 auto;
  height: env(safe-area-inset-top);
  background: var(--sage);
  pointer-events: none;
  content: '';
}

.page-viewport {
  isolation: isolate;
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-height: 0;
  /* Reserve the status bar outside the scrolling content, even at the end of a page. */
  margin: env(safe-area-inset-top) env(safe-area-inset-right) 0 env(safe-area-inset-left);
  overflow-x: hidden;
  overflow-y: auto;
  overscroll-behavior-y: none;
  scroll-padding-block: 60px 20px;
  scrollbar-width: none;
}

.buddy[data-page="shop"] .page-viewport {
  /* Keep the destination of “去逛逛” below the illustrated market header. */
  scroll-padding-top: calc(100cqi * 266 / 914 + 8px);
}

.campus-overlay {
  position: absolute;
  z-index: 3;
  inset: 0;
  overflow: hidden;
  background: var(--paper);
}

.campus-overlay-enter-active,
.campus-overlay-leave-active {
  transition: transform 260ms cubic-bezier(.22, .8, .25, 1), opacity 240ms ease-out;
}

.campus-overlay-enter-from,
.campus-overlay-leave-to { transform: translateX(18%); opacity: 0; }

.page-viewport::-webkit-scrollbar {
  display: none;
}

.page-viewport > * {
  flex: 1 0 auto;
  min-width: 0;
}

.buddy:not([data-page="home"]) .page-viewport {
  padding-bottom: 22px;
}

.page-viewport :deep(.page-title-bar) {
  position: sticky;
  top: 0;
  z-index: 5;
  flex: none;
}

.page-viewport :deep(.plain-title) {
  padding: max(8px, calc(22px - env(safe-area-inset-top))) calc(var(--page-inset) + 4px) 8px;
  background: var(--paper);
}

.page-viewport :deep(.page-title-bar::after) {
  content: '';
  position: absolute;
  inset: 100% 0 auto;
  height: 8px;
  pointer-events: none;
  background: linear-gradient(var(--bar-edge, var(--paper)), transparent);
}

.page-viewport:focus-visible {
  outline: 2px solid var(--deep-leaf);
  outline-offset: -2px;
}

.buddy :deep(*),
.buddy :deep(*)::before,
.buddy :deep(*)::after { box-sizing: border-box; }
:where(.buddy) :deep(:where(button, input)) { font: inherit; }
:where(.buddy) :deep(:where(button)) { border: 0; color: inherit; cursor: pointer; }
.buddy :deep(button:focus-visible), .buddy :deep(input:focus-visible) { outline: 2px solid var(--deep-leaf); outline-offset: 3px; }
.buddy :deep(:where(.icon-button)) { display: grid; place-items: center; width: 44px; height: 44px; flex: none; padding: 0; border-radius: 12px; background: transparent; }

.bottom-nav {
  --nav-gap: 4px;
  --nav-padding: 6px;
  position: relative;
  isolation: isolate;
  display: grid;
  flex: none;
  grid-template-columns: repeat(var(--nav-count), minmax(0, 1fr));
  gap: var(--nav-gap);
  margin: 0 var(--page-inset) max(12px, env(safe-area-inset-bottom));
  padding: var(--nav-padding);
  border: 1px solid white;
  border-radius: 26px;
  background: #fcfcfa;
  box-shadow: 0 5px 14px #242d201a;
}
.bottom-nav::after {
  position: absolute;
  inset-inline: calc(-1 * var(--page-inset) - 1px);
  bottom: calc(100% + 1px);
  height: 24px;
  background: linear-gradient(to bottom, transparent, var(--paper) 88%);
  pointer-events: none;
  content: '';
}
.bottom-nav::before {
  position: absolute;
  z-index: -1;
  inset-block: var(--nav-padding);
  inset-inline-start: var(--nav-padding);
  width: calc((100% - 2 * var(--nav-padding) + var(--nav-gap)) / var(--nav-count) - var(--nav-gap));
  border-radius: 17px;
  background: var(--theme-tint, #e6efdc);
  pointer-events: none;
  transform: translateX(calc(var(--nav-index) * (100% + var(--nav-gap))));
  transition: transform 280ms cubic-bezier(.22, .8, .25, 1);
  content: '';
}
.bottom-nav button { display: grid; place-items: center; gap: 2px; min-height: 48px; padding: 3px; border-radius: 17px; background: transparent; font-size: 12px; }
.bottom-nav img { display: block; width: 21px; height: 21px; object-fit: contain; }
.bottom-nav button[aria-current] { color: var(--theme-active, #4b7335); font-weight: 800; }

@media (prefers-reduced-motion: reduce) {
  .bottom-nav::before,
  .campus-overlay-enter-active,
  .campus-overlay-leave-active { transition: none; }
}
.notice-area { position: fixed; z-index: 4; bottom: calc(88px + env(safe-area-inset-bottom)); left: 50%; width: max-content; max-width: min(92vw, 398px); transform: translateX(-50%); }
.full-page .notice-area { bottom: max(12px, env(safe-area-inset-bottom)); }
.campus-overview-open .notice-area { bottom: calc(84px + env(safe-area-inset-bottom)); }
.toast-enter-active, .toast-leave-active { transition: opacity .18s, transform .18s; }
.toast-enter-from, .toast-leave-to { opacity: 0; transform: translateY(6px); }
@media (prefers-reduced-motion: reduce) { .toast-enter-active, .toast-leave-active { transition: none; } }
.notice-area .notice { min-height: 44px; overflow-wrap: anywhere; padding: 8px 14px; border-radius: 999px; color: white; background: var(--theme-ink, #354632); box-shadow: 0 4px 12px #26392230; font-size: 13px; }
.notice span { margin-left: 6px; }

.buddy :deep(.editor) { width: min(340px, calc(100vw - 32px)); max-height: calc(100svh - 32px); padding: 20px; border: 1px solid var(--theme-line, #dbe4d6); border-radius: 20px; color: var(--ink); background: var(--paper); box-shadow: 0 12px 40px #22391e2b; }
.buddy :deep(.editor::backdrop) { background: #202b1d61; }
.buddy :deep(.editor h2) { margin: 0; color: var(--ink); font: inherit; font-size: 19px; font-weight: 800; }

@media (max-width: 350px) {
  .buddy { --page-inset: 10px; }
}
</style>
