import { onMounted, onUnmounted, ref, watch } from 'vue'

export function dueReminder(item, minute) {
  if (!item || item.generated || item.unavailable || item.done || item.range.offset || item.range.start !== minute) return null
  return { title: item.title, start: item.start, end: item.end }
}

export function useScheduleReminders(schedule) {
  const key = `health-buddy.reminders.v1.user.${schedule.userId}`
  const lastKey = key + '.last'
  const mode = ref('app')
  const issue = ref('')
  const busy = ref(false)
  const popup = ref(null)
  const visible = ref(false)
  let last = ''
  let disposed = false

  function readMode() {
    try {
      const saved = localStorage.getItem(key)
      mode.value = ['off', 'system'].includes(saved) ? saved : 'app'
    } catch {
      issue.value = '提醒设置仅在本次打开时生效。'
    }
  }

  async function changeMode(value) {
    issue.value = ''
    if (value === 'system') {
      busy.value = true
      try {
        if (!window.isSecureContext || !window.Notification || !navigator.serviceWorker
          || await Notification.requestPermission() !== 'granted') throw new Error()
        await navigator.serviceWorker.register('/schedule-reminders.js')
      } catch {
        value = 'app'
        issue.value = '系统通知不可用，请检查网站通知权限。已改为应用内提醒。'
      } finally {
        busy.value = false
      }
    }
    if (disposed) return
    mode.value = value
    try {
      localStorage.setItem(key, value)
    } catch {
      issue.value = '提醒设置仅在本次打开时生效。'
    }
  }

  function syncMode(event) {
    if (event.key === key || event.key === null) readMode()
  }

  function updateVisibility() {
    visible.value = !document.hidden
  }

  onMounted(() => {
    readMode()
    updateVisibility()
    if (mode.value === 'system' && window.Notification?.permission !== 'granted') {
      mode.value = 'app'
      issue.value = '系统通知权限已关闭，当前仅在应用内提醒。'
    }
    document.addEventListener('visibilitychange', updateVisibility)
    window.addEventListener('storage', syncMode)
  })
  onUnmounted(() => {
    disposed = true
    document.removeEventListener('visibilitychange', updateVisibility)
    window.removeEventListener('storage', syncMode)
  })

  // 复用时间表的分钟时钟和用餐优先规则。跨夜续段不再提醒一次。
  watch([schedule.current, schedule.minutesNow, schedule.today, mode, visible], async ([item, minute, day, setting, foreground]) => {
    if (!item || item.done || setting === 'off' || popup.value?.key !== item.key) popup.value = null
    const reminder = dueReminder(item, minute)
    if (!reminder || setting === 'off' || (!foreground && setting !== 'system')) return
    const token = [day, item.id, item.start].join(':')
    if (last === token) return
    try {
      if (localStorage.getItem(lastKey) === token) return
      localStorage.setItem(lastKey, token)
    } catch {
      // 禁用本地存储时，仍可在本次打开期间去重。
    }
    last = token
    if (foreground) {
      popup.value = { ...reminder, key: item.key }
      return
    }
    try {
      const registration = await navigator.serviceWorker.getRegistration()
      if (disposed || mode.value !== 'system' || schedule.current.value?.key !== item.key) return
      await registration.showNotification('时间表提醒', {
        body: `${item.start}–${item.end}  ${item.title}`, tag: 'health-buddy-schedule',
      })
    } catch {
      if (disposed || mode.value !== 'system') return
      // 通知发送失败时仍允许用户在开始分钟内返回页面查看提醒。
      if (last === token) last = ''
      try {
        if (localStorage.getItem(lastKey) === token) localStorage.removeItem(lastKey)
      } catch { /* 浏览器不允许本地存储。 */ }
      mode.value = 'app'
      issue.value = '未能发送系统通知，本次已改为应用内提醒。'
    }
  }, { flush: 'post' })
  return { mode, changeMode, popup, issue, busy }
}
