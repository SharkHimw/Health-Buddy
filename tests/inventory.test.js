import test from 'node:test'
import assert from 'node:assert/strict'
import { ref } from 'vue'
import { createInventory } from '../src/data/inventory.js'

const food = { code: 'berries', category: 'food', price: 3, daily: 2, stored: 1, fresh: true }
const hat = { code: 'hat', category: 'outfit', slot: 'head', price: 28, daily: 0, stored: 1 }
const bag = { items: [food, hat], equipped: { head: 'hat' }, fullness: 70, available: 97 }

test('背包合并每日补给与库存，按穿戴槽位显示状态', async () => {
  const inventory = createInventory(async () => bag)
  await inventory.refresh()
  assert.equal(inventory.fresh.value, true)
  assert.equal(inventory.items.value[0].quantity, 3)
  assert.equal(inventory.items.value[1].worn, true)
  assert.equal(inventory.items.value[0].worn, false)
})

test('兑换超时后重试复用请求编号，成功后的下一次兑换使用新编号', async () => {
  const keys = []
  let refreshes = 0
  const shop = { wallet: ref({ available: 97 }), refresh: () => { refreshes++ } }
  const inventory = createInventory(async (url, options) => {
    assert.equal(url, '/api/inventory')
    keys.push(JSON.parse(options.body).key)
    if (keys.length === 1) throw new Error('timeout')
    return bag
  }, shop)
  await assert.rejects(inventory.perform('redeem', food), /timeout/)
  await inventory.perform('redeem', food)
  await inventory.perform('redeem', food)
  assert.equal(keys[0], keys[1])
  assert.notEqual(keys[1], keys[2])
  assert.equal(refreshes, 2)
})

test('迟到的读取不会覆盖刚喂食后的库存和饱食度，饱食时禁止继续喂', async () => {
  let resolve
  const old = new Promise(accept => { resolve = accept })
  const care = { report: ref({ fullness: 70 }), preview: ref(null), refresh() {} }
  const inventory = createInventory((url, options) => options
    ? { ...bag, fullness: 90, items: [{ ...food, daily: 1, fresh: false }] }
    : old, null, care)
  const reading = inventory.refresh()
  await inventory.perform('feed', food)
  resolve(bag)
  await reading
  assert.equal(inventory.items.value[0].quantity, 2)
  assert.equal(inventory.fresh.value, false)
  assert.equal(care.report.value.fullness, 90)
  await assert.rejects(inventory.perform('feed', food), /吃撑/)
  assert.equal(inventory.busy.value, false)
  assert.equal(inventory.loading.value, false)
})
