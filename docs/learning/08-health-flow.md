# 健康记录、趋势与每周简报

健康记录是一个完整的“页面 → 组件 → composable → API → Controller → Service → Repository → Entity”的例子。本章以血压、血糖和心率趋势为主线，不把其它生活记录混在同一个数据模型里。

## 长辈端入口

```text
/elder/health
  → layouts/ElderAppLayout.vue
  → views/elder/ElderHealth.vue
  → components/elder/health/ElderHealthSection.vue
```

`ElderHealth.vue` 负责页面级标题和生活记录入口；`ElderHealthSection.vue` 负责健康趋势筛选、图表和新增记录弹窗。

## 查询健康趋势

```text
ElderHealthSection.vue
  → composables/useHealthTrend.js
  → utils/healthRecords.js:buildHealthRecordsQuery
  → api/health.js:getHealthRecords
  → api/request.js
  → GET /api/health/records/{userId}
  → HealthController.getHealthRecords
  → HealthService.getHealthRecords
  → AccessControlService.checkAccess → HealthDateRange.resolve
  → HealthRecordRepository.findByUserIdAndTypeAndRecordDateBetweenOrderByRecordDateAscIdAsc
  → HealthRecord / health_record
```

## 前端筛选如何变成请求参数

`useHealthTrend.js` 保存三个关键状态：

- `currentHealthType`：`BP`、`GLUCOSE` 或 `HEART_RATE`。
- `currentRange`：`week` 或 `month`。
- `healthDateRange`：用户自选的开始/结束日期。

`buildHealthRecordsQuery` 的规则是：自选日期存在时发送 `startDate` 和 `endDate`；否则发送 `range`。因此 URL 可能是：

```text
/api/health/records/1?type=BP&range=week
/api/health/records/1?type=GLUCOSE&startDate=2026-01-01&endDate=2026-01-31
```

`type` 必填。[HealthDateRange](../../src/main/java/com/changban/health/util/HealthDateRange.java) 供主健康记录和四类按日生活记录共用。`week` 含今天及前六天，`month` 从上月对应日期到今天。自选起止日期须成对提供，反向日期会调换。截止日不晚于今天，最多取至截止日的 366 天。`HealthRecordRepository` 按记录日期和 ID 升序返回，摘要以日期和 ID 降序选择最新一条。

四类日记录的仓库都继承 [DailyLogRepository](../../src/main/java/com/changban/health/repository/DailyLogRepository.java)。按用户与日期查询当天记录，按范围查询时包含首尾两天，并按日期倒序返回。[DailyLogInput](../../src/main/java/com/changban/health/util/DailyLogInput.java) 负责补齐默认日期、拒绝未来日期和处理备注。四类记录的可选备注上限均为 200 个字符。

## 新增健康记录

```text
ElderHealthSection.vue
  → useHealthRecords.js:submitHealthRecord
  → api/health.js:createHealthRecord
  → POST /api/health/records
  → HealthController.addHealthRecord
  → HealthService.addHealthRecord
  → HealthRecordRepository.save
```

前端根据记录类型构造不同字段：

| 类型         | 主要字段                | 单位          |
| ------------ | ----------------------- | ------------- |
| `BP`         | `systolic`、`diastolic` | 图表显示 mmHg |
| `GLUCOSE`    | `value`                 | `mmol/L`      |
| `HEART_RATE` | `value`                 | `bpm`         |

[CreateHealthRecordRequest](../../src/main/java/com/changban/health/dto/CreateHealthRecordRequest.java) 定义提交字段。新增不能带已有记录的 `id`。血压必须同时填写正数收缩压和舒张压，其他两类填写正数 `value`。单位可以省略，由服务端按类型补全。如果指定了不匹配的单位、混用了两个指标的字段或提交未来日期，请求会返回 400。

长辈端使用浏览器本地日历日期预填表单。若提交时缺少 `recordDate`，后端使用服务器当天日期。使用跨时区环境验收时，应比对浏览器与服务器显示的日期。

## 谁可以访问一位长辈的健康记录

[HealthService](../../src/main/java/com/changban/health/service/HealthService.java) 读取和新增前都调用 `AccessControlService.checkAccess`。缺少 `userId` 时，先使用登录账号的 ID，再执行相同授权检查。长辈只能访问本人，子女需要指定已绑定长辈，未绑定或已经解除关系时返回 403。服务端会构造一条新实体，仅填入经过验证的字段。

## 图表只负责展示

