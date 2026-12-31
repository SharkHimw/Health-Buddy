import { Capacitor, registerPlugin } from '@capacitor/core'

const native = Capacitor.getPlatform() === 'android' && Capacitor.isPluginAvailable('WorkoutSensors')
  ? registerPlugin('WorkoutSensors') : null

export const hasAndroidSettings = Boolean(native)

export async function checkDevicePermissions() {
  if (native) return native.checkPermissions()
  async function query(name) {
    try {
      return (await navigator.permissions.query({ name })).state
    } catch {
      return 'unknown'
    }
  }
  const [location, camera] = await Promise.all([query('geolocation'), query('camera')])
  return { location, camera }
}

export function requestDevicePermission(permission) {
  return native.requestPermissions({ permissions: [permission] })
}

export function openAppSettings() {
  return native.openAppSettings()
}

export async function requestMotionAccess() {
  if (native) return true
  const motion = window.DeviceMotionEvent
  if (!window.isSecureContext || !motion) return false
  return !motion.requestPermission || await motion.requestPermission() === 'granted'
}

export async function prepareWorkout(locationEnabled = true) {
  if (native) {
    if (!locationEnabled) return true
    // 定位授权失败时，加速度计仍可独立工作。
    const permissions = await native.checkPermissions().catch(() => null)
    if (permissions && permissions.location !== 'granted') {
      await requestDevicePermission('location').catch(() => null)
    }
    return true
  }
  return requestMotionAccess()
}

// 日常计步和运动计步共用一个硬件监听，各自决定何时累加。
const motionListeners = new Set()
let motionHandle

function dispatchMotion({ magnitude, time }) {
  if (document.hidden) return
  for (const listener of motionListeners) listener(magnitude, time)
}

function browserMotion(event) {
  const vector = [event.accelerationIncludingGravity, event.acceleration].find(sample =>
    sample && [sample.x, sample.y, sample.z].every(Number.isFinite))
  if (vector) dispatchMotion({ magnitude: Math.hypot(vector.x, vector.y, vector.z), time: event.timeStamp })
}

export function watchMotion(listener) {
  motionListeners.add(listener)
  if (motionListeners.size === 1) {
    if (native) {
      motionHandle = native.addListener('motion', dispatchMotion)
      native.setMotion({ enabled: true }).catch(() => {})
    } else {
      window.addEventListener('devicemotion', browserMotion)
    }
  }
  return () => {
    if (!motionListeners.delete(listener) || motionListeners.size) return
    if (native) {
      native.setMotion({ enabled: false }).catch(() => {})
      motionHandle.then(handle => handle.remove()).catch(() => {})
    } else {
      window.removeEventListener('devicemotion', browserMotion)
    }
  }
}

export function watchPosition(listener, locationEnabled = true) {
  let active = true
  const send = point => {
    if (active && (point.status === 'interrupted' || (locationEnabled && !document.hidden))) listener(point)
  }
  if (native) {
    // 关闭 GPS 后仍需保持运动页常亮，并在应用退到后台时暂停。
    const handle = native.addListener('position', send)
    native.setWorkout({ enabled: true, locationEnabled }).catch(() => send({ status: 'unavailable' }))
    return () => {
      active = false
      native.setWorkout({ enabled: false }).catch(() => {})
      handle.then(subscription => subscription.remove()).catch(() => {})
    }
  }
  if (!locationEnabled) return
  if (!navigator.geolocation || !window.isSecureContext) {
    send({ status: 'unavailable' })
    return
  }
  const id = navigator.geolocation.watchPosition(({ coords, timestamp }) => {
    const { latitude, longitude, accuracy, speed } = coords
    send({ latitude, longitude, accuracy, speed, timestamp })
  }, error => send({ status: error.code === 1 ? 'denied' : 'weak' }), {
    enableHighAccuracy: true, maximumAge: 0, timeout: 15000,
  })
  return () => {
    active = false
    navigator.geolocation.clearWatch(id)
  }
}
