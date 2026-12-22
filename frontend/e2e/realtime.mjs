/* global window */
import assert from 'node:assert/strict'
import { randomBytes, randomInt } from 'node:crypto'
import { URL } from 'node:url'

const button = (scope, name) => scope.getByRole('button', { name, exact: true })
const exact = (scope, text) => scope.getByText(text, { exact: true })
const board = (page) => page.locator('.family-board-messages')
const draft = (page) => page.locator('.family-board-input textarea')
const entry = (page, name) =>
  page.locator('.elder-reminder-section__list li').filter({ has: exact(page, name) })
const live = (page) => page.locator('.live-state[data-state=live]').waitFor({ state: 'attached' })
const documentId = (page) => page.evaluate(() => window.qaDocumentId)
const offset = (page) => page.evaluate(() => window.qaFamilyFrames.length)
const events = (page) =>
  page.waitForResponse((r) => new URL(r.url()).pathname === '/api/family/events')

// 在浏览器中只观察应用自己读取的分块，原样交还结果。不额外打开连接，也不等待长响应结束。
function observeFrames() {
  const read = window.ReadableStreamDefaultReader.prototype.read
  const pending = new WeakMap()
  // 浏览器时钟跨日会改变 performance.timeOrigin，用文档独有的标识判断是否刷新。
  window.qaDocumentId = window.crypto.randomUUID()
  window.qaFamilyFrames = []
  window.ReadableStreamDefaultReader.prototype.read = async function () {
    const part = await read.call(this)
    if (part.done || !(part.value instanceof Uint8Array)) return part
    const stream = pending.get(this) || { decoder: new TextDecoder(), tail: '' }
    const lines = (stream.tail + stream.decoder.decode(part.value, { stream: true })).split(/\r?\n/)
    stream.tail = lines.pop()
    pending.set(this, stream)
    for (const line of lines) {
      if (!line.startsWith('data:')) continue
      try {
        const { type, elderId, actorId, action } = JSON.parse(line.slice(5))
        if (type) window.qaFamilyFrames.push({ type, elderId, actorId, action })
      } catch {
        // 其他流的非 JSON 内容不计入本次业务事件。
      }
    }
    return part
  }
}

async function waitFrame(page, from, expected) {
  await page.waitForFunction(
    ({ from, expected }) =>
      window.qaFamilyFrames
        .slice(from)
        .some((frame) => Object.entries(expected).every(([k, v]) => frame[k] === v)),
    { from, expected },
    { timeout: 6000 }
  )
}

async function connected(page, response, from = 0) {
  assert.equal(response.status(), 200)
  assert.equal(response.request().method(), 'GET')
  assert.match(response.headers()['content-type'] || '', /^text\/event-stream/i)
  assert.ok(
    /^Bearer \S+$/.test((await response.request().allHeaders()).authorization || ''),
    '事件通道缺少身份凭据'
  )
  await Promise.all([live(page), waitFrame(page, from, { type: 'ready' })])
}

async function api(user, path, data) {
  const res = await user.context.request.fetch('/api/' + path, {
    method: data === undefined ? 'GET' : 'POST',
    data,
    headers: user.token ? { Authorization: 'Bearer ' + user.token } : {},
    maxRedirects: 0
  })
  assert.ok(res.ok(), path + ' HTTP ' + res.status())
  return res.json()
}

async function register(context, role, name) {
  const username = 'live_' + randomBytes(6).toString('hex')
  const password = 'Cb!' + randomBytes(7).toString('hex')
  const phone = '000' + String(randomInt(100000000)).padStart(8, '0')
  const user = { context, username, password, phone, role }
  await api(user, 'auth/register', { username, password, phone, role, name })
  const auth = await api(user, 'auth/login', { username, password })
  assert.equal(auth.role, role)
  return { ...user, id: Number(auth.id), token: auth.token }
}

async function signIn(user, errors) {
  const page = await user.context.newPage()
  user.page = page
  page.setDefaultTimeout(10000)
  page.on('pageerror', (e) => errors.push(e.message))
  page.on('console', (m) => {
    if (m.text().includes('[Vue]')) errors.push(m.text().slice(0, 120))
  })
  await page.addInitScript(observeFrames)
  await page.route('**/api/public/weather', (route) => route.fulfill({ json: { ok: false } }))
  await page.goto('/login')
  await page.locator('input[name=username]').fill(user.username)
  await page.locator('input[name=password]').fill(user.password)
  const [response] = await Promise.all([events(page), page.locator('.auth-submit').click()])
  await connected(page, response)
  await board(page)
    .getByText(/还没有留言/)
    .waitFor()
  user.start = await documentId(page)
}