`components/elder/health/HealthTrendChart.vue` 接收 records 和 healthType 作为 props，通过 `utils/loadChart.js` 动态加载 Chart.js 并渲染折线图。它不请求 API，也不决定用户是否有权限读数据。

## 子女端如何复用健康数据

子女端 [FamilyHealth.vue](../../frontend/src/views/family/FamilyHealth.vue) 通过家庭成员选择器和 `useFamilyCare` 加载当前长辈的摘要。长辈端 [ElderHealth.vue](../../frontend/src/views/elder/ElderHealth.vue) 也可以请求自己的 `GET /api/family/insight/elder/{elderId}`。两个页面都使用 `dailySnapshot`，其中 `sleepMinutes`、`steps`、`weightKg`、`spo2` 对应睡眠、步数、体重和血氧。

[FamilyInsightService](../../src/main/java/com/changban/family/service/FamilyInsightService.java) 先核对访问权限，再由 [DailySnapshotService](../../src/main/java/com/changban/health/service/DailySnapshotService.java) 从四类日记录读取所选用户当天的数据。数值 0 可以是一条有效步数记录，空值表示当天没有相应记录，请求失败表示暂时无法获知数据。长辈端通过[生活记录卡片](../../frontend/src/components/elder/health/records/LifeRecordCard.vue)录入，提交前由 [lifeRecords.js](../../frontend/src/components/elder/health/records/lifeRecords.js) 校验数值和日期。保存和重新读取是两个请求，读取失败时先刷新确认结果。

## 近七天与上一完整周的区别

趋势查询的 `range=week` 以今天为截止日，向前取七天。每周简报按北京时间的周一至周日统计，默认读最近一个已经结束的自然周。假设今天是 2025 年 1 月 8 日，近七天是 1 月 2 日至 8 日，上周则是 2024 年 12 月 30 日至 2025 年 1 月 5 日。

```text
ElderHealth.vue 或 FamilyHealth.vue
  → WeeklyReport.vue
  → api/health.js 中的 getWeeklyReport
  → GET /api/health/weekly/{elderId}?weekStart=2024-12-30
  → WeeklyReportController.weekly
  → WeeklyReportService.read
  → AccessControlService.checkAccess
  → summarize 汇总本周各类记录
```

[WeeklyReport.vue](../../frontend/src/components/report/WeeklyReport.vue) 读取父母本人或子女当前所选家人的简报。`weekStart` 指定已结束一周的周一。切换家人或日期时取消旧查询，空周和加载失败分开显示。

| 指标 | 计算与展示 |
| --- | --- |
| 血压和血糖 | 完整且单位匹配的记录参与统计。相同指标同日多次测量取日均值。收缩压和舒张压分开计算。[WeeklyTrend.vue](../../frontend/src/components/report/WeeklyTrend.vue) 逐日列出日期和数字，只在相邻两天都有记录时连线。 |
| 心率 | 取全部有效测量的算术平均，保留一位小数。记录较多的日期会贡献更多测量值。 |
| 睡眠与步数 | 只在有记录的日期求日均，按分钟或步数取整。另列已记录步数之和，零步有效。 |
| 体重与血氧 | 展示有效值范围。体重的末次记录减去首次记录即为变化量，只有一天时不计算变化。 |
| 报平安、用药与求助 | 按已报平安的不同日期计数，区分本人确认和家人代记，统计当周发起且目前尚未完成的求助。 |

`WeeklyReportJob` 在北京时间周一 08:00 发布上周简报，启动与后续每天 08:00 检查漏发项。`weekly_report_issue` 保留发布标记。阅读时重新汇总明细，使补录能反映到历史周报。空周可以查询，默认不推送。

[输入校验测试](../../src/test/java/com/changban/health/DailyLogInputTest.java)覆盖日期与字数边界。[仓库与摘要测试](../../src/test/java/com/changban/health/DailyLogRepositoryTest.java)以独立的 H2 测试数据验证用户隔离、日期范围、四类记录和零值。

## 练习

先读 `WeeklyReportTest` 的跨年、同日多次测量和缺失日期场景，再看[双端简报浏览器测试](../../frontend/e2e/report.mjs)。其中三天有血糖记录，但只有两天相邻，因此应出现三个点和一条连接线。

在 [FamilyCareFlowTest](../../src/test/java/com/changban/family/FamilyCareFlowTest.java) 中找到同日多条记录的场景。对比趋势图首项、末项和摘要的 `latestBp`，再看 [HealthDateRangeTest](../../src/test/java/com/changban/health/HealthDateRangeTest.java) 如何验证周范围与反向日期。
