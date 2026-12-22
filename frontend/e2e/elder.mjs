/* global document, window */
import { randomBytes, randomInt } from 'node:crypto'
import assert from 'node:assert/strict'
import { URL } from 'node:url'
import process from 'node:process'

const button = (node, name) => node.getByRole('button', { name, exact: true })
const waitText = (page, text) => page.getByText(text, { exact: true }).first().waitFor()
const shot = async (page, name) => {
  if (process.env.CHANGBAN_QA_SHOTS)
    await page.screenshot({
      path: process.env.CHANGBAN_QA_SHOTS + '/' + name + '.png',
      animations: 'disabled'
    })
}
async function responsive(page) {
  const bad = await page.evaluate(() =>
    [
      ...document.querySelectorAll(
        'main button,main input,main a,.el-dialog input,.el-dialog button'
      )
    ]
      .filter((el) => {
        const r = el.getBoundingClientRect()
        return r.width > 0 && (r.x < -1 || r.right > document.documentElement.clientWidth + 1)
      })
      .map((el) => el.className)
  )
  assert.deepEqual(bad, [], '操作元素超出屏幕')
}
async function confirm(page, label) {
  const dialog = page.locator('.n-dialog:visible').last()
  await button(dialog, label).click()
  await dialog.waitFor({ state: 'hidden' })
}

async function openAgendaTask(page, section, title, time) {
  await page.goto('/elder/home')
  const link = page.locator('.agenda a.task').filter({ hasText: title }).filter({ hasText: time })
  const target = new URL(await link.getAttribute('href'), page.url())
  const key = target.searchParams.get('task')
  assert.equal(target.hash, '#' + section)
  assert.match(key, section === 'medicine' ? /^med-\d+$/ : /^day-\d+$/)
  await link.click()
  await page.waitForURL(target.href)
  const selected = page.locator('li[data-task][aria-current="true"]:focus')
  await selected.waitFor()
  assert.equal(await selected.getAttribute('data-task'), key)
  await selected.getByText(title, { exact: true }).waitFor()
  await selected.locator('time').filter({ hasText: time }).waitFor()
  assert.equal(await page.locator('li[data-task][aria-current="true"]').count(), 1)
}
async function register(page, role, name) {
  const username = 'qa' + randomBytes(7).toString('hex'),
    password = 'Cb!' + randomBytes(7).toString('hex')
  const phone = '000' + String(randomInt(100000000)).padStart(8, '0')
  await page.goto('/register?role=' + role)
  for (const [k, v] of Object.entries({
    username,
    password,
    name,
    phone,
    confirmPassword: password
  }))
    await page.locator('input[name=' + k + ']').fill(v)
  assert.equal(await page.locator('input[name=role]:checked').inputValue(), role)
  await page.locator('.auth-submit').click()
  await page.waitForURL('**/login')
  await page.locator('input[name=username]').fill(username)
  await page.locator('input[name=password]').fill(password)
  await page.locator('input[name=password]').press('Enter')
  await page.waitForURL(role === 'ROLE_ELDER' ? '**/elder/home' : '**/family/home')
  return phone
}

async function checkGuide(page) {
  const speak = button(page, '朗读本页操作指引')
  const supported = await page.evaluate(() => {
    if (!window.speechSynthesis || !window.SpeechSynthesisUtterance) return false
    const speech = window.speechSynthesis
    const nativeSpeak = speech.speak.bind(speech)
    speech.speak = (utterance) => {
      window.guideCall = { text: utterance.text, lang: utterance.lang }
      utterance.volume = 0
      nativeSpeak(utterance)
    }
    return true
  })
  if (!supported) {
    assert.equal(await speak.count(), 0)
    return 'hidden-when-unsupported'
  }
  await speak.click()
  const guide = await page.evaluate(() => {
    window.speechSynthesis.cancel()
    delete window.speechSynthesis.speak
    return window.guideCall
  })
  assert.equal(guide.lang, 'zh-CN')
  assert.match(guide.text, /报平安.*站内求助/)
  return 'browser-speech'
}

