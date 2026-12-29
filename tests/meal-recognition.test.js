import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'vite'
import { createSSRApp } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { createMealRecognizer } from '../src/api/mealRecognition.js'
import { createApiClient } from '../src/api/client.js'

test('识别只发送压缩图和本次授权，取消后不会继续上传', async () => {
  const calls = []
  const client = createApiClient({ csrf: false, fetchImpl: async (url, options) => {
    calls.push([url, options])
    return Response.json({ code: 200, data: { status: 'not_food' } })
  } })
  const recognize = createMealRecognizer(client.request, async () => new Blob(['compressed'], { type: 'image/jpeg' }))
  const input = new File(['original'], 'private.jpg')
  const cancelled = new AbortController()
  const first = recognize(input, cancelled.signal)
  cancelled.abort()
  await first
  assert.equal(calls.length, 0)
  assert.equal((await recognize(input)).status, 'not_food')
  const [url, options] = calls[0]
  assert.equal(url, '/api/meals/recognize')
  assert.equal(options.method, 'POST')
  assert.equal(options.headers.has('Content-Type'), false)
  assert.deepEqual([...options.body.keys()], ['file', 'sharePhoto'])
  assert.equal(options.body.get('sharePhoto'), 'true')
  assert.equal(options.body.get('file').name, 'meal.jpg')
  assert.equal(await options.body.get('file').text(), 'compressed')
})

test('拍照、相册、重拍和手动记录共用同一确认流程', async t => {
  const server = await createServer({ server: { middlewareMode: true, hmr: false, watch: null }, appType: 'custom' })
  t.after(() => server.close())
  const { default: sheet } = await server.ssrLoadModule('/src/components/health/MealReviewSheet.vue')
  const { healthLogKey } = await server.ssrLoadModule('/src/data/healthLog.js')
  const saved = []
  const calls = []
  let response, state
  const app = createSSRApp({
    ...sheet,
    setup(props, context) {
      state = sheet.setup(props, context)
      return state
    },
  }, {
    petName: '团团',
    recognizeMeal: async (file, signal) => {
      calls.push({ file, signal })
      return response
    },
  })
  app.provide(healthLogKey, { saveMeal: async meal => { saved.push(meal); return meal } })
  assert.match(await renderToString(app), /拍照识别/)
  state.sheet.value = { show() {}, close() {}, focusTitle() {} }
  t.after(() => state.resetReview())
  const photo = new File(['demo'], 'test.jpg')
  state.reviewPhoto(photo)
  assert.equal(calls.length, 0)
  for (const status of ['not_food', 'uncertain']) {
    response = { status, items: [{ name: '误识别' }] }
    await state.identify()
    assert.equal(state.result.value, null)
    assert.match(state.error.value, status === 'not_food' ? /没看到食物/ : /看不太清/)
    await state.confirm()
  }
  const food = { status: 'food', items: [
    { name: '米饭', portion: '半碗', calories: 120 }, { name: '鸡蛋', portion: '1个', calories: 75 },
  ] }
  let finish
  response = new Promise(resolve => { finish = resolve })
  const previous = state.identify()
  state.choosePhoto({ target: { files: [photo] } })
  assert.equal(calls.at(-1).signal.aborted, true)
  finish(food)
  await previous
  assert.equal(state.result.value, null)
  response = food
  await state.identify()
  assert.equal(state.total.value, 195)
  state.addFood()
  assert.equal(state.total.value, null)
  state.result.value.items[2] = { name: '豆浆', portion: '1杯', calories: 80 }
  assert.equal(state.total.value, 275)
  assert.equal(saved.length, 0)
  await state.confirm()
  assert.equal(saved[0].estimatedCalories, 275)
  assert.equal(saved[0].source, 'AI 识别')
  assert.deepEqual(saved[0].items[2], { name: '豆浆', portion: '1杯' })
  assert.equal('photo' in saved[0], false)
  state.openReview()
  state.result.value.items[0].name = '面条'
  await state.confirm()
  assert.equal(saved[1].source, '手动记录')
  assert.equal(saved[1].estimatedCalories, null)
})
