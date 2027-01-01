import assert from 'node:assert/strict'
import test from 'node:test'

test('Tailscale 版使用同站 HTTPS，保留 API 查询参数、头像和本地资源路径', async t => {
  t.after(() => { delete globalThis.Capacitor; delete globalThis.location })
  globalThis.location = { origin: 'https://device.example.ts.net:4173' }
  globalThis.Capacitor = { getPlatform: () => 'android' }
  const app = await import('../src/api/endpoint.js?tailscale')
  assert.equal(app.apiUrl('/api/auth/csrf'), 'https://device.example.ts.net/api/auth/csrf')
  assert.equal(app.apiUrl('/api/workouts?limit=10'), 'https://device.example.ts.net/api/workouts?limit=10')
  assert.equal(app.apiUrl('/api/avatars/1/a.png'), 'https://device.example.ts.net/api/avatars/1/a.png')
  assert.equal(app.apiUrl('blob:local'), 'blob:local')
  assert.equal(app.apiUrl('/assets/logo.svg'), '/assets/logo.svg')
  assert.equal(app.androidDebug, true)
})

test('电脑端与普通浏览器仍然走相对路径', async t => {
  t.after(() => { delete globalThis.location })
  for (const origin of ['http://localhost:5173', 'https://device.example.ts.net:4173']) {
    globalThis.location = { origin }
    const web = await import('../src/api/endpoint.js?web=' + origin)
    assert.equal(web.apiUrl('/api/auth/me'), '/api/auth/me')
    assert.equal(web.androidDebug, false)
  }
})
