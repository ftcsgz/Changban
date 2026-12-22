# Service 与 Repository：业务规则放在哪里

本项目不使用 `Service` 接口加 `ServiceImpl` 的固定套法。是否需要 Service，取决于一个接口是否包含真正的业务规则、授权判断、状态变化或多处数据访问。

## 三层各自负责什么

```text
Controller  → HTTP 入口：路径、参数、响应
Service     → 业务规则：状态、授权、事务、跨 Repository 协作
Repository  → 数据访问：查找、保存、删除、派生查询
```

Controller 不应因为“能注入 Repository”就承担所有业务判断；Repository 也不应知道当前登录用户是谁。

## 主要例子：家庭绑定

### Controller 是薄入口

`src/main/java/com/changban/family/controller/FamilyBindController.java` 将不同 URL 交给一个 Service：

```text
POST /api/family/bind/request-by-family
  → FamilyBindController.requestBindByFamily
  → FamilyBindService.requestBind

POST /api/family/bind/request-by-elder
  → FamilyBindController.requestBindByElder
  → FamilyBindService.requestBindByElder

POST /api/family/bind/handle/{requestId}
  → FamilyBindController.handleRequest
  → FamilyBindService.handleRequest

DELETE /api/family/bind/request/{requestId}
  → FamilyBindService.withdraw

DELETE /api/family/bind/member/{memberId}
  → FamilyBindService.unbind
```

Controller 不在这里决定谁有权发起、是否重复、谁能批准；它只把 HTTP 请求转交给正确的方法。

### Service 承担业务规则

`src/main/java/com/changban/family/service/FamilyBindService.java` 负责：

- 从 `SecurityUtil` 获取当前用户 ID 和角色。
- 通过 `AccessControlService` 要求发起者是正确角色。
- 按手机号查找目标用户，并确认目标是对应的长辈或子女角色。
- 阻止绑定自己。
- 查询是否已有 `PENDING` 或 `BOUND` 的同一关系，阻止重复申请。
- 创建 `FamilyBind` 并写入 `initiatorRole`。
- 在处理申请时，要求当前用户必须是申请的接收者。
- 接收者处理后，状态从 `PENDING` 改为 `BOUND` 或 `REJECTED`。
- 发起者可将未处理的申请撤回为 `WITHDRAWN`，任一方可以把已绑定的关系改为 `UNBOUND`。

这些不是简单的“保存一条记录”，因此集中在 Service 中更容易测试，也避免前端绕过按钮后直接提交非法请求。

### Repository 只负责数据

`FamilyBindRepository` 负责根据 `familyId`、`elderId`、状态和发起角色查询绑定记录。[UserRepository](../../src/main/java/com/changban/user/repository/UserRepository.java) 按用途提供不同查询。家庭绑定用 `findByPhone` 查手机号，登录用 `findByUsername` 查用户名，邮箱找回用 `findByRecoveryEmail` 查已验证邮箱。Repository 不负责比较当前用户和目标用户，也不决定“是否可以同意申请”。

## 为什么要使用事务

`FamilyBindService` 在事务内执行发起、审批、撤回和解绑。双向申请先锁定同一位长辈的用户行，再检查是否存在有效申请或关系。审批和撤回锁定同一条申请，后到的操作会重新检查当前状态。解除绑定时会同时处理该成员对的历史重复关系，保留其他家庭成员的访问。

## 消息写入和实时推送的事务边界

一次求助处理可能同时改动 `help_log`、`help_progress` 和多位家人的 `inbox_entry`。跟踪 `HelpService.change` 发布的 `FamilyChange`，可以看到两种监听时机。

- `InboxService.record` 使用同步监听。在同一事务内为对应收件人保存消息。业务写入回滚时，这些消息也会回滚。
- `FamilyEventStream.committed` 使用事务提交后监听。浏览器据此刷新页面，断线期间未收到信号的家人仍可以查询自己的收件箱。

查询消息时，`InboxRepository` 把收件人条件和原始绑定是否有效的条件一起放进查询。全部已读操作带上 `throughId`，只影响用户确认前已存在且可见的记录。

## 简单 CRUD 为什么不一定要再建 Service

以步数为例，[ExerciseLogController.upsert](../../src/main/java/com/changban/health/controller/ExerciseLogController.java) 先核对目标账号权限和记录日期，再按用户与日期查询当天的记录。找到记录就更新步数和备注，找不到才创建。睡眠、体重、血氧也采用按日保存的方式，四类仓库共用 [DailyLogRepository](../../src/main/java/com/changban/health/repository/DailyLogRepository.java)。

学习时不要把“每个 Controller 必须有 Service”当作规则。应当问：

1. 是否存在状态机、复杂校验或多表协作？
2. 是否需要复用同一组规则？
3. 是否有事务边界或资源级授权？

若答案大多为“是”，则应读或创建具体 Service；若只是清晰的单实体 CRUD，额外空壳会让调用链更长而不更安全。

## 其他现有 Service 例子

| 业务 | Controller | Service | 主要 Repository / 协作 |
| --- | --- | --- | --- |
| 健康记录 | `HealthController` | `HealthService` | `HealthRecordRepository`、`AccessControlService` |
| 用药提醒 | `ReminderController` | `ReminderService` | `ReminderRepository`、`ReminderConfirmationRepository` |
| 消息阅读 | `InboxController` | `InboxService` | `InboxRepository`、`FamilyBindRepository` |
| 每周简报 | `WeeklyReportController` | `WeeklyReportService` | `WeeklyReportRepository`、各类健康明细、`InboxService` |
| 账号找回 | `RecoveryController` | `RecoveryService` | `AccountRecoveryRepository`、`UserRepository`、`RecoveryMail` |
| 日程 | `DailyScheduleController` | `DailyScheduleService` | `DailyScheduleRepository`、`AccessControlService` |
| 求助 | `HelpController` | `HelpService` | `HelpLogRepository`、`HelpNotificationLogRepository`、`EmergencyNotificationService` |

## 练习

打开 `FamilyBindService.handleRequest`，逐行标出：读取数据、授权、状态判断、状态变化、保存数据各在哪里发生。然后再对照 `FamilyBindController.handleRequest`，体会为什么 Controller 可以保持很短。
