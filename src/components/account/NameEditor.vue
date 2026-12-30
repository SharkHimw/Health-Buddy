<script setup>
import { computed, nextTick, onUnmounted, reactive, ref, shallowRef, useId } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import PetImage from '../shared/PetImage.vue'
import UserAvatar from '../shared/UserAvatar.vue'
import { prepareAvatar } from '../../data/avatar.js'

const props = defineProps({ busy: Boolean, error: { type: String, default: '' } })
const emit = defineEmits(['save'])
const editor = ref(null)
const formId = useId()
const fileInput = ref(null)
const preparing = ref(false)
const locked = computed(() => props.busy || preparing.value)
const imageError = ref('')
const preview = ref('')
const avatarFile = shallowRef(null)
const draft = reactive({
  userName: '', petName: '', featherColor: '#fffdf9', avatarUrl: null, species: 'GOOSE',
  followSchedule: false, repeatDaily: false,
})
const baseline = ref('')
const confirmExit = computed(() => avatarFile.value || JSON.stringify(draft) !== baseline.value
  ? { title: '放弃设置修改？', message: '修改还未保存，返回后将保留原来的设置。' } : null)
let generation = 0

function clearPreview() {
  if (preview.value) URL.revokeObjectURL(preview.value)
  preview.value = ''
}

async function open(settings) {
  generation++
  clearPreview()
  avatarFile.value = null
  imageError.value = ''
  Object.assign(draft, settings)
  baseline.value = JSON.stringify(draft)
  await nextTick()
  if (fileInput.value) fileInput.value.value = ''
  editor.value.show()
}

async function selectAvatar(event) {
  const file = event.target.files?.[0]
  if (!file) return
  const current = ++generation
  preparing.value = true
  imageError.value = ''
  try {
    const processed = await prepareAvatar(file)
    if (current !== generation) return
    clearPreview()
    avatarFile.value = processed
    preview.value = URL.createObjectURL(processed)
  } catch (failure) {
    if (current === generation) imageError.value = failure.message
  } finally {
    if (current === generation) preparing.value = false
    event.target.value = ''
  }
}

function resetAvatar() {
  clearPreview()
  avatarFile.value = null
  draft.avatarUrl = null
  imageError.value = ''
}

function save() {
  if (locked.value || !draft.userName || !draft.petName) return
  emit('save', { ...draft, avatarFile: avatarFile.value })
}

onUnmounted(() => { generation++; clearPreview() })
defineExpose({ open, close: () => editor.value.close() })
</script>

<template>
  <HealthSheet ref="editor" title="个人与宠物设置" :busy="locked" :confirm-exit="confirmExit" @closed="clearPreview">
    <form :id="formId" class="profile-editor" :aria-busy="locked" @submit.prevent="save">
      <div class="avatar-editor">
        <UserAvatar class="avatar-preview" :src="preview || draft.avatarUrl" :name="draft.userName" />
        <div class="avatar-controls"><button type="button" :disabled="locked" @click="fileInput.click()">{{ preparing ? '正在处理…' : '更换头像' }}</button><button type="button" class="reset-avatar" :disabled="locked || (!draft.avatarUrl && !avatarFile)" @click="resetAvatar">使用默认头像</button><small>JPG / PNG，最大 3MB</small></div>
        <input ref="fileInput" class="avatar-file" type="file" accept="image/jpeg,image/png" aria-label="选择头像图片" :disabled="locked" @change="selectAvatar" />
      </div>
      <p v-if="imageError" class="profile-error" role="alert">{{ imageError }}</p>
      <label>你的昵称 <input v-model.trim="draft.userName" :disabled="locked" required maxlength="40" /></label>
      <label>宠物名字 <input v-model.trim="draft.petName" :disabled="locked" required maxlength="40" /></label>
      <div class="pet-color"><PetImage class="color-preview" pose="awake" :species="draft.species" :color="draft.featherColor" :alt="draft.petName + '的外观预览'" /><div class="color-controls"><label>{{ draft.species === 'GOOSE' ? '羽毛颜色' : '毛色' }} <input v-model="draft.featherColor" :disabled="locked" type="color" /></label><button type="button" class="reset-color" :disabled="locked" @click="draft.featherColor = draft.species === 'CAT' ? '#edcfa7' : '#fffdf9'">恢复原色</button></div></div>
      <div class="schedule-preferences">
        <label class="schedule-switch">
          <span>宠物动作跟随时间表</span>
          <input v-model="draft.followSchedule" type="checkbox" role="switch" :disabled="locked" />
        </label>
        <label class="repeat-preference">
          <span>日常时段默认重复方式</span>
          <select v-model="draft.repeatDaily" :disabled="locked">
            <option :value="false">仅当天</option>
            <option :value="true">每天重复</option>
          </select>
        </label>
      </div>
      <p v-if="error" class="profile-error" role="alert">{{ error }}</p>
    </form>
    <template #footer>
      <button type="button" class="sheet-button" :disabled="locked" @click="editor.requestBack()">取消</button>
      <button type="submit" class="sheet-button primary" :form="formId" :disabled="locked">{{ busy ? '保存中…' : '保存' }}</button>
    </template>
  </HealthSheet>
