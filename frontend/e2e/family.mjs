import process from 'node:process'
/* global document, requestAnimationFrame, window */
import assert from 'node:assert/strict'
import { randomBytes, randomInt } from 'node:crypto'
import { URL } from 'node:url'

async function api(context, path, account, data) {
  const response = await context.request.fetch('/api/' + path, {
    method: data === undefined ? 'GET' : 'POST',
    headers: account ? { Authorization: 'Bearer ' + account.token } : {},
    data,
    maxRedirects: 0
  })
  assert.ok(response.ok(), path + ' HTTP ' + response.status())
  return response.json()
}

async function account(context, role, name) {
  const username = 'qa_' + randomBytes(7).toString('hex')
  const password = 'Qa!' + randomBytes(7).toString('hex')
  // 仅给一次性测试库造数，000 前缀不指向真实用户的手机。
  const phone = '000' + String(randomInt(100000000)).padStart(8, '0')
  await api(context, 'auth/register', null, { username, password, name, phone, role })
  const login = await api(context, 'auth/login', null, { username, password })
  assert.equal(login.role, role)
  return { ...login, id: Number(login.id), username, password, phone }
}

async function accept(context, parent) {
  const pending = await api(context, 'family/bind/pending-for-elder', parent)
  assert.equal(pending.length, 1)
  await api(context, 'family/bind/handle/' + pending[0].id, parent, { action: 'accept' })
}

async function verifyWidth(page) {
  const overflow = await page.evaluate(() => {
    const width = document.documentElement.clientWidth
    const outside = [
      ...document.querySelectorAll('main :is(button, a, input, textarea, canvas, h1, h2, summary)')
    ]
      .filter((el) => {
        const box = el.getBoundingClientRect()
        return box.width && (box.left < -1 || box.right > width + 1)
      })
      .map((el) => el.tagName + '.' + el.className)
    return { outside, over: document.documentElement.scrollWidth > width + 1 }
  })
  assert.deepEqual(overflow, { outside: [], over: false }, '页面或按钮横向溢出 ' + page.url())
}

function unavailable(route) {
  return route.fulfill({ status: 503, json: { message: '测试暂时不可用' } })
}

// 先挂起第一位家人的真实响应，再切换成员，让旧响应最后抵达。
async function checkLateHelp(page, first, second) {
  const target = '**/api/help/logs/' + first.id
  let resume
  const paused = new Promise((resolve) => {
    resume = resolve
  })
  await page.route(
    target,
    async (route) => {
      const response = await route.fetch()
      await paused
      await route.fulfill({ response })
    },
    { times: 1 }
  )
  const firstRequest = page.waitForRequest(target)
  const firstResponse = page.waitForResponse(target)
  try {
    await first.button.click()
    await firstRequest
    await second.button.click()
    await page.locator('#help .help-empty').waitFor()
  } finally {
    resume()
  }
  const delayed = await firstResponse
  assert.ok(delayed.ok())
  await delayed.finished()
  await page.evaluate(
    () =>
      new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(() => resolve())))
  )
  assert.equal(await second.button.getAttribute('aria-pressed'), 'true')
  assert.equal(await page.locator('#help .help-pending').count(), 0, '过期求助覆盖了新成员的数据')
  assert.ok(await page.locator('#help .help-empty').isVisible())
}

