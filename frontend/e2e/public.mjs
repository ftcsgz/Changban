/* global document */
import process from 'node:process'
import { URL } from 'node:url'
import assert from 'node:assert/strict'

const viewports = [
  { width: 360, height: 800 },
  { width: 390, height: 844 },
  { width: 1440, height: 900 }
]

async function checkLayout(page, title) {
  const heading = page.getByRole('heading', { level: 1, name: title })
  await heading.waitFor()
  assert.equal(await page.locator('h1').count(), 1, '页面应当有且只有一个主标题')
  const layout = await page.evaluate(() => {
    const root = document.documentElement
    const outside = [
      ...document.querySelectorAll(
        '.site-header, main, footer, main :is(h1, h2, a, input, img, button, summary)'
      )
    ]
      .filter((el) => {
        const r = el.getBoundingClientRect()
        return r.width && (r.left < -1 || r.right > root.clientWidth + 1)
      })
      .map((el) => el.tagName + '.' + el.className)
    return { outside, overflow: root.scrollWidth - root.clientWidth }
  })
  const tag = page.url() + ' @ ' + page.viewportSize().width
  assert.ok(layout.overflow <= 1, '整页水平溢出 ' + tag)
  assert.deepEqual(layout.outside, [], '控件超出可视区域 ' + tag)
}

async function checkHeader(page, mobile) {
  const menu = page.locator('button.site-menu')
  const nav = page.getByRole('navigation', { name: '主导航' })
  if (mobile) {
    assert.equal(await nav.isVisible(), false)
    await menu.click()
    await nav.waitFor()
    assert.equal(await menu.getAttribute('aria-expanded'), 'true')
    await page.keyboard.press('Escape')
    assert.equal(await nav.isVisible(), false)
    await menu.click()
  } else {
    assert.equal(await menu.isVisible(), false)
  }
  await nav.getByRole('link', { name: '功能介绍' }).click()
  await checkLayout(page, '和家人建立连接')
  if (mobile) {
    assert.equal(await menu.getAttribute('aria-expanded'), 'false')
    await menu.click()
  }
  await nav.getByRole('link', { name: '帮助中心' }).click()
  await checkLayout(page, /常见问题/)
  await page.getByRole('button', { name: '家庭绑定' }).click()
  const question = page.locator('details').filter({ hasText: '如何撤回或解绑' })
  await question.locator('summary').click()
  assert.ok(await question.locator('p').isVisible())
}

async function checkForms(page) {
  const username = page.locator('input[name=username]')
  const password = page.locator('input[name=password]')
  for (const [label, role] of [
    ['我是父母', 'ROLE_ELDER'],
    ['我是子女', 'ROLE_FAMILY']
  ]) {
    await page.locator('.site-brand').click()
    await page.getByRole('link', { name: label }).click()
    await checkLayout(page, '注册账号')
    assert.equal(await page.locator('input[name=role]:checked').inputValue(), role)
  }
  await page.locator('.auth-submit').click()
  assert.equal(await page.locator('input[aria-invalid=true]').count(), 5)
  assert.ok(await username.evaluate((el) => el === document.activeElement))
  await username.fill(' abc ')
  await page.locator('input[name=name]').fill('示例')
  await page.locator('input[name=phone]').fill('123')
  await password.fill('invalid')
  await page.locator('input[name=confirmPassword]').fill('different')
  await page.locator('.auth-submit').click()
  assert.ok(await page.locator('#phone-error').isVisible())
  assert.ok(await page.locator('#confirmPassword-error').isVisible())
  assert.equal(await username.inputValue(), 'abc')
  await checkLayout(page, '注册账号')

  await page.locator('.site-login').click()
  await checkLayout(page, '登录常伴')
  await password.press('Enter')
  assert.ok(await page.locator('#username-error').isVisible())
  assert.ok(await page.locator('#password-error').isVisible())
  await page.getByRole('button', { name: '显示密码' }).click()
  assert.equal(await password.getAttribute('type'), 'text')
  await page.getByRole('button', { name: '隐藏密码' }).click()
  assert.equal(await password.getAttribute('type'), 'password')
  await checkLayout(page, '登录常伴')
}

async function checkImage(page, fail) {
  const hero = page.locator('.home-hero__image img')
  await hero.waitFor()
  await page.waitForFunction((fallback) => {
    const image = document.querySelector('.home-hero__image img')
    return (
      image?.complete &&
      image.naturalWidth > 0 &&
      /family-bind-guide|^data:image\/svg/.test(image.currentSrc) === fallback
    )
  }, fail)
}

