/* global document */
import assert from 'node:assert/strict'
import { randomBytes, randomInt } from 'node:crypto'
import { URL } from 'node:url'

const button = (scope, name) => scope.getByRole('button', { name, exact: true })
const inbox = '/family/inbox'
const pending = (p) => p.locator('#help .help-pending')
const urgent = (p) => p.locator('.update.urgent .open')
const badge = (p) => p.locator('.inbox-link .badge')

async function fetchApi(user, path, method = 'GET', data) {
  return user.context.request.fetch('/api' + path, {
    method,
    headers: user.token ? { Authorization: 'Bearer ' + user.token } : {},
    data,
    maxRedirects: 0
  })
}
async function api(user, path, method, data) {
  const response = await fetchApi(user, path, method, data)
  assert.ok(response.ok(), path + ' HTTP ' + response.status())
  return response.json()
}
async function register(context, name, role) {
  const user = {
    context,
    name,
    role,
    username: 'box_' + randomBytes(7).toString('hex'),
    password: 'Qa!9' + randomBytes(8).toString('hex'),
    phone: '000' + String(randomInt(100000000)).padStart(8, '0')
  }
  const { username, password, phone } = user
  await api(user, '/auth/register', 'POST', { username, password, phone, name, role })
  const data = await api(user, '/auth/login', 'POST', { username, password })
  return { ...user, id: Number(data.id), token: data.token }
}
async function bind(child, parent) {
  await api(child, '/family/bind/request-by-family', 'POST', { elderPhone: parent.phone })
  const [request] = await api(parent, '/family/bind/pending-for-elder')
  await api(parent, '/family/bind/handle/' + request.id, 'POST', { action: 'accept' })
}
async function login(user) {
  const page = await user.context.newPage()
  await page.goto('/login')
  await page.locator('input[name=username]').fill(user.username)
  await page.locator('input[name=password]').fill(user.password)
  await page.locator('.auth-submit').click()
  await page.locator('.live-state[data-state=live]').waitFor({ state: 'attached' })
  user.page = page
  return page
}
async function confirm(page, name) {
  const dialog = page.locator('.n-dialog:visible').last()
  await button(dialog, name).click()
  await dialog.waitFor({ state: 'hidden' })
}
async function progress(page, action, yes) {
  await button(pending(page), action).click()
  await confirm(page, yes)
}
async function history(parent, text) {
  await parent.page
    .locator('.elder-safety-section__list .help-progress p')
    .filter({ hasText: text })
    .first()
    .waitFor()
}

async function checkInboxPages(child, dad, mom) {
  const page = child.page
  const feed = page.locator('.inbox-page')
  const send = (parent, content) =>
    api(parent, '/family/messages', 'POST', { elderId: parent.id, content })
  const status = (p, count) => p.getByText('共有 ' + count + ' 条未读消息', { exact: true })
  for (let i = 1; i <= 21; i++) await send(dad, '分页验收 ' + i)
  await status(page, 21).waitFor()
  await feed.getByLabel('消息类型').selectOption('message')
  await feed.getByLabel('按家人筛选').selectOption({ label: dad.name })
  const messages = feed.locator('li.fresh[data-category=message]')
  await messages.nth(19).waitFor()
  assert.equal(await messages.count(), 20)
  await button(feed, '加载更早的消息').click()
  await messages.nth(20).waitFor()
  assert.equal(await messages.count(), 21)
  assert.equal(await messages.filter({ hasText: dad.name }).count(), 21)
  await button(feed, '加载更早的消息').waitFor({ state: 'hidden' })

  // The confirmation applies to the snapshot, even when a new message arrives from another parent.
  const mirror = await child.context.newPage()
  try {
    await mirror.goto('/family/inbox')
    await mirror.locator('.live-state[data-state=live]').waitFor({ state: 'attached' })
    await status(mirror, 21).waitFor()
    await button(feed, '全部标为已读').click()
    await button(page.locator('.n-dialog:visible'), '确认已读').waitFor()
    await send(mom, '确认期间的新留言')
    await Promise.all([status(page, 22).waitFor(), status(mirror, 22).waitFor()])
    await confirm(page, '确认已读')
    await Promise.all([status(page, 1).waitFor(), status(mirror, 1).waitFor()])
    await feed.getByText('暂无未读消息', { exact: true }).waitFor()
    await feed.getByLabel('按家人筛选').selectOption({ label: mom.name })
    await messages.filter({ hasText: mom.name }).waitFor()
    assert.equal(await messages.count(), 1)
    const unread = await api(child, inbox + '?unread=true')
    assert.deepEqual(
      unread.items.map((item) => item.elderId),
      [mom.id]
    )
    await button(messages, '标为已读').click()
    await Promise.all([status(page, 0).waitFor(), status(mirror, 0).waitFor()])
    await badge(mirror).waitFor({ state: 'hidden' })
  } finally {
    await mirror.close()
  }
}

