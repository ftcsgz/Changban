export function dayKey(date = new Date()) {
  return [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, '0'),
    String(date.getDate()).padStart(2, '0')
  ].join('-')
}
export function shortTime(value) {
  return String(value || '')
    .split('T')
    .pop()
    .slice(0, 5)
}
export function snapshotText(key, data = {}) {
  const value = data?.[key]
  if (value == null) return '暂未记录'
  if (key === 'sleepMinutes')
    return Math.floor(value / 60) + '小时' + (value % 60 ? (value % 60) + '分' : '')
  const unit = { steps: ' 步', spo2: '%', weightKg: ' kg' }
  return String(value) + unit[key]
}
