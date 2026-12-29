<script setup>
import { stageOf } from '../../../data/inventory.js'
import { computed } from 'vue'
import { stages, house, useCircles } from '../../../data/campusCircle.js'
import { periodKey } from '../../../data/healthLog.js'
import PetImage from '../../../components/shared/PetImage.vue'
import CircleGarden from './CircleGarden.vue'
import gift from '../../../assets/growth-gift.svg'

const props = defineProps({ tab: String, schedule: Object, me: Object })
const emit = defineEmits(['open', 'act', 'tell', 'tab', 'workout'])
const { current: circle, state, busy, goal } = useCircles()
const members = computed(() => new Map(circle.value.members.map(member => [member.id, member])))
const people = computed(() => [...circle.value.members].sort((a,b) => (b.count ?? -1) - (a.count ?? -1)))
const level = computed(() => house(circle.value.total))
const events = computed(() => {
  const all = circle.value.events
  return [...all.filter(e => e.open), ...all.filter(e => !e.open).reverse()]
})
const date = day => day === state.value.today ? '今天' : day.slice(5).replace('-', '月') + '日'
const sport = event => event.workout === 'walk' ? '步行' : '跑步'
function react(member) {
  emit('act', '/members/' + member.id + '/cheer', 'PUT', { on: !member.cheered },
    member.cheered ? '已取消加油' : '已把鼓励送给' + member.name)
}
function attend(event) {
  if (event.joined) return emit('open', 'cancel', event)
  emit('act', '/events/' + event.id, 'PUT', { on: true }, '已报名，活动当天可以加入今日安排')
}
function arrange(event) {
  const local = time => new Date(event.day + 'T' + time + ':00+08:00')
  const format = time => local(time).toTimeString().slice(0,5)
  try {
    if (periodKey(local(event.start), 'day') !== props.schedule.today.value ||
        periodKey(local(event.end), 'day') !== props.schedule.today.value) throw new Error('请在设备当地的活动当天添加')
    props.schedule.addWorkouts({
      stamp: props.schedule.planningSnapshot().stamp,
      sessions: [{ start: format(event.start), end: format(event.end) }], action: event.workout,
    })
    emit('tell', props.schedule.drafting.value ? '已加入时间表草稿，请在首页补齐用餐和休息时段' : '已加入首页的今日安排')
  } catch (e) { emit('tell', e.message) }
}
</script>

