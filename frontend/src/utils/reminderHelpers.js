import { dayKey } from './day.js'

/**
 * 将后端 reminderTime（LocalTime 字符串 / 数组等）归一为 HH:mm，便于排序与搜索。
 */
export function normalizeReminderTimeForParse(t) {
  if (t == null || t === '') return ''
  if (Array.isArray(t) && t.length >= 2) {
    const h = Number(t[0])
    const m = Number(t[1])
    if (!Number.isFinite(h) || !Number.isFinite(m)) return ''
    return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`
  }
  const s = String(t)
  const m = s.match(/(\d{1,2}):(\d{2})/)
  return m ? `${m[1].padStart(2, '0')}:${m[2]}` : ''
}

/** 列表与日程展示用 */
export function formatReminderTimeDisplay(t) {
  const n = normalizeReminderTimeForParse(t)
  return n || '—'
}

export function reminderDetails(item) {
  const time = formatReminderTimeDisplay(item.reminderTime)
  const dose = item.dosage?.trim() || '未填写剂量'
  return `${time}「${item.medicineName}」· ${dose}`
}

export function reminderDeleteText(name, item) {
  return `确定删除${name}的这条提醒吗？\n每天 ${reminderDetails(item)}\n已确认的服药记录会保留。`
}

export function reminderConfirmationText(name, item, recorder = '') {
  const note = recorder
    ? `请先向${name}核实是否已服用。本次由您（${recorder}）代记。`
    : '这次的药，您已经服用了吗？'
  return `用药人 ${name}\n今天 ${reminderDetails(item)}\n${note}`
}

/**
 * 判断用药提醒是否在「今日已服」（与 lastTakenDate 比较，兼容 JSON 中的 LocalDate 字符串或数组）。
 */
export function isReminderTakenToday(r, date = dayKey()) {
  if (!r?.lastTakenDate) return false
  let d
  const v = r.lastTakenDate
  if (Array.isArray(v) && v.length >= 3) {
    const [y, m, day] = v
    d = `${y}-${String(m).padStart(2, '0')}-${String(day).padStart(2, '0')}`
  } else if (typeof v === 'string') {
    d = v.slice(0, 10)
  } else {
    return false
  }
  return d === date
}