</template>

<style scoped>
.profile-editor, .profile-editor label { display: grid; gap: 7px; }
.profile-editor { gap: 13px; }
.profile-editor input { width: 100%; min-height: 42px; padding: 7px 10px; border: 1px solid var(--sheet-line); border-radius: 9px; color: var(--sheet-ink); background: #fff; }
.avatar-editor { position: relative; display: flex; align-items: center; gap: 17px; padding: 12px 0; border-bottom: 1px solid var(--theme-line, #dfe5d9); }
.avatar-preview { width: 74px; border: 3px solid #fff; font-size: 28px; }
.avatar-controls { display: grid; justify-items: start; gap: 3px; }
.avatar-controls button { min-height: 30px; padding: 3px 0; color: var(--deep-leaf); background: transparent; font-size: 13px; font-weight: 700; }
.avatar-controls .reset-avatar { color: var(--theme-muted, #87917f); font-size: 11px; font-weight: 400; }
.avatar-controls small { color: var(--theme-muted, #8b9584); font-size: 10px; }
.avatar-file { display: none; }
.pet-color { display: flex; align-items: center; gap: 16px; padding: 8px; border-radius: 14px; background: var(--sage); }
.color-preview { width: 48%; height: 115px; min-width: 0; object-fit: contain; }
.color-controls { display: grid; flex: 1; gap: 6px; }
.color-controls input[type='color'] { cursor: pointer; padding: 3px; }
.reset-color { min-height: 36px; padding: 4px; color: var(--deep-leaf); background: transparent; font-size: 13px; }
.schedule-preferences { padding-inline: 11px; border: 1px solid var(--sheet-line); border-radius: 14px; font-size: 14px; }
.schedule-preferences label { display: flex; min-height: 52px; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 4px 12px; }
.schedule-preferences label + label { border-top: 1px solid var(--sheet-line); }
.schedule-switch { position: relative; cursor: pointer; }
.schedule-switch input {
  appearance: none;
  display: grid;
  flex: none;
  align-items: center;
  width: 48px;
  min-height: 28px;
  padding: 3px;
  border: 1px solid var(--theme-muted, #7c907d);
  border-radius: 20px;
  background: var(--theme-tint, #e3ebe0);
  cursor: pointer;
}
.schedule-switch input::before { width: 20px; height: 20px; border: 1px solid var(--theme-muted, #7c907d); border-radius: 50%; background: white; content: ''; }
.schedule-switch input:checked { border-color: var(--sheet-action); background: var(--sheet-action); justify-items: end; }
.schedule-switch input:disabled { opacity: .55; }
.repeat-preference select { min-height: 48px; padding: 4px; border: 0; border-radius: 8px; background: transparent; color: var(--sheet-action); font-size: 16px; }
.schedule-preferences :is(input, select):focus-visible { outline: 2px solid var(--sheet-action); outline-offset: 1px; }
.profile-error { margin: 0; color: #a0432d; font-size: 13px; }
button:disabled { opacity: .55; cursor: default; }
</style>
