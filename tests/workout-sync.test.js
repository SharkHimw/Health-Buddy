import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { test } from 'node:test'
import { createSSRApp } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { createWorkoutApi } from '../src/api/workouts.js'
import { createWorkoutSync } from '../src/data/workoutSync.js'
import { createHealthLog } from '../src/data/healthLog.js'

const entry = (id = 'workout:run-1', type = 'run') => ({
  id, kind: 'workout', type, label: type === 'run' ? '跑步' : '步行',
  startedAt: '2026-11-18T01:00:00.000Z', at: '2026-11-18T01:00:00.000Z',
  elapsedSeconds: 120, distanceKm: null, estimatedCalories: null, source: '浏览器计时',
})

async function apiServer(t, handler) {
  const server = createServer(handler)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  t.after(() => new Promise(resolve => { server.close(resolve); server.closeAllConnections() }))
  const base = `http://127.0.0.1:${server.address().port}`
  return (path, options) => fetch(base + path, options)
}

test('POST sends only workout fields, and the page state comes from a subsequent server GET', async t => {
  const saved = new Map()
  const requests = []
  const fetchImpl = await apiServer(t, async (req, res) => {
    requests.push(`${req.method} ${req.url}`)
    res.setHeader('Content-Type', 'application/json')
    if (req.method === 'POST') {
      let body = ''
      for await (const chunk of req) body += chunk
      const payload = JSON.parse(body)
      assert.deepEqual(Object.keys(payload).sort(), ['at', 'distanceKm', 'elapsedSeconds', 'estimatedCalories', 'id', 'startedAt', 'type'])
      assert.equal(payload.distanceKm, null)
      saved.set(payload.id, { ...payload, label: '后端生成的跑步名称', receivedAt: '2026-11-18T02:00:00Z' })
      res.end(JSON.stringify({ code: 200, message: 'success', data: saved.get(payload.id) }))
    } else {
      res.end(JSON.stringify({ code: 200, message: 'success', data: [...saved.values()] }))
    }
  })
  const sync = createWorkoutSync({ api: createWorkoutApi({ fetchImpl }) })
  const result = await sync.upload(entry())
  assert.equal(result.uploaded, 1)
  assert.equal(sync.records.value[0].label, '后端生成的跑步名称')
  assert.ok(sync.records.value[0].receivedAt)
  assert.deepEqual(requests, ['POST /api/workouts', 'GET /api/workouts'])
})

test('activity filters are encoded in GET query parameters', async () => {
  let requested
  const api = createWorkoutApi({ fetchImpl: async url => {
    requested = url
    return Response.json({ code: 200, message: 'success', data: [] })
  } })
  assert.deepEqual(await api.list('walk'), [])
  assert.equal(requested, '/api/workouts?type=walk')
})

test('HTTP errors, business errors, malformed JSON and wrong list shape are reported', async () => {
  for (const response of [
    Response.json({ code: 400, message: '时长不正确', data: null }, { status: 400 }),
    Response.json({ code: 400, message: '时长不正确', data: null }),
    new Response('<html>bad gateway</html>', { status: 502 }),
    Response.json({ code: 200, data: null }),
  ]) {
    const api = createWorkoutApi({ fetchImpl: async () => response })
    await assert.rejects(api.list())
  }
})

test('requests have a timeout and release their loading state', async t => {
  const fetchImpl = await apiServer(t, () => {})
  const sync = createWorkoutSync({ api: createWorkoutApi({ fetchImpl, timeoutMs: 20 }) })
  assert.equal(await sync.refresh(), false)
  assert.match(sync.error.value, /超时/)
  assert.equal(sync.loading.value, false)
})

test('failed auto-upload keeps the existing local record and can be retried with the same ID', async () => {
  const storage = new Map()
  globalThis.localStorage = { getItem: key => storage.get(key), setItem: (key, value) => storage.set(key, value) }
  let log
  await renderToString(createSSRApp({ setup() { log = createHealthLog(); return () => null } }))
  const saved = log.saveWorkout(entry())
  assert.ok(saved.id)
  const ids = []
  let offline = true
  const api = { save: async record => { ids.push(record.id); if (offline) throw Error('无法连接后端'); return record }, list: async () => [] }
  const sync = createWorkoutSync({ api })
  assert.equal((await sync.upload(saved)).failed.length, 1)
  assert.equal(log.entries.value.length, 1)
  assert.equal(sync.uploading.value, false)
  offline = false
  assert.equal((await sync.uploadAll(log.entries.value)).uploaded, 1)
  assert.deepEqual(ids, [saved.id, saved.id])
  assert.equal(sync.error.value, '')
})

test('uploadAll skips meals and unsupported activities; partial failures can be retried', async () => {
  const attempted = []
  let failWalk = true
  const api = { save: async record => {
    attempted.push(record.id)
    if (record.type === 'walk' && failWalk) throw Error('暂时无法上传')
    return record
  }, list: async () => [] }
  const sync = createWorkoutSync({ api })
  const records = [entry('run'), entry('walk', 'walk'), { id: 'meal', kind: 'meal' }, entry('bike', 'bike')]
  const result = await sync.uploadAll(records)
  assert.equal(result.uploaded, 1)
  assert.deepEqual(result.failed.map(record => record.id), ['walk'])
  assert.deepEqual(attempted, ['run', 'walk'])
  failWalk = false
  assert.equal((await sync.uploadAll(result.failed)).uploaded, 1)
  assert.equal(sync.error.value, '')
})

test('a stale list response cannot replace a newer type filter', async () => {
  let resolveOld
  const api = { list: type => type === 'run'
    ? new Promise(resolve => { resolveOld = resolve }) : Promise.resolve([entry('walk', 'walk')]) }
  const sync = createWorkoutSync({ api })
  const old = sync.refresh('run')
  await sync.refresh('walk')
  resolveOld([entry('run')])
  await old
  assert.equal(sync.records.value[0].type, 'walk')
  assert.equal(sync.loading.value, false)
})

test('empty local history uploads nothing and keeps a useful empty server list', async () => {
  let posts = 0
  const sync = createWorkoutSync({ api: { save: async () => posts++, list: async () => [] } })
  const result = await sync.uploadAll([])
  assert.equal(result.uploaded, 0)
  assert.equal(posts, 0)
  await sync.refresh()
  assert.deepEqual(sync.records.value, [])
})
