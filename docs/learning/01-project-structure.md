# 常伴 2.1 的目录与职责

Vue 从路由定位页面，Java 先按业务模块组织，再在模块内区分接口、服务、实体和持久化。下面只列源码与学习资料，构建产物和缓存不参与阅读。

## 总调用图

```text
Browser
  → Vue Router
  → View
  → Component / Composable
  → API Module
  → Axios request.js
  → HTTP
  → Spring Security
  → Controller
  → Service
  → Repository
  → JPA
  → Database
```

实际请求可以省去部分层次。`FamilyProfile.vue` 直接调用绑定相关 API，`EmergencyContactController` 直接操作联系人 Repository。先读[紧急联系人](11-emergency-contacts.md)，再用[家庭绑定](07-family-bind-flow.md)理解多表业务的服务层。

## 前端结构

```text
frontend/src/
├─ api/              # 按接口领域封装请求
├─ assets/           # 图片等静态源码资源
├─ components/       # 可在多个页面使用的组件
│  ├─ auth/          # 账号表单外壳、邮箱验证与密码框
│  ├─ elder/         # 长辈端可复用业务组件
│  ├─ family/        # 子女端业务和两端共用的家庭组件
│  └─ report/        # 双端共用的每周简报、周切换与趋势图
├─ composables/      # 可复用响应式状态与异步操作
├─ layouts/          # 路由级公共壳
├─ plugins/          # 图标等应用插件注册
├─ router/           # 路由表和导航守卫
├─ styles/           # 全局样式与设计职责划分
├─ utils/            # 无界面的通用辅助代码
└─ views/
   ├─ notification/  # 双端共用消息中心
   ├─ auth/          # 登录、注册、账号安全与找回
   ├─ public/        # 公开站页面
   ├─ elder/         # 长辈端路由页面
   └─ family/        # 子女端路由页面
```

### `api/`

`api/health.js`、`api/family.js`、`api/relationships.js`、`api/schedule.js`、`api/safety.js`、`api/inbox.js` 和 `api/recovery.js` 分别描述各组接口。它们共用 `api/request.js` 的基础地址、身份凭据和错误处理。

页面状态和业务弹窗由组件持有。查询邮箱功能是否开启时，`api/recovery.js` 使用独立的 `fetch`，避免附带登录凭据。

### `components/`

职责：可由多个页面或布局组合的 UI 与交互区域。例如：

- `components/elder/health/ElderHealthSection.vue`：健康记录筛选、新增和趋势图组合。
- [健康页生活记录](../../frontend/src/components/elder/health/records/)共用录入卡片和校验工具。
- `components/elder/service/ElderScheduleSection.vue`：今日待办。
- `components/elder/profile/ElderFamilySection.vue`：长辈端家庭绑定展示与处理。
- `components/family/care/HelpCareCard.vue`：子女端查看和处理求助。

不应放：顶层路由配置或全站布局。

### `composables/`

职责：将响应式数据和请求动作包装成可复用函数。例如：

- `useHealthTrend.js`：趋势筛选状态和健康记录加载。
- `useSafetyActions.js` 管理长辈首页报平安和站内求助的确认与提交。
- `useFamilyCare.js` 管理子女端父母列表、当前选择和近况摘要。
- `useFamilyEvents.js` 管理同一标签页中的实时连接、组件订阅和断线恢复。
- `useReminder.js`、`useSchedule.js`、`useSafety.js`：提醒、日程和安全状态。

不应放：只服务一个 CSS 选择器的逻辑或后端 Controller 规则。

### `layouts/`

职责：路由页面共用的壳和导航。

- `PublicSiteLayout.vue`：公开站页面。
- `ElderAppLayout.vue`：长辈端导航与内容出口。
- `FamilyAppLayout.vue`：子女端导航与内容出口。
- `PortalLayout.vue` 由两端共用，提供顶部消息入口、会话菜单、实时状态和移动端导航。

不应放：某一张业务卡片的表单细节。

### `views/`

这里按路由保存各个页面。每周简报由两端健康页共同引用，源码见[简报组件](../../frontend/src/components/report/WeeklyReport.vue)。

- `views/auth/Login.vue`、`Register.vue`、`Recovery.vue`、`SecurityCenter.vue`
- `views/notification/InboxView.vue` 在两端复用，详情入口根据角色与消息类型决定。
- `views/public/HomeView.vue`、`AboutView.vue`、`HelpView.vue`、`ContactView.vue` 等
- `views/elder/ElderHome.vue`、`ElderHealth.vue`、`ElderService.vue`、`ElderProfile.vue`
- `views/family/FamilyHome.vue`、`FamilyHealth.vue`、`FamilyCare.vue`、`FamilyProfile.vue`