async function checkRetiredRoutes(page) {
  const result = await page.evaluate(async () => {
    const id = window.localStorage.getItem('userId')
    const headers = { Authorization: 'Bearer ' + window.localStorage.getItem('authToken') }
    const get = (path) => window.fetch('/api/' + path, { headers })
    const response = await get('family/insight/elder/' + id)
    if (!response.ok) throw Error('家庭近况读取失败 ' + response.status)
    const summary = await response.json()
    const retired = [
      'assist/pending/' + id,
      'xunfei/health',
      ...['medicine-stock', 'visits', 'vaccinations', 'diet', 'water', 'mood'].map(
        (kind) => 'health/' + kind + '/' + id
      )
    ]
    const statuses = await Promise.all(retired.map(async (path) => (await get(path)).status))
    return {
      daily: Object.keys(summary.dailySnapshot).sort(),
      noOldSummaries: !('latestVisit' in summary || 'latestVaccination' in summary),
      statuses
    }
  })
  assert.deepEqual(result.daily, ['sleepMinutes', 'spo2', 'steps', 'weightKg'])
  assert.ok(result.noOldSummaries)
  assert.deepEqual(result.statuses, Array(8).fill(404))
  return result.statuses.length
}

async function openPair(browser, baseURL) {
  assert.ok(['localhost', '127.0.0.1', '[::1]'].includes(new URL(baseURL).hostname))
  const contexts = [],
    errors = []
  async function open() {
    const c = await browser.newContext({
      baseURL,
      locale: 'zh-CN',
      timezoneId: 'Asia/Shanghai',
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true
    })
    contexts.push(c)
    const p = await c.newPage()
    p.setDefaultTimeout(8000)
    p.on('pageerror', (err) => errors.push(err.message))
    p.on('console', (m) => {
      if (m.text().includes('[Vue]')) errors.push(m.text().slice(0, 140))
    })
    await p.route('**/api/public/weather', (r) => r.fulfill({ json: { ok: false } }))
    return p
  }
  const elder = await open(),
    family = await open()
  return { elder, family, contexts, errors }
}

