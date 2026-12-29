<script setup>
import { computed } from 'vue'
import artwork from '../../../assets/images/dogandhouse.png'
import { useCircles, house } from '../../../data/campusCircle.js'

const { current, error, state } = useCircles()
const level = computed(() => house(current.value?.total ?? 0))
const emit = defineEmits(['open'])
</script>

<template>
  <section class="house-teaser" aria-label="伙伴共建">
    <div class="copy">
      <h2>伙伴小屋</h2>
      <strong>{{ current?.settings.name || '一起建个小窝吧' }}</strong>
      <p v-if="current">{{ level.next ? '再打卡 ' + (level.next.at - current.total) + ' 人次解锁' + level.next.name : '运动场已解锁' }}</p>
      <p v-else>{{ error ? '伙伴圈暂时无法同步' : state ? '和伙伴一起运动，解锁小屋装饰' : '正在同步伙伴圈…' }}</p>
    </div>
    <img :src="artwork" alt="" />
    <div v-if="current" class="meter">
      <progress :value="current.total" :max="level.next?.at || 100" aria-label="共建进度" />
      {{ current.total }} / {{ level.next?.at || 100 }} 人次
    </div>
    <button type="button" @click="emit('open')">{{ current ? '查看共建进度' : '前往伙伴圈' }} <span aria-hidden="true">›</span></button>
  </section>
</template>

<style scoped>
.house-teaser {
  display:grid; grid-template-columns:minmax(0, 1fr) 40%; align-items:center; gap:8px;
  padding:15px; border:1px solid white; border-radius:28px 12px 18px 18px;
  background:linear-gradient(135deg, var(--theme-wash, #f3f7ee), var(--market-tint));
  box-shadow:var(--market-shadow);
}
.copy { padding-inline-start:4px }
.copy h2 { font-family:inherit; font-size:21px; font-weight:850; color:var(--ink); margin:0 0 7px }
.copy strong { display:block; white-space:nowrap; overflow:hidden; text-overflow:ellipsis }
.copy p { font-size:13px; color:var(--muted); margin-top:4px }
.house-teaser img { width:100%; max-height:128px; object-fit:contain }
.meter { display:flex; gap:12px; align-items:center; grid-column:1/-1; font-size:13px; font-weight:700 }
progress { flex:1; min-width:0; height:9px; border:none; border-radius:10px; overflow:hidden; appearance:none }
progress::-webkit-progress-bar { background:var(--theme-track,#cedcc2) }
progress::-webkit-progress-value { background:var(--deep-leaf); border-radius:10px }
button { grid-column:1/-1; min-height:48px; border-radius:15px; background:var(--deep-leaf); color:white; font-size:16px; font-weight:800; box-shadow:0 3px var(--theme-edge,#395627) }
button span { margin-left:5px }
</style>
