<script setup>
import { nextTick, ref, watch } from 'vue'
import CampusBack from './components/CampusBack.vue'
import CircleDetails from './components/CircleDetails.vue'
import schoolBackground from '../../assets/images/background2.png'
import PetImage from '../../components/shared/PetImage.vue'
import mileageIcon from '../../assets/mileage.svg'
import activeIcon from '../../assets/active.svg'
import { campusCircle, recommendedCircles } from '../../data/campusCircle.js'

const props = defineProps({
  showDetails: { type: Boolean, default: false },
  userName: { type: String, required: true },
})

const emit = defineEmits(['back', 'details', 'action'])
const { name, weeklyActivities, weeklyTarget, mileage, activeMembers } = campusCircle
const progressAngle = 360 * Math.min(1, weeklyActivities / weeklyTarget)
const detailsPage = ref(null)
const detailsLauncher = ref(null)

watch(() => props.showDetails, async showDetails => {
  await nextTick()
  if (showDetails !== props.showDetails) return
  const target = showDetails
    ? detailsPage.value?.querySelector('[data-campus-heading]')
    : detailsLauncher.value
  target?.focus({ preventScroll: true })
})
</script>

<template>
  <div class="campus-stack">
    <Transition name="campus-under">
      <div v-show="!showDetails" class="campus-page" :inert="showDetails">
        <div class="campus-scroll" role="region" aria-label="校园圈内容" tabindex="0">
          <header class="campus-hero">
            <img class="track" :src="schoolBackground" alt="" />
            <PetImage class="runner" pose="runinschool" species="GOOSE" alt="" />
            <div class="hero-copy">
              <CampusBack label="上一页" @back="emit('back')" />
              <h1 tabindex="-1" data-campus-heading>校园圈</h1>
              <p>和同学一起完成运动目标</p>
            </div>
          </header>

          <div class="campus-content">
            <section class="circle-card" aria-labelledby="my-circle-title">
              <h2 id="my-circle-title" class="circle-heading">
                <button ref="detailsLauncher" type="button" @click="emit('details')">
                  我的圈子
                  <span class="chevron" aria-hidden="true"></span>
                </button>
              </h2>
              <span class="circle-overview">
                <span class="progress-ring" :style="{ '--progress-angle': progressAngle + 'deg' }">
                  <span class="ring-center">
                    <span class="ring-value"><strong>{{ weeklyActivities }}</strong> / {{ weeklyTarget }}</span>
                    <span>运动人次</span>
                  </span>
                </span>
                <span class="circle-metrics">
                  <span class="metric">
                    <span class="metric-label"><img :src="mileageIcon" alt="" /> 共同里程</span>
                    <span class="metric-value"><strong>{{ mileage }}</strong> 公里</span>
                  </span>
                  <span class="metric">
                    <span class="metric-label"><img :src="activeIcon" alt="" /> 活跃人数</span>
                    <span class="metric-value"><strong>{{ activeMembers }}</strong> 人</span>
                  </span>
                </span>
              </span>
              <span class="circle-name">
                <span class="circle-icon" aria-hidden="true"></span>
                {{ name }}
              </span>
            </section>

            <section aria-labelledby="recommendations-title">
              <div class="recommendations-heading">
                <h2 id="recommendations-title">推荐圈子</h2>
                <button type="button" aria-label="更多推荐圈子" @click="emit('action', 'campus-recommendations', '更多推荐圈子')">
                  更多 <span class="chevron" aria-hidden="true"></span>
                </button>
              </div>
              <ul class="recommendations">
                <li v-for="circle in recommendedCircles" :key="circle.name">
                  <button type="button" class="recommendation" @click="emit('action', 'campus-recommendation', circle.name + '详情')">
                    <span class="circle-icon" aria-hidden="true"></span>
                    <span class="recommendation-copy">
                      <strong>{{ circle.name }}</strong>
                      <span class="recommendation-meta"><span>{{ circle.members }} 人</span><span>{{ circle.activity }}</span></span>
                    </span>
                    <span class="circle-level">
                      <span class="level-bars" aria-hidden="true">
                        <span v-for="bar in 3" :key="bar" :class="{ filled: bar <= circle.level }"></span>
                      </span>
                      {{ circle.level }} 级
                    </span>
                    <span class="chevron" aria-hidden="true"></span>
                  </button>
                </li>
              </ul>
            </section>
          </div>
        </div>

        <footer class="campus-actions">
          <button type="button" class="create" @click="emit('action', 'create-circle', '创建圈子')">
            <span class="plus-icon" aria-hidden="true"></span> 创建圈子
          </button>
          <button type="button" class="join" @click="emit('action', 'join-circle', '加入圈子')">
            <span class="join-icon" aria-hidden="true"></span> 加入圈子
          </button>
        </footer>
      </div>
    </Transition>

    <Transition name="campus-front" @before-leave="element => { element.inert = true }">
      <div v-if="showDetails" ref="detailsPage" class="campus-detail" role="region" aria-label="我的圈子内容" tabindex="0">
        <CircleDetails :user-name="userName" @back="emit('back')" />
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.campus-stack {
  display: grid;
  height: 100%;
  overflow: hidden;
}

