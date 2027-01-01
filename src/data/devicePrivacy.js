import { onMounted, onUnmounted, reactive, ref } from 'vue'

export const devicePrivacyKey = Symbol('devicePrivacy')

export function createDevicePrivacy(userId) {
  const key = `health-buddy.device-privacy.user.${userId}`
  const allowed = reactive({ location: true, camera: true })
  const temporary = ref(false)

  function read() {
    try {
      const saved = JSON.parse(localStorage.getItem(key) || '{}')
      allowed.location = saved?.location !== false
      allowed.camera = saved?.camera !== false
      temporary.value = false
    } catch {
      temporary.value = true
    }
  }

  function setAllowed(permission, value) {
    allowed[permission] = value
    try {
      localStorage.setItem(key, JSON.stringify(allowed))
      temporary.value = false
    } catch {
      temporary.value = true
    }
  }

  function sync(event) {
    if (event.key === key || event.key === null) read()
  }

  read()
  onMounted(() => window.addEventListener('storage', sync))
  onUnmounted(() => window.removeEventListener('storage', sync))
  return { userId: String(userId), allowed, setAllowed, temporary }
}
