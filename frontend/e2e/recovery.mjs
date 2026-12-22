import assert from 'node:assert/strict'
import { createServer } from 'node:net'
import { setTimeout as delay } from 'node:timers/promises'

// Accept mail on loopback only, without relaying it or writing messages to disk.
async function receiver(port) {
  const codes = new Map()
  const sockets = new Set()
  const server = createServer((socket) => {
    sockets.add(socket)
    socket.on('close', () => sockets.delete(socket))
    socket.on('error', () => socket.destroy())
    socket.setEncoding('utf8')
    socket.write('220 localhost ESMTP\r\n')
    let address = '',
      mail = false,
      lines = [],
      buffer = ''
    socket.on('data', (chunk) => {
      buffer += chunk
      for (let at; (at = buffer.indexOf('\r\n')) >= 0; ) {
        const line = buffer.slice(0, at)
        buffer = buffer.slice(at + 2)
        if (mail) {
          if (line !== '.') {
            lines.push(line)
            continue
          }
          mail = false
          const raw = lines.join('\r\n')
          const body = raw.slice(raw.indexOf('\r\n\r\n') + 4)
          const text = /Content-Transfer-Encoding: base64/i.test(raw)
            ? Buffer.from(body, 'base64').toString('utf8')
            : body.replace(/=\r\n/g, '')
          const code = text.match(/\b\d{8}\b/)?.[0]
          if (code) codes.set(address, code)
          lines = []
          socket.write('250 received\r\n')
        } else if (/^RCPT TO:/i.test(line)) {
          address = line.match(/<([^>]+)>/)?.[1]
          socket.write('250 OK\r\n')
        } else if (line === 'DATA') {
          mail = true
          socket.write('354 End with dot\r\n')
        } else if (line === 'QUIT') {
          socket.end('221 Bye\r\n')
        } else socket.write('250 localhost\r\n')
      }
    })
  })
  await new Promise((resolve, reject) => {
    server.once('error', reject)
    server.listen(port, '127.0.0.1', resolve)
  })
  return {
    async code(address) {
      for (let t = 0; t < 120; t++) {
        if (codes.has(address)) {
          const code = codes.get(address)
          codes.delete(address)
          return code
        }
        await delay(100)
      }
      throw new Error('本机 SMTP 未收到测试验证码，请确认测试后端与接收端使用同一端口')
    },
    async close() {
      for (const socket of sockets) socket.destroy()
      await new Promise((resolve) => server.close(resolve))
    }
  }
}