/** 只允许匿名读取找回方式，拦截所有写请求和其他 API。 */
export async function checkPublic(browser, baseURL) {
  const origin = new URL(baseURL).origin
  const passed = []
  for (const viewport of viewports) {
    const context = await browser.newContext({
      baseURL,
      viewport,
      locale: 'zh-CN',
      reducedMotion: 'reduce',
      serviceWorkers: 'block'
    })
    try {
      const page = await context.newPage()
      page.setDefaultTimeout(10000)
      const failures = []
      let failHero = false
      let interceptedImages = 0
      let recoveryChecks = 0
      page.on('pageerror', (e) => failures.push(e.message))
      page.on('response', (response) => {
        const { pathname } = new URL(response.url())
        if (
          response.status() >= 400 &&
          !(failHero && response.status() === 503 && pathname.endsWith('/hero-home.webp'))
        ) {
          failures.push(response.status() + ' ' + pathname)
        }
      })
      await context.route('**/*', async (route) => {
        const request = route.request()
        const url = new URL(request.url())
        if (url.href === origin + '/api/public/recovery-options' && request.method() === 'GET') {
          const headers = await request.allHeaders()
          if (!headers.authorization && !headers.cookie && !request.postData()) {
            recoveryChecks++
            return route.continue()
          }
        }
        if (
          url.origin !== origin ||
          request.method() !== 'GET' ||
          /^\/(api|ws)(\/|$)/.test(url.pathname)
        ) {
          failures.push('公开页面发生意外请求 ' + request.method() + ' ' + url.pathname)
          return route.abort()
        }
        if (failHero && url.pathname.endsWith('/hero-home.webp')) {
          interceptedImages++
          return route.fulfill({ status: 503, body: '' })
        }
        return route.continue()
      })

      await page.goto('/')
      await checkLayout(page, /报声平安/)
      await checkImage(page, false)
      if (process.env.CHANGBAN_QA_SHOTS) {
        await page.locator('#nprogress').waitFor({ state: 'detached' })
        await page.screenshot({
          path: process.env.CHANGBAN_QA_SHOTS + '/public-' + viewport.width + '-home.png',
          animations: 'disabled',
          fullPage: true
        })
      }
      assert.ok(
        await page.locator('.skip-link').evaluate((el) => el.getBoundingClientRect().bottom <= 0)
      )
      await page.keyboard.press('Tab')
      assert.ok(
        await page
          .locator('.skip-link')
          .evaluate((el) => el === document.activeElement && el.getBoundingClientRect().top >= 0)
      )
      await page.keyboard.press('Enter')
      await page.getByRole('button', { name: '子女端' }).click()
      await page.getByRole('heading', { name: '了解父母近况' }).waitFor()
      await page.getByRole('button', { name: '父母端' }).click()
      await page.getByRole('heading', { name: '记下健康变化' }).waitFor()
      await checkHeader(page, viewport.width < 740)
      await checkForms(page)
      assert.equal(recoveryChecks, 2, '两次进入注册页各读取一次匿名找回选项')
      for (const [url, title] of [
        ['/privacy', '隐私说明'],
        ['/terms', '服务条款'],
        ['/contact', '需要帮助时'],
        ['/family/unknown-public-page', '找不到这个页面']
      ]) {
        await page.goto(url)
        await checkLayout(page, title)
        assert.equal(await page.locator('form').count(), 0)
      }
      failHero = true
      await page.goto('/')
      await checkImage(page, true)
      assert.equal(interceptedImages, 1)
      await checkLayout(page, /报声平安/)
      await page.locator('.site-login').click()
      await checkLayout(page, '登录常伴')
      if (viewport.width >= 881) {
        const image = page.locator('.auth-fallback')
        await image.waitFor()
        await image.evaluate((el) => el.decode())
        assert.equal(interceptedImages, 2)
      } else {
        assert.equal(await page.locator('.auth-visual').isVisible(), false)
        assert.equal(interceptedImages, 1, '移动端登录页不应请求隐藏的大图')
      }
      assert.deepEqual(failures, [], '公开页面加载异常 @ ' + viewport.width)
      passed.push(viewport.width)
    } finally {
      await context.close()
    }
  }
  return { widths: passed }
}
