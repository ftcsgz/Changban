import { normalizeReminderTimeForParse, isReminderTakenToday } from './reminderHelpers.js'

export function todayAgenda(reminders, schedules) {
  return [
    ...reminders
      .filter((r) => !isReminderTakenToday(r))
      .map((r) => ({
        key: 'med-' + r.id,
        time: normalizeReminderTimeForParse(r.reminderTime),
        title: r.medicineName,
        detail: r.dosage || '用药提醒',
        section: 'medicine'
      })),
    ...schedules
      .filter((s) => !s.completed)
      .map((s) => ({
        key: 'day-' + s.id,
        time: normalizeReminderTimeForParse(s.scheduledTime),
        title: s.title,
        detail: '日程',
        section: 'schedule'
      }))
  ].sort((a, b) => (a.time || '24:00').localeCompare(b.time || '24:00'))
}
