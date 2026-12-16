<script setup>
import { computed, ref } from 'vue'
import HealthSheet from '../../../components/shared/HealthSheet.vue'
import { growthProgress, stages } from '../../../data/growth.js'

const props = defineProps({ total: { type: Number, required: true }, active: Boolean })
const emit = defineEmits(['change'])
const sheet = ref(null)
const points = ref('')
const preview = computed(() => /^\d{1,6}$/.test(points.value) ? growthProgress(points.value) : null)

function open() {
  points.value = String(props.total)
  sheet.value.show()
}

function apply(value) {
  emit('change', value)
  sheet.value.close()
}
</script>

<template>
  <button type="button" class="growth-trigger" aria-haspopup="dialog" @click="open">
    <span>修改宠物成长点数</span>
    <span>{{ active ? '预览中' : '临时' }} · {{ total }} 点</span>
  </button>
  <HealthSheet ref="sheet" title="修改宠物成长点数" subtitle="仅供预览，刷新后恢复实际点数。" dismissible>
    <form id="growth-preview" @submit.prevent="preview && apply(preview.total)">
      <label for="growth-points">累计成长点数</label>
      <input id="growth-points" v-model="points" type="text" inputmode="numeric" autocomplete="off"
        :aria-invalid="!preview" aria-describedby="growth-result" @focus="$event.target.select()" />
      <p id="growth-result" class="sheet-hint" aria-live="polite">
        {{ preview ? preview.stageLabel + ' · Lv.' + preview.level : '请输入 0 到 999999 之间的整数' }}
      </p>
      <div class="stage-options" role="group" aria-label="快速选择成长阶段">
        <button v-for="stage in stages" :key="stage.id" type="button" class="sheet-button"
          :aria-pressed="preview?.total === stage.start" @click="points = String(stage.start)">
          {{ stage.label }}<br />{{ stage.start }} 点
        </button>
      </div>
    </form>
    <template #footer>
      <button v-if="active" type="button" class="sheet-button" @click="apply(null)">恢复实际点数</button>
      <button type="submit" form="growth-preview" class="sheet-button primary" :disabled="!preview">应用预览</button>
    </template>
  </HealthSheet>
</template>

<style scoped>
.growth-trigger {
  display: flex;
  justify-content: space-between;
  align-items: center;
  min-height: 46px;
  margin-bottom: 6px;
  padding: 8px 15px;
  border-radius: 14px;
  color: var(--deep-leaf);
  background: var(--sage);
  font-size: 14px;
  font-weight: 700;
}
.growth-trigger span:last-child { font-size: 12px; font-weight: 500; }
label { font-weight: 700; }
input {
  width: 100%;
  margin-top: 8px;
  padding: 10px 12px;
  border: 1px solid var(--sheet-line);
  border-radius: 12px;
  font-size: 18px;
  color: var(--sheet-ink);
}
input[aria-invalid="true"] + p { color: #93382f; }
.stage-options { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 16px; }
.stage-options .sheet-button { padding-inline: 4px; }
.stage-options [aria-pressed="true"] { box-shadow: inset 0 0 0 2px var(--sheet-action); }
</style>
