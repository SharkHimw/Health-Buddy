<script setup>
import { computed, ref } from 'vue'
import campusFood from '../../../assets/images/catandfood.png'
import campusHome from '../../../assets/images/dogandhouse.png'

const campaigns = {
  shelter: {
    title: '校园小窝',
    item: '简易小窝',
    detail: '社团统一布置',
    image: campusHome,
    unit: '个',
    progress: 6,
    target: 10,
    coins: 40,
  },
  food: {
    title: '校园助粮',
    item: '猫粮',
    detail: '社团统一领取',
    image: campusFood,
    unit: '份',
    progress: 16,
    target: 24,
    coins: 20,
  },
}

const selected = ref('shelter')
const campaign = computed(() => campaigns[selected.value])
</script>

<template>
  <section class="campus-campaign" aria-label="校园活动">
    <div class="campaign-switch" role="group" aria-label="切换校园活动">
      <button
        v-for="(option, id) in campaigns"
        :key="id"
        type="button"
        :aria-pressed="selected === id"
        aria-controls="campus-campaign-details"
        @click="selected = id"
      >
        {{ option.title }}
      </button>
    </div>

    <div id="campus-campaign-details">
      <div class="campaign-intro">
        <div class="campaign-copy">
          <p class="campaign-item">{{ campaign.item }} 1 {{ campaign.unit }}</p>
          <p class="campaign-detail">{{ campaign.detail }}</p>
          <p class="campaign-count">本周 {{ campaign.progress }} / {{ campaign.target }} {{ campaign.unit }}</p>
        </div>
        <div class="campaign-art">
          <img :src="campaign.image" alt="" />
        </div>
      </div>
      <progress
        class="campaign-progress"
        :aria-label="campaign.title + '本周进度'"
        :value="campaign.progress"
        :max="campaign.target"
      />
      <button type="button" class="campaign-redeem">{{ campaign.coins }} 币兑换</button>
    </div>
  </section>
</template>

<style scoped>
.campus-campaign {
  padding: 12px 12px 15px;
  border: 1px solid #f8faf4;
  border-radius: 28px 12px 18px 18px;
  background: linear-gradient(135deg, #edf2e6, #e3ead9 80%);
}

.campaign-switch {
  display: flex;
  align-items: center;
  gap: 9px;
}

.campaign-switch button {
  position: relative;
  min-height: 37px;
  padding: 3px 10px 5px;
  border: 1px solid #cdd9c2;
  border-radius: 999px;
  color: #465c39;
  background: #f6f8f1;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}

.campaign-switch button[aria-pressed='true'] {
  padding-inline: 5px;
  border-color: transparent;
  color: var(--ink);
  background: transparent;
  font-size: clamp(20px, 5.8cqi, 25px);
  font-weight: 900;
  line-height: 1.2;
}

.campaign-switch button[aria-pressed='true']::after {
  position: absolute;
  bottom: -1px;
  left: 5px;
  width: 47%;
  height: 4px;
  border-radius: 50% 48% 32% 35%;
  background: #779f43;
  transform: rotate(-3deg);
  content: '';
}

.campaign-intro {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.5fr);
  align-items: end;
  gap: 3px;
  padding: 1px 1px 0 5px;
}

.campaign-copy {
  display: flex;
  align-self: stretch;
  flex-direction: column;
  padding: 14px 0 4px;
}
.campaign-item { font-size: clamp(15px, 4.5cqi, 20px); font-weight: 850; line-height: 1.25; }
.campaign-detail { margin-top: 3px; color: var(--muted); font-size: 13px; font-weight: 650; }
.campaign-count { margin-top: auto; padding-top: 8px; font-size: clamp(12px, 3.6cqi, 15px); font-weight: 800; }

.campaign-art {
  position: relative;
  aspect-ratio: 1.39;
  overflow: hidden;
}

.campaign-art img {
  position: absolute;
  top: 50%;
  width: 100%;
  height: auto;
  transform: translateY(-50%);
}

.campaign-progress {
  display: block;
  width: calc(100% - 10px);
  height: 8px;
  margin: 1px 5px 11px;
  overflow: hidden;
  border: 0;
  border-radius: 999px;
  appearance: none;
  background: #cddabf;
}
.campaign-progress::-webkit-progress-bar { background: #cddabf; }
.campaign-progress::-webkit-progress-value { border-radius: 999px; background: #638c33; }
.campaign-progress::-moz-progress-bar { border-radius: 999px; background: #638c33; }

.campaign-redeem {
  width: 100%;
  min-height: 42px;
  border-radius: 14px;
  color: #fff;
  background: linear-gradient(180deg, #5c803e, #486b2f);
  box-shadow:
    inset 0 1px 0 #ffffff50,
    0 4px 0 #365326,
    0 6px 10px #2b432c3d;
  font-size: 18px;
  font-weight: 850;
}

.campaign-redeem:active {
  transform: translateY(2px);
  box-shadow: inset 0 1px 0 #ffffff40, 0 2px 0 #365326, 0 3px 5px #2b432c30;
}
</style>
