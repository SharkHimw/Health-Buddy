// 只有上一条可见消息明确邀请查看记录时，简短肯定才表示同意在应用内查看。
function acceptsWorkoutPreview(previous, question) {
  return previous?.role === 'assistant'
    && previous.content.endsWith('要不要一起翻翻运动记录，看看最近走了多远？')
    && /^(?:ok(?:ay)?|好的?|好呀|好啊|可以呀?|行啊?|嗯嗯?|看看吧?|看一下|查一下)[。！!~～]*$/i.test(question.trim())
}

function workoutWindow(question) {
  const text = question.replace(/\s/g, '')
  if (/不要|不用|别查|别看|别分析|不想|受伤|疼|痛|不舒服|头晕|求救|自伤|自杀/.test(text)) return
  if (!/运动|锻炼|跑步|步行|散步/.test(text)) return
  if (/怎么记录|如何记录|计划|应该|每天|每周|适合|明天|下周|以后|我想学/.test(text)) return
  const personal = /我|最近|近\d|过去/.test(text)
  const explicit = /分析|看看|查看|统计|总结|回顾|查一下/.test(text)
  if (!personal && !(explicit && /数据|记录|情况|表现/.test(text))) return
  if (!explicit && !/怎么样|(?:记录|情况|表现)如何|几次|多少次|多久|多少公里|多长时间|^我的运动(数据|记录)[？?]?$/.test(text)) return
  // 避免把“17 天”匹配成“7 天”，或将用户明确指定的日期悄悄改成默认范围。
  const range = text.match(/[\d一二两三四五六七八九十]+个?(?:天|周|星期|月)/)?.[0]
  if (range) {
    if (/^(7天|七天|[一1]个?(周|星期))$/.test(range)) return 7
    if (/^(14天|十四天|[两二2]个?(周|星期))$/.test(range)) return 14
    if (/^(30天|三十天|[一1]个月)$/.test(range)) return 30
    return 0
  }
  if (/今天|昨天|前天|上周|本周|这周|上个月|本月|这个月|今年|去年/.test(text)) return 0
  return 14
}

export function createChatApi(request, getFeedingBonus = () => 0) {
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

  async function analysis(path, options) {
    const result = await post(path, options)
    requireReply(result?.reply)
    if (!result.summary) throw new Error('没有收到运动摘要，请重试。')
    return result
  }

  return {
    battery() {
      return request('/api/chat/battery', { cache: 'no-store' })
    },
    recharge() {
      return post('/battery/recharge', {})
    },
    async send(messages, previous = messages.at(-2), turn, checkPower) {
      const question = messages.at(-1).content
      if (acceptsWorkoutPreview(previous, question)) {
        return { ...await analysis('/summary', { days: 14 }), fromInvitation: true }
      }
      const days = workoutWindow(question)
      if (days === 0) return '目前可以分析最近 7、14 或 30 天的运动记录。点下方的“分析运动”就能选择时间段。'
      if (days) return analysis('/summary', { days })
      // 猫和兔的本机喂食加成只用于普通聊天，不发送食物、用餐时间等记录。
      checkPower?.()
      const bonus = getFeedingBonus()
      if (turn) {
        const result = await post('/turn', { messages, ...turn, feedingBonus: Number.isInteger(bonus) ? bonus : 0 })
        requireReply(result?.reply)
        return result
      }
      const path = Number.isInteger(bonus) && bonus > 0 && bonus <= 100 ? '?feedingBonus=' + bonus : ''
      return requireReply(await post(path, messages))
    },
    analyzeWorkouts(days, question) {
      return analysis('/analysis', { days, shareWorkouts: true, question })
    },
    async generatePlan(options) {
      const result = await post('/plan', options)
      requireReply(result?.reply)
      if (result.draft?.period !== options.period) throw new Error('没有收到对应的计划草稿，请重试。')
      return result
    },
  }
}
