# 常伴 2.1 · 家庭健康与关怀

常伴是一款供父母和子女一起使用的家庭关怀网站。父母打开首页就能报平安、查看今天的用药和日程。双方确认绑定后，子女可以查看近况、留言、代记服药，和其他家人一起处理求助。

[双端使用指南](frontend/使用指南.md) · [启动说明](docs/getting-started/启动说明.md) · [账号找回](docs/getting-started/账号找回.md) · [测试记录](docs/quality/test-boundary.md) · [更新日志](CHANGELOG.md)

[下载发行版](https://github.com/ftcsgz/Changban/releases) · [贡献指南](CONTRIBUTING.md) · [安全报告](SECURITY.md) · [MIT 许可证](LICENSE)

## 页面预览

<table>
  <tr><th>父母首页</th><th>添加用药提醒</th><th>子女查看求助进度</th></tr>
  <tr>
    <td><img src="docs/screenshots/elder-390.png" width="280" alt="父母首页显示报平安时间、求助状态和今天的安排"></td>
    <td><img src="docs/screenshots/reminder-dialog.png" width="280" alt="填写药名、提醒时间和剂量，时间下方说明提醒方式"></td>
    <td><img src="docs/screenshots/contacted-390.png" width="280" alt="子女端显示谁已经联系家人，以及尚待完成的求助"></td>
  </tr>
</table>

以上为 Edge 手机尺寸预览，截图中的家庭和记录均为虚构数据。

- 电脑端可查看 [父母首页](docs/screenshots/elder-1440.png) 和 [子女首页](docs/screenshots/family-1440.png)。
- 手机端可查看 [绑定家人](docs/screenshots/bind-home-390.png) · [紧急联系人](docs/screenshots/contacts.png) · [补填血压](docs/screenshots/measurement-error-360.png) · [子女首页](docs/screenshots/family-390.png) · [消息中心](docs/screenshots/inbox-390.png) · [求助记录](docs/screenshots/timeline.png)。

## 如何启动

| 使用场景 | 操作 |
| --- | --- |
| 直接运行发行版 | 从 [Releases](https://github.com/ftcsgz/Changban/releases) 下载 JAR。准备 JDK 17 和专用 MySQL 数据库，按[启动说明](docs/getting-started/启动说明.md#运行发行版-jar)设置连接与密钥，启动后打开本机登录页。 |
| 第一次从源码运行 | 准备 JDK 17、Node.js 24、npm 和专用 MySQL 数据库。按[启动说明](docs/getting-started/启动说明.md)配置数据库连接和 JWT 密钥，选择合包运行或前后端分开运行。 |
| 已配置 IDEA 工作区 | 运行「常伴」，等后端就绪后访问 [开发版登录页](http://127.0.0.1:5174/login)。 |
| 已安装 Windows 打包版 | 先停止开发后端，再运行 `& .\scripts\start.ps1`，访问 [打包版登录页](http://127.0.0.1:8080/login)。 |

空库需要先注册。开发版默认连接 `3306/changban`，本机打包版使用独立的 `34672/changban_demo`，账号和记录分开保存。两者的后端默认都占用 8080 端口，同一时间只启动一个。打包版的构建、启停、备份和恢复步骤见 [Windows 本地维护](docs/getting-started/本地维护.md)。

本机的「常伴」「常伴后端」「常伴前端」运行配置位于 `JavaProject/.run`。单独检出本仓库时，可按 [IDEA 启动说明](docs/getting-started/启动说明.md#idea)添加配置，或直接[在终端构建](#开发与验证)。开发时 Vite 会自动更新页面。

## 首次登录与绑定家人

1. 父母和子女分别注册，用用户名登录。点头像进入「账号安全」，生成备用码并单独保存。邮件服务可用时也能验证找回邮箱。
2. 父母或子女都可以从「我的」发出绑定申请，填写对方注册时的手机号。未绑定的父母也可以从首页点「绑定家人」。对方在消息中心点「查看申请」，核对身份并同意后完成绑定。要绑定多位家人，请分别申请。
3. 从消息中心查看错过的通知。子女可以切换父母查看健康数据，在「家庭关怀」查看求助进度。两端的健康页均可查看每周简报。

**站内求助需要家人打开常伴查看。** 未绑定时，报平安仅自己可见，求助无法送达。遇到紧急情况请直接打电话。点「紧急联络」可查看保存的号码。常伴不会自动拨号、发短信或保证响应时间。关闭网页后，手机不会收到用药提醒。

## 这一版能做什么

| 功能 | 日常用法 |
| --- | --- |
| 消息中心 | 按家人、类别、未读状态查找通知。重登保留未读，每个收件人分别管理。已读不会结束求助。 |
| 多人求助协同 | 查看谁已接手、何时取得联系、何时完成。接手人可以释放，其他家人可以继续处理。 |
| 每周家庭健康简报 | 默认查看上个完整自然周，切换历史周，补录后查看更新的统计。缺失数据保留空白。 |
| 用户名和密码找回 | 用预存备用码或已验证邮箱证明身份。重置后旧会话失效。未预先设置找回方式的账号需要在仍可登录时完成设置。 |
| 家庭日常 | 保留双端实时报平安、留言、用药及代记、联系人、日程和重要日期，支持血压、血糖、心率、睡眠、步数、体重和血氧记录。 |

![用虚构数据演示的每周家庭健康简报](docs/screenshots/weekly-1280.png)

[手机版简报](docs/screenshots/weekly-360.png) · [找回账号](docs/screenshots/recovery-390.png) · [核对同名用药提醒](docs/screenshots/delete-confirmation.png)

## 升级与兼容性

现有父母端与子女端继续使用站内求助、家庭实时更新和浏览器朗读。健康页保留测量记录与睡眠、步数、体重、血氧四类生活记录。用药提醒与逐次确认继续可用。

原讯飞服务和远程协助、药品库存、就诊、接种、饮水、饮食、心情接口已下线。若另有旧客户端直接调用这些接口，请在切换前核对[更新记录](CHANGELOG.md)。2.1 沿用 V21，未新增数据库迁移。更早版本跨越 V15 时会删除四张退役表，请先[备份并验证恢复](docs/getting-started/启动说明.md#升级旧库前)。

## 项目结构

用 IDEA 打开含 `settings.gradle` 的 `Changban` 根目录即可导入工程。前端在 `frontend`，后端在 `src`，可直接合成一个可执行 JAR。

| 目录 | 用途 |
| --- | --- |
| [src/main/java/com/changban](src/main/java/com/changban/) | Spring Boot 的 12 个业务和公共模块 |
| [src/main/resources/db/migration](src/main/resources/db/migration/) | MySQL 的 Flyway 迁移，当前为 V21 |
| [frontend](frontend/README.md) | Vue 3 页面、请求封装、组件、单测和浏览器验收 |
| [scripts](scripts/) | 构建、启动、停止、备份和隔离恢复 |
| [docs](docs/) | 使用、设计、接口、学习和验收资料 |
| `runtime` | 本机程序、数据库、密钥、日志、备份与测试副本，禁止公开 |
| `releases` | 本机各版验收包，与源码分开保存 |

两个本机目录均从 Git 和源码 ZIP 排除。**迁移已有库前先备份并验证可恢复性。** [本地维护](docs/getting-started/本地维护.md)说明恢复到独立数据库的步骤。单纯替换 JAR 无法回退数据库结构。

## 开发与验证

使用 JDK 17、Node.js 24 和 npm，在项目根目录运行以下命令。全新检出首次构建需要下载依赖。

```powershell
npm.cmd --prefix frontend ci
.\gradlew.bat -PwithFrontend check bootJar
```

上述命令检查前后端并生成 `build/libs/Changban-2.1.0.jar`。需要更新本机打包版时，按[本地维护说明](docs/getting-started/本地维护.md)运行 `scripts/build.ps1`。脚本仅在停机且包内容变化时安装到 `runtime/app/changban.jar`。手工运行请先按[启动说明](docs/getting-started/启动说明.md)配置专用 MySQL 和 JWT 密钥。浏览器验收会创建虚构家庭，只能在测试库执行。

- [系统架构](docs/architecture/系统架构.md) · [业务流程](docs/architecture/业务流程.md) · [数据库设计](docs/database/数据库设计.md) · [81 条接口映射](docs/api/后端接口完整清单.md)
- [学习路线](docs/learning/00-learning-roadmap.md) · [后端测试](src/test/java/com/changban/) · [前端单测](frontend/tests/) · [浏览器测试](frontend/e2e/) · [持续集成](docs/quality/持续集成.md)
- [历史资料](docs/archive/) 保留早期设计与测试记录，当前可操作功能以双端使用指南为准。
