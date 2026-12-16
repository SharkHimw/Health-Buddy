<script setup>
import privacyIcon from '../../../assets/privacy.svg'
import recordIcon from '../../../assets/record.svg'
import userIcon from '../../../assets/user.svg'

const emit = defineEmits(['action'])
defineProps({ busy: Boolean })

const settings = [
  { action: 'manage-records', label: '健康记录管理', description: '查看与删除个人记录', icon: recordIcon },
  { action: 'privacy', label: '权限与隐私', description: '自动计步与统计卡片轮播', icon: privacyIcon },
  { action: 'account', label: '账号与安全', description: '登录与账号设置', icon: userIcon },
]
</script>

<template>
  <section class="settings" aria-label="账号与隐私设置">
    <ul class="my-card settings-list">
      <li v-for="item in settings" :key="item.action">
        <button type="button" @click="emit('action', item.action, item.label)">
          <img :src="item.icon" alt="" />
          <span class="copy">
            <strong>{{ item.label }}</strong>
            <small>{{ item.description }}</small>
          </span>
          <span class="chevron" aria-hidden="true"></span>
        </button>
      </li>
    </ul>
    <button type="button" class="logout" :disabled="busy" @click="emit('action', 'logout', '退出登录')">{{ busy ? '正在退出…' : '退出登录' }}</button>
  </section>
</template>

<style scoped>
.settings { text-align: center; }
.settings-list { margin: 0; padding: 2px 14px; list-style: none; }
.settings-list li + li { border-top: 1px solid #dce3d6; }
.settings-list button {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 13px;
  width: 100%;
  min-height: 49px;
  padding: 6px 3px;
  background: transparent;
  text-align: left;
}
.settings-list img { width: 22px; height: 22px; object-fit: contain; }
.copy { display: grid; }
.copy strong { font-size: 15px; font-weight: 800; }
.copy small { color: var(--muted); font-size: 12px; }
.settings-list .chevron { color: var(--muted); }
.logout {
  min-height: 38px;
  margin-top: 6px;
  padding: 4px 10px;
  color: var(--muted);
  background: transparent;
  font-size: 13px;
}
.logout:disabled { opacity: .65; cursor: wait; }
</style>
