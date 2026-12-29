import { ref, shallowRef } from 'vue'

export const themeKey = Symbol('theme')
export const themes = [
  { id: 'sprout', name: '新芽绿' },
  { id: 'lake', name: '湖水蓝' },
  { id: 'apricot', name: '暖杏橙' },
  { id: 'lilac', name: '暮藤紫' },
]

export function createTheme(userId) {
  const key = `health-buddy.theme.user.${userId}`
  const current = shallowRef(themes[0])
  const temporary = ref(false)
  try {
    const saved = localStorage.getItem(key)
    current.value = themes.find(theme => theme.id === saved) ?? themes[0]
  } catch {
    temporary.value = true
  }

  function select(theme) {
    current.value = theme
    try {
      localStorage.setItem(key, theme.id)
      temporary.value = false
    } catch {
      temporary.value = true
    }
  }

  return { current, select, temporary }
}
