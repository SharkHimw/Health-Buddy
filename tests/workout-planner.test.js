import assert from 'node:assert/strict'
import test from 'node:test'
import { plannerPreferences, requestWindows, sameSessions, recommendationReason } from '../src/data/workoutPlanner.js'

const early = { start: '07:00', end: '08:00', preference: 3 }
const late = { start: '18:00', end: '19:00', preference: 5 }
const saved = { minimum: 15, maximum: 30, windows: [early, late] }

test('沿用旧版偏好，不自动勾选新增的快捷时段，也不丢弃次日可用的时段', () => {
  const prefs = plannerPreferences(saved, 600)
  assert.equal(prefs.restored, true)
  assert.deepEqual(requestWindows(prefs.windows, 600), [{ start: 1080, end: 1140, preference: 5 }])
  assert.equal(requestWindows(prefs.windows, 360).length, 2)
  prefs.windows.find(w => w.start === late.start).enabled = false
  const next = plannerPreferences(prefs, 360)
  assert.deepEqual(requestWindows(next.windows, 360), [{ start: 420, end: 480, preference: 3 }])
  assert.throws(() => requestWindows(next.windows, 600), /勾选/)
})

test('过晚首次打开仍可自定义，受损的本地偏好不会触发自动预览', () => {
  for (const bad of [null, { ...saved, minimum: 45 }, { ...saved, windows: [null] },
    { ...saved, windows: [{ ...early, start: '07:78' }] }]) {
    const prefs = plannerPreferences(bad, 1300)
    assert.equal(prefs.restored, false)
    assert.equal(requestWindows(prefs.windows, 1301)[0].end, 1439)
  }
})

test('只接受有效的已选时段，允许相邻时段，排除已结束、未勾选的时段和界面字段', () => {
  const w = { ...early, enabled: true }
  assert.throws(() => requestWindows([w, w], 1), /重叠/)
  assert.throws(() => requestWindows([{ ...w, end: '' }], 1), /填好/)
  assert.throws(() => requestWindows([{ ...w, end: '06:00' }], 1), /结束/)
  assert.deepEqual(requestWindows([w, { ...w, start: '08:00', end: '10:00' }, { ...late, enabled: false }], 480),
    [{ start: 480, end: 600, preference: 3 }])
  assert.equal(requestWindows([w, { ...w, start: '08:00', end: '10:00' }], 0).length, 2)
})

test('对比具体起止时间，偏好分相同也可以有不同的安排', () => {
  const a = [{ start: 720, end: 740 }, { start: 915, end: 940 }]
  assert.equal(sameSessions(a, a.map(s => ({ ...s, workout: 'walk' }))), true)
  assert.equal(sameSessions(a, [a[0]]), false)
  assert.equal(sameSessions(a, [a[0], { start: 920, end: 945 }]), false)
  assert.equal(sameSessions([], []), true)
})

test('推荐原因依次解释时长、次数与偏好，符合 Java 排序规则', () => {
  const optimal = { minutes: 45, sessions: [{}], score: 41 }
  const reason = other => recommendationReason({ optimal, greedy: { ...optimal, ...other } })
  assert.match(reason({ minutes: 30, sessions: [{}, {}] }), /15 分钟/)
  assert.match(reason({ sessions: [{}, {}], score: 35 }), /1 次/)
  assert.match(reason({ score: 33 }), /偏好/)
  assert.match(reason({}), /避开/)
})
