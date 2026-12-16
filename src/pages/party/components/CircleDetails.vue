<script setup>
import { ref } from 'vue'
import CampusBack from './CampusBack.vue'
import activeIcon from '../../../assets/active.svg'
import mileageIcon from '../../../assets/mileage.svg'
import PetImage from '../../../components/shared/PetImage.vue'
import { campusCircle } from '../../../data/campusCircle.js'

defineProps({
  userName: { type: String, required: true },
})

const emit = defineEmits(['back'])
const { name, weeklyActivities, weeklyTarget, myActivities, mileage, activeMembers, members, activities } = campusCircle
const membersById = new Map(members.map(member => [member.id, member]))
const milestones = [0, 1, 2, 3, 4].map(step => Math.round(weeklyTarget * step / 4))
const progress = Math.min(weeklyActivities / weeklyTarget, 1)
const remaining = Math.max(weeklyTarget - weeklyActivities, 0)
const cheerKey = 'health-buddy.campus-cheer'

function loadCheer() {
  try {
    return localStorage.getItem(cheerKey) === 'true'
  } catch {
    return false
  }
}

const cheered = ref(loadCheer())

function toggleCheer() {
  cheered.value = !cheered.value
  try {
    localStorage.setItem(cheerKey, String(cheered.value))
  } catch {
    // The reaction still works while this page is open.
  }
}
</script>

<template>
  <div class="circle-details">
    <header class="details-header">
      <CampusBack label="校园圈" @back="emit('back')" />
      <h1 tabindex="-1" data-campus-heading>我的圈子</h1>
    </header>

    <section class="relay" aria-labelledby="relay-title">
      <div class="relay-heading">
        <div>
          <p class="circle-name">{{ name }}</p>
          <h2 id="relay-title">班级运动接力</h2>
          <p class="relay-total"><strong>{{ weeklyActivities }}</strong><span> / {{ weeklyTarget }} 人次</span></p>
        </div>
        <PetImage class="relay-mascot" pose="runinschool" species="GOOSE" alt="" width="234" height="244" />
      </div>

      <div class="relay-route">
        <div
          class="relay-track"
          role="progressbar"
          aria-label="班级运动接力进度"
          :aria-valuenow="Math.min(weeklyActivities, weeklyTarget)"
          :aria-valuemax="weeklyTarget"
          :aria-valuetext="`已完成 ${weeklyActivities} / ${weeklyTarget} 人次`"
        >
          <div class="relay-fill" :style="{ inlineSize: progress * 100 + '%' }"></div>
          <span class="relay-runner" :style="{ insetInlineStart: progress * 100 + '%' }" aria-hidden="true"></span>
        </div>
        <div class="relay-stations" aria-hidden="true">
          <span v-for="(station, index) in milestones" :key="index" :class="{ reached: station <= weeklyActivities }">{{ station }}</span>
        </div>
      </div>

      <div class="relay-summary">
        <p>{{ remaining ? `本周还差 ${remaining} 人次` : '本周已到达终点' }}</p>
        <p>我已贡献 <strong>{{ myActivities }} 次</strong></p>
      </div>

      <dl class="circle-stats">
        <div>
          <dt><img :src="mileageIcon" alt="" />共同里程</dt>
          <dd><strong>{{ mileage }}</strong> 公里</dd>
        </div>
        <div>
          <dt><img :src="activeIcon" alt="" />本周活跃</dt>
          <dd><strong>{{ activeMembers }}</strong> 人</dd>
        </div>
      </dl>
    </section>

    <section class="members" aria-labelledby="circle-members-title">
      <h2 id="circle-members-title">成员动态</h2>
      <ul class="member-list" role="list">
        <li v-for="member in members" :key="member.id" :data-state="member.state">
          <span class="initial" aria-hidden="true">{{ (member.name ?? userName).slice(0, 1) }}</span>
          <div class="member-copy">
            <strong>{{ member.name ?? userName }} <small v-if="member.id === 'self'">我</small></strong>
            <span>{{ member.detail }}</span>
          </div>
          <span class="member-status">{{ member.status }}</span>
        </li>
      </ul>
    </section>

    <section class="workouts" aria-labelledby="circle-workouts-title">
      <h2 id="circle-workouts-title">近期运动</h2>
      <ol class="workout-timeline" role="list">
        <li v-for="activity in activities" :key="activity.id">
          <span class="workout-dot" aria-hidden="true"></span>
          <div class="workout-copy">
            <div class="workout-name">
              <strong>{{ membersById.get(activity.memberId).name ?? userName }}</strong>
              <span>{{ activity.type }}</span>
            </div>
            <span class="workout-time">{{ activity.time }}</span>
          </div>
          <span class="distance"><strong>{{ activity.distance }}</strong> 公里</span>
        </li>
      </ol>
    </section>

    <div class="cheer-dock">
      <section class="cheer" aria-labelledby="circle-cheer-title">
        <PetImage pose="awake" alt="" />
        <div>
          <h2 id="circle-cheer-title">团团啦啦队</h2>
          <p role="status">{{ cheered ? '团团收到你的加油啦！' : '和团团一起给班级加油' }}</p>
        </div>
        <button type="button" aria-label="给班级加油" :aria-pressed="cheered" @click="toggleCheer">
          <span class="cheer-heart" aria-hidden="true">{{ cheered ? '♥' : '♡' }}</span>
          {{ cheered ? '已加油' : '加油' }}
        </button>
      </section>
    </div>
  </div>
