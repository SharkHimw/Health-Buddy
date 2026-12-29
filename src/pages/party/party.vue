<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import CampusBack from './components/CampusBack.vue'
import CircleDetails from './components/CircleDetails.vue'
import CircleSheet from './components/CircleSheet.vue'
import track from '../../assets/images/background2.png'
import PetImage from '../../components/shared/PetImage.vue'
import { useCircles } from '../../data/campusCircle.js'

const props = defineProps({ initial: String, schedule: Object })
const emit = defineEmits(['back', 'workout'])
const { state, current, goal, error, loading, busy, refresh, unread, change } = useCircles()
const sheet = ref(null)
const tabs = { feed: '动态', events: '约运动', members: '成员', house: '小屋' }
const tab = ref(props.initial === 'house' ? 'house' : 'feed')
const me = computed(() => current.value?.members.find(m => m.id === current.value.me))
const root = ref(null)
const message = ref('')
let timeout, poll

function tell(text) {
  clearTimeout(timeout)
  message.value = text
  timeout = setTimeout(() => { message.value = '' }, 3700)
}
watch(tab, () => { message.value = '' }, { flush: 'sync' })
function open(kind, data) {
  message.value = ''
  sheet.value.open(kind, data)
}
async function act(path, method, body, success) {
  try {
    await change('/' + current.value.id + path, method, body)
    if (error.value) tell('操作已提交，请刷新查看结果')
    else if (success) tell(success)
  } catch (e) { tell(e.message) }
}
function reload() {
  if (!document.hidden && !loading.value && !root.value?.querySelector('dialog[open]')) void refresh()
}
function escape(e) {
  if (e.key === 'Escape' && !root.value?.querySelector('dialog[open]')) emit('back')
}
onMounted(() => {
  root.value.querySelector('h1')?.focus({ preventScroll:true })
  window.addEventListener('keydown', escape)
  document.addEventListener('visibilitychange', reload)
  poll = setInterval(reload, 30000)
})
onUnmounted(() => {
  window.removeEventListener('keydown', escape)
  document.removeEventListener('visibilitychange', reload)
  clearTimeout(timeout)
  clearInterval(poll)
})
watch(() => current.value?.id, (id, before) => {
  if (before && before !== id) tab.value = 'feed'
  root.value?.querySelector('.pc-scroll')?.scrollTo(0, 0)
})
</script>

<template>
  <div ref="root" class="partners">
    <header class="pc-bar">
      <CampusBack label="上一页" @back="emit('back')" />
      <h1 tabindex="-1" data-campus-heading>伙伴圈</h1>
      <button type="button" class="pc-icon" aria-label="刷新伙伴圈" :disabled="busy || loading" @click="refresh">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 11a8 8 0 1 0-2 6M20 4v7h-7"/></svg>
      </button>
      <button v-if="current" type="button" class="pc-icon" :aria-label="unread ? '消息，有未读' : '消息'" @click="open('inbox')">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 10a7 7 0 0 1 14 0c0 5 2 5 2 7H3c0-2 2-2 2-7ZM10 20q2 3 4 0"/></svg>
        <i v-if="unread" class="pc-dot"></i>
      </button>
      <button v-if="current" type="button" class="pc-icon" aria-label="切换或添加圈子" @click="open('switch')">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 7h16l-4-4M20 17H4l4 4"/></svg>
      </button>
    </header>

    <div class="pc-scroll">
      <p v-if="error" role="alert" class="pc-error">{{ error }} <button type="button" @click="refresh">重试</button></p>
      <div v-if="!state" class="pc-loading" role="status">
        <PetImage pose="waiting" alt="" />
        {{ error ? '连接后再来看看伙伴们吧' : '正在找伙伴…' }}
      </div>
      <template v-else-if="!current">
        <div class="pc-land empty">
          <h2>一起走，走得更远</h2>
          <p>约一次散步，把每天的坚持攒成一座小屋。</p>
          <img :src="track" class="pc-track" alt="" />
          <PetImage class="pc-goose" pose="runinschool" alt="" />
          <PetImage class="pc-friend" pose="awake" species="RABBIT" alt="" />
        </div>
        <section class="pc-paper pc-start">
          <h2>和谁一起运动？</h2>
          <button v-for="item in [['家庭','全家饭后散步',7],['好友','好友运动搭子',5],['校园','班级运动接力',40],['职场','午休散步队',10]]"
            :key="item[0]" class="pc-row pc-example" type="button" @click="open('create',item)">
            <span class="pc-mark">{{ item[0] }}</span><b>{{ item[1] }}</b><small>每周 {{ item[2] }} 人次</small><span aria-hidden="true">›</span>
          </button>
        </section>
        <button type="button" class="pc-link wide" @click="open('discover')">发现正在招募的兴趣圈和公益圈 ›</button>
      </template>

      <template v-else>
        <div class="pc-row pc-tools">
          <button class="pc-name" type="button" :aria-label="'切换圈子，当前' + current.settings.name" @click="open('switch')">
            <span>{{ current.settings.name }}</span><i aria-hidden="true"></i>
          </button>
          <button type="button" v-if="current.invite" @click="open('invite')">邀请</button>
          <button type="button" @click="open('settings')">设置</button>
        </div>
        <section class="pc-land">
          <div class="pc-title">本周{{ goal.unit === '人次' ? '运动' : '里程' }}接力</div>
          <div class="pc-total"><strong>{{ goal.value }}</strong> / {{ goal.goal }} {{ goal.unit }}</div>
          <p>{{ goal.remaining ? '还差 ' + goal.remaining + ' ' + goal.unit : '达标啦！本周接力成功' }}</p>
          <img :src="track" class="pc-track" alt="" />
          <PetImage class="pc-goose" pose="runinschool" alt="" />
        </section>
        <div class="pc-paper pc-stat">
          <progress aria-label="本周接力进度" :max="goal.goal" :value="Math.min(goal.value, goal.goal)" />
          <div class="pc-row">
            <div><b>{{ current.mine }}</b> 次<small>我的贡献</small></div>
            <div><b>{{ current.km }}</b> 公里<small>共同里程</small></div>
            <div><b>{{ current.active }}</b> 人<small>本周打卡</small></div>
          </div>
          <button v-if="goal.unit === '公里' && !current.privacy.km" class="pc-link wide" type="button" @click="open('settings')">分享里程后可参与里程接力 ›</button>
        </div>
        <nav class="pc-tabs" aria-label="圈子内容">
          <button type="button" v-for="(name, key) in tabs" :key="key" :aria-pressed="key === tab" @click="tab = key">{{ name }}</button>
        </nav>
        <CircleDetails :key="current.id" :tab="tab" :schedule="schedule" :me="me"
          @open="open" @workout="emit('workout', $event)" @act="act" @tell="tell" @tab="tab = $event" />
      </template>
    </div>
    <footer v-if="state && !current" class="pc-footer">
      <button type="button" class="pc-btn" @click="open('join')">邀请码加入</button>
      <button type="button" class="pc-btn main" @click="open('create')">创建圈子</button>
    </footer>
    <div v-if="message" class="pc-toast" role="status">{{ message }}</div>
    <CircleSheet ref="sheet" @workout="emit('workout', $event)" @tell="tell" @tab="tab = $event" />
  </div>
</template>

<style src="./partners.css"></style>