export async function checkBinding(browser, baseURL) {
  const { elder, family, contexts, errors } = await openPair(browser, baseURL)
  const entry = button(elder.locator('.elder-home'), '绑定家人')
  const pending = family.locator('.pending-list').getByText('陈阿姨')
  const withdraw = button(elder, '撤回')
  const live = (page) => page.locator('.live-state[data-state=live]').waitFor({ state: 'attached' })
  const hidden = (locator) => locator.waitFor({ state: 'hidden' })
  let stage = '创建独立的父母和子女账号'
  try {
    const parentPhone = await register(elder, 'ROLE_ELDER', '陈阿姨')
    const childPhone = await register(family, 'ROLE_FAMILY', '小陈')
    await family.goto('/family/profile')
    await Promise.all([live(elder), live(family)])

    stage = '未绑定时，父母首页应在首屏显示操作入口'
    if (process.env.CHANGBAN_QA_SHOTS) await hidden(elder.locator('.n-message'))
    for (const width of [1440, 360, 390]) {
      const height = width < 500 ? 844 : 900
      await elder.setViewportSize({ width, height })
      await entry.waitFor()
      const box = await entry.boundingBox()
      assert.ok(box && box.y >= 0 && box.y + box.height <= height, '绑定入口超出首屏')
      await responsive(elder)
      if (width !== 360) await shot(elder, 'bind-home-' + width)
    }

    // 两个窗口保持打开，检查申请和处理结果能同步到另一端。
    async function invite({ fromHome = false } = {}) {
      await button(elder, '绑定家人').click()
      const input = elder.locator('#bind-family-phone')
      if (fromHome) {
        await input.waitFor()
        await shot(elder, 'bind-dialog-390')
        await input.fill('123')
        await button(elder, '发送绑定请求').click()
        await elder
          .locator('#family-bind-form')
          .getByText(/11 位数字/)
          .waitFor()
      }
      await input.fill(childPhone)
      await responsive(elder)
      const [sent] = await Promise.all([
        elder.waitForResponse('**/api/family/bind/request-by-elder'),
        button(elder, '发送绑定请求').click()
      ])
      assert.ok(sent.ok(), '父母发起申请失败')
      await hidden(input)
      if (fromHome) await elder.getByRole('link', { name: /查看或撤回申请/ }).click()
      await Promise.all([withdraw.waitFor(), pending.waitFor(), live(elder)])
      assert.equal(await button(family, '解除绑定').count(), 0)
    }

    stage = '从父母首页申请，父母撤回'
    await invite({ fromHome: true })
    await elder.locator('#outgoing:focus').waitFor()
    await family.locator('.inbox-link').click()
    await button(family, '查看申请').first().click()
    await family.waitForURL('**/family/profile#incoming')
    await family.locator('#incoming:focus').waitFor()
    await pending.waitFor()
    await withdraw.click()
    await confirm(elder, '撤回申请')
    await Promise.all([hidden(withdraw), hidden(pending)])

    stage = '从父母个人页再次申请，子女拒绝'
    await invite()
    await button(family, '拒绝').click()
    await confirm(family, '拒绝申请')
    await Promise.all([hidden(withdraw), hidden(pending)])

    stage = '子女同意父母申请，首页入口消失'
    await invite()
    await button(family, '接受').click()
    await confirm(family, '接受绑定')
    await button(elder, '解除绑定').waitFor()
    await family.locator('.member-list').getByText('陈阿姨').waitFor()
    await hidden(withdraw)
    await elder.goto('/elder/home')
    await elder.locator('.family-board-card').waitFor()
    await live(elder)
    assert.equal(await entry.count(), 0)

    stage = '子女解绑，父母首页恢复入口'
    await button(family, '解除绑定').click()
    await confirm(family, '解除绑定')
    await entry.waitFor()
    await hidden(elder.locator('.family-board-card'))

    stage = '切换简化首页后，未绑定时仍能找到入口'
    await elder.goto('/elder/profile')
    await elder.locator('.el-switch').click()
    await elder.goto('/elder/home')
    await elder.locator('.dashboard.simple').waitFor()
    await entry.waitFor()
    await responsive(elder)

    stage = '改由子女发起申请，再由子女撤回'
    await elder.goto('/elder/profile')
    await live(elder)
    const outgoing = family.locator('.outgoing-list').getByText('陈阿姨')
    const agree = button(elder, '同意')
    async function inviteParent() {
      await button(family, '绑定父母').click()
      await family.locator('#bind-parent-phone').fill(parentPhone)
      await button(family, '发送绑定请求').click()
      await Promise.all([outgoing.waitFor(), agree.waitFor()])
    }
    await inviteParent()
    await button(family, '撤回申请').click()
    await confirm(family, '撤回申请')
    await Promise.all([hidden(outgoing), hidden(agree)])

    stage = '父母拒绝后，子女可重新申请并获得确认'
    await inviteParent()
    await button(elder, '拒绝').click()
    await confirm(elder, '拒绝邀请')
    await Promise.all([hidden(outgoing), hidden(agree)])
    await inviteParent()
    stage = '父母端消息加载出错后重试，打开收到的申请'
    await elder.route('**/api/family/inbox?*', (route) => route.fulfill({ status: 503, json: {} }))
    await elder.locator('.inbox-link').click()
    const inbox = elder.locator('.inbox-page')
    await inbox.getByRole('alert').filter({ hasText: '暂时读不到消息' }).waitFor()
    assert.doesNotMatch(await inbox.innerText(), /正在核对未读消息|正在读取消息|暂无消息/)
    await elder.unroute('**/api/family/inbox?*')
    await button(inbox, '重新加载').click()
    await button(inbox, '查看申请').first().click()
    await elder.waitForURL('**/elder/profile#incoming')
    await elder.locator('#incoming:focus').waitFor()
    await agree.click()
    await confirm(elder, '同意绑定')
    await button(elder, '解除绑定').waitFor()
    await family.locator('.member-list').getByText('陈阿姨').waitFor()
    assert.deepEqual(errors, [])
    return {
      bothDirections: true,
      withdraw: true,
      reject: true,
      liveUnbind: true,
      widths: 3,
      inboxRetry: true,
      invitationFocus: 2
    }
  } catch (error) {
    console.error('双向绑定验收失败', stage)
    await shot(elder, 'failed-bind-elder')
    await shot(family, 'failed-bind-family')
    throw error
  } finally {
    await Promise.all(contexts.map((c) => c.close()))
  }
}

