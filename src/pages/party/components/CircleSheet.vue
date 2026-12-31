<script setup>
import { computed, nextTick, reactive, ref } from 'vue'
import OptionPicker from '../../../components/shared/pickers/OptionPicker.vue'
import TimeField from '../../../components/shared/pickers/TimeField.vue'
import DateField from '../../../components/shared/pickers/DateField.vue'
import HealthSheet from '../../../components/shared/HealthSheet.vue'
import PetImage from '../../../components/shared/PetImage.vue'
import { kinds, useCircles } from '../../../data/campusCircle.js'
import { shiftDay } from '../../../data/healthLog.js'

const { current: circle, state, busy, change, discover, error } = useCircles()
const emit = defineEmits(['tell', 'tab', 'workout'])
const sheet = ref(null)
const page = ref('')
const parents = ref([])
const baseline = ref('')
const issue = ref('')
const value = ref(null)
const code = ref('')
const edit = reactive({})
const privacy = reactive({})
const meeting = reactive({})
const search = ref('')
const results = ref([])
const searching = ref(false)
const copied = ref(false)
const titles = {
  workout: '我也去运动', create: '创建圈子', join: '邀请码加入', switch: '我的圈子', settings: '圈子设置',
  edit: '编辑圈子', invite: '邀请伙伴', inbox: '圈内消息', discover: '发现圈子',
  profile: '伙伴名片', event: '发起活动', cancel: '取消确认', remove: '移除伙伴',
  transfer: '转让圈主', dissolve: '解散圈子', leave: '退出圈子', rotate: '更换邀请码',
}
const currentPerson = computed(() => circle.value?.members.find(m => m.id === value.value))
const listedAllowed = computed(() => ['兴趣','公益'].includes(edit.kind))
const otherUnread = computed(() => state.value?.groups.some(g => g.id !== circle.value?.id && g.unread))
const confirmation = computed(() => {
  const person = currentPerson.value?.name
  const event = value.value
  return {
    remove: '移除' + person + '后，该伙伴的贡献将从圈子中移除，原邀请码也会失效。',
    transfer: '确认把圈子交给' + person + '管理？你将变为普通成员，邀请码会更新。',
    leave: '退出后，你的贡献、报名、互动和发起的活动将从圈中移除。个人运动记录会保留。',
    dissolve: '解散后所有成员都将退出，圈内活动和互动将永久删除。个人运动记录会保留。',
    rotate: '更换后旧码立刻失效，已加入的伙伴不受影响。',
    cancel: (event?.host === circle.value?.me ? '确认取消这次活动？所有报名将一起取消。' : '确定取消报名吗？') + '已添加的个人时间表需另行调整。',
  }[page.value]
})
const submitLabel = computed(() => ({
  create: '创建圈子', edit: '保存修改', join: '加入圈子', settings: '保存分享设置', event: '发起并报名',
  cancel: value.value?.host === circle.value?.me ? '确认取消活动' : '确认取消报名',
  remove: '确认移除', transfer: '确认转让', leave: '确认退出', dissolve: '确认解散', rotate: '更换邀请码',
}[page.value]))
let queryVersion = 0

async function find() {
  const v = ++queryVersion
  issue.value = ''
  searching.value = true
  try {
    const list = await discover(search.value)
    if (v === queryVersion) results.value = list
  } catch (e) {
    if (v === queryVersion) issue.value = e.message
  } finally {
    if (v === queryVersion) searching.value = false
  }
}

function snapshot() {
  const fields = { join: code.value, edit, create: edit, event: meeting, settings: privacy }
  return JSON.stringify(fields[page.value])
}

const confirmExit = computed(() => snapshot() !== baseline.value
  ? { title: '放弃未保存的修改？', message: '离开后，刚才填写的内容不会保存。' } : null)

function open(kind, data) {
  parents.value = []
  show(kind, data)
}

function navigate(kind, data) {
  parents.value.push({ page: page.value, value: value.value, baseline: baseline.value, offset: sheet.value.scrollTop() })
  show(kind, data)
}

function back() {
  const parent = parents.value.pop()
  if (!parent) return sheet.value.close()
  ++queryVersion
  page.value = parent.page
  value.value = parent.value
  baseline.value = parent.baseline
  issue.value = ''
  if (page.value === 'discover' && searching.value) void find()
  sheet.value.focusTitle(parent.offset)
}