</template>

<style scoped>
.circle-details {
  --circle-tint: #e8efdf;
  --circle-track: #d5ded0;
  --circle-line: #dce3d6;
  --circle-card: #fcfcfa;
  --circle-shadow: 0 4px 12px #29352613;
  display: flex;
  flex-direction: column;
  min-block-size: 100%;
  color: var(--ink);
}

.details-header {
  position: sticky;
  z-index: 2;
  inset-block-start: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  min-block-size: 56px;
  padding: max(8px, env(safe-area-inset-top)) var(--page-inset) 8px;
  background: var(--paper);
}
.details-header .campus-back { flex: none; -webkit-tap-highlight-color: transparent; }
.details-header .campus-back:active :deep(.back-icon) { background: var(--circle-track); }
.details-header h1 {
  margin: 0;
  color: var(--ink);
  font: inherit;
  font-size: clamp(26px, 8cqi, 35px);
  font-weight: 900;
  line-height: 1.18;
  letter-spacing: -.035em;
}
.details-header h1:focus { outline: none; }
.circle-details h2 {
  margin: 0;
  color: var(--ink);
  font: inherit;
  font-size: 21px;
  font-weight: 850;
  line-height: 1.25;
}

.relay {
  margin: 4px var(--page-inset) 0;
  padding: 13px clamp(10px, 3.6cqi, 16px) 12px;
  border: 1px solid #fff;
  border-radius: 18px;
  background: linear-gradient(125deg, #edf2e7, var(--circle-tint));
  box-shadow: var(--circle-shadow);
}
.relay-heading {
  display: grid;
  grid-template-columns: minmax(0, 1fr) clamp(62px, 20cqi, 88px);
  align-items: center;
  gap: 12px;
}
.circle-name {
  color: var(--muted);
  font-size: 13px;
  font-weight: 700;
  overflow-wrap: anywhere;
}
.relay h2 {
  margin-block-start: 2px;
  font-size: clamp(19px, 5.4cqi, 23px);
}
.relay-total {
  margin-block-start: 5px;
  color: var(--muted);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
  line-height: 1;
}
.relay-total strong {
  color: var(--deep-leaf);
  font-size: clamp(30px, 9cqi, 39px);
  font-weight: 850;
}
.relay-mascot { display: block; inline-size: 100%; block-size: auto; object-fit: contain; }

.relay-route { margin: 10px 7px 6px; }
.relay-track {
  position: relative;
  block-size: 12px;
  border-radius: 99px;
  background: var(--circle-track);
}
.relay-track::before {
  position: absolute;
  inset: 50% 4px auto;
  border-block-start: 1px dashed #f7f7f3;
  pointer-events: none;
  content: '';
}
.relay-fill { block-size: 100%; border-radius: inherit; background: var(--deep-leaf); }
.relay-runner {
  position: absolute;
  inset-block-start: 50%;
  inline-size: 16px;
  block-size: 16px;
  border: 2px solid var(--deep-leaf);
  border-radius: 50%;
  background: var(--paper);
  transform: translate(-50%, -50%);
}
.relay-stations {
  display: flex;
  justify-content: space-between;
  margin: 2px -8px 0;
  color: var(--muted);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  text-align: center;
}
.relay-stations span { display: grid; justify-items: center; inline-size: 16px; }
.relay-stations span::before { inline-size: 1px; block-size: 4px; background: currentColor; content: ''; }
.relay-stations .reached { color: var(--deep-leaf); font-weight: 750; }
.relay-summary {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 3px 12px;
  color: var(--muted);
  font-size: 13px;
}
.relay-summary strong { color: var(--deep-leaf); }

.circle-stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 7px;
  margin: 10px 0 0;
}
.circle-stats > div {
  --stat-icon-size: clamp(26px, 8.5cqi, 35px);
  position: relative;
  min-inline-size: 0;
  padding: 6px 7px 7px calc(var(--stat-icon-size) + 13px);
  border: 1px solid #fff;
  border-radius: 12px;
  background: #f4f7ef;
}
.circle-stats dt { color: var(--muted); font-size: 12px; }
.circle-stats dt img {
  position: absolute;
  inset-inline-start: 7px;
  inset-block-start: 50%;
  inline-size: var(--stat-icon-size);
  aspect-ratio: 1;
  padding: 5px;
  border-radius: 50%;
  background: var(--circle-card);
  transform: translateY(-50%);
}
.circle-stats dd {
  margin: 1px 0 0;
  color: var(--deep-leaf);
  font-size: 12px;
  line-height: 1.12;
  font-variant-numeric: tabular-nums;
}
.circle-stats strong { font-size: clamp(20px, 6.1cqi, 26px); font-weight: 850; }

