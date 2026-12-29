import assert from 'node:assert/strict'
import test from 'node:test'
import config from '../android/app/src/debug/assets/capacitor.config.json' with { type: 'json' }

const { androidScheme, hostname } = config.server
const origin = androidScheme + '://' + hostname

test('仅 Android 调试包通过本机后端加载 API 和头像', async t => {
  t.after(() => {
    delete globalThis.Capacitor
    delete globalThis.location
  })
  globalThis.location = { origin }
  const preview = await import('../src/api/endpoint.js?preview')
  assert.equal(preview.androidDebug, false)
  assert.equal(preview.apiUrl('/api/auth/me'), '/api/auth/me')

  globalThis.Capacitor = { getPlatform: () => 'android' }
  const debug = await import('../src/api/endpoint.js?debug')
  assert.equal(debug.androidDebug, true)
  for (const path of ['/api/auth/csrf', '/api/workouts?limit=10', '/api/avatars/1/test.png']) {
    assert.equal(debug.apiUrl(path), 'http://localhost:8081' + path)
  }
  assert.equal(debug.apiUrl('blob:preview'), 'blob:preview')
  assert.equal(debug.apiUrl('/assets/logo.svg'), '/assets/logo.svg')

  globalThis.location = { origin: 'https://localhost' }
  const release = await import('../src/api/endpoint.js?release')
  assert.equal(release.androidDebug, false)
  assert.equal(release.apiUrl('/api/auth/me'), '/api/auth/me')
})