export async function checkElder(browser, baseURL) {
  const { elder, family, contexts, errors } = await openPair(browser, baseURL)
  let stage = '注册'
  try {
    const phone = await register(elder, 'ROLE_ELDER', '林阿姨')
    await register(family, 'ROLE_FAMILY', '小林')
    stage = '亲情绑定'
    await family.goto('/family/profile')
    await button(family, '绑定父母').first().click()
    await family.locator('#bind-parent-phone').fill(phone)
    await button(family, '发送绑定请求').click()
    await family.locator('.outgoing-list').getByText('林阿姨').first().waitFor()
    await elder.goto('/elder/profile')
    await button(elder, '同意').click()
    await confirm(elder, '同意绑定')
    await elder.locator('.identity').waitFor()
    stage = '简化首页'
    await elder.locator('.el-switch').click()
    await elder.goto('/elder/home')
    await elder.locator('.dashboard.simple').waitFor()
    await elder.goto('/elder/profile')
    await elder.locator('.el-switch').click()
    await elder.goto('/elder/home')
    await elder.locator('.dashboard dl').waitFor()
    for (const selector of ['.checkin', '.help']) {
      const b = await elder.locator(selector).boundingBox()
      assert.ok(b && b.y + b.height < 760, '两个主要操作应当在首屏')
    }
    await responsive(elder)
    stage = '浏览器朗读与退役接口'
    const guide = await checkGuide(elder)
    await button(elder, '打开账户菜单').click()
    await elder.getByRole('menuitem', { name: '使用帮助' }).click()
    await elder.waitForURL('**/help')
    await elder.getByRole('link', { name: '返回我的首页' }).click()
    await elder.waitForURL('**/elder/home')
    await elder.locator('.live-state[data-state=live]').waitFor({ state: 'attached' })
    const retiredRoutes = await checkRetiredRoutes(elder)
    stage = '报平安与站内求助'
    await elder.locator('.checkin').click()
    await confirm(elder, '确认报平安')
    await waitText(elder, '已报平安')
    await elder.reload()
    await waitText(elder, '已报平安')
    await elder.locator('.help').click()
    await confirm(elder, '确认求助')
    await family.goto('/family/home')
    await family
      .getByText(/1 条求助待处理|1 条待处理求助/)
      .first()
      .waitFor()
    stage = '已有求助时从首页查看进度，取消再次求助不会新增记录'
    const progress = elder.locator('.help').filter({ hasText: '查看求助进度' })
    await progress.filter({ hasText: '等待家人接手' }).waitFor()
    await button(elder, '再次求助').click()
    await confirm(elder, '取消')
    await progress.click()
    await elder.waitForURL('**/elder/service#progress')
    await elder.locator('#progress:focus').waitFor()
    const helpStatus = elder.locator('#progress .elder-safety-section__log-status')
    await helpStatus.filter({ hasText: '待处理' }).waitFor()
    assert.equal(await helpStatus.count(), 1)
    stage = '提醒新增、修改、确认'
    await elder.getByRole('link', { name: '用药提醒', exact: true }).first().click()
    const dialog = elder.locator('.el-dialog:visible').last()
    const list = elder.locator('.elder-reminder-section__list')
    await button(elder, '新增提醒').click()
    await dialog.getByText(/关闭网页后，手机不会收到用药提醒/).waitFor()
    if (process.env.CHANGBAN_QA_SHOTS)
      await elder.locator('.n-message').first().waitFor({ state: 'hidden' })
    await shot(elder, 'reminder-dialog')
    await dialog.locator('input[type=time]').fill('')
    await button(dialog, '保存').click()
    await dialog.locator('#reminder-name-error').waitFor()
    await dialog.locator('#reminder-time-error').waitFor()
    await dialog.locator('input').first().fill('示例提醒')
    await dialog.locator('input[type=time]').fill('08:30')
    await button(dialog, '保存').click()
    await list.getByText('示例提醒').waitFor()
    await button(list, '编辑').click()
    await dialog.locator('input').first().fill('早间提醒')
    await button(dialog, '保存').click()
    await list.getByText('早间提醒').waitFor()
    await dialog.waitFor({ state: 'hidden' })
    stage = '同名提醒按时间定位和删除'
    await button(elder, '新增提醒').click()
    await dialog.locator('input').first().fill('早间提醒')
    await dialog.locator('input[type=time]').fill('07:30')
    await dialog.locator('input').last().fill('早间示例剂量')
    await button(dialog, '保存').click()
    const duplicate = list.locator('li').filter({ hasText: '07:30' })
    await duplicate.waitFor()
    await openAgendaTask(elder, 'medicine', '早间提醒', '08:30')
    assert.equal(await list.locator('li').count(), 2)
    await button(duplicate, '删除').click()
    await shot(elder, 'delete-confirmation')
    const prompt = await elder.locator('.n-dialog:visible').innerText()
    for (const part of ['林阿姨', '早间提醒', '07:30', '早间示例剂量'])
      assert.ok(prompt.includes(part))
    assert.doesNotMatch(prompt, /08:30/)
    await confirm(elder, '删除这条提醒')
    await duplicate.waitFor({ state: 'detached' })
    await list.locator('time').filter({ hasText: '08:30' }).waitFor()
    stage = '确认和修改当日已服记录'
    await button(list, '确认已服').click()
    await confirm(elder, '确认已服')
    await list.getByText('今日已确认').waitFor()
    await elder.reload()
    await list.getByText('今日已确认').waitFor()
    await button(list, '编辑').click()
    await dialog.getByText(/今天已确认服药/).waitFor()
    assert.equal(await dialog.locator('input:disabled').count(), 2)
    await dialog.locator('input[type=time]').fill('08:50')
    await button(dialog, '保存').click()
    await list.getByText(/08:50/).waitFor()
    await responsive(elder)
    stage = '日程与纪念日'
    await elder.goto('/elder/service#schedule')
    await button(elder, '新增日程').click()
    await dialog.locator('input').first().fill('和家人散步')
    await dialog.locator('input[type=time]').fill('16:30')
    await button(dialog, '保存日程').click()
    await waitText(elder, '和家人散步')
    await openAgendaTask(elder, 'schedule', '和家人散步', '16:30')
    await button(elder, '添加').click()
    await dialog.locator('input').first().fill('家庭纪念日')
    await button(dialog, '保存').click()
    await waitText(elder, '家庭纪念日')
    await responsive(elder)
    stage = '紧急联系人新增、修改、取消删除与删除'
    await elder.goto('/elder/home')
    await elder.getByRole('link', { name: '紧急联络', exact: true }).click()
    await elder.waitForURL('**/elder/service#contacts')
    await elder.locator('#contacts:focus').waitFor()
    await button(elder, '新增联系人').click()
    const form = elder.locator('.elder-safety-section__contact-form')
    await form.locator('input').first().fill('测试联系人')
    await form.locator('input[inputmode=tel]').fill('123')
    await button(form, '保存联系人').click()
    await form
      .locator('.field-issue[role=alert]')
      .filter({ hasText: '请输入 11 位手机号码。' })
      .waitFor()
    assert.equal(await form.locator('input').first().inputValue(), '测试联系人')
    await form.locator('input[inputmode=tel]').fill('00000000001')
    await button(form, '保存联系人').click()
    await waitText(elder, '测试联系人')
    await button(elder, '编辑').click()
    await form.locator('input').first().fill('家人甲')
    await button(form, '保存修改').click()
    await elder.locator('.contact-link').getByText('家人甲').waitFor()
    await elder.goto('/elder/home')
    await elder.getByRole('link', { name: '紧急联络', exact: true }).click()
    await elder.locator('#contacts:focus').waitFor()
    const phoneLink = elder.locator('#contacts .contact-link a')
    const phoneBox = await phoneLink.boundingBox()
    assert.ok(
      phoneBox &&
        phoneBox.y > 64 &&
        phoneBox.y + phoneBox.height < elder.viewportSize().height - 72,
      '联系人号码应在可见区域'
    )
    assert.equal(await phoneLink.getAttribute('href'), 'tel:00000000001')
    await shot(elder, 'contacts')
    await button(elder, '删除').click()
    await confirm(elder, '取消')
    await elder.reload()
    await waitText(elder, '家人甲')
    await button(elder, '删除').click()
    await confirm(elder, '确认删除')
    await waitText(elder, '暂无紧急联系人')
    stage = '健康录入与趋势'
    await elder.setViewportSize({ width: 360, height: 800 })
    await elder.goto('/elder/health')
    await elder.locator('.elder-health-section__add').waitFor()
    await button(elder, '添加第一条记录').click()
    const numbers = dialog.locator('input[role=spinbutton]')
    const issues = dialog.locator('.field-issue[role=alert]')
    await button(dialog, '保存记录').click()
    await issues.filter({ hasText: /高压|收缩压/ }).waitFor()
    await numbers.nth(0).fill('119')
    await button(dialog, '保存记录').click()
    await issues.filter({ hasText: /低压|舒张压/ }).waitFor()
    await shot(elder, 'measurement-error-360')
    assert.equal(await numbers.nth(0).inputValue(), '119')
    await numbers.nth(1).fill('77')
    await button(dialog, '保存记录').click()
    await waitText(elder, '119 / 77 mmHg')
    await elder.locator('canvas').waitFor()
    await button(elder, '自选日期').click()
    await responsive(elder)
    await elder.locator('canvas').waitFor()
    await elder.locator('.n-message').first().waitFor({ state: 'hidden' })
    await elder.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }))
    await shot(elder, 'health-360')
    stage = '生活摘要'
    await elder.locator('.life button').filter({ hasText: '运动' }).click()
    await dialog.locator('input[role=spinbutton]').first().fill('3020')
    await button(dialog, '保存').click()
    await dialog.locator('.exercise-recent-item').first().waitFor()
    await responsive(elder)
    await elder.keyboard.press('Escape')
    await waitText(elder, '3020 步')
    await elder.route(
      '**/api/health/spo2/*',
      (r) => r.fulfill({ status: 503, json: { message: '测试读取失败' } }),
      { times: 1 }
    )
    for (const [label, values, result] of [
      ['血氧', ['97'], '97%'],
      ['睡眠', ['7', '30'], '7小时30分'],
      ['体重', ['61.5'], '61.5 kg']
    ]) {
      await elder.locator('.life button').filter({ hasText: label }).click()
      await dialog.locator('.el-card').waitFor()
      if (label === '血氧') {
        await button(dialog, '重新读取').waitFor()
        assert.equal(await button(dialog, '保存').count(), 0)
        await button(dialog, '重新读取').click()
      }
      const inputs = dialog.locator('input[role=spinbutton]')
      await inputs.first().waitFor()
      assert.equal(await inputs.first().inputValue(), '')
      await button(dialog, '保存').click()
      await dialog.getByRole('alert').waitFor()
      for (const [i, value] of values.entries()) await inputs.nth(i).fill(value)
      await button(dialog, '保存').click()
      await dialog.locator('.history').getByText(result, { exact: true }).waitFor()
      await responsive(elder)
      await elder.keyboard.press('Escape')
      await dialog.waitFor({ state: 'hidden' })
      await waitText(elder, result)
    }
    stage = '留言与多宽度首页'
    await elder.goto('/elder/home')
    await waitText(elder, '3020 步')
    await elder.locator('.family-board-input textarea').fill('今天去公园散步了。')
    await elder.locator('.family-board-input button').click()
    await waitText(elder, '今天去公园散步了。')
    await elder.locator('.n-message').first().waitFor({ state: 'hidden' })
    await elder.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }))
    for (const width of [360, 390, 430, 768, 1280, 1440, 1920]) {
      await elder.setViewportSize({ width, height: width < 500 ? 844 : 960 })
      await responsive(elder)
      if ([390, 1440].includes(width)) await shot(elder, 'elder-' + width)
    }
    stage = '复查日程与报平安'
    await elder.goto('/elder/service#schedule')
    await button(elder, '完成').click()
    await waitText(elder, '已完成')
    await elder.goto('/elder/service#safety')
    await waitText(elder, '今日已报平安')
    await elder
      .getByText(/最近报平安：.*\d\d:\d\d/)
      .first()
      .waitFor()
    await button(elder, '发起求助').click()
    await confirm(elder, '取消')
    await helpStatus.filter({ hasText: '待处理' }).waitFor()
    assert.equal(await helpStatus.count(), 1)
    stage = '解绑与会话保护'
    await elder.setViewportSize({ width: 360, height: 800 })
    await elder.goto('/elder/profile')
    await button(elder, '解除绑定').click()
    await confirm(elder, '解除绑定')
    await button(elder, '解除绑定').waitFor({ state: 'hidden' })
    await family.goto('/family/home')
    await family
      .getByText(/绑定父母/)
      .first()
      .waitFor()
    await elder.goto('/family/home')
    await elder.waitForURL('**/elder/home')
    await elder.locator('.help').filter({ hasText: '尚未绑定家人' }).click()
    await elder.getByText(/还未绑定家人，暂时无人能查看求助/).waitFor()
    assert.equal(await button(elder, '确认求助').count(), 0)
    await confirm(elder, '查看紧急联系人')
    await elder.waitForURL('**/elder/service#contacts')
    await elder.locator('#contacts:focus').waitFor()
    await button(elder, '发起求助').click()
    await confirm(elder, '查看紧急联系人')
    await elder.locator('#contacts:focus').waitFor()
    await elder.getByText('尚未绑定家人，暂时无人接手').waitFor()
    await responsive(elder)
    assert.deepEqual(errors, [])
    return {
      registration: 2,
      guide,
      retiredRoutes,
      bind: true,
      checkin: true,
      help: true,
      helpProgress: true,
      reminder: true,
      taskFocus: 2,
      sameNameReminders: true,
      inlineErrors: ['提醒', '手机号', '血压'],
      contact: true,
      health: true,
      lifestyle: 4,
      lifestyle503: true,
      messages: true,
      unbind: true,
      widths: 7
    }
  } catch (e) {
    await shot(elder, 'failed-elder')
    await shot(family, 'failed-family')
    console.error('父母端验收失败', stage, errors)
    throw e
  } finally {
    await Promise.all(contexts.map((c) => c.close()))
  }
}
