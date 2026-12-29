import test from 'node:test'
import assert from 'node:assert/strict'
import { growthChallenges, growthMilestones } from '../src/data/growthChallenges.js'

const day = (date, activity = 20) => ({ date, activity, bonus: activity >= 5 ? 10 : 0 })
const tasks = (today, total = 0, days = []) => growthChallenges({ today, total, days })

test('挑战每周一轮换，两项周任务与一项月任务，跨年不换周', () => {
  const keys = date => tasks(date).map(task => task.key)
  assert.deepEqual(keys('2025-12-29'), keys('2026-01-04'))
  assert.deepEqual(keys('2026-01-05'), keys('2026-01-11'))
  assert.deepEqual(keys('2026-01-05'), keys('2026-02-02'))
  const month = ['05', '12', '19', '26'].map(d => keys('2026-01-' + d))
  assert.equal(new Set(month.map(row => row.slice(0, 2).join())).size, 4)
  assert.ok(month.every(row => row.length === 3 && row[2] === 'monthLevels'))
})

test('成长点包含日奖励，陪伴天数只计达标日，忽略跨周和未来记录', () => {
  const days = [day('2026-01-04'), day('2026-01-05', 4), day('2026-01-06', 5), day('2026-01-08')]
  const [points, bonusDays] = tasks('2026-01-07', 49, days)
  assert.equal(points.value, 19)
  assert.equal(bonusDays.value, 1)
})

test('跨月保留本周进度，升级从期初等级开始统计，支持补录和删除', () => {
  const days = [day('2025-12-31'), day('2026-01-01', 1)]
  const values = (today, total, rows) => tasks(today, total, rows).map(task => task.value)
  assert.deepEqual(values('2026-01-01', 50, days), [10, 21, 1])
  assert.deepEqual(values('2026-01-01', 49, days.slice(0, 1)), [10, 20, 0])
  assert.deepEqual(values('2026-01-12', 200, [day('2026-01-10'), day('2026-01-12', 1)]), [1, 1, 1])
})

test('只使用日记的实得成长判断满点及打卡，空日不计入', () => {
  const days = [day('2026-01-19'), day('2026-01-21', 0), day('2026-01-22', 19)]
  const [points, fullDays] = tasks('2026-01-23', 59, days)
  assert.equal(points.value, 59)
  assert.equal(fullDays.value, 1)
  assert.equal(tasks('2026-01-13', 0, [day('2026-01-13', 0)])[1].value, 0)
})

test('进入下个阶段即点亮里程碑，成年后保留两个已达成状态', () => {
  const remaining = total => growthMilestones(total).map(stage => stage.remaining)
  assert.deepEqual(remaining(0), [150, 600])
  assert.deepEqual(remaining(149), [1, 451])
  assert.deepEqual(remaining(150), [0, 450])
  assert.deepEqual(remaining(599), [0, 1])
  assert.deepEqual(remaining(601), [0, 0])
})