<template>
  <section v-if="tab === 'feed'" class="pc-content">
    <div class="pc-row pc-daily">
      <PetImage :pose="circle.today ? 'playing' : 'walking'" alt="" />
      <div class="pc-grow">
        <b>{{ circle.today ? '今天已为小屋添了一份力' : '今天，一起走 5 分钟吧' }}</b>
        <small>{{ circle.privacy.days ? '本周打卡对伙伴可见' : '仅计入集体进度，打卡未公开' }}</small>
      </div>
      <button type="button" class="pc-link" @click="emit('open', 'settings')">分享设置</button>
    </div>
    <button v-if="events[0]?.open" type="button" class="pc-row pc-next" @click="emit('tab','events')">
      <b>{{ date(events[0].day) }} {{ events[0].start }} · {{ sport(events[0]) }} {{ events[0].minutes }} 分钟</b>
      <span>{{ events[0].count }} 人参加 ›</span>
    </button>
    <div class="pc-row pc-between">
      <h2>本周动态</h2>
      <button type="button" class="pc-link" @click="emit('open','workout')">我也去运动 ›</button>
    </div>
    <div v-if="!circle.feed.length" class="pc-blank">
      <p>还没有伙伴分享打卡</p>
      <small>保存步行或跑步记录后，每天累计满 5 分钟算一次。开启打卡分享后，伙伴就能看见你的坚持。</small>
      <button class="pc-link" type="button" @click="emit('open', circle.invite && circle.members.length === 1 ? 'invite' : 'event')">{{ circle.invite && circle.members.length === 1 ? '邀请伙伴一起走' : '发起一次运动' }} ›</button>
    </div>
    <template v-for="entry in circle.feed" :key="entry.id + entry.day">
      <div class="pc-row pc-person">
        <button type="button" class="pc-profile" @click="emit('open','profile',entry.id)">
          <PetImage :outfit="members.get(entry.id).outfit" :stage="stageOf(members.get(entry.id).level)" :species="members.get(entry.id).species || 'GOOSE'" pose="awake" alt="" />
          <span><b>{{ members.get(entry.id).name }}{{ entry.id === circle.me ? '（我）' : '' }}</b>
          <small>{{ date(entry.day) }} · 完成运动打卡{{ entry.km ? ' ' + entry.km + ' 公里' : '' }}</small></span>
        </button>
        <button v-if="entry.id !== circle.me" type="button" class="pc-cheer" :aria-pressed="members.get(entry.id).cheered" :disabled="busy" @click="react(members.get(entry.id))">
          {{ members.get(entry.id).cheered ? '♥ 已加油' : '♡ 加油' }}
        </button>
      </div>
    </template>
    <small v-if="circle.feed.length" class="pc-hint">给同一位伙伴的加油每天合并为一条消息。</small>
  </section>

  <section v-else-if="tab === 'events'" class="pc-content">
    <div class="pc-row pc-between">
      <h2>一起运动</h2>
      <button type="button" class="pc-link" @click="emit('open', 'event')"><span aria-hidden="true">＋ </span>发起活动</button>
    </div>
    <p class="pc-hint">按北京时间约好出发，各自在身边运动。开始后至当天结束，保存对应类型的运动即可累计时长。</p>
    <p v-if="!events.length" class="pc-blank">还没有活动，约伙伴一起散步吧。</p>
    <article v-for="event in events" :key="event.id" class="pc-meeting">
      <div class="pc-row pc-between"><b>{{ date(event.day) }} {{ event.start }}–{{ event.end }}</b>
        <span>{{ sport(event) }} {{ event.minutes }} 分钟</span></div>
      <small>{{ members.get(event.host)?.name }} 发起 · {{ event.count }} 人参加 · {{ event.done }} 人完成</small>
      <div v-if="event.open" class="pc-row">
        <button type="button" :disabled="busy" class="pc-btn" :class="{main: !event.joined}" @click="attend(event)">
          {{ event.host === me.id ? '取消活动' : event.joined ? '取消报名' : '我也参加' }}
        </button>
        <button v-if="event.joined && event.day === state.today" type="button" class="pc-btn main" @click="arrange(event)">加入今日安排</button>
        <small v-else-if="event.joined">已报名，当天可加入安排</small>
      </div>
      <button v-else-if="event.joined && event.day === state.today && !event.completed" type="button" class="pc-btn main" @click="emit('workout', event.workout)">开始{{ sport(event) }}</button>
      <small v-else>{{ event.completed ? '我已完成' : event.day === state.today ? event.joined ? '已开始，运动后记得保存' : '报名已结束' : '活动已结束' }}</small>
    </article>
  </section>

  <section v-else-if="tab === 'members'" class="pc-content">
    <div class="pc-row pc-between"><h2>圈内伙伴 · {{ circle.members.length }}</h2>
      <button v-if="circle.invite" class="pc-link" type="button" @click="emit('open','invite')">邀请伙伴</button>
    </div>
    <p class="pc-hint">{{ circle.settings.kind }}圈{{ circle.settings.intro ? ' · ' + circle.settings.intro : '' }}</p>
    <div v-for="person in people" :key="person.id" class="pc-row pc-person">
      <button class="pc-profile" type="button" @click="emit('open','profile',person.id)">
        <PetImage :outfit="person.outfit" :stage="stageOf(person.level)" :species="person.species || 'GOOSE'" pose="awake" alt="" />
        <span><b>{{ person.name }}{{ person.id === me.id ? '（我）' : '' }}</b>
          <small>{{ person.owner ? '圈主 · ' : '' }}{{ person.count == null ? '打卡未公开' : '本周贡献 ' + person.count + ' 次' }}</small>
        </span>
      </button>
      <button v-if="person.id !== me.id" type="button" class="pc-cheer" :aria-pressed="person.cheered" :disabled="busy" @click="react(person)">{{ person.cheered ? '♥ 已加油' : '♡ 加油' }}</button>
    </div>
    <small class="pc-hint">点头像拜访宠物。仅已分享的打卡参与圈内展示。</small>
  </section>

  <section v-else class="pc-content">
    <CircleGarden :circle="circle" />
    <div class="pc-row pc-cottage">
      <div><h2>{{ level.current.name }}</h2></div><div>
        <b>累计打卡 {{ circle.total }} 人次</b>
        <small>{{ level.next ? '还差 ' + (level.next.at - circle.total) + ' 人次解锁' + level.next.name : '已完成全部共建目标' }}</small>
      </div>
    </div>
    <div v-if="!goal.remaining" class="pc-row pc-badge"><img :src="gift" width="46" alt="" /><b>本周接力达标 · 并肩同行徽章</b></div>
    <h2>小屋成长记</h2>
    <div v-for="stage in stages" :key="stage.at" class="pc-row pc-stage" :class="{earned: stage.at <= circle.total}">
      <span>{{ stage.at <= circle.total ? '✓' : '○' }}</span><b>{{ stage.name }}</b>
      <small>{{ stage.at <= circle.total ? '已解锁' : stage.at + ' 人次' }}</small>
    </div>
    <p class="pc-hint">小屋按现有成员入圈后的打卡总人次成长，每人每天最多贡献一次。删除运动或成员退出后会重新计算，不消耗健康币。</p>
  </section>
</template>
