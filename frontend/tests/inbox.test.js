import test from 'node:test'
import assert from 'node:assert/strict'
import { inboxTarget, inboxLabel, inboxAction } from '../src/utils/inbox.js'
import { familyDecoder } from '../src/utils/familyStream.js'

test('消息入口按身份打开正确家人的业务模块', () => {
  assert.equal(inboxTarget({ category: 'help' }, true), '/elder/service#progress')
  assert.equal(inboxTarget({ category: 'help' }, false), '/family/care#help')
  assert.equal(inboxTarget({ category: 'security' }, false), '/family/security')
  assert.equal(
    inboxTarget({ category: 'weekly', weekStart: '2026-12-07' }, false),
    '/family/health?weekStart=2026-12-07#weekly'
  )
  assert.equal(inboxTarget({ category: 'message' }, true), '/elder/home#messages')
  assert.equal(inboxTarget({ category: 'reminder' }, false), '/family/care#medicine')
  for (const elder of [true, false]) {
    const path = elder ? '/elder/profile' : '/family/profile'
    const invitation = { category: 'binding', action: 'requested' }
    assert.equal(inboxTarget(invitation, elder), path + '#incoming')
    assert.equal(inboxAction(invitation), '查看申请')
    for (const action of ['withdrawn', 'accepted', 'rejected', 'unbound'])
      assert.equal(inboxTarget({ category: 'binding', action }, elder), path + '#family')
  }
  assert.equal(inboxAction({ category: 'help' }), '查看进度')
})
test('求助通知明确区分接手、联系与完成', () => {
  const describe = (action) => inboxLabel({ category: 'help', action })
  assert.match(describe('claimed'), /接手/)
  assert.match(describe('contacted'), /取得联系/)
  assert.match(describe('released'), /等待/)
  assert.match(describe('done'), /完成/)
  assert.doesNotMatch(describe('created'), /完成/)
})
test('个人消息刷新帧不需携带家人身份', () => {
  const events = []
  familyDecoder((event) => events.push(event))(
    new TextEncoder().encode('data:{"type":"inbox","elderId":null,"actorId":null}\n\n')
  )
  assert.deepEqual(events, [{ type: 'inbox', elderId: null, actorId: null }])
})