async function confirm(page, label) {
  const dialog = page.locator('.n-dialog:visible').last()
  await button(dialog, label).click()
  await dialog.waitFor({ state: 'hidden' })
}

// 每次先记录两端已消费的帧数。必须同时有成功写响应、新鲜的目标事件和另一端可见的状态变化。
async function transfer(sender, recipient, expected, method, path, act) {
  const users = recipient ? [sender, recipient] : [sender]
  const pages = users.map((u) => u.page)
  await Promise.all(pages.map(live))
  const positions = await Promise.all(pages.map(offset))
  const urls = pages.map((p) => p.url())
  const [result] = await Promise.all([
    sender.page.waitForResponse(
      (r) => r.request().method() === method && new URL(r.url()).pathname === '/api/' + path
    ),
    act()
  ])
  assert.ok(result.ok(), path + ' HTTP ' + result.status())
  await Promise.all(
    pages.map((p, i) => waitFrame(p, positions[i], { ...expected, actorId: sender.id }))
  )
  for (const [i, p] of pages.entries()) {
    assert.equal(p.url(), urls[i], '同步期间页面发生跳转')
    assert.equal(await documentId(p), users[i].start, '同步期间页面被刷新')
  }
  return result
}

async function sendMessage(sender, recipient, elderId, content) {
  const pages = recipient ? [sender.page, recipient.page] : [sender.page]
  for (const p of pages) assert.equal(await exact(board(p), content).count(), 0)
  await draft(sender.page).fill(content)
  await transfer(
    sender,
    recipient,
    { type: 'message', elderId, action: 'created' },
    'POST',
    'family/messages',
    () => button(sender.page, '发送留言').click()
  )
  await Promise.all(pages.map((p) => exact(board(p), content).waitFor()))
  assert.equal(await draft(sender.page).inputValue(), '')
}

async function messagesAndRecovery(elder, family) {
  const a = elder.page,
    b = family.page
  const initial = '稍后再回您。'
  await draft(b).fill(initial)
  await sendMessage(elder, family, elder.id, '今天散步回来啦。')
  assert.equal(await draft(b).inputValue(), initial, '收到父母留言时草稿被覆盖')
  await draft(a).fill('准备吃饭了。')
  await sendMessage(family, elder, elder.id, initial)
  assert.equal(await draft(a).inputValue(), '准备吃饭了。', '收到子女留言时草稿被覆盖')

  const missed = '这条留言在你离线时发出。'
  await draft(b).fill('网络恢复后再发。')
  await family.context.setOffline(true)
  await b.locator('.live-state[data-state=retrying]').waitFor({ state: 'attached' })
  assert.equal(await b.evaluate(() => window.navigator.onLine), false)
  const from = await offset(b)
  await sendMessage(elder, null, elder.id, missed)
  assert.equal(await exact(board(b), missed).count(), 0)
  assert.ok(
    await b.evaluate((n) => !window.qaFamilyFrames.slice(n).some((x) => x.type === 'message'), from)
  )
  const [reopened] = await Promise.all([events(b), family.context.setOffline(false)])
  await connected(b, reopened, from)
  await exact(board(b), missed).waitFor()
  assert.equal(await draft(b).inputValue(), '网络恢复后再发。')
  assert.equal(await documentId(b), family.start)
  await sendMessage(family, elder, elder.id, '网络已恢复。')
  for (const p of [a, b]) assert.equal(await board(p).locator('.family-board-row').count(), 4)
  const saved = await api(elder, 'family/messages/' + elder.id)
  assert.deepEqual(
    saved.map((row) => row.content),
    ['今天散步回来啦。', initial, missed, '网络已恢复。']
  )
}

