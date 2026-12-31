import { ref, shallowReactive } from 'vue'
import { createStepDetector } from './steps.js'
import { watchMotion, watchPosition } from './phoneSensors.js'

const radians = Math.PI / 180
const earthRadius = 6371000

function metresBetween(a, b) {
  const lat = (b.latitude - a.latitude) * radians
  const lon = (b.longitude - a.longitude) * radians
  const h = Math.sin(lat / 2) ** 2 +
    Math.cos(a.latitude * radians) * Math.cos(b.latitude * radians) * Math.sin(lon / 2) ** 2
  return 2 * earthRadius * Math.asin(Math.sqrt(Math.min(1, h)))
}

export const locationHints = {
  off: '运动定位已关闭，可在「我的 → 权限与隐私」中开启',
  waiting: '正在获取 GPS 定位…',
  tracking: 'GPS 定位中',
  weak: '定位信号弱，请移至开阔处',
  disabled: '请开启手机定位以记录里程',
  denied: '请在系统设置中允许精确定位以记录里程',
  unavailable: '无法使用定位，仍可记录时长',
}

export function useWorkoutSensors(onInterrupted) {
  const distanceKm = ref(null)
  // 只保存本次运动的有效点。新段起点不与暂停或丢失信号前的位置相连。
  const route = shallowReactive([])
  const steps = ref(null)
  const status = ref('waiting')
  const motionMissing = ref(false)
  let stopMotion
  let stopPosition
  let signalTimer
  let motionTimer

  function stop() {
    clearTimeout(signalTimer)
    clearTimeout(motionTimer)
    stopMotion?.()
    stopPosition?.()
    stopMotion = null
    stopPosition = null
  }

  function start(motionAllowed, locationEnabled = true) {
    stop()
    const resumedAt = Date.now()
    let anchor
    let lastTimestamp = -Infinity
    function append(point, newSegment) {
      anchor = point
      route.push({ lat: point.latitude, lng: point.longitude, newSegment })
    }
    motionMissing.value = !motionAllowed
    if (motionAllowed) {
      const detect = createStepDetector()
      motionTimer = setTimeout(() => { motionMissing.value = true }, 6000)
      stopMotion = watchMotion((magnitude, time) => {
        clearTimeout(motionTimer)
        motionMissing.value = false
        steps.value = (steps.value ?? 0) + detect(magnitude, time)
      })
    }

    function trackSignal(next) {
      status.value = next
      clearTimeout(signalTimer)
      if (next === 'waiting' || next === 'tracking') {
        signalTimer = setTimeout(() => {
          anchor = null
          status.value = 'weak'
        }, 15000)
      }
    }

    trackSignal(locationEnabled ? 'waiting' : 'off')
    stopPosition = watchPosition(point => {
      if (point.status === 'interrupted') return onInterrupted()
      if (point.status) {
        anchor = null
        trackSignal(point.status)
        return
      }
      const { latitude, longitude, accuracy, timestamp, speed } = point
      if (![latitude, longitude, accuracy, timestamp].every(Number.isFinite)
        || Math.abs(latitude) > 90 || Math.abs(longitude) > 180
        || timestamp < resumedAt || timestamp > Date.now() + 1000 || Date.now() - timestamp > 10000
        || timestamp <= lastTimestamp) return
      lastTimestamp = timestamp
      if (accuracy <= 0 || accuracy > 25) {
        anchor = null
        trackSignal('weak')
        return
      }
      trackSignal('tracking')
      if (!anchor || timestamp - anchor.timestamp > 30000) {
        append(point, true)
        return
      }

      const distance = metresBetween(anchor, point)
      const seconds = (timestamp - anchor.timestamp) / 1000
      // 静止时过滤漂移。微小位移先保留起点，避免慢走时每一段都被舍去。
      if (Number.isFinite(speed) && speed < 0.35) {
        // 静止时不让漂移改变路线起点，也不累计静止时间用于速度判断。
        anchor = { ...anchor, timestamp }
        return
      }
      if (distance < Math.max(3, (anchor.accuracy + accuracy) * 0.35)) return
      if (distance / seconds > 10 || speed > 10) return
      distanceKm.value = (distanceKm.value ?? 0) + distance / 1000
      append(point, false)
    }, locationEnabled)
  }

  function reset() {
    stop()
    route.length = 0
    distanceKm.value = null
    steps.value = null
  }

  return { distanceKm, route, steps, status, motionMissing, start, stop, reset }
}
