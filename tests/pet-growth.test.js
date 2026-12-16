import { test } from 'node:test'
import assert from 'node:assert/strict'
import { growthProgress, petPhrase } from '../src/data/growth.js'

test('圆环在进化时重置，成年后显示本级经验', () => {
  for (const [value, stage, level, growth, remaining] of [
    [0, 'baby', 1, 0, 150], [120, 'baby', 3, 80, 30], [149, 'baby', 3, 99, 1],
    [150, 'youth', 4, 0, 450], [375, 'youth', 8, 50, 225], [599, 'youth', 12, 99, 1],
    [600, 'adult', 13, 0, 50], [649, 'adult', 13, 98, 1], [650, 'adult', 14, 0, 50],
  ]) {
    const p = growthProgress(value)
    assert.deepEqual([p.stage, p.level, p.growth, p.remaining], [stage, level, growth, remaining])
  }
})
test('不同阶段有各自的陪伴语', () => {
  for (const pose of ['morning', 'awake', 'night', 'walking', 'running', 'workout-paused']) {
    assert.equal(new Set(['baby','youth','adult'].map(s => petPhrase(s, pose))).size, 3)
  }
})
