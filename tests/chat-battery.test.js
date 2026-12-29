import test from 'node:test'
import assert from 'node:assert/strict'
import { ref } from 'vue'
import { createChatApi } from '../src/api/chat.js'
import { useChatBattery } from '../src/data/chatBattery.js'

test('电量耗尽时允许查看本地统计，普通聊天在调用模型之前停止', async () => {
  const calls = []
  const api = createChatApi(async (path, options) => {
    calls.push([path, options.method])
    if (path.endsWith('/summary')) return { reply: '摘要', summary: { days: 7 } }
    return { level: 0, reserve: 5, earned: 5, resetInSeconds: 3661 }
  })
  const phone = useChatBattery(api, ref(false))
  await phone.refresh()
  assert.equal(phone.offline.value, true)
  assert.equal(phone.countdown.value, '01:01:01')
  const send = content => api.send([{ role: 'user', content }], null, {}, () => phone.requirePower(4))
  await assert.rejects(send('你好'), /需要 4%/)
  await send('看看我最近一周的运动记录')
  assert.deepEqual(calls, [['/api/chat/battery', undefined], ['/api/chat/summary', 'POST']])
})

test('充电仅提交当前用户的充电请求，忽略迟到的旧查询结果', async () => {
  let release
  const previous = new Promise(resolve => { release = resolve })
  const api = createChatApi(async (path, options) => {
    if (path.endsWith('/recharge')) {
      assert.equal(options.method, 'POST')
      assert.deepEqual(JSON.parse(options.body), {})
      return { level: 5, reserve: 0, earned: 5, resetInSeconds: 42 }
    }
    return previous
  })
  const phone = useChatBattery(api, ref(false))
  const query = phone.refresh()
  await phone.refresh(true)
  release({ level: 0, reserve: 5, earned: 5, resetInSeconds: 43 })
  await query
  assert.equal(phone.battery.value.level, 5)
  assert.equal(phone.offline.value, false)
  assert.doesNotThrow(() => phone.requirePower(5))
  assert.throws(() => phone.requirePower(8), /需要 8%/)
})
