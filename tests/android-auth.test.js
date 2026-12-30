import assert from 'node:assert/strict'
import test from 'node:test'

globalThis.androidBridge = {}
globalThis.Capacitor = {
  getPlatform: () => 'android',
  PluginHeaders: [{ name: 'DemoSession', methods: ['read', 'save'].map(name => ({ name, rtype: 'promise' })) }],
}
globalThis.location = { origin: 'http://localhost:4173' }
const { createAuth } = await import('../src/data/auth.js')

const demo = { id: '11', username: 'dev:quick-entry', pet: { name: '团团' } }
const regular = { id: '22', username: 'buddy' }

function setup(t) {
  let savedId = ''
  globalThis.Capacitor.nativePromise = async (plugin, method, options) => {
    assert.equal(plugin, 'DemoSession')
    if (method === 'read') return { id: savedId }
    assert.equal(method, 'save')
    await new Promise(resolve => setImmediate(resolve))
    savedId = options.id
  }
  t.after(() => { delete globalThis.Capacitor.nativePromise })
  const server = { session: null, logins: 0, enabled: true, offline: false }
  t.mock.method(globalThis, 'fetch', async (url, { headers }) => {
    const reply = (data, status = 200) => Response.json({ code: status, data }, { status })
    const path = new URL(url).pathname
    if (server.offline) throw new TypeError('offline')
    if (path === '/api/auth/csrf') return reply({ token: 'token', headerName: 'X-CSRF-TOKEN' })
    const id = headers.get('X-User-Id')
    if (id && server.session && id !== server.session.id) return reply(null, 401)
    switch (path) {
      case '/api/auth/dev-login':
        server.logins++
        if (!server.enabled) return reply(null, 404)
        if (server.pending) await server.pending()
        server.session = demo
        return reply(demo)
      case '/api/auth/login':
        server.session = regular
        return reply(regular)
      case '/api/auth/logout':
        server.session = null
        return reply(null)
      case '/api/auth/me':
        return server.session ? reply(server.session) : reply(null, 401)
      case '/api/inventory':
        if (server.session && server.missing) return reply(null, 404)
        return server.session ? reply({ items: [] }) : reply(null, 401)
      default: throw new Error(path)
    }
  })
  return server
}

test('Android 冷启动优先沿用有效会话，失效时恢复上次手动选择的体验账号', async t => {
  const server = setup(t)
  await createAuth().restore()
  assert.equal(server.logins, 0)
  await createAuth().developmentLogin()
  await createAuth().restore()
  assert.equal(server.logins, 1)
  server.session = null
  const app = createAuth()
  await app.restore()
  assert.equal(app.user.value?.id, demo.id)
  assert.equal(app.restoring.value, false)
  assert.equal(server.logins, 2)
})

test('回到前台时并发刷新只恢复一次体验会话', async t => {
  const server = setup(t)
  const app = createAuth()
  await app.developmentLogin()
  server.session = null
  const read = app.forUser(demo.id)
  const results = await Promise.all([read('/api/inventory'), read('/api/inventory')])
  assert.deepEqual(results, [{ items: [] }, { items: [] }])
  assert.equal(app.user.value.id, demo.id)
  assert.equal(server.logins, 2)
})

test('主动退出和切换普通账号后不再恢复体验账号', async t => {
  const server = setup(t)
  const app = createAuth()
  await app.developmentLogin()
  await app.logout()
  await createAuth().restore()
  assert.equal(server.logins, 1)
  await app.developmentLogin()
  await app.login({ username: 'buddy', password: 'test-only' })
  server.session = null
  await createAuth().restore()
  assert.equal(server.logins, 2)
})

test('恢复成功后读取的资源不存在时保留会话', async t => {
  const server = setup(t)
  const app = createAuth()
  await app.developmentLogin()
  server.session = null
  server.missing = true
  await assert.rejects(app.forUser(demo.id)('/api/inventory'), { status: 404 })
  assert.equal(app.user.value?.id, demo.id)
})

test('体验会话失效时不会自动重放写操作', async t => {
  const server = setup(t)
  const app = createAuth()
  await app.developmentLogin()
  server.session = null
  await assert.rejects(app.forUser(demo.id)('/api/inventory', { method: 'POST' }), { status: 401 })
  assert.equal(app.user.value?.id, demo.id)
  assert.equal(server.logins, 2)
})

test('退出登录时正在恢复的体验会话不能在退出后重新生效', async t => {
  const server = setup(t)
  const app = createAuth()
  await app.developmentLogin()
  server.session = null
  const started = Promise.withResolvers()
  const finish = Promise.withResolvers()
  server.pending = () => { started.resolve(); return finish.promise }
  const refresh = app.forUser(demo.id)('/api/inventory')
  await started.promise
  const logout = app.logout()
  await new Promise(resolve => setImmediate(resolve))
  finish.resolve()
  await Promise.allSettled([refresh])
  await logout
  const reopened = createAuth()
  await reopened.restore()
  assert.equal(reopened.user.value, null)
  assert.equal(server.session, null)
})

test('冷启动发现有效的普通账号后清除旧的体验选择', async t => {
  const server = setup(t)
  await createAuth().developmentLogin()
  server.session = regular
  const app = createAuth()
  await app.restore()
  assert.equal(app.user.value.id, regular.id)
  server.session = null
  await assert.rejects(app.forUser(regular.id)('/api/inventory'), { status: 401 })
  await createAuth().restore()
  assert.equal(server.logins, 1)
})

test('其他页面切换了账号时，旧请求不能覆盖当前会话', async t => {
  const server = setup(t)
  const app = createAuth()
  await app.developmentLogin()
  server.session = regular
  await assert.rejects(app.forUser(demo.id)('/api/inventory'), { status: 401 })
  assert.equal(server.session, regular)
  assert.equal(app.user.value, null)
})

test('断网时不尝试登录，体验入口关闭后停止自动尝试', async t => {
  const server = setup(t)
  await createAuth().developmentLogin()
  server.session = null
  server.offline = true
  await createAuth().restore()
  assert.equal(server.logins, 1)
  server.offline = false
  server.enabled = false
  await createAuth().restore()
  assert.equal(server.logins, 2)
  await createAuth().restore()
  assert.equal(server.logins, 2)
})
