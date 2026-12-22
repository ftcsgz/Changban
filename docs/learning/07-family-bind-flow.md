# 家庭绑定、撤回与解除

父母和子女都能发起申请。对方确认后，子女才能查看该长辈的健康记录、家庭留言和站内求助，并管理用药提醒。任何一方都可以解除关系。

## 从页面找到请求

| 操作 | 页面入口 | 前端请求函数 |
| --- | --- | --- |
| 子女输入长辈注册手机号 | [FamilyProfile.vue](../../frontend/src/views/family/FamilyProfile.vue) | `requestBindByFamily` |
| 长辈输入子女注册手机号 | 未绑定时的[父母首页](../../frontend/src/views/elder/ElderHome.vue)或「我的」 | `requestBindByElder` |
| 发起人查看和撤回已发申请 | 双方的「我的」 | `getOutgoingRequests`、`withdrawBindRequest` |
| 子女查看、接受或拒绝申请 | 子女端「我的」 | `getPendingBindForFamily`、`handleBindRequest` |
| 长辈查看、同意或拒绝申请 | [ElderFamilySection.vue](../../frontend/src/components/elder/profile/ElderFamilySection.vue) | `getPendingBindForElder`、`handleBindRequest` |
| 解除已建立的关系 | 双方的家庭成员列表 | `unbindMember` |

[BindingDialog.vue](../../frontend/src/components/family/BindingDialog.vue) 按发起方角色选择接口。[family.js](../../frontend/src/api/family.js) 封装申请、接收和成员查询。[relationships.js](../../frontend/src/api/relationships.js) 封装已发申请查询、撤回及解绑。

## 先区分三个编号

假设发出申请的子女账号为 10，长辈账号为 20，服务器生成的申请编号为 35。这些编号仅用于说明字段含义。

1. 子女调用 `POST /api/family/bind/request-by-family`，提交 `elderPhone`。服务器从登录凭据取得子女 ID，按手机号查找长辈账号并核对角色。
2. 子女通过 `GET /api/family/bind/outgoing` 查到申请。此时 `id=35`，`targetId=20`。同一列表还提供 `targetName` 和 `createTime`。
3. 长辈通过 `GET /api/family/bind/pending-for-elder` 查到申请 35，可以根据 `familyName` 和 `familyPhoneMasked` 核对发起人。若子女改主意，在审批前可用 `DELETE /api/family/bind/request/35` 撤回。
4. 长辈确认时向 `POST /api/family/bind/handle/35` 提交 `{"action":"accept"}`。拒绝则提交 `{"action":"reject"}`。关闭确认框不会发送处理请求。
5. 确认后若要解除，子女用 `DELETE /api/family/bind/member/20`，长辈用 `DELETE /api/family/bind/member/10`。两者均传对方账号 ID。双方原有健康记录仍然保留。

## 后端状态变化

```text
FamilyBindController → FamilyBindService → FamilyBindRepository → family_bind

PENDING  待处理
  ├─ 接收者同意 → BOUND → 任一方解绑 → UNBOUND
  ├─ 接收者拒绝 → REJECTED
  ├─ 发起者撤回 → WITHDRAWN
  └─ 历史申请缺少发起方向 → EXPIRED
```

[FamilyBindService](../../src/main/java/com/changban/family/service/FamilyBindService.java) 在事务内执行状态变更。子女申请时保存 `initiatorRole=ROLE_FAMILY`。长辈申请时，`request-by-elder` 接收 `familyPhone`，保存 `ROLE_ELDER`，由目标子女确认。两个方向都先锁定同一位长辈的用户行，再检查该成员对是否已有待处理或已绑定关系。

[AccessControlService](../../src/main/java/com/changban/common/service/AccessControlService.java) 的 `assertCanHandleBindingRequest` 校验申请状态、发起方向和接收人 ID。仅 `BOUND` 授予家庭访问权限。解除关系会处理同一成员对的全部历史重复绑定，并使遗留待处理申请失效。重新授权需要重新申请并取得确认。

V16 为新申请记录方向。V17 将旧版缺少方向的待处理申请标记为 `EXPIRED`，保留原行供核对。若遇到尚未迁移的无方向申请，审批会被拒绝，重新申请时旧行失效。详见[数据库章节](05-jpa-and-database.md)。

## 解绑如何影响消息和求助

发出申请、同意、拒绝、撤回和解绑都会产生家庭事件。绑定通知只提示账号关系的变化。涉及健康、求助等家庭内容的消息会保留产生时的绑定编号。

沿用前面的编号，假设第 35 号绑定已经解除。子女再次绑定长辈 20 后会有一个新的绑定编号。`InboxRepository` 依据原绑定状态过滤消息，所以第 35 号绑定下的旧收件箱消息不会重新出现。重新授权后仍可以在业务页面按当前权限查看父母保留的原始记录。

若子女 10 正在接手长辈 20 的求助，解绑会触发 `HelpService.releaseAfterUnbind`。未完成的求助保留，当前接手信息清空，其他已绑定家人可以继续处理。详见[求助进度](10-safety-flow.md)。

## 成员查询与错误处理

[FamilyController](../../src/main/java/com/changban/family/controller/FamilyController.java) 与 [FamilyBindController](../../src/main/java/com/changban/family/controller/FamilyBindController.java) 复用同一服务。子女可查 `/api/family/elders` 或 `/api/family/bind/my-elders`，长辈可查 `/api/family/my-family` 或 `/api/family/bind/my-families`。返回的每个成员含 `id`、`name`、`gender`、`phone`、`avatarUrl`、`role`、`relation`。服务端仅返回已绑定成员，不包含登录用户名与密码。

未登录通常返回 401。审批人不匹配、申请已经处理、解除无关关系均返回 403。未找到指定申请返回 404。重复申请、无效处理动作和撤回已处理申请返回 400。刷新失败时应重新读取，避免把未知状态当作处理成功。

## 练习

先读 [FamilyBindControllerTest](../../src/test/java/com/changban/family/controller/FamilyBindControllerTest.java) 中两种发起方向的测试，再读 [FamilyCareFlowTest](../../src/test/java/com/changban/family/FamilyCareFlowTest.java) 中的撤回和解绑场景。解释为什么解绑一位长辈后，同一子女仍能查看另一位已绑定长辈的记录。
