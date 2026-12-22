# 常伴 2.1 学习路线

先看[双端操作指南](../../frontend/使用指南.md)，熟悉父母和子女各自的页面。再从一次新增联系人开始，把浏览器里的点击和数据库里的记录对应起来。读下面的例子需要了解 Java 类与方法、JavaScript 的 async/await、Vue 的 ref 和组件事件，以及 HTTP 和 JSON。

## 推荐顺序

| 顺序 | 文档与阅读目标                                                                                                                                                                 |
| ---- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 1    | [项目 README](../../README.md) → [项目结构](01-project-structure.md) → [启动说明](../getting-started/启动说明.md)：区分浏览器、Vite、Spring Boot、数据库；先确认隔离环境再启动 |
| 2    | [紧急联系人](11-emergency-contacts.md)：跟踪“新增联系人”，理解状态、请求、校验、持久化及删除取消                                                                               |
| 3    | [登录与 JWT](06-security-jwt.md)：区分路由入口、认证、角色和数据归属                                                                                                           |
| 4    | [家庭绑定](07-family-bind-flow.md)：理解发起、接收者确认、撤回、授权与解除绑定                                                                                                 |
| 5    | [日程与用药提醒](09-schedule-and-medication-flow.md)：学习共享组件、搜索、删除确认和父母切换                                                                                   |

编号沿用文件名，11 是可提前阅读的入门练习。之后可以按问题选择章节。

- [前端请求流](02-frontend-request-flow.md)、[Spring MVC](03-spring-mvc-flow.md)、[Service 与 Repository](04-service-and-repository.md)：定位每层职责，联系人没有独立 Service。
- [JPA 与数据库](05-jpa-and-database.md)：实体不等于迁移，H2 不等于真实数据库。
- [健康记录](08-health-flow.md)、[报平安与站内求助](10-safety-flow.md)介绍数据录入、多人处理和模拟通知的边界。
- [接口清单](../api/后端接口完整清单.md)、[质量与已知限制](../quality/test-boundary.md)：核对契约与证据范围。

## 2.0 的四个练习

| 学习问题 | 阅读顺序 | 可对照的浏览器场景 |
| --- | --- | --- |
| 页面关掉后，新消息为何还能查到？ | [前端请求和实时连接](02-frontend-request-flow.md) → [事务与收件箱](04-service-and-repository.md) | [inbox](../../frontend/e2e/inbox.mjs) |
| 两名子女同时接手，为什么只有一人成功？ | [家庭绑定](07-family-bind-flow.md) → [求助进度](10-safety-flow.md) | [inbox](../../frontend/e2e/inbox.mjs) |
| 近七天和上一周为什么可能显示不同数据？ | [健康记录与简报](08-health-flow.md) → [用药确认明细](09-schedule-and-medication-flow.md) | [report](../../frontend/e2e/report.mjs) |
| 重置密码后旧标签页为何要重新登录？ | [认证与找回](06-security-jwt.md) → [账号找回配置](../getting-started/账号找回.md) | [recovery](../../frontend/e2e/recovery.mjs) |

对照[业务流程图](../architecture/业务流程.md)和[数据库关系图](../database/数据库设计.md)，从同一条记录追踪操作人、记录所属人和消息接收人。建议先用两个独立浏览器配置分别登录父母和子女。普通标签页共享登录状态。

## 怎样判断一段说明是否可信

阅读源码可以确认请求契约。验证页面实际行为要结合浏览器记录，验证数据库升级要结合目标数据库与迁移版本。结果与环境集中记录在[测试与验收](../quality/test-boundary.md)。

每读一条链，回答：谁持有状态，谁处理点击，请求方法/URL/字段是什么，Controller 是否真的调用 Service，谁查 Repository，角色和归属在哪检查，失败与取消会不会写数据，测试究竟覆盖哪一层。

## 当前文档分工与历史资料

根 README 提供总入口，启动说明负责环境和命令，前端使用指南介绍页面，本目录解释代码。框架版本与文档链接见[开发参考](../reference/HELP.md)。历次资料集中保存在 [docs/archive](../archive/)，包括[早期前端报告](../archive/前端功能完善报告-历史.md)。

第一条练习可以从紧急联系人开始。比较新增成功后的列表更新与重新打开页面时的查询，理解本地状态和数据库持久化的区别。
