import assert from 'node:assert/strict'
import test from 'node:test'
import {
  loginDefaults,
  needsRecoverySetup,
  prepareLogin
} from '../src/components/auth/loginFlow.js'

test('注册只在紧接着的登录中预填新账号，不沿用设备上的记住选择', () => {
  prepareLogin('newAccount')
  assert.deepEqual(loginDefaults('oldAccount'), {
    username: 'newAccount',
    registered: true,
    remember: false
  })
  assert.deepEqual(loginDefaults('oldAccount'), {
    username: 'oldAccount',
    registered: false,
    remember: true
  })
  assert.deepEqual(loginDefaults(null), { username: '', registered: false, remember: false })
})

test('仅在确认没有有效备用码和可用邮箱时提醒设置找回方式', () => {
  const settings = { email: null, backupExpiresAt: null, mailAvailable: true }
  assert.equal(needsRecoverySetup(settings), true)
  assert.equal(needsRecoverySetup({ ...settings, email: 'a***@example.test' }), false)
  assert.equal(
    needsRecoverySetup({ ...settings, email: 'a***@example.test', mailAvailable: false }),
    true
  )
  assert.equal(
    needsRecoverySetup({
      ...settings,
      backupExpiresAt: '2030-01-01T16:30:00',
      mailAvailable: false
    }),
    false
  )
  assert.equal(needsRecoverySetup(null), false)
  assert.equal(needsRecoverySetup({}), false)
})
