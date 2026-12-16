export const petAppearanceKey = Symbol('petAppearance')
export const petChoices = [
  { code: 'GOOSE', label: '小鹅', name: '团团', description: '慢慢走，也会一直跟上你', color: '#fffdf9' },
  { code: 'CAT', label: '小猫', name: '米粒', description: '把每一天，都过得软乎乎', color: '#edcfa7' },
  { code: 'RABBIT', label: '兔子', name: '糯糯', description: '小小一步，也值得开心', color: '#fffdf9' },
]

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
