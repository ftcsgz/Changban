import test from 'node:test'
import assert from 'node:assert/strict'
import {
  normalizeRecords,
  recordDraft,
  recordPayload,
  recordPeriod
} from '../src/components/elder/health/records/lifeRecords.js'

const day = '2024-03-01'
const submit = (kind, values) => recordPayload(kind, 4, day, { ...recordDraft(kind), ...values })

test('四项记录初始均留空，空值不生成真实记录', () => {
  for (const kind of ['steps', 'sleepMinutes', 'weightKg', 'spo2']) {
    const draft = recordDraft(kind)
    assert.equal(draft.value, '')
    assert.equal(draft.hours, '')
    assert.equal(draft.minutes, '')
    assert.throws(() => submit(kind, {}), /请填写/)
    assert.throws(() => submit(kind, { value: null }), /请填写/)
  }
  assert.equal(submit('steps', { value: '0' }).steps, 0)
  assert.equal(recordDraft('steps', { steps: 0 }).value, 0)
})

test('补填时以所选日期为截止日，空日期、错误日期、未来日期均不保存', () => {
  assert.deepEqual(recordPeriod(day), { startDate: '2024-02-01', endDate: day })
  assert.deepEqual(recordPeriod(day, 7), { startDate: '2024-02-24', endDate: day })
  for (const d of ['', null, '2023-02-29', '2099-01-01']) {
    assert.equal(recordPeriod(d), null)
    assert.throws(() => recordPayload('steps', 4, d, { value: 1 }), /日期/)
  }
})

test('步数、体重、血氧遵守服务端精度和边界，不自动截断', () => {
  for (const [kind, min, max] of [
    ['steps', 0, 100000],
    ['weightKg', 20, 200],
    ['spo2', 70, 100]
  ]) {
    for (const value of [min, max]) assert.equal(submit(kind, { value })[kind], value)
    for (const value of [min - 1, max + 1, '1e2', 95.555])
      assert.throws(() => submit(kind, { value }))
  }
  assert.equal(submit('weightKg', { value: '61.25' }).weightKg, 61.25)
  assert.throws(() => submit('steps', { value: 0.1 }))
})

test('睡眠区分未填、确实为零和选填项，修改保留原始字段', () => {
  assert.deepEqual(submit('sleepMinutes', { hours: '0' }), {
    userId: 4,
    logDate: day,
    sleepMinutes: 0,
    wakeTimes: null,
    quality: null,
    note: null
  })
  assert.equal(submit('sleepMinutes', { minutes: '15' }).sleepMinutes, 15)
  assert.equal(submit('sleepMinutes', { hours: '24' }).sleepMinutes, 1440)
  const entry = { sleepMinutes: 421, quality: 4, wakeTimes: 0, note: '睡得好' }
  assert.deepEqual(submit('sleepMinutes', recordDraft('sleepMinutes', entry)), {
    userId: 4,
    logDate: day,
    ...entry
  })
  for (const bad of [{ hours: 24, minutes: 1 }, { minutes: 60 }, { quality: 6 }, { wakeTimes: 31 }])
    assert.throws(() => submit('sleepMinutes', { hours: 7, ...bad }))
})

test('明细兼容日期数组，按日期倒序，异常响应不得当成无记录', () => {
  const read = (rows) => normalizeRecords(rows, 4, 'steps', recordPeriod(day))
  const row = { logDate: day, userId: 4, steps: 0 }
  assert.deepEqual(
    read([{ logDate: [2024, 2, 29], steps: 123 }, row]).map((r) => r.logDate),
    [day, '2024-02-29']
  )
  for (const bad of [
    null,
    {},
    [row, row],
    [{ ...row, userId: 5 }],
    [{ ...row, steps: null }],
    [{ ...row, logDate: '2024-01-01' }]
  ])
    assert.throws(() => read(bad))
})
