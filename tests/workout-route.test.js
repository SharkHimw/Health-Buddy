import { test } from 'node:test'
import assert from 'node:assert/strict'
import { useWorkoutSensors } from '../src/data/workoutSensors.js'
import { createHealthApi } from '../src/api/health.js'

test('保存时保留分段和离线偏好，列表不加载坐标，详情单独读取', async () => {
  const id = 'workout:2026-12-26T07:30:00.000Z:walk'
  const route = { online: false, points: [
    { lat: 31, lng: 121, newSegment: true },
    { lat: 31.01, lng: 121, newSegment: false },
    { lat: 31.02, lng: 121, newSegment: true },
  ] }
  let reads = 0
  const api = createHealthApi(async (path, options) => {
    if (options?.method === 'POST') {
      const data = JSON.parse(options.body)
      assert.deepEqual(data.route, route)
      return { id, hasRoute: true }
    }
    if (path.startsWith('/api/workouts/route?')) {
      assert.equal(new URL(path, 'https://localhost').searchParams.get('id'), id)
      reads++
      return route
    }
    return path === '/api/workouts' ? [{ id, hasRoute: true }] : []
  })
  const saved = await api.saveEntry({ kind: 'workout', type: 'walk', id, route })
  assert.equal(saved.hasRoute, true)
  const [entry] = (await api.read()).entries
  assert.equal(entry.route, undefined)
  assert.equal(reads, 0)
  assert.deepEqual(await api.workoutRoute(entry.id), route)
  assert.equal(reads, 1)
})

test('损坏的历史坐标不交给地图绘制', async () => {
  const api = createHealthApi(async () => ({ points: [{ lat: 91, lng: 0, newSegment: true }] }))
  await assert.rejects(api.workoutRoute('bad-route'), /路线数据无效/)
})

function simulate(t) {
  const old = ['window', 'document', 'navigator'].map(key => [key, Object.getOwnPropertyDescriptor(globalThis, key)])
  const watches = new Map()
  let now = 100000
  let id = 0
  t.mock.method(Date, 'now', () => now)
  globalThis.window = { isSecureContext: true }
  globalThis.document = { hidden: false }
  Object.defineProperty(globalThis, 'navigator', { configurable: true, value: { geolocation: {
    watchPosition(send, error) { watches.set(++id, { send, error }); return id },
    clearWatch(key) { watches.delete(key) },
  } } })
  const sensors = useWorkoutSensors(() => sensors.stop())
  t.after(() => {
    sensors.reset()
    for (const [key, descriptor] of old) {
      if (descriptor) Object.defineProperty(globalThis, key, descriptor)
      else delete globalThis[key]
    }
  })
  sensors.start(false)
  function point(offset, options = {}, delta = 2000) {
    now += delta
    watches.get(id).send({ timestamp: now, coords: {
      latitude: 31 + offset / 111195, longitude: 121, speed: 2, accuracy: 4, ...options,
    } })
  }
  return { sensors, point, watches }
}

test('步行和跑步只绘制有效计程点，慢走小步累计并过滤静止漂移和跳点', t => {
  const { sensors, point } = simulate(t)
  point(0)
  point(2)
  point(5)
  point(10, { speed: 0 })
  point(500)
  point(11)
  assert.deepEqual(sensors.route.map(p => p.newSegment), [true, false, false])
  assert.equal(sensors.route.at(-1).lat, 31 + 11 / 111195)
  assert.equal(sensors.distanceKm.value.toFixed(3), '0.011')
})

test('暂停释放监听，继续时新开一段，结束清空轨迹', t => {
  const { sensors, point, watches } = simulate(t)
  point(0)
  point(6)
  const stale = watches.get(1)
  sensors.stop()
  assert.equal(watches.size, 0)
  sensors.start(false)
  stale.error({ code: 1 })
  assert.equal(sensors.status.value, 'waiting')
  point(100)
  point(107)
  assert.deepEqual(sensors.route.map(p => p.newSegment), [true, false, true, false])
  assert.equal(sensors.distanceKm.value.toFixed(3), '0.013')
  sensors.reset()
  assert.equal(sensors.route.length, 0)
  assert.equal(watches.size, 0)
  assert.equal(sensors.distanceKm.value, null)
})

test('未授权、精度不足、过期和中断均不会产生虚假跨段距离', t => {
  const { sensors, point, watches } = simulate(t)
  watches.get(1).error({ code: 1 })
  assert.equal(sensors.status.value, 'denied')
  assert.equal(sensors.route.length, 0)
  point(0)
  point(10, { accuracy: 36 })
  assert.equal(sensors.status.value, 'weak')
  point(16)
  point(17, {}, 0)
  point(80, {}, 31000)
  watches.get(1).error({ code: 3 })
  point(90)
  assert.deepEqual(sensors.route.map(p => p.newSegment), [true, true, true, true])
  assert.equal(sensors.distanceKm.value, null)
})
