import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createGoosePatReply } from '../src/data/pets.js'

test('小鹅的摸摸短句一轮不重复，换轮也不连着说同一句', () => {
  const nextReply = createGoosePatReply()
  let previous
  for (let round = 0; round < 3; round++) {
    const replies = Array.from({ length: 12 }, nextReply)
    assert.equal(new Set(replies).size, replies.length)
    assert.ok(replies.every(line => line.length > 0 && line.length <= 8))
    assert.notEqual(replies[0], previous)
    previous = replies.at(-1)
  }
})