export async function checkFamily(browser, baseURL) {
  const url = new URL(baseURL)
  assert.ok(
    ['127.0.0.1', 'localhost', '[::1]'].includes(url.hostname) && url.port && url.pathname === '/',
    '请使用本地隔离测试实例'
  )
  const context = await browser.newContext({
    baseURL,
    locale: 'zh-CN',
    reducedMotion: 'reduce',
    viewport: { width: 1366, height: 900 }
  })
  context.setDefaultTimeout(12000)
  try {
    const family = await account(context, 'ROLE_FAMILY', '林晓')
    const first = await account(context, 'ROLE_ELDER', '林叔叔')
    const second = await account(context, 'ROLE_ELDER', '许阿姨')
    const page = await context.newPage()
    const errors = []
    page.on('pageerror', (error) => errors.push(error.message))
    for (const parent of [first, second])
      parent.button = page.locator('.family-picker button').filter({ hasText: parent.name })

    await page.goto('/login')
    await page.locator('input[name=username]').fill(family.username)
    await page.locator('input[name=password]').fill(family.password)
    await page.locator('.auth-submit').click()
    await page.getByRole('heading', { name: '还没有绑定父母' }).waitFor()
    assert.equal(await page.locator('.status-card').count(), 0)
    await page.getByRole('link', { name: '去绑定父母' }).click()
    await page.locator('.bind-button').click()
    await page.locator('#bind-parent-phone').fill(first.phone)
    await page.getByRole('button', { name: '发送绑定请求' }).click()
    await page.locator('.outgoing-list').getByText(first.name).waitFor()
    await accept(context, first)
    await api(context, 'family/bind/request-by-family', family, { elderPhone: second.phone })
    await accept(context, second)
    const help = await api(context, 'help/log', first, {})
    await api(context, 'safe/checkin', second, {})
    await api(context, 'health/records', first, {
      userId: first.id,
      type: 'BP',
      systolic: 119,
      diastolic: 77
    })
    await api(context, 'family/messages', first, {
      elderId: first.id,
      content: '方便时给我回个电话吧。'
    })

    // Reopening a healthy, connected page must also show the other parent's existing request.
    await page.evaluate(
      (id) => window.localStorage.setItem('familySelectedElderId', String(id)),
      second.id
    )
    await page.clock.setFixedTime(new Date('2026-12-31T23:59:30+08:00'))
    await page.goto('/family/home')
    await page
      .locator('.update.urgent')
      .getByText(/林叔叔有站内求助/)
      .waitFor()
    await page
      .locator('.family-page-heading')
      .getByText(/12月31日/)
      .waitFor()
    await page.locator('.status-card').getByText('今日已报平安').waitFor()
    assert.equal(await second.button.getAttribute('aria-pressed'), 'true')
    const call = page.locator('.status-card .mobile-call')
    assert.equal(await call.getAttribute('href'), 'tel:' + second.phone)
    assert.match(await call.textContent(), /致电许阿姨/)
    await page.setViewportSize({ width: 360, height: 800 })
    await verifyWidth(page)
    const refreshed = page.waitForResponse('**/api/family/insight/elder/' + second.id)
    await page.clock.setFixedTime(new Date('2027-01-01T00:01:00+08:00'))
    await page.evaluate(() => window.dispatchEvent(new Event('focus')))
    await page
      .locator('.family-page-heading')
      .getByText(/1月1日/)
      .waitFor()
    assert.ok((await refreshed).ok())
    await page.clock.setFixedTime(new Date())
    await page.setViewportSize({ width: 1366, height: 900 })
    await page.route('**/api/family/insight/elder/*', unavailable, { times: 1 })
    await page.goto('/family/home')
    await page.locator('.status-card [role=alert]').waitFor()
    assert.doesNotMatch(
      await page.locator('.status-card').innerText(),
      /状态正常|总体平稳|今日已报平安|今天还没有报平安/
    )
    await page.locator('.status-card').getByRole('button', { name: '重新加载' }).click()
    await page.locator('.today-grid').waitFor()
    await first.button.click()
    await page.locator('.status-card').getByText('有 1 条求助待处理').waitFor()
    assert.equal(
      await page.locator('.contact-panel a[href^="tel:"]').getAttribute('href'),
      'tel:' + first.phone
    )
    await verifyWidth(page)
    const board = page.locator('.family-board-messages')
    const input = page.locator('.family-board-input textarea')
    await board.getByText('方便时给我回个电话吧。').waitFor()
    if (process.env.CHANGBAN_QA_SHOTS) {
      const size = page.viewportSize()
      await page.locator('#nprogress').waitFor({ state: 'detached' })
      await page.locator('.n-message').first().waitFor({ state: 'hidden' })
      for (const width of [390, 1440]) {
        await page.setViewportSize({ width, height: width === 390 ? 844 : 960 })
        await verifyWidth(page)
        await page.screenshot({
          path: process.env.CHANGBAN_QA_SHOTS + '/family-' + width + '.png',
          animations: 'disabled'
        })
      }
      await page.setViewportSize(size)
    }
    await input.fill('留给父亲的草稿')
    await second.button.click()
    await page.getByRole('heading', { name: '今日已报平安' }).waitFor()
    await board.locator('.board-empty').waitFor()
    assert.equal(await input.inputValue(), '')
    assert.doesNotMatch(await board.innerText(), /方便时给我回个电话吧。/)
    await input.fill('仅发送给母亲')
    await page.getByRole('button', { name: '发送留言' }).click()
    await board.getByText('仅发送给母亲').waitFor()
    await first.button.click()
    await board.getByText('方便时给我回个电话吧。').waitFor()
    assert.equal(await input.inputValue(), '留给父亲的草稿')
    assert.doesNotMatch(await board.innerText(), /仅发送给母亲/)
    assert.deepEqual(
      (await api(context, 'family/messages/' + second.id, second)).map((row) => row.content),
      ['仅发送给母亲']
    )
    assert.deepEqual(
      (await api(context, 'family/messages/' + first.id, first)).map((row) => row.content),
      ['方便时给我回个电话吧。']
    )

    await page.route('**/api/help/logs/' + first.id, unavailable, { times: 1 })
    await page.getByRole('link', { name: '去处理求助' }).click()
    await page.waitForURL('**/family/care#help')
    await page.locator('#help [role=alert]').waitFor()
    assert.equal(await page.locator('#help .help-empty, #help .help-card__list button').count(), 0)
    await page.locator('#help').getByRole('button', { name: '重新加载' }).click()
    await page.locator('#help .help-pending').waitFor()
    await second.button.click()
    await page.locator('#help .help-empty').waitFor()
    await checkLateHelp(page, first, second)

    await first.button.click()
    await page.locator('#help').getByRole('button', { name: '标记处理完成' }).click()
    await page.getByRole('button', { name: '已处理', exact: true }).click()
    await page.locator('#help .help-empty').waitFor()
    const records = await api(context, 'help/logs/' + first.id, first)
    assert.equal(records.find((row) => row.id === help.id)?.status, 'DONE')
    assert.deepEqual(await api(context, 'help/logs/' + second.id, second), [])

    await page.setViewportSize({ width: 360, height: 800 })
    await verifyWidth(page)
    await page.goto('/family/health')
    await page
      .locator('.summary-line')
      .getByText(/119\/77/)
      .waitFor()
    await page.locator('.trend canvas').waitFor()
    await verifyWidth(page)
    await page.locator('.trend summary').click()
    await page
      .locator('.trend li')
      .getByText(/119\/77/)
      .waitFor()
    await page.locator('.health-metric-item').filter({ hasText: '睡眠' }).click()
    await page.getByText('该时段暂未记录睡眠。').waitFor()
    await page.keyboard.press('Escape')
    await page.locator('.family-health-details-drawer').waitFor({ state: 'hidden' })
    await second.button.click()
    await page.locator('.trend__empty').waitFor()
    await page.locator('.summary-line').getByText('暂无测量记录').waitFor()
    assert.doesNotMatch(await page.locator('main').innerText(), /119\/77/)
    await verifyWidth(page)
    const otherTab = await context.newPage()
    await otherTab.goto('/family/profile')
    await otherTab.getByRole('button', { name: '打开账户菜单' }).click()
    await otherTab.getByText('退出登录', { exact: true }).click()
    await Promise.all([page.waitForURL('**/login'), otherTab.waitForURL('**/login')])
    await page.getByRole('heading', { name: '登录常伴' }).waitFor()
    assert.equal(await page.locator('.family-page').count(), 0)
    assert.deepEqual(errors, [], '子女端出现运行时错误')
    return {
      members: 2,
      crossDayReload: true,
      otherParentHelpAndDialTarget: true,
      unbound: true,
      insight503: true,
      help503: true,
      delayedHelp: true,
      isolatedMessages: true,
      completedHelp: 1,
      tabLogout: true,
      healthWidth: 360
    }
  } finally {
    await context.close()
  }
}
