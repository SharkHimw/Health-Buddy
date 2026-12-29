import test from 'node:test'
import assert from 'node:assert/strict'
import { createCircles, progress, house } from '../src/data/campusCircle.js'

test('daily counts, distance and shared house thresholds come from the same circle', () => {
  const circle = { settings: { metric: 'km', goal: 10 }, km: 9.99, myKm: 4, weekly: 11, mine: 3 }
  assert.equal(progress(circle).remaining, 0.01)
  assert.equal(progress(circle).mine, 4)
  circle.settings.metric = 'days'
  assert.equal(progress(circle).mine, 3)
  assert.equal(progress(circle).percent, 100)
  assert.equal(progress(circle).remaining, 0)
  assert.equal(house(4).next.at, 5)
  assert.equal(house(20).current.name, '小花园')
  assert.equal(house(100).next, undefined)
})

test('an older read cannot replace a newly joined circle', async () => {
  let resolve
  const pending = new Promise(done => { resolve = done })
  const empty = { groups: [], current: null, today: '2026-12-28' }
  let first = true
  const store = createCircles(async (path, options) => {
    if (first) { first = false; return pending }
    if (options) {
      assert.equal(path, '/api/circles/join')
      assert.equal(options.method, 'POST')
      assert.deepEqual(JSON.parse(options.body), { code: 'HELLO12345' })
      return 'ok'
    }
    return { ...empty, groups: [{ id: 'g', unread: true }], current: { id: 'g' } }
  })
  const old = store.refresh()
  await store.change('/join', 'POST', { code: 'HELLO12345' })
  resolve(empty)
  await old
  assert.equal(store.current.value.id, 'g')
  assert.equal(store.unread.value, true)
  assert.equal(store.loading.value, false)
})

test('failed reads have a retry and never introduce sample members', async () => {
  let online = false
  const store = createCircles(async () => {
    if (!online) throw new Error('离线')
    return { groups: [], current: null, today: '2026-12-28' }
  })
  await store.refresh()
  assert.equal(store.state.value, null)
  assert.equal(store.error.value, '离线')
  online = true
  await store.refresh()
  assert.equal(store.current.value, null)
  assert.equal(store.error.value, '')
})
