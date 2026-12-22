# Spring MVC 请求流：从 HTTP 到数据库

当前后端是 Spring Boot 应用。一次需要登录的请求通常经过下面的链路：

```text
HTTP Request
  → SecurityConfig 的过滤链
  → JwtAuthenticationFilter
  → Spring SecurityContext
  → Controller
  → Service
  → Repository
  → JPA / Database
```

## 1. SecurityConfig 先定义边界

`src/main/java/com/changban/common/config/SecurityConfig.java` 定义 `SecurityFilterChain`：

- `/api/auth/**` 与 `/api/public/**` 是公开接口。
- 健康、日程、家庭、求助等业务接口要求相应已登录角色。
- 后端使用无状态会话（`SessionCreationPolicy.STATELESS`）。
- `JwtAuthenticationFilter` 被放在 `UsernamePasswordAuthenticationFilter` 前。

这一步决定“请求是否可进入业务层”，而不是决定某个子女是否可查看指定父母的数据。后一个问题需要业务授权。

## 2. JwtAuthenticationFilter 建立认证上下文

`src/main/java/com/changban/common/security/JwtAuthenticationFilter.java` 的工作顺序是：

1. 读取 `Authorization` 请求头。
2. 仅接受 `Bearer <token>` 格式。
3. 调用 `JwtUtil.getSession` 校验签名和有效期，取得用户名、账号 ID、角色和会话版本。
4. 用 `CustomUserDetailsService` 加载账号，核对 ID、角色和版本。重置密码会递增数据库中的版本。
5. 验证成功后清除认证对象中的密码凭据，将认证结果放进 `SecurityContextHolder`。

`JwtUtil` 签发 token 时写入 `userId`、`role`、`version` 和用户名 subject。`SecurityUtil` 提供当前用户 ID 和角色，供业务服务核对。

## 3. 示例：读取健康趋势

```text
GET /api/health/records/{userId}?type=BP&range=week
  → SecurityConfig：要求已登录的 ELDER / FAMILY
  → JwtAuthenticationFilter：验证 token
  → HealthController.getHealthRecords(...)
  → HealthService.getHealthRecords(...)
  → AccessControlService.checkAccess(userId)
  → HealthDateRange.resolve(range, startDate, endDate)
  → HealthRecordRepository.findByUserIdAndTypeAndRecordDateBetweenOrderByRecordDateAscIdAsc(...)
  → health_record 表
```

`AccessControlService` 读取当前身份后分别检查两种角色。

- `ROLE_ELDER` 只能访问自己的 `userId`。
- `ROLE_FAMILY` 必须在 `family_bind` 中与该长辈存在 `BOUND` 关系。

这说明 Controller 上的“已登录角色”校验与 Service 内的“是否有权访问这个具体资源”校验是两道不同的门。

## 4. 示例：家庭绑定申请

```text
POST /api/family/bind/request-by-family
  → SecurityConfig
  → JwtAuthenticationFilter
  → FamilyBindController.requestBindByFamily(...)
  → FamilyBindService.requestBind(...)
  → SecurityUtil 读取当前用户
  → AccessControlService.assertRole(...)
  → UserRepository 查找目标长辈
  → UserRepository.findForUpdateById 锁定同一位长辈的用户行
  → FamilyBindRepository 查重并保存 FamilyBind
  → family_bind 表
```

在这个例子中，`FamilyBindController` 只保留 HTTP 入口；手机号校验、角色判断、重复申请、状态创建都在 `FamilyBindService`。

## 5. 登录为何是特殊例子

`AuthController.java` 直接与 Spring Security 基础设施协作：

```text
POST /api/auth/login
  → AuthController.login
  → AuthenticationManager.authenticate
  → CustomUserDetailsService / UserRepository
  → JwtUtil.generateToken
  → 返回 token、role、name、id
```

登录、注册、密码编码和 token 签发紧密连接 Spring Security。当前不为了形式再套一层空的 `AuthService`，阅读时应重点理解其安全契约。

## 6. Controller、Service、Repository 的边界

- Controller：处理路径、HTTP 参数、调用服务、返回结果。
- Service：业务规则、状态机、授权协作、跨多个 Repository 的工作和事务。
- Repository：基于实体读取和保存数据。

步数记录由 [ExerciseLogController](../../src/main/java/com/changban/health/controller/ExerciseLogController.java) 校验访问权限后直接调用仓库。家庭绑定、求助进度、日程和用药确认则由各自的 Service 处理状态变化和事务。

## 7. 区分页面地址和 API 地址

直接刷新 `/family/care` 或 `/elder/health` 时，`SecurityConfig` 允许浏览器读取客户端入口，`PortalRoutes` 将页面转发到 `/index.html`。Vue 路由守卫随后依据登录状态决定显示哪个页面。访问 `/api/family/elders` 仍须通过过滤链。缺失的 `/assets/` 文件应返回 404。

## 8. 接口返回后怎样通知另一端

用 `PUT /api/help/log/{id}/claim` 跟踪求助接手。控制器将求助编号和可选版本交给 `HelpService.change`。服务核对身份、当前家庭关系和求助版本，写进度并发布家庭事件。若已有其他家人接手，返回 409。前端应重新读取进度。

`InboxService.record` 在业务事务内写收件箱，`FamilyEventStream` 监听事务提交后的事件并通知已连接的页面。后者通过 `GET /api/family/events` 建立 SSE 连接，初次请求仍由 JWT 过滤器认证。详见[业务流程](../architecture/业务流程.md)。

## 练习

选择浏览器 Network 面板中的一个 `/api/...` 请求，依次找到：前端 API 函数、Controller 映射、Service 方法、Repository 方法和实体。不要只停在 Controller；找到数据最终写入或读取的地方才算追踪完成。
