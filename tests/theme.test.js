import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createTheme, themes } from '../src/data/theme.js'

test('默认使用新芽绿，主题按账号在本机保存', () => {
  const values = new Map()
  globalThis.localStorage = {
    getItem: key => values.get(key),
    setItem: (key, value) => values.set(key, value),
  }
  const first = createTheme('first')
  assert.equal(first.current.value.id, 'sprout')
  for (const theme of themes) {
    first.select(theme)
    assert.equal(first.current.value, theme)
    assert.equal(createTheme('first').current.value, theme)
    assert.equal(createTheme('second').current.value.id, 'sprout')
  }
  localStorage.getItem = () => 'unknown'
  assert.equal(createTheme('first').current.value.id, 'sprout')
})

test('浏览器无法存储时仍可切换主题，恢复写入后取消临时提示', () => {
  globalThis.localStorage = {
    getItem() { throw Error('blocked') },
    setItem() { throw Error('blocked') },
  }
  const theme = createTheme('first')
  assert.equal(theme.current.value.id, 'sprout')
  theme.select(themes[1])
  assert.equal(theme.current.value, themes[1])
  assert.equal(theme.temporary.value, true)
  localStorage.setItem = () => {}
  theme.select(themes[0])
  assert.equal(theme.temporary.value, false)
})
