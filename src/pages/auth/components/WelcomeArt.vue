<script setup>
import PetImage from '../../../components/shared/PetImage.vue'
defineProps({ kind: { type: String, required: true } })
</script>

<template>
  <figure class="welcome-art" :class="kind" role="img" :aria-label="kind === 'walk' ? '小鹅沿着绿色小路散步，旁边记录着运动时间' : '营养餐盘和等着一起吃饭的小鹅，记录饮食也照顾伙伴'">
    <svg v-if="kind === 'walk'" class="landscape" viewBox="0 0 360 330" aria-hidden="true">
      <path d="M55 56c-24 17-30 41-28 88 1 43 23 44 20 85-4 51 82 73 139 61 73 21 136-7 133-58 25-50 9-134-20-157C253 33 105 25 55 56Z" fill="#dfe9ce"/>
      <circle cx="273" cy="80" r="24" fill="#f1d99a"/>
      <path d="M227 268c57-45-76-22-45-62 37-47 100-10 84-49" stroke="#f7f7f3" stroke-width="34" stroke-linecap="round" fill="none"/>
      <path d="m79 253-2-23m0 9-10-6m11 1 9-8m210 27 1-21m0 11 8-6" stroke="#7f9e69" stroke-width="2.8" stroke-linecap="round"/>
      <path d="M68 90c5-12 18-10 22-1 18-9 29 6 18 11H65c-8-1-7-10 3-10Z" fill="#f8fbef"/>
      <path d="m119 45 4-8m3 17 9-2" stroke="#8ba870" stroke-width="2.5" stroke-linecap="round"/>
      <ellipse cx="147" cy="269" rx="65" ry="8" fill="#76945f" opacity=".13"/>
    </svg>
    <svg v-else class="landscape" viewBox="0 0 360 330" aria-hidden="true">
      <path d="M57 55c-35 24-32 72-26 113-12 50 13 113 64 118 37 18 84 8 110 4 58 19 110-14 117-57 12-41-6-117-29-155C242 35 103 26 57 55Z" fill="#dce8e4"/>
      <ellipse cx="145" cy="186" rx="107" ry="70" fill="#b6c8b9" opacity=".28"/>
      <ellipse cx="143" cy="167" rx="104" ry="78" fill="#f8f9f2" stroke="#70826c" stroke-width="2"/>
      <ellipse cx="143" cy="167" rx="84" ry="60" fill="#eaf0dc" stroke="#c7d3bc" stroke-width="2"/>
      <path d="M80 160c-7-16 6-31 17-27 0-18 27-20 30-5 13-10 29 4 18 16 15 11-4 29-18 20-12 16-42 11-47-4Z" fill="#92b174" stroke="#6a8752" stroke-width="2"/>
      <path d="m104 152 18-15m-8 7 1 12" stroke="#5a7b46" stroke-width="2" stroke-linecap="round"/>
      <path d="M158 151c20-21 57-8 57 18 0 29-39 42-60 26-13-10-11-29 3-44Z" fill="#f2d2a0" stroke="#b79a6a" stroke-width="2"/>
      <path d="m164 157 19 28m-5-33 18 25" stroke="#cbaa75" stroke-width="3" stroke-linecap="round"/>
      <path d="M91 183c6-13 34-16 43-2 20-7 32 22 15 28-20 11-66 1-58-26Z" fill="#fffdf5" stroke="#c9c7b2" stroke-width="1.5"/>
      <path d="m68 244 3 16m1-7 9-4m-3 10 2 8" stroke="#869b7b" stroke-width="2.5" stroke-linecap="round"/>
      <path d="M273 62c-7-11-20-4-14 7l14 15 15-16c8-12-7-19-15-6Z" fill="#d69b88"/>
      <path d="m295 108 9-3m-16-6 2-8" stroke="#87a392" stroke-width="2.5" stroke-linecap="round"/>
    </svg>
    <PetImage class="art-pet" :pose="kind === 'walk' ? 'walking' : 'awake'" species="GOOSE" alt="" />
    <div v-if="kind === 'walk'" class="activity-ticket" aria-hidden="true"><span class="ticket-caption">一起散步</span><strong>12<span>:</span>30</strong><span class="ticket-foot"><span class="tiny-leaf">✳</span> 今天，也有好好出发</span></div>
    <div v-else class="care-note" aria-hidden="true"><span class="note-dot"></span>好好吃饭的第 1 天<span class="note-check">✓</span></div>
  </figure>
</template>

<style scoped>
.welcome-art { position: relative; width: 100%; max-width: 360px; aspect-ratio: 360/330; margin: auto; flex: none; }
.landscape { display: block; width: 100%; height: 100%; }
.art-pet { position: absolute; width: 55%; height: 57%; left: 9%; bottom: 10%; object-fit: contain; transform: rotate(-6deg); }
.care .art-pet { width: 38%; height: 44%; left: auto; right: -2%; bottom: 4%; transform: rotate(8deg); }
.activity-ticket { position: absolute; right: 0; bottom: 27%; display: grid; gap: 12px; width: 46%; padding: 15px 12px 17px; border-radius: 3px; background: #fffefa; color: #3f5637; box-shadow: 1px 5px 13px #546c3d15; transform: rotate(8deg); clip-path: polygon(0 0,100% 0,100% 96%,94% 100%,87% 96%,80% 100%,73% 96%,66% 100%,59% 96%,52% 100%,45% 96%,38% 100%,31% 96%,24% 100%,17% 96%,10% 100%,0 96%); }
.ticket-caption { font-size: 11px; }
.activity-ticket strong { font: 500 clamp(27px,8vw,39px)/1 'Trebuchet MS', sans-serif; letter-spacing: -1px; }
.activity-ticket strong span { padding-inline: 2px; }
.ticket-foot { padding-top: 8px; border-top: 1px dashed #d8dfd1; white-space: nowrap; color: #7a886e; font-size: 8px; }
.tiny-leaf { margin-right: 4px; }
.care-note { position: absolute; left: 8%; bottom: 4%; display: flex; align-items: center; gap: 8px; padding: 12px 15px; background: #fffefa; border-radius: 7px; box-shadow: 0 6px 15px #354a3d0c; color: #4f6551; font-size: 11px; transform: rotate(-6deg); }
.note-dot { width: 7px; height: 7px; border-radius: 50%; background: #8ba56e; }
.note-check { margin-left: 15px; color: #719555; }
</style>
