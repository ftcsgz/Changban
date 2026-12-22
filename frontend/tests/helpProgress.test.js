import test from 'node:test'
import assert from 'node:assert/strict'
import { helpBreakdown, helpStage, summarizeHelpLogs } from '../src/utils/helpProgress.js'

test('同一位长辈的求助优先显示待接手，再显示待确认联系和待完成', () => {
  const rows = [
    { status: 'pending', claimedBy: null },
    { status: 'pending', claimedBy: 7 },
    { status: 'pending', claimedBy: 8, contactedAt: '2026-10-02T12:30:00' },
    { status: 'DONE', claimedBy: 8, contactedAt: '2026-10-01T12:20:00' }
  ]
  const counts = summarizeHelpLogs(rows)
  assert.deepEqual(counts, {
    pendingCount: 3,
    unclaimedCount: 1,
    claimedCount: 1,
    contactedCount: 1
  })
  assert.equal(helpStage(counts), 'unclaimed')
  assert.equal(helpBreakdown(counts), '1 条待接手 · 1 条已接手，待确认联系 · 1 条已联系，待完成')
  assert.equal(helpStage(summarizeHelpLogs(rows.slice(1))), 'claimed')
  assert.equal(helpStage(summarizeHelpLogs(rows.slice(2))), 'contacted')
  assert.equal(helpStage(summarizeHelpLogs(rows.slice(3))), 'none')
  assert.equal(helpStage(summarizeHelpLogs([])), 'none')
})

test('家人近况和求助汇总兼容旧数据，不猜测接手进度', () => {
  const counts = { unclaimedCount: 0, claimedCount: 0, contactedCount: 1 }
  assert.equal(helpStage({ pendingHelpCount: 1, ...counts }), 'contacted')
  assert.equal(helpStage({ pendingCount: 1 }), 'unknown')
  assert.equal(helpStage({ pendingHelpCount: 2, ...counts }), 'unknown')
  assert.equal(helpBreakdown({ pendingHelpCount: 1 }), '请查看最新进度')
})
