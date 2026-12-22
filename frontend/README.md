# 常伴 2.1 前端

常伴用 Vue 3 和 Vite 提供公开站、父母端和子女端。第一次使用可先看[操作指南](使用指南.md)。数据库和后端配置见[项目说明](../README.md)与[启动说明](../docs/getting-started/启动说明.md)。

## 本地开发

[package.json](package.json) 要求 Node.js `^20.19.0 || >=22.12.0`。在仓库根目录打开 PowerShell，首次安装按锁文件执行。

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

默认地址为 [http://127.0.0.1:5174](http://127.0.0.1:5174)，端口占用时以终端输出为准。公开页可独立浏览，注册、登录和两端业务需要先启动后端。

- [Vite 配置](vite.config.js)将开发环境的 `/api` 请求代理到 `127.0.0.1:8080`。双端实时更新使用同一路径下的 SSE。后端端口改变时也要调整代理。
- [请求入口](src/api/request.js)读取 `VITE_API_BASE_URL`，默认使用同源 `/api`。前端环境变量会写入浏览器资源，请勿放入密钥。修改后重启开发服务或重新构建。
- [路由表](src/router/index.js)将页面组合到 [PublicSiteLayout](src/layouts/PublicSiteLayout.vue) 和两端共用的 [PortalLayout](src/layouts/PortalLayout.vue)。复用逻辑位于 [composables](src/composables/)。

## 从页面找到实现

| 功能 | 入口与主要文件 |
| --- | --- |
| 双向绑定 | 父母与子女共用 [BindingDialog.vue](src/components/family/BindingDialog.vue)。确认邀请、查看联系人和求助进度时，[useSectionFocus.js](src/composables/useSectionFocus.js) 在数据就绪后定位目标。 |
| 今日安排 | [ElderHome.vue](src/views/elder/ElderHome.vue) 生成用药和日程入口，[taskFocus.js](src/utils/taskFocus.js) 按类型和记录编号定位具体条目。 |
| 首次登录 | [loginFlow.js](src/components/auth/loginFlow.js) 临时传递注册用户名。[RecoveryNudge.vue](src/components/auth/RecoveryNudge.vue) 在没有可用找回方式时提供设置入口。 |
| 家庭同步 | [useFamilyEvents.js](src/composables/useFamilyEvents.js) 在每个已登录标签页维护一条 SSE 连接，通过 [familyStream.js](src/utils/familyStream.js) 读取 `/api/family/events`。 |
| 消息中心 | [InboxView.vue](src/views/notification/InboxView.vue) 调用 [inbox.js](src/api/inbox.js)，[消息跳转](src/utils/inbox.js)按家人和消息类型定位页面。 |
| 协作求助 | [FamilyUpdates.vue](src/components/family/FamilyUpdates.vue) 核对所有已绑定家人的求助。[helpProgress.js](src/utils/helpProgress.js) 区分待接手、已接手、已联系。[HelpCareCard.vue](src/components/family/care/HelpCareCard.vue) 提供进度操作。 |
| 生活记录 | [健康记录组件](src/components/elder/health/records/)共用一套录入和校验逻辑，支持睡眠、步数、体重和血氧。 |
| 每周简报 | 双端健康页共用 [WeeklyReport.vue](src/components/report/WeeklyReport.vue) 和 [WeeklyTrend.vue](src/components/report/WeeklyTrend.vue)。`#weekly` 展开简报，`weekStart` 指向已结束一周的周一。 |
| 账号找回 | [账号组件](src/components/auth/)封装邮箱验证和密码输入。[SecurityCenter.vue](src/views/auth/SecurityCenter.vue) 设置邮箱和备用码。[Recovery.vue](src/views/auth/Recovery.vue) 验证身份并找回用户名或重置密码。 |

## 检查与打包

以下命令在 `frontend/` 执行。也可以用 `npm.cmd run check` 连续执行前三项。

```powershell
npm.cmd run lint
npm.cmd run format:check
npm.cmd test
npm.cmd run build
```

[单元测试](tests/)覆盖日期、健康查询参数、今日安排、服药标记等逻辑。构建输出到 `dist/`，可用 `npm.cmd run preview -- --host 127.0.0.1` 预览。

合包前安装前端依赖，再在仓库根目录执行 `.\gradlew.bat -PwithFrontend bootJar`。该选项会构建网站并写入 JAR。反向代理需要对 `/api/family/events` 关闭响应缓冲，并允许长连接。单独托管 `dist/` 时，请把前端页面路由回退到 `index.html`，保留 API 和静态资源各自的响应状态。

## 浏览器验收

[Playwright 入口](e2e/run.mjs)要求目标位于本机回环地址。**完整验收会注册虚构账号并写入业务记录，请使用一次性测试库。** 下例由同一测试实例提供网页和 API。

1. 在后端终端按[启动说明](../docs/getting-started/启动说明.md)准备测试专用数据库和随机密钥。启动前设置以下测试参数，保持 SMTP 用户名和密码为空。

```powershell
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '18682'
$env:SPRING_MAIL_HOST = '127.0.0.1'
$env:SPRING_MAIL_PORT = '18685'
$env:CHANGBAN_MAIL_FROM = 'changban@example.test'
$env:MANAGEMENT_HEALTH_MAIL_ENABLED = 'false'
```

2. 按启动说明运行包含前端的测试 JAR。确认 [测试首页](http://127.0.0.1:18682/) 可打开后，在另一终端进入 `frontend/`，运行以下命令。若已有 Chromium 或 Edge，可把 `BROWSER_EXECUTABLE` 设为浏览器可执行文件的完整路径，略过安装命令。

```powershell
npx.cmd playwright install chromium
$env:CHANGBAN_QA_URL = 'http://127.0.0.1:18682'
$env:CHANGBAN_QA_DISPOSABLE = 'yes'
$env:CHANGBAN_QA_SMTP = '18685'
try {
    npm.cmd run test:e2e
} finally {
    Remove-Item Env:CHANGBAN_QA_DISPOSABLE, Env:CHANGBAN_QA_URL, Env:CHANGBAN_QA_SMTP
}
```

只跑一组时，将测试命令改成 `npm.cmd run test:e2e -- report`，最后一项可替换为下表中的组名。

| 组名 | 检查内容 |
| --- | --- |
| [public](e2e/public.mjs) | 公开站、身份入口、页面适配和图片加载失败时的回退 |
| [binding](e2e/elder.mjs) | 未绑定父母首页入口、双向申请、消息读取失败后重试、跳转到申请、撤回、拒绝、重新申请、同意与解绑 |
| [elder](e2e/elder.mjs) | 朗读与帮助、退役接口、报平安、求助进度、日程与同名提醒定位、补填血压、生活记录、紧急联系人与解绑 |
| [family](e2e/family.mjs) | 子女端绑定、切换家人、健康明细与旧响应隔离 |
| [realtime](e2e/realtime.mjs) | 双端事件流、断网重连、用药编辑冲突与解绑 |
| [inbox](e2e/inbox.mjs) | 按家人筛选、消息分页、两标签同步、批量已读期间的新消息、多人接手与交回、已联系横幅及手机标题位置 |
| [report](e2e/report.mjs) | 双端历史周切换、空周、补录、测量趋势断点与周统计 |
| [recovery](e2e/recovery.mjs) | 注册后预填用户名、备用码提示与离页确认、找回用户名、重置密码、旧会话退出及新密码登录 |

`recovery` 组读取 `CHANGBAN_QA_SMTP` 并在 `127.0.0.1:18685` 启动临时收件器。请留出该端口，测试邮件只在本机接收。设置后还检查注册验证、更换邮箱和验证码找回。关闭后端邮件服务并清除该变量后，单独复跑备用码流程。测试会核对后端开关，设置不一致时会失败。外部邮箱投递需另行验证，详见[账号找回](../docs/getting-started/账号找回.md)。
