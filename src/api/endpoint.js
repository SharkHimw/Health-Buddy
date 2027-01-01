// Capacitor serves bundled files on :4173. The mobile API uses the same HTTPS
// hostname on 443 so the session cookie remains same-site in Android WebView.
const origin = globalThis.location?.origin ?? ''
const android = globalThis.Capacitor?.getPlatform?.() === 'android'
const mobile = android && /^https:\/\/[a-z0-9-]+(?:\.[a-z0-9-]+)+\.ts\.net:4173$/i.test(origin)
const adb = android && origin === 'http://localhost:4173'
export const androidDebug = mobile || adb

const apiOrigin = mobile ? 'https://' + new URL(origin).hostname : adb ? 'http://localhost:8081' : ''

export function apiUrl(path) {
  return apiOrigin && path?.startsWith('/api/') ? apiOrigin + path : path
}