export async function checkInbox(browser, baseURL) {
  const url = new URL(baseURL)
  assert.ok(
    ['127.0.0.1', 'localhost', '[::1]'].includes(url.hostname) && url.port && url.pathname === '/',
    '消息测试只允许本地隔离实例'
  )
  const contexts = [],
    errors = []
  let stage = '准备两个长辈和两位子女'
  try {
    for (let i = 0; i < 4; i++) {
      const context = await browser.newContext({
        baseURL,
        locale: 'zh-CN',
        timezoneId: 'Asia/Shanghai',
        reducedMotion: 'reduce',
        viewport: i === 0 ? { width: 390, height: 844 } : { width: 1280, height: 900 }
      })
      contexts.push(context)
      context.setDefaultTimeout(12000)
      context.on('page', (page) => page.on('pageerror', (error) => errors.push(error.message)))
      await context.route('**/api/public/weather', (route) =>
        route.fulfill({ json: { ok: false } })
      )
    }
    const a = await register(contexts[0], '家人甲', 'ROLE_FAMILY')
    const b = await register(contexts[1], '家人乙', 'ROLE_FAMILY')
    const mom = await register(contexts[2], '母亲丙', 'ROLE_ELDER')
    const dad = await register(contexts[3], '父亲丁', 'ROLE_ELDER')
    await bind(a, mom)
    await bind(a, dad)
    await bind(b, mom)
    const first = await login(a)
    await first.locator('.family-picker button').filter({ hasText: dad.name }).click()
    await first
      .locator('.family-picker [aria-pressed=true]')
      .filter({ hasText: dad.name })
      .waitFor()
    await first.close()

    stage = '页面关闭后收到另一位家人的求助和留言'
    await api(mom, '/family/messages', 'POST', { elderId: mom.id, content: '晚上一起聊聊吧。' })
    const help = await api(mom, '/help/log', 'POST', {})
    const path = '/help/log/' + help.id
    const page = await a.context.newPage()
    a.page = page
    await page.goto('/family/home')
    await page.locator('.family-picker [aria-pressed=true]').filter({ hasText: dad.name }).waitFor()
    await urgent(page).filter({ hasText: mom.name }).waitFor()
    await badge(page).waitFor()
    await page.locator('.inbox-link').click()
    await page.waitForURL('**/family/inbox')
    const feed = page.locator('.inbox-page')
    await feed.locator('li.fresh[data-category=help]').waitFor()
    await feed.locator('li.fresh[data-category=message]').waitFor()
    await button(feed.locator('li.fresh[data-category=help]'), '查看进度').waitFor()
    assert.match(await feed.locator('.intro').innerText(), /确认谁在跟进/)
    assert.equal(
      await page.evaluate(
        () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1
      ),
      false
    )
    if (process.env.CHANGBAN_QA_SHOTS)
      await page.screenshot({
        path: process.env.CHANGBAN_QA_SHOTS + '/inbox-390.png',
        animations: 'disabled'
      })
    stage = '逐条标记、未读筛选和全部已读不影响其他人或求助状态'
    const before = await api(b, inbox + '/unread-count')
    await button(feed.locator('li[data-category=message]'), '标为已读').click()
    await feed.locator('li:not(.fresh)[data-category=message]').waitFor()
    await button(feed, '未读').click()
    await feed.locator('li[data-category=message]').waitFor({ state: 'hidden' })
    await button(feed, '全部标为已读').click()
    await confirm(page, '确认已读')
    await feed.getByText('暂无未读消息', { exact: true }).waitFor()
    await badge(page).waitFor({ state: 'hidden' })
    assert.deepEqual(await api(b, inbox + '/unread-count'), before)
    stage = '消息分页、家人筛选、确认期间新消息保留未读和两个标签同步'
    await checkInboxPages(a, dad, mom)
    stage = '从求助提示切换家人'
    await urgent(page).filter({ hasText: mom.name }).click()
    await page.waitForURL('**/family/care#help')
    await page.locator('.family-picker [aria-pressed=true]').filter({ hasText: mom.name }).waitFor()
    await pending(page).waitFor()
    await login(mom)
    await mom.page.goto('/elder/service#safety')
    await mom.page
      .locator('.elder-safety-section__log-status')
      .filter({ hasText: '待处理' })
      .first()
      .waitFor()
    await login(b)
    await urgent(b.page).click()
    await pending(b.page).waitFor()

    stage = '两个已绑定子女同时接手'
    const claims = await Promise.all([a, b].map((actor) => fetchApi(actor, path + '/claim', 'PUT')))
    assert.deepEqual(claims.map((r) => r.status()).sort(), [200, 409])
    const [winner, other] = claims[0].ok() ? [a, b] : [b, a]
    await history(mom, winner.name)
    await pending(other.page)
      .locator('.help-progress strong')
      .filter({ hasText: winner.name })
      .waitFor()
    assert.equal(await button(pending(other.page), '标记处理完成').count(), 0)
    assert.equal((await fetchApi(other, path + '/release', 'PUT')).status(), 409)
    stage = '交回求助和重新接手'
    await winner.page
      .locator('.update .open')
      .filter({ hasText: winner.name + '已接手' + mom.name })
      .waitFor()
    await progress(winner.page, '请其他家人接手', '确认交回')
    await history(mom, '已请其他家人接手')
    await urgent(other.page).filter({ hasText: '待接手' }).waitFor()
    await progress(other.page, '我来处理', '确认接手')
    await history(mom, other.name)
    await progress(other.page, '确认已联系', '已取得联系')
    await history(mom, '已确认取得联系')
    await winner.page
      .locator('.update .open')
      .filter({ hasText: other.name + '已联系' + mom.name + '，待完成' })
      .waitFor()
    assert.doesNotMatch(await pending(winner.page).innerText(), /请尽快联系/)
    const following = winner.page
    await following.setViewportSize({ width: 390, height: 844 })
    await following.evaluate(() =>
      document.documentElement.scrollTo({ top: 0, behavior: 'instant' })
    )
    const banner = await following.locator('.update').first().boundingBox()
    const title = await following.locator('.family-page-heading h1').boundingBox()
    assert.ok(
      banner && title && banner.y + banner.height <= title.y + 1,
      '求助提示不应盖住页面标题'
    )
    if (process.env.CHANGBAN_QA_SHOTS) {
      await following.locator('.n-message').first().waitFor({ state: 'hidden' })
      await following.screenshot({
        path: process.env.CHANGBAN_QA_SHOTS + '/contacted-390.png',
        animations: 'disabled'
      })
    }
    assert.equal((await api(mom, '/help/logs/' + mom.id))[0].status, 'pending')
    stage = '完成处理，父母查看处理时间和完整进度'
    await progress(other.page, '标记处理完成', '已处理')
    await history(mom, '已处理完成')
    await mom.page.locator('.help-progress summary').first().click()
    assert.equal(await mom.page.locator('.help-progress ol li time').count(), 5)
    if (process.env.CHANGBAN_QA_SHOTS)
      await mom.page
        .locator('.elder-safety-section__list')
        .first()
        .screenshot({
          path: process.env.CHANGBAN_QA_SHOTS + '/timeline.png',
          animations: 'disabled'
        })
    const saved = (await api(mom, '/help/logs/' + mom.id))[0]
    assert.equal(saved.completedBy, other.id)
    assert.deepEqual(
      saved.progress.map((s) => s.eventAction),
      ['claimed', 'released', 'claimed', 'contacted', 'done']
    )
    await urgent(winner.page).waitFor({ state: 'hidden' })
    stage = '接手人解绑后自动释放、收回消息和操作权限'
    const next = await api(mom, '/help/log', 'POST', {})
    await progress(winner.page, '我来处理', '确认接手')
    await history(mom, '已接手')
    await api(mom, '/family/bind/member/' + winner.id, 'DELETE')
    await button(pending(other.page), '我来处理').waitFor()
    const removed = await api(winner, inbox + '?elderId=' + mom.id)
    assert.equal(removed.items.length, 0)
    assert.equal((await fetchApi(winner, '/help/log/' + next.id + '/claim', 'PUT')).status(), 403)
    const released = (await api(mom, '/help/logs/' + mom.id)).find((row) => row.id === next.id)
    assert.equal(released.claimedBy, null)
    assert.equal(released.status, 'pending')
    assert.deepEqual(errors, [])
    return {
      coldStart: true,
      independentUnread: true,
      paginatedMessages: 21,
      readSnapshot: true,
      tabsInSync: true,
      concurrentClaims: 2,
      release: true,
      timeline: saved.progress.length,
      revoke: true
    }
  } catch (err) {
    throw new Error('消息中心与多人求助验收失败，阶段为' + stage, { cause: err })
  } finally {
    await Promise.all(contexts.map((context) => context.close()))
  }
}
