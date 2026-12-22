# 登录、JWT、授权与账号找回

登录页面把后端返回的 JWT 保存到 `localStorage`。后续业务请求用 `Authorization: Bearer <token>` 表示当前身份。2.0 在登录凭据中加入会话版本，重置密码后能让旧登录失效。

## 完整登录链

```text
views/auth/Login.vue
  → api/auth.js:login
  → POST /api/auth/login
  → AuthController.login
  → AuthenticationManager.authenticate
  → CustomUserDetailsService / UserRepository
  → JwtUtil.generateToken
  → 返回 token、role、name、id
  → localStorage
  → api/request.js
  → Authorization: Bearer <token>
  → JwtAuthenticationFilter
  → SecurityContext
  → Controller / Service
```

## 前端做什么

`frontend/src/views/auth/Login.vue`：

- 调用 `api/auth.js` 的 `login`。
- 检查响应中是否包含 token 和角色。
- 保存 `authToken`、`userRole`、`userId`、`userName` 到 `localStorage`。
- 根据 `ROLE_ELDER` 或 `ROLE_FAMILY` 进入各自首页。

`frontend/src/router/index.js`：

- 对 `requiresAuth` 路由检查是否有 token。
- 限制长辈和子女不能进入对方的路由区域。
- 遇到不支持的本地角色状态时清理会话并返回登录页。

这些检查用于前端体验；它们不能替代后端权限控制。

`frontend/src/api/request.js`：

- 在请求拦截器中把 `authToken` 加入 `Authorization: Bearer ...`。
- 对非登录接口的 401 清理本地登录状态，并在需要时跳回登录页。

## 后端做什么

### 认证（Authentication）

`AuthController` 调用 `AuthenticationManager` 校验用户名和密码。`CustomUserDetailsService` 从 `UserRepository` 读取用户、角色和会话版本，`PasswordEncoder` 使用 BCrypt 比对密码。成功后 `JwtUtil` 用 HS256 签发包含用户名、`userId`、`role` 和 `version` 的 JWT。

注册接口只允许创建 `ROLE_ELDER` 或 `ROLE_FAMILY`。手机号和用户名分别查重，缺省角色为长辈。旧社区管理角色 `ROLE_ADMIN` 已退出健康、日程、重要日期、求助、家庭、报平安和用户接口的角色白名单。历史账号数据仍保留，父母和子女访问具体记录时仍须通过归属与绑定校验。

### token 验证

`JwtAuthenticationFilter` 调用 `JwtUtil.getSession` 解析已签名的凭据并核对有效期。过滤器通过 `CustomUserDetailsService` 读取当前账号，只有 ID、角色和会话版本一致才设置 `SecurityContext`。兼容旧凭据时，缺失的版本按 0 处理。

`SecurityConfig` 让 `/api/auth/**` 与 `/api/public/**` 公开，其他业务 URL 按角色受保护，并采用无状态会话。

### 授权（Authorization）

认证只说明“是谁登录了”；授权还要说明“这个人能否操作这条数据”。

- `SecurityUtil` 从 token 取得当前 userId 和 role。
- `AccessControlService` 提供认证、角色、本人、家庭绑定、绑定申请接收者、求助管理等规则。
- `FamilyBindService`、`HelpService` 等 Service 在具体业务操作前调用这些规则。
- `HealthService`、`DailyScheduleService`、`FamilyMessageService` 及四类生活记录 Controller 共用 `AccessControlService.checkAccess`。解绑后再请求对方数据会返回 403。

## 用户忘记密码时会发生什么

先读 [SecurityCenter.vue](../../frontend/src/views/auth/SecurityCenter.vue)，再对照 [Recovery.vue](../../frontend/src/views/auth/Recovery.vue) 和 [recovery.js](../../frontend/src/api/recovery.js)。账号安全页使用已登录的 `/api/user/security`，找回页使用公开的 `/api/auth/recovery`。

1. 注册时可以额外提交 `email` 和 `emailCode`。已登录用户可以验证新邮箱，也可以用当前密码确认生成一次性备用恢复码。有效期和邮件配置见[账号找回](../getting-started/账号找回.md)。
2. 邮箱验证码或备用码验证成功后，`RecoveryService.verify` 消费本次凭证，返回用户名和一张 5 分钟有效的重置票据。只找回用户名也会用掉该次凭证。
3. `RecoveryService.reset` 在同一事务中更新密码摘要、递增 `sessionVersion`、使剩余找回凭证失效，并向本人收件箱写入安全通知。提交后关闭本人原有的实时连接。
4. 旧页面发起的下一次受保护请求无法通过版本核对。重新登录后，新 JWT 带上最新版本。

