export function createChatApi(request) {
  function post(path, data) {
    return request('/api/chat' + path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(data),
      timeoutMs: 45000,
    })
  }

  function requireReply(reply) {
    if (typeof reply !== 'string' || !reply.trim()) throw new Error('AI 暂未返回内容，请重试。')
    return reply
  }

  return {
    async send(messages) {
      return requireReply(await post('', messages))
    },
    async analyzeWorkouts(days) {
      const result = await post('/analysis', { days, shareWorkouts: true })
      requireReply(result?.reply)
      if (!result.summary) throw new Error('没有收到运动摘要，请重试。')
      return result
    },
    async generatePlan(options) {
      const result = await post('/plan', options)
      requireReply(result?.reply)
      if (result.draft?.period !== options.period) throw new Error('没有收到对应的计划草稿，请重试。')
      return result
    },
  }
}
