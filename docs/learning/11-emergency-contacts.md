# 从一次新增读懂紧急联系人的调用链

从长辈端 `/elder/service#safety` 的「安全联络」进入。紧急联系人由长辈本人增删改查。联系人旁的电话链接由用户主动点击，站内求助不会自动拨号。

这个页面也展示[求助进度](10-safety-flow.md)。先区分三个动作。保存紧急联系人只更新本人的电话簿，通过[家庭绑定](07-family-bind-flow.md)才能向家人共享记录，发起求助才会在已绑定子女的消息中心生成站内消息。

## 按顺序打开真实文件

1. [ElderService.vue](../../frontend/src/views/elder/ElderService.vue)：组合安全区域，传入当前 userId。
2. [ElderSafetySection.vue](../../frontend/src/components/elder/service/ElderSafetySection.vue)：联系人表单、加载/空/错误视图；处理 `startEdit`、`requestCreateContact`、`requestDeleteContact`。
3. [useSafety.js](../../frontend/src/composables/useSafety.js)：`loadContacts`、`addContact`、`removeContact` 持有唯一联系人列表及请求状态。
4. [api/safety.js](../../frontend/src/api/safety.js) → [request.js](../../frontend/src/api/request.js)：封装请求并自动带 Bearer Token。
5. [EmergencyContactController.java](../../src/main/java/com/changban/safety/controller/EmergencyContactController.java) → [EmergencyContactRepository.java](../../src/main/java/com/changban/safety/repository/EmergencyContactRepository.java) → [EmergencyContact.java](../../src/main/java/com/changban/safety/entity/EmergencyContact.java)：校验、读取/保存 `emergency_contact`。

这条链没有独立 Service。业务与归属判断目前就在 Controller，不要补画一个不存在的中间层。

## 状态与事件

联系人列表 `emergencyContacts`、`contactsLoading`、`contactsError`、`contactSaving`、`contactDeletingId` 来自安全组件调用的同一份 useSafety 实例；表单、表单错误和待确认 ID 由组件持有。ElderService 不再另行加载或缓存联系人，避免一边显示旧列表、一边改另一份状态。其他页面调用 useSafety 不意味着共享全局单例。

显示顺序是加载中 → 读取错误及重试 → 成功但为空 → 列表。错误与空列表分开，用户才知道是尚未添加，还是读取失败。

点击提交先校验姓名、11 位数字电话和整数优先级，然后调用 `addContact`。只有服务端返回保存后的实体，才按 ID 替换或追加并排序列表、清空表单和提示成功。请求失败时在表单显示错误并保留输入；忙碌状态阻止连续提交。

编辑时 `startEdit` 将原记录填入表单并保存 `editingId`。`addContact` 根据是否传入 ID 在 POST 新增和 PUT 更新之间选择。删除由 `requestDeleteContact` 打开 `confirmDialog`，确认后才调用 `removeContact`。取消不会发 DELETE；成功才从本地列表移除，失败仍保留记录。切换 userId 或卸载会关闭旧确认框、重置状态；composable 用版本号及 Token 快照隔离旧响应。这不撤回已经发送的服务端写入。

## API 契约与持久化

| API 函数 / Controller 方法          | HTTP                                  | 关键内容                                                                    |
| ----------------------------------- | ------------------------------------- | --------------------------------------------------------------------------- |
| `getEmergencyContacts` / `listMine` | GET `/api/emergency-contacts`         | 不接收客户端所有者，按当前长辈及 priorityOrder 升序查询，返回数组           |
| `createEmergencyContact` / `create` | POST 同一路径                         | `displayName`、`phone`、`priorityOrder`、可选 `contactType`；返回保存后实体 |
| `deleteEmergencyContact` / `delete` | DELETE `/api/emergency-contacts/{id}` | 先按 ID 查询并核对原所有者，成功为空响应体                                  |
| `updateEmergencyContact` / `update` | PUT `/api/emergency-contacts/{id}` | 沿用新增字段，核对原所有者后返回更新后的联系人 |

DTO `EmergencyContactDto` 限制姓名非空且最多 64 字符、电话为 11 位数字、优先级 1–20；contactType 最多 32 字符，缺省 FAMILY。前端只提供 FAMILY/OTHER，后端这里没有枚举白名单校验，不能把 UI 选项当作后端约束。新增前检查每位长辈最多 10 个。

`requireElder` 从 SecurityUtil 取当前身份；SecurityConfig 也要求 ELDER。POST 的 `elderUserId` 由后端设置，客户端不能指定所有者；PUT/DELETE 还要比较数据库原记录的 elderUserId。已绑定子女也没有管理该列表的权限。Repository 的 save/delete 完成持久化，刷新页面会重新 GET，而不是依赖浏览器内存。

未认证由过滤链返回 401；角色或归属不符为 403；联系人不存在也沿用 SecurityException → 403。字段验证和数量超限为 400。详情见[接口清单](../api/后端接口完整清单.md)。

## 验证能说明什么

[RetiredCommunityAuthorizationTest.java](../../src/test/java/com/changban/common/security/RetiredCommunityAuthorizationTest.java)用真实 JWT/过滤链和 H2 验证联系人保存后再查、重新认证、删除、字段限制和跨账号拒绝。它证明的是请求与测试数据库中的行为，不能证明浏览器状态切换或真实 MySQL 持久化已经验收。

浏览器回归与数据库验收范围见[测试与验收](../quality/test-boundary.md)。练习时比较 `requestCreateContact → addContact → create/update → save` 的两种分支，再观察取消删除与确认删除时的请求差别。