浏览器场景 [recovery.mjs](../../frontend/e2e/recovery.mjs) 用两个独立会话验证这一行为。回环 SMTP 的测试范围和运行方式见[前端说明](../../frontend/README.md)。

## localStorage 的取舍

当前 token 保存在 `localStorage`，优点是浏览器端实现直接，Axios 也容易附带 Bearer Token。风险是：如果站点发生 XSS，恶意脚本可能读取 token。

本项目当前没有把认证链改为 HttpOnly Cookie。后续若进行高安全部署，可单独评估 Cookie、CSRF 和会话策略；不要在学习文档中把尚未实施的方案说成当前实现。

## 配置和 Secret

当前基础配置为 `jwt.secret=${JWT_SECRET}`，`JwtUtil` 要求该值至少 32 字节。启动常规应用时必须提供 `JWT_SECRET`；示例文档只说明变量名，不应粘贴真实值或依赖内置默认密钥。

## CORS 与 JWT 不是同一件事

JWT 决定请求携带的身份如何被验证；CORS 决定浏览器是否可以从某个 Origin 发起跨域请求。当前 `SecurityConfig` 从 `AppProperties` 读取精确 Origin 列表，使用 `setAllowedOrigins(...)`，并设置 `allowCredentials(false)`。

生产配置中的 `APP_CORS_ORIGINS` 默认为空。部署时应显式填写实际前端域名白名单，例如逗号分隔的 `https://...` Origin；不要使用 `*`，也不要把尚未实施的 Cookie 凭证流写入当前认证设计。

## 表单契约和历史账号

阅读路径：[Login.vue](../../frontend/src/views/auth/Login.vue)、[Register.vue](../../frontend/src/views/auth/Register.vue)、[auth.js](../../frontend/src/api/auth.js)、[AuthController.java](../../src/main/java/com/changban/auth/controller/AuthController.java)、[SecurityConfig.java](../../src/main/java/com/changban/common/config/SecurityConfig.java)。

Login 持有表单、loading 和记住用户名状态，`handleLogin` 调用 `login`，POST /api/auth/login 的关键字段为 username/password。返回 token、role、name、id，均为字符串值。成功保存会话并按合法站内 redirect 或角色首页跳转，再经过路由守卫；失败由页面提示，finally 恢复 loading。登录没有独立“取消认证”流程，离开页面不等于撤回已经发出的请求。

`Register.vue` 的 `handleRegister` 在浏览器校验两次密码，提交 `username`、`password`、`name`、`phone`、`role`。后端 `RegisterRequest` 兼容可选的 `gender`，不填时保留空值。`AuthController` 编码密码并保存，成功仅返回 `message`，随后前端跳转到登录页。

历史 `ROLE_ADMIN` 账号使用正确凭据时仍可能通过 `AuthController.login` 取得令牌。前端登录页只接受父母和子女角色，路由守卫也会清理不支持的会话。后端 [SecurityConfig](../../src/main/java/com/changban/common/config/SecurityConfig.java) 对上述七组业务路径限制角色，其他角色访问会返回 403。紧急联系人另要求 `ROLE_ELDER`。

## 测试证据与限制

[AuthControllerTest](../../src/test/java/com/changban/auth/controller/AuthControllerTest.java)关闭 MVC 过滤器，验证 Controller 契约；[RetiredCommunityAuthorizationTest](../../src/test/java/com/changban/common/security/RetiredCommunityAuthorizationTest.java)通过真实登录、JWT 和过滤链验证保留角色、匿名/无效 Token、ADMIN 指定业务拒绝。[FamilyCareFlowTest](../../src/test/java/com/changban/family/FamilyCareFlowTest.java) 还验证解绑后的数据访问限制及页面路由与业务接口的区别。运行结果见[测试与验收](../quality/test-boundary.md)。

## 练习

登录后打开浏览器开发者工具的 Network 面板，查看一个 `/api/family/...` 请求的 `Authorization` 头；再进入 `SecurityConfig`、`JwtAuthenticationFilter`、`FamilyBindService`，区分哪一段在认证、哪一段在授权。
