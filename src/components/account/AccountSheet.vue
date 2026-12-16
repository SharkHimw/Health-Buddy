<script setup>
import { ref } from 'vue'
import HealthSheet from '../shared/HealthSheet.vue'
import UserAvatar from '../shared/UserAvatar.vue'

defineProps({ user: { type: Object, required: true }, busy: Boolean })
const emit = defineEmits(['edit', 'logout'])
const sheet = ref(null)
defineExpose({ open: () => sheet.value.show() })
function edit() {
  sheet.value.close()
  emit('edit')
}
function formatDate(value) {
  return value ? new Date(value).toLocaleDateString('zh-CN') : '未记录'
}
</script>

<template>
  <HealthSheet ref="sheet" title="账号与安全" subtitle="管理你在健康伙伴中的身份" :busy="busy">
    <div class="account-badge"><UserAvatar class="account-avatar" :src="user.avatarUrl" :name="user.nickname" /><div><h3>{{ user.nickname }}</h3><p>账号状态 · {{ user.status === 'ACTIVE' ? '正常' : '已停用' }}</p></div></div>
    <dl class="account-details">
      <div><dt>登录账号</dt><dd>{{ user.username }}</dd></div>
      <div><dt>用户编号</dt><dd>{{ user.id }}</dd></div>
      <div><dt>注册日期</dt><dd>{{ formatDate(user.createdAt) }}</dd></div>
    </dl>
    <p class="account-tip">账号用于登录，昵称用于展示。切换账号后，健康记录会随账号分别显示。</p>
    <div class="account-actions">
      <button type="button" class="sheet-button primary" :disabled="busy" @click="edit">编辑资料与头像</button>
      <button type="button" class="sheet-button" :disabled="busy" @click="emit('logout')">{{ busy ? '正在退出…' : '退出登录 / 切换账号' }}</button>
    </div>
  </HealthSheet>
</template>

<style scoped>
.account-badge { display: flex; align-items: center; gap: 14px; padding: 8px 0 24px; }
.account-badge > span { display: grid; place-items: center; width: 56px; height: 56px; flex: none; border-radius: 18px; color: #4d7436; background: #e5eddb; font-size: 24px; font-weight: 700; }
.account-badge h3 { margin: 0 0 4px; font-size: 20px; overflow-wrap: anywhere; }
.account-badge p, .account-tip { color: var(--muted); font-size: 12px; }
.account-details { margin: 0; }
.account-details div { display: flex; justify-content: space-between; gap: 20px; padding: 14px 0; border-top: 1px solid #e0e6da; }
.account-details dt { flex: none; color: var(--muted); }
.account-details dd { margin: 0; text-align: right; overflow-wrap: anywhere; }
.account-tip { margin: 18px 0 24px; line-height: 1.8; }
.account-actions { display: grid; gap: 12px; }
button:disabled { opacity: .65; cursor: wait; }
</style>
