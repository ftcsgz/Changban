export function formatDate(value, { time = true } = {}) {
  if (!value) return '时间未记录'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '时间未记录'
  const dateOnly = /^\d{4}-\d{2}-\d{2}$/.test(String(value))
  return new Intl.DateTimeFormat('zh-CN', {
    ...(dateOnly ? { timeZone: 'UTC' } : {}),
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
    ...(time && !dateOnly ? { hour: '2-digit', minute: '2-digit', hour12: false } : {})
  }).format(date)
}

export function formatClock(value) {
  if (!value) return ''
  const match = String(value).match(/(?:^|T)(\d{2}:\d{2})/)
  return match?.[1] || ''
}

export function formatHealth(record) {
  if (!record?.recordDate) return '暂无测量记录'
  if (record.type === 'BP' && record.systolic != null && record.diastolic != null) {
    return `血压 ${record.systolic}/${record.diastolic} mmHg`
  }
  if (record.type === 'GLUCOSE' && record.value != null)
    return `血糖 ${record.value} ${record.unit || 'mmol/L'}`
  if (record.type === 'HEART_RATE' && record.value != null)
    return `心率 ${record.value} ${record.unit || '次/分'}`
  return (
    record.summary?.replace(/^GLUCOSE\s+/, '血糖 ').replace(/^HEART_RATE\s+/, '心率 ') || '测量记录'
  )
}

export function dialablePhone(phone) {
  const number = String(phone || '').trim()
  return /^\+?\d{6,15}$/.test(number) ? number : ''
}