function show(kind, data) {
  ++queryVersion
  page.value = kind
  issue.value = ''
  copied.value = false
  value.value = data
  if (kind === 'discover') {
    search.value = ''
    results.value = []
    void find()
  }
  if (kind === 'create') Object.assign(edit, {
    name: data?.[1] || '', kind: data?.[0] || '好友', intro: '', listed: false,
    goal: data?.[2] ?? 7, metric: 'days',
  })
  if (kind === 'edit') Object.assign(edit, circle.value.settings)
  if (kind === 'join') code.value = ''
  if (kind === 'settings') Object.assign(privacy, circle.value.privacy)
  if (kind === 'event') {
    const now = new Date(Date.now() + 8 * 3600000)
    const hour = Math.max(7, now.getUTCHours() + 1)
    Object.assign(meeting, {
      day: hour >= 24 ? shiftDay(state.value.today, 1) : state.value.today,
      start: (hour >= 24 ? '08' : String(hour).padStart(2, '0')) + ':00', workout: 'walk', minutes: 20,
    })
  }
  baseline.value = snapshot()
  nextTick(() => sheet.value?.show())
}
defineExpose({ open })

async function send(path, method, body, after) {
  if (busy.value) return
  issue.value = ''
  try {
    await change(path, method, body)
    if (error.value) {
      sheet.value.close()
      emit('tell', '操作已提交，请刷新查看结果')
    } else if (after) after()
  } catch (e) {
    if ([403,404].includes(e.status)) finish(e.message)
    else issue.value = e.message
  }
}
function finish(text) {
  sheet.value.close()
  if (text) emit('tell', text)
}
function setCurrent(group) {
  if (circle.value.id === group.id) return finish()
  send('/' + group.id + '/select', 'PUT', undefined, () => finish('已切换常用圈子'))
}
function submit() {
  if (busy.value) return
  const base = '/' + circle.value?.id
  const member = base + '/members/'
  const event = value.value
  switch (page.value) {
    case 'create':
    case 'edit': {
      const creating = page.value === 'create'
      return send(creating ? '' : base, creating ? 'POST' : 'PUT',
        { ...edit, listed: listedAllowed.value && edit.listed }, () => {
          if (creating) open('invite')
          else if (parents.value.length) back()
          else finish('圈子已更新')
        })
    }
    case 'join': return send('/join', 'POST', { code: code.value.trim().toUpperCase() }, () => finish('已加入圈子'))
    case 'settings': return send(base + '/privacy', 'PUT', privacy, () => finish('分享设置已保存'))
    case 'event': return send(base + '/events', 'POST', meeting, () => { emit('tab', 'events'); finish('已发起活动并自动报名') })
    case 'cancel': return send(base + '/events/' + event.id, 'PUT', { on: false }, () => finish('已取消'))
    case 'remove': return send(member + value.value, 'DELETE', undefined, () => finish('已移除伙伴并更换邀请码'))
    case 'transfer': return send(base + '/owner/' + value.value, 'PUT', undefined, () => finish('已转让圈主'))
    case 'leave': return send(member + circle.value.me, 'DELETE', undefined, () => finish('已退出圈子'))
    case 'dissolve': return send(base, 'DELETE', undefined, () => finish('圈子已解散'))
    case 'rotate': return send(base + '/invite', 'POST', undefined, () => { copied.value = false; back() })
  }
}
function startWorkout(type) {
  sheet.value.close()
  emit('workout', type)
}
function review(request, on) {
  send('/' + circle.value.id + '/requests/' + request.id, 'POST', { on })
}
function pat(person) {
  send('/' + circle.value.id + '/members/' + person.id + '/pat', 'PUT', { on: !person.patted })
}
async function copyInvite() {
  try {
    await navigator.clipboard.writeText(circle.value.invite)
    copied.value = true
  } catch { issue.value = '请长按上方邀请码，选中后复制' }
}
</script>

