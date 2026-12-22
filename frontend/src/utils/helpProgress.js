// A contacted request is still pending until the family marks it complete.
export function summarizeHelpLogs(logs) {
  const summary = { pendingCount: 0, unclaimedCount: 0, claimedCount: 0, contactedCount: 0 }
  for (const log of logs) {
    if (log.status !== 'pending') continue
    summary.pendingCount++
    if (!log.claimedBy) summary.unclaimedCount++
    else if (!log.contactedAt) summary.claimedCount++
    else summary.contactedCount++
  }
  return summary
}

export function helpStage(summary) {
  const { pendingCount, pendingHelpCount, unclaimedCount, claimedCount, contactedCount } = summary
  const total = pendingCount ?? pendingHelpCount
  if (total === 0) return 'none'
  const counts = [unclaimedCount, claimedCount, contactedCount]
  // Older servers supply only the total. Avoid guessing whether anyone has made contact.
  if (
    !counts.every((n) => Number.isSafeInteger(n) && n >= 0) ||
    unclaimedCount + claimedCount + contactedCount !== total
  )
    return 'unknown'
  if (unclaimedCount) return 'unclaimed'
  return claimedCount ? 'claimed' : 'contacted'
}

export function helpBreakdown(summary) {
  if (helpStage(summary) === 'unknown') return '请查看最新进度'
  const { unclaimedCount, claimedCount, contactedCount } = summary
  return [
    unclaimedCount && unclaimedCount + ' 条待接手',
    claimedCount && claimedCount + ' 条已接手，待确认联系',
    contactedCount && contactedCount + ' 条已联系，待完成'
  ]
    .filter(Boolean)
    .join(' · ')
}