.campus-page, .campus-detail {
  grid-area: 1 / 1;
  min-width: 0;
  min-height: 0;
  background: var(--paper);
}

.campus-scroll, .campus-detail {
  min-height: 0;
  overflow: auto;
  scrollbar-width: none;
  overscroll-behavior: contain;
}

.campus-scroll:focus-visible, .campus-detail:focus-visible {
  outline: 2px solid var(--deep-leaf);
  outline-offset: -2px;
}

.campus-detail { z-index: 1; }

.campus-front-enter-active, .campus-front-leave-active,
.campus-under-enter-active, .campus-under-leave-active {
  transition: transform 260ms cubic-bezier(.22, .8, .25, 1), opacity 240ms ease-out;
}

.campus-front-enter-from, .campus-front-leave-to { transform: translateX(18%); opacity: 0; }
.campus-under-enter-from, .campus-under-leave-to { transform: translateX(-7%); opacity: .85; }

.campus-page {
  --circle-green: #4d7436;
  --circle-tint: #e6eddc;
  --circle-border: #b7caa8;
  --circle-card: #fcfcfa;
  display: flex;
  flex-direction: column;
}

.campus-hero {
  position: relative;
  isolation: isolate;
  min-height: clamp(232px, 73cqi, 324px);
}

.hero-copy { padding: 16px calc(var(--page-inset) + 3px) 0; }
.hero-copy h1 {
  margin: 9px 0 2px;
  color: var(--ink);
  font-family: inherit;
  font-size: clamp(36px, 10.3cqi, 47px);
  font-weight: 900;
  line-height: 1.15;
  letter-spacing: -.04em;
}
.hero-copy h1:focus { outline: none; }
.hero-copy p { color: var(--muted); font-size: clamp(14px, 4cqi, 18px); }
.track, .runner { position: absolute; pointer-events: none; }
.track { z-index: -2; inset: auto 0 0; display: block; width: 100%; }
.runner {
  z-index: -1;
  inset: auto auto 7% 28%;
  display: block;
  width: 27%;
  filter: drop-shadow(2px 4px 1px #34512230);
}

.campus-scroll { flex: 1 1 auto; }
.campus-content { display: grid; gap: 18px; padding: 9px var(--page-inset) 16px; }
.circle-card {
  position: relative;
  display: grid;
  gap: 11px;
  width: 100%;
  padding: 12px;
  border: 1px solid var(--circle-border);
  border-radius: 16px;
  background: var(--circle-card);
  text-align: start;
}
.circle-heading button, .recommendations-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.circle-heading, .recommendations-heading h2 {
  margin: 0;
  color: var(--ink);
  font-family: inherit;
  font-size: clamp(21px, 6.1cqi, 27px);
  font-weight: 850;
  line-height: 1.2;
  letter-spacing: -.025em;
}
.circle-heading button {
  width: 100%;
  min-height: 32px;
  padding: 0;
  border-radius: 5px;
  background: transparent;
  text-align: start;
}

.circle-heading button::after {
  position: absolute;
  inset: 0;
  border-radius: 16px;
  content: '';
}

.circle-heading button:focus-visible::after {
  outline: 2px solid var(--deep-leaf);
  outline-offset: 3px;
}

.chevron {
  flex: none;
  width: 8px;
  height: 8px;
  margin-inline: 1px 4px;
  border-block-start: 2px solid currentColor;
  border-inline-end: 2px solid currentColor;
  transform: rotate(45deg);
}
.circle-overview {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  align-items: center;
}
.progress-ring {
  display: grid;
  width: clamp(88px, 29cqi, 130px);
  aspect-ratio: 1;
  place-self: center;
  padding: clamp(7px, 2.4cqi, 11px);
  border-radius: 50%;
  background: conic-gradient(var(--circle-green) var(--progress-angle), #dbe6d1 0);
}
.ring-center {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  color: var(--muted);
  background: var(--circle-card);
  font-size: clamp(11px, 3.3cqi, 14px);
  line-height: 1.3;
  white-space: nowrap;
}
.ring-value { font-weight: 650; font-variant-numeric: tabular-nums; }
.ring-value strong { color: var(--circle-green); font-size: clamp(23px, 6.8cqi, 31px); font-weight: 850; }
.circle-metrics {
  display: grid;
  gap: 8px;
  padding-inline-start: clamp(10px, 4cqi, 21px);
  border-inline-start: 1px solid var(--circle-border);
}
.metric { display: grid; gap: 1px; }
.metric-label { display: flex; align-items: center; gap: 5px; color: var(--muted); font-size: clamp(12px, 3.7cqi, 16px); }
.metric-label img { width: 18px; height: 18px; opacity: .72; }
.metric-value { font-size: clamp(12px, 3.6cqi, 16px); line-height: 1.15; white-space: nowrap; }
.metric-value strong { font-size: clamp(22px, 6.2cqi, 28px); font-weight: 850; font-variant-numeric: tabular-nums; }
.circle-name {
  display: flex;
  align-items: center;
  gap: 9px;
  padding-top: 8px;
  border-top: 1px solid #d6e0cd;
  font-size: 16px;
  font-weight: 800;
}
.circle-icon { flex: none; width: clamp(38px, 12cqi, 53px); aspect-ratio: 1; border-radius: 12px; background: var(--circle-tint); }
.circle-name .circle-icon { width: 32px; border-radius: 9px; }

.recommendations-heading { margin: 0 3px 6px; }
.recommendations-heading button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 44px;
  padding: 0 2px 0 8px;
  border-radius: 8px;
  color: var(--circle-green);
  background: transparent;
  font-weight: 800;
}
.recommendations {
  margin: 0;
  padding: 0 10px;
  border: 1px solid white;
  border-radius: 16px;
  list-style: none;
  background: var(--circle-card);
}
.recommendations li + li { border-top: 1px solid #e1e5db; }
.recommendation {
  display: flex;
  align-items: center;
  gap: clamp(6px, 2.5cqi, 12px);
  width: 100%;
  min-height: 68px;
  padding: 7px 2px;
  border-radius: 8px;
  background: transparent;
  text-align: start;
}
.recommendation-copy { display: grid; flex: 1; gap: 3px; min-width: 0; }
.recommendation-copy strong { font-size: clamp(14px, 4.5cqi, 20px); line-height: 1.2; }
.recommendation-meta { display: flex; align-items: center; gap: 7px; color: var(--muted); font-size: 12px; }
.recommendation-meta span + span { padding-inline-start: 7px; border-inline-start: 1px solid #d4dbce; }
.circle-level { display: flex; flex: none; align-items: center; gap: 6px; font-size: 13px; font-weight: 750; white-space: nowrap; }
.level-bars { display: flex; align-items: flex-end; gap: 2px; }
.level-bars span { width: 5px; height: 6px; border-radius: 2px; background: #dbe6d1; }
.level-bars span:nth-child(2) { height: 10px; }
.level-bars span:nth-child(3) { height: 14px; }
.level-bars .filled { background: var(--circle-green); }

.campus-actions {
  --footer-edge: polygon(
    0 5px, 6% 4px, 12% 6px, 20% 7px, 27% 5px, 33% 6px, 40% 4px,
    48% 6px, 55% 7px, 63% 9px, 69% 7px, 76% 5px, 82% 6px,
    89% 8px, 94% 8px, 98% 6px, 100% 7px, 100% 100%, 0 100%
  );
  position: relative;
  isolation: isolate;
  display: grid;
  flex: none;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  padding: 10px var(--page-inset) max(14px, env(safe-area-inset-bottom));
  background: var(--sage);
  box-shadow: 0 -4px 12px #394d2c12;
}

.campus-actions::before,
.campus-actions::after {
  position: absolute;
  z-index: -1;
  inset-inline: 0;
  inset-block-end: calc(100% - 1px);
  height: 14px;
  clip-path: var(--footer-edge);
  pointer-events: none;
  content: '';
}

.campus-actions::before { transform: translateY(-2px); background: #fff; }
.campus-actions::after { background: var(--sage); }
.campus-actions button {
  --button-edge: #d5ddce;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  min-height: 54px;
  padding: 6px;
  border: 1px solid white;
  border-radius: 16px;
  box-shadow: inset 0 1px 0 #ffffff50, 0 4px 0 var(--button-edge), 0 6px 10px #344b2726;
  font-size: clamp(14px, 4.3cqi, 18px);
  font-weight: 800;
  white-space: nowrap;
  transition: transform 140ms ease-out, box-shadow 140ms ease-out;
}
.campus-actions button:active {
  transform: translateY(2px);
  box-shadow: inset 0 1px 0 #ffffff50, 0 2px 0 var(--button-edge), 0 3px 5px #344b2726;
}
.campus-actions .create {
  --button-edge: #42662d;
  border-color: transparent;
  color: white;
  background: linear-gradient(120deg, #567d39, #507536);
}
.join { color: var(--ink); background: var(--circle-tint); }
.plus-icon, .join-icon { position: relative; flex: none; width: 22px; height: 22px; }
.plus-icon::before, .plus-icon::after, .join-icon::before {
  position: absolute;
  inset: 10px 2px auto;
  height: 2px;
  border-radius: 2px;
  background: currentColor;
  content: '';
}
.plus-icon::after { transform: rotate(90deg); }
.join-icon { border: 2px solid currentColor; border-inline-start: 0; border-radius: 4px; }
.join-icon::before { inset: 8px auto auto -4px; width: 15px; background: var(--circle-green); }
.join-icon::after {
  position: absolute;
  top: 5px;
  left: 3px;
  width: 8px;
  height: 8px;
  border-block-start: 2px solid var(--circle-green);
  border-inline-end: 2px solid var(--circle-green);
  transform: rotate(45deg);
  content: '';
}

@media (prefers-reduced-motion: reduce) {
  .campus-actions button,
  .campus-front-enter-active, .campus-front-leave-active,
  .campus-under-enter-active, .campus-under-leave-active { transition: none; }
  .campus-actions button:active { transform: none; }
}
</style>
