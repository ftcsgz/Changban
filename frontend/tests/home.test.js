import test from 'node:test'
import assert from 'node:assert/strict'
import { dayKey, shortTime, snapshotText } from '../src/utils/day.js'
import { todayAgenda } from '../src/utils/agenda.js'
import {
  normalizeReminderTimeForParse,
  isReminderTakenToday
} from '../src/utils/reminderHelpers.js'
import { buildHealthRecordsQuery } from '../src/utils/healthRecords.js'

test('凌晨录入使用当前日历日期', () =>
  assert.equal(dayKey(new Date(2026, 0, 2, 0, 1)), '2026-01-02'))
test('已记录的零与未录入分开', () => {
  assert.equal(snapshotText('steps', { steps: 0 }), '0 步')
  assert.equal(snapshotText('weightKg', {}), '暂未记录')
  assert.equal(snapshotText('sleepMinutes', { sleepMinutes: 426 }), '7小时6分')
})
test('多种时间输入统一到小时与分钟', () => {
  assert.equal(normalizeReminderTimeForParse([7, 5, 0]), '07:05')
  assert.equal(normalizeReminderTimeForParse('12:30:00'), '12:30')
  assert.equal(shortTime('2026-12-16T09:03:02'), '09:03')
})
test('已确认的服药提醒不参与当天待办', () => {
  const date = dayKey()
  assert.equal(isReminderTakenToday({ lastTakenDate: date.split('-').map(Number) }), true)
  assert.equal(isReminderTakenToday({ lastTakenDate: '2020-01-02' }), false)
  assert.deepEqual(todayAgenda([{ id: 1, lastTakenDate: date }], [{ id: 1, completed: true }]), [])
})
test('跨日后同一条提醒重新变为待确认', () => {
  const reminder = { lastTakenDate: '2026-12-31' }
  assert.equal(isReminderTakenToday(reminder, '2026-12-31'), true)
  assert.equal(isReminderTakenToday(reminder, '2027-01-01'), false)
})
test('日程与所有未处理的提醒按时间混排，全天事项最后', () => {
  const reminders = ['21:00', '15:00', '08:00'].map((time, id) => ({ id, reminderTime: time }))
  const all = todayAgenda(reminders, [
    { id: 7, title: '散步' },
    { id: 8, title: '见面', scheduledTime: '10:45:00' }
  ])
  assert.deepEqual(
    all.map((item) => item.key),
    ['med-2', 'day-8', 'med-1', 'med-0', 'day-7']
  )
  assert.equal(reminders[0].reminderTime, '21:00')
})
test('自选日期取代快捷时间段', () =>
  assert.deepEqual(buildHealthRecordsQuery('BP', 'week', ['2026-01-01', '2026-01-09']), {
    type: 'BP',
    startDate: '2026-01-01',
    endDate: '2026-01-09'
  }))
