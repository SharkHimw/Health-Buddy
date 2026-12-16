import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createStepDetector } from '../src/data/steps.js'

test('静止、轻微抖动和零星波峰不计步', () => {
  const detect = createStepDetector()
  for (let t = 0; t < 5000; t += 25) {
    const value = t === 500 || t === 1000 || t === 3000 ? 12 : 9.8 + Math.sin(t) * 0.3
    assert.equal(detect(value, t), 0)
  }
})

test('连续步伐计入起始三步，兼容不均匀采样，暂停后重新判断节奏', () => {
  const detect = createStepDetector()
  detect(9.8, 0)
  let total = 0
  for (let step = 0; step < 16; step++) {
    total += detect(12, step * 500 + 100)
    total += detect(9.8, step * 500 + 200)
  }
  assert.equal(total, 16)
  assert.equal(detect(9.8, 12000), 0)
  assert.equal(detect(12, 12100), 0)
})

test('连续正弦信号按步频累计，短时间内的重复峰值被过滤', () => {
  const detect = createStepDetector()
  let count = 0
  for (let t = 0; t < 5000; t += 20) {
    const peak = t % 500 === 220 ? 2.5 : 0
    count += detect(9.8 + 2 * Math.sin(2 * Math.PI * t / 500) + peak, t)
  }
  assert.equal(count, 10)
})