.members, .workouts { margin: 15px var(--page-inset) 0; }
.members h2, .workouts h2 { margin-inline: 3px; }
.member-list, .workout-timeline, .cheer {
  border: 1px solid var(--circle-line);
  border-radius: 16px;
  background: var(--circle-card);
}
.member-list, .workout-timeline { margin: 7px 0 0; padding: 3px 10px; list-style: none; }
.member-list li {
  --status-ink: var(--muted);
  --status-bg: #e9eee6;
  display: grid;
  grid-template-columns: 34px minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  min-block-size: 50px;
  padding-block: 6px;
}
.member-list li + li { border-block-start: 1px solid var(--circle-line); }
.member-list li[data-state='done'] { --status-ink: var(--deep-leaf); --status-bg: #e0ebda; }
.member-list li[data-state='active'] { --status-ink: #795413; --status-bg: #f2e5c8; }
.initial {
  display: grid;
  place-items: center;
  aspect-ratio: 1;
  border-radius: 50%;
  background: var(--status-bg);
  color: var(--status-ink);
  font-weight: 780;
}
.member-copy, .workout-copy {
  display: grid;
  gap: 2px;
  min-inline-size: 0;
  line-height: 1.35;
  overflow-wrap: anywhere;
}
.member-copy strong, .workout-name strong { font-size: 15px; font-weight: 760; }
.member-copy small {
  margin-inline-start: 2px;
  color: var(--deep-leaf);
  font-size: 12px;
  font-weight: 650;
}
.member-copy > span, .workout-time { color: var(--muted); font-size: 13px; }
.member-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--status-ink);
  font-size: 12px;
  font-weight: 660;
  white-space: nowrap;
}
.member-status::before {
  inline-size: 6px;
  block-size: 6px;
  border: 1px solid currentColor;
  border-radius: 50%;
  content: '';
}
.member-list li[data-state='done'] .member-status::before,
.member-list li[data-state='active'] .member-status::before { background: currentColor; }

.workouts { padding-block-end: 10px; }
.workout-timeline li {
  position: relative;
  display: grid;
  grid-template-columns: 12px minmax(0, 1fr) auto;
  align-items: start;
  gap: 10px;
  min-block-size: 51px;
  padding-block: 7px;
}
.workout-timeline li:not(:last-child)::after {
  position: absolute;
  inset: 19px auto -14px 5px;
  inline-size: 2px;
  background: var(--circle-line);
  content: '';
}
.workout-dot {
  z-index: 1;
  justify-self: center;
  inline-size: 8px;
  block-size: 8px;
  margin-block-start: 5px;
  border: 2px solid var(--deep-leaf);
  border-radius: 50%;
  background: var(--circle-card);
}
.workout-timeline li:first-child .workout-dot { background: var(--deep-leaf); }
.workout-name { display: flex; flex-wrap: wrap; align-items: baseline; gap: 2px 8px; }
.workout-name span { color: var(--deep-leaf); font-size: 12px; }
.distance { color: var(--muted); font-size: 12px; white-space: nowrap; }
.distance strong { color: var(--deep-leaf); font-size: 17px; font-weight: 780; font-variant-numeric: tabular-nums; }

.cheer-dock {
  position: sticky;
  z-index: 2;
  inset-block-end: 0;
  margin-block-start: auto;
  padding: 5px var(--page-inset) max(10px, env(safe-area-inset-bottom));
  background: var(--paper);
}
.cheer {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  padding: 6px 9px;
  border-color: #fff;
  box-shadow: var(--circle-shadow);
}
.cheer img { inline-size: clamp(36px, 11cqi, 46px); border-radius: 50%; background: var(--circle-tint); }
.cheer h2 { font-size: 15px; }
.cheer p { margin-block-start: 2px; color: var(--muted); font-size: 12px; line-height: 1.25; overflow-wrap: anywhere; }
.cheer button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  min-inline-size: 88px;
  min-block-size: 44px;
  padding: 0 10px;
  border: 1px solid var(--deep-leaf);
  border-radius: 12px;
  color: white;
  background: var(--deep-leaf);
  font-size: 13px;
  font-weight: 780;
  white-space: nowrap;
  -webkit-tap-highlight-color: transparent;
}
.cheer button[aria-pressed='true'] { color: var(--deep-leaf); background: var(--circle-tint); }
.cheer button:active { box-shadow: inset 0 0 0 2px var(--circle-track); }
.cheer-heart { font-size: 17px; line-height: 1; }
.cheer button[aria-pressed='true'] .cheer-heart { animation: cheer-pop 250ms ease-out; }

@keyframes cheer-pop { 50% { transform: scale(1.24); } }
@media (prefers-reduced-motion: reduce) {
  .cheer button[aria-pressed='true'] .cheer-heart { animation: none; }
}
</style>