async function help(elder, family) {
  const a = elder.page,
    b = family.page
  await a.locator('a[href="/elder/service#contacts"]').first().click()
  await b.locator('.status-card a[href="/family/care#help"]').click()
  await exact(a, '暂无求助记录').waitFor()
  await b.locator('#help .help-empty').waitFor()
  const status = a.locator('.elder-safety-section__log-status')
  const target = { type: 'help', elderId: elder.id }
  await button(a, '发起求助').click()
  const result = await transfer(
    elder,
    family,
    { ...target, action: 'created' },
    'POST',
    'help/log',
    () => confirm(a, '确认求助')
  )
  const { id } = await result.json()
  assert.ok(id)
  await status.filter({ hasText: '待处理' }).waitFor()
  await b.locator('#help .help-pending').waitFor()
  await button(b, '标记处理完成').click()
  await transfer(
    family,
    elder,
    { ...target, action: 'done' },
    'PUT',
    'help/log/' + id + '/status',
    () => confirm(b, '已处理')
  )
  await status.filter({ hasText: '已处理' }).waitFor()
  await b.locator('#help .help-empty').waitFor()
  const saved = await api(elder, 'help/logs/' + elder.id)
  assert.equal(saved.find((row) => row.id === id)?.status, 'DONE')
}

async function reminders(creator, editor, elderId, label) {
  const a = creator.page,
    b = editor.page
  const event = (action) => ({ type: 'reminder', elderId, action })
  const path = 'health/reminders'
  const renamed = label + '调整'
  async function save(writer, reader, name, time, action) {
    const dialog = writer.page.locator('.el-dialog:visible').last()
    await dialog.locator('.reminder-owner').filter({ hasText: '长辈甲' }).waitFor()
    await dialog.locator('input').first().fill(name)
    await dialog.locator('input[type=time]').fill(time)
    await dialog.locator('input').last().fill('示例剂量')
    const response = await transfer(writer, reader, event(action), 'POST', path, () =>
      button(dialog, '保存').click()
    )
    const row = await response.json()
    assert.equal(row.userId, elderId)
    assert.ok(row.id)
    for (const p of [a, b]) await entry(p, name).filter({ hasText: time }).waitFor()
    return row.id
  }
  for (const p of [a, b]) await exact(p, '暂无用药提醒').waitFor()
  await button(a, '新增提醒').click()
  const id = await save(creator, editor, label, '08:30', 'created')
  await button(entry(a, label), '编辑').click()
  const localDraft = a.locator('.el-dialog:visible').last()
  await localDraft.locator('input').first().fill('本地未保存的修改')
  await button(entry(b, label), '编辑').click()
  assert.equal(await save(editor, creator, renamed, '09:25', 'updated'), id, '编辑不应生成新提醒')
  await button(localDraft, '载入最新提醒').waitFor()
  assert.equal(await localDraft.locator('input').first().inputValue(), '本地未保存的修改')
  assert.equal(await button(localDraft, '保存').isDisabled(), true)
  await button(localDraft, '载入最新提醒').click()
  assert.equal(await localDraft.locator('input').first().inputValue(), renamed)
  await button(localDraft, '取消').click()
  await localDraft.waitFor({ state: 'hidden' })
  const markTaken = (user) =>
    button(entry(user.page, renamed), user.id === elderId ? '确认已服' : '代记已服')
  for (const user of [creator, editor]) {
    assert.equal(await entry(user.page, label).count(), 0)
    await markTaken(user).waitFor()
  }
  await markTaken(creator).click()
  const taking = await a.locator('.n-dialog:visible').innerText()
  for (const part of ['长辈甲', renamed, '09:25', '示例剂量']) assert.ok(taking.includes(part))
  if (creator.id !== elderId) {
    assert.match(taking, /为长辈甲代记服药/)
    assert.match(taking, /家人乙.*代记/)
  }
  await transfer(creator, editor, event('taken'), 'POST', path + '/' + id + '/taken', () =>
    confirm(a, creator.id === elderId ? '确认已服' : '已核实，确认代记')
  )
  for (const p of [a, b]) await exact(entry(p, renamed), '今日已确认').waitFor()
  const saved = await api(creator, path + '/' + elderId)
  assert.equal(saved.length, 1)
  assert.ok(saved[0].id === id && saved[0].lastTakenDate)
  // Advance only the two browser clocks. Both screens should offer confirmation again on a new date.
  for (const user of [creator, editor]) {
    const p = user.page
    const refreshDay = async (instant) => {
      const fetched = p.waitForResponse('**/api/health/reminders/' + elderId)
      await p.clock.setFixedTime(instant)
      await p.evaluate(() => window.dispatchEvent(new Event('focus')))
      assert.ok((await fetched).ok())
    }
    await refreshDay(new Date(Date.now() + 86400000))
    await markTaken(user).waitFor()
    // Wait for the previous day's Element Plus tag to finish its leave transition.
    await exact(entry(p, renamed), '今日已确认').waitFor({ state: 'detached' })
    await refreshDay(new Date())
    await exact(entry(p, renamed), '今日已确认').waitFor()
  }
  await button(entry(b, renamed), '删除').click()
  const deleting = await b.locator('.n-dialog:visible').innerText()
  for (const part of ['长辈甲', renamed, '09:25', '示例剂量']) assert.ok(deleting.includes(part))
  await transfer(editor, creator, event('deleted'), 'DELETE', path + '/' + id, () =>
    confirm(b, '删除这条提醒')
  )
  for (const p of [a, b]) await exact(p, '暂无用药提醒').waitFor()
  assert.deepEqual(await api(creator, path + '/' + elderId), [])
}

