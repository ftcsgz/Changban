# 报平安与站内求助

长辈可以主动记录平安，也可以请已绑定家人联系自己。家人需要打开常伴查看记录。系统不会自动拨打电话或发送短信。收件箱已读只影响收件人自己的列表，发起人可以查看接手、联系与完成进度。

## 长辈如何发出请求

[长辈首页](../../frontend/src/views/elder/ElderHome.vue) 使用 [useSafetyActions.js](../../frontend/src/composables/useSafetyActions.js) 确认和提交。[日常安排](../../frontend/src/views/elder/ElderService.vue) 的安全联络页通过 [ElderSafetySection.vue](../../frontend/src/components/elder/service/ElderSafetySection.vue) 发出确认事件，由页面确认后再调用对应操作。两处入口共用 [safety.js](../../frontend/src/api/safety.js)。

| 操作 | 请求 | 持久化结果 |
| --- | --- | --- |
| 报平安 | `POST /api/safe/checkin` | 当天一条已完成的 `DailySafeLog` |
| 查看今日状态 | `GET /api/safe/today-status` | 返回 `hasCheckedIn`，已完成时带确认时间和来源 |
| 查询历史 | `GET /api/safe/history?days=7` | 返回含今天在内的七天记录，最近的在前 |
| 发起站内求助 | `POST /api/help/log` | 创建状态为 `pending` 的 `HelpLog` |

[SafeCheckinService](../../src/main/java/com/changban/safety/service/SafeCheckinService.java) 仅允许长辈操作。它在同一事务中锁定本人账号，核对当天已完成记录后再写入。重复提交不会重复记入。历史查询默认 30 天，参数允许 1 至 366 天。兼容接口 `POST /api/safe/auto-checkin` 需另行调用，只有当天存在所指定类型的健康记录时才会自动记录。

长辈页面在求助前检查已绑定家人。尚未绑定时，页面会提示当前无人能查看，并建议直接打电话。后端 [HelpService](../../src/main/java/com/changban/safety/service/HelpService.java) 按长辈登录身份建立求助，忽略请求体中的用户 ID。直接调用后端能创建记录，不保证已有家人可查看。

## 子女如何看见和处理求助

1. `GET /api/family/insight/elder/{elderId}` 返回 `checkedInToday`、`checkinTime`、`pendingHelpCount` 等摘要字段。[FamilyInsightService](../../src/main/java/com/changban/family/service/FamilyInsightService.java) 将未处理求助放在 `attentionReasons` 首位。每天 18 点起尚未报平安时另列一项。未上报心跳不会触发提醒。
2. 进入 `/family/care#help`，[HelpCareCard.vue](../../frontend/src/components/family/care/HelpCareCard.vue) 读取 `GET /api/help/logs/{userId}`，可按 `status` 过滤。查看时使用选中长辈的用户 ID。
3. [FamilyUpdates.vue](../../frontend/src/components/family/FamilyUpdates.vue) 还会通过 `GET /api/family/pending-help` 核对所有已绑定家人的求助数。点击提示才切换成员。“下一位”轮换提示，保留尚未处理的求助。

### 从状态和进度区分处理阶段

下表中的 `{id}` 是求助单 ID。前三项由前端在查询参数传入 `revision`，完成时把 `status` 和 `revision` 一起放入请求体。

| 按钮 | PUT 路径 | 成功后的变化 |
| --- | --- | --- |
| 我来处理 | `/api/help/log/{id}/claim` | 写入接手人和接手时间 |
| 确认已联系 | `/api/help/log/{id}/contact` | 当前接手人登记已联系时间 |
| 释放求助 | `/api/help/log/{id}/release` | 清空本次接手人、接手时间和联系时间，其他家人可以接手 |
| 标记处理完成 | `/api/help/log/{id}/status` | 状态改为 `DONE`，保存完成人和时间。直接完成时补记尚缺的接手和联系步骤 |

`HelpService.change` 先核对有效绑定，再锁定求助记录，检查版本和接手人。请求操作与最新进度冲突时返回 409，页面重新读取。已接手或已联系仍计入 `pending`。每一步写入 `help_progress`，父母与其他已绑定家人可从[进度组件](../../frontend/src/components/family/HelpProgress.vue)查看。接手人解绑时，未完成的求助自动释放。

在[多人验收脚本](../../frontend/e2e/inbox.mjs)中找出两名子女同时接手的步骤，比较两个请求和最终进度。再对照[业务流程图](../architecture/业务流程.md)，解释为什么把收件箱全部标为已读不改变待处理求助数。

## 如何解读模拟通知

[EmergencyNotificationService](../../src/main/java/com/changban/safety/service/EmergencyNotificationService.java) 为每位紧急联系人写入一条模拟日志。新日志中的手机号只保留末四位。没有联系人时只记录情况说明，目标名称和号码为空。历史记录保持原样。

`GET /api/help/log/{helpLogId}/notifications` 供长辈本人及已绑定子女查看。兼容状态值 `SIMULATED_SENT` 表示模拟结果，无法据此判断是否有人看见或接听。通过联系人旁的电话链接启动设备拨号，是用户主动执行的另一项操作。

## 练习

阅读 [FamilyCareFlowTest](../../src/test/java/com/changban/family/FamilyCareFlowTest.java) 的报平安和求助场景。对照处理前后的摘要，说明为什么同一天可以既有报平安记录，又存在待处理的求助。
