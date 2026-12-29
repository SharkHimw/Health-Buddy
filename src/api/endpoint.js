// Android debug uses the preview origin for bundled assets and adb reverse for Spring.
export const androidDebug = globalThis.Capacitor?.getPlatform?.() === 'android'
  && globalThis.location?.origin === 'http://localhost:4173'

export function apiUrl(path) {
  return androidDebug && path?.startsWith('/api/') ? 'http://localhost:8081' + path : path
}