两端健康页都组合了 `WeeklyReport.vue`。子女切换家人时按新 ID 重新创建简报组件，避免旧请求影响当前选择。

### `styles/`

`main.js` 会加载下列样式文件，它们的职责不同：

- `global.css`：浏览器基础样式、reset 与真正全局规则。
- `design-system.css`：登录后长辈端/子女端的设计 token 与应用级规则。
- `auth-pages.css`：登录、注册页面。
- `public-site.css`：公开站页面。
- `main.css`：已有的入口级样式。

## 后端结构

```text
src/main/java/com/changban/
└─ <业务模块>/
   ├─ controller/    # HTTP 入口
   ├─ dto/           # 接口参数和展示数据
   ├─ entity/        # JPA 实体
   ├─ repository/    # 查询与持久化
   └─ service/       # 业务规则与事务
```

这是模块内部的常见结构。具体子目录按需要设置。打开[后端源码](../../src/main/java/)后，可以直接搜索类名。以 `WeeklyReportController` 为起点，进入 `WeeklyReportService.read`，再看它如何复用健康、用药和求助记录。

### 按模块找代码

应用入口为 [ChangbanApplication](../../src/main/java/com/changban/ChangbanApplication.java)。同一模块内的类围绕相近业务组织。

| 模块 | 建议从这里读起 |
| --- | --- |
| `auth`、`user` | 登录、注册与找回由 `auth` 处理。账号实体 `User` 和用户查询在 `user`。 |
| `family`、`message` | `FamilyBindService` 管理授权关系，`FamilyMessageService` 管理家庭留言。 |
| `health`、`medication`、`schedule` | 健康测量、用药、日程各有模块。用药接口沿用 `/api/health/reminders`，后端从 `medication` 下的 `ReminderController` 进入。 |
| `safety`、`notification`、`realtime` | `HelpService` 记录求助经过，`InboxService` 写入站内消息，`FamilyEventStream` 通知在线页面刷新。 |
| `report` | `WeeklyReportJob` 定时发布，`WeeklyReportService` 负责汇总。 |
| `common` | 共用配置、认证过滤器、权限检查与异常处理。`BusinessTime` 给用药确认和简报提供北京时间。 |

### 后端目录怎样分工

| 目录         | 负责什么                               | 当前例子                                             | 不应放什么     |
| ------------ | -------------------------------------- | ---------------------------------------------------- | -------------- |
| `config`     | 应用、安全与初始化配置                | `SecurityConfig`、`PortalRoutes`、`DataInitializer` | 具体页面逻辑   |
| `controller` | URL、HTTP 方法、参数和响应             | `HealthController`、`FamilyBindController`           | 大段状态流转   |
| `dto`        | 约束请求形状或提供展示视图             | `CreateScheduleRequest`、`CreateSleepLogRequest`         | JPA 查询实现   |
| `entity`     | 表的 Java 映射                         | `HealthRecord`、`FamilyBind`                         | HTTP 规则      |
| `repository` | JPA 查询与持久化                       | `HealthRecordRepository`、`FamilyBindRepository`     | 授权判断       |
| `service`    | 规则、跨表协作、事务、授权协作         | `FamilyBindService`、`HelpService`                   | 路由注解       |
| `security`   | token 校验与用户加载                   | `JwtAuthenticationFilter`、`JwtUtil`                 | 具体健康业务   |
| `util`       | 轻量公共帮助                           | `SecurityUtil`、`HealthDateRange`                     | 页面状态       |

## 数据库与资源

```text
src/main/resources/
├─ application.properties
├─ application-dev.properties
├─ application-prod.properties
├─ application-example.properties
└─ db/migration/
   └─ V1__...sql 到 V21__...sql
```

`PortalRoutes` 将已登记的客户端页面路径转发到 `/index.html`。带前端构建的 JAR 提供打包后的页面。单独开发时可从 Vite 访问网站，见[前端说明](../../frontend/README.md)。

Flyway 保存数据库的演变过程。当前家庭绑定由 `FamilyBind` 实体映射到 `family_bind`，早期的 `family_relation` 表只保留在数据库中。查表时先核对[数据库设计](../database/数据库设计.md)，再找现行实体和仓库。

## 一条小练习

从 `router/index.js` 的 `/family/profile` 开始，找到 `FamilyProfile.vue`，再找到 `api/family.js` 中的绑定请求函数，最后进入 `FamilyBindController` 和 `FamilyBindService`。能完成这条追踪，就已经掌握了本项目最常见的定位方式。
