import { dayKey } from '../../../../utils/day.js'

export const metrics = {
  steps: { label: '行走步数', unit: '步', min: 0, max: 100000, prefix: 'exercise' },
  weightKg: { label: '体重', unit: '公斤', min: 20, max: 200, prefix: 'weight' },
  spo2: { label: '血氧饱和度', unit: '%', min: 70, max: 100, prefix: 'spo2' },
  sleepMinutes: { label: '睡眠时长', prefix: 'sleep' }
}

export const sleepRatings = ['很差', '较差', '一般', '较好', '很好']

// The date being edited is always included, even for a backdated entry.
export function recordPeriod(endDate, days = 30) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(endDate) || endDate > dayKey()) return null
  const start = new Date(endDate + 'T12:00:00')
  if (dayKey(start) !== endDate) return null
  start.setDate(start.getDate() - days + 1)
  return { startDate: dayKey(start), endDate }
}

function empty(value) {
  return value == null || String(value).trim() === ''
}

function whole(value, min, max) {
  return /^\d+$/.test(String(value)) && Number(value) >= min && Number(value) <= max
}

export function recordDraft(kind, row = {}) {
  const minutes = row.sleepMinutes
  return {
    value: row[kind] ?? '',
    hours: minutes == null ? '' : Math.floor(minutes / 60),
    minutes: minutes == null ? '' : minutes % 60,
    quality: row.quality ?? '',
    wakeTimes: row.wakeTimes ?? '',
    note: row.note ?? ''
  }
}

export function recordPayload(kind, userId, logDate, draft) {
  if (!whole(userId, 1, Number.MAX_SAFE_INTEGER)) throw new Error('请重新登录后再试')
  if (!recordPeriod(logDate)) throw new Error('请选择今天或之前的日期')
  const data = { userId: Number(userId), logDate, note: draft.note?.trim() || null }
  if (data.note?.length > 200) throw new Error('备注不能超过 200 字')
  if (kind === 'sleepMinutes') {
    const { hours, minutes, quality, wakeTimes } = draft
    if (empty(hours) && empty(minutes)) throw new Error('请填写睡眠时长')
    if ((!empty(hours) && !whole(hours, 0, 24)) || (!empty(minutes) && !whole(minutes, 0, 59)))
      throw new Error('小时请填 0 至 24 的整数，分钟请填 0 至 59 的整数')
    data.sleepMinutes =
      (empty(hours) ? 0 : Number(hours)) * 60 + (empty(minutes) ? 0 : Number(minutes))
    if (data.sleepMinutes > 1440) throw new Error('睡眠时长不能超过 24 小时')
    if (!empty(quality) && !whole(quality, 1, 5)) throw new Error('请重新选择睡眠感受')
    if (!empty(wakeTimes) && !whole(wakeTimes, 0, 30))
      throw new Error('夜醒次数请填 0 至 30 的整数')
    data.quality = empty(quality) ? null : Number(quality)
    data.wakeTimes = empty(wakeTimes) ? null : Number(wakeTimes)
  } else {
    const { label, min, max } = metrics[kind]
    if (empty(draft.value)) throw new Error('请填写' + label)
    if (kind === 'weightKg') {
      if (
        !/^\d+(\.\d{1,2})?$/.test(String(draft.value)) ||
        Number(draft.value) < min ||
        Number(draft.value) > max
      )
        throw new Error('体重请填 20 至 200 公斤，最多保留两位小数')
    } else if (!whole(draft.value, min, max)) {
      throw new Error(label + '请填 ' + min + ' 至 ' + max + ' 的整数')
    }
    data[kind] = Number(draft.value)
  }
  return data
}

export function normalizeRecords(rows, userId, kind, period) {
  if (!Array.isArray(rows)) throw new Error('记录格式不正确')
  const dates = new Set()
  return rows
    .map((row) => {
      const raw = row.logDate
      const logDate = Array.isArray(raw)
        ? raw.map((n) => String(n).padStart(2, '0')).join('-')
        : raw
      if (
        (row.userId != null && String(row.userId) !== String(userId)) ||
        logDate < period.startDate ||
        logDate > period.endDate ||
        !recordPeriod(logDate) ||
        dates.has(logDate) ||
        empty(row[kind])
      )
        throw new Error('记录内容不完整')
      dates.add(logDate)
      return { ...row, logDate }
    })
    .sort((a, b) => b.logDate.localeCompare(a.logDate))
}
