import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'vite'
import { createSSRApp } from 'vue'
import { renderToString } from 'vue/server-renderer'
import { createChatApi } from '../src/api/chat.js'

test('宠物聊天沿用当前名字和形象，摸头与运动统计不进入普通聊天历史', async t => {
  const server = await createServer({
    server: { middlewareMode: true, hmr: false, watch: null },
    appType: 'custom',
  })
  t.after(() => server.close())
  const { default: chat } = await server.ssrLoadModule('/src/pages/record/components/PetChatSheet.vue')
  const { petAppearanceKey } = await server.ssrLoadModule('/src/data/pets.js')
  const calls = []
  const chatApi = createChatApi(async (url, options) => {
    calls.push([url, JSON.parse(options.body)])
    if (url === '/api/chat/summary') return { summary: { days: 14, sessions: 3 }, reply: '步行 3 次。' }
    if (url === '/api/chat/analysis') throw new Error('连接中断')
    if (JSON.parse(options.body).at(-1).content === '写程序') return '这个我还不太会呢。要不要一起翻翻运动记录，看看最近走了多远？'
    return '你好呀！'
  })
  let state
  const component = {
    ...chat,
    setup(props, context) {
      state = chat.setup(props, context)
      return state
    },
  }
  for (const [species, petName, greeting] of [['GOOSE', '小白', '翅膀'], ['RABBIT', '雪球', '耳朵'], ['CAT', '布丁', '伸个懒腰']]) {
    const app = createSSRApp(component, { petName, chatApi })
    app.provide(petAppearanceKey, { species, stage: 'baby' })
    const html = await renderToString(app)
    assert.ok(html.includes('和' + petName + '聊天'))
    assert.ok(html.includes('和' + petName + '说点什么'))
    assert.ok(html.includes(greeting))
    assert.ok(html.includes('class="pet-scene"') && html.includes('welcome-pet'))
    assert.ok(state.suggestions.every(question => html.includes(question.text)))
  }
  const [weekly] = state.suggestions
  await state.send(weekly.text)
  assert.deepEqual(calls.shift(), ['/api/chat/summary', { days: 7 }])
  state.pat()
  assert.match(state.entries.value.at(-1).content, /呼噜/)
  state.handleEnter({ isComposing: true })
  assert.equal(calls.length, 0)
  await state.send('帮我分析我的运动记录')
  const card = state.entries.value.at(-1)
  await state.analyze(card.result.summary.days, card.question)
  assert.equal(state.error.value, '连接中断')
  assert.equal(state.entries.value.at(-1), card)
  await state.send('你好')
  assert.deepEqual(calls.at(-1), ['/api/chat', [{ role: 'user', content: '你好' }]])
  await state.send('写程序')
  await state.send('ok')
  assert.deepEqual(calls.at(-1), ['/api/chat/summary', { days: 14 }])
  const preview = state.entries.value.at(-1)
  assert.equal(preview.local, true)
  assert.equal(preview.question, undefined)
  await state.send('ok')
  assert.equal(calls.at(-1)[0], '/api/chat')
  await state.send('写程序')
  state.pat()
  await state.send('ok')
  assert.equal(calls.at(-1)[0], '/api/chat')
})
