import test from 'node:test'
import assert from 'node:assert/strict'
import { createChatApi } from '../src/api/chat.js'

const question = '你能帮我分析我的运动数据吗？'
const invitation = { role: 'assistant', content: '这个我还不太会呢。要不要一起翻翻运动记录，看看最近走了多远？' }
const afterInvitation = content => [{ role: 'user', content: '写程序' }, invitation, { role: 'user', content }]

test('每轮读取本机喂食加成，只在普通聊天附带有效数值', async () => {
  const paths = []
  let bonus = 8
  const api = createChatApi(async (url, options) => {
    paths.push(url)
    if (url.endsWith('/summary')) return { summary: { days: 14, sessions: 0 }, reply: '暂无记录' }
    assert.deepEqual(JSON.parse(options.body), messages('你饿吗？'))
    return '不饿啦'
  }, () => bonus)
  await api.send(messages('你饿吗？'))
  bonus = 12
  await api.send(messages('你饿吗？'))
  await api.send(messages(question))
  bonus = '8&other=1'
  await api.send(messages('你饿吗？'))
  assert.deepEqual(paths, ['/api/chat?feedingBonus=8', '/api/chat?feedingBonus=12', '/api/chat/summary', '/api/chat'])
})
const messages = content => [
  { role: 'user', content: '你好' },
  { role: 'assistant', content: '你好！' },
  { role: 'user', content },
]

test('只在刚收到查看记录的邀请后把肯定答复接到本地摘要', async () => {
  const api = createChatApi(async (url, options) => {
    assert.equal(url, '/api/chat/summary')
    assert.deepEqual(JSON.parse(options.body), { days: 14 })
    return { summary: { days: 14, sessions: 2, distanceKm: 3 }, reply: '共 3 公里。' }
  })
  for (const content of ['ok', 'OK！', '好呀', '可以', '行', '看看吧']) {
    const result = await api.send(afterInvitation(content))
    assert.equal(result.summary.distanceKm, 3)
  }
})

test('拒绝、换话题、普通问候或已经展示过卡片时，不能凭 ok 查询记录', async () => {
  const api = createChatApi(async url => {
    assert.equal(url, '/api/chat')
    return '普通回复'
  })
  for (const content of ['不用了', 'ok 但别查记录', '我今天不舒服', '好累']) {
    await api.send(afterInvitation(content))
  }
  await api.send(messages('ok'))
  await api.send(afterInvitation('ok'), { result: {} })
})

test('直接询问运动数据时只查询应用内摘要，同意后才请求 AI 解读', async () => {
  const calls = []
  const api = createChatApi(async (url, options) => {
    calls.push([url, JSON.parse(options.body)])
    return { summary: { sessions: 3, days: 14 }, reply: '步行 2 次，跑步 1 次。' }
  })
  const result = await api.send(messages(question))
  assert.equal(result.summary.sessions, 3)
  assert.deepEqual(calls, [['/api/chat/summary', { days: 14 }]])
  await api.analyzeWorkouts(14, question)
  assert.deepEqual(calls[1], ['/api/chat/analysis', { days: 14, shareWorkouts: true, question }])
})

test('按问题中的时间范围取数，空记录也不转为普通聊天', async () => {
  for (const [content, days] of [['帮我看看最近一周的运动记录', 7], ['分析我近 30 天的运动情况', 30],
    ['过去两周我运动了几次？', 14], ['我最近7天运动了多久', 7], ['我的运动数据怎么样？', 14]]) {
    const api = createChatApi(async (url, options) => {
      assert.equal(url, '/api/chat/summary')
      assert.deepEqual(JSON.parse(options.body), { days })
      return { summary: { sessions: 0, days }, reply: '还没有记录。' }
    })
    assert.equal((await api.send(messages(content))).summary.sessions, 0)
  }
})

test('不把指定日期或其他时长误当成 7 天或 14 天', async () => {
  const api = createChatApi(() => assert.fail('不应查询错误的时间段'))
  for (const content of ['我近17天运动了多久？', '分析我昨天的运动记录']) {
    assert.match(await api.send(messages(content)), /7、14 或 30 天/)
  }
})

test('日常咨询、求助和否定请求保持普通聊天', async () => {
  for (const content of ['你好', '如何记录运动数据？', '运动后要喝水吗', '不要分析我的运动数据', '我运动后胸痛怎么办？',
    '我每天运动多久比较合适？', '我应该如何运动？']) {
    const api = createChatApi(async (url, options) => {
      assert.equal(url, '/api/chat')
      assert.deepEqual(JSON.parse(options.body), messages(content))
      return '普通回复'
    })
    assert.equal(await api.send(messages(content)), '普通回复')
  }
})
