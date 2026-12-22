# JPA、数据库与 Flyway

这一章说明当前项目的 Java 实体、Repository、Flyway 迁移和不同环境数据库如何协作。

## 实体、Repository、Service 不是同一个概念

```text
@Entity
  → 描述一张表（或表中的领域数据）在 Java 中的字段

JpaRepository
  → 提供保存、按主键查询，以及派生查询方法

Service
  → 决定当前用户能否读写、何时保存、多个数据访问怎样组合
```

例如：

- `HealthRecord` 映射健康记录中的 `userId`、日期、类型、血压或数值字段。
- `HealthRecordRepository` 提供按用户、类型、日期范围排序查询的方法。
- `HealthService` 调用 `AccessControlService.checkAccess` 核对访问关系，使用 `HealthDateRange` 处理日期范围。

因此不能把 Entity 当作 API DTO，也不能把 Repository 当作业务规则层。

## 当前实体与查询的例子

`src/main/java/com/changban/family/entity/FamilyBind.java` 代表家庭绑定申请或已绑定关系，核心字段包括：

- `familyId`
- `elderId`
- `status`
- `initiatorRole`
- `createTime`

`FamilyBindRepository` 根据这些字段查找已绑定关系、待处理申请和重复申请。`FamilyBindService` 使用这些查询实现申请和审批规则。

## 配置与演示数据

| 文件 | 用途 |
| --- | --- |
| `src/main/resources/application.properties` | 默认 dev，MySQL 驱动，启用 Flyway，关闭 Hibernate 自动改表，要求提供 `JWT_SECRET` |
| `application-dev.properties` | 可选导入本机开发配置，默认关闭 SQL 输出和演示数据初始化 |
| `application-prod.properties` | 通过环境变量提供 MySQL 连接，关闭演示数据初始化 |
| `src/test/resources/application.properties` | H2 内存库，Hibernate 建表并在退出时删除，应用级 Flyway 与演示数据关闭 |

仅当启用 dev、打开 `SEED_DEMO_DATA` 且用户表为空时，[DataInitializer](../../src/main/java/com/changban/common/config/DataInitializer.java) 才写入示例用户与相关记录。用户表已有数据时会直接返回，避免在已有账号下补写演示健康记录。具体命令见[启动说明](../getting-started/启动说明.md)。

## Flyway 迁移历史

[迁移目录](../../src/main/resources/db/migration/) 包含 V1 至 V21。已经执行的迁移应保留，后续调整使用新版本。脚本中出现过的表可能已被后续迁移删除，也可能只保留历史数据。可按[数据库设计](../database/数据库设计.md)核对 21 张有实体映射的表和 8 张历史表。阅读时重点关注以下版本。

- V1 建立初始表。当前绑定使用 `family_bind`，旧 `family_relation` 表保留已有记录，当前代码没有对应实体或仓库。
- V6 和 V15 分别对应早期社区功能和后续退役。V15 将紧急联系人类型 `COMMUNITY` 改为 `OTHER`，并移除四张旧表。在已有库上升级前应先备份并用隔离副本验证。
- V14 增加 `reminder.last_taken_date`，用于判断当天是否已确认用药。
- V16 增加 `family_bind.initiator_role`。旧申请缺少可靠的发起方向，不应推测谁能审批。
- [V17](../../src/main/resources/db/migration/V17__expire_undirected_bind_requests.sql) 仅将缺少发起方向的待处理申请改为 `EXPIRED`，保留已建立的家庭关系和有效的定向申请。它还为家庭关系、报平安、求助和健康记录增加查询索引。
- V18 增加 `inbox_entry`。同一事件发给多名收件人时，每人的阅读时间独立。
- V19 扩展 `help_log` 并增加 `help_progress`。当前状态便于查询，历史动作按求助编号和进度编号读取。
- V20 增加 `reminder_confirmation` 和 `weekly_report_issue`。分别以提醒和确认日期、父母和周起始日组成唯一键。
- V21 增加 `account_recovery` 并扩展 `user` 的找回邮箱与会话版本。注册前可以验证邮箱，所以凭证关联的用户 ID 允许为空。

对照[数据库设计](../database/数据库设计.md)中的 ER 图和字段表，区分服务层维护的关联与 SQL 中的外键。删除一条提醒仍保留过去的用药确认明细，这是查看历史周报所需的记录。

## 如何判断验证范围

[FamilyCareFlowTest](../../src/test/java/com/changban/family/FamilyCareFlowTest.java) 用 H2 验证真实过滤链、业务请求与数据库状态。[RetiredFeatureMigrationTest](../../src/test/java/com/changban/migration/RetiredFeatureMigrationTest.java) 在隔离库运行 V15，[FamilyBindingMigrationTest](../../src/test/java/com/changban/migration/FamilyBindingMigrationTest.java) 用简化表验证 V17 的状态变更和建索引语句。完整 MySQL 迁移及实际版本见[测试与验收](../quality/test-boundary.md)。

## 学习检查

当你看到一个 Repository 方法时，依次问：

1. 它对应哪个实体和表？
2. 方法名中的字段、排序和条件是什么意思？
3. 是谁调用它？
4. 调用前是否已经检查当前用户对目标数据有权限？
5. 这次修改是否应该新增一条 Flyway 迁移，而不是编辑旧迁移？