export async function checkRealtime(browser, baseURL) {
  const url = new URL(baseURL)
  assert.ok(
    ['127.0.0.1', 'localhost', '[::1]'].includes(url.hostname) && url.port && url.pathname === '/',
    '仅支持本地隔离测试实例'
  )
  const contexts = [],
    errors = []
  let stage = '建立家庭关系'
  try {
    for (let i = 0; i < 2; i++)
      contexts.push(
        await browser.newContext({
          baseURL,
          locale: 'zh-CN',
          timezoneId: 'Asia/Shanghai',
          reducedMotion: 'reduce',
          viewport: { width: 1280, height: 920 }
        })
      )
    const elder = await register(contexts[0], 'ROLE_ELDER', '长辈甲')
    const family = await register(contexts[1], 'ROLE_FAMILY', '家人乙')
    await api(family, 'family/bind/request-by-family', { elderPhone: elder.phone })
    const pending = await api(elder, 'family/bind/pending-for-elder')
    assert.equal(pending.length, 1)
    await api(elder, 'family/bind/handle/' + pending[0].id, { action: 'accept' })
    stage = '双端就绪'
    await Promise.all([signIn(elder, errors), signIn(family, errors)])
    const a = elder.page,
      b = family.page
    stage = '报平安'
    await exact(b.locator('.status-card'), '今天还没有报平安').waitFor()
    await a.locator('.checkin').click()
    await transfer(
      elder,
      family,
      { type: 'checkin', elderId: elder.id, action: 'created' },
      'POST',
      'safe/checkin',
      () => confirm(a, '确认报平安')
    )
    await exact(b.locator('.status-card'), '今日已报平安').waitFor()
    await exact(a.locator('.checkin'), '已报平安').waitFor()
    stage = '双向留言、草稿和断网恢复'
    await messagesAndRecovery(elder, family)
    stage = '求助创建及处理'
    await help(elder, family)
    stage = '父母新增、子女编辑、父母确认、子女删除'
    await a.locator('.switcher a[href="/elder/service#medicine"]').click()
    await reminders(elder, family, elder.id, '父母端示例')
    stage = '子女新增、父母编辑、子女代记、父母删除'
    await reminders(family, elder, elder.id, '子女端示例')
    stage = '解除绑定时即时停止共享'
    await a.getByRole('navigation').getByRole('link', { name: '我的', exact: true }).click()
    await button(a, '解除绑定').click()
    await transfer(
      elder,
      family,
      { type: 'binding', elderId: elder.id, action: 'unbound' },
      'DELETE',
      'family/bind/member/' + family.id,
      () => confirm(a, '解除绑定')
    )
    await exact(b, '还没有绑定父母').waitFor()
    assert.equal(await b.locator('#medicine').count(), 0)
    assert.deepEqual(errors, [])
    return {
      checkin: true,
      messages: 4,
      drafts: true,
      reconnect: true,
      help: true,
      remindersBothWays: true,
      midnightReminderRefresh: true,
      editConflict: true,
      unbound: true
    }
  } catch (error) {
    throw new Error('双端同步验收失败，阶段为' + stage, { cause: error })
  } finally {
    await Promise.all(contexts.map((c) => c.close()))
  }
}
