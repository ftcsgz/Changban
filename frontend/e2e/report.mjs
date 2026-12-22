/* global document */
import assert from 'node:assert/strict'
import { randomBytes, randomInt } from 'node:crypto'
import { URL } from 'node:url'

async function api(context, path, user, data) {
  const res = await context.request.fetch('/api/' + path, {
    method: data === undefined ? 'GET' : 'POST',
    headers: user ? { Authorization: 'Bearer ' + user.token } : {},
    maxRedirects: 0,
    data
  })
  assert.ok(res.ok(), path + ' HTTP ' + res.status())
  return res.json()
}

async function register(context, role, name) {
  const username = 'week_' + randomBytes(6).toString('hex')
  const password = 'Cb!' + randomBytes(7).toString('hex')
  const phone = '000' + String(randomInt(100000000)).padStart(8, '0')
  await api(context, 'auth/register', null, { username, password, phone, role, name })
  const auth = await api(context, 'auth/login', null, { username, password })
  return { id: Number(auth.id), token: auth.token, username, password, phone }
}

async function signIn(page, user, portal) {
  await page.goto('/login')
  await page.locator('input[name=username]').fill(user.username)
  await page.locator('input[name=password]').fill(user.password)
  await page.locator('.auth-submit').click()
  await page.waitForURL('**/' + portal + '/home')
}

export async function checkReport(browser, baseURL) {
  const u = new URL(baseURL)
  assert.ok(
    ['127.0.0.1', 'localhost', '[::1]'].includes(u.hostname) && u.port && u.pathname === '/',
    '仅支持本地隔离测试实例'
  )
  const parents = await browser.newContext({
    baseURL,
    timezoneId: 'Asia/Shanghai',
    viewport: { width: 360, height: 800 }
  })
  const children = await browser.newContext({
    baseURL,
    timezoneId: 'Asia/Shanghai',
    viewport: { width: 1280, height: 920 }
  })
  const errors = []
  try {
    const elder = await register(parents, 'ROLE_ELDER', '周报甲')
    const family = await register(children, 'ROLE_FAMILY', '周报乙')
    await api(children, 'family/bind/request-by-family', family, { elderPhone: elder.phone })
    const invites = await api(parents, 'family/bind/pending-for-elder', elder)
    await api(parents, 'family/bind/handle/' + invites[0].id, elder, { action: 'accept' })
    const path = 'health/weekly/' + elder.id
    const empty = await api(parents, path, elder)
    assert.equal(empty.hasData, false)
    await api(parents, 'health/records', elder, {
      userId: elder.id,
      type: 'BP',
      systolic: 121,
      diastolic: 78,
      recordDate: empty.weekStart
    })
    await api(parents, 'health/exercise', elder, {
      userId: elder.id,
      steps: 4270,
      logDate: empty.weekEnd
    })
    const second = new Date(empty.weekStart + 'T00:00:00Z')
    second.setUTCDate(second.getUTCDate() + 1)
    for (const [type, value, recordDate] of [
      ['HEART_RATE', 72, empty.weekStart],
      ['HEART_RATE', 76, empty.weekEnd],
      ['GLUCOSE', 5.6, empty.weekStart],
      ['GLUCOSE', 6.2, second.toISOString().slice(0, 10)],
      ['GLUCOSE', 5.8, empty.weekEnd]
    ])
      await api(parents, 'health/records', elder, { userId: elder.id, type, value, recordDate })
    for (const [logDate, weightKg] of [
      [empty.weekStart, 62.4],
      [empty.weekEnd, 62.1]
    ]) {
      await api(parents, 'health/weight', elder, { userId: elder.id, logDate, weightKg })
    }
    const [a, b] = await Promise.all([parents.newPage(), children.newPage()])
    for (const page of [a, b]) {
      page.setDefaultTimeout(12000)
      page.on('pageerror', (e) => errors.push(e.message))
      await page.route('**/api/public/weather', (route) => route.fulfill({ json: { ok: false } }))
    }
    await Promise.all([signIn(a, elder, 'elder'), signIn(b, family, 'family')])
    await a.goto('/elder/health')
    await a.locator('.weekly-toggle').click()
    await b.goto('/family/health?weekStart=' + empty.weekStart + '#weekly')
    for (const page of [a, b]) {
      const body = page.locator('#weekly-body')
      await body.locator('[data-metric=systolic]').getByText('121 mmHg').waitFor()
      await body.locator('[data-metric=steps]').getByText('合计 4270 步').waitFor()
      await body.locator('[data-metric=heartRate]').getByText('74 bpm').waitFor()
      await body
        .locator('[data-metric=weight]')
        .getByText(/减少 0.3 kg/)
        .waitFor()
      await body.locator('[data-metric=spo2]').getByText('未记录').waitFor()
      const trend = body.locator('[data-trend=glucose]')
      assert.equal(await trend.locator('circle').count(), 3)
      assert.equal(await trend.locator('.segment').count(), 1)
      assert.equal(await trend.locator('time').count(), 7)
      await trend.getByText('5.8', { exact: true }).waitFor()
      assert.ok(await body.getByRole('button', { name: '后一周' }).isDisabled())
      assert.equal(
        await page.evaluate(
          () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1
        ),
        false
      )
      if (process.env.CHANGBAN_QA_SHOTS)
        await body.screenshot({
          path: process.env.CHANGBAN_QA_SHOTS + '/weekly-' + page.viewportSize().width + '.png',
          style: '.portal-head { visibility: hidden !important }',
          animations: 'disabled'
        })
      await body.getByRole('button', { name: '前一周' }).click()
      await body.getByText(/暂无可汇总/).waitFor()
      await body.getByRole('button', { name: '返回上周' }).click()
      await body.locator('[data-metric=diastolic]').getByText('78 mmHg').waitFor()
    }
    assert.deepEqual(errors, [])
    return { bothRoles: true, weekNavigation: true, backfill: true, emptyWeek: true }
  } finally {
    await Promise.all([parents.close(), children.close()])
  }
}
