import test from 'node:test'
import assert from 'node:assert/strict'
import { existsSync } from 'node:fs'
import { findHelpGroup, guides, helpGroups, searchHelp } from '../src/data/help.js'

test('图解每一步都有配图，相关答疑指向同一分类', () => {
  assert.deepEqual(guides.map(guide => guide.id).sort(), helpGroups.map(group => group.id).sort())
  for (const guide of guides) {
    assert.ok(guide.steps.length)
    for (const [image, caption] of guide.steps) {
      assert.ok(caption.trim())
      assert.ok(existsSync(new URL('../src/assets/help/' + image + '.png', import.meta.url)), image)
    }
  }
})

test('分类和问题均有唯一入口，问号可直接定位到对应分类', () => {
  const ids = new Set(['guides'])
  for (const group of helpGroups) {
    assert.ok(group.items.length)
    for (const { id } of [group, ...group.items]) {
      assert.ok(!ids.has(id), id)
      ids.add(id)
      assert.equal(findHelpGroup(id), group)
    }
  }
  assert.equal(findHelpGroup('step-history').id, 'exercise')
  assert.equal(findHelpGroup('cost').id, 'chat')
})

test('答疑支持跨分类搜索问题、答案和电量明细', () => {
  assert.ok(searchHelp('权限与隐私').some(item => item.id === 'steps'))
  assert.ok(searchHelp('权限与隐私').some(item => item.id === 'slides'))
  assert.deepEqual(searchHelp('  ai 分析运动 ').map(item => item.id), ['cost'])
  assert.deepEqual(searchHelp('12%').map(item => item.id), ['cost'])
  assert.deepEqual(searchHelp('没有这条问题'), [])
})
