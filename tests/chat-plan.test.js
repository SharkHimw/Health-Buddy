import test from 'node:test'
import assert from 'node:assert/strict'
import { cleanDraft, createPlanSession, draftCommand, planRange } from '../src/data/chatPlan.js'
import { createChatApi } from '../src/api/chat.js'

const week = {
  period: 'week', title: '轻松一周', weekStart: '2026-12-28',
  tasks: [
    { type: 'walk', title: '散步', total: 10, weekdays: [6, 1] },
    { type: 'meal', title: '按时用餐', total: 2, weekdays: [1, 2],
      mealWindows: [{ start: '08:00', end: '09:00' }, { start: '12:00', end: '13:00' }] },
  ],
}
const stage = { period: 'stage', startDate: '2026-12-27', endDate: '2027-01-09',
  type: 'walk', metric: 'distance', total: 2.25, title: '累计步行' }

function setup() {
  const db = new Map()
  const disk = { getItem: key => db.get(key) ?? null, setItem: (k, v) => db.set(k, v), removeItem: k => db.delete(k) }
  const log = { loading: { value: false }, loadError: { value: '' } }
  const session = (id = 'one', day = '2026-12-26') =>
    createPlanSession(id, log, null, disk, () => new Date(day + 'T12:00:00'))
  return { session, log, disk }
}

test('只有明确的保存指令可以提交，咨询、创建请求、修改和含糊答复不提交', () => {
  for (const text of ['就这样吧，直接帮我保存', '就这样，保存吧', '确认创建', '请帮我保存这份计划！']) {
    assert.equal(draftCommand(text), 'save', text)
  }
  for (const text of ['OK', '行', '保存吗？', '不保存', '帮我创建计划', '生成大计划可以吗', '改成周六再保存', '不要提交']) {
    assert.equal(draftCommand(text), undefined, text)
  }
  assert.equal(draftCommand('撤销刚才的修改'), 'undo')
  assert.equal(draftCommand('取消草稿'), 'cancel')
})

test('清除正式计划标识，校验餐时、星期、距离精度和跨年日期', () => {
  const normalized = cleanDraft({ ...week, id: 'bad', revision: 9, tasks: week.tasks.map(t => ({ ...t, id: 'bad', checkIns: {} })) })
  assert.equal(normalized.id, undefined)
  assert.equal(normalized.tasks[0].checkIns, undefined)
  assert.equal(normalized.tasks[0].id, undefined)
  assert.deepEqual(normalized.tasks[0].weekdays, [1, 6])
  assert.deepEqual(planRange(normalized), ['2026-12-28', '2027-01-03'])
  assert.deepEqual(cleanDraft(stage), stage)
  assert.throws(() => cleanDraft({ ...stage, total: 2.251 }))
  assert.throws(() => cleanDraft({ ...week, weekStart: '2026-12-29' }))
  const overlap = structuredClone(week)
  overlap.tasks[1].mealWindows[1].start = '08:30'
  assert.throws(() => cleanDraft(overlap), /重叠/)
})

test('补充需求、手动修改、撤销和取消按账号隔离，旧页面不能覆盖新版本', () => {
  const { session } = setup()
  const first = session()
  const ask = first.change(null, '下周散步', undefined, '哪天有空？')
  assert.equal(session().state.value.question, '哪天有空？')
  const initial = first.change(week, '周三忙', ask.version)
  assert.equal(initial.edition, 1)
  assert.equal(session('two').state.value, null)
  const other = session()
  const edit = first.change({ ...week, title: '我改的' }, null, initial.version)
  assert.throws(() => other.discard(initial.version), /另一页面/)
  assert.equal(other.state.value.draft.title, '我改的')
  const undo = other.undo(edit.version)
  assert.equal(undo.draft.title, week.title)
  assert.equal(undo.id, initial.id)
  assert.equal(undo.brief, '周三忙')
  other.discard(undo.version)
  assert.equal(session().state.value, null)
})

test('请求失败重试复用创建编号，禁止并发提交、旧卡提交和已过期草稿', async () => {
  const { session, log } = setup()
  const first = session()
  const { version, id } = first.change(week)
  let calls = 0
  log.savePlan = async (draft, createId) => {
    assert.equal(draft.id, undefined)
    assert.equal(createId, id)
    if (++calls === 1) throw new Error('断网')
    return createId
  }
  await assert.rejects(first.save(version + 1), /变化/)
  await assert.rejects(session('one', '2027-01-04').save(version), /日期/)
  await assert.rejects(first.save(version), /断网/)
  const retry = session()
  const flight = retry.save(version)
  await assert.rejects(retry.save(version), /变化/)
  assert.equal((await flight).id, id)
  assert.equal(calls, 2)
  assert.equal(session().state.value, null)
})

test('响应丢失后显示实际已保存的内容，不将后续编辑误报为保存成功', async () => {
  const { session, log } = setup()
  const first = session()
  const { version, id } = first.change(stage)
  log.plans = { value: [{ ...stage, title: '已有计划', id }] }
  const saved = await first.save(version)
  assert.equal(saved.previous, true)
  assert.equal(saved.draft.title, '已有计划')
})

test('聊天轮次携带当前草稿和宠物加成，统计预览仍留在应用内', async () => {
  const calls = []
  const api = createChatApi(async (path, request) => {
    calls.push([path, JSON.parse(request.body)])
    return { topic: 'review', reply: '看这里', summary: path.endsWith('/summary') ? {} : null }
  }, () => 6)
  const turn = { today: '2026-12-26', draft: stage, shareWorkouts: false }
  await api.send([{ role: 'user', content: '这个目标怎么改' }], null, turn)
  await api.send([{ role: 'user', content: '帮我看看最近一周的运动记录' }], null, turn)
  assert.equal(calls[0][0], '/api/chat/turn')
  assert.deepEqual(calls[0][1].draft, stage)
  assert.equal(calls[0][1].feedingBonus, 6)
  assert.equal(calls[0][1].shareWorkouts, false)
  assert.deepEqual(calls[1], ['/api/chat/summary', { days: 7 }])
})