<template>
  <HealthSheet ref="sheet" class="pc-sheet" :title="titles[page] || '伙伴圈'" :busy="busy" :dismissible="!confirmation"
    :can-go-back="!!parents.length" :confirm-exit="confirmExit" @back="back"
    @closed="page = ''; ++queryVersion">
    <form id="pc-form" class="pc-form" :inert="busy" @submit.prevent="submit">
      <template v-if="page === 'create' || page === 'edit'">
        <label>圈子名称<input v-model.trim="edit.name" required maxlength="24" placeholder="例如，晚风散步队" /></label>
        <div role="group" aria-label="圈子类型">
          <b>圈子类型</b>
          <div class="pc-choice">
            <button type="button" v-for="item in kinds" :key="item" :aria-pressed="item === edit.kind" @click="edit.kind = item">{{ item }}圈</button>
          </div>
        </div>
        <label>简介（选填）<input v-model.trim="edit.intro" maxlength="80" placeholder="说说大家想一起做什么" /></label>
        <div class="pc-pair">
          <label>每周目标<input v-model.number="edit.goal" required type="number" min="1" max="9999" step="1" inputmode="numeric" /></label>
          <OptionPicker v-model="edit.metric" label="计量方式"
            :options="[{ value: 'days', label: '运动人次' }, { value: 'km', label: '共同里程（公里）' }]" />
        </div>
        <small>{{ edit.metric === 'days' ? '按北京时间，入圈后步行和跑步每天累计满 5 分钟记 1 人次。' : '仅累计开启里程分享的伙伴的距离，请在圈子设置中开启。' }}周一重新计数。</small>
        <label v-if="listedAllowed" class="pc-check"><input type="checkbox" v-model="edit.listed" />公开招募，入圈须经圈主审核</label>
        <small v-if="listedAllowed && edit.listed">圈名、简介和人数将对所有用户展示，请勿填写联系方式。关闭招募会清空待审核申请。</small>
        <small v-else>仅凭邀请码加入。圈内可见昵称、宠物和集体进度，个人打卡和里程默认不分享。</small>
      </template>
      <template v-else-if="page === 'join'">
        <label>圈子邀请码<input v-model.trim="code" autocapitalize="characters" autocomplete="off" maxlength="10" required placeholder="输入 10 位邀请码" /></label>
        <small>加入后，圈内可见你的昵称和宠物。入圈后的运动会计入集体人次，个人打卡和里程默认不分享。</small>
        <button type="button" class="pc-link" @click="navigate('discover')">没有邀请码？发现公开招募的圈子 ›</button>
      </template>
      <template v-else-if="page === 'discover'">
        <div class="pc-row">
          <input class="pc-grow" v-model="search" type="search" maxlength="24" placeholder="搜索公开圈名" aria-label="搜索公开圈名" @keydown.enter.prevent="find" />
          <button type="button" class="pc-link" @click="find">搜索</button>
        </div>
        <small>申请会将昵称发给圈主。通过后成员可见昵称和宠物，运动计入集体人次，个人打卡和里程默认不分享。</small>
        <p v-if="searching">正在搜索…</p>
        <p v-else-if="!results.length && !issue">暂时没有匹配的公开圈子</p>
        <div v-for="group in results" :key="group.id" class="pc-row pc-between">
          <div class="pc-grow"><b>{{ group.name }}</b><small>{{ group.kind }}圈 · {{ group.count }} 人 {{ group.intro }}</small></div>
          <button type="button" class="pc-link" :disabled="busy" @click="send('/' + group.id + '/application','PUT',{on: !group.pending},find)">{{ group.pending ? '撤回申请' : '申请加入' }}</button>
        </div>
        <button class="pc-btn" type="button" @click="navigate('create')">创建自己的圈子</button>
      </template>
      <template v-else-if="page === 'switch'">
        <small>选中的常用圈子会同步展示在记录页和集市。</small>
        <button v-for="group in state.groups" :key="group.id" type="button" class="pc-row pc-switch" :disabled="busy"
          :aria-pressed="group.id === circle.id" @click="setCurrent(group)">
          <b class="pc-grow">{{ group.name }}</b><span v-if="group.unread" class="pc-dot"></span>
          <span>{{ group.id === circle.id ? '当前' : group.kind + '圈' }}</span>
        </button>
        <div class="pc-row">
          <button type="button" class="pc-btn" @click="navigate('join')">邀请码加入</button>
          <button type="button" class="pc-btn main" @click="navigate('create')">创建圈子</button>
        </div>
        <button type="button" class="pc-link" @click="navigate('discover')">发现圈子 ›</button>
      </template>
      <template v-else-if="page === 'invite' && circle?.invite">
        <b>{{ circle.settings.name }}</b>
        <div class="pc-code">{{ circle.invite }}</div>
        <small>请只发给信任的伙伴。对方打开「伙伴圈」，选「邀请码加入」即可直接进入。已有圈子时先点右上角切换按钮。</small>
        <button type="button" class="pc-btn main" @click="copyInvite">{{ copied ? '已复制邀请码' : '复制邀请码' }}</button>
        <button type="button" class="pc-link" @click="navigate('rotate')">更换邀请码</button>
      </template>
      <template v-else-if="page === 'settings' && circle">
        <div class="pc-row pc-between"><b class="pc-grow">{{ circle.settings.name }}</b>
          <button type="button" v-if="circle.invite" class="pc-link" @click="navigate('edit')">编辑圈子 ›</button>
        </div>
        <p>{{ circle.settings.kind }}圈 · {{ circle.members.length }} 人 · {{ circle.settings.listed ? '公开招募' : '仅限邀请' }}</p>
        <small>按北京时间，入圈后每天步行和跑步累计满 5 分钟算 1 次，周一重新累计。打卡会计入集体进度。</small>
        <label class="pc-check"><input v-model="privacy.days" type="checkbox" />在圈内展示本周打卡日期与次数</label>
        <label class="pc-check"><input v-model="privacy.km" type="checkbox" />将我的本周里程计入共同里程</label>
        <small>同时开启两项后，动态会显示每日里程。修改对本周已有记录同样生效。圈内不会展示轨迹、准确运动时间和私人计划。</small>
        <button class="pc-link danger" type="button" @click="navigate(circle.invite ? 'dissolve' : 'leave')">{{ circle.invite ? '解散圈子' : '退出圈子' }}</button>
      </template>
      <template v-else-if="page === 'inbox' && circle">
        <b>{{ circle.settings.name }}</b>
        <button type="button" v-if="otherUnread" class="pc-link" @click="navigate('switch')">其他圈子也有新消息 ›</button>
        <div v-for="request in circle.requests" :key="request.id" class="pc-row">
          <span class="pc-grow">{{ request.name }} 申请入圈</span>
          <button type="button" class="pc-link" :disabled="busy" @click="review(request,false)">拒绝</button>
          <button type="button" class="pc-link" :disabled="busy" @click="review(request,true)">同意</button>
        </div>
        <button v-if="circle.notes.some(n => n.unread)" type="button" class="pc-link" :disabled="busy" @click="send('/'+circle.id+'/read')">全部标为已读</button>
        <p v-if="!circle.notes.length && !circle.requests.length">还没有消息。伙伴给你加油或来摸摸宠物时，会显示在这里。</p>
        <div class="pc-row" v-for="(note,i) in circle.notes" :key="i"><i class="pc-dot" v-if="note.unread"></i>
          <span class="pc-grow">{{ note.name }}{{ note.kind === 'pat' ? ' 摸了摸你的宠物' : ' 给你加油了' }}</span><small>{{ note.day.slice(5) }}</small>
        </div>
      </template>
      <template v-else-if="page === 'profile' && currentPerson">
        <div class="pc-visit">
          <PetImage :outfit="currentPerson.outfit" :species="currentPerson.species || 'GOOSE'" :stage="currentPerson.level >= 13 ? 'adult' : currentPerson.level >= 4 ? 'youth' : 'baby'" :pose="currentPerson.patted ? 'playing' : 'awake'" alt="" />
          <h3>{{ currentPerson.name }}{{ currentPerson.pet ? ' 的 ' + currentPerson.pet : '' }}</h3>
          <small v-if="currentPerson.pet">宠物等级 Lv.{{ currentPerson.level }}</small>
        </div>
        <template v-if="circle.me !== currentPerson.id">
          <button v-if="currentPerson.pet" type="button" :disabled="busy" class="pc-btn main" :aria-pressed="currentPerson.patted" @click="pat(currentPerson)">{{ currentPerson.patted ? '今天摸过啦 · 撤回' : '摸摸它' }}</button>
          <div v-if="circle.invite" class="pc-row pc-between">
            <button class="pc-link" type="button" @click="navigate('transfer',currentPerson.id)">转让圈主</button>
            <button class="pc-link danger" type="button" @click="navigate('remove',currentPerson.id)">移除伙伴</button>
          </div>
        </template>
      </template>
      <template v-else-if="page === 'workout'">
        <p>选好运动后会开始倒计时。结束时记得保存，今天累计满 5 分钟即可贡献 1 人次。</p>
        <div class="pc-row">
          <button type="button" class="pc-btn" @click="startWorkout('walk')">开始步行</button>
          <button type="button" class="pc-btn main" @click="startWorkout('run')">开始跑步</button>
        </div>
      </template>
      <template v-else-if="page === 'event'">
        <div class="pc-pair">
          <OptionPicker v-model="meeting.workout" label="运动类型"
            :options="[{ value: 'walk', label: '步行' }, { value: 'run', label: '跑步' }]" />
          <label>时长（分钟）<input type="number" v-model.number="meeting.minutes" inputmode="numeric" required min="5" max="180" /></label>
        </div>
        <DateField v-model="meeting.day" label="日期" :current-day="state.today" :min="state.today" :max="shiftDay(state.today, 6)" />
        <label>出发时间（北京时间）<TimeField v-model="meeting.start" label="出发时间（北京时间）" /></label>
        <small>伙伴可以各自运动。按约定时间开始，当天累计同类运动达到目标就算完成。公开显示报名人数和完成人数。</small>
      </template>
      <p v-else-if="confirmation">{{ confirmation }}</p>
    </form>
    <p v-if="issue" class="pc-error" role="alert">{{ issue }}</p>
    <template #footer v-if="submitLabel">
      <button v-if="confirmation" type="button" class="pc-btn" :disabled="busy" @click="sheet.requestBack()">取消</button>
      <button type="submit" form="pc-form" class="pc-btn main" :class="{ destructive: !!confirmation }" :disabled="busy">{{ busy ? '正在提交…' : submitLabel }}</button>
    </template>
  </HealthSheet>
</template>
