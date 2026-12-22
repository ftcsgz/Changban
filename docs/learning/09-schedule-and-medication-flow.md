# 日程、重要日期与用药提醒

长辈在「日常安排」中切换用药提醒、日程与纪念日、安全联络。子女在「家庭关怀」中可以管理已绑定父母的用药提醒，查看重要日子。

| 用户任务 | 主要入口 | 数据模型 | 关键字段 |
| --- | --- | --- | --- |
| 安排某日的待办事项 | `/elder/service#schedule` | `DailySchedule` | `scheduleDate`、`scheduledTime`、`completedAt` |
| 记录纪念日 | 同页「重要日子」 | `ImportantDate` | `eventMonth`、`eventDay`、`eventYear` |
| 查看和确认每日用药 | `/elder/service#medicine`、`/family/care#medicine` | `Reminder` | `reminderTime`、`dosage`、`lastTakenDate` |

## 日程的一次编辑

[ElderScheduleSection.vue](../../frontend/src/components/elder/service/ElderScheduleSection.vue) 用 [useSchedule.js](../../frontend/src/composables/useSchedule.js) 加载、新增和完成今日日程。编辑和删除调用 [schedule.js](../../frontend/src/api/schedule.js)。

```text
GET    /api/schedules/today/{userId}
GET    /api/schedules/{userId}?date=2026-01-15
POST   /api/schedules
PUT    /api/schedules/{id}
PUT    /api/schedules/{id}/complete
DELETE /api/schedules/{id}
```

新增提交 `userId` 和非空 `title`，日期缺省为服务器当天，时间留空表示全天。标题最多 200 字符。编辑为部分更新，清空原有时间时要发送 `{"clearScheduledTime":true}`。直接省略时间会保留已有值。

[DailyScheduleService](../../src/main/java/com/changban/schedule/service/DailyScheduleService.java) 更新、完成或删除前先读取并锁定指定日程，再按原所有者校验访问权限。完成时写入 `completed=true` 和 `completedAt`。重复点击完成保留首次完成时间。

## 重要日期

[ImportantDatesBlock.vue](../../frontend/src/components/elder/ImportantDatesBlock.vue) 在长辈端启用编辑，在子女端以只读方式显示。[ImportantDateService](../../src/main/java/com/changban/schedule/service/ImportantDateService.java) 验证日期，计算下一次日期与今天相差的天数。指定年份表示单次日期，留空表示每年重复。接口位于 `/api/important-dates`，详见[接口清单](../api/后端接口完整清单.md)。

## 两端共用的用药记录

```text
ElderService.vue 或 FamilyCare.vue
  → ElderReminderSection.vue
  → useReminder.js
  → api/reminder.js
  → ReminderController
  → ReminderService
  → ReminderRepository
```

[提醒组件](../../frontend/src/components/elder/service/ElderReminderSection.vue) 负责表单、筛选、确认状态和删除事件。[useReminder.js](../../frontend/src/composables/useReminder.js) 维护列表和请求版本。父页面确认删除后才发出 DELETE。切换父母或卸载时，旧请求结果失效，旧弹窗关闭。已送到服务器的写请求仍可能完成，返回原成员时应重新查看。

| 操作 | HTTP 请求 | 结果 |
| --- | --- | --- |
| 查看 | `GET /api/health/reminders/{userId}` | 按提醒时间、ID 升序返回 |
| 新增 | `POST /api/health/reminders` | 提交 `userId`、`medicineName`、`reminderTime` 和可选的 `dosage` |
| 编辑 | 同上，另传已有 `id` | 保留原归属与确认日期。当日已确认后只可调整时间 |
| 确认已服或家人代记 | `POST /api/health/reminders/{id}/taken` | 首次确认时写入北京时间所属日期和一条独立的确认明细 |
| 删除 | `DELETE /api/health/reminders/{id}` | 成功返回 `message` |

[SaveReminderRequest](../../src/main/java/com/changban/medication/dto/SaveReminderRequest.java) 限定可写字段。编辑、删除或确认时，[ReminderService.ownedReminder](../../src/main/java/com/changban/medication/service/ReminderService.java) 锁定原记录，再按原所有者验证长辈本人或已绑定子女。即便同一子女已经绑定两位长辈，也不能把提醒从一位移给另一位。归属不符返回 403，缺失提醒沿用 400。

假设子女打开了编辑窗口，保存前长辈已经确认已服。服务器锁定同一条提醒后核对 `lastTakenDate`。如果确认日是北京时间的今天，旧窗口提交的药名或剂量变化会导致整次请求返回 400，原提醒保持不变。仅改时间时要提交原药名。省略剂量或提交 `null` 沿用原值，未确认时可以提交空字符串清空剂量。次日尚未确认时允许编辑药名和剂量，保留上一次确认日期。

再看相反顺序。长辈正在确认药品 A，子女先把提醒改成了药品 B。`taken` 请求会带上确认框中的 `medicineName`、`dosage` 和 `reminderTime`。服务端在同一行锁下逐项核对，只要有一项不同就返回 400，保留原确认日期。刷新页面、重新核对后才可确认。旧客户端无请求体时无法核对这些内容。相关测试为 `aStaleConfirmationCannotMarkAnEditedReminderAsTaken`。

## 确认一次会写入什么

长辈页面显示「确认已服」，子女页面显示「代记已服」。`ReminderService.markReminderTaken` 对同一条提醒加锁后，在一个事务里完成以下步骤。

1. 校验显示给用户的药名、剂量和时间。若今天已确认，直接返回现有提醒。
2. 更新 `reminder.last_taken_date`，再保存 `reminder_confirmation`，其中包含确认人、确认日期和时间，以及当时提醒中的药名、剂量和计划时间。
3. 发布用药变化事件。另一端在站内收到消息并刷新清单。网页关闭后不会定时触发系统用药提醒。

V20 以 `(reminder_id, confirmed_date)` 限制同一提醒每天一条确认。编辑或删除原提醒后仍能查询历史确认。旧版最近确认日无法推断更早的确认明细。[每周简报](08-health-flow.md)统计实际确认次数，未确认不等于漏服。

## 练习

在 [FamilyCareFlowTest](../../src/test/java/com/changban/family/FamilyCareFlowTest.java) 中查找 `editingReminderKeepsServerOwnedConfirmationAndCannotMoveItBetweenParents`，观察编辑前后的 `lastTakenDate`。用 `sameDayConfirmationPreventsEitherEditorFromRewritingMedication` 和 `previousDayConfirmationDoesNotLockTodaysMedication` 比较当天和次日的编辑限制。再比较同一测试类里的日程完成场景，解释两个接口如何保留已有状态。
