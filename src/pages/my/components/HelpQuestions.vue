<script setup>
import { computed, ref, watch } from 'vue'
import { findHelpGroup, helpGroups, searchHelp } from '../../../data/help.js'

const props = defineProps({ topic: { type: String, required: true } })
const group = ref(findHelpGroup(props.topic) || helpGroups[0])
const query = ref('')
const keyword = computed(() => query.value.trim())
const list = computed(() => {
  if (keyword.value) return searchHelp(keyword.value)
  const items = group.value.items
  const direct = items.find(item => item.id === props.topic)
  return direct ? [direct, ...items.filter(item => item !== direct)] : items
})
const expanded = ref(list.value[0].id)
watch(list, items => { expanded.value = keyword.value ? '' : items[0]?.id })
</script>

<template>
  <div>
    <label class="search">
      <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="10" cy="10" r="7" /><path d="m15 15 6 6" /></svg>
      <input v-model="query" type="search" aria-label="搜索答疑" placeholder="搜索问题或关键词" />
    </label>
    <div v-if="!keyword" class="categories" role="group" aria-label="问题分类">
      <button v-for="item in helpGroups" :key="item.id" type="button" :aria-pressed="group.id === item.id" @click="group = item">
        {{ item.name }}
      </button>
    </div>
    <div v-if="list.length" class="answers">
      <div v-for="item in list" :key="item.id" class="question">
        <button type="button" :aria-expanded="expanded === item.id" :aria-controls="'help-' + item.id"
          @click="expanded = expanded === item.id ? '' : item.id">
          {{ item.question }}
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14" /><path v-if="expanded !== item.id" d="M12 5v14" /></svg>
        </button>
        <div v-show="expanded === item.id" :id="'help-' + item.id" class="answer">
          <dl v-if="item.costs">
            <div v-for="[action, amount] in item.costs" :key="action">
              <dt>{{ action }}</dt><dd>{{ amount }}%</dd>
            </div>
          </dl>
          {{ item.answer }}
        </div>
      </div>
    </div>
    <p v-else role="status">没有找到相关问题，换个关键词试试。</p>
  </div>
</template>

<style scoped>
.search, .answers, .categories button { background: white; border: 1px solid var(--line); border-radius: 16px; }
.search { display: flex; align-items: center; gap: 10px; color: var(--muted); padding: 0 14px; margin-bottom: 14px; }
svg { width: 19px; flex: none; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; }
.search input { width: 100%; min-width: 0; min-height: 44px; padding: 0; font-size: 16px; border: 0; color: var(--ink); background: transparent; }
.search input::placeholder { font-size: 14px; color: var(--muted); }
.categories { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px 6px; margin-bottom: 16px; }
.categories button { padding: 0; min-height: 39px; font-size: 14px; border-radius: 12px; }
.categories button[aria-pressed="true"] { background: var(--deep-leaf); color: white; font-weight: bold; border-color: transparent; }
.answers { padding-inline: 14px; box-shadow: 0 3px 9px #2639220a; }
.question + .question { border-top: 1px solid var(--line); }
.question button { display: flex; align-items: center; justify-content: space-between; width: 100%; gap: 6px; padding: 14px 0; text-align: left; font-weight: 700; background: transparent; }
.question svg, .question button[aria-expanded="true"], dd { color: var(--deep-leaf); }
.answer { padding-bottom: 14px; font-size: 14px; line-height: 1.7; color: var(--muted); }
dl { margin: 0 0 10px; padding: 9px 12px; color: var(--ink); background: var(--sage); border-radius: 12px; }
dl div { display: flex; justify-content: space-between; line-height: 2; }
dd { margin: 0; font-weight: 700; font-variant-numeric: tabular-nums; }
p { text-align: center; color: var(--muted); font-size: 14px; }
@media (max-width: 350px) { .categories button { font-size: 13px; } }
</style>
