import assert from 'node:assert/strict'
import test from 'node:test'
import {
  reminderConfirmationText,
  reminderDeleteText,
  reminderDetails
} from '../src/utils/reminderHelpers.js'
import { vFocusTask } from '../src/utils/taskFocus.js'

const morning = { medicineName: '示例药品', reminderTime: [8, 5], dosage: '示例剂量' }
const evening = { ...morning, reminderTime: '20:00:00', dosage: '' }

test('同名提醒的编辑与删除提示区分时间、剂量和用药人', () => {
  assert.equal(reminderDetails(morning), '08:05「示例药品」· 示例剂量')
  const text = reminderDeleteText('家人甲', evening)
  for (const detail of ['家人甲', '20:00', '示例药品', '未填写剂量', '记录会保留']) {
    assert.ok(text.includes(detail))
  }
  assert.doesNotMatch(text, /08:05|示例剂量/)
})

test('确认服药区分本人和代记人，均保留本次用药详情', () => {
  const self = reminderConfirmationText('家人甲', morning)
  const proxy = reminderConfirmationText('家人甲', morning, '家人乙')
  for (const text of [self, proxy]) {
    assert.ok(text.includes('家人甲'))
    assert.ok(text.includes(reminderDetails(morning)))
  }
  assert.doesNotMatch(self, /代记/)
  assert.match(proxy, /核实.*家人乙.*代记/)
})

test('从首页定位时区分相同编号的用药提醒和日程，刷新时不重复抢焦点', () => {
  const calls = []
  const frames = []
  const previousFrame = globalThis.requestAnimationFrame
  globalThis.requestAnimationFrame = (callback) => frames.push(callback)
  try {
    const buildRow = (task) => {
      const attrs = new Map()
      return {
        dataset: { task },
        isConnected: true,
        hasAttribute: (key) => attrs.has(key),
        setAttribute: (key, value) => attrs.set(key, value),
        removeAttribute: (key) => attrs.delete(key),
        focus: () => calls.push('focus ' + task),
        scrollIntoView: () => calls.push('scroll ' + task)
      }
    }
    const med = buildRow('med-7')
    const day = buildRow('day-7')
    for (const row of [med, day]) vFocusTask.mounted(row, { value: 'day-7' })
    assert.ok(!med.hasAttribute('aria-current'))
    assert.ok(day.hasAttribute('aria-current'))
    vFocusTask.updated(day, { value: 'day-7', oldValue: 'day-7' })
    vFocusTask.updated(med, { value: 'med-7', oldValue: 'day-7' })
    vFocusTask.updated(med, { value: '', oldValue: 'med-7' })
    for (const callback of frames) callback()
    assert.deepEqual(calls, ['focus day-7', 'scroll day-7'])
  } finally {
    if (previousFrame) globalThis.requestAnimationFrame = previousFrame
    else delete globalThis.requestAnimationFrame
  }
})
