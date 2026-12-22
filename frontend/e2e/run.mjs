import { createRequire } from 'node:module'
import { URL } from 'node:url'
import process from 'node:process'
import { checkInbox } from './inbox.mjs'
import { checkReport } from './report.mjs'
import { checkRecovery } from './recovery.mjs'
import { checkPublic } from './public.mjs'
import { checkFamily } from './family.mjs'
import { checkRealtime } from './realtime.mjs'
import { checkBinding, checkElder } from './elder.mjs'
const require = createRequire(import.meta.url)
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright')
const baseURL = new URL(process.env.CHANGBAN_QA_URL || 'http://127.0.0.1:18682').origin
if (
  !['localhost', '127.0.0.1', '[::1]'].includes(new URL(baseURL).hostname) ||
  process.env.CHANGBAN_QA_DISPOSABLE !== 'yes'
) {
  throw new Error(
    '测试会写入虚构账号。请仅对使用一次性测试库的本地实例设置 CHANGBAN_QA_DISPOSABLE=yes。'
  )
}
const cases = {
  public: checkPublic,
  binding: checkBinding,
  elder: checkElder,
  family: checkFamily,
  realtime: checkRealtime,
  inbox: checkInbox,
  report: checkReport,
  recovery: checkRecovery
}
if (process.argv[2] && !Object.hasOwn(cases, process.argv[2])) {
  throw new Error('可用场景为 ' + Object.keys(cases).join('、'))
}
const browser = await chromium.launch({
  headless: true,
  executablePath: process.env.BROWSER_EXECUTABLE || undefined
})
try {
  for (const [key, run] of Object.entries(cases)) {
    if (process.argv[2] && process.argv[2] !== key) continue
    console.log(key, await run(browser, baseURL))
  }
} finally {
  await browser.close()
}