export async function checkRecovery(browser, baseURL) {
  const port = Number(process.env.CHANGBAN_QA_SMTP)
  const mailbox = port ? await receiver(port) : null
  const options = { baseURL, viewport: { width: 390, height: 844 }, locale: 'zh-CN' }
  const owner = await browser.newContext(options)
  const visitor = await browser.newContext(options)
  const page = await owner.newPage()
  const other = await visitor.newPage()
  const suffix = String(Date.now()).slice(-9)
  const username = 'recover' + suffix
  const password = 'Example1820'
  const newPassword = 'Example2941'
  const first = 'a' + suffix + '@example.test'
  const second = 'b' + suffix + '@example.test'
  const button = (p, name) => p.getByRole('button', { name, exact: true })
  const input = async (p, selector, value) => {
    try {
      await p.locator(selector).fill(value)
    } catch {
      throw new Error('账号找回页面未能填写字段 ' + selector)
    }
  }
  const heading = (p, name) => p.getByRole('heading', { name, exact: true }).waitFor()
  const errors = []
  for (const p of [page, other]) p.on('pageerror', () => errors.push('页面脚本异常'))
  const sendCode = async (p, address) => {
    await input(p, '#email', address)
    await button(p, '发送验证码').click()
    await input(p, '#email-code', await mailbox.code(address))
  }
  try {
    // A failed options read must not require typing an email or prevent use of a backup.
    await other.route('**/api/public/recovery-options', (route) => route.abort(), { times: 2 })
    for (const path of ['/register', '/recovery']) {
      await other.goto(path)
      await other.getByText(/暂时无法确认邮箱服务/).waitFor()
      assert.equal(await other.locator('#email, #email-code, .mail-choice').count(), 0)
      if (path === '/recovery') assert.ok(await other.locator('#backup').isEditable())
    }
    const settings = page.waitForResponse(
      (response) => response.url() === new URL('/api/public/recovery-options', baseURL).href
    )
    await page.goto('/register?role=ROLE_ELDER')
    await page.evaluate(() => localStorage.setItem('rememberedUsername', 'previousUser'))
    const availability = await settings
    assert.ok(availability.ok())
    const { mailAvailable } = await availability.json()
    assert.equal(typeof mailAvailable, 'boolean')
    assert.equal(
      mailAvailable,
      Boolean(mailbox),
      mailbox ? '测试后端未启用 SMTP' : '备用码专项要求先关闭后端邮件服务'
    )
    if (!mailAvailable) {
      await page.getByText(/本站未启用邮箱找回/).waitFor()
      assert.equal(await page.locator('.mail-choice, #email, #email-code').count(), 0)
      await page.getByText(/生成并保存备用恢复码/).waitFor()
    }
    await input(page, '#username', username)
    await input(page, '#name', '测试长辈')
    await input(page, '#phone', '19' + suffix)
    await input(page, '#password', password)
    await input(page, '#confirmPassword', password)
    if (mailbox) {
      await page.getByLabel('验证找回邮箱（可选）').check()
      await page.locator('.auth-submit').click()
      await page.locator('#email-error').waitFor()
      await sendCode(page, first)
    }
    await page.locator('.auth-submit').click()
    await page.waitForURL('**/login')
    await page.getByText(/注册成功，用户名已填好/).waitFor()
    assert.equal(await page.locator('#username').inputValue(), username)
    assert.equal(await page.getByLabel('记住用户名', { exact: true }).isChecked(), false)
    assert.equal(
      await page.evaluate(() => localStorage.getItem('rememberedUsername')),
      'previousUser'
    )
    await input(page, '#password', password)
    const recoveryCheck = page.waitForResponse('**/api/user/security')
    await page.locator('.auth-submit').click()
    await page.waitForURL('**/elder/home')
    assert.ok((await recoveryCheck).ok())
    assert.equal(await page.evaluate(() => localStorage.getItem('rememberedUsername')), null)
    if (mailAvailable) {
      await page.waitForFunction(() =>
        sessionStorage.getItem('changban:recovery-checked:' + localStorage.getItem('userId'))
      )
      assert.equal(await page.locator('.recovery-nudge').count(), 0)
      await button(page, '打开账户菜单').click()
      await page.getByText('账号安全', { exact: true }).first().click()
    } else {
      await page.getByRole('link', { name: '去设置', exact: true }).click()
    }
    await heading(page, '账号安全')
    if (!mailAvailable) {
      await page.getByText(/本站暂未启用邮件发送/).waitFor()
      assert.equal(await button(page, '验证邮箱').count(), 0)
    }
    if (mailbox) {
      await page.getByText('已验证 a***@example.test', { exact: true }).waitFor()
      await button(page, '更换邮箱').click()
      await input(page, '#current-password', password)
      await sendCode(page, second)
      await button(page, '确认验证').click()
      await page.getByText('已验证 b***@example.test', { exact: true }).waitFor()
    }
    await button(page, '生成备用码').click()
    await input(page, '#current-password', password)
    await button(page, '确认生成').click()
    const backup = await page.locator('.saved code').innerText()
    assert.ok(/^[A-Z2-9]{4}(-[A-Z2-9]{4}){6}$/.test(backup), '备用码分组格式不正确')
    assert.equal(
      await page.evaluate(
        () => globalThis.document.documentElement.scrollWidth <= globalThis.innerWidth
      ),
      true
    )
    await button(page, '已保存，隐藏').click()
    await other.goto('/login')
    await other.getByRole('link', { name: '找回用户名' }).click()
    await heading(other, '找回用户名')
    if (mailAvailable) await other.getByLabel('备用恢复码', { exact: true }).check()
    else {
      await other.getByText(/本站未启用邮箱找回/).waitFor()
      assert.equal(await other.locator('#email, #email-code, .auth-roles').count(), 0)
      assert.ok(await other.locator('#backup').isEditable())
    }
    if (process.env.CHANGBAN_QA_SHOTS)
      await other.screenshot({
        path: process.env.CHANGBAN_QA_SHOTS + '/recovery-390.png',
        animations: 'disabled'
      })
    await input(other, '#backup', backup)
    await button(other, '验证身份').click()
    await other.getByText(username, { exact: true }).waitFor()
    await other.getByText(/备用码已使用/).waitFor()
    await button(other, '重新验证身份').click()
    await button(other, '留在本页').click()
    await other.getByText(username, { exact: true }).waitFor()
    await other.getByRole('link', { name: '记得密码，去登录' }).click()
    await button(other, mailbox ? '结束验证' : '留在本页').click()
    const replay = await visitor.request.post('/api/auth/recovery/verify', { data: { backup } })
    assert.equal(replay.status(), 400)
    if (mailbox) {
      await other.getByRole('link', { name: '忘记密码？' }).click()
      await sendCode(other, second)
      await button(other, '验证身份').click()
    } else await button(other, '忘了密码，现在重置').click()
    await button(other, '确认重置').click()
    await other.locator('#password-error').waitFor()
    await input(other, '#password', newPassword)
    await input(other, '#confirmation', newPassword)
    await button(other, '确认重置').click()
    await other.getByText('密码已重置', { exact: true }).waitFor()
    // A still-open stream is terminated and its old bearer can no longer reconnect.
    await page.waitForURL(/\/login\?/, { timeout: 15000 })
    assert.ok(await page.evaluate(() => localStorage.getItem('authToken') === null))
    await other.getByRole('link', { name: '返回登录' }).click()
    await input(other, '#username', username)
    await input(other, '#password', newPassword)
    await other.locator('.auth-submit').click()
    await other.waitForURL('**/elder/home')
    if (!mailAvailable) {
      await button(other, '暂不设置').click()
      await other.reload()
      await other.getByRole('button', { name: '打开账户菜单' }).waitFor()
      assert.equal(await other.locator('.recovery-nudge').count(), 0)
    }
    assert.deepEqual(errors, [])
    return {
      backup: true,
      username: true,
      reset: true,
      previousSessionRevoked: true,
      registrationPrefill: true,
      backupLeaveGuard: true,
      recoveryNudge: true,
      unavailableOptionsFallback: true,
      noMailBackupOnly: !mailAvailable,
      registerBindRecoverSMTP: !!mailbox
    }
  } finally {
    await Promise.all([owner.close(), visitor.close(), mailbox?.close()])
  }
}
