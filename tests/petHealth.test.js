import assert from 'node:assert/strict'
import { test } from 'node:test'
import { readFile } from 'node:fs/promises'
import { careSchedule, describeHealth } from '../src/data/petHealth.js'

test('小鹅三种状态的图标、三个年龄的动图齐全，动图尊重减少动态效果设置', async () => {
  const svg = name => readFile(new URL('../src/assets/pet-health/' + name + '.svg', import.meta.url), 'utf8')
  for (const state of ['healthy', 'sick', 'recovering']) assert.match(await svg(state), /<svg/)
  for (const stage of ['baby', 'youth', 'adult']) {
    for (const pose of ['sick', 'tummy', 'recovering']) {
      const art = await svg(stage + '-' + pose)
      assert.match(art, /@keyframes/)
      assert.match(art, /prefers-reduced-motion/)
      assert.match(art, /fill="#fffdf9"/i)
    }
  }
})

test('过饱时先展示腹痛，动画不改变病程或心情', () => {
  const report = { status: 'recovering', fullness: 90, mood: 76 }
  assert.equal(describeHealth(report).pose, 'tummy')
  assert.equal(describeHealth(report).label, '恢复中')
  assert.equal(describeHealth(report).moodLabel, '开心')
  assert.equal(describeHealth({ ...report, fullness: 89 }).pose, 'recovering')
  assert.equal(describeHealth({ ...report, status: 'sick', fullness: 30 }).pose, 'sick')
  assert.equal(describeHealth({ ...report, status: 'healthy', fullness: 90 }).label, '健康')
})

test('只向健康系统同步已生效的手动饮食与睡眠区间', () => {
  const range = { start: 0, end: 420, offset: 1 }
  const result = careSchedule([
    { action: 'rest', sleep: true, range }, { action: 'rest', range },
    { type: 'meal', range: { start: 720, end: 750 } },
    { type: 'meal', automatic: true, range }, { type: 'meal', unavailable: true, range },
  ])
  assert.deepEqual(result, { meals: [{ start: 720, end: 750 }], sleepWindows: [{ start: 0, end: 420 }] })
})
