export const petAppearanceKey = Symbol('petAppearance')
export const petChoices = [
  { code: 'GOOSE', label: '小鹅', name: '团团', description: '慢慢走，也会一直跟上你', color: '#fffdf9' },
  { code: 'CAT', label: '小猫', name: '米粒', description: '把每一天，都过得软乎乎', color: '#edcfa7' },
  { code: 'RABBIT', label: '兔子', name: '糯糯', description: '小小一步，也值得开心', color: '#fffdf9' },
]

export function createGoosePatReply() {
  const replies = [
    '嘎！接住我！', '鹅也会飞！', '嘎嘎，挠这儿！', '翅膀借你抱！',
    '再摸一下嘛！', '嘿，痒痒！', '差点碰到云！', '这跳给几分？',
    '啪叽，落地！', '摸摸满电啦！', '击个翅？', '鹅要抱抱！',
  ]
  let remaining = []
  let last
  return () => {
    if (!remaining.length) remaining = replies
    const choices = remaining.filter(line => line !== last)
    last = choices[Math.floor(Math.random() * choices.length)]
    remaining = remaining.filter(line => line !== last)
    return last
  }
}

export function normalizeAccount(value) {
  const account = value.trim().toLowerCase()
  return /^\+861[3-9]\d{9}$/.test(account) ? account.slice(3) : account
}

export function validRegistrationAccount(value) {
  if (/^1[3-9]\d{9}$/.test(value)) return true
  const at = value.indexOf('@')
  return value.length <= 254 && at > 0 && at <= 64
    && /^[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$/.test(value)
    && !value.startsWith('.') && !value.slice(0, at).endsWith('.') && !value.includes('..')
}
