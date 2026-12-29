<script setup>
import { inject, ref } from 'vue'
import { themeKey } from '../../../data/theme.js'
import ThemePicker from './ThemePicker.vue'
import { helpKey } from '../../../data/helpKey.js'
import privacyIcon from '../../../assets/privacy.svg'
import recordIcon from '../../../assets/record.svg'
import userIcon from '../../../assets/user.svg'

const emit = defineEmits(['action'])
defineProps({ busy: Boolean })
const { current } = inject(themeKey)
const openHelp = inject(helpKey, null)
const pickingTheme = ref(false)

const settings = [
  { action: 'manage-records', label: '健康记录管理', icon: recordIcon },
  { action: 'privacy', label: '权限与隐私', icon: privacyIcon },
  { action: 'account', label: '账号与安全', icon: userIcon },
]
</script>

<template>
  <section class="settings" aria-label="设置">
    <ul class="my-card settings-list">
      <li>
        <button type="button" class="setting-link theme-link" aria-haspopup="dialog" @click="pickingTheme = true">
          <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.65">
            <path d="M12 2.5a9.5 9.5 0 1 0 0 19c2 0 2.9-1.7 1.9-3.2l-.5-.8c-.9-1.4 0-3.2 1.7-3.2h2.1c2.8 0 4.3-1.7 4.3-4.1 0-4.1-4.5-7.7-9.5-7.7Z" />
            <g fill="currentColor" stroke="none">
              <circle cx="6.7" cy="12.6" r="1.3" /><circle cx="8.8" cy="8" r="1.3" />
              <circle cx="13.4" cy="6.9" r="1.3" /><circle cx="17.2" cy="9.6" r="1.3" />
            </g>
          </svg>
          <strong>主题配色</strong>
          <span class="theme-value"><i aria-hidden="true"></i>{{ current.name }}</span>
          <span class="chevron" aria-hidden="true"></span>
        </button>
      </li>
      <li v-if="openHelp">
        <button type="button" class="setting-link" aria-haspopup="dialog" @click="openHelp('guides')">
          <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round">
            <path d="M6 3h12a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3h-6l-5 4v-4H6a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3Z" />
            <path d="M9.6 8.7a2.42 2.42 0 1 1 3.9 2c-.9.65-1.5.85-1.5 1.7M12 15h.01" />
          </svg>
          <strong>帮助答疑</strong>
          <span class="chevron" aria-hidden="true"></span>
        </button>
      </li>
      <li v-for="item in settings" :key="item.action">
        <button type="button" class="setting-link" @click="emit('action', item.action, item.label)">
          <img :src="item.icon" alt="" />
          <strong>{{ item.label }}</strong>
          <span class="chevron" aria-hidden="true"></span>
        </button>
      </li>
    </ul>
    <ThemePicker v-if="pickingTheme" @closed="pickingTheme = false" />
    <button type="button" class="logout" :disabled="busy" @click="emit('action', 'logout', '退出登录')">{{ busy ? '正在退出…' : '退出登录' }}</button>
  </section>
</template>

<style scoped>
.settings { text-align: center; }
.settings-list { margin: 0; padding: 2px 14px; list-style: none; }
.settings-list li + li { border-top: 1px solid var(--theme-line, #dce3d6); }
.settings-list li { display: flex; position: relative; align-items: center; min-height: 49px; }
.setting-link { display: flex; width: 100%; align-items: center; gap: 13px; min-height: 44px; padding: 0 22px 0 3px; background: transparent; }
.setting-link::after { position: absolute; inset: 0; content: ''; }
.setting-link img { width: 22px; height: 22px; object-fit: contain; }
.setting-link strong { font-size: 15px; font-weight: 800; }
.setting-link .chevron { position: absolute; right: 3px; color: var(--muted); }
.setting-link svg { width: 22px; height: 22px; color: #111; }
.theme-value { display: flex; align-items: center; gap: 8px; margin-left: auto; color: var(--muted); font-size: 13px; }
.theme-value i { width: 14px; height: 14px; margin-right: 18px; border-radius: 50%; background: var(--deep-leaf); box-shadow: 9px 0 var(--leaf), 18px 0 var(--theme-soft, #d4e3c6); }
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
