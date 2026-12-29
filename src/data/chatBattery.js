import { computed, ref, watch } from 'vue'

export function useChatBattery(api, visible) {
  const battery = ref(null)
  const failure = ref('')
  const charging = ref(false)
  const seconds = ref(0)
  const offline = computed(() => battery.value != null && battery.value.level < 4)
  const countdown = computed(() => {
    const n = seconds.value
    return [Math.floor(n / 3600), Math.floor(n % 3600 / 60), n % 60]
      .map(x => String(x).padStart(2, '0')).join(':')
  })
  let deadline = 0
  let serial = 0

  async function refresh(recharge = false) {
    if (!api.battery || charging.value) return
    const current = ++serial
    charging.value = recharge
    try {
      const value = await (recharge ? api.recharge() : api.battery())
      if (current !== serial) return
      if (!Number.isInteger(value?.level) || !Number.isInteger(value.resetInSeconds)) throw new Error('暂时无法读取电量')
      battery.value = value
      seconds.value = value.resetInSeconds
      deadline = performance.now() + seconds.value * 1000
      failure.value = ''
    } catch (error) {
      if (current === serial) failure.value = error.message || '电量同步失败，请重试。'
    } finally {
      if (current === serial) charging.value = false
    }
  }

  function requirePower(cost) {
    if (!failure.value && battery.value && battery.value.level < cost && seconds.value > 0) {
      throw new Error('这次需要 ' + cost + '% 电量。点顶部电池查看备用电量。')
    }
  }

  watch(visible, (open, _, onCleanup) => {
    if (!open || !api.battery) return
    refresh()
    const sync = () => { if (!document.hidden) refresh() }
    const timer = setInterval(() => {
      if (seconds.value <= 0) return
      seconds.value = Math.max(0, Math.ceil((deadline - performance.now()) / 1000))
      if (!seconds.value) sync()
    }, 1000)
    const poll = setInterval(sync, 60000)
    document.addEventListener('visibilitychange', sync)
    onCleanup(() => {
      clearInterval(timer)
      clearInterval(poll)
      document.removeEventListener('visibilitychange', sync)
    })
  })
  return { battery, failure, offline, charging, countdown, refresh, requirePower }
}
